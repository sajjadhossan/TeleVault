package com.example.data.sync

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.example.data.local.LocalSyncActivityEntity
import com.example.data.local.LocalVaultFileEntity
import com.example.data.local.OfflineCryptoManager
import com.example.data.local.VaultDatabase
import com.example.data.model.ActivityAction
import com.example.data.model.ActivityStatus
import com.example.data.model.formatFileSize
import com.example.data.telegram.TdAuthState
import com.example.data.telegram.TdLibClientManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * AndroidX WorkManager CoroutineWorker for synchronizing locally stored documents (PDFs,
 * CamScanner-scanned receipts, contracts, multi-page stitched documents) with a specific
 * Telegram cloud chat/supergroup/channel using TDLib.
 *
 * Supports:
 * - One-time opportunist or forced resync of individual or batch documents.
 * - Periodic background sync every N hours (e.g., daily cloud backup).
 * - Multi-part 2GB chunk awareness, offline AES-256 decryption before upload,
 *   and automatic post-upload cleanup of decrypted temporary cache files.
 * - Live progress reporting and notification status via ForegroundInfo.
 */
class TelegramCloudDocumentSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val TAG = "TgDocSyncWorker"
        const val UNIQUE_WORK_PREFIX = "televault_doc_sync_"
        const val TAG_DOCUMENT_SYNC = "televault_document_sync"
        const val NOTIFICATION_CHANNEL_ID = "televault_document_sync_channel"
        const val NOTIFICATION_ID = 8821

        // Input data keys
        const val KEY_TARGET_CHAT_ID = "target_chat_id"
        const val KEY_FORUM_TOPIC_ID = "forum_topic_id"
        const val KEY_CHAT_TITLE = "chat_title"
        const val KEY_FOLDER_PATH = "folder_path"
        const val KEY_DOCUMENT_IDS = "document_ids"
        const val KEY_OWNER_KEY = "owner_key"
        const val KEY_FORCE_RESYNC = "force_resync"

        // Output / Progress keys
        const val KEY_PROGRESS_PERCENT = "progress_percent"
        const val KEY_CURRENT_FILE = "current_file"
        const val KEY_SYNCED_COUNT = "synced_count"
        const val KEY_FAILED_COUNT = "failed_count"
        const val KEY_TOTAL_COUNT = "total_count"
        const val KEY_TOTAL_BYTES = "total_bytes"
        const val KEY_ERROR_MESSAGE = "error_message"

        fun getUniqueWorkName(targetChatId: Long): String = "$UNIQUE_WORK_PREFIX$targetChatId"

        /**
         * Enqueues an immediate one-time background document sync to a specific Telegram chat.
         */
        fun enqueueOneTime(
            context: Context,
            targetChatId: Long,
            forumTopicId: Int? = null,
            chatTitle: String? = null,
            folderPath: String? = "/Scans",
            documentIds: List<String>? = null,
            ownerKey: String? = null,
            forceResync: Boolean = false
        ): UUID {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val dataBuilder = workDataOf(
                KEY_TARGET_CHAT_ID to targetChatId,
                KEY_FORUM_TOPIC_ID to (forumTopicId ?: -1),
                KEY_CHAT_TITLE to (chatTitle ?: "Chat $targetChatId"),
                KEY_FOLDER_PATH to folderPath,
                KEY_DOCUMENT_IDS to documentIds?.toTypedArray(),
                KEY_OWNER_KEY to ownerKey,
                KEY_FORCE_RESYNC to forceResync
            )

            val request = OneTimeWorkRequestBuilder<TelegramCloudDocumentSyncWorker>()
                .setConstraints(constraints)
                .setInputData(dataBuilder)
                .addTag(TAG_DOCUMENT_SYNC)
                .addTag("$TAG_DOCUMENT_SYNC:$targetChatId")
                .build()

            val workName = getUniqueWorkName(targetChatId)
            WorkManager.getInstance(context).enqueueUniqueWork(
                workName,
                ExistingWorkPolicy.REPLACE,
                request
            )
            return request.id
        }

        /**
         * Enqueues a periodic background worker (every [intervalHours] hours, minimum 15 minutes)
         * to sync documents to the specified Telegram chat.
         */
        fun enqueuePeriodic(
            context: Context,
            targetChatId: Long,
            forumTopicId: Int? = null,
            chatTitle: String? = null,
            folderPath: String? = "/Scans",
            intervalHours: Long = 6,
            ownerKey: String? = null,
            requireWifi: Boolean = true
        ): UUID {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (requireWifi) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()

            val dataBuilder = workDataOf(
                KEY_TARGET_CHAT_ID to targetChatId,
                KEY_FORUM_TOPIC_ID to (forumTopicId ?: -1),
                KEY_CHAT_TITLE to (chatTitle ?: "Chat $targetChatId"),
                KEY_FOLDER_PATH to folderPath,
                KEY_OWNER_KEY to ownerKey,
                KEY_FORCE_RESYNC to false
            )

            val repeatHours = intervalHours.coerceAtLeast(1)
            val request = PeriodicWorkRequestBuilder<TelegramCloudDocumentSyncWorker>(
                repeatHours, TimeUnit.HOURS,
                30, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setInputData(dataBuilder)
                .addTag(TAG_DOCUMENT_SYNC)
                .build()

            val workName = "${getUniqueWorkName(targetChatId)}_periodic"
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                workName,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
            return request.id
        }

        /**
         * Cancels background document sync for a specific chat, or all document sync jobs.
         */
        fun cancel(context: Context, targetChatId: Long? = null) {
            val wm = WorkManager.getInstance(context)
            if (targetChatId != null) {
                wm.cancelUniqueWork(getUniqueWorkName(targetChatId))
                wm.cancelUniqueWork("${getUniqueWorkName(targetChatId)}_periodic")
            } else {
                wm.cancelAllWorkByTag(TAG_DOCUMENT_SYNC)
            }
        }

        /**
         * Observes status of a specific WorkManager job.
         */
        fun observeWorkById(context: Context, workId: UUID): Flow<WorkInfo?> {
            return WorkManager.getInstance(context).getWorkInfoByIdFlow(workId)
        }

        /**
         * Observes status of document sync jobs targeting a chat.
         */
        fun observeWorkForChat(context: Context, targetChatId: Long): Flow<List<WorkInfo>> {
            return WorkManager.getInstance(context).getWorkInfosByTagFlow("$TAG_DOCUMENT_SYNC:$targetChatId")
        }
    }

    override suspend fun doWork(): Result {
        val targetChatId = inputData.getLong(KEY_TARGET_CHAT_ID, 0L)
        val rawTopicId = inputData.getInt(KEY_FORUM_TOPIC_ID, -1)
        val forumTopicId = if (rawTopicId > 0) rawTopicId else null
        val chatTitle = inputData.getString(KEY_CHAT_TITLE) ?: "Chat $targetChatId"
        val folderPath = inputData.getString(KEY_FOLDER_PATH)
        val documentIds = inputData.getStringArray(KEY_DOCUMENT_IDS)?.toList()
        val ownerKey = inputData.getString(KEY_OWNER_KEY) ?: "default_vault"
        val forceResync = inputData.getBoolean(KEY_FORCE_RESYNC, false)

        Log.d(TAG, "Starting document cloud sync to chat $targetChatId ($chatTitle), folder: $folderPath")

        val tdLibManager = TdLibClientManager.getInstance(applicationContext)
        tdLibManager.startIfNeeded()

        // Wait up to 10 seconds for TDLib to be ready
        var connectWaitAttempts = 0
        while (tdLibManager.authState.value !is TdAuthState.Ready && connectWaitAttempts < 10) {
            delay(1000L)
            connectWaitAttempts++
        }

        val readyState = tdLibManager.authState.value as? TdAuthState.Ready
        if (readyState == null) {
            Log.w(TAG, "TDLib not connected. Run attempt: $runAttemptCount")
            return if (runAttemptCount < 3) {
                Result.retry()
            } else {
                Result.failure(workDataOf(KEY_ERROR_MESSAGE to "Telegram account not connected or session unavailable."))
            }
        }

        val resolvedChatId = if (targetChatId != 0L) {
            targetChatId
        } else {
            readyState.account.savedMessagesChatId
        }

        val db = VaultDatabase.getInstance(applicationContext)
        val dao = db.vaultDao()
        val crypto = OfflineCryptoManager()

        // 1. Resolve candidate documents to sync
        val candidateFiles: List<LocalVaultFileEntity> = if (!documentIds.isNullOrEmpty()) {
            documentIds.mapNotNull { dao.getFileById(it) }
        } else {
            val allFiles = dao.getFilesForUserOnce(ownerKey)
            allFiles.filter { file ->
                val isDoc = (folderPath != null && file.folderPath.equals(folderPath, ignoreCase = true)) ||
                    file.folderPath.startsWith("/Scans") ||
                    file.category.equals("DOCUMENT", ignoreCase = true) ||
                    file.category.equals("PDF", ignoreCase = true) ||
                    file.name.endsWith(".pdf", ignoreCase = true)

                val needsSync = forceResync ||
                    file.syncStatus != "SYNCED" ||
                    file.telegramTargetChatId != resolvedChatId

                isDoc && needsSync
            }
        }

        val totalCount = candidateFiles.size
        Log.d(TAG, "Found $totalCount candidate document(s) for cloud sync.")

        if (totalCount == 0) {
            return Result.success(
                workDataOf(
                    KEY_TOTAL_COUNT to 0,
                    KEY_SYNCED_COUNT to 0,
                    KEY_FAILED_COUNT to 0,
                    KEY_TOTAL_BYTES to 0L
                )
            )
        }

        // Show foreground notification if possible
        runCatching {
            setForeground(createForegroundInfo(0, totalCount, "Preparing documents for $chatTitle…"))
        }

        var syncedCount = 0
        var failedCount = 0
        var totalBytes = 0L
        var lastErrorMessage: String? = null

        // 2. Loop through documents and upload via TDLib
        for ((index, fileEntity) in candidateFiles.withIndex()) {
            val currentProgress = ((index.toFloat() / totalCount.toFloat()) * 100f).toInt()
            setProgress(
                workDataOf(
                    KEY_TOTAL_COUNT to totalCount,
                    KEY_SYNCED_COUNT to syncedCount,
                    KEY_FAILED_COUNT to failedCount,
                    KEY_CURRENT_FILE to fileEntity.name,
                    KEY_PROGRESS_PERCENT to currentProgress
                )
            )
            runCatching {
                setForeground(createForegroundInfo(index + 1, totalCount, fileEntity.name))
            }

            // Resolve file on disk
            val diskFile = resolveDiskFile(fileEntity)
            if (diskFile == null || !diskFile.exists() || diskFile.length() == 0L) {
                Log.e(TAG, "Local file not found on disk for ${fileEntity.name}")
                dao.updateFileSyncState(
                    fileId = fileEntity.id,
                    syncStatus = "ERROR",
                    telegramFileId = null,
                    telegramMessageId = null,
                    telegramChunkFileIds = null,
                    telegramChunkMessageIds = null,
                    chunkCount = null,
                    telegramTargetChatId = resolvedChatId,
                    telegramTopicId = forumTopicId,
                    retryCount = fileEntity.syncRetryCount + 1,
                    lastSyncError = "File missing on device storage",
                    syncedAtMs = null
                )
                failedCount++
                continue
            }

            // Decrypt if locally encrypted with AES-256
            var tempDecryptedFile: File? = null
            val uploadTargetFile: File = if (fileEntity.encryptedLocal) {
                try {
                    val temp = File(applicationContext.cacheDir, "sync_dec_${UUID.randomUUID()}_${fileEntity.name}")
                    crypto.decryptFileToTemp(diskFile, temp)
                    tempDecryptedFile = temp
                    temp
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to decrypt local file ${fileEntity.name}", e)
                    dao.updateFileSyncState(
                        fileId = fileEntity.id,
                        syncStatus = "ERROR",
                        telegramFileId = null,
                        telegramMessageId = null,
                        telegramChunkFileIds = null,
                        telegramChunkMessageIds = null,
                        chunkCount = null,
                        telegramTargetChatId = resolvedChatId,
                        telegramTopicId = forumTopicId,
                        retryCount = fileEntity.syncRetryCount + 1,
                        lastSyncError = "Decryption error: ${e.localizedMessage}",
                        syncedAtMs = null
                    )
                    failedCount++
                    continue
                }
            } else {
                diskFile
            }

            // Document caption for Telegram
            val caption = buildString {
                append("[TeleVault Document] ")
                append(fileEntity.name)
                append("\nSize: ")
                append(formatFileSize(fileEntity.sizeBytes))
                if (fileEntity.folderPath.isNotBlank()) {
                    append(" • Folder: ")
                    append(fileEntity.folderPath)
                }
                fileEntity.sha256Hash?.takeIf { it.isNotBlank() }?.let { hash ->
                    append("\nSHA-256: ")
                    append(hash.take(16))
                }
            }

            val uploadResult = tdLibManager.uploadFileToVault(
                file = uploadTargetFile,
                fileCaption = caption,
                targetChatId = resolvedChatId,
                forumTopicId = forumTopicId
            )

            // Always delete decrypted temp cache file after upload
            tempDecryptedFile?.delete()

            uploadResult.fold(
                onSuccess = { res ->
                    dao.updateFileSyncState(
                        fileId = fileEntity.id,
                        syncStatus = "SYNCED",
                        telegramFileId = res.telegramFileId,
                        telegramMessageId = res.telegramMessageId,
                        telegramChunkFileIds = res.chunkFileIds.joinToString(","),
                        telegramChunkMessageIds = res.chunkMessageIds.joinToString(","),
                        chunkCount = res.chunkCount,
                        telegramTargetChatId = resolvedChatId,
                        telegramTopicId = forumTopicId,
                        retryCount = 0,
                        lastSyncError = null,
                        syncedAtMs = System.currentTimeMillis()
                    )

                    dao.insertActivity(
                        LocalSyncActivityEntity(
                            id = UUID.randomUUID().toString(),
                            userId = fileEntity.userId,
                            actionType = ActivityAction.UPLOAD_TELEGRAM.name,
                            summary = "Synced document ${fileEntity.name} to Telegram $chatTitle",
                            status = ActivityStatus.COMPLETED.name,
                            bytesProcessed = fileEntity.sizeBytes,
                            createdAtEpochMs = System.currentTimeMillis()
                        )
                    )

                    syncedCount++
                    totalBytes += fileEntity.sizeBytes
                    Log.d(TAG, "Successfully synced ${fileEntity.name} to chat $resolvedChatId")
                },
                onFailure = { err ->
                    val errMsg = err.localizedMessage ?: "Upload failed"
                    lastErrorMessage = errMsg
                    dao.updateFileSyncState(
                        fileId = fileEntity.id,
                        syncStatus = "ERROR",
                        telegramFileId = null,
                        telegramMessageId = null,
                        telegramChunkFileIds = null,
                        telegramChunkMessageIds = null,
                        chunkCount = null,
                        telegramTargetChatId = resolvedChatId,
                        telegramTopicId = forumTopicId,
                        retryCount = fileEntity.syncRetryCount + 1,
                        lastSyncError = errMsg,
                        syncedAtMs = null
                    )

                    dao.insertActivity(
                        LocalSyncActivityEntity(
                            id = UUID.randomUUID().toString(),
                            userId = fileEntity.userId,
                            actionType = ActivityAction.UPLOAD_TELEGRAM.name,
                            summary = "Failed syncing ${fileEntity.name} to $chatTitle: $errMsg",
                            status = ActivityStatus.FAILED.name,
                            bytesProcessed = 0L,
                            createdAtEpochMs = System.currentTimeMillis()
                        )
                    )

                    failedCount++
                    Log.e(TAG, "Failed syncing ${fileEntity.name} to chat $resolvedChatId", err)
                }
            )
        }

        // Final progress state
        setProgress(
            workDataOf(
                KEY_TOTAL_COUNT to totalCount,
                KEY_SYNCED_COUNT to syncedCount,
                KEY_FAILED_COUNT to failedCount,
                KEY_PROGRESS_PERCENT to 100
            )
        )

        return if (syncedCount > 0 || failedCount == 0) {
            Result.success(
                workDataOf(
                    KEY_TOTAL_COUNT to totalCount,
                    KEY_SYNCED_COUNT to syncedCount,
                    KEY_FAILED_COUNT to failedCount,
                    KEY_TOTAL_BYTES to totalBytes,
                    KEY_ERROR_MESSAGE to (lastErrorMessage ?: "")
                )
            )
        } else {
            if (runAttemptCount < 2) {
                Result.retry()
            } else {
                Result.failure(
                    workDataOf(
                        KEY_TOTAL_COUNT to totalCount,
                        KEY_SYNCED_COUNT to syncedCount,
                        KEY_FAILED_COUNT to failedCount,
                        KEY_ERROR_MESSAGE to (lastErrorMessage ?: "All document uploads failed.")
                    )
                )
            }
        }
    }

    private fun resolveDiskFile(fileEntity: LocalVaultFileEntity): File? {
        val path = fileEntity.localPath
        if (!path.isNullOrBlank()) {
            val direct = File(path)
            if (direct.exists()) return direct
        }

        // Fallback checks inside vault storage directories
        val baseVault = File(applicationContext.filesDir, "vault_storage")
        val scanFolder = File(baseVault, "Scans")
        val candidateInScans = File(scanFolder, fileEntity.name)
        if (candidateInScans.exists()) return candidateInScans

        val relativeCandidate = File(baseVault, fileEntity.folderPath.trimStart('/') + "/" + fileEntity.name)
        if (relativeCandidate.exists()) return relativeCandidate

        return null
    }

    private fun createForegroundInfo(current: Int, total: Int, fileName: String): ForegroundInfo {
        createNotificationChannelIfNeeded()

        val contentText = if (total > 0) {
            "Uploading ($current/$total): $fileName"
        } else {
            fileName
        }

        val notification = NotificationCompat.Builder(applicationContext, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("TeleVault Document Sync")
            .setContentText(contentText)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setProgress(total.coerceAtLeast(1), current.coerceAtLeast(0), total <= 0)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (nm != null && nm.getNotificationChannel(NOTIFICATION_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    "Document Cloud Sync",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Notifies when documents and scans are synchronizing to Telegram cloud."
                }
                nm.createNotificationChannel(channel)
            }
        }
    }
}
