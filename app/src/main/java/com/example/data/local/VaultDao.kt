package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {
    @Query(
        "SELECT * FROM local_vault_files " +
            "WHERE userId = :userId AND (:includeSecret = 1 OR isSecret = 0) AND deletedAtEpochMs IS NULL " +
            "ORDER BY updatedAtEpochMs DESC"
    )
    fun observeFilesForUser(userId: String, includeSecret: Boolean): Flow<List<LocalVaultFileEntity>>

    @Query(
        "SELECT * FROM local_vault_files " +
            "WHERE userId = :userId AND deletedAtEpochMs IS NOT NULL " +
            "ORDER BY deletedAtEpochMs DESC"
    )
    fun observeTrashFilesForUser(userId: String): Flow<List<LocalVaultFileEntity>>

    @Query("UPDATE local_vault_files SET deletedAtEpochMs = :timestamp, updatedAtEpochMs = :timestamp WHERE id = :fileId")
    suspend fun moveFileToTrash(fileId: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE local_vault_files SET deletedAtEpochMs = NULL, updatedAtEpochMs = :timestamp WHERE id = :fileId")
    suspend fun restoreFileFromTrash(fileId: String, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM local_vault_files WHERE userId = :userId AND deletedAtEpochMs IS NOT NULL")
    suspend fun emptyTrash(userId: String)

    @Query("SELECT * FROM local_vault_files WHERE userId = :userId ORDER BY updatedAtEpochMs DESC")
    fun observeAllFilesForUser(userId: String): Flow<List<LocalVaultFileEntity>>

    @Query(
        "SELECT * FROM local_vault_files " +
            "WHERE userId = :userId " +
            "AND (:includeSecret = 1 OR isSecret = 0) " +
            "AND (name LIKE '%' || :query || '%' OR (contentSnippet IS NOT NULL AND contentSnippet LIKE '%' || :query || '%') OR tagsCsv LIKE '%' || :query || '%') " +
            "ORDER BY updatedAtEpochMs DESC"
    )
    fun searchFilesWithSnippets(userId: String, query: String, includeSecret: Boolean): Flow<List<LocalVaultFileEntity>>

    @Query("SELECT * FROM local_vault_files WHERE userId = :userId")
    suspend fun getFilesForUserOnce(userId: String): List<LocalVaultFileEntity>

    @Query(
        "SELECT * FROM local_vault_files " +
            "WHERE userId = :userId AND syncStatus IN ('PENDING', 'ERROR', 'LOCAL_ONLY') " +
            "ORDER BY updatedAtEpochMs ASC"
    )
    suspend fun getUnsyncedFilesOnce(userId: String): List<LocalVaultFileEntity>

    @Query(
        "SELECT * FROM local_vault_files " +
            "WHERE userId = :userId AND syncStatus IN ('PENDING', 'ERROR') " +
            "ORDER BY updatedAtEpochMs ASC"
    )
    fun observeQueuedOrFailedFiles(userId: String): Flow<List<LocalVaultFileEntity>>

    @Query("SELECT * FROM local_vault_files WHERE id = :fileId LIMIT 1")
    suspend fun getFileById(fileId: String): LocalVaultFileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFile(file: LocalVaultFileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFiles(files: List<LocalVaultFileEntity>)

    @Query(
        "UPDATE local_vault_files SET " +
            "syncStatus = :syncStatus, " +
            "telegramFileId = COALESCE(:telegramFileId, telegramFileId), " +
            "telegramMessageId = COALESCE(:telegramMessageId, telegramMessageId), " +
            "telegramChunkFileIds = COALESCE(:telegramChunkFileIds, telegramChunkFileIds), " +
            "telegramChunkMessageIds = COALESCE(:telegramChunkMessageIds, telegramChunkMessageIds), " +
            "chunkCount = COALESCE(:chunkCount, chunkCount), " +
            "telegramTargetChatId = COALESCE(:telegramTargetChatId, telegramTargetChatId), " +
            "telegramTopicId = COALESCE(:telegramTopicId, telegramTopicId), " +
            "syncRetryCount = :retryCount, " +
            "lastSyncError = :lastSyncError, " +
            "lastSyncedAtEpochMs = COALESCE(:syncedAtMs, lastSyncedAtEpochMs), " +
            "updatedAtEpochMs = :updatedAtMs " +
            "WHERE id = :fileId"
    )
    suspend fun updateFileSyncState(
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
        syncedAtMs: Long?,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM local_vault_files WHERE id = :fileId")
    suspend fun deleteFileById(fileId: String)

    @Query(
        "SELECT * FROM local_vault_folders " +
            "WHERE userId = :userId AND (:includeSecret = 1 OR isSecret = 0) " +
            "ORDER BY fullPath ASC"
    )
    fun observeFoldersForUser(userId: String, includeSecret: Boolean): Flow<List<LocalVaultFolderEntity>>

    @Query("SELECT * FROM local_vault_folders WHERE userId = :userId ORDER BY fullPath ASC")
    fun observeAllFoldersForUser(userId: String): Flow<List<LocalVaultFolderEntity>>

    @Query("SELECT * FROM local_vault_folders WHERE userId = :userId")
    suspend fun getFoldersForUserOnce(userId: String): List<LocalVaultFolderEntity>

    @Query("SELECT * FROM local_vault_folders WHERE userId = :userId AND fullPath = :fullPath LIMIT 1")
    suspend fun getFolderByPath(userId: String, fullPath: String): LocalVaultFolderEntity?

    @Query("UPDATE local_vault_folders SET telegramTopicId = :topicId, updatedAtEpochMs = :updatedAtMs WHERE userId = :userId AND fullPath = :fullPath")
    suspend fun updateFolderTopicId(
        userId: String,
        fullPath: String,
        topicId: Int,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: LocalVaultFolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolders(folders: List<LocalVaultFolderEntity>)

    @Query("DELETE FROM local_vault_folders WHERE id = :folderId")
    suspend fun deleteFolderById(folderId: String)

    @Query("UPDATE local_vault_files SET localPath = :localPath, updatedAtEpochMs = :updatedAtMs WHERE id = :fileId")
    suspend fun updateFileLocalPath(
        fileId: String,
        localPath: String?,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("UPDATE local_vault_files SET folderPath = :folderPath, updatedAtEpochMs = :updatedAtMs WHERE id = :fileId")
    suspend fun updateFileFolder(
        fileId: String,
        folderPath: String,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("UPDATE local_vault_files SET folderPath = :folderPath, updatedAtEpochMs = :updatedAtMs WHERE id IN (:fileIds)")
    suspend fun updateFilesFolder(
        fileIds: List<String>,
        folderPath: String,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("UPDATE local_vault_files SET isSecret = :isSecret, updatedAtEpochMs = :updatedAtMs WHERE id = :fileId")
    suspend fun updateFileSecretStatus(
        fileId: String,
        isSecret: Boolean,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("UPDATE local_vault_folders SET isSecret = :isSecret, updatedAtEpochMs = :updatedAtMs WHERE id = :folderId")
    suspend fun updateFolderSecretStatus(
        folderId: String,
        isSecret: Boolean,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("UPDATE local_vault_files SET contentSnippet = :snippet, updatedAtEpochMs = :updatedAtMs WHERE id = :fileId")
    suspend fun updateFileContentSnippet(
        fileId: String,
        snippet: String?,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("UPDATE local_vault_files SET tagsCsv = :tagsCsv, updatedAtEpochMs = :updatedAtMs WHERE id = :fileId")
    suspend fun updateFileTags(
        fileId: String,
        tagsCsv: String,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("UPDATE local_vault_files SET offlinePinned = :pinned, updatedAtEpochMs = :updatedAtMs WHERE id = :fileId")
    suspend fun updateFileOfflinePinned(
        fileId: String,
        pinned: Boolean,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("UPDATE local_vault_folders SET telegramTopicId = :topicId, telegramTopicName = :topicName, updatedAtEpochMs = :updatedAtMs WHERE userId = :userId AND fullPath = :fullPath")
    suspend fun updateFolderTopicBinding(
        userId: String,
        fullPath: String,
        topicId: Int?,
        topicName: String?,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("SELECT * FROM local_sync_activities WHERE userId = :userId ORDER BY createdAtEpochMs DESC LIMIT 50")
    fun observeActivitiesForUser(userId: String): Flow<List<LocalSyncActivityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivity(activity: LocalSyncActivityEntity)

    // Transfer Tasks
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransferTask(task: VaultTransferTaskEntity)

    @Query("SELECT * FROM local_transfer_tasks ORDER BY updatedAtEpochMs DESC")
    fun observeTransferTasks(): Flow<List<VaultTransferTaskEntity>>

    @Query("SELECT * FROM local_transfer_tasks WHERE state IN ('QUEUED', 'RUNNING', 'PAUSED') ORDER BY createdAtEpochMs ASC")
    fun observeActiveTransferTasks(): Flow<List<VaultTransferTaskEntity>>

    @Query("SELECT * FROM local_transfer_tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTransferTaskById(taskId: String): VaultTransferTaskEntity?

    @Query("UPDATE local_transfer_tasks SET state = :state, progress = :progress, bytesTransferred = :bytesTransferred, updatedAtEpochMs = :updatedAtMs WHERE id = :taskId")
    suspend fun updateTransferProgress(
        taskId: String,
        state: String,
        progress: Float,
        bytesTransferred: Long,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("UPDATE local_transfer_tasks SET state = :state, errorMessage = :errorMessage, updatedAtEpochMs = :updatedAtMs WHERE id = :taskId")
    suspend fun updateTransferState(
        taskId: String,
        state: String,
        errorMessage: String?,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM local_transfer_tasks WHERE state IN ('COMPLETED', 'FAILED', 'CANCELLED')")
    suspend fun clearFinishedTransferTasks()

    @Query("DELETE FROM local_transfer_tasks WHERE id = :taskId")
    suspend fun deleteTransferTask(taskId: String)
}
