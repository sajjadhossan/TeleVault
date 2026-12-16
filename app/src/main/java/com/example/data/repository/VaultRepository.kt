package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.local.LocalSyncActivityEntity
import com.example.data.local.LocalVaultDataSource
import com.example.data.local.LocalVaultFileEntity
import com.example.data.local.LocalVaultFolderEntity
import com.example.data.local.OfflineCryptoManager
import com.example.data.local.VaultDestinationMode
import com.example.data.local.VaultPreferences
import com.example.data.local.VaultSecurityPrefs
import com.example.data.local.toDomainVaultFile
import com.example.data.model.ActivityAction
import com.example.data.model.ActivityStatus
import com.example.data.model.FileCategory
import com.example.data.model.FolderAccent
import com.example.data.model.FolderBackupProgress
import com.example.data.model.PhoneBackupSummary
import com.example.data.model.StorageUsageReport
import com.example.data.model.SyncActivity
import com.example.data.model.SyncStatus
import com.example.data.model.TransferTask
import com.example.data.model.VaultFile
import com.example.data.model.VaultFolder
import com.example.data.model.formatFileSize
import com.example.data.telegram.CloudStreamProgress
import com.example.data.telegram.TelegramAccountInfo
import com.example.data.telegram.TelegramChatTarget
import com.example.data.telegram.TelegramFileSyncClient
import com.example.data.telegram.TelegramVaultGroupInfo
import com.example.data.transfer.TransferManager
import com.example.domain.FileChunkingEngine
import com.example.domain.FileScannerEngine
import com.example.domain.ScannedFileCandidate
import com.example.domain.TelegramBackupIndexParser
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import androidx.work.WorkInfo
import com.example.data.sync.TelegramCloudDocumentSyncWorker
import com.example.data.sync.TelegramFileSyncService
import java.io.File
import java.util.UUID

/**
 * Clean Repository Pattern contract unifying Room local file storage,
 * TDLib Telegram Saved Messages upload/restore sync, and optional Firestore metadata mirroring.
 */
interface VaultStorageRepository {
    val securityPrefs: Flow<VaultSecurityPrefs>

    fun observeLocalFiles(): Flow<List<LocalVaultFileEntity>>
    fun observeLocalFiles(includeSecret: Boolean): Flow<List<LocalVaultFileEntity>>
    fun observeLocalFolders(): Flow<List<LocalVaultFolderEntity>>
    fun observeLocalFolders(includeSecret: Boolean): Flow<List<LocalVaultFolderEntity>>
    fun searchFilesWithSnippets(query: String, includeSecret: Boolean = true): Flow<List<LocalVaultFileEntity>>
    fun observeLocalActivities(): Flow<List<SyncActivity>>
    fun observeSyncQueueSummary(): Flow<SyncQueueSummary>

    fun observeOptionalCloudFolders(firebaseUid: String?): Flow<List<VaultFolder>>
    fun observeOptionalCloudFiles(firebaseUid: String?): Flow<List<VaultFile>>
    fun observeOptionalCloudActivities(firebaseUid: String?): Flow<List<SyncActivity>>

    suspend fun ensureUserVaultInitialized(): Result<Unit>
    suspend fun syncVaultMetadataToFirestore(): Result<Unit>
    suspend fun createFolder(name: String, parentPath: String, accent: FolderAccent, isSecret: Boolean = false): Result<String>
    suspend fun moveFileToFolder(fileId: String, targetFolderPath: String): Result<Unit>
    suspend fun moveFilesToFolder(fileIds: List<String>, targetFolderPath: String): Result<Int>
    suspend fun toggleSecretFile(fileId: String, isSecret: Boolean): Result<Unit>
    suspend fun toggleSecretFolder(folderId: String, isSecret: Boolean): Result<Unit>
    suspend fun updateFileSnippet(fileId: String, snippet: String): Result<Unit>
    suspend fun updateFileTags(fileId: String, tags: List<String>): Result<Unit>
    suspend fun bindFolderToTopic(folderFullPath: String, topicId: Int?, topicName: String?): Result<Unit>
    suspend fun setBiometricLockEnabled(enabled: Boolean)
    suspend fun registerScannedOrCreatedFile(
        candidate: ScannedFileCandidate,
        actionForLog: ActivityAction? = null,
        offlinePinned: Boolean = true,
        triggerAutoBackup: Boolean = true
    ): Result<VaultFile>

    suspend fun scanAndSyncLocalVault(): Result<Int>
    suspend fun scanSafFolderTree(treeUri: Uri): Result<Int>
    suspend fun importPickedUris(uris: List<Uri>, currentFolderPath: String): Result<Int>
    suspend fun syncFileToTelegram(file: VaultFile): Result<String>
    suspend fun syncPendingQueueNow(): Int
    suspend fun retryFailedUploads(): Int
    suspend fun toggleOfflineEncryption(file: VaultFile): Result<Boolean>
    suspend fun resolveReadableFile(file: VaultFile): File?
    suspend fun renameOrMoveFile(file: VaultFile, newName: String, newFolderPath: String): Result<Unit>
    suspend fun deleteFile(file: VaultFile): Result<Unit>
    fun observeTrashFiles(): Flow<List<VaultFile>>
    suspend fun moveFileToTrash(fileId: String): Result<Unit>
    suspend fun restoreFileFromTrash(fileId: String): Result<Unit>
    suspend fun permanentlyDeleteFile(fileId: String): Result<Unit>
    suspend fun emptyTrash(): Result<Unit>
    suspend fun configureOfflinePin(pin: String, enabled: Boolean): Result<Unit>
    suspend fun setAutoBackupToTelegram(enabled: Boolean)
    suspend fun setVaultDestinationMode(mode: VaultDestinationMode)
    suspend fun ensurePrivateVaultGroupReady(customTitle: String? = null): Result<TelegramVaultGroupInfo>
    suspend fun loadShareableTelegramChats(): Result<List<TelegramChatTarget>>
    suspend fun shareFileToTelegramChat(
        file: VaultFile,
        targetChat: TelegramChatTarget,
        hideForwardHeader: Boolean = false
    ): Result<String>
    suspend fun restoreIndexFromTelegramCloud(): Result<CloudRestoreReport>
    suspend fun getLocalFileCount(): Int
    suspend fun setDarkThemeOverride(dark: Boolean?)
    suspend fun logSyncActivity(
        action: ActivityAction,
        summary: String,
        status: ActivityStatus,
        bytesProcessed: Long
    ): Result<Unit>

    // Background Transfers (Task 4)
    fun observeTransferTasks(): Flow<List<TransferTask>>
    fun observeActiveTransfers(): Flow<List<TransferTask>>
    suspend fun enqueueUploadTransfer(file: VaultFile): String
    suspend fun downloadFileToDevice(file: VaultFile): String
    suspend fun cancelTransfer(taskId: String)
    suspend fun retryTransfer(taskId: String)
    suspend fun clearCompletedTransfers()

    // Storage Optimizer & Offline Cache Manager (Task 5)
    suspend fun analyzeStorageUsage(): StorageUsageReport
    suspend fun freeUpStorageSpace(
        targetFileIds: List<String>? = null,
        preservePinned: Boolean = true,
        targetCategory: FileCategory? = null
    ): Result<Int>
    suspend fun setFileOfflinePinned(fileId: String, pinned: Boolean): Result<Unit>

    // Cloud Video & Audio Streaming (Task 6)
    fun streamMediaFile(file: VaultFile): Flow<CloudStreamProgress>

    // Full Phone Auto-Backup & Folder Hub
    fun observeFolderBackupProgress(): Flow<List<FolderBackupProgress>>
    fun observePhoneBackupSummary(): Flow<PhoneBackupSummary>
    suspend fun queueFolderBackup(folderFullPath: String): Result<Int>
    suspend fun queueEntirePhoneBackup(): Result<Int>
    suspend fun setAutoDeleteAfterBackup(enabled: Boolean)
    suspend fun setIncludeHiddenFolders(enabled: Boolean)
    val permittedAutoDeleteFolders: Flow<Set<String>>
    suspend fun setFolderAutoDeletePermission(folderPath: String, permitted: Boolean)
    val autoBackupEnabledFolders: Flow<Set<String>>
    suspend fun setFolderAutoBackupEnabled(folderPath: String, enabled: Boolean)
    suspend fun isFolderAutoBackupEnabled(folderPath: String): Boolean

    // Background Document Cloud Sync (WorkManager + TDLib)
    fun scheduleDocumentSyncToTelegramChat(
        targetChatId: Long,
        forumTopicId: Int? = null,
        chatTitle: String? = null,
        folderPath: String? = "/Scans",
        documentIds: List<String>? = null,
        forceResync: Boolean = false
    ): UUID

    fun schedulePeriodicDocumentSyncToTelegramChat(
        targetChatId: Long,
        forumTopicId: Int? = null,
        chatTitle: String? = null,
        folderPath: String? = "/Scans",
        intervalHours: Long = 6,
        requireWifi: Boolean = true
    ): UUID

    fun cancelDocumentSync(targetChatId: Long? = null)
    fun observeDocumentSyncWork(workId: UUID): Flow<WorkInfo?>
    fun observeDocumentSyncForChat(targetChatId: Long): Flow<List<WorkInfo>>

    // Telegram Foreground File Sync Service (TDLib)
    fun startTelegramFileSyncService(
        targetChatId: Long? = null,
        topicId: Int? = null,
        fileId: String? = null,
        folderPath: String? = null,
        forceAll: Boolean = false
    )
    fun stopTelegramFileSyncService()
}

data class CloudRestoreReport(
    val restoredFiles: Int,
    val restoredFolders: Int,
    val skippedExisting: Int,
    val scannedMessages: Int
)

class VaultRepository(
    private val db: FirebaseFirestore?,
    private val localDataSource: LocalVaultDataSource,
    private val preferences: VaultPreferences,
    val scannerEngine: FileScannerEngine,
    val telegramSyncClient: TelegramFileSyncClient,
    val cryptoManager: OfflineCryptoManager,
    private val appContext: Context,
    private val telegramAccount: TelegramAccountInfo,
    private val auth: FirebaseAuth? = runCatching { Firebase.auth }.getOrNull(),
    coordinatorScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    autoStartReconnectObserver: Boolean = true,
    maxChunkBytes: Long = FileChunkingEngine.DEFAULT_MAX_CHUNK_BYTES
) : VaultStorageRepository {

    private companion object {
        const val TAG = "VaultRepository"
    }

    private val ownerKey: String = telegramAccount.ownerKey

    val syncCoordinator = TelegramSyncCoordinator(
        localDataSource = localDataSource,
        telegramClient = telegramSyncClient,
        resolvePlainFile = { vaultFile -> resolveLocalPlainFileOnly(vaultFile) },
        resolveDestinationForFolder = { folderPath -> resolveUploadDestinationForFolder(folderPath) },
        isAutoBackupEnabled = { preferences.isAutoBackupEnabled() },
        stagingRootDir = File(appContext.cacheDir, "chunk_upload_staging"),
        onUploadCompleted = { domainFile, updatedEntity, uploaded ->
            currentFirebaseUid()?.let { fbUid ->
                mirrorFileToFirestore(fbUid, updatedEntity)
            }
            val destination = if (updatedEntity.telegramTargetChatId != null &&
                updatedEntity.telegramTargetChatId != telegramAccount.savedMessagesChatId
            ) {
                val topicLabel = TelegramBackupIndexParser.topicNameForFolderPath(domainFile.folderPath)
                "${preferences.getPrivateVaultChatTitle()} (#$topicLabel)"
            } else {
                "Saved Messages"
            }
            val chunkNote = if (uploaded.chunkCount > 1) " (${uploaded.chunkCount} auto-split parts)" else ""
            logSyncActivity(
                action = ActivityAction.UPLOAD_TELEGRAM,
                summary = "Backed up ${domainFile.name}$chunkNote to $destination",
                status = ActivityStatus.COMPLETED,
                bytesProcessed = domainFile.sizeBytes
            )
            if (preferences.isAutoDeleteAfterBackupEnabled() || preferences.isFolderAutoDeletePermitted(domainFile.folderPath)) {
                freeUpStorageSpace(listOf(domainFile.id))
            }
        },
        onUploadFailed = { domainFile, err ->
            logSyncActivity(
                action = ActivityAction.UPLOAD_TELEGRAM,
                summary = "Backup failed for ${domainFile.name}: ${err.message ?: "Error"}",
                status = ActivityStatus.FAILED,
                bytesProcessed = 0L
            )
        },
        maxChunkBytes = maxChunkBytes,
        scope = coordinatorScope
    )

    init {
        TransferManager.init(
            context = appContext,
            localDataSource = localDataSource,
            telegramClient = telegramSyncClient,
            uploadHandler = { entity, _ ->
                syncCoordinator.syncFileById(entity.id)
            }
        )
        if (autoStartReconnectObserver) {
            syncCoordinator.startConnectionObserver(ownerKey)
        }
    }

    private fun currentFirebaseUid(): String? = auth?.currentUser?.uid?.takeIf { it.isNotBlank() }

    override val securityPrefs: Flow<VaultSecurityPrefs> = preferences.securityPrefs

    override fun observeLocalFiles(): Flow<List<LocalVaultFileEntity>> =
        localDataSource.observeFiles(ownerKey, includeSecret = true)

    override fun observeLocalFiles(includeSecret: Boolean): Flow<List<LocalVaultFileEntity>> =
        localDataSource.observeFiles(ownerKey, includeSecret = includeSecret)

    override fun observeLocalFolders(): Flow<List<LocalVaultFolderEntity>> =
        localDataSource.observeFolders(ownerKey, includeSecret = true)

    override fun observeLocalFolders(includeSecret: Boolean): Flow<List<LocalVaultFolderEntity>> =
        localDataSource.observeFolders(ownerKey, includeSecret = includeSecret)

    override fun searchFilesWithSnippets(query: String, includeSecret: Boolean): Flow<List<LocalVaultFileEntity>> =
        localDataSource.searchFilesWithSnippets(ownerKey, query, includeSecret)

    override fun observeLocalActivities(): Flow<List<SyncActivity>> =
        localDataSource.observeActivities(ownerKey)

    override fun observeSyncQueueSummary(): Flow<SyncQueueSummary> =
        syncCoordinator.observeQueueSummary(ownerKey)

    override fun observeOptionalCloudFolders(firebaseUid: String?): Flow<List<VaultFolder>> {
        val firestore = db ?: return flowOf(emptyList())
        if (firebaseUid.isNullOrBlank() || auth?.currentUser?.uid != firebaseUid) {
            return flowOf(emptyList())
        }
        return flow {
            val path = "users/$firebaseUid/vaultFolders"
            emitAll(
                firestore.collection("users").document(firebaseUid).collection("vaultFolders")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(VaultFolder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.fullPath }
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && auth.currentUser?.uid == firebaseUid) {
                            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                        }
                        emit(emptyList())
                    }
            )
        }
    }

    override fun observeOptionalCloudFiles(firebaseUid: String?): Flow<List<VaultFile>> {
        val firestore = db ?: return flowOf(emptyList())
        if (firebaseUid.isNullOrBlank() || auth?.currentUser?.uid != firebaseUid) {
            return flowOf(emptyList())
        }
        return flow {
            val path = "users/$firebaseUid/vaultFiles"
            emitAll(
                firestore.collection("users").document(firebaseUid).collection("vaultFiles")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(VaultFile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && auth.currentUser?.uid == firebaseUid) {
                            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                        }
                        emit(emptyList())
                    }
            )
        }
    }

    override fun observeOptionalCloudActivities(firebaseUid: String?): Flow<List<SyncActivity>> {
        val firestore = db ?: return flowOf(emptyList())
        if (firebaseUid.isNullOrBlank() || auth?.currentUser?.uid != firebaseUid) {
            return flowOf(emptyList())
        }
        return flow {
            val path = "users/$firebaseUid/syncActivities"
            emitAll(
                firestore.collection("users").document(firebaseUid).collection("syncActivities")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(40)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(SyncActivity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && auth.currentUser?.uid == firebaseUid) {
                            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                        }
                        emit(emptyList())
                    }
            )
        }
    }

    override suspend fun ensureUserVaultInitialized(): Result<Unit> {
        return try {
            val defaults = scannerEngine.ensureDefaultDirectories()
            val accentMap = mapOf(
                "Documents" to FolderAccent.COBALT,
                "Photos" to FolderAccent.CYAN,
                "Videos" to FolderAccent.VIOLET,
                "Audio" to FolderAccent.AMBER,
                "Scans" to FolderAccent.CORAL,
                "Converted" to FolderAccent.EMERALD
            )
            for (folder in defaults) {
                val folderId = stableId("fld_${folder.fullPath}")
                localDataSource.upsertFolder(
                    LocalVaultFolderEntity(
                        id = folderId,
                        userId = ownerKey,
                        name = folder.name,
                        parentPath = folder.parentPath,
                        fullPath = folder.fullPath,
                        folderColor = (accentMap[folder.name] ?: FolderAccent.CYAN).name
                    )
                )
            }

            if (preferences.getVaultDestinationMode() == VaultDestinationMode.PRIVATE_GROUP) {
                runCatching { ensurePrivateVaultGroupReady() }
            }

            if (currentFirebaseUid() != null) {
                syncVaultMetadataToFirestore()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Vault init error", e)
            Result.failure(e)
        }
    }

    private suspend fun resolveUploadDestinationForFolder(folderPath: String): Result<VaultUploadDestination> {
        return when (preferences.getVaultDestinationMode()) {
            VaultDestinationMode.SAVED_MESSAGES ->
                Result.success(VaultUploadDestination(chatId = telegramAccount.savedMessagesChatId, forumTopicId = null))
            VaultDestinationMode.PRIVATE_GROUP -> {
                val cachedChatId = preferences.getPrivateVaultChatId()
                val chatId = if (cachedChatId != null && cachedChatId != 0L) {
                    cachedChatId
                } else {
                    ensurePrivateVaultGroupReady().getOrElse { return Result.failure(it) }.chatId
                }
                val topicId = resolveOrCreateTopicIdForFolder(chatId, folderPath)
                Result.success(VaultUploadDestination(chatId = chatId, forumTopicId = topicId))
            }
        }
    }

    private suspend fun resolveOrCreateTopicIdForFolder(chatId: Long, folderPath: String): Int? {
        val normalized = scannerEngine.normalizeFolderPath(folderPath)
        val cachedFolder = localDataSource.getFolderByPath(ownerKey, normalized)
        val cachedTopicId = cachedFolder?.telegramTopicId?.takeIf { it > 0 }
        val topicName = TelegramBackupIndexParser.topicNameForFolderPath(normalized)

        val topicRes = telegramSyncClient.ensureFolderForumTopic(
            chatId = chatId,
            topicName = topicName,
            cachedTopicId = cachedTopicId
        )
        return topicRes.getOrNull()?.also { topic ->
            if (cachedFolder != null) {
                localDataSource.updateFolderTopicId(ownerKey, normalized, topic.forumTopicId)
            }
        }?.forumTopicId ?: cachedTopicId
    }

    override suspend fun setVaultDestinationMode(mode: VaultDestinationMode) {
        preferences.setVaultDestinationMode(mode)
        if (mode == VaultDestinationMode.PRIVATE_GROUP) {
            ensurePrivateVaultGroupReady()
        }
    }

    override suspend fun ensurePrivateVaultGroupReady(customTitle: String?): Result<TelegramVaultGroupInfo> {
        val requestedTitle = customTitle?.trim()?.takeIf { it.isNotBlank() }
            ?: preferences.getPrivateVaultChatTitle()
        val cachedId = if (customTitle.isNullOrBlank()) preferences.getPrivateVaultChatId() else null
        return telegramSyncClient.ensurePrivateVaultGroup(
            groupTitle = requestedTitle,
            cachedChatId = cachedId
        ).onSuccess { group ->
            preferences.savePrivateVaultGroup(group.chatId, group.title)
        }
    }

    override suspend fun loadShareableTelegramChats(): Result<List<TelegramChatTarget>> =
        telegramSyncClient.getShareableTelegramChats(limit = 60)

    override suspend fun shareFileToTelegramChat(
        file: VaultFile,
        targetChat: TelegramChatTarget,
        hideForwardHeader: Boolean
    ): Result<String> {
        return try {
            val entity = localDataSource.getFileById(file.id)
            val fromChatId = entity?.telegramTargetChatId
                ?: file.telegramTargetChatId
                ?: telegramAccount.savedMessagesChatId

            val chunkMessageIds = FileChunkingEngine.decodeChunkIds(entity?.telegramChunkMessageIds)
                .mapNotNull { it.toLongOrNull() }
                .ifEmpty {
                    listOfNotNull((entity?.telegramMessageId ?: file.telegramMessageId)?.toLongOrNull())
                }

            // Fast path: zero-reupload server-side forwarding when file is already backed up on Telegram
            if (chunkMessageIds.isNotEmpty() && entity?.syncStatus == SyncStatus.SYNCED.name) {
                val forwardRes = telegramSyncClient.forwardMessagesToChat(
                    fromChatId = fromChatId,
                    toChatId = targetChat.chatId,
                    messageIds = chunkMessageIds,
                    sendAsCopy = hideForwardHeader
                )
                return forwardRes.map { forwardedCount ->
                    val partNote = if (forwardedCount > 1) " ($forwardedCount parts)" else ""
                    val msg = "Shared ${file.name}$partNote to ${targetChat.title}"
                    logSyncActivity(
                        action = ActivityAction.TELEGRAM_SHARE,
                        summary = msg,
                        status = ActivityStatus.COMPLETED,
                        bytesProcessed = file.sizeBytes
                    )
                    msg
                }
            }

            // Fallback: file is local-only -> upload directly to target Telegram chat
            val readable = resolveReadableFile(file)
                ?: return Result.failure(IllegalStateException("File is unavailable locally or on Telegram to share."))
            val caption = "Shared via TeleVault • ${file.name}"
            val uploadRes = telegramSyncClient.uploadFileToVault(
                file = readable,
                fileCaption = caption,
                targetChatId = targetChat.chatId,
                forumTopicId = null
            )
            uploadRes.map {
                val msg = "Sent ${file.name} directly to ${targetChat.title}"
                logSyncActivity(
                    action = ActivityAction.TELEGRAM_SHARE,
                    summary = msg,
                    status = ActivityStatus.COMPLETED,
                    bytesProcessed = file.sizeBytes
                )
                msg
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getLocalFileCount(): Int = localDataSource.getFilesOnce(ownerKey).size

    override suspend fun restoreIndexFromTelegramCloud(): Result<CloudRestoreReport> {
        return try {
            val chatsToScan = linkedSetOf<Long>()
            val topicNameById = mutableMapOf<Int, String>()

            // 1. Discover/connect Dedicated Private Vault Group and fetch its Forum Topics
            val groupRes = ensurePrivateVaultGroupReady()
            groupRes.getOrNull()?.let { group ->
                chatsToScan += group.chatId
                telegramSyncClient.listForumTopics(group.chatId).getOrDefault(emptyList()).forEach { topic ->
                    topicNameById[topic.forumTopicId] = topic.name
                }
            }
            // 2. Also scan Saved Messages so older or Saved Messages backups restore seamlessly too
            chatsToScan += telegramAccount.savedMessagesChatId

            val allRemoteDocs = mutableListOf<com.example.data.telegram.TelegramRemoteDocument>()
            for (chatId in chatsToScan) {
                val docs = telegramSyncClient.fetchChatDocuments(chatId = chatId, maxMessages = 300)
                    .getOrDefault(emptyList())
                allRemoteDocs += docs
            }

            val reconstructed = TelegramBackupIndexParser.reconstructRecords(
                documents = allRemoteDocs,
                topicNameById = topicNameById
            )

            val existingFiles = localDataSource.getFilesOnce(ownerKey)
            val existingRemoteIds = existingFiles.mapNotNull { it.telegramFileId }.toMutableSet()
            val existingMsgKeys = existingFiles.mapNotNull { f ->
                val mid = f.telegramMessageId ?: return@mapNotNull null
                "${f.telegramTargetChatId ?: 0L}:$mid"
            }.toMutableSet()
            val existingFoldersByPath = localDataSource.getFoldersOnce(ownerKey)
                .associateBy { it.fullPath }
                .toMutableMap()

            var restoredFolders = 0
            // Restore Forum Topics as Vault Folders (preserving topic IDs!)
            for ((topicId, topicName) in topicNameById) {
                val folderPath = TelegramBackupIndexParser.folderPathFromTopicName(topicName)
                if (folderPath == "/") continue
                val existingFolder = existingFoldersByPath[folderPath]
                if (existingFolder == null) {
                    val parent = folderPath.substringBeforeLast('/', "").ifBlank { "/" }
                    val name = folderPath.substringAfterLast('/')
                    val folderEntity = LocalVaultFolderEntity(
                        id = stableId("fld_$folderPath"),
                        userId = ownerKey,
                        name = name,
                        parentPath = parent,
                        fullPath = folderPath,
                        folderColor = FolderAccent.CYAN.name,
                        telegramTopicId = topicId
                    )
                    localDataSource.upsertFolder(folderEntity)
                    scannerEngine.resolveSafeVaultFile(folderPath).mkdirs()
                    existingFoldersByPath[folderPath] = folderEntity
                    restoredFolders++
                } else if (existingFolder.telegramTopicId != topicId) {
                    localDataSource.updateFolderTopicId(ownerKey, folderPath, topicId)
                }
            }

            var restoredFiles = 0
            var skippedExisting = 0

            for (record in reconstructed) {
                val msgKey = "${record.targetChatId}:${record.primaryMessageId}"
                if (record.primaryRemoteFileId in existingRemoteIds || msgKey in existingMsgKeys) {
                    skippedExisting++
                    continue
                }

                // Ensure the file's folder exists in Room
                val normalizedFolder = scannerEngine.normalizeFolderPath(record.folderPath)
                if (normalizedFolder != "/" && !existingFoldersByPath.containsKey(normalizedFolder)) {
                    val parent = normalizedFolder.substringBeforeLast('/', "").ifBlank { "/" }
                    val name = normalizedFolder.substringAfterLast('/')
                    val folderEntity = LocalVaultFolderEntity(
                        id = stableId("fld_$normalizedFolder"),
                        userId = ownerKey,
                        name = name,
                        parentPath = parent,
                        fullPath = normalizedFolder,
                        folderColor = FolderAccent.COBALT.name,
                        telegramTopicId = record.forumTopicId
                    )
                    localDataSource.upsertFolder(folderEntity)
                    scannerEngine.resolveSafeVaultFile(normalizedFolder).mkdirs()
                    existingFoldersByPath[normalizedFolder] = folderEntity
                    restoredFolders++
                }

                val fileId = stableId("cloud_${record.targetChatId}_${record.primaryMessageId}_${record.name}")
                val restoredEntity = LocalVaultFileEntity(
                    id = fileId,
                    userId = ownerKey,
                    name = record.name.take(255),
                    folderPath = normalizedFolder,
                    category = record.category.name,
                    mimeType = record.mimeType.take(120),
                    sizeBytes = record.totalSizeBytes,
                    localPath = "", // Cloud-indexed; downloaded & merged on demand when opened
                    telegramFileId = record.primaryRemoteFileId,
                    telegramMessageId = record.primaryMessageId,
                    telegramChunkFileIds = FileChunkingEngine.encodeChunkIds(record.chunkRemoteFileIds),
                    telegramChunkMessageIds = FileChunkingEngine.encodeChunkIds(record.chunkMessageIds),
                    chunkCount = record.chunkCount,
                    telegramTargetChatId = record.targetChatId,
                    telegramTopicId = record.forumTopicId,
                    syncStatus = SyncStatus.SYNCED.name,
                    syncRetryCount = 0,
                    lastSyncError = null,
                    lastSyncedAtEpochMs = record.updatedAtEpochMs,
                    offlinePinned = false,
                    encryptedLocal = false,
                    sha256Hash = null,
                    updatedAtEpochMs = record.updatedAtEpochMs
                )
                localDataSource.upsertFile(restoredEntity)
                existingRemoteIds += record.primaryRemoteFileId
                existingMsgKeys += msgKey
                restoredFiles++
            }

            val report = CloudRestoreReport(
                restoredFiles = restoredFiles,
                restoredFolders = restoredFolders,
                skippedExisting = skippedExisting,
                scannedMessages = allRemoteDocs.size
            )

            if (restoredFiles > 0 || restoredFolders > 0) {
                logSyncActivity(
                    action = ActivityAction.CLOUD_RESTORE,
                    summary = "Restored $restoredFiles file(s) & $restoredFolders folder(s) from Telegram Cloud",
                    status = ActivityStatus.COMPLETED,
                    bytesProcessed = reconstructed.sumOf { it.totalSizeBytes }
                )
            }
            Result.success(report)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Cloud restore failed", e)
            Result.failure(e)
        }
    }

    override suspend fun syncVaultMetadataToFirestore(): Result<Unit> {
        val firestore = db ?: return Result.success(Unit)
        val fbUid = currentFirebaseUid() ?: return Result.success(Unit)
        val path = "users/$fbUid"
        return try {
            val userRef = firestore.collection("users").document(fbUid)
            val snap = userRef.get().await()
            val safeName = telegramAccount.displayName.trim().take(80).ifBlank { "Vault User" }
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to fbUid,
                    "displayName" to safeName,
                    "telegramLinked" to true,
                    "telegramPhoneMasked" to telegramAccount.maskedPhone.take(30),
                    "telegramUsername" to (telegramAccount.username ?: "tg_${telegramAccount.userId}").take(64),
                    "telegramChatId" to telegramAccount.savedMessagesChatId.toString().take(64),
                    "offlineVaultLocked" to false,
                    "totalSyncedFiles" to 0L,
                    "totalSyncedBytes" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(payload).await()
            } else {
                userRef.update(
                    mapOf(
                        "telegramLinked" to true,
                        "telegramPhoneMasked" to telegramAccount.maskedPhone.take(30),
                        "telegramUsername" to (telegramAccount.username ?: "tg_${telegramAccount.userId}").take(64),
                        "telegramChatId" to telegramAccount.savedMessagesChatId.toString().take(64),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val localFiles = localDataSource.getFilesOnce(ownerKey)
            for (entity in localFiles) {
                mirrorFileToFirestore(fbUid, entity)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun createFolder(
        name: String,
        parentPath: String,
        accent: FolderAccent,
        isSecret: Boolean
    ): Result<String> {
        return try {
            val cleanName = name.trim().replace("/", "_").take(120)
            require(cleanName.isNotBlank()) { "Folder name cannot be empty." }
            val normalizedParent = scannerEngine.normalizeFolderPath(parentPath)
            val fullPath = scannerEngine.normalizeFolderPath("$normalizedParent/$cleanName")
            scannerEngine.resolveSafeVaultFile(fullPath).mkdirs()

            val effectiveSecret = isSecret || cleanName.contains("Secret", ignoreCase = true) ||
                normalizedParent.contains("Secret", ignoreCase = true)

            val folderId = stableId("fld_$fullPath")
            val existingFolder = localDataSource.getFolderByPath(ownerKey, fullPath)
            var topicId = existingFolder?.telegramTopicId
            if (preferences.getVaultDestinationMode() == VaultDestinationMode.PRIVATE_GROUP) {
                val chatId = preferences.getPrivateVaultChatId()
                    ?: ensurePrivateVaultGroupReady().getOrNull()?.chatId
                if (chatId != null && chatId != 0L) {
                    val topicName = TelegramBackupIndexParser.topicNameForFolderPath(fullPath)
                    topicId = telegramSyncClient.ensureFolderForumTopic(chatId, topicName, topicId)
                        .getOrNull()?.forumTopicId ?: topicId
                }
            }
            localDataSource.upsertFolder(
                LocalVaultFolderEntity(
                    id = folderId,
                    userId = ownerKey,
                    name = cleanName,
                    parentPath = normalizedParent,
                    fullPath = fullPath,
                    folderColor = accent.name,
                    isSecret = effectiveSecret,
                    telegramTopicId = topicId
                )
            )

            val firestore = db
            currentFirebaseUid()?.let { fbUid ->
                if (firestore != null) {
                    val path = "users/$fbUid/vaultFolders/$folderId"
                    runCatching {
                        val docRef = firestore.collection("users").document(fbUid).collection("vaultFolders").document(folderId)
                        val exists = docRef.get().await().exists()
                        if (!exists) {
                            docRef.set(
                                mapOf(
                                    "userId" to fbUid,
                                    "name" to cleanName,
                                    "parentPath" to normalizedParent,
                                    "fullPath" to fullPath,
                                    "folderColor" to accent.name,
                                    "itemCount" to 0L,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        } else {
                            docRef.update(
                                mapOf(
                                    "name" to cleanName,
                                    "fullPath" to fullPath,
                                    "folderColor" to accent.name,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }.onFailure { err ->
                        if (err is Exception) handleFirestoreError(err, OperationType.CREATE, path)
                    }
                }
            }
            Result.success(fullPath)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun moveFileToFolder(fileId: String, targetFolderPath: String): Result<Unit> {
        return try {
            val safeFolder = scannerEngine.normalizeFolderPath(targetFolderPath).take(600)
            localDataSource.updateFileFolder(fileId, safeFolder)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun moveFilesToFolder(fileIds: List<String>, targetFolderPath: String): Result<Int> {
        return try {
            val safeFolder = scannerEngine.normalizeFolderPath(targetFolderPath).take(600)
            localDataSource.updateFilesFolder(fileIds, safeFolder)
            Result.success(fileIds.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun registerScannedOrCreatedFile(
        candidate: ScannedFileCandidate,
        actionForLog: ActivityAction?,
        offlinePinned: Boolean,
        triggerAutoBackup: Boolean
    ): Result<VaultFile> {
        return try {
            val fileId = stableId("file_${candidate.folderPath}_${candidate.name}_${candidate.sha256Hash.take(12)}")
            val safeName = candidate.name.trim().take(255).ifBlank { "vault_file" }
            val safeFolder = scannerEngine.normalizeFolderPath(candidate.folderPath).take(600)
            val safeMime = candidate.mimeType.trim().take(120).ifBlank { "application/octet-stream" }
            val safeLocalPath = candidate.localFile.absolutePath.take(1000)
            val safeHash = candidate.sha256Hash.take(128)

            val existingLocal = localDataSource.getFileById(fileId)
            val alreadyBackedUp = existingLocal != null &&
                existingLocal.syncStatus == SyncStatus.SYNCED.name &&
                existingLocal.sha256Hash == safeHash &&
                !existingLocal.telegramFileId.isNullOrBlank()

            val isFolderAutoBackup = preferences.isFolderAutoBackupEnabled(safeFolder)
            val shouldAutoBackup = (triggerAutoBackup || isFolderAutoBackup) && !alreadyBackedUp && preferences.isAutoBackupEnabled()

            val parentFolderEntity = localDataSource.getFolderByPath(ownerKey, safeFolder)
            val isSecretFolder = safeFolder.startsWith("/Secret", ignoreCase = true) ||
                safeFolder.contains("/Secret", ignoreCase = true) ||
                (parentFolderEntity?.isSecret == true)
            val isSecretFile = existingLocal?.isSecret ?: isSecretFolder
            val snippet = extractContentSnippet(candidate.localFile, safeMime, safeName) ?: existingLocal?.contentSnippet

            val entity = LocalVaultFileEntity(
                id = fileId,
                userId = ownerKey,
                name = safeName,
                folderPath = safeFolder,
                category = candidate.category.name,
                mimeType = safeMime,
                sizeBytes = candidate.sizeBytes.coerceAtLeast(0L),
                localPath = safeLocalPath,
                contentSnippet = snippet,
                isSecret = isSecretFile,
                tagsCsv = when {
                    candidate.initialTags.isNotEmpty() -> candidate.initialTags.distinct().joinToString(", ")
                    !existingLocal?.tagsCsv.isNullOrBlank() -> existingLocal.tagsCsv
                    else -> ""
                },
                telegramFileId = if (alreadyBackedUp) existingLocal?.telegramFileId else null,
                telegramMessageId = if (alreadyBackedUp) existingLocal?.telegramMessageId else null,
                telegramChunkFileIds = if (alreadyBackedUp) existingLocal?.telegramChunkFileIds else null,
                telegramChunkMessageIds = if (alreadyBackedUp) existingLocal?.telegramChunkMessageIds else null,
                chunkCount = if (alreadyBackedUp) (existingLocal?.chunkCount ?: 1) else 1,
                telegramTargetChatId = if (alreadyBackedUp) existingLocal?.telegramTargetChatId else null,
                telegramTopicId = if (alreadyBackedUp) existingLocal?.telegramTopicId else null,
                syncStatus = when {
                    alreadyBackedUp -> SyncStatus.SYNCED.name
                    shouldAutoBackup -> SyncStatus.PENDING.name
                    else -> SyncStatus.LOCAL_ONLY.name
                },
                syncRetryCount = if (alreadyBackedUp) 0 else (existingLocal?.syncRetryCount ?: 0),
                lastSyncError = if (alreadyBackedUp) null else existingLocal?.lastSyncError,
                lastSyncedAtEpochMs = if (alreadyBackedUp) existingLocal?.lastSyncedAtEpochMs else null,
                offlinePinned = offlinePinned,
                encryptedLocal = existingLocal?.encryptedLocal ?: false,
                sha256Hash = safeHash,
                updatedAtEpochMs = System.currentTimeMillis()
            )
            localDataSource.upsertFile(entity)

            currentFirebaseUid()?.let { fbUid ->
                mirrorFileToFirestore(fbUid, entity)
            }

            if (actionForLog != null) {
                logSyncActivity(
                    action = actionForLog,
                    summary = "${actionForLog.label}: $safeName ($safeFolder)",
                    status = ActivityStatus.COMPLETED,
                    bytesProcessed = candidate.sizeBytes
                )
            }

            val vaultFile = entity.toDomainVaultFile()
            if (shouldAutoBackup) {
                syncCoordinator.enqueueUpload(entity.id)
            }

            Result.success(vaultFile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun scanAndSyncLocalVault(): Result<Int> {
        return try {
            val includeHidden = preferences.isIncludeHiddenFoldersEnabled()
            val batch = scannerEngine.scanDeviceMediaAndStorage(includeHidden = includeHidden)
            for (folder in batch.folders) {
                createFolder(folder.name, folder.parentPath, FolderAccent.CYAN)
            }
            var count = 0
            for (file in batch.files) {
                val res = registerScannedOrCreatedFile(file, actionForLog = null, triggerAutoBackup = false)
                if (res.isSuccess) count++
            }
            if (count > 0) {
                logSyncActivity(
                    action = ActivityAction.SCAN_DEVICE,
                    summary = "Indexed $count file(s) across ${batch.folders.size} folder(s)",
                    status = ActivityStatus.COMPLETED,
                    bytesProcessed = batch.files.sumOf { it.sizeBytes }
                )
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun scanSafFolderTree(treeUri: Uri): Result<Int> {
        return try {
            preferences.setMountedSafTreeUri(treeUri.toString())
            val includeHidden = preferences.isIncludeHiddenFoldersEnabled()
            val batch = scannerEngine.scanSafDocumentTree(
                treeUri = treeUri,
                maxFiles = 2500,
                maxDepth = 8,
                includeHidden = includeHidden
            )
            for (folder in batch.folders) {
                createFolder(folder.name, folder.parentPath, FolderAccent.COBALT)
            }
            var count = 0
            for (file in batch.files) {
                val res = registerScannedOrCreatedFile(file, actionForLog = null, triggerAutoBackup = true)
                if (res.isSuccess) count++
            }
            logSyncActivity(
                action = ActivityAction.SCAN_DEVICE,
                summary = "SAF folder scan indexed $count file(s) & queued Telegram backup",
                status = ActivityStatus.COMPLETED,
                bytesProcessed = batch.files.sumOf { it.sizeBytes }
            )
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun importPickedUris(uris: List<Uri>, currentFolderPath: String): Result<Int> {
        return try {
            val imported = scannerEngine.importContentUris(uris, currentFolderPath)
            var count = 0
            for (item in imported) {
                val res = registerScannedOrCreatedFile(item, actionForLog = null, triggerAutoBackup = true)
                if (res.isSuccess) count++
            }
            if (count > 0) {
                logSyncActivity(
                    action = ActivityAction.CLOUD_SYNC,
                    summary = "Imported $count file(s) into $currentFolderPath (auto-backup started)",
                    status = ActivityStatus.COMPLETED,
                    bytesProcessed = imported.sumOf { it.sizeBytes }
                )
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun syncFileToTelegram(file: VaultFile): Result<String> {
        return syncCoordinator.syncFileById(file.id, resetRetryCounter = true)
            .map { it.detail }
    }

    override suspend fun syncPendingQueueNow(): Int =
        syncCoordinator.flushPendingQueue(ownerKey = ownerKey, includeManualRetries = true)

    override suspend fun retryFailedUploads(): Int =
        syncCoordinator.retryFailedUploads(ownerKey = ownerKey)

    override suspend fun toggleOfflineEncryption(file: VaultFile): Result<Boolean> {
        return try {
            val localPath = file.localUri ?: return Result.failure(IllegalStateException("No local file found."))
            val currentFile = File(localPath)
            if (!currentFile.exists()) return Result.failure(IllegalStateException("Local file not found on disk."))

            val newEncrypted: Boolean
            val resultingFile: File
            if (!file.encryptedLocal) {
                val encFile = File(currentFile.parentFile, "${currentFile.name}.enc")
                cryptoManager.encryptFile(currentFile, encFile)
                currentFile.delete()
                resultingFile = encFile
                newEncrypted = true
            } else {
                val plainName = currentFile.name.removeSuffix(".enc")
                val plainFile = File(currentFile.parentFile, plainName)
                cryptoManager.decryptFileToTemp(currentFile, plainFile)
                currentFile.delete()
                resultingFile = plainFile
                newEncrypted = false
            }

            val newHash = cryptoManager.computeSha256(resultingFile)
            val updated = localDataSource.getFileById(file.id)?.copy(
                localPath = resultingFile.absolutePath,
                offlinePinned = true,
                encryptedLocal = newEncrypted,
                sizeBytes = resultingFile.length(),
                sha256Hash = newHash,
                updatedAtEpochMs = System.currentTimeMillis()
            )
            if (updated != null) {
                localDataSource.upsertFile(updated)
                currentFirebaseUid()?.let { fbUid ->
                    mirrorFileToFirestore(fbUid, updated)
                }
            }

            logSyncActivity(
                action = ActivityAction.OFFLINE_PIN,
                summary = if (newEncrypted) "AES-256 encrypted ${file.name} for offline vault" else "Decrypted ${file.name}",
                status = ActivityStatus.COMPLETED,
                bytesProcessed = resultingFile.length()
            )
            Result.success(newEncrypted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun resolveLocalPlainFileOnly(file: VaultFile): File? = withContext(Dispatchers.IO) {
        val localPath = file.localUri ?: return@withContext null
        val diskFile = File(localPath)
        if (!diskFile.exists()) return@withContext null
        if (!file.encryptedLocal) return@withContext diskFile

        val tempDir = File(appContext.cacheDir, "decrypted_preview").apply { mkdirs() }
        val plainName = file.name.removeSuffix(".enc")
        val tempFile = File(tempDir, "${file.id}_$plainName")
        cryptoManager.decryptFileToTemp(diskFile, tempFile)
    }

    override suspend fun resolveReadableFile(file: VaultFile): File? = withContext(Dispatchers.IO) {
        resolveLocalPlainFileOnly(file)?.let { return@withContext it }

        val existingEntity = localDataSource.getFileById(file.id)
        val chunkIds = FileChunkingEngine.decodeChunkIds(existingEntity?.telegramChunkFileIds)
        val targetDir = scannerEngine.resolveSafeVaultFile(file.folderPath).apply { mkdirs() }
        val restored = File(targetDir, scannerEngine.sanitizeFileName(file.name))

        // Multi-part large-file restore: download every chunk sequentially & merge with SHA-256 verification
        if (chunkIds.size > 1) {
            val downloadedParts = mutableListOf<File>()
            for (chunkId in chunkIds) {
                val partFile = telegramSyncClient.downloadRemoteFile(chunkId).getOrNull()
                    ?: return@withContext null
                downloadedParts += partFile
            }
            val expectedHash = existingEntity?.sha256Hash ?: file.sha256Hash
            runCatching {
                FileChunkingEngine.mergeChunks(
                    chunkFiles = downloadedParts,
                    outputFile = restored,
                    expectedFullSha256 = expectedHash
                )
            }.onFailure { err ->
                Log.e(TAG, "Failed to merge ${downloadedParts.size} chunks for ${file.name}", err)
                return@withContext null
            }

            existingEntity?.let { existing ->
                localDataSource.upsertFile(
                    existing.copy(
                        localPath = restored.absolutePath,
                        sizeBytes = restored.length(),
                        encryptedLocal = false,
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                )
            }
            logSyncActivity(
                action = ActivityAction.CLOUD_SYNC,
                summary = "Downloaded & merged ${downloadedParts.size} parts of ${file.name} (SHA-256 verified)",
                status = ActivityStatus.COMPLETED,
                bytesProcessed = restored.length()
            )
            return@withContext restored
        }

        // Single-file restore from Telegram
        val remoteId = (existingEntity?.telegramFileId ?: file.telegramFileId)
            ?.takeIf { it.isNotBlank() }
            ?: return@withContext null
        val downloaded = telegramSyncClient.downloadRemoteFile(remoteId).getOrNull() ?: return@withContext null
        downloaded.copyTo(restored, overwrite = true)

        existingEntity?.let { existing ->
            localDataSource.upsertFile(
                existing.copy(
                    localPath = restored.absolutePath,
                    sizeBytes = restored.length(),
                    encryptedLocal = false,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
        restored
    }

    override suspend fun renameOrMoveFile(file: VaultFile, newName: String, newFolderPath: String): Result<Unit> {
        return try {
            val safeName = scannerEngine.sanitizeFileName(newName).take(255)
            val safeFolder = scannerEngine.normalizeFolderPath(newFolderPath).take(600)
            require(safeName.isNotBlank()) { "File name cannot be blank." }

            val updated = localDataSource.getFileById(file.id)?.copy(
                name = safeName,
                folderPath = safeFolder,
                updatedAtEpochMs = System.currentTimeMillis()
            )
            if (updated != null) {
                localDataSource.upsertFile(updated)
                currentFirebaseUid()?.let { fbUid ->
                    mirrorFileToFirestore(fbUid, updated)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun observeTrashFiles(): Flow<List<VaultFile>> {
        return localDataSource.observeTrashFiles(ownerKey).map { entities ->
            entities.map { it.toDomainVaultFile() }
        }
    }

    override suspend fun moveFileToTrash(fileId: String): Result<Unit> {
        return try {
            localDataSource.moveFileToTrash(fileId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun restoreFileFromTrash(fileId: String): Result<Unit> {
        return try {
            localDataSource.restoreFileFromTrash(fileId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun permanentlyDeleteFile(fileId: String): Result<Unit> {
        return try {
            val entity = localDataSource.getFileById(fileId)
            if (entity != null) {
                val file = entity.toDomainVaultFile()
                deleteFile(file).getOrThrow()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun emptyTrash(): Result<Unit> {
        return try {
            val trashEntities = localDataSource.observeTrashFiles(ownerKey).first()
            for (entity in trashEntities) {
                permanentlyDeleteFile(entity.id)
            }
            localDataSource.emptyTrash(ownerKey)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteFile(file: VaultFile): Result<Unit> {
        return try {
            localDataSource.deleteFileById(file.id)
            file.localUri?.let { local ->
                runCatching { File(local).delete() }
            }
            val firestore = db
            currentFirebaseUid()?.let { fbUid ->
                if (firestore != null) {
                    val path = "users/$fbUid/vaultFiles/${file.id}"
                    runCatching {
                        firestore.collection("users").document(fbUid)
                            .collection("vaultFiles").document(file.id)
                            .delete().await()
                    }.onFailure { err ->
                        if (err is Exception) handleFirestoreError(err, OperationType.DELETE, path)
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun configureOfflinePin(pin: String, enabled: Boolean): Result<Unit> {
        return try {
            if (enabled) {
                require(pin.length == 4 && pin.all { it.isDigit() }) { "PIN must be 4 digits." }
                val salt = cryptoManager.generateSalt()
                val hash = cryptoManager.hashPasscode(pin, salt)
                preferences.saveOfflinePin(hash, salt, true)
            } else {
                preferences.setOfflineLockEnabled(false)
            }
            val firestore = db
            currentFirebaseUid()?.let { fbUid ->
                if (firestore != null) {
                    val path = "users/$fbUid"
                    runCatching {
                        firestore.collection("users").document(fbUid).update(
                            mapOf(
                                "offlineVaultLocked" to enabled,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }.onFailure { err ->
                        if (err is Exception) handleFirestoreError(err, OperationType.UPDATE, path)
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun setAutoBackupToTelegram(enabled: Boolean) {
        preferences.setAutoBackupToTelegram(enabled)
        if (enabled) {
            syncCoordinator.flushPendingQueue(ownerKey = ownerKey, includeManualRetries = false)
        }
    }

    override suspend fun setDarkThemeOverride(dark: Boolean?) {
        preferences.setDarkThemeOverride(dark)
    }

    override suspend fun logSyncActivity(
        action: ActivityAction,
        summary: String,
        status: ActivityStatus,
        bytesProcessed: Long
    ): Result<Unit> {
        return try {
            val actId = "act_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val cleanSummary = summary.trim().take(300).ifBlank { action.label }
            val safeBytes = bytesProcessed.coerceAtLeast(0L)

            localDataSource.insertActivity(
                LocalSyncActivityEntity(
                    id = actId,
                    userId = ownerKey,
                    actionType = action.name,
                    summary = cleanSummary,
                    status = status.name,
                    bytesProcessed = safeBytes,
                    createdAtEpochMs = System.currentTimeMillis()
                )
            )

            val firestore = db
            currentFirebaseUid()?.let { fbUid ->
                if (firestore != null) {
                    val path = "users/$fbUid/syncActivities/$actId"
                    runCatching {
                        val payload = mapOf(
                            "userId" to fbUid,
                            "actionType" to action.name,
                            "summary" to cleanSummary,
                            "status" to status.name,
                            "bytesProcessed" to safeBytes,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                        firestore.collection("users").document(fbUid)
                            .collection("syncActivities").document(actId)
                            .set(payload).await()
                    }.onFailure { err ->
                        if (err is Exception) handleFirestoreError(err, OperationType.CREATE, path)
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun mirrorFileToFirestore(fbUid: String, entity: LocalVaultFileEntity) {
        val firestore = db ?: return
        val path = "users/$fbUid/vaultFiles/${entity.id}"
        runCatching {
            val docRef = firestore.collection("users").document(fbUid)
                .collection("vaultFiles").document(entity.id)
            val exists = docRef.get().await().exists()
            if (!exists) {
                val payload = mapOf<String, Any?>(
                    "userId" to fbUid,
                    "name" to entity.name.take(255),
                    "folderPath" to entity.folderPath.take(600),
                    "category" to entity.category,
                    "mimeType" to entity.mimeType.take(120),
                    "sizeBytes" to entity.sizeBytes.coerceAtLeast(0L),
                    "localUri" to entity.localPath?.take(1000),
                    "telegramFileId" to entity.telegramFileId?.take(256),
                    "telegramMessageId" to entity.telegramMessageId?.take(64),
                    "syncStatus" to entity.syncStatus,
                    "offlinePinned" to entity.offlinePinned,
                    "encryptedLocal" to entity.encryptedLocal,
                    "sha256Hash" to entity.sha256Hash?.take(128),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to entity.name.take(255),
                    "folderPath" to entity.folderPath.take(600),
                    "sizeBytes" to entity.sizeBytes.coerceAtLeast(0L),
                    "syncStatus" to entity.syncStatus,
                    "offlinePinned" to entity.offlinePinned,
                    "encryptedLocal" to entity.encryptedLocal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                entity.localPath?.let { updates["localUri"] = it.take(1000) }
                entity.telegramFileId?.let { updates["telegramFileId"] = it.take(256) }
                entity.telegramMessageId?.let { updates["telegramMessageId"] = it.take(64) }
                entity.sha256Hash?.let { updates["sha256Hash"] = it.take(128) }
                docRef.update(updates).await()
            }
        }.onFailure { err ->
            if (err is Exception) handleFirestoreError(err, OperationType.WRITE, path)
        }
    }

    private fun stableId(seed: String): String {
        val hex = seed.hashCode().toUInt().toString(16)
        val clean = seed.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)
        return "${clean}_$hex".take(100)
    }

    private val transferManager: TransferManager by lazy {
        TransferManager.getInstance(appContext)
    }

    override fun observeTransferTasks(): Flow<List<TransferTask>> =
        transferManager.allTransfers

    override fun observeActiveTransfers(): Flow<List<TransferTask>> =
        transferManager.activeTransfers

    override suspend fun enqueueUploadTransfer(file: VaultFile): String {
        return transferManager.enqueueUpload(file.id, file.name, file.sizeBytes)
    }

    override suspend fun downloadFileToDevice(file: VaultFile): String {
        return transferManager.enqueueDownload(file.id, file.name, file.sizeBytes)
    }

    override suspend fun cancelTransfer(taskId: String) {
        transferManager.cancelTransfer(taskId)
    }

    override suspend fun retryTransfer(taskId: String) {
        transferManager.retryTransfer(taskId)
    }

    override suspend fun clearCompletedTransfers() {
        transferManager.clearCompleted()
    }

    override suspend fun analyzeStorageUsage(): StorageUsageReport = withContext(Dispatchers.IO) {
        val allEntities = localDataSource.getFilesOnce(ownerKey)
        var syncedLocalBytes = 0L
        var syncedLocalCount = 0
        var cloudOnlyBytes = 0L
        var cloudOnlyCount = 0
        var localOnlyBytes = 0L
        var localOnlyCount = 0

        for (e in allEntities) {
            val localFile = e.localPath?.let { File(it) }
            val hasLocal = localFile != null && localFile.exists() && localFile.length() > 0
            val isSynced = e.syncStatus == SyncStatus.SYNCED.name
            val hasCloudRef = !e.telegramFileId.isNullOrBlank() || !e.telegramMessageId.isNullOrBlank()

            if (isSynced && hasLocal) {
                syncedLocalBytes += (localFile?.length() ?: e.sizeBytes)
                syncedLocalCount++
            } else if (hasCloudRef && !hasLocal) {
                cloudOnlyBytes += e.sizeBytes
                cloudOnlyCount++
            } else if (hasLocal) {
                localOnlyBytes += (localFile?.length() ?: e.sizeBytes)
                localOnlyCount++
            }
        }

        StorageUsageReport(
            syncedLocalBytes = syncedLocalBytes,
            syncedLocalCount = syncedLocalCount,
            cloudOnlyBytes = cloudOnlyBytes,
            cloudOnlyCount = cloudOnlyCount,
            localOnlyBytes = localOnlyBytes,
            localOnlyCount = localOnlyCount,
            totalVaultFiles = allEntities.size
        )
    }

    override suspend fun freeUpStorageSpace(
        targetFileIds: List<String>?,
        preservePinned: Boolean,
        targetCategory: FileCategory?
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val allEntities = localDataSource.getFilesOnce(ownerKey)
            val candidates = allEntities.filter { entity ->
                val matchesId = targetFileIds == null || targetFileIds.contains(entity.id)
                val matchesCategory = targetCategory == null || entity.category.equals(targetCategory.name, ignoreCase = true)
                val matchesPinned = if (preservePinned && targetFileIds == null) !entity.offlinePinned else true
                val isSynced = entity.syncStatus == SyncStatus.SYNCED.name
                val hasCloudRef = !entity.telegramFileId.isNullOrBlank() || !entity.telegramMessageId.isNullOrBlank()
                val hasLocal = entity.localPath?.let { File(it).exists() } == true
                matchesId && matchesCategory && matchesPinned && (isSynced || hasCloudRef) && hasLocal
            }

            var freedBytes = 0L
            var count = 0

            for (entity in candidates) {
                val path = entity.localPath ?: continue
                val file = File(path)
                if (file.exists()) {
                    freedBytes += file.length()
                    file.delete()
                }
                localDataSource.updateFileLocalPath(entity.id, null)
                count++
            }

            if (count > 0) {
                logSyncActivity(
                    action = ActivityAction.FREE_UP_SPACE,
                    summary = "Freed up ${formatFileSize(freedBytes)} across $count files (preserved in Telegram Cloud)",
                    status = ActivityStatus.COMPLETED,
                    bytesProcessed = freedBytes
                )
            }
            count
        }
    }

    override suspend fun setFileOfflinePinned(fileId: String, pinned: Boolean): Result<Unit> = runCatching {
        localDataSource.updateFileOfflinePinned(fileId, pinned)
    }

    override fun streamMediaFile(file: VaultFile): Flow<CloudStreamProgress> {
        val localPath = file.localUri
        if (!localPath.isNullOrBlank() && File(localPath).exists()) {
            val f = File(localPath)
            return flowOf(
                CloudStreamProgress(
                    downloadedBytes = f.length(),
                    totalBytes = f.length(),
                    progress = 1.0f,
                    localFile = f,
                    isComplete = true
                )
            )
        }

        return telegramSyncClient.streamMediaProgressive(
            remoteFileId = file.telegramFileId.orEmpty(),
            targetChatId = file.telegramTargetChatId,
            messageId = file.telegramMessageId?.toLongOrNull()
        )
    }

    override suspend fun toggleSecretFile(fileId: String, isSecret: Boolean): Result<Unit> = runCatching {
        localDataSource.updateFileSecretStatus(fileId, isSecret)
    }

    override suspend fun toggleSecretFolder(folderId: String, isSecret: Boolean): Result<Unit> = runCatching {
        localDataSource.updateFolderSecretStatus(folderId, isSecret)
    }

    override suspend fun updateFileSnippet(fileId: String, snippet: String): Result<Unit> = runCatching {
        localDataSource.updateFileContentSnippet(fileId, snippet)
    }

    override suspend fun updateFileTags(fileId: String, tags: List<String>): Result<Unit> = runCatching {
        val cleanCsv = tags.map { it.trim().replace(",", "") }.filter { it.isNotEmpty() }.joinToString(",")
        localDataSource.updateFileTags(fileId, cleanCsv)
    }

    override suspend fun bindFolderToTopic(
        folderFullPath: String,
        topicId: Int?,
        topicName: String?
    ): Result<Unit> = runCatching {
        localDataSource.updateFolderTopicBinding(ownerKey, folderFullPath, topicId, topicName)
    }

    override suspend fun setBiometricLockEnabled(enabled: Boolean) {
        preferences.setBiometricLockEnabled(enabled)
    }

    override fun observeFolderBackupProgress(): Flow<List<FolderBackupProgress>> = combine(
        localDataSource.observeFolders(ownerKey, includeSecret = true),
        localDataSource.observeFiles(ownerKey, includeSecret = true),
        preferences.securityPrefs
    ) { folders, files, _ ->
        folders.map { folder ->
            val folderFiles = files.filter { it.folderPath == folder.fullPath || it.folderPath.startsWith("${folder.fullPath}/") }
            val totalFiles = folderFiles.size
            val backedUpFiles = folderFiles.count {
                it.syncStatus == SyncStatus.SYNCED.name || (!it.telegramFileId.isNullOrBlank() || !it.telegramMessageId.isNullOrBlank())
            }
            val totalBytes = folderFiles.sumOf { it.sizeBytes }
            val backedUpBytes = folderFiles.filter {
                it.syncStatus == SyncStatus.SYNCED.name || (!it.telegramFileId.isNullOrBlank() || !it.telegramMessageId.isNullOrBlank())
            }.sumOf { it.sizeBytes }
            val isBackingUp = folderFiles.any { it.syncStatus == SyncStatus.PENDING.name }
            val isHidden = folder.name.startsWith(".") || folder.fullPath.contains("/.")

            FolderBackupProgress(
                folderFullPath = folder.fullPath,
                folderName = folder.name,
                totalFiles = totalFiles,
                backedUpFiles = backedUpFiles,
                totalBytes = totalBytes,
                backedUpBytes = backedUpBytes,
                isHidden = isHidden,
                isBackingUp = isBackingUp
            )
        }.sortedWith(compareBy({ !it.isBackingUp }, { it.isFullyBackedUp }, { it.folderFullPath }))
    }

    override fun observePhoneBackupSummary(): Flow<PhoneBackupSummary> = combine(
        observeFolderBackupProgress(),
        preferences.securityPrefs
    ) { progressList, prefs ->
        val totalFolders = progressList.size
        val fullyBackedUpFolders = progressList.count { it.isFullyBackedUp }
        val totalFiles = progressList.sumOf { it.totalFiles }
        val backedUpFiles = progressList.sumOf { it.backedUpFiles }
        val totalBytes = progressList.sumOf { it.totalBytes }
        val backedUpBytes = progressList.sumOf { it.backedUpBytes }
        val isBackingUp = progressList.any { it.isBackingUp }

        PhoneBackupSummary(
            totalFolders = totalFolders,
            fullyBackedUpFolders = fullyBackedUpFolders,
            totalFiles = totalFiles,
            backedUpFiles = backedUpFiles,
            totalBytes = totalBytes,
            backedUpBytes = backedUpBytes,
            isBackingUp = isBackingUp,
            autoDeleteAfterBackup = prefs.autoDeleteAfterBackup,
            includeHiddenFolders = prefs.includeHiddenFolders
        )
    }

    override suspend fun queueFolderBackup(folderFullPath: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val allFiles = localDataSource.getFilesOnce(ownerKey)
            val targets = allFiles.filter {
                (it.folderPath == folderFullPath || it.folderPath.startsWith("$folderFullPath/")) &&
                it.syncStatus != SyncStatus.SYNCED.name &&
                (it.telegramFileId.isNullOrBlank() && it.telegramMessageId.isNullOrBlank())
            }
            var count = 0
            for (file in targets) {
                localDataSource.updateFileSyncState(file.id, SyncStatus.PENDING.name)
                syncCoordinator.enqueueUpload(file.id)
                count++
            }
            count
        }
    }

    override suspend fun queueEntirePhoneBackup(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val allFiles = localDataSource.getFilesOnce(ownerKey)
            val targets = allFiles.filter {
                it.syncStatus != SyncStatus.SYNCED.name &&
                (it.telegramFileId.isNullOrBlank() && it.telegramMessageId.isNullOrBlank())
            }
            var count = 0
            for (file in targets) {
                localDataSource.updateFileSyncState(file.id, SyncStatus.PENDING.name)
                syncCoordinator.enqueueUpload(file.id)
                count++
            }
            count
        }
    }

    override suspend fun setAutoDeleteAfterBackup(enabled: Boolean) {
        preferences.setAutoDeleteAfterBackup(enabled)
    }

    override suspend fun setIncludeHiddenFolders(enabled: Boolean) {
        preferences.setIncludeHiddenFolders(enabled)
    }

    override val permittedAutoDeleteFolders: Flow<Set<String>> = preferences.permittedAutoDeleteFolders

    override suspend fun setFolderAutoDeletePermission(folderPath: String, permitted: Boolean) {
        preferences.setFolderAutoDeletePermission(folderPath, permitted)
    }

    override val autoBackupEnabledFolders: Flow<Set<String>> = preferences.autoBackupEnabledFolders

    override suspend fun setFolderAutoBackupEnabled(folderPath: String, enabled: Boolean) {
        preferences.setFolderAutoBackupEnabled(folderPath, enabled)
        if (enabled) {
            queueFolderBackup(folderPath)
        }
    }

    override suspend fun isFolderAutoBackupEnabled(folderPath: String): Boolean =
        preferences.isFolderAutoBackupEnabled(folderPath)

    override fun scheduleDocumentSyncToTelegramChat(
        targetChatId: Long,
        forumTopicId: Int?,
        chatTitle: String?,
        folderPath: String?,
        documentIds: List<String>?,
        forceResync: Boolean
    ): UUID {
        return TelegramCloudDocumentSyncWorker.enqueueOneTime(
            context = appContext,
            targetChatId = targetChatId,
            forumTopicId = forumTopicId,
            chatTitle = chatTitle,
            folderPath = folderPath,
            documentIds = documentIds,
            ownerKey = ownerKey,
            forceResync = forceResync
        )
    }

    override fun schedulePeriodicDocumentSyncToTelegramChat(
        targetChatId: Long,
        forumTopicId: Int?,
        chatTitle: String?,
        folderPath: String?,
        intervalHours: Long,
        requireWifi: Boolean
    ): UUID {
        return TelegramCloudDocumentSyncWorker.enqueuePeriodic(
            context = appContext,
            targetChatId = targetChatId,
            forumTopicId = forumTopicId,
            chatTitle = chatTitle,
            folderPath = folderPath,
            intervalHours = intervalHours,
            ownerKey = ownerKey,
            requireWifi = requireWifi
        )
    }

    override fun cancelDocumentSync(targetChatId: Long?) {
        TelegramCloudDocumentSyncWorker.cancel(appContext, targetChatId)
    }

    override fun observeDocumentSyncWork(workId: UUID): Flow<WorkInfo?> {
        return TelegramCloudDocumentSyncWorker.observeWorkById(appContext, workId)
    }

    override fun observeDocumentSyncForChat(targetChatId: Long): Flow<List<WorkInfo>> {
        return TelegramCloudDocumentSyncWorker.observeWorkForChat(appContext, targetChatId)
    }

    override fun startTelegramFileSyncService(
        targetChatId: Long?,
        topicId: Int?,
        fileId: String?,
        folderPath: String?,
        forceAll: Boolean
    ) {
        TelegramFileSyncService.start(
            context = appContext,
            chatId = targetChatId,
            topicId = topicId,
            fileId = fileId,
            folderPath = folderPath,
            forceAll = forceAll
        )
    }

    override fun stopTelegramFileSyncService() {
        TelegramFileSyncService.stop(appContext)
    }
}

private fun extractContentSnippet(localFile: File?, mimeType: String?, fileName: String): String? {
    if (localFile == null || !localFile.exists() || !localFile.isFile) return null
    return try {
        val lowerName = fileName.lowercase()
        val lowerMime = mimeType.orEmpty().lowercase()
        if (lowerMime.startsWith("text/") || lowerName.endsWith(".txt") || lowerName.endsWith(".md") ||
            lowerName.endsWith(".json") || lowerName.endsWith(".csv") || lowerName.endsWith(".xml") ||
            lowerName.endsWith(".log") || lowerName.endsWith(".kt") || lowerName.endsWith(".java") ||
            lowerName.endsWith(".html") || lowerName.endsWith(".css") || lowerName.endsWith(".js")
        ) {
            localFile.bufferedReader().use { reader ->
                val buffer = CharArray(300)
                val read = reader.read(buffer, 0, 300)
                if (read > 0) {
                    String(buffer, 0, read).trim().replace(Regex("\\s+"), " ")
                } else null
            }
        } else {
            val ext = fileName.substringAfterLast('.', "").uppercase()
            if (ext.isNotEmpty()) {
                "$ext • ${formatFileSize(localFile.length())}"
            } else null
        }
    } catch (_: Exception) {
        null
    }
}
