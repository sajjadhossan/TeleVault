package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.fragment.app.FragmentActivity
import com.example.ui.auth.BiometricAuthHelper
import com.example.data.local.LocalVaultFileEntity
import com.example.data.local.VaultDestinationMode
import com.example.data.local.VaultSecurityPrefs
import com.example.data.model.ActivityAction
import com.example.data.model.FileCategory
import com.example.data.model.FolderAccent
import com.example.data.model.FolderBackupProgress
import com.example.data.model.PhoneBackupSummary
import com.example.data.model.StorageUsageReport
import com.example.data.model.SyncActivity
import com.example.data.model.SyncStatus
import com.example.data.model.TransferTask
import com.example.data.model.UiState
import com.example.data.model.VaultFile
import com.example.data.model.VaultFolder
import com.example.data.model.VaultFilterCriteria
import com.example.data.model.VaultSortOrder
import com.example.data.model.VaultDateFilter
import com.example.data.model.VaultSizeFilter
import com.example.data.model.VaultSyncFilter
import com.example.data.repository.SyncQueueSummary
import com.example.data.repository.VaultRepository
import com.example.data.telegram.CloudStreamProgress
import com.example.data.telegram.TdConnectionState
import com.example.data.telegram.TdLibClientManager
import com.example.data.telegram.TelegramAccountInfo
import com.example.data.telegram.TelegramAuthService
import com.example.data.telegram.TelegramChatTarget
import com.example.data.telegram.TelegramDeviceSession
import com.example.domain.DocumentPaperSize
import com.example.domain.DocumentProcessor
import com.example.domain.DocumentClassifierModule
import com.example.domain.DocumentClassificationResult
import com.example.domain.PdfQuality
import com.example.domain.FormatConverterEngine
import com.example.data.sync.TelegramFileSyncService
import com.example.data.sync.TelegramSyncState
import com.example.domain.ImageOutputFormat
import com.example.domain.PhotoOptimizerEngine
import com.example.domain.ScannedFileCandidate
import com.example.ui.auth.authStateFlow
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.work.WorkInfo
import kotlinx.coroutines.flow.flowOf
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class VaultViewModel(
    private val repository: VaultRepository,
    val telegramAccount: TelegramAccountInfo,
    private val tdLibManager: TdLibClientManager,
    private val authService: TelegramAuthService
) : ViewModel() {

    private companion object {
        const val TAG = "VaultViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private val firebaseUserFlow = Firebase.auth.authStateFlow()

    val googleCloudEmail: StateFlow<String?> = firebaseUserFlow
        .map { it?.email }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), Firebase.auth.currentUser?.email)

    val uploadProgressByPath: StateFlow<Map<String, Float>> = repository.syncCoordinator
        .observeUploadProgress()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())
    val connectionState: StateFlow<TdConnectionState> = authService.connectionState
    val activeSessions: StateFlow<List<TelegramDeviceSession>> = authService.activeSessions
    val isLoadingSessions: StateFlow<Boolean> = authService.isLoadingSessions
    val inactiveSessionTtlDays: StateFlow<Int> = authService.inactiveSessionTtlDays

    val syncQueueSummary: StateFlow<SyncQueueSummary> = repository.observeSyncQueueSummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SyncQueueSummary())

    private val optionalCloudFolders = firebaseUserFlow.flatMapLatest { user ->
        repository.observeOptionalCloudFolders(user?.uid)
    }

    private val optionalCloudFiles = firebaseUserFlow.flatMapLatest { user ->
        repository.observeOptionalCloudFiles(user?.uid)
    }

    private val optionalCloudActivities = firebaseUserFlow.flatMapLatest { user ->
        repository.observeOptionalCloudActivities(user?.uid)
    }

    private val _isSecretVaultUnlocked = MutableStateFlow(false)
    val isSecretVaultUnlocked: StateFlow<Boolean> = _isSecretVaultUnlocked.asStateFlow()

    val foldersState: StateFlow<UiState<List<VaultFolder>>> = combine(
        repository.observeLocalFolders(),
        optionalCloudFolders,
        _isSecretVaultUnlocked
    ) { localFolders, cloudFolders, isSecretUnlocked ->
        val merged = linkedMapOf<String, VaultFolder>()
        cloudFolders.forEach { cloud ->
            if (isSecretUnlocked || !cloud.isSecret) {
                merged[cloud.fullPath] = cloud
            }
        }
        localFolders.forEach { local ->
            if (isSecretUnlocked || !local.isSecret) {
                merged[local.fullPath] = VaultFolder(
                    id = local.id,
                    userId = local.userId,
                    name = local.name,
                    parentPath = local.parentPath,
                    fullPath = local.fullPath,
                    folderColor = local.folderColor,
                    itemCount = local.itemCount,
                    isSecret = local.isSecret,
                    telegramTopicId = local.telegramTopicId,
                    telegramTopicName = local.telegramTopicName
                )
            }
        }
        UiState.Success(merged.values.sortedBy { it.fullPath }) as UiState<List<VaultFolder>>
    }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(UiState.Error(error.message ?: "Failed to load folders"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val filesState: StateFlow<UiState<List<VaultFile>>> = combine(
        repository.observeLocalFiles(),
        optionalCloudFiles,
        _isSecretVaultUnlocked
    ) { localFiles, cloudFiles, isSecretUnlocked ->
        val merged = mergeFiles(cloudFiles, localFiles)
        val filtered = if (isSecretUnlocked) merged else merged.filter { !it.isSecret }
        UiState.Success(filtered) as UiState<List<VaultFile>>
    }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(UiState.Error(error.message ?: "Failed to load files"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activitiesState: StateFlow<UiState<List<SyncActivity>>> = combine(
        repository.observeLocalActivities(),
        optionalCloudActivities
    ) { localActs, cloudActs ->
        val byId = linkedMapOf<String, SyncActivity>()
        localActs.forEach { byId[it.id] = it }
        cloudActs.forEach { if (!byId.containsKey(it.id)) byId[it.id] = it }
        val sorted = byId.values.sortedByDescending { it.createdAt?.seconds ?: 0L }
        UiState.Success(sorted) as UiState<List<SyncActivity>>
    }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(UiState.Error(error.message ?: "Failed to load sync activities"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val securityPrefs: StateFlow<VaultSecurityPrefs> = repository.securityPrefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), VaultSecurityPrefs())

    private val _currentFolderPath = MutableStateFlow("/")
    val currentFolderPath: StateFlow<String> = _currentFolderPath.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _busyLabel = MutableStateFlow<String?>(null)
    val busyLabel: StateFlow<String?> = _busyLabel.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _vaultUnlocked = MutableStateFlow(false)
    val vaultUnlocked: StateFlow<Boolean> = _vaultUnlocked.asStateFlow()

    private val _shareableChats = MutableStateFlow<List<TelegramChatTarget>>(emptyList())
    val shareableChats: StateFlow<List<TelegramChatTarget>> = _shareableChats.asStateFlow()

    private val _isLoadingChats = MutableStateFlow(false)
    val isLoadingChats: StateFlow<Boolean> = _isLoadingChats.asStateFlow()

    private val _isRestoringCloud = MutableStateFlow(false)
    val isRestoringCloud: StateFlow<Boolean> = _isRestoringCloud.asStateFlow()

    private val _lastRestoreSummary = MutableStateFlow<String?>(null)
    val lastRestoreSummary: StateFlow<String?> = _lastRestoreSummary.asStateFlow()

    // Background Transfers (Task 4)
    val activeTransfers: StateFlow<List<TransferTask>> = repository.observeActiveTransfers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val allTransfers: StateFlow<List<TransferTask>> = repository.observeTransferTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // Storage Optimizer & Cloud-Only Cleaner (Task 5)
    private val _storageUsageReport = MutableStateFlow(StorageUsageReport())
    val storageUsageReport: StateFlow<StorageUsageReport> = _storageUsageReport.asStateFlow()

    // Full Phone Auto-Backup & Folder Hub
    val folderBackupProgressList: StateFlow<List<FolderBackupProgress>> = repository.observeFolderBackupProgress()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val phoneBackupSummary: StateFlow<PhoneBackupSummary> = repository.observePhoneBackupSummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PhoneBackupSummary())

    val permittedAutoDeleteFolders: StateFlow<Set<String>> = repository.permittedAutoDeleteFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val autoBackupEnabledFolders: StateFlow<Set<String>> = repository.autoBackupEnabledFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    init {
        viewModelScope.launch {
            repository.ensureUserVaultInitialized()
            repository.scanAndSyncLocalVault()
            authService.refreshActiveSessions()
            loadStorageUsage()
            // New-phone / fresh-install Two-Way Auto-Restore when local index is empty
            if (repository.getLocalFileCount() == 0) {
                restoreFromTelegramCloud(silentIfEmpty = true)
            }
        }
    }

    private fun mergeFiles(cloud: List<VaultFile>, local: List<LocalVaultFileEntity>): List<VaultFile> {
        val byId = linkedMapOf<String, VaultFile>()
        cloud.forEach { cloudFile ->
            byId[cloudFile.id] = cloudFile
        }
        local.forEach { entity ->
            byId[entity.id] = VaultFile(
                id = entity.id,
                userId = entity.userId,
                name = entity.name,
                folderPath = entity.folderPath,
                category = entity.category,
                mimeType = entity.mimeType,
                sizeBytes = entity.sizeBytes,
                localUri = entity.localPath,
                contentSnippet = entity.contentSnippet,
                isSecret = entity.isSecret,
                tagsCsv = entity.tagsCsv,
                telegramFileId = entity.telegramFileId,
                telegramMessageId = entity.telegramMessageId,
                chunkCount = entity.chunkCount,
                telegramTargetChatId = entity.telegramTargetChatId,
                telegramTopicId = entity.telegramTopicId,
                syncStatus = entity.syncStatus,
                offlinePinned = entity.offlinePinned,
                encryptedLocal = entity.encryptedLocal,
                sha256Hash = entity.sha256Hash
            )
        }
        return byId.values.toList()
    }

    fun unlockSecretVaultWithBiometrics(activity: FragmentActivity) {
        BiometricAuthHelper.authenticate(
            activity = activity,
            title = "Unlock Secret Vault",
            subtitle = "Verify fingerprint, face, or lock screen to open secret vault",
            onSuccess = {
                _isSecretVaultUnlocked.value = true
                showMessage("Secret Vault Unlocked")
            },
            onError = { err ->
                showMessage("Authentication: $err")
            }
        )
    }

    fun unlockSecretVaultDirect() {
        _isSecretVaultUnlocked.value = true
        showMessage("Secret Vault Unlocked")
    }

    fun lockSecretVault() {
        _isSecretVaultUnlocked.value = false
        showMessage("Secret Vault Locked")
    }

    fun toggleBiometricLock(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBiometricLockEnabled(enabled)
            showMessage(if (enabled) "Biometric Lock Enabled" else "Biometric Lock Disabled")
        }
    }

    fun toggleSecretFile(file: VaultFile) {
        viewModelScope.launch {
            val newSecret = !file.isSecret
            repository.toggleSecretFile(file.id, newSecret)
            showMessage(if (newSecret) "Moved to Secret Vault" else "Removed from Secret Vault")
        }
    }

    fun toggleSecretFolder(folder: VaultFolder) {
        viewModelScope.launch {
            val newSecret = !folder.isSecret
            repository.toggleSecretFolder(folder.id, newSecret)
            showMessage(if (newSecret) "Marked as Secret Folder" else "Unmarked as Secret Folder")
        }
    }

    fun createSecretFolder(name: String, parentPath: String = "/") {
        viewModelScope.launch {
            repository.createFolder(
                name = name,
                parentPath = parentPath,
                accent = FolderAccent.VIOLET,
                isSecret = true
            )
            showMessage("Created secret folder: $name")
        }
    }

    private val _filterCriteria = MutableStateFlow(VaultFilterCriteria())
    val filterCriteria: StateFlow<VaultFilterCriteria> = _filterCriteria.asStateFlow()

    val availableTags: StateFlow<List<String>> = filesState.map { state ->
        val files = (state as? UiState.Success)?.data.orEmpty()
        files.flatMap { it.tags }.distinct().sorted()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val tagCounts: StateFlow<Map<String, Int>> = filesState.map { state ->
        val files = (state as? UiState.Success)?.data.orEmpty()
        val counts = mutableMapOf<String, Int>()
        files.forEach { file ->
            file.tags.forEach { tag ->
                counts[tag] = (counts[tag] ?: 0) + 1
            }
        }
        counts
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    fun updateFilterCriteria(update: (VaultFilterCriteria) -> VaultFilterCriteria) {
        _filterCriteria.value = update(_filterCriteria.value)
    }

    fun selectCategoryFilter(category: FileCategory?) {
        _filterCriteria.value = _filterCriteria.value.copy(
            selectedCategory = if (_filterCriteria.value.selectedCategory == category) null else category
        )
    }

    fun selectTagFilter(tag: String?) {
        _filterCriteria.value = _filterCriteria.value.copy(
            selectedTag = if (_filterCriteria.value.selectedTag == tag) null else tag,
            selectedTags = if (tag != null && !_filterCriteria.value.selectedTags.contains(tag)) {
                setOf(tag)
            } else emptySet()
        )
    }

    fun toggleTagFilter(tag: String) {
        val currentSet = _filterCriteria.value.selectedTags
        val newSet = if (currentSet.contains(tag)) {
            currentSet - tag
        } else {
            currentSet + tag
        }
        _filterCriteria.value = _filterCriteria.value.copy(
            selectedTags = newSet,
            selectedTag = if (newSet.size == 1) newSet.first() else null
        )
    }

    fun clearTagFilters() {
        _filterCriteria.value = _filterCriteria.value.copy(
            selectedTag = null,
            selectedTags = emptySet()
        )
    }

    fun setOnlyDocumentsFilter(enabled: Boolean) {
        _filterCriteria.value = _filterCriteria.value.copy(onlyDocuments = enabled)
    }

    fun setSearchEntireVault(enabled: Boolean) {
        _filterCriteria.value = _filterCriteria.value.copy(searchEntireVault = enabled)
    }

    fun clearSearchAndFilters() {
        _searchQuery.value = ""
        _filterCriteria.value = VaultFilterCriteria()
    }

    fun setSortOrder(order: VaultSortOrder) {
        _filterCriteria.value = _filterCriteria.value.copy(sortOrder = order)
    }

    fun resetFilters() {
        _filterCriteria.value = VaultFilterCriteria()
    }

    fun addTagToFile(file: VaultFile, newTag: String) {
        val cleanTag = newTag.trim().removePrefix("#").replace(",", "").take(30)
        if (cleanTag.isBlank()) return
        val updated = (file.tags + cleanTag).distinct()
        viewModelScope.launch {
            repository.updateFileTags(file.id, updated)
            showMessage("Added tag #$cleanTag")
        }
    }

    fun removeTagFromFile(file: VaultFile, tagToRemove: String) {
        val updated = file.tags.filterNot { it.equals(tagToRemove, ignoreCase = true) }
        viewModelScope.launch {
            repository.updateFileTags(file.id, updated)
            showMessage("Removed tag #$tagToRemove")
        }
    }

    fun setFileTags(file: VaultFile, tags: List<String>) {
        viewModelScope.launch {
            repository.updateFileTags(file.id, tags)
            showMessage("Updated tags for ${file.name}")
        }
    }

    fun bindFolderToTelegramTopic(folder: VaultFolder, topicId: Int?, topicName: String?) {
        viewModelScope.launch {
            repository.bindFolderToTopic(folder.fullPath, topicId, topicName)
            showMessage("Bound ${folder.name} to ${topicName ?: "Topic #$topicId"}")
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun navigateToFolder(path: String) {
        _currentFolderPath.value = repository.scannerEngine.normalizeFolderPath(path)
    }

    fun navigateUpFolder(): Boolean {
        val current = _currentFolderPath.value
        if (current == "/") return false
        val parent = current.substringBeforeLast('/', "")
        _currentFolderPath.value = if (parent.isBlank()) "/" else parent
        return true
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun createFolder(name: String, accent: FolderAccent, isSecret: Boolean = false) {
        viewModelScope.launch {
            runBusy("Creating folder…") {
                val res = repository.createFolder(name, _currentFolderPath.value, accent, isSecret)
                _snackbarMessage.value = res.fold(
                    onSuccess = { "Created folder $it" },
                    onFailure = { it.message ?: "Unable to create folder" }
                )
            }
        }
    }

    fun moveFileToFolder(file: VaultFile, targetFolderPath: String) {
        viewModelScope.launch {
            val res = repository.moveFileToFolder(file.id, targetFolderPath)
            _snackbarMessage.value = res.fold(
                onSuccess = { "Moved ${file.name} to $targetFolderPath" },
                onFailure = { it.localizedMessage ?: "Failed to move file" }
            )
        }
    }

    fun moveFilesToFolder(files: List<VaultFile>, targetFolderPath: String) {
        viewModelScope.launch {
            val res = repository.moveFilesToFolder(files.map { it.id }, targetFolderPath)
            _snackbarMessage.value = res.fold(
                onSuccess = { "Moved $it file(s) to $targetFolderPath" },
                onFailure = { it.localizedMessage ?: "Failed to move files" }
            )
        }
    }

    fun rescanLocalVault() {
        viewModelScope.launch {
            runBusy("Scanning TeleVault storage…") {
                val res = repository.scanAndSyncLocalVault()
                _snackbarMessage.value = res.fold(
                    onSuccess = { "Indexed $it file(s) • Auto-backup active." },
                    onFailure = { it.message ?: "Local scan failed" }
                )
            }
        }
    }

    fun scanAndSyncLocalVault() = rescanLocalVault()

    fun scanSafFolderTree(treeUri: Uri) {
        viewModelScope.launch {
            runBusy("Scanning folder & queueing Telegram backup…") {
                val res = repository.scanSafFolderTree(treeUri)
                _snackbarMessage.value = res.fold(
                    onSuccess = { "Scanned $it file(s) — automatically backing up to Telegram Saved Messages." },
                    onFailure = { it.message ?: "Folder scan failed" }
                )
            }
        }
    }

    fun importMediaOrDocs(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            runBusy("Importing ${uris.size} file(s)…") {
                val res = repository.importPickedUris(uris, _currentFolderPath.value)
                _snackbarMessage.value = res.fold(
                    onSuccess = { count ->
                        if (securityPrefs.value.autoBackupToTelegram) {
                            "Added $count file(s) — backing up to Telegram Saved Messages."
                        } else {
                            "Imported $count file(s) into local offline vault."
                        }
                    },
                    onFailure = { it.message ?: "Import failed" }
                )
            }
        }
    }

    fun syncFileToTelegram(file: VaultFile) {
        viewModelScope.launch {
            runBusy("Backing up ${file.name} to Telegram…") {
                val res = repository.syncFileToTelegram(file)
                _snackbarMessage.value = res.fold(
                    onSuccess = { it },
                    onFailure = { it.message ?: "Telegram backup failed" }
                )
            }
        }
    }

    fun syncAllPendingToTelegram() {
        val summary = syncQueueSummary.value
        val remaining = summary.pendingCount + summary.failedCount
        if (remaining == 0) {
            _snackbarMessage.value = "All vault files are already backed up to Telegram!"
            return
        }
        viewModelScope.launch {
            runBusy("Backing up $remaining file(s) to Telegram Saved Messages…") {
                val synced = repository.syncPendingQueueNow()
                _snackbarMessage.value = "Backed up $synced of $remaining file(s) to Telegram."
            }
        }
    }

    fun retryFailedUploads() {
        val failed = syncQueueSummary.value.failedCount
        if (failed == 0) {
            _snackbarMessage.value = "No failed uploads in the sync queue."
            return
        }
        viewModelScope.launch {
            runBusy("Retrying $failed failed Telegram upload(s)…") {
                val recovered = repository.retryFailedUploads()
                _snackbarMessage.value = "Retried $failed failed upload(s): $recovered succeeded."
            }
        }
    }

    fun setAutoBackupToTelegram(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoBackupToTelegram(enabled)
            val targetLabel = if (securityPrefs.value.vaultDestinationMode == VaultDestinationMode.PRIVATE_GROUP) {
                securityPrefs.value.privateVaultChatTitle
            } else {
                "Saved Messages"
            }
            _snackbarMessage.value = if (enabled) {
                "Auto-backup to $targetLabel enabled."
            } else {
                "Auto-backup paused (you can still back up files manually)."
            }
        }
    }

    fun setVaultDestinationMode(mode: VaultDestinationMode) {
        viewModelScope.launch {
            runBusy(
                if (mode == VaultDestinationMode.PRIVATE_GROUP) "Configuring Dedicated Private Vault Group…"
                else "Switching backup destination to Saved Messages…"
            ) {
                repository.setVaultDestinationMode(mode)
                _snackbarMessage.value = if (mode == VaultDestinationMode.PRIVATE_GROUP) {
                    "Uploads now go to Dedicated Private Group (${securityPrefs.value.privateVaultChatTitle})."
                } else {
                    "Uploads now go to Telegram Saved Messages."
                }
            }
        }
    }

    fun setupOrRefreshPrivateVaultGroup(customTitle: String? = null) {
        viewModelScope.launch {
            runBusy("Connecting Dedicated Private Vault Group…") {
                repository.ensurePrivateVaultGroupReady(customTitle).fold(
                    onSuccess = { group ->
                        val topicNote = if (group.isForumEnabled) " (Forum Topics ON)" else ""
                        _snackbarMessage.value = "Private Vault Group ready: ${group.title}$topicNote"
                    },
                    onFailure = { err ->
                        _snackbarMessage.value = err.message ?: "Unable to set up Private Vault Group"
                    }
                )
            }
        }
    }

    fun loadShareableTelegramChats() {
        viewModelScope.launch {
            _isLoadingChats.value = true
            repository.loadShareableTelegramChats().fold(
                onSuccess = { chats -> _shareableChats.value = chats },
                onFailure = { err ->
                    _snackbarMessage.value = err.message ?: "Unable to load Telegram chats"
                }
            )
            _isLoadingChats.value = false
        }
    }

    fun shareFileToTelegramChat(
        file: VaultFile,
        targetChat: TelegramChatTarget,
        hideForwardHeader: Boolean = false
    ) {
        viewModelScope.launch {
            runBusy("Sharing ${file.name} to ${targetChat.title}…") {
                repository.shareFileToTelegramChat(file, targetChat, hideForwardHeader).fold(
                    onSuccess = { msg -> _snackbarMessage.value = msg },
                    onFailure = { err -> _snackbarMessage.value = err.message ?: "Telegram share failed" }
                )
            }
        }
    }

    fun restoreFromTelegramCloud(silentIfEmpty: Boolean = false) {
        if (_isRestoringCloud.value) return
        viewModelScope.launch {
            _isRestoringCloud.value = true
            try {
                repository.restoreIndexFromTelegramCloud().fold(
                    onSuccess = { report ->
                        val summary = if (report.restoredFiles > 0 || report.restoredFolders > 0) {
                            "Restored ${report.restoredFiles} file(s) & ${report.restoredFolders} folder(s) from Telegram Cloud."
                        } else {
                            "Vault index is up to date (${report.scannedMessages} cloud item(s) checked)."
                        }
                        _lastRestoreSummary.value = summary
                        if (!silentIfEmpty || report.restoredFiles > 0) {
                            _snackbarMessage.value = summary
                        }
                    },
                    onFailure = { err ->
                        if (!silentIfEmpty) {
                            _snackbarMessage.value = err.message ?: "Telegram Cloud restore failed"
                        }
                    }
                )
            } finally {
                _isRestoringCloud.value = false
            }
        }
    }

    fun onGoogleCloudLinked() {
        viewModelScope.launch {
            runBusy("Syncing metadata to Firebase Cloud…") {
                repository.syncVaultMetadataToFirestore().fold(
                    onSuccess = { _snackbarMessage.value = "Google Cloud multi-device metadata sync active." },
                    onFailure = { _snackbarMessage.value = it.message ?: "Cloud metadata sync failed" }
                )
            }
        }
    }

    fun logOutTelegram() {
        authService.logOutSession()
    }

    fun refreshTelegramSessions() {
        viewModelScope.launch {
            authService.refreshActiveSessions().onFailure { err ->
                _snackbarMessage.value = err.message ?: "Unable to refresh Telegram sessions"
            }
        }
    }

    fun terminateTelegramSession(sessionId: Long) {
        viewModelScope.launch {
            runBusy("Terminating remote Telegram session…") {
                authService.terminateSession(sessionId).fold(
                    onSuccess = { _snackbarMessage.value = "Remote Telegram session terminated." },
                    onFailure = { _snackbarMessage.value = it.message ?: "Failed to terminate session" }
                )
            }
        }
    }

    fun terminateAllOtherTelegramSessions() {
        viewModelScope.launch {
            runBusy("Terminating all other Telegram sessions…") {
                authService.terminateAllOtherSessions().fold(
                    onSuccess = { _snackbarMessage.value = "All other Telegram sessions terminated." },
                    onFailure = { _snackbarMessage.value = it.message ?: "Failed to terminate other sessions" }
                )
            }
        }
    }

    fun toggleOfflineEncryption(file: VaultFile) {
        viewModelScope.launch {
            runBusy(if (file.encryptedLocal) "Decrypting ${file.name}…" else "Encrypting ${file.name} (AES-256)…") {
                val res = repository.toggleOfflineEncryption(file)
                _snackbarMessage.value = res.fold(
                    onSuccess = { encrypted ->
                        if (encrypted) "${file.name} locked with AES-256-GCM offline encryption."
                        else "${file.name} decrypted for standard access."
                    },
                    onFailure = { it.message ?: "Encryption toggle failed" }
                )
            }
        }
    }

    fun renameOrMoveFile(file: VaultFile, newName: String, newFolder: String) {
        viewModelScope.launch {
            runBusy("Updating file…") {
                val res = repository.renameOrMoveFile(file, newName, newFolder)
                _snackbarMessage.value = res.fold(
                    onSuccess = { "Updated ${newName.trim()} in $newFolder" },
                    onFailure = { it.message ?: "Update failed" }
                )
            }
        }
    }

    fun deleteFile(file: VaultFile) {
        viewModelScope.launch {
            runBusy("Moving ${file.name} to Trash…") {
                val res = repository.moveFileToTrash(file.id)
                _snackbarMessage.value = res.fold(
                    onSuccess = { "Moved ${file.name} to Telegram Cloud Trash Bin" },
                    onFailure = { it.message ?: "Move to trash failed" }
                )
            }
        }
    }

    suspend fun resolveReadableFile(file: VaultFile): File? = repository.resolveReadableFile(file)

    // --- Document Classifier Module ---
    fun classifyDocument(
        bitmap: Bitmap? = null,
        title: String? = null,
        width: Int = 0,
        height: Int = 0
    ): DocumentClassificationResult {
        return DocumentClassifierModule.classifyDocument(bitmap, title, width, height)
    }

    // --- Document Scanner ---
    fun saveScannedDocument(
        pages: List<Bitmap>,
        title: String,
        asPdf: Boolean,
        quality: PdfQuality = PdfQuality.STANDARD,
        paperSize: DocumentPaperSize = DocumentPaperSize.A4,
        passwordLock: String? = null,
        includePageNumbers: Boolean = true,
        customFooterNote: String? = null,
        targetTelegramChatId: Long? = null,
        forumTopicId: Int? = null,
        chatTitle: String? = null,
        syncWithTelegram: Boolean = false,
        tags: List<String> = emptyList(),
        onSaved: (VaultFile) -> Unit = {}
    ) {
        if (pages.isEmpty()) return
        viewModelScope.launch {
            runBusy(if (asPdf) "Building shadow-cleared PDF (${paperSize.label}, ${quality.label})…" else "Saving scanned image…") {
                val safeTitle = repository.scannerEngine.sanitizeFileName(title.ifBlank { "Scan_${System.currentTimeMillis()}" })
                val scansDir = repository.scannerEngine.resolveSafeVaultFile("/Scans").apply { mkdirs() }
                val outFile: File
                val mime: String
                val cat: FileCategory

                if (asPdf) {
                    outFile = File(scansDir, "${safeTitle.removeSuffix(".pdf")}.pdf")
                    DocumentProcessor.savePagesAsPdf(
                        pages = pages,
                        outputFile = outFile,
                        quality = quality,
                        paperSize = paperSize,
                        passwordLock = passwordLock,
                        includePageNumbers = includePageNumbers,
                        customFooterNote = customFooterNote
                    )
                    mime = "application/pdf"
                    cat = FileCategory.PDF
                } else {
                    outFile = File(scansDir, "${safeTitle.removeSuffix(".jpg")}.jpg")
                    withContext(Dispatchers.IO) {
                        FileOutputStream(outFile).use { fos ->
                            pages.first().compress(Bitmap.CompressFormat.JPEG, 92, fos)
                        }
                    }
                    mime = "image/jpeg"
                    cat = FileCategory.PHOTO
                }

                val candidate = ScannedFileCandidate(
                    name = outFile.name,
                    folderPath = "/Scans",
                    mimeType = mime,
                    category = cat,
                    sizeBytes = outFile.length(),
                    localFile = outFile,
                    sha256Hash = repository.cryptoManager.computeSha256(outFile),
                    initialTags = tags
                )
                val res = repository.registerScannedOrCreatedFile(candidate, ActivityAction.DOCUMENT_SCAN)
                res.fold(
                    onSuccess = { saved ->
                        if (tags.isNotEmpty() && saved.tags.isEmpty()) {
                            repository.updateFileTags(saved.id, tags)
                        }
                        if (syncWithTelegram) {
                            val resolvedChatId = targetTelegramChatId ?: securityPrefs.value.privateVaultChatId ?: 0L
                            val workId = repository.scheduleDocumentSyncToTelegramChat(
                                targetChatId = resolvedChatId,
                                forumTopicId = forumTopicId,
                                chatTitle = chatTitle ?: if (resolvedChatId != 0L) "Chat $resolvedChatId" else "Telegram Cloud",
                                folderPath = "/Scans",
                                documentIds = listOf(saved.id),
                                forceResync = true
                            )
                            _lastDocumentSyncWorkId.value = workId
                            _snackbarMessage.value = "Saved ${saved.name} & sync enqueued to Telegram!"
                        } else {
                            _snackbarMessage.value = "Saved ${saved.name} to /Scans & backing up to Telegram"
                        }
                        onSaved(saved)
                    },
                    onFailure = { _snackbarMessage.value = it.message ?: "Failed to save scan" }
                )
            }
        }
    }

    /**
     * Stitches multiple pages into a single vertical long image and stores in /Scans vault.
     */
    fun saveLongImageDocument(
        pages: List<Bitmap>,
        title: String,
        includeHeader: Boolean = true,
        onSaved: (VaultFile) -> Unit = {}
    ) {
        if (pages.isEmpty()) return
        viewModelScope.launch {
            runBusy("Stitching ${pages.size} pages into seamless Long Image…") {
                val safeTitle = repository.scannerEngine.sanitizeFileName(title.ifBlank { "Scan_${System.currentTimeMillis()}" })
                val scansDir = repository.scannerEngine.resolveSafeVaultFile("/Scans").apply { mkdirs() }
                val outFile = File(scansDir, "${safeTitle.removeSuffix(".jpg")}_long.jpg")

                val longBmp = DocumentProcessor.stitchPagesToLongImage(
                    pages = pages,
                    includeHeaderTitle = if (includeHeader) safeTitle else null
                )

                withContext(Dispatchers.IO) {
                    FileOutputStream(outFile).use { fos ->
                        longBmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                    }
                }
                longBmp.recycle()

                val candidate = ScannedFileCandidate(
                    name = outFile.name,
                    folderPath = "/Scans",
                    mimeType = "image/jpeg",
                    category = FileCategory.PHOTO,
                    sizeBytes = outFile.length(),
                    localFile = outFile,
                    sha256Hash = repository.cryptoManager.computeSha256(outFile)
                )
                val res = repository.registerScannedOrCreatedFile(candidate, ActivityAction.DOCUMENT_SCAN)
                res.fold(
                    onSuccess = { saved ->
                        _snackbarMessage.value = "Stitched Long Image saved to /Scans (${pages.size} pages)"
                        onSaved(saved)
                    },
                    onFailure = { _snackbarMessage.value = it.message ?: "Failed to save long image" }
                )
            }
        }
    }

    // --- Photo Crop & Compression ---
    fun saveOptimizedPhoto(
        bitmap: Bitmap,
        baseName: String,
        quality: Int,
        maxDimension: Int,
        format: ImageOutputFormat,
        onSaved: (VaultFile) -> Unit = {}
    ) {
        viewModelScope.launch {
            runBusy("Compressing & saving photo…") {
                val safeBase = repository.scannerEngine.sanitizeFileName(baseName.substringBeforeLast('.'))
                val outDir = repository.scannerEngine.resolveSafeVaultFile("/Converted").apply { mkdirs() }
                val outFile = File(outDir, "${safeBase}_opt_${System.currentTimeMillis() % 10000}.${format.ext}")
                PhotoOptimizerEngine.saveOptimizedPhoto(bitmap, outFile, quality, maxDimension, format)

                val candidate = ScannedFileCandidate(
                    name = outFile.name,
                    folderPath = "/Converted",
                    mimeType = format.mimeType,
                    category = FileCategory.PHOTO,
                    sizeBytes = outFile.length(),
                    localFile = outFile,
                    sha256Hash = repository.cryptoManager.computeSha256(outFile)
                )
                val res = repository.registerScannedOrCreatedFile(candidate, ActivityAction.COMPRESS_PHOTO)
                res.fold(
                    onSuccess = { saved ->
                        _snackbarMessage.value = "Saved ${saved.name} & backing up to Telegram"
                        onSaved(saved)
                    },
                    onFailure = { _snackbarMessage.value = it.message ?: "Failed to save optimized photo" }
                )
            }
        }
    }

    // --- Format Conversions ---
    fun convertPdfToExcel(pdfFile: VaultFile, onConverted: (VaultFile) -> Unit = {}) {
        viewModelScope.launch {
            runBusy("Converting ${pdfFile.name} → Excel (.xlsx)…") {
                val readable = repository.resolveReadableFile(pdfFile)
                    ?: run {
                        _snackbarMessage.value = "Local PDF file unavailable."
                        return@runBusy
                    }
                val outDir = repository.scannerEngine.resolveSafeVaultFile("/Converted").apply { mkdirs() }
                val outFile = File(outDir, "${readable.nameWithoutExtension}.xlsx")
                FormatConverterEngine.convertPdfToExcel(readable, outFile)

                val candidate = ScannedFileCandidate(
                    name = outFile.name,
                    folderPath = "/Converted",
                    mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    category = FileCategory.EXCEL,
                    sizeBytes = outFile.length(),
                    localFile = outFile,
                    sha256Hash = repository.cryptoManager.computeSha256(outFile)
                )
                repository.registerScannedOrCreatedFile(candidate, ActivityAction.CONVERT_FORMAT).fold(
                    onSuccess = { saved ->
                        _snackbarMessage.value = "Converted to ${saved.name} & backing up to Telegram"
                        onConverted(saved)
                    },
                    onFailure = { _snackbarMessage.value = it.message ?: "Conversion save failed" }
                )
            }
        }
    }

    fun convertSpreadsheetToPdf(sheetFile: VaultFile, onConverted: (VaultFile) -> Unit = {}) {
        viewModelScope.launch {
            runBusy("Converting ${sheetFile.name} → PDF…") {
                val readable = repository.resolveReadableFile(sheetFile)
                    ?: run {
                        _snackbarMessage.value = "Local spreadsheet file unavailable."
                        return@runBusy
                    }
                val outDir = repository.scannerEngine.resolveSafeVaultFile("/Converted").apply { mkdirs() }
                val outFile = File(outDir, "${readable.nameWithoutExtension}.pdf")
                FormatConverterEngine.convertSpreadsheetToPdf(readable, outFile)

                val candidate = ScannedFileCandidate(
                    name = outFile.name,
                    folderPath = "/Converted",
                    mimeType = "application/pdf",
                    category = FileCategory.PDF,
                    sizeBytes = outFile.length(),
                    localFile = outFile,
                    sha256Hash = repository.cryptoManager.computeSha256(outFile)
                )
                repository.registerScannedOrCreatedFile(candidate, ActivityAction.CONVERT_FORMAT).fold(
                    onSuccess = { saved ->
                        _snackbarMessage.value = "Exported ${saved.name} & backing up to Telegram"
                        onConverted(saved)
                    },
                    onFailure = { _snackbarMessage.value = it.message ?: "Conversion save failed" }
                )
            }
        }
    }

    fun convertPdfToImages(pdfFile: VaultFile) {
        viewModelScope.launch {
            runBusy("Rendering ${pdfFile.name} pages → PNG…") {
                val readable = repository.resolveReadableFile(pdfFile)
                    ?: run {
                        _snackbarMessage.value = "Local PDF file unavailable."
                        return@runBusy
                    }
                val outDir = repository.scannerEngine.resolveSafeVaultFile("/Converted").apply { mkdirs() }
                val images = FormatConverterEngine.convertPdfToImages(readable, outDir)
                var count = 0
                images.forEach { img ->
                    val candidate = ScannedFileCandidate(
                        name = img.name,
                        folderPath = "/Converted",
                        mimeType = "image/png",
                        category = FileCategory.PHOTO,
                        sizeBytes = img.length(),
                        localFile = img,
                        sha256Hash = repository.cryptoManager.computeSha256(img)
                    )
                    if (repository.registerScannedOrCreatedFile(candidate, ActivityAction.CONVERT_FORMAT).isSuccess) {
                        count++
                    }
                }
                _snackbarMessage.value = "Exported $count PNG page(s) & backing up to Telegram"
            }
        }
    }

    fun convertImageToPdf(imageFile: VaultFile, onConverted: (VaultFile) -> Unit = {}) {
        viewModelScope.launch {
            runBusy("Converting ${imageFile.name} → PDF…") {
                val readable = repository.resolveReadableFile(imageFile)
                    ?: run {
                        _snackbarMessage.value = "Local image file unavailable."
                        return@runBusy
                    }
                val outDir = repository.scannerEngine.resolveSafeVaultFile("/Converted").apply { mkdirs() }
                val outFile = File(outDir, "${readable.nameWithoutExtension}.pdf")
                FormatConverterEngine.convertImageToPdf(readable, outFile)

                val candidate = ScannedFileCandidate(
                    name = outFile.name,
                    folderPath = "/Converted",
                    mimeType = "application/pdf",
                    category = FileCategory.PDF,
                    sizeBytes = outFile.length(),
                    localFile = outFile,
                    sha256Hash = repository.cryptoManager.computeSha256(outFile)
                )
                repository.registerScannedOrCreatedFile(candidate, ActivityAction.CONVERT_FORMAT).fold(
                    onSuccess = { saved ->
                        _snackbarMessage.value = "Created ${saved.name} & backing up to Telegram"
                        onConverted(saved)
                    },
                    onFailure = { _snackbarMessage.value = it.message ?: "Image-to-PDF failed" }
                )
            }
        }
    }

    /**
     * Converts multiple scanned images into a single unified multi-page PDF document
     * and synchronizes it with Telegram Cloud via WorkManager.
     */
    fun convertMultipleImagesToPdf(
        imageFiles: List<File>,
        title: String,
        quality: PdfQuality = PdfQuality.STANDARD,
        paperSize: DocumentPaperSize = DocumentPaperSize.A4,
        includePageNumbers: Boolean = true,
        customFooterNote: String? = null,
        targetTelegramChatId: Long? = null,
        forumTopicId: Int? = null,
        chatTitle: String? = null,
        syncWithTelegram: Boolean = true,
        onConverted: (VaultFile) -> Unit = {}
    ) {
        if (imageFiles.isEmpty()) return
        viewModelScope.launch {
            runBusy("Compiling ${imageFiles.size} scanned images into single PDF…") {
                val safeTitle = repository.scannerEngine.sanitizeFileName(
                    title.ifBlank { "Scanned_Merge_${System.currentTimeMillis()}" }
                ).removeSuffix(".pdf") + ".pdf"

                val outDir = repository.scannerEngine.resolveSafeVaultFile("/Scans").apply { mkdirs() }
                val outFile = File(outDir, safeTitle)

                FormatConverterEngine.convertMultipleImagesToPdf(
                    imageFiles = imageFiles,
                    outputPdf = outFile,
                    quality = quality,
                    paperSize = paperSize,
                    includePageNumbers = includePageNumbers,
                    customFooterNote = customFooterNote
                )

                val candidate = ScannedFileCandidate(
                    name = outFile.name,
                    folderPath = "/Scans",
                    mimeType = "application/pdf",
                    category = FileCategory.PDF,
                    sizeBytes = outFile.length(),
                    localFile = outFile,
                    sha256Hash = repository.cryptoManager.computeSha256(outFile)
                )

                repository.registerScannedOrCreatedFile(candidate, ActivityAction.DOCUMENT_SCAN).fold(
                    onSuccess = { saved ->
                        if (syncWithTelegram) {
                            val resolvedChatId = targetTelegramChatId ?: securityPrefs.value.privateVaultChatId ?: 0L
                            val workId = repository.scheduleDocumentSyncToTelegramChat(
                                targetChatId = resolvedChatId,
                                forumTopicId = forumTopicId,
                                chatTitle = chatTitle ?: if (resolvedChatId != 0L) "Chat $resolvedChatId" else "Telegram Cloud",
                                folderPath = "/Scans",
                                documentIds = listOf(saved.id),
                                forceResync = true
                            )
                            _lastDocumentSyncWorkId.value = workId
                            _snackbarMessage.value = "Compiled ${imageFiles.size} images into ${saved.name} & sync enqueued to Telegram!"
                        } else {
                            _snackbarMessage.value = "Compiled ${imageFiles.size} images into ${saved.name}"
                        }
                        onConverted(saved)
                    },
                    onFailure = { err ->
                        _snackbarMessage.value = err.message ?: "Failed to save compiled PDF"
                    }
                )
            }
        }
    }

    /**
     * Converts multiple existing scanned images in the vault to a single PDF.
     */
    fun convertVaultImagesToPdf(
        vaultFiles: List<VaultFile>,
        title: String,
        quality: PdfQuality = PdfQuality.STANDARD,
        paperSize: DocumentPaperSize = DocumentPaperSize.A4,
        includePageNumbers: Boolean = true,
        customFooterNote: String? = null,
        targetTelegramChatId: Long? = null,
        forumTopicId: Int? = null,
        chatTitle: String? = null,
        syncWithTelegram: Boolean = true,
        onConverted: (VaultFile) -> Unit = {}
    ) {
        viewModelScope.launch {
            val readableFiles = withContext(Dispatchers.IO) {
                vaultFiles.mapNotNull { repository.resolveReadableFile(it) }
            }
            if (readableFiles.isEmpty()) {
                _snackbarMessage.value = "Selected image files could not be read."
                return@launch
            }
            convertMultipleImagesToPdf(
                imageFiles = readableFiles,
                title = title,
                quality = quality,
                paperSize = paperSize,
                includePageNumbers = includePageNumbers,
                customFooterNote = customFooterNote,
                targetTelegramChatId = targetTelegramChatId,
                forumTopicId = forumTopicId,
                chatTitle = chatTitle,
                syncWithTelegram = syncWithTelegram,
                onConverted = onConverted
            )
        }
    }

    /**
     * Imports multiple image URIs from the photo picker, compiles them into a single PDF,
     * and syncs the PDF with Telegram Cloud.
     */
    fun convertImageUrisToPdf(
        context: Context,
        uris: List<Uri>,
        title: String,
        quality: PdfQuality = PdfQuality.STANDARD,
        paperSize: DocumentPaperSize = DocumentPaperSize.A4,
        includePageNumbers: Boolean = true,
        customFooterNote: String? = null,
        targetTelegramChatId: Long? = null,
        forumTopicId: Int? = null,
        chatTitle: String? = null,
        syncWithTelegram: Boolean = true,
        onConverted: (VaultFile) -> Unit = {}
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            runBusy("Importing ${uris.size} images for PDF compilation…") {
                val tempFiles = withContext(Dispatchers.IO) {
                    uris.mapIndexedNotNull { idx, uri ->
                        try {
                            val temp = File(context.cacheDir, "scan_import_${System.currentTimeMillis()}_$idx.tmp")
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                temp.outputStream().use { output ->
                                    input.copyTo(output)
                                }
                            }
                            if (temp.exists() && temp.length() > 0L) temp else null
                        } catch (e: Exception) {
                            null
                        }
                    }
                }

                if (tempFiles.isEmpty()) {
                    _snackbarMessage.value = "Failed to load picked images."
                    return@runBusy
                }

                convertMultipleImagesToPdf(
                    imageFiles = tempFiles,
                    title = title,
                    quality = quality,
                    paperSize = paperSize,
                    includePageNumbers = includePageNumbers,
                    customFooterNote = customFooterNote,
                    targetTelegramChatId = targetTelegramChatId,
                    forumTopicId = forumTopicId,
                    chatTitle = chatTitle,
                    syncWithTelegram = syncWithTelegram
                ) { saved ->
                    // Clean up temporary cache files
                    tempFiles.forEach { it.delete() }
                    onConverted(saved)
                }
            }
        }
    }

    fun convertImageFormat(imageFile: VaultFile, targetFormat: ImageOutputFormat) {
        viewModelScope.launch {
            runBusy("Converting ${imageFile.name} → ${targetFormat.label}…") {
                val readable = repository.resolveReadableFile(imageFile)
                    ?: run {
                        _snackbarMessage.value = "Local image file unavailable."
                        return@runBusy
                    }
                val outDir = repository.scannerEngine.resolveSafeVaultFile("/Converted").apply { mkdirs() }
                val outFile = File(outDir, "${readable.nameWithoutExtension}.${targetFormat.ext}")
                FormatConverterEngine.convertImageFormat(readable, outFile, targetFormat)

                val candidate = ScannedFileCandidate(
                    name = outFile.name,
                    folderPath = "/Converted",
                    mimeType = targetFormat.mimeType,
                    category = FileCategory.PHOTO,
                    sizeBytes = outFile.length(),
                    localFile = outFile,
                    sha256Hash = repository.cryptoManager.computeSha256(outFile)
                )
                repository.registerScannedOrCreatedFile(candidate, ActivityAction.CONVERT_FORMAT).fold(
                    onSuccess = { saved -> _snackbarMessage.value = "Converted to ${saved.name} & backing up to Telegram" },
                    onFailure = { _snackbarMessage.value = it.message ?: "Format transcode failed" }
                )
            }
        }
    }

    fun createNewSpreadsheet(fileName: String, rows: List<List<String>>, onCreated: (VaultFile) -> Unit = {}) {
        viewModelScope.launch {
            runBusy("Building Excel workbook (.xlsx)…") {
                val safeName = repository.scannerEngine.sanitizeFileName(fileName.ifBlank { "Workbook_${System.currentTimeMillis() % 10000}" })
                    .removeSuffix(".xlsx")
                val outDir = repository.scannerEngine.resolveSafeVaultFile("/Documents").apply { mkdirs() }
                val outFile = File(outDir, "$safeName.xlsx")
                FormatConverterEngine.createXlsxFromRows("Sheet1", rows, outFile)

                val candidate = ScannedFileCandidate(
                    name = outFile.name,
                    folderPath = "/Documents",
                    mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    category = FileCategory.EXCEL,
                    sizeBytes = outFile.length(),
                    localFile = outFile,
                    sha256Hash = repository.cryptoManager.computeSha256(outFile)
                )
                repository.registerScannedOrCreatedFile(candidate, ActivityAction.CLOUD_SYNC).fold(
                    onSuccess = { saved ->
                        _snackbarMessage.value = "Created ${saved.name} & backing up to Telegram"
                        onCreated(saved)
                    },
                    onFailure = { _snackbarMessage.value = it.message ?: "Failed to create workbook" }
                )
            }
        }
    }

    fun convertPdfToText(pdfFile: VaultFile, onConverted: (VaultFile) -> Unit = {}) {
        viewModelScope.launch {
            runBusy("Extracting text from ${pdfFile.name}…") {
                val readable = repository.resolveReadableFile(pdfFile)
                    ?: run {
                        _snackbarMessage.value = "Local PDF file unavailable."
                        return@runBusy
                    }
                val outDir = repository.scannerEngine.resolveSafeVaultFile("/Converted").apply { mkdirs() }
                val outFile = File(outDir, "${readable.nameWithoutExtension}.txt")
                FormatConverterEngine.convertPdfToText(readable, outFile)

                val candidate = ScannedFileCandidate(
                    name = outFile.name,
                    folderPath = "/Converted",
                    mimeType = "text/plain",
                    category = FileCategory.DOCUMENT,
                    sizeBytes = outFile.length(),
                    localFile = outFile,
                    sha256Hash = repository.cryptoManager.computeSha256(outFile)
                )
                repository.registerScannedOrCreatedFile(candidate, ActivityAction.CONVERT_FORMAT).fold(
                    onSuccess = { saved ->
                        _snackbarMessage.value = "Extracted text to ${saved.name} & backing up to Telegram"
                        onConverted(saved)
                    },
                    onFailure = { _snackbarMessage.value = it.message ?: "Failed to extract text" }
                )
            }
        }
    }

    fun convertTextToPdf(
        textFile: VaultFile,
        title: String? = null,
        paperSize: DocumentPaperSize = DocumentPaperSize.A4,
        includePageNumbers: Boolean = true,
        onConverted: (VaultFile) -> Unit = {}
    ) {
        viewModelScope.launch {
            runBusy("Rendering ${textFile.name} → PDF…") {
                val readable = repository.resolveReadableFile(textFile)
                    ?: run {
                        _snackbarMessage.value = "Local text file unavailable."
                        return@runBusy
                    }
                val outDir = repository.scannerEngine.resolveSafeVaultFile("/Converted").apply { mkdirs() }
                val outFile = File(outDir, "${readable.nameWithoutExtension}.pdf")
                FormatConverterEngine.convertTextToPdf(readable, outFile, title, paperSize, includePageNumbers)

                val candidate = ScannedFileCandidate(
                    name = outFile.name,
                    folderPath = "/Converted",
                    mimeType = "application/pdf",
                    category = FileCategory.PDF,
                    sizeBytes = outFile.length(),
                    localFile = outFile,
                    sha256Hash = repository.cryptoManager.computeSha256(outFile)
                )
                repository.registerScannedOrCreatedFile(candidate, ActivityAction.CONVERT_FORMAT).fold(
                    onSuccess = { saved ->
                        _snackbarMessage.value = "Rendered ${saved.name} & backing up to Telegram"
                        onConverted(saved)
                    },
                    onFailure = { _snackbarMessage.value = it.message ?: "Failed to render PDF" }
                )
            }
        }
    }

    fun convertRawTextToPdf(
        rawText: String,
        title: String,
        paperSize: DocumentPaperSize = DocumentPaperSize.A4,
        includePageNumbers: Boolean = true,
        onConverted: (VaultFile) -> Unit = {}
    ) {
        viewModelScope.launch {
            runBusy("Building PDF from text…") {
                val safeTitle = repository.scannerEngine.sanitizeFileName(title.ifBlank { "Note_${System.currentTimeMillis() % 10000}" })
                    .removeSuffix(".pdf")
                val outDir = repository.scannerEngine.resolveSafeVaultFile("/Documents").apply { mkdirs() }
                val outFile = File(outDir, "$safeTitle.pdf")
                FormatConverterEngine.convertRawTextToPdf(rawText, outFile, safeTitle, paperSize, includePageNumbers)

                val candidate = ScannedFileCandidate(
                    name = outFile.name,
                    folderPath = "/Documents",
                    mimeType = "application/pdf",
                    category = FileCategory.PDF,
                    sizeBytes = outFile.length(),
                    localFile = outFile,
                    sha256Hash = repository.cryptoManager.computeSha256(outFile)
                )
                repository.registerScannedOrCreatedFile(candidate, ActivityAction.CONVERT_FORMAT).fold(
                    onSuccess = { saved ->
                        _snackbarMessage.value = "Created PDF ${saved.name} & backing up to Telegram"
                        onConverted(saved)
                    },
                    onFailure = { _snackbarMessage.value = it.message ?: "Failed to create PDF" }
                )
            }
        }
    }

    fun convertSpreadsheetToCsv(sheetFile: VaultFile, onConverted: (VaultFile) -> Unit = {}) {
        viewModelScope.launch {
            runBusy("Exporting ${sheetFile.name} → CSV…") {
                val readable = repository.resolveReadableFile(sheetFile)
                    ?: run {
                        _snackbarMessage.value = "Local spreadsheet file unavailable."
                        return@runBusy
                    }
                val outDir = repository.scannerEngine.resolveSafeVaultFile("/Converted").apply { mkdirs() }
                val outFile = File(outDir, "${readable.nameWithoutExtension}.csv")
                FormatConverterEngine.convertSpreadsheetToCsv(readable, outFile)

                val candidate = ScannedFileCandidate(
                    name = outFile.name,
                    folderPath = "/Converted",
                    mimeType = "text/csv",
                    category = FileCategory.EXCEL,
                    sizeBytes = outFile.length(),
                    localFile = outFile,
                    sha256Hash = repository.cryptoManager.computeSha256(outFile)
                )
                repository.registerScannedOrCreatedFile(candidate, ActivityAction.CONVERT_FORMAT).fold(
                    onSuccess = { saved ->
                        _snackbarMessage.value = "Exported ${saved.name} & backing up to Telegram"
                        onConverted(saved)
                    },
                    onFailure = { _snackbarMessage.value = it.message ?: "Failed to export CSV" }
                )
            }
        }
    }

    fun convertCsvToExcel(csvFile: VaultFile, onConverted: (VaultFile) -> Unit = {}) {
        viewModelScope.launch {
            runBusy("Converting ${csvFile.name} → Excel (.xlsx)…") {
                val readable = repository.resolveReadableFile(csvFile)
                    ?: run {
                        _snackbarMessage.value = "Local CSV file unavailable."
                        return@runBusy
                    }
                val outDir = repository.scannerEngine.resolveSafeVaultFile("/Converted").apply { mkdirs() }
                val outFile = File(outDir, "${readable.nameWithoutExtension}.xlsx")
                FormatConverterEngine.convertCsvToXlsx(readable, outFile)

                val candidate = ScannedFileCandidate(
                    name = outFile.name,
                    folderPath = "/Converted",
                    mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    category = FileCategory.EXCEL,
                    sizeBytes = outFile.length(),
                    localFile = outFile,
                    sha256Hash = repository.cryptoManager.computeSha256(outFile)
                )
                repository.registerScannedOrCreatedFile(candidate, ActivityAction.CONVERT_FORMAT).fold(
                    onSuccess = { saved ->
                        _snackbarMessage.value = "Converted to ${saved.name} & backing up to Telegram"
                        onConverted(saved)
                    },
                    onFailure = { _snackbarMessage.value = it.message ?: "Failed to convert CSV to Excel" }
                )
            }
        }
    }

    // --- Offline Vault PIN Lock ---
    fun configureOfflinePin(pin: String, enabled: Boolean) {
        viewModelScope.launch {
            runBusy(if (enabled) "Enabling offline PIN lock…" else "Disabling offline PIN lock…") {
                repository.configureOfflinePin(pin, enabled).fold(
                    onSuccess = {
                        if (enabled) _vaultUnlocked.value = true
                        _snackbarMessage.value = if (enabled) "Offline Vault PIN enabled." else "Offline Vault PIN disabled."
                    },
                    onFailure = { _snackbarMessage.value = it.message ?: "PIN update failed" }
                )
            }
        }
    }

    fun unlockVaultWithPin(pin: String): Boolean {
        val prefs = securityPrefs.value
        val valid = repository.cryptoManager.verifyPasscode(pin, prefs.pinHash, prefs.pinSalt)
        if (valid) _vaultUnlocked.value = true
        return valid
    }

    fun lockVaultNow() {
        _vaultUnlocked.value = false
    }

    fun setDarkThemeOverride(dark: Boolean?) {
        viewModelScope.launch { repository.setDarkThemeOverride(dark) }
    }

    // Storage Optimizer & Cloud-Only Cleaner (Task 5)
    fun loadStorageUsage() {
        viewModelScope.launch {
            val report = repository.analyzeStorageUsage()
            _storageUsageReport.value = report
        }
    }

    fun freeUpStorageSpace(
        targetFile: VaultFile? = null,
        preservePinned: Boolean = true,
        targetCategory: FileCategory? = null
    ) {
        viewModelScope.launch {
            runBusy("Freeing up device cache…") {
                val targetIds = targetFile?.let { listOf(it.id) }
                val result = repository.freeUpStorageSpace(
                    targetFileIds = targetIds,
                    preservePinned = preservePinned,
                    targetCategory = targetCategory
                )
                result.onSuccess { count ->
                    _snackbarMessage.value = when {
                        targetFile != null -> "${targetFile.name} cache cleared. Preserved in Telegram Cloud."
                        targetCategory != null -> "Cleared $count cached ${targetCategory.label} file(s)."
                        preservePinned -> "Freed local cache for $count file(s). All pinned files preserved."
                        else -> "Freed local space for $count file(s)."
                    }
                    loadStorageUsage()
                }.onFailure { err ->
                    _snackbarMessage.value = "Failed to free cache: ${err.localizedMessage}"
                }
            }
        }
    }

    fun toggleFileOfflinePinned(file: VaultFile) {
        viewModelScope.launch {
            val newPinned = !file.offlinePinned
            repository.setFileOfflinePinned(file.id, newPinned)
            _snackbarMessage.value = if (newPinned) {
                "📌 Pinned ${file.name} for offline priority"
            } else {
                "Unpinned ${file.name} from offline priority"
            }
        }
    }

    fun setFilesOfflinePinned(files: List<VaultFile>, pinned: Boolean) {
        viewModelScope.launch {
            files.forEach { file ->
                repository.setFileOfflinePinned(file.id, pinned)
            }
            _snackbarMessage.value = if (pinned) {
                "📌 Prioritized ${files.size} file(s) for offline availability"
            } else {
                "Removed ${files.size} file(s) from offline priority"
            }
        }
    }

    fun downloadAllPinnedFiles() {
        viewModelScope.launch {
            val currentFiles = (filesState.value as? UiState.Success)?.data.orEmpty()
            val needDownload = currentFiles.filter { it.offlinePinned && it.isCloudOnly }
            if (needDownload.isEmpty()) {
                _snackbarMessage.value = "All prioritized files are already available offline on device!"
                return@launch
            }
            needDownload.forEach { file ->
                repository.downloadFileToDevice(file)
            }
            _snackbarMessage.value = "Caching ${needDownload.size} prioritized file(s) for offline use…"
            loadStorageUsage()
        }
    }

    fun clearCacheForCategory(category: FileCategory, preservePinned: Boolean = true) {
        freeUpStorageSpace(
            targetFile = null,
            preservePinned = preservePinned,
            targetCategory = category
        )
    }

    fun clearAllUnpinnedCache() {
        freeUpStorageSpace(
            targetFile = null,
            preservePinned = true,
            targetCategory = null
        )
    }

    fun downloadFileToDevice(file: VaultFile) {
        viewModelScope.launch {
            repository.downloadFileToDevice(file)
            _snackbarMessage.value = "Downloading ${file.name} to device in background…"
            loadStorageUsage()
        }
    }

    // Transfer Queue Management (Task 4)
    fun cancelTransfer(taskId: String) {
        viewModelScope.launch {
            repository.cancelTransfer(taskId)
            _snackbarMessage.value = "Transfer cancelled."
        }
    }

    fun retryTransfer(taskId: String) {
        viewModelScope.launch {
            repository.retryTransfer(taskId)
            _snackbarMessage.value = "Retrying transfer…"
        }
    }

    fun clearCompletedTransfers() {
        viewModelScope.launch {
            repository.clearCompletedTransfers()
        }
    }

    // Direct Cloud Streaming (Task 6)
    fun streamMediaFile(file: VaultFile): kotlinx.coroutines.flow.Flow<CloudStreamProgress> =
        repository.streamMediaFile(file)

    // Full Phone Auto-Backup & Folder Hub
    fun queueEntirePhoneBackup() {
        viewModelScope.launch {
            runBusy("Queueing full phone backup…") {
                val count = repository.queueEntirePhoneBackup().getOrDefault(0)
                _snackbarMessage.value = if (count > 0) "Queued $count files for cloud backup." else "All files are already backed up!"
            }
        }
    }

    fun queueFolderBackup(folderFullPath: String) {
        viewModelScope.launch {
            runBusy("Queueing folder backup…") {
                val count = repository.queueFolderBackup(folderFullPath).getOrDefault(0)
                _snackbarMessage.value = if (count > 0) "Queued $count files in folder for backup." else "Folder is already fully backed up!"
            }
        }
    }

    fun setAutoDeleteAfterBackup(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoDeleteAfterBackup(enabled)
            _snackbarMessage.value = if (enabled) "Auto-Delete enabled (frees space upon verified backup)" else "Auto-Delete disabled (keeps local copy)"
        }
    }

    fun setIncludeHiddenFolders(enabled: Boolean) {
        viewModelScope.launch {
            repository.setIncludeHiddenFolders(enabled)
            _snackbarMessage.value = if (enabled) "Hidden folders included in backup" else "Hidden folders excluded"
            repository.scanAndSyncLocalVault()
        }
    }

    fun setFolderAutoDeletePermission(folderPath: String, permitted: Boolean) {
        viewModelScope.launch {
            repository.setFolderAutoDeletePermission(folderPath, permitted)
            val folderName = folderPath.substringAfterLast('/').ifBlank { folderPath }
            _snackbarMessage.value = if (permitted) {
                "Auto-delete enabled for $folderName (local copy deletes after cloud backup)"
            } else {
                "Auto-delete disabled for $folderName (local copy kept)"
            }
        }
    }

    fun setFolderAutoBackupEnabled(folderPath: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setFolderAutoBackupEnabled(folderPath, enabled)
            val folderName = folderPath.substringAfterLast('/').ifBlank { folderPath }
            _snackbarMessage.value = if (enabled) {
                "Auto-backup enabled for $folderName (automatically syncs to Telegram)"
            } else {
                "Auto-backup disabled for $folderName"
            }
        }
    }

    fun freeUpStorageForFolder(folderFullPath: String) {
        viewModelScope.launch {
            val state = filesState.value
            val files = (state as? UiState.Success)?.data.orEmpty()
            val folderFiles = files.filter {
                (it.folderPath == folderFullPath || it.folderPath.startsWith("$folderFullPath/")) &&
                (it.fileSyncStatus == SyncStatus.SYNCED || !it.telegramFileId.isNullOrBlank()) &&
                !it.isCloudOnly
            }
            if (folderFiles.isEmpty()) {
                _snackbarMessage.value = "No local backed up files to remove in this folder."
                return@launch
            }
            val count = repository.freeUpStorageSpace(folderFiles.map { it.id }).getOrDefault(0)
            _snackbarMessage.value = "Freed up device space for $count file(s) (preserved in Cloud)."
            loadStorageUsage()
        }
    }

    private suspend fun runBusy(label: String, block: suspend () -> Unit) {
        _isBusy.value = true
        _busyLabel.value = label
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Operation failed: $label", e)
            _snackbarMessage.value = e.localizedMessage ?: "Operation failed"
        } finally {
            _isBusy.value = false
            _busyLabel.value = null
        }
    }

    // Document Cloud Sync (WorkManager)
    private val _lastDocumentSyncWorkId = MutableStateFlow<UUID?>(null)
    val lastDocumentSyncWorkId: StateFlow<UUID?> = _lastDocumentSyncWorkId.asStateFlow()

    val documentSyncWorkInfo: StateFlow<WorkInfo?> = _lastDocumentSyncWorkId
        .flatMapLatest { workId ->
            if (workId != null) {
                repository.observeDocumentSyncWork(workId)
            } else {
                flowOf(null)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun syncDocumentsToSpecificChat(
        targetChatId: Long,
        forumTopicId: Int? = null,
        chatTitle: String? = null,
        folderPath: String? = "/Scans",
        documentIds: List<String>? = null,
        forceResync: Boolean = false
    ): UUID {
        val workId = repository.scheduleDocumentSyncToTelegramChat(
            targetChatId = targetChatId,
            forumTopicId = forumTopicId,
            chatTitle = chatTitle,
            folderPath = folderPath,
            documentIds = documentIds,
            forceResync = forceResync
        )
        _lastDocumentSyncWorkId.value = workId
        _snackbarMessage.value = "Document sync enqueued for ${chatTitle ?: "Chat $targetChatId"} in background."
        return workId
    }

    fun schedulePeriodicDocumentSync(
        targetChatId: Long,
        forumTopicId: Int? = null,
        chatTitle: String? = null,
        folderPath: String? = "/Scans",
        intervalHours: Long = 6,
        requireWifi: Boolean = true
    ): UUID {
        val workId = repository.schedulePeriodicDocumentSyncToTelegramChat(
            targetChatId = targetChatId,
            forumTopicId = forumTopicId,
            chatTitle = chatTitle,
            folderPath = folderPath,
            intervalHours = intervalHours,
            requireWifi = requireWifi
        )
        _lastDocumentSyncWorkId.value = workId
        _snackbarMessage.value = "Periodic document sync scheduled (every ${intervalHours}h, Wi-Fi: $requireWifi) to ${chatTitle ?: "Chat $targetChatId"}."
        return workId
    }

    fun cancelDocumentSync(targetChatId: Long? = null) {
        repository.cancelDocumentSync(targetChatId)
        _snackbarMessage.value = "Document sync cancelled."
    }

    val telegramSyncServiceState: StateFlow<TelegramSyncState> = TelegramFileSyncService.syncState

    fun startTelegramFileSyncService(
        targetChatId: Long? = null,
        topicId: Int? = null,
        fileId: String? = null,
        folderPath: String? = null,
        forceAll: Boolean = false
    ) {
        repository.startTelegramFileSyncService(
            targetChatId = targetChatId,
            topicId = topicId,
            fileId = fileId,
            folderPath = folderPath,
            forceAll = forceAll
        )
        _snackbarMessage.value = "Telegram File Sync Foreground Service started."
    }

    fun stopTelegramFileSyncService() {
        repository.stopTelegramFileSyncService()
        _snackbarMessage.value = "Telegram File Sync Service stopped."
    }

    val trashFiles: StateFlow<List<VaultFile>> = repository.flatMapLatest { repo ->
        repo?.observeTrashFiles() ?: flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun moveFileToTrash(fileId: String) {
        viewModelScope.launch {
            val repo = repository.value ?: return@launch
            repo.moveFileToTrash(fileId).fold(
                onSuccess = { _snackbarMessage.value = "File moved to Telegram Cloud Trash Bin." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Failed to move file to trash" }
            )
        }
    }

    fun restoreFileFromTrash(fileId: String) {
        viewModelScope.launch {
            val repo = repository.value ?: return@launch
            repo.restoreFileFromTrash(fileId).fold(
                onSuccess = { _snackbarMessage.value = "File restored from trash." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Failed to restore file" }
            )
        }
    }

    fun permanentlyDeleteFile(fileId: String) {
        viewModelScope.launch {
            val repo = repository.value ?: return@launch
            repo.permanentlyDeleteFile(fileId).fold(
                onSuccess = { _snackbarMessage.value = "File permanently deleted." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Failed to delete file permanently" }
            )
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val repo = repository.value ?: return@launch
            repo.emptyTrash().fold(
                onSuccess = { _snackbarMessage.value = "Trash emptied successfully." },
                onFailure = { err -> _snackbarMessage.value = err.message ?: "Failed to empty trash" }
            )
        }
    }
}
