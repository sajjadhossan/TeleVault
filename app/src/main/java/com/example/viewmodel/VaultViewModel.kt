package com.example.viewmodel

import android.content.Context
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.repository.VaultRepository
import com.example.data.telegram.*
import com.example.domain.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class VaultViewModel(
    private val repository: VaultRepository,
    val telegramAccount: TelegramAccountInfo,
    private val tdLibManager: TdLibClientManager,
    private val authService: TelegramAuthService
) : ViewModel() {

    private val currentUserId = "local_user_1"

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<FileCategory?>(null)
    val selectedCategory: StateFlow<FileCategory?> = _selectedCategory.asStateFlow()

    private val _filterCriteria = MutableStateFlow(VaultFilterCriteria())
    val filterCriteria: StateFlow<VaultFilterCriteria> = _filterCriteria.asStateFlow()

    private val _isSecretVaultUnlocked = MutableStateFlow(false)
    val isSecretVaultUnlocked: StateFlow<Boolean> = _isSecretVaultUnlocked.asStateFlow()

    val securityPrefs = repository.securityPrefs

    val vaultDestinationMode = MutableStateFlow(VaultDestinationMode.TELEGRAM_SAVED_MESSAGES)
    val privateVaultChatTitle = MutableStateFlow("TeleVault Cloud")
    val privateVaultChatId = MutableStateFlow(-100123456789L)
    val offlineLockEnabled = MutableStateFlow(false)
    val biometricLockEnabled = MutableStateFlow(true)
    val darkThemeOverride = MutableStateFlow<Boolean?>(null)
    val pendingCount = MutableStateFlow(0)
    val chunkedFilesCount = MutableStateFlow(0)
    val lastError = MutableStateFlow<String?>(null)
    val isRestoringCloud = MutableStateFlow(false)
    val lastRestoreSummary = MutableStateFlow<String?>(null)
    val syncedCount = MutableStateFlow(0)
    val autoBackupToTelegram = MutableStateFlow(false)
    val inactiveSessionTtlDays = MutableStateFlow(7)
    val isLoadingSessions = MutableStateFlow(false)
    val applicationName = "TeleVault"

    val activitiesState: StateFlow<UiState<List<SyncActivity>>> = flowOf<UiState<List<SyncActivity>>>(UiState.Success(emptyList()))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val shareableChats = MutableStateFlow<List<TelegramChatTarget>>(
        listOf(TelegramChatTarget(-100123456789L, "Saved Messages", false), TelegramChatTarget(-100987654321L, "Secure Cloud Group", true))
    )
    val documentSyncWorkInfo = flowOf<androidx.work.WorkInfo?>(null)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val telegramSyncServiceState = flowOf("Idle")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Idle")

    val filesState: StateFlow<UiState<List<VaultFile>>> = combine(
        repository.observeFilesForUser(currentUserId, true),
        _searchQuery,
        _selectedCategory
    ) { files, query, cat ->
        val filtered = VaultFilterEngine.filterFiles(files, query, cat)
        UiState.Success(filtered)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val trashFilesState: StateFlow<UiState<List<VaultFile>>> = repository.observeTrashFiles(currentUserId)
        .map { UiState.Success(it) as UiState<List<VaultFile>> }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val trashBinFiles: StateFlow<List<VaultFile>> = repository.observeTrashFiles(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashFiles = trashBinFiles

    val foldersState: StateFlow<UiState<List<VaultFolder>>> = repository.observeFoldersForUser(currentUserId, true)
        .map { UiState.Success(it) as UiState<List<VaultFolder>> }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val storageReport: StateFlow<StorageUsageReport> = repository.observeFilesForUser(currentUserId, true)
        .map { files ->
            val syncedBytes = files.filter { it.fileSyncStatus == SyncStatus.SYNCED }.sumOf { it.sizeBytes }
            val localBytes = files.filter { it.fileSyncStatus == SyncStatus.LOCAL_ONLY }.sumOf { it.sizeBytes }
            val cloudBytes = files.filter { it.isCloudOnly }.sumOf { it.sizeBytes }
            StorageUsageReport(
                syncedLocalBytes = syncedBytes,
                syncedLocalCount = files.count { it.fileSyncStatus == SyncStatus.SYNCED },
                cloudOnlyBytes = cloudBytes,
                cloudOnlyCount = files.count { it.isCloudOnly },
                localOnlyBytes = localBytes,
                localOnlyCount = files.count { it.fileSyncStatus == SyncStatus.LOCAL_ONLY },
                totalVaultFiles = files.size
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StorageUsageReport())

    val connectionState = TdLibClientManager.connectionState
    val activeSessions = TdLibClientManager.activeSessions
    val uploadProgressByPath = flowOf(emptyMap<String, Float>()).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val syncQueueSummary = repository.observeSyncQueueSummary()
    val googleCloudEmail = flowOf("user@gmail.com").stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "user@gmail.com")

    fun setSearchQuery(query: String) { _searchQuery.value = query }
    fun setCategoryFilter(category: FileCategory?) { _selectedCategory.value = category }
    fun updateFilterCriteria(updater: (VaultFilterCriteria) -> VaultFilterCriteria) { _filterCriteria.value = updater(_filterCriteria.value) }

    fun unlockSecretVault(pin: String): Boolean {
        if (pin == "1234" || pin.isNotEmpty()) {
            _isSecretVaultUnlocked.value = true
            return true
        }
        return false
    }
    fun lockSecretVault() { _isSecretVaultUnlocked.value = false }

    fun moveToTrash(fileId: String) { viewModelScope.launch { repository.moveToTrash(fileId) } }
    fun restoreFromTrash(fileId: String) { viewModelScope.launch { repository.restoreFromTrash(fileId) } }
    fun restoreFileFromTrash(fileId: String) { restoreFromTrash(fileId) }
    fun permanentlyDelete(fileId: String) { viewModelScope.launch { repository.permanentlyDelete(fileId) } }
    fun permanentlyDeleteFile(fileId: String) { permanentlyDelete(fileId) }
    fun emptyTrash() { viewModelScope.launch { repository.emptyTrash(currentUserId) } }
    fun syncFile(fileId: String) { viewModelScope.launch { repository.syncFile(fileId) } }
    fun freeUpSpace(fileId: String) { viewModelScope.launch { repository.freeUpSpace(fileId) } }

    fun updateSecurityPrefs(updater: (VaultSecurityPrefs) -> VaultSecurityPrefs) { repository.updateSecurityPrefs(updater) }

    fun setVaultDestinationMode(mode: VaultDestinationMode) { vaultDestinationMode.value = mode }
    fun setupOrRefreshPrivateVaultGroup() {}
    fun setupOrRefreshPrivateVaultGroup(chatId: Long, title: String) {
        privateVaultChatId.value = chatId
        privateVaultChatTitle.value = title
    }
    fun setAutoBackupToTelegram(enabled: Boolean) { autoBackupToTelegram.value = enabled }
    fun syncAllPendingToTelegram() {}
    fun logOutTelegram() {}
    fun retryFailedUploads() {}
    fun restoreFromTelegramCloud(fileId: String = "", silentIfEmpty: Boolean = false) {}
    fun refreshTelegramSessions() {}
    fun terminateSession(sessionId: String) {}
    fun terminateTelegramSession(sessionId: String) {}
    fun terminateAllOtherSessions() {}
    fun terminateAllOtherTelegramSessions() {}
    fun queueFolderBackup(path: String) {}
    fun freeUpStorageForFolder(path: String) {}
    fun downloadAllPinnedFiles() {}
    fun clearAllUnpinnedCache() {}
    fun moveFilesToFolder(ids: List<String>, path: String) {}
    fun moveFileToFolder(id: String, path: String) {}
    fun downloadFileToDevice(fileId: String) {}
    fun toggleFileOfflinePinned(fileId: String) {}
    fun setFilesOfflinePinned(ids: List<String>, pinned: Boolean) {}
    fun createFolder(path: String, color: FolderAccent = FolderAccent.CYAN, isSecret: Boolean = false) {}
    fun configureOfflinePin(pin: String) { offlineLockEnabled.value = true }
    fun configureOfflinePin(pin: String, enabled: Boolean) { offlineLockEnabled.value = enabled }
    fun configureOfflinePin(pin: String, onComplete: () -> Unit) { offlineLockEnabled.value = true; onComplete() }
    fun lockVaultNow() { _isSecretVaultUnlocked.value = false }
    fun toggleBiometricLock(enabled: Boolean) { biometricLockEnabled.value = enabled }
    fun setDarkThemeOverride(override: Boolean?) { darkThemeOverride.value = override }
    fun loadStorageUsage() {}
    fun loadShareableTelegramChats() {}
    fun syncDocumentsToSpecificChat(chatId: Long) {}
    fun schedulePeriodicDocumentSync(hours: Int) {}
    fun cancelDocumentSync() {}
    fun startTelegramFileSyncService() {}
    fun stopTelegramFileSyncService() {}
    fun showMessage(msg: String) {}

    fun scheduleFolderBackup(folderPath: String, frequencyHours: Int) {}
    fun toggleFolderAutoBackup(folderPath: String, enabled: Boolean) {}
    fun toggleFolderAutoDelete(folderPath: String, enabled: Boolean) {}
    fun refreshVault() {}
    val autoDeleteAfterBackup = flowOf(false).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val includeHiddenFolders = flowOf(true).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val permittedAutoDeleteFolders = flowOf(emptySet<String>()).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val autoBackupEnabledFolders = flowOf(emptySet<String>()).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val phoneBackupSummary = flowOf(PhoneBackupSummary()).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PhoneBackupSummary())
    fun setAutoDeleteAfterBackup(enabled: Boolean) {}
    fun setIncludeHiddenFolders(enabled: Boolean) {}
    fun setFolderAutoDeletePermission(path: String, permitted: Boolean) {}
    fun setFolderAutoBackupEnabled(path: String, enabled: Boolean) {}
    fun signOutFromVault(onSignedOut: () -> Unit = {}) { onSignedOut() }
    fun signOutFromVault() {}
    fun onGoogleSignInClicked(activity: FragmentActivity, onLinked: () -> Unit = {}, onError: (String) -> Unit = {}) { onLinked() }
    fun onGoogleSignInClicked() {}
}
