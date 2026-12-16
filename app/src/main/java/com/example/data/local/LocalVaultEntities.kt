package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "local_vault_files")
data class LocalVaultFileEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val folderPath: String,
    val category: String,
    val mimeType: String,
    val sizeBytes: Long,
    val localPath: String? = null,
    val contentSnippet: String? = null,
    val isSecret: Boolean = false,
    val tagsCsv: String = "",
    val telegramFileId: String? = null,
    val telegramMessageId: String? = null,
    val telegramChunkFileIds: String? = null,
    val telegramChunkMessageIds: String? = null,
    val chunkCount: Int = 1,
    val telegramTargetChatId: Long? = null,
    val telegramTopicId: Int? = null,
    val syncStatus: String,
    val syncRetryCount: Int = 0,
    val lastSyncError: String? = null,
    val lastSyncedAtEpochMs: Long? = null,
    val offlinePinned: Boolean,
    val encryptedLocal: Boolean,
    val sha256Hash: String? = null,
    val deletedAtEpochMs: Long? = null,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_transfer_tasks")
data class VaultTransferTaskEntity(
    @PrimaryKey val id: String,
    val fileId: String,
    val fileName: String,
    val transferType: String,
    val state: String,
    val progress: Float = 0f,
    val bytesTransferred: Long = 0L,
    val totalBytes: Long = 0L,
    val errorMessage: String? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_vault_folders")
data class LocalVaultFolderEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val parentPath: String,
    val fullPath: String,
    val folderColor: String,
    val itemCount: Long = 0L,
    val isSecret: Boolean = false,
    val telegramTopicId: Int? = null,
    val telegramTopicName: String? = null,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_sync_activities")
data class LocalSyncActivityEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val actionType: String,
    val summary: String,
    val status: String,
    val bytesProcessed: Long = 0L,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)
