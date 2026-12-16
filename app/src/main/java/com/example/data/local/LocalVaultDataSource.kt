package com.example.data.local

import com.example.data.model.SyncActivity
import com.example.data.model.TransferState
import com.example.data.model.TransferTask
import com.example.data.model.TransferType
import com.example.data.model.VaultFile
import com.example.data.model.VaultFolder
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Date

/**
 * Local storage abstraction over Room for TeleVault files, folder hierarchy & Forum Topic bindings,
 * Telegram upload queue state, and offline sync activity logs.
 */
interface LocalVaultDataSource {
    fun observeFiles(ownerKey: String, includeSecret: Boolean = true): Flow<List<LocalVaultFileEntity>>
    fun observeTrashFiles(ownerKey: String): Flow<List<LocalVaultFileEntity>>
    fun observeFolders(ownerKey: String, includeSecret: Boolean = true): Flow<List<LocalVaultFolderEntity>>
    fun searchFilesWithSnippets(ownerKey: String, query: String, includeSecret: Boolean = true): Flow<List<LocalVaultFileEntity>>
    fun observeActivities(ownerKey: String): Flow<List<SyncActivity>>
    fun observeQueuedOrFailedFiles(ownerKey: String): Flow<List<LocalVaultFileEntity>>

    suspend fun moveFileToTrash(fileId: String)
    suspend fun restoreFileFromTrash(fileId: String)
    suspend fun emptyTrash(ownerKey: String)

    suspend fun getFilesOnce(ownerKey: String): List<LocalVaultFileEntity>
    suspend fun getFoldersOnce(ownerKey: String): List<LocalVaultFolderEntity>
    suspend fun getFolderByPath(ownerKey: String, fullPath: String): LocalVaultFolderEntity?
    suspend fun updateFolderTopicId(ownerKey: String, fullPath: String, topicId: Int)
    suspend fun getUnsyncedFilesOnce(ownerKey: String): List<LocalVaultFileEntity>
    suspend fun getFileById(fileId: String): LocalVaultFileEntity?

    suspend fun upsertFile(file: LocalVaultFileEntity)
    suspend fun updateFileSyncState(
        fileId: String,
        syncStatus: String,
        telegramFileId: String? = null,
        telegramMessageId: String? = null,
        telegramChunkFileIds: String? = null,
        telegramChunkMessageIds: String? = null,
        chunkCount: Int? = null,
        telegramTargetChatId: Long? = null,
        telegramTopicId: Int? = null,
        retryCount: Int = 0,
        lastSyncError: String? = null,
        syncedAtMs: Long? = null
    )
    suspend fun updateFileLocalPath(fileId: String, localPath: String?)
    suspend fun updateFileFolder(fileId: String, folderPath: String)
    suspend fun updateFilesFolder(fileIds: List<String>, folderPath: String)
    suspend fun updateFileSecretStatus(fileId: String, isSecret: Boolean)
    suspend fun updateFolderSecretStatus(folderId: String, isSecret: Boolean)
    suspend fun updateFileContentSnippet(fileId: String, snippet: String?)
    suspend fun updateFileTags(fileId: String, tagsCsv: String)
    suspend fun updateFileOfflinePinned(fileId: String, pinned: Boolean)
    suspend fun updateFolderTopicBinding(ownerKey: String, fullPath: String, topicId: Int?, topicName: String?)
    suspend fun deleteFileById(fileId: String)

    suspend fun upsertFolder(folder: LocalVaultFolderEntity)
    suspend fun insertActivity(activity: LocalSyncActivityEntity)

    fun observeTransferTasks(): Flow<List<VaultTransferTaskEntity>>
    fun observeActiveTransferTasks(): Flow<List<VaultTransferTaskEntity>>
    suspend fun upsertTransferTask(task: VaultTransferTaskEntity)
    suspend fun getTransferTaskById(taskId: String): VaultTransferTaskEntity?
    suspend fun updateTransferProgress(taskId: String, state: String, progress: Float, bytesTransferred: Long)
    suspend fun updateTransferState(taskId: String, state: String, errorMessage: String?)
    suspend fun clearFinishedTransferTasks()
    suspend fun deleteTransferTask(taskId: String)
}

class RoomLocalVaultDataSource(
    private val dao: VaultDao
) : LocalVaultDataSource {

    override fun observeFiles(ownerKey: String, includeSecret: Boolean): Flow<List<LocalVaultFileEntity>> =
        dao.observeFilesForUser(ownerKey, includeSecret)

    override fun observeTrashFiles(ownerKey: String): Flow<List<LocalVaultFileEntity>> =
        dao.observeTrashFilesForUser(ownerKey)

    override suspend fun moveFileToTrash(fileId: String) {
        dao.moveFileToTrash(fileId)
    }

    override suspend fun restoreFileFromTrash(fileId: String) {
        dao.restoreFileFromTrash(fileId)
    }

    override suspend fun emptyTrash(ownerKey: String) {
        dao.emptyTrash(ownerKey)
    }

    override fun observeFolders(ownerKey: String, includeSecret: Boolean): Flow<List<LocalVaultFolderEntity>> =
        dao.observeFoldersForUser(ownerKey, includeSecret)

    override fun searchFilesWithSnippets(ownerKey: String, query: String, includeSecret: Boolean): Flow<List<LocalVaultFileEntity>> =
        dao.searchFilesWithSnippets(ownerKey, query, includeSecret)

    override suspend fun updateFileSecretStatus(fileId: String, isSecret: Boolean) {
        dao.updateFileSecretStatus(fileId, isSecret)
    }

    override suspend fun updateFolderSecretStatus(folderId: String, isSecret: Boolean) {
        dao.updateFolderSecretStatus(folderId, isSecret)
    }

    override suspend fun updateFileContentSnippet(fileId: String, snippet: String?) {
        dao.updateFileContentSnippet(fileId, snippet)
    }

    override suspend fun updateFileTags(fileId: String, tagsCsv: String) {
        dao.updateFileTags(fileId, tagsCsv)
    }

    override suspend fun updateFileOfflinePinned(fileId: String, pinned: Boolean) {
        dao.updateFileOfflinePinned(fileId, pinned)
    }

    override suspend fun updateFolderTopicBinding(
        ownerKey: String,
        fullPath: String,
        topicId: Int?,
        topicName: String?
    ) {
        dao.updateFolderTopicBinding(ownerKey, fullPath, topicId, topicName)
    }

    override fun observeActivities(ownerKey: String): Flow<List<SyncActivity>> =
        dao.observeActivitiesForUser(ownerKey).map { entities ->
            entities.map { entity ->
                SyncActivity(
                    id = entity.id,
                    userId = entity.userId,
                    actionType = entity.actionType,
                    summary = entity.summary,
                    status = entity.status,
                    bytesProcessed = entity.bytesProcessed,
                    createdAt = Timestamp(Date(entity.createdAtEpochMs))
                )
            }
        }

    override fun observeQueuedOrFailedFiles(ownerKey: String): Flow<List<LocalVaultFileEntity>> =
        dao.observeQueuedOrFailedFiles(ownerKey)

    override suspend fun getFilesOnce(ownerKey: String): List<LocalVaultFileEntity> =
        dao.getFilesForUserOnce(ownerKey)

    override suspend fun getFoldersOnce(ownerKey: String): List<LocalVaultFolderEntity> =
        dao.getFoldersForUserOnce(ownerKey)

    override suspend fun getFolderByPath(ownerKey: String, fullPath: String): LocalVaultFolderEntity? =
        dao.getFolderByPath(ownerKey, fullPath)

    override suspend fun updateFolderTopicId(ownerKey: String, fullPath: String, topicId: Int) {
        dao.updateFolderTopicId(ownerKey, fullPath, topicId, System.currentTimeMillis())
    }

    override suspend fun getUnsyncedFilesOnce(ownerKey: String): List<LocalVaultFileEntity> =
        dao.getUnsyncedFilesOnce(ownerKey)

    override suspend fun getFileById(fileId: String): LocalVaultFileEntity? =
        dao.getFileById(fileId)

    override suspend fun upsertFile(file: LocalVaultFileEntity) {
        dao.upsertFile(file)
    }

    override suspend fun updateFileSyncState(
        fileId: String,
        syncStatus: String,
        telegramFileId: String?,
        telegramMessageId: String?,
        telegramChunkFileIds: String?,
        telegramChunkMessageIds: String?,
        chunkCount: Int?,
        telegramTargetChatId: Long?,
        telegramTopicId: Int?,
        retryCount: Int,
        lastSyncError: String?,
        syncedAtMs: Long?
    ) {
        dao.updateFileSyncState(
            fileId = fileId,
            syncStatus = syncStatus,
            telegramFileId = telegramFileId,
            telegramMessageId = telegramMessageId,
            telegramChunkFileIds = telegramChunkFileIds,
            telegramChunkMessageIds = telegramChunkMessageIds,
            chunkCount = chunkCount,
            telegramTargetChatId = telegramTargetChatId,
            telegramTopicId = telegramTopicId,
            retryCount = retryCount,
            lastSyncError = lastSyncError,
            syncedAtMs = syncedAtMs,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    override suspend fun updateFileLocalPath(fileId: String, localPath: String?) {
        dao.updateFileLocalPath(fileId, localPath)
    }

    override suspend fun updateFileFolder(fileId: String, folderPath: String) {
        dao.updateFileFolder(fileId, folderPath)
    }

    override suspend fun updateFilesFolder(fileIds: List<String>, folderPath: String) {
        dao.updateFilesFolder(fileIds, folderPath)
    }

    override suspend fun deleteFileById(fileId: String) {
        dao.deleteFileById(fileId)
    }

    override suspend fun upsertFolder(folder: LocalVaultFolderEntity) {
        dao.upsertFolder(folder)
    }

    override suspend fun insertActivity(activity: LocalSyncActivityEntity) {
        dao.insertActivity(activity)
    }

    override fun observeTransferTasks(): Flow<List<VaultTransferTaskEntity>> =
        dao.observeTransferTasks()

    override fun observeActiveTransferTasks(): Flow<List<VaultTransferTaskEntity>> =
        dao.observeActiveTransferTasks()

    override suspend fun upsertTransferTask(task: VaultTransferTaskEntity) {
        dao.upsertTransferTask(task)
    }

    override suspend fun getTransferTaskById(taskId: String): VaultTransferTaskEntity? =
        dao.getTransferTaskById(taskId)

    override suspend fun updateTransferProgress(
        taskId: String,
        state: String,
        progress: Float,
        bytesTransferred: Long
    ) {
        dao.updateTransferProgress(taskId, state, progress, bytesTransferred)
    }

    override suspend fun updateTransferState(taskId: String, state: String, errorMessage: String?) {
        dao.updateTransferState(taskId, state, errorMessage)
    }

    override suspend fun clearFinishedTransferTasks() {
        dao.clearFinishedTransferTasks()
    }

    override suspend fun deleteTransferTask(taskId: String) {
        dao.deleteTransferTask(taskId)
    }
}

fun LocalVaultFileEntity.toDomainVaultFile(): VaultFile = VaultFile(
    id = id,
    userId = userId,
    name = name,
    folderPath = folderPath,
    category = category,
    mimeType = mimeType,
    sizeBytes = sizeBytes,
    localUri = localPath?.ifBlank { null },
    contentSnippet = contentSnippet,
    isSecret = isSecret,
    tagsCsv = tagsCsv,
    telegramFileId = telegramFileId,
    telegramMessageId = telegramMessageId,
    chunkCount = chunkCount,
    telegramTargetChatId = telegramTargetChatId,
    telegramTopicId = telegramTopicId,
    syncStatus = syncStatus,
    offlinePinned = offlinePinned,
    encryptedLocal = encryptedLocal,
    sha256Hash = sha256Hash,
    deletedAtEpochMs = deletedAtEpochMs
)

fun LocalVaultFolderEntity.toDomainVaultFolder(): VaultFolder = VaultFolder(
    id = id,
    userId = userId,
    name = name,
    parentPath = parentPath,
    fullPath = fullPath,
    folderColor = folderColor,
    itemCount = itemCount,
    isSecret = isSecret,
    telegramTopicId = telegramTopicId,
    telegramTopicName = telegramTopicName
)

fun VaultTransferTaskEntity.toDomainTransferTask(): TransferTask = TransferTask(
    id = id,
    fileId = fileId,
    fileName = fileName,
    transferType = runCatching { TransferType.valueOf(transferType) }.getOrDefault(TransferType.UPLOAD),
    state = runCatching { TransferState.valueOf(state) }.getOrDefault(TransferState.QUEUED),
    progress = progress,
    bytesTransferred = bytesTransferred,
    totalBytes = totalBytes,
    errorMessage = errorMessage,
    createdAt = createdAtEpochMs,
    updatedAt = updatedAtEpochMs
)
