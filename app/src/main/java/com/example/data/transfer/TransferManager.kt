package com.example.data.transfer

import android.content.Context
import android.util.Log
import com.example.data.local.LocalVaultDataSource
import com.example.data.local.LocalVaultFileEntity
import com.example.data.local.RoomLocalVaultDataSource
import com.example.data.local.VaultDatabase
import com.example.data.local.VaultTransferTaskEntity
import com.example.data.local.toDomainTransferTask
import com.example.data.model.SyncStatus
import com.example.data.model.TransferState
import com.example.data.model.TransferTask
import com.example.data.model.TransferType
import com.example.domain.FileChunkingEngine
import com.example.data.telegram.TdLibClientManager
import com.example.data.telegram.TelegramFileSyncClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Coordinates all background file uploads and downloads between TeleVault and Telegram Cloud.
 * Integrates Room persistence, Foreground Service notifications, and WorkManager background execution.
 */
class TransferManager(
    private val appContext: Context,
    private val localDataSource: LocalVaultDataSource,
    private val telegramClient: TelegramFileSyncClient,
    private val uploadHandler: suspend (LocalVaultFileEntity, (Float) -> Unit) -> Result<*>
) {

    companion object {
        private const val TAG = "TransferManager"

        @Volatile
        private var INSTANCE: TransferManager? = null

        fun init(
            context: Context,
            localDataSource: LocalVaultDataSource,
            telegramClient: TelegramFileSyncClient,
            uploadHandler: suspend (LocalVaultFileEntity, (Float) -> Unit) -> Result<*>
        ): TransferManager {
            return synchronized(this) {
                TransferManager(
                    context.applicationContext,
                    localDataSource,
                    telegramClient,
                    uploadHandler
                ).also { INSTANCE = it }
            }
        }

        fun getInstance(context: Context): TransferManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val app = context.applicationContext
                    val db = VaultDatabase.getInstance(app)
                    val localSource = RoomLocalVaultDataSource(db.vaultDao())
                    val tgClient = TdLibClientManager.getInstance(app)
                    TransferManager(
                        appContext = app,
                        localDataSource = localSource,
                        telegramClient = tgClient,
                        uploadHandler = { entity, _ ->
                            val localFile = entity.localPath?.let { File(it) }
                                ?: return@TransferManager Result.failure<Any>(IllegalStateException("Local file not found"))
                            val res = tgClient.uploadFileToVault(
                                file = localFile,
                                fileCaption = entity.name,
                                targetChatId = entity.telegramTargetChatId,
                                forumTopicId = entity.telegramTopicId
                            )
                            if (res.isSuccess) {
                                val up = res.getOrThrow()
                                localSource.updateFileSyncState(
                                    fileId = entity.id,
                                    syncStatus = SyncStatus.SYNCED.name,
                                    telegramFileId = up.telegramFileId,
                                    telegramMessageId = up.telegramMessageId,
                                    telegramTargetChatId = up.targetChatId,
                                    telegramTopicId = up.forumTopicId,
                                    syncedAtMs = System.currentTimeMillis()
                                )
                            }
                            res
                        }
                    ).also { INSTANCE = it }
                }
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val runningJobs = ConcurrentHashMap<String, Job>()
    private val queueMutex = Mutex()

    val allTransfers: StateFlow<List<TransferTask>> = localDataSource.observeTransferTasks()
        .map { list -> list.map { it.toDomainTransferTask() } }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeTransfers: StateFlow<List<TransferTask>> = localDataSource.observeActiveTransferTasks()
        .map { list -> list.map { it.toDomainTransferTask() } }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun enqueueUpload(fileId: String, fileName: String, totalBytes: Long): String {
        val taskId = "up_${UUID.randomUUID().toString().take(8)}"
        scope.launch {
            val taskEntity = VaultTransferTaskEntity(
                id = taskId,
                fileId = fileId,
                fileName = fileName,
                transferType = TransferType.UPLOAD.name,
                state = TransferState.QUEUED.name,
                progress = 0f,
                bytesTransferred = 0L,
                totalBytes = totalBytes,
                createdAtEpochMs = System.currentTimeMillis(),
                updatedAtEpochMs = System.currentTimeMillis()
            )
            localDataSource.upsertTransferTask(taskEntity)
            VaultTransferService.start(appContext)
            triggerQueueProcessing()
        }
        return taskId
    }

    fun enqueueDownload(fileId: String, fileName: String, totalBytes: Long): String {
        val taskId = "down_${UUID.randomUUID().toString().take(8)}"
        scope.launch {
            val taskEntity = VaultTransferTaskEntity(
                id = taskId,
                fileId = fileId,
                fileName = fileName,
                transferType = TransferType.DOWNLOAD.name,
                state = TransferState.QUEUED.name,
                progress = 0f,
                bytesTransferred = 0L,
                totalBytes = totalBytes,
                createdAtEpochMs = System.currentTimeMillis(),
                updatedAtEpochMs = System.currentTimeMillis()
            )
            localDataSource.upsertTransferTask(taskEntity)
            VaultTransferService.start(appContext)
            triggerQueueProcessing()
        }
        return taskId
    }

    fun cancelTransfer(taskId: String) {
        val job = runningJobs.remove(taskId)
        job?.cancel()
        scope.launch {
            localDataSource.updateTransferState(
                taskId = taskId,
                state = TransferState.CANCELLED.name,
                errorMessage = "Cancelled by user."
            )
        }
    }

    fun retryTransfer(taskId: String) {
        scope.launch {
            val task = localDataSource.getTransferTaskById(taskId) ?: return@launch
            localDataSource.updateTransferState(
                taskId = taskId,
                state = TransferState.QUEUED.name,
                errorMessage = null
            )
            VaultTransferService.start(appContext)
            triggerQueueProcessing()
        }
    }

    fun clearCompleted() {
        scope.launch {
            localDataSource.clearFinishedTransferTasks()
        }
    }

    fun triggerQueueProcessing() {
        scope.launch {
            processPendingQueue()
        }
    }

    suspend fun processPendingQueue() {
        queueMutex.withLock {
            val pending = activeTransfers.value.filter { it.state == TransferState.QUEUED }
            for (task in pending) {
                if (runningJobs.containsKey(task.id)) continue
                val job = scope.launch {
                    executeTransferTask(task.id)
                }
                runningJobs[task.id] = job
            }
        }
    }

    suspend fun processTaskDirectly(taskId: String) {
        executeTransferTask(taskId)
    }

    private suspend fun executeTransferTask(taskId: String) {
        val task = localDataSource.getTransferTaskById(taskId) ?: return
        if (task.state == TransferState.CANCELLED.name || task.state == TransferState.COMPLETED.name) return

        localDataSource.updateTransferState(taskId, TransferState.RUNNING.name, null)

        try {
            if (task.transferType == TransferType.UPLOAD.name) {
                executeUpload(task)
            } else {
                executeDownload(task)
            }
            localDataSource.updateTransferProgress(
                taskId = taskId,
                state = TransferState.COMPLETED.name,
                progress = 1.0f,
                bytesTransferred = task.totalBytes
            )
        } catch (e: CancellationException) {
            localDataSource.updateTransferState(taskId, TransferState.CANCELLED.name, "Transfer cancelled.")
        } catch (e: Exception) {
            Log.e(TAG, "Transfer failed for $taskId: ${e.message}", e)
            localDataSource.updateTransferState(taskId, TransferState.FAILED.name, e.localizedMessage ?: "Unknown error")
        } finally {
            runningJobs.remove(taskId)
        }
    }

    private suspend fun executeUpload(task: VaultTransferTaskEntity) {
        val fileEntity = localDataSource.getFileById(task.fileId)
            ?: throw IllegalStateException("Local file record ${task.fileId} not found.")

        val localFile = fileEntity.localPath?.let { File(it) }
        if (localFile == null || !localFile.exists()) {
            throw IllegalStateException("File binary not found on local disk.")
        }

        val total = localFile.length().coerceAtLeast(1L)
        val result = uploadHandler(fileEntity) { progress ->
            val transferred = (progress * total).toLong()
            scope.launch {
                localDataSource.updateTransferProgress(
                    taskId = task.id,
                    state = TransferState.RUNNING.name,
                    progress = progress,
                    bytesTransferred = transferred
                )
            }
        }

        if (result.isFailure) {
            throw result.exceptionOrNull() ?: IllegalStateException("Upload failed.")
        }
    }

    private suspend fun executeDownload(task: VaultTransferTaskEntity) {
        val fileEntity = localDataSource.getFileById(task.fileId)
            ?: throw IllegalStateException("Cloud file record ${task.fileId} not found.")

        val remoteId = fileEntity.telegramFileId.orEmpty()
        val targetChat = fileEntity.telegramTargetChatId
        val msgId = fileEntity.telegramMessageId?.toLongOrNull()

        val vaultStoreDir = File(appContext.filesDir, "vault_store").apply { mkdirs() }
        val targetLocalFile = File(vaultStoreDir, "${fileEntity.id}_${fileEntity.name}")

        val chunkCount = fileEntity.chunkCount
        val chunkMsgIdsRaw = fileEntity.telegramChunkMessageIds

        if (chunkCount > 1 && !chunkMsgIdsRaw.isNullOrBlank()) {
            // Multi-part Chunked File Download & Merge
            val msgIds = chunkMsgIdsRaw.split(",").mapNotNull { it.trim().toLongOrNull() }
            val downloadedChunks = mutableListOf<File>()
            val chunkDir = File(appContext.cacheDir, "cloud_chunks_${fileEntity.id}").apply { mkdirs() }

            try {
                for ((idx, chunkMsgId) in msgIds.withIndex()) {
                    val chunkResult = telegramClient.downloadRemoteFile(
                        remoteFileId = "",
                        targetChatId = targetChat,
                        messageId = chunkMsgId
                    ) { prog, _, _ ->
                        val overallProgress = (idx.toFloat() + prog) / chunkCount.toFloat()
                        val bytes = (overallProgress * task.totalBytes).toLong()
                        scope.launch {
                            localDataSource.updateTransferProgress(
                                taskId = task.id,
                                state = TransferState.RUNNING.name,
                                progress = overallProgress,
                                bytesTransferred = bytes
                            )
                        }
                    }
                    val chunkFile = chunkResult.getOrThrow()
                    val targetChunk = File(chunkDir, "part_${idx + 1}.bin")
                    chunkFile.copyTo(targetChunk, overwrite = true)
                    downloadedChunks.add(targetChunk)
                }

                // Merge chunks with SHA-256 validation
                val merged = FileChunkingEngine.mergeChunks(
                    chunkFiles = downloadedChunks,
                    outputFile = targetLocalFile,
                    expectedFullSha256 = fileEntity.sha256Hash
                )
                localDataSource.updateFileLocalPath(fileEntity.id, merged.absolutePath)
            } finally {
                runCatching { chunkDir.deleteRecursively() }
            }
        } else {
            // Single Document Download
            val downloadResult = telegramClient.downloadRemoteFile(
                remoteFileId = remoteId,
                targetChatId = targetChat,
                messageId = msgId
            ) { prog, downloadedBytes, totalBytes ->
                scope.launch {
                    localDataSource.updateTransferProgress(
                        taskId = task.id,
                        state = TransferState.RUNNING.name,
                        progress = prog,
                        bytesTransferred = downloadedBytes
                    )
                }
            }
            val downloaded = downloadResult.getOrThrow()
            downloaded.copyTo(targetLocalFile, overwrite = true)
            localDataSource.updateFileLocalPath(fileEntity.id, targetLocalFile.absolutePath)
        }
    }
}
