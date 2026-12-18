package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.telegram.*
import com.example.domain.*
import kotlinx.coroutines.flow.*

class VaultRepository(
    private val context: Context,
    private val dao: VaultDao,
    private val preferences: VaultPreferences,
    private val telegramClient: TelegramFileSyncClient,
    private val scannerEngine: FileScannerEngine
) {
    val securityPrefs: StateFlow<VaultSecurityPrefs> = preferences.securityPrefs

    fun observeFilesForUser(userId: String, includeSecret: Boolean): Flow<List<VaultFile>> {
        return dao.observeFilesForUser(userId, includeSecret)
            .map { list -> list.map { it.toDomainVaultFile() } }
    }

    fun observeTrashFiles(userId: String): Flow<List<VaultFile>> {
        return dao.observeTrashFilesForUser(userId)
            .map { list -> list.map { it.toDomainVaultFile() } }
    }

    fun observeFoldersForUser(userId: String, includeSecret: Boolean): Flow<List<VaultFolder>> {
        return dao.observeFoldersForUser(userId, includeSecret)
            .map { list -> list.map { it.toDomainVaultFolder() } }
    }

    fun observeSyncQueueSummary(): Flow<SyncQueueSummary> {
        return flowOf(SyncQueueSummary(pendingUploadCount = 0, pendingDownloadCount = 0))
    }

    suspend fun moveToTrash(fileId: String) {
        dao.moveFileToTrash(fileId)
    }

    suspend fun restoreFromTrash(fileId: String) {
        dao.restoreFileFromTrash(fileId)
    }

    suspend fun permanentlyDelete(fileId: String) {
        dao.deleteFileById(fileId)
    }

    suspend fun emptyTrash(userId: String) {
        dao.emptyTrash(userId)
    }

    suspend fun syncFile(fileId: String) {
        // Sync implementation
    }

    suspend fun freeUpSpace(fileId: String) {
        dao.updateFileLocalPath(fileId, null)
    }

    fun updateSecurityPrefs(updater: (VaultSecurityPrefs) -> VaultSecurityPrefs) {
        preferences.updateSecurityPrefs(updater)
    }
}
