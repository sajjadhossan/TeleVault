package com.example.data.sync

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.LocalSyncActivityEntity
import com.example.data.local.LocalVaultFileEntity
import com.example.data.local.OfflineCryptoManager
import com.example.data.local.VaultDatabase
import com.example.data.local.VaultDestinationMode
import com.example.data.local.VaultPreferences
import com.example.data.model.ActivityAction
import com.example.data.model.ActivityStatus
import com.example.data.model.formatFileSize
import com.example.data.telegram.TdAuthState
import com.example.data.telegram.TdLibClientManager
import com.example.data.telegram.TelegramAccountInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID

sealed interface TelegramSyncState {
    data object Idle : TelegramSyncState
    data object Connecting : TelegramSyncState
    data class Syncing(
        val currentFileName: String,
        val currentIndex: Int,
        val totalCount: Int,
        val progressPercent: Float,
        val targetChatTitle: String
    ) : TelegramSyncState
    data class Success(
        val syncedCount: Int,
        val failedCount: Int,
        val message: String
    ) : TelegramSyncState
    data class Error(val message: String) : TelegramSyncState
}

/**
 * Android Foreground Service with foregroundServiceType="dataSync" (Play Store & Android 14+ compliant).
 * Performs reliable, background file synchronization of local documents and vault files
 * to Telegram Saved Messages or a Dedicated Private Group using TDLib (MTProto).
 */
class TelegramFileSyncService : Service() {

    companion object {
        private const val TAG = "TgFileSyncService"
        const val CHANNEL_ID = "televault_file_sync_channel"
        const val NOTIFICATION_ID = 50501
        const val COMPLETION_NOTIFICATION_ID = 50502

        const val ACTION_START_SYNC = "com.example.televault.action.START_TELEGRAM_SYNC"
        const val ACTION_STOP_SYNC = "com.example.televault.action.STOP_TELEGRAM_SYNC"
        const val EXTRA_CHAT_ID = "extra_chat_id"
        const val EXTRA_TOPIC_ID = "extra_topic_id"
        const val EXTRA_FILE_ID = "extra_file_id"
        const val EXTRA_FOLDER_PATH = "extra_folder_path"
        const val EXTRA_FORCE_ALL = "extra_force_all"

        private val _syncState = MutableStateFlow<TelegramSyncState>(TelegramSyncState.Idle)
        val syncState: StateFlow<TelegramSyncState> = _syncState.asStateFlow()

        fun start(
            context: Context,
            chatId: Long? = null,
            topicId: Int? = null,
            fileId: String? = null,
            folderPath: String? = null,
            forceAll: Boolean = false
        ) {
            val intent = Intent(context, TelegramFileSyncService::class.java).apply {
                action = ACTION_START_SYNC
                if (chatId != null) putExtra(EXTRA_CHAT_ID, chatId)
                if (topicId != null) putExtra(EXTRA_TOPIC_ID, topicId)
                if (fileId != null) putExtra(EXTRA_FILE_ID, fileId)
                if (folderPath != null) putExtra(EXTRA_FOLDER_PATH, folderPath)
                putExtra(EXTRA_FORCE_ALL, forceAll)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, TelegramFileSyncService::class.java).apply {
                action = ACTION_STOP_SYNC
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var notificationManager: NotificationManager
    private val cryptoManager = OfflineCryptoManager()
    private var syncJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SYNC -> {
                Log.d(TAG, "Received ACTION_STOP_SYNC")
                cancelSyncAndStop()
                return START_NOT_STICKY
            }
            ACTION_START_SYNC, null -> {
                val chatId = intent?.getLongExtra(EXTRA_CHAT_ID, -1L)?.takeIf { it != -1L }
                val topicId = intent?.getIntExtra(EXTRA_TOPIC_ID, -1)?.takeIf { it != -1 }
                val fileId = intent?.getStringExtra(EXTRA_FILE_ID)
                val folderPath = intent?.getStringExtra(EXTRA_FOLDER_PATH)
                val forceAll = intent?.getBooleanExtra(EXTRA_FORCE_ALL, false) ?: false

                startForeground(NOTIFICATION_ID, buildSyncNotification("Initializing Telegram sync…", 0, 0))
                launchSync(chatId, topicId, fileId, folderPath, forceAll)
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        syncJob?.cancel()
        serviceScope.launch {
            if (_syncState.value is TelegramSyncState.Syncing || _syncState.value is TelegramSyncState.Connecting) {
                _syncState.value = TelegramSyncState.Idle
            }
        }
        super.onDestroy()
    }

    private fun launchSync(
        requestedChatId: Long?,
        requestedTopicId: Int?,
        singleFileId: String?,
        folderFilter: String?,
        forceAll: Boolean
    ) {
        syncJob?.cancel()
        syncJob = serviceScope.launch {
            try {
                performSync(requestedChatId, requestedTopicId, singleFileId, folderFilter, forceAll)
            } catch (ce: CancellationException) {
                Log.d(TAG, "Sync cancelled by user or timeout")
                _syncState.value = TelegramSyncState.Idle
            } catch (t: Throwable) {
                Log.e(TAG, "Error in Telegram sync service", t)
                _syncState.value = TelegramSyncState.Error(t.localizedMessage ?: "Sync interrupted.")
            } finally {
                stopForegroundSafely()
                stopSelf()
            }
        }
    }

    private suspend fun performSync(
        requestedChatId: Long?,
        requestedTopicId: Int?,
        singleFileId: String?,
        folderFilter: String?,
        forceAll: Boolean
    ) {
        _syncState.value = TelegramSyncState.Connecting
        updateForegroundNotification("Connecting to Telegram…", 0, 0)

        val tdLibManager = TdLibClientManager.getInstance(applicationContext)
        val database = VaultDatabase.getInstance(applicationContext)
        val dao = database.vaultDao()
        val preferences = VaultPreferences(applicationContext)

        // 1. Ensure TDLib is initialized and authenticated
        tdLibManager.startIfNeeded()
        var readyAccount: TelegramAccountInfo? = null
        withTimeoutOrNull(15000L) {
            while (true) {
                val current = tdLibManager.authState.value
                if (current is TdAuthState.Ready) {
                    readyAccount = current.account
                    return@withTimeoutOrNull
                }
                if (current is TdAuthState.Error || current is TdAuthState.MissingApiCredentials) {
                    return@withTimeoutOrNull
                }
                delay(350L)
            }
        }

        if (readyAccount == null) {
            val errMsg = "Telegram is not connected. Sign in via the Telegram Login screen first."
            _syncState.value = TelegramSyncState.Error(errMsg)
            updateForegroundNotification(errMsg, 0, 0, isOngoing = false)
            return
        }

        // 2. Resolve destination Telegram Chat & Topic
        val targetChatId: Long
        val chatTitle: String
        val topicId: Int?

        if (requestedChatId != null && requestedChatId != 0L) {
            targetChatId = requestedChatId
            chatTitle = "Telegram Chat $requestedChatId"
            topicId = requestedTopicId
        } else {
            val destinationMode = preferences.getVaultDestinationMode()
            if (destinationMode == VaultDestinationMode.PRIVATE_GROUP) {
                val groupTitle = preferences.getPrivateVaultChatTitle()
                val cachedGroupId = preferences.getPrivateVaultChatId()
                val ensureGroupResult = tdLibManager.ensurePrivateVaultGroup(groupTitle, cachedGroupId)
                if (ensureGroupResult.isSuccess) {
                    val groupInfo = ensureGroupResult.getOrThrow()
                    targetChatId = groupInfo.chatId
                    chatTitle = groupInfo.title
                    preferences.savePrivateVaultGroup(groupInfo.chatId, groupInfo.title)
                    topicId = requestedTopicId
                } else {
                    targetChatId = readyAccount.savedMessagesChatId
                    chatTitle = "Saved Messages"
                    topicId = null
                }
            } else {
                targetChatId = readyAccount.savedMessagesChatId
                chatTitle = "Saved Messages"
                topicId = null
            }
        }

        // 3. Collect target files to synchronize
        val filesToSync: List<LocalVaultFileEntity> = if (!singleFileId.isNullOrBlank()) {
            dao.getFileById(singleFileId)?.let { listOf(it) } ?: emptyList()
        } else {
            val unsynced = dao.getUnsyncedFilesOnce(readyAccount.ownerKey)
            val filtered = if (!folderFilter.isNullOrBlank()) {
                unsynced.filter { it.folderPath.equals(folderFilter, ignoreCase = true) }
            } else {
                unsynced
            }
            if (filtered.isEmpty() && forceAll) {
                dao.getFilesForUserOnce(readyAccount.ownerKey)
            } else {
                filtered
            }
        }

        if (filesToSync.isEmpty()) {
            val emptyMsg = "All files are currently synchronized with Telegram $chatTitle."
            _syncState.value = TelegramSyncState.Success(0, 0, emptyMsg)
            Log.d(TAG, emptyMsg)
            return
        }

        val totalCount = filesToSync.size
        var syncedCount = 0
        var failedCount = 0

        Log.d(TAG, "Starting sync of $totalCount files to Telegram $chatTitle ($targetChatId)")

        for ((index, fileEntity) in filesToSync.withIndex()) {
            val currentIndex = index + 1
            val progressPercent = (index.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)

            _syncState.value = TelegramSyncState.Syncing(
                currentFileName = fileEntity.name,
                currentIndex = currentIndex,
                totalCount = totalCount,
                progressPercent = progressPercent,
                targetChatTitle = chatTitle
            )

            updateForegroundNotification(
                message = "[$currentIndex/$totalCount] Syncing ${fileEntity.name} to $chatTitle",
                current = currentIndex,
                total = totalCount
            )

            val diskFile = resolveDiskFile(fileEntity)
            if (diskFile == null || !diskFile.exists() || !diskFile.canRead()) {
                Log.w(TAG, "Local file missing or unreadable: ${fileEntity.name}")
                dao.updateFileSyncState(
                    fileId = fileEntity.id,
                    syncStatus = "ERROR",
                    telegramFileId = null,
                    telegramMessageId = null,
                    telegramChunkFileIds = null,
                    telegramChunkMessageIds = null,
                    chunkCount = null,
                    telegramTargetChatId = targetChatId,
                    telegramTopicId = topicId,
                    retryCount = fileEntity.syncRetryCount + 1,
                    lastSyncError = "File missing on device storage",
                    syncedAtMs = null
                )
                failedCount++
                continue
            }

            // Handle AES-256 decrypted temporary cache if encrypted
            var tempDecryptedFile: File? = null
            val uploadTargetFile: File = if (fileEntity.encryptedLocal) {
                try {
                    val temp = File(applicationContext.cacheDir, "sync_svc_dec_${UUID.randomUUID()}_${fileEntity.name}")
                    cryptoManager.decryptFileToTemp(diskFile, temp)
                    tempDecryptedFile = temp
                    temp
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to decrypt ${fileEntity.name}", e)
                    dao.updateFileSyncState(
                        fileId = fileEntity.id,
                        syncStatus = "ERROR",
                        telegramFileId = null,
                        telegramMessageId = null,
                        telegramChunkFileIds = null,
                        telegramChunkMessageIds = null,
                        chunkCount = null,
                        telegramTargetChatId = targetChatId,
                        telegramTopicId = topicId,
                        retryCount = fileEntity.syncRetryCount + 1,
                        lastSyncError = "Decryption failed: ${e.localizedMessage}",
                        syncedAtMs = null
                    )
                    failedCount++
                    continue
                }
            } else {
                diskFile
            }

            // Compose Telegram caption
            val caption = buildString {
                append("[TeleVault] ")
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
                targetChatId = targetChatId,
                forumTopicId = topicId
            )

            // Clean up temporary decrypted file immediately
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
                        telegramTargetChatId = targetChatId,
                        telegramTopicId = topicId,
                        retryCount = 0,
                        lastSyncError = null,
                        syncedAtMs = System.currentTimeMillis()
                    )

                    dao.insertActivity(
                        LocalSyncActivityEntity(
                            id = UUID.randomUUID().toString(),
                            userId = fileEntity.userId,
                            actionType = ActivityAction.UPLOAD_TELEGRAM.name,
                            summary = "Synced ${fileEntity.name} to Telegram $chatTitle",
                            status = ActivityStatus.COMPLETED.name,
                            bytesProcessed = fileEntity.sizeBytes,
                            createdAtEpochMs = System.currentTimeMillis()
                        )
                    )

                    syncedCount++
                    Log.d(TAG, "Successfully synced ${fileEntity.name} to chat $targetChatId")
                },
                onFailure = { err ->
                    val errMsg = err.localizedMessage ?: "Upload failed"
                    dao.updateFileSyncState(
                        fileId = fileEntity.id,
                        syncStatus = "ERROR",
                        telegramFileId = null,
                        telegramMessageId = null,
                        telegramChunkFileIds = null,
                        telegramChunkMessageIds = null,
                        chunkCount = null,
                        telegramTargetChatId = targetChatId,
                        telegramTopicId = topicId,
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
                    Log.e(TAG, "Failed syncing ${fileEntity.name}", err)
                }
            )
        }

        // Completion state & persistent completion notification
        val summaryMsg = "Completed: $syncedCount synced, $failedCount failed to $chatTitle."
        _syncState.value = TelegramSyncState.Success(syncedCount, failedCount, summaryMsg)
        showCompletionNotification(summaryMsg, syncedCount > 0)
    }

    private fun cancelSyncAndStop() {
        syncJob?.cancel()
        _syncState.value = TelegramSyncState.Idle
        stopForegroundSafely()
        stopSelf()
    }

    private fun stopForegroundSafely() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    private fun buildSyncNotification(message: String, current: Int, total: Int, isOngoing: Boolean = true): Notification {
        val appIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            appIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, TelegramFileSyncService::class.java).apply {
            action = ACTION_STOP_SYNC
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_cloud_sync_service)
            .setContentTitle("TeleVault Telegram Sync")
            .setContentText(message)
            .setContentIntent(contentPendingIntent)
            .setOngoing(isOngoing)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (total > 0) {
            builder.setProgress(total, current, false)
        } else {
            builder.setProgress(0, 0, true)
        }

        if (isOngoing) {
            builder.addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Cancel Sync",
                stopPendingIntent
            )
        }

        return builder.build()
    }

    private fun updateForegroundNotification(message: String, current: Int, total: Int, isOngoing: Boolean = true) {
        notificationManager.notify(NOTIFICATION_ID, buildSyncNotification(message, current, total, isOngoing))
    }

    private fun showCompletionNotification(message: String, hasSuccess: Boolean) {
        val appIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            2,
            appIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_cloud_sync_service)
            .setContentTitle(if (hasSuccess) "Telegram Backup Complete" else "Telegram Sync Finished")
            .setContentText(message)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        notificationManager.notify(COMPLETION_NOTIFICATION_ID, notif)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Telegram File Sync",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows live background synchronization progress with Telegram Saved Messages and Private Group"
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun resolveDiskFile(fileEntity: LocalVaultFileEntity): File? {
        val path = fileEntity.localPath
        if (!path.isNullOrBlank()) {
            val direct = File(path)
            if (direct.exists()) return direct
        }

        val baseVault = File(applicationContext.filesDir, "vault_storage")
        val scanFolder = File(baseVault, "Scans")
        val candidateInScans = File(scanFolder, fileEntity.name)
        if (candidateInScans.exists()) return candidateInScans

        val relativeCandidate = File(baseVault, fileEntity.folderPath.trimStart('/') + "/" + fileEntity.name)
        if (relativeCandidate.exists()) return relativeCandidate

        return null
    }
}
