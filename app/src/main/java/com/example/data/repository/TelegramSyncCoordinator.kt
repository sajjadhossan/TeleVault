package com.example.data.repository

import android.util.Log
import com.example.data.local.LocalVaultDataSource
import com.example.data.local.LocalVaultFileEntity
import com.example.data.local.toDomainVaultFile
import com.example.data.model.SyncStatus
import com.example.data.model.VaultFile
import com.example.data.telegram.TdConnectionState
import com.example.data.telegram.TelegramFileSyncClient
import com.example.data.telegram.TelegramUploadResult
import com.example.domain.FileChunkingEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class VaultUploadDestination(
    val chatId: Long,
    val forumTopicId: Int? = null
)

data class SyncQueueSummary(
    val totalFiles: Int = 0,
    val syncedCount: Int = 0,
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
    val activeUploadsCount: Int = 0,
    val chunkedFilesCount: Int = 0,
    val lastError: String? = null
)

/**
 * Coordinates durable Room-backed file upload queueing to Telegram (Dedicated Private Vault Forum Group
 * with Folder-Based Topics, or Saved Messages) via TDLib:
 * - Prevents duplicate concurrent uploads of the same file ID.
 * - Limits parallel TDLib uploads with a bounded semaphore.
 * - Automatically splits files exceeding Telegram's 2 GB cap (1.90 GiB chunks) and stores
 *   the ordered chunk file IDs & message IDs in Room for transparent reassembly and direct forwarding.
 * - Tracks retry count and last error directly in Room so failures survive app restarts.
 * - Automatically flushes pending/retryable items whenever TDLib reaches TdConnectionState.READY.
 */
class TelegramSyncCoordinator(
    private val localDataSource: LocalVaultDataSource,
    private val telegramClient: TelegramFileSyncClient,
    private val resolvePlainFile: suspend (VaultFile) -> File?,
    private val resolveDestinationForFolder: suspend (String) -> Result<VaultUploadDestination>,
    private val isAutoBackupEnabled: suspend () -> Boolean,
    private val stagingRootDir: File,
    private val onUploadCompleted: suspend (VaultFile, LocalVaultFileEntity, TelegramUploadResult) -> Unit,
    private val onUploadFailed: suspend (VaultFile, Throwable) -> Unit,
    private val maxChunkBytes: Long = FileChunkingEngine.DEFAULT_MAX_CHUNK_BYTES,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    companion object {
        private const val TAG = "TelegramSyncCoordinator"
        const val MAX_AUTO_RETRIES = 3
    }

    private val uploadSemaphore = Semaphore(permits = 2)
    private val inFlightFileIds = ConcurrentHashMap.newKeySet<String>()
    private val _chunkProgressByPath = MutableStateFlow<Map<String, Float>>(emptyMap())

    fun observeUploadProgress(): Flow<Map<String, Float>> = combine(
        telegramClient.uploadProgressByPath,
        _chunkProgressByPath
    ) { rawProgress, chunkProgress ->
        rawProgress + chunkProgress
    }

    fun startConnectionObserver(ownerKey: String) {
        scope.launch {
            telegramClient.connectionState.collect { state ->
                if (state == TdConnectionState.READY && isAutoBackupEnabled()) {
                    flushPendingQueue(ownerKey = ownerKey, includeManualRetries = false)
                }
            }
        }
    }

    fun observeQueueSummary(ownerKey: String): Flow<SyncQueueSummary> = combine(
        localDataSource.observeFiles(ownerKey),
        observeUploadProgress()
    ) { files, activeProgress ->
        val synced = files.count { it.syncStatus == SyncStatus.SYNCED.name }
        val pending = files.count { it.syncStatus == SyncStatus.PENDING.name || it.syncStatus == SyncStatus.LOCAL_ONLY.name }
        val failed = files.filter { it.syncStatus == SyncStatus.ERROR.name }
        val chunked = files.count { it.chunkCount > 1 }
        SyncQueueSummary(
            totalFiles = files.size,
            syncedCount = synced,
            pendingCount = pending,
            failedCount = failed.size,
            activeUploadsCount = activeProgress.size,
            chunkedFilesCount = chunked,
            lastError = failed.firstOrNull { !it.lastSyncError.isNullOrBlank() }?.lastSyncError
        )
    }

    fun enqueueUpload(fileId: String) {
        scope.launch {
            syncFileById(fileId = fileId, resetRetryCounter = false)
        }
    }

    suspend fun flushPendingQueue(
        ownerKey: String,
        includeManualRetries: Boolean
    ): Int {
        val unsynced = localDataSource.getUnsyncedFilesOnce(ownerKey)
        var succeeded = 0
        for (entity in unsynced) {
            if (!includeManualRetries && entity.syncStatus == SyncStatus.ERROR.name && entity.syncRetryCount >= MAX_AUTO_RETRIES) {
                continue
            }
            if (!includeManualRetries && entity.syncStatus == SyncStatus.LOCAL_ONLY.name) {
                continue
            }
            val result = syncFileById(entity.id, resetRetryCounter = includeManualRetries)
            if (result.isSuccess) succeeded++
        }
        return succeeded
    }

    suspend fun retryFailedUploads(ownerKey: String): Int {
        val failed = localDataSource.getUnsyncedFilesOnce(ownerKey)
            .filter { it.syncStatus == SyncStatus.ERROR.name }
        var succeeded = 0
        for (entity in failed) {
            val result = syncFileById(entity.id, resetRetryCounter = true)
            if (result.isSuccess) succeeded++
        }
        return succeeded
    }

    suspend fun syncFileById(
        fileId: String,
        resetRetryCounter: Boolean = false
    ): Result<TelegramUploadResult> {
        if (!inFlightFileIds.add(fileId)) {
            return Result.failure(IllegalStateException("Upload already in progress for this file."))
        }
        return try {
            uploadSemaphore.withPermit {
                val entity = localDataSource.getFileById(fileId)
                    ?: return@withPermit Result.failure(IllegalStateException("File record not found in local database."))

                val domainFile = entity.toDomainVaultFile()
                val readableFile = resolvePlainFile(domainFile)
                    ?: run {
                        val err = IllegalStateException("Local file unavailable on disk for upload.")
                        markFailure(entity, domainFile, err, resetRetryCounter)
                        return@withPermit Result.failure(err)
                    }

                val destination = resolveDestinationForFolder(domainFile.folderPath).getOrElse { err ->
                    markFailure(entity, domainFile, err, resetRetryCounter)
                    return@withPermit Result.failure(err)
                }

                val currentRetries = if (resetRetryCounter) 0 else entity.syncRetryCount
                localDataSource.updateFileSyncState(
                    fileId = entity.id,
                    syncStatus = SyncStatus.PENDING.name,
                    retryCount = currentRetries,
                    lastSyncError = null
                )

                val uploadRes = if (FileChunkingEngine.needsChunking(readableFile, maxChunkBytes)) {
                    uploadLargeFileInChunks(entity, domainFile, readableFile, destination)
                } else {
                    val caption = "TeleVault Backup • ${domainFile.folderPath}/${domainFile.name}"
                    telegramClient.uploadFileToVault(
                        file = readableFile,
                        fileCaption = caption,
                        targetChatId = destination.chatId,
                        forumTopicId = destination.forumTopicId
                    )
                }

                uploadRes.fold(
                    onSuccess = { uploaded ->
                        val now = System.currentTimeMillis()
                        val orderedFileIds = uploaded.chunkFileIds.ifEmpty { listOf(uploaded.telegramFileId) }
                        val orderedMessageIds = uploaded.chunkMessageIds.ifEmpty { listOf(uploaded.telegramMessageId) }
                        val encodedChunkFileIds = FileChunkingEngine.encodeChunkIds(orderedFileIds)
                        val encodedChunkMessageIds = FileChunkingEngine.encodeChunkIds(orderedMessageIds)
                        val chunkCount = uploaded.chunkCount.coerceAtLeast(orderedFileIds.size).coerceAtLeast(1)
                        val resolvedChatId = uploaded.targetChatId ?: destination.chatId
                        val resolvedTopicId = uploaded.forumTopicId ?: destination.forumTopicId

                        localDataSource.updateFileSyncState(
                            fileId = entity.id,
                            syncStatus = SyncStatus.SYNCED.name,
                            telegramFileId = uploaded.telegramFileId,
                            telegramMessageId = uploaded.telegramMessageId,
                            telegramChunkFileIds = encodedChunkFileIds,
                            telegramChunkMessageIds = encodedChunkMessageIds,
                            chunkCount = chunkCount,
                            telegramTargetChatId = resolvedChatId,
                            telegramTopicId = resolvedTopicId,
                            retryCount = 0,
                            lastSyncError = null,
                            syncedAtMs = now
                        )
                        val refreshed = localDataSource.getFileById(entity.id) ?: entity.copy(
                            syncStatus = SyncStatus.SYNCED.name,
                            telegramFileId = uploaded.telegramFileId,
                            telegramMessageId = uploaded.telegramMessageId,
                            telegramChunkFileIds = encodedChunkFileIds,
                            telegramChunkMessageIds = encodedChunkMessageIds,
                            chunkCount = chunkCount,
                            telegramTargetChatId = resolvedChatId,
                            telegramTopicId = resolvedTopicId,
                            syncRetryCount = 0,
                            lastSyncError = null,
                            lastSyncedAtEpochMs = now,
                            updatedAtEpochMs = now
                        )
                        onUploadCompleted(domainFile, refreshed, uploaded)
                        Result.success(uploaded)
                    },
                    onFailure = { err ->
                        markFailure(entity, domainFile, err, resetRetryCounter)
                        Result.failure(err)
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Unexpected sync failure for $fileId", e)
            Result.failure(e)
        } finally {
            inFlightFileIds.remove(fileId)
        }
    }

    private suspend fun uploadLargeFileInChunks(
        entity: LocalVaultFileEntity,
        domainFile: VaultFile,
        sourceFile: File,
        destination: VaultUploadDestination
    ): Result<TelegramUploadResult> {
        val jobDir = File(stagingRootDir, "chunk_job_${entity.id}_${System.currentTimeMillis()}")
        val progressKey = sourceFile.absolutePath
        _chunkProgressByPath.update { it + (progressKey to 0.02f) }

        return try {
            val parts = FileChunkingEngine.splitFileToChunks(
                sourceFile = sourceFile,
                stagingDir = jobDir,
                maxChunkBytes = maxChunkBytes
            )
            val uploadedRemoteIds = mutableListOf<String>()
            val uploadedMessageIds = mutableListOf<String>()
            var resolvedChatId = destination.chatId
            var resolvedTopicId = destination.forumTopicId

            for (part in parts) {
                val baseProgress = ((part.index - 1).toFloat() / parts.size.toFloat()).coerceIn(0.05f, 0.95f)
                _chunkProgressByPath.update { it + (progressKey to baseProgress) }

                val partCaption = buildString {
                    append("TeleVault Part ${part.index}/${part.totalParts}")
                    append(" • ${domainFile.folderPath}/${domainFile.name}")
                    append(" • SHA256:${part.sha256.take(12)}")
                }
                val partRes = telegramClient.uploadFileToVault(
                    file = part.file,
                    fileCaption = partCaption,
                    targetChatId = destination.chatId,
                    forumTopicId = destination.forumTopicId
                )
                val uploadedPart = partRes.getOrElse { err ->
                    return Result.failure(
                        IllegalStateException("Part ${part.index}/${part.totalParts} upload failed: ${err.message ?: "Error"}")
                    )
                }
                uploadedRemoteIds += uploadedPart.telegramFileId
                uploadedMessageIds += uploadedPart.telegramMessageId
                resolvedChatId = uploadedPart.targetChatId ?: resolvedChatId
                resolvedTopicId = uploadedPart.forumTopicId ?: resolvedTopicId

                val completedProgress = (part.index.toFloat() / parts.size.toFloat()).coerceIn(0.05f, 0.99f)
                _chunkProgressByPath.update { it + (progressKey to completedProgress) }
            }

            Result.success(
                TelegramUploadResult(
                    telegramFileId = uploadedRemoteIds.first(),
                    telegramMessageId = uploadedMessageIds.first(),
                    detail = "Auto-split & backed up ${domainFile.name} in ${parts.size} parts.",
                    targetChatId = resolvedChatId,
                    forumTopicId = resolvedTopicId,
                    chunkCount = parts.size,
                    chunkFileIds = uploadedRemoteIds,
                    chunkMessageIds = uploadedMessageIds
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _chunkProgressByPath.update { it - progressKey }
            runCatching { jobDir.deleteRecursively() }
        }
    }

    private suspend fun markFailure(
        entity: LocalVaultFileEntity,
        domainFile: VaultFile,
        error: Throwable,
        resetRetryCounter: Boolean
    ) {
        val nextRetry = (if (resetRetryCounter) 0 else entity.syncRetryCount) + 1
        localDataSource.updateFileSyncState(
            fileId = entity.id,
            syncStatus = SyncStatus.ERROR.name,
            retryCount = nextRetry,
            lastSyncError = error.message?.take(240) ?: "Telegram upload failed"
        )
        onUploadFailed(domainFile, error)
    }
}
