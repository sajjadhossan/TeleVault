package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Transform
import androidx.fragment.app.FragmentActivity
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.FileCategory
import com.example.data.model.SyncStatus
import com.example.data.model.UiState
import com.example.data.model.VaultFile
import com.example.data.model.VaultFolder
import com.example.data.model.formatFileSize
import com.example.domain.VaultFilterEngine
import com.example.ui.components.CreateFolderDialog
import com.example.ui.components.DocumentSearchSheet
import com.example.ui.components.DocumentSearchSurface
import com.example.ui.components.FolderBackupHubSheet
import com.example.ui.components.RenameMoveDialog
import com.example.ui.components.TagEditorDialog
import com.example.ui.components.TelegramShareSheet
import com.example.ui.components.TopicBinderDialog
import com.example.ui.components.TransferManagerSheet
import com.example.ui.components.VaultFileRowCard
import com.example.ui.components.VaultFilterSheet
import com.example.ui.components.VaultFolderCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.VaultMidnight
import com.example.ui.theme.VaultObsidian
import com.example.viewmodel.VaultViewModel

@Composable
fun ExplorerScreen(
    viewModel: VaultViewModel,
    onOpenFile: (VaultFile) -> Unit,
    onNavigateToCloud: () -> Unit,
    onNavigateToScanner: () -> Unit,
    onNavigateToCacheManager: () -> Unit = {},
    onNavigateToConverter: () -> Unit = {},
    onNavigateToCloudFileManager: () -> Unit = {}
) {
    val context = LocalContext.current
    val foldersState by viewModel.foldersState.collectAsStateWithLifecycle()
    val filesState by viewModel.filesState.collectAsStateWithLifecycle()
    val securityPrefs by viewModel.securityPrefs.collectAsStateWithLifecycle()
    val autoBackupFolders by viewModel.autoBackupEnabledFolders.collectAsStateWithLifecycle()
    val permittedAutoDeleteFolders by viewModel.permittedAutoDeleteFolders.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.uploadProgressByPath.collectAsStateWithLifecycle()
    val currentPath by viewModel.currentFolderPath.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val filterCriteria by viewModel.filterCriteria.collectAsStateWithLifecycle()
    val availableTags by viewModel.availableTags.collectAsStateWithLifecycle()
    val tagCounts by viewModel.tagCounts.collectAsStateWithLifecycle()
    val isSecretVaultUnlocked by viewModel.isSecretVaultUnlocked.collectAsStateWithLifecycle()
    val shareableChats by viewModel.shareableChats.collectAsStateWithLifecycle()
    val isLoadingChats by viewModel.isLoadingChats.collectAsStateWithLifecycle()

    val activeTransfers by viewModel.activeTransfers.collectAsStateWithLifecycle()
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var fileToRenameMove by remember { mutableStateOf<VaultFile?>(null) }
    var fileToShare by remember { mutableStateOf<VaultFile?>(null) }
    var fileToEditTags by remember { mutableStateOf<VaultFile?>(null) }
    var folderToBindTopic by remember { mutableStateOf<VaultFolder?>(null) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showBackupHubSheet by remember { mutableStateOf(false) }
    var showTransferManagerSheet by remember { mutableStateOf(false) }
    var showDedicatedSearchSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = currentPath != "/") {
        viewModel.navigateUpFolder()
    }

    // Play-Policy-Compliant SAF Folder Tree Scanner
    val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.scanSafFolderTree(treeUri)
        }
    }

    // Play-Policy-Compliant Zero-Permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importMediaOrDocs(uris)
    }

    // Play-Policy-Compliant SAF Document Picker (PDF, Excel, Audio, Text, Any)
    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importMediaOrDocs(uris)
    }

    val allFolders = (foldersState as? UiState.Success)?.data.orEmpty()
    val allFiles = (filesState as? UiState.Success)?.data.orEmpty()
    val account = viewModel.telegramAccount

    val childFolders = remember(allFolders, currentPath, searchQuery) {
        if (searchQuery.isNotBlank()) {
            allFolders.filter { it.name.contains(searchQuery, ignoreCase = true) }
        } else {
            allFolders.filter { it.parentPath == currentPath }
        }
    }

    val visibleFiles = remember(allFiles, filterCriteria, currentPath, searchQuery) {
        VaultFilterEngine.filterAndSort(allFiles, filterCriteria, currentPath, searchQuery)
    }

    val totalBytes = remember(allFiles) { allFiles.sumOf { it.sizeBytes } }
    val syncedCount = remember(allFiles) { allFiles.count { it.fileSyncStatus == SyncStatus.SYNCED } }
    val encryptedCount = remember(allFiles) { allFiles.count { it.encryptedLocal } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("explorer_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Vault Hero Telemetry Banner
        item {
            VaultHeroCard(
                totalFiles = allFiles.size,
                totalBytes = totalBytes,
                syncedCount = syncedCount,
                encryptedCount = encryptedCount,
                autoBackupEnabled = securityPrefs.autoBackupToTelegram,
                activeUploadCount = uploadProgress.size,
                telegramHandle = "${account.displayName} • ${account.maskedPhone}",
                onSyncNow = { viewModel.syncAllPendingToTelegram() },
                onOpenCloudSettings = onNavigateToCloud
            )
        }

        // Document Search & Content Tags Surface
        item {
            DocumentSearchSurface(
                searchQuery = searchQuery,
                onQueryChange = { viewModel.updateSearchQuery(it) },
                filterCriteria = filterCriteria,
                availableTags = availableTags,
                tagCounts = tagCounts,
                onToggleTag = { viewModel.toggleTagFilter(it) },
                onSetOnlyDocuments = { viewModel.setOnlyDocumentsFilter(it) },
                onSetSearchEntireVault = { viewModel.setSearchEntireVault(it) },
                onClearAll = { viewModel.clearSearchAndFilters() },
                totalMatchingCount = visibleFiles.size,
                currentFolderPath = currentPath
            )
        }

        // Quick Filters & Categories Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Filter & Sort Trigger Chip
                FilterChip(
                    selected = !filterCriteria.isDefault,
                    onClick = { showFilterSheet = true },
                    label = {
                        Text(
                            text = if (filterCriteria.activeFilterCount > 0) "Filter (${filterCriteria.activeFilterCount})" else "Filter & Sort"
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = "Filter & Sort",
                            tint = if (!filterCriteria.isDefault) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.20f),
                        selectedLabelColor = ElectricCyan
                    ),
                    modifier = Modifier.testTag("open_filter_sheet_chip")
                )

                // Quick Category Filters
                FilterChip(
                    selected = filterCriteria.selectedCategory == null && filterCriteria.selectedTag == null && filterCriteria.selectedTags.isEmpty() && !filterCriteria.onlyDocuments,
                    onClick = {
                        viewModel.updateFilterCriteria { it.copy(selectedCategory = null, selectedTag = null, selectedTags = emptySet(), onlyDocuments = false) }
                    },
                    label = { Text("All") },
                    modifier = Modifier.testTag("filter_cat_all")
                )

                FileCategory.entries.forEach { cat ->
                    val isSelected = filterCriteria.selectedCategory == cat
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.selectCategoryFilter(cat) },
                        label = { Text(cat.label) },
                        modifier = Modifier.testTag("filter_cat_${cat.name.lowercase()}")
                    )
                }

                // Quick Tag Chips with live counts
                availableTags.forEach { tag ->
                    val isTagSelected = filterCriteria.selectedTags.contains(tag) ||
                        filterCriteria.selectedTag.equals(tag, ignoreCase = true)
                    val count = tagCounts[tag] ?: 0
                    FilterChip(
                        selected = isTagSelected,
                        onClick = { viewModel.toggleTagFilter(tag) },
                        label = { Text("#$tag ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                            selectedLabelColor = ElectricCyan
                        ),
                        modifier = Modifier.testTag("filter_tag_$tag")
                    )
                }
            }
        }

        // Play-Compliant Quick Action Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExplorerActionChip(
                    icon = Icons.Default.FolderOpen,
                    label = stringResource(R.string.explorer_scan_folder),
                    tag = "scan_folder_saf_button",
                    onClick = { folderTreeLauncher.launch(null) }
                )
                ExplorerActionChip(
                    icon = Icons.Default.AddPhotoAlternate,
                    label = stringResource(R.string.explorer_import_media),
                    tag = "import_media_picker_button",
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    }
                )
                ExplorerActionChip(
                    icon = Icons.Default.Description,
                    label = stringResource(R.string.explorer_import_docs),
                    tag = "import_docs_saf_button",
                    onClick = {
                        docPickerLauncher.launch(
                            arrayOf(
                                "application/pdf",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/vnd.ms-excel",
                                "text/csv",
                                "audio/*",
                                "text/*",
                                "*/*"
                            )
                        )
                    }
                )
                ExplorerActionChip(
                    icon = Icons.Default.CreateNewFolder,
                    label = stringResource(R.string.explorer_new_folder),
                    tag = "create_folder_button",
                    onClick = { showCreateFolderDialog = true }
                )
                ExplorerActionChip(
                    icon = if (isSecretVaultUnlocked) Icons.Default.LockOpen else Icons.Default.Lock,
                    label = if (isSecretVaultUnlocked) "Secret Unlocked" else "Secret Vault",
                    tag = "secret_vault_chip",
                    onClick = {
                        val activity = context as? FragmentActivity
                        if (isSecretVaultUnlocked) {
                            viewModel.lockSecretVault()
                        } else if (activity != null) {
                            viewModel.unlockSecretVaultWithBiometrics(activity)
                        } else {
                            viewModel.unlockSecretVaultDirect()
                        }
                    }
                )
                ExplorerActionChip(
                    icon = Icons.Default.CloudSync,
                    label = "Backup Hub",
                    tag = "open_backup_hub_chip",
                    onClick = { showBackupHubSheet = true }
                )
                ExplorerActionChip(
                    icon = Icons.Default.SwapVert,
                    label = if (activeTransfers.isNotEmpty()) "Transfers (${activeTransfers.size})" else "Transfers",
                    tag = "transfer_manager_button",
                    onClick = { showTransferManagerSheet = true }
                )
                ExplorerActionChip(
                    icon = Icons.Default.Search,
                    label = "Search & Tags",
                    tag = "open_doc_search_sheet_chip",
                    onClick = { showDedicatedSearchSheet = true }
                )
                ExplorerActionChip(
                    icon = Icons.Default.Storage,
                    label = "Offline Cache",
                    tag = "open_cache_manager_chip",
                    onClick = onNavigateToCacheManager
                )
                ExplorerActionChip(
                    icon = Icons.Default.Transform,
                    label = "Convert Format",
                    tag = "open_converter_chip",
                    onClick = onNavigateToConverter
                )
                ExplorerActionChip(
                    icon = Icons.Default.CloudSync,
                    label = "Cloud Manager",
                    tag = "open_cloud_file_manager_chip",
                    onClick = onNavigateToCloudFileManager
                )
            }
        }

        // Breadcrumb Folder-to-Folder Navigation Bar
        item {
            FolderBreadcrumbBar(
                currentPath = currentPath,
                onNavigateTo = { viewModel.navigateToFolder(it) },
                onNavigateUp = { viewModel.navigateUpFolder() }
            )
        }

        // Loading / Error States
        if (filesState is UiState.Loading && allFiles.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        if (filesState is UiState.Error) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = (filesState as UiState.Error).message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        // Subfolders Grid (2-column chunks)
        if (childFolders.isNotEmpty()) {
            item {
                Text(
                    text = "Folders (${childFolders.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(childFolders.chunked(2), key = { row -> row.joinToString("_") { it.id } }) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { folder ->
                        val count = allFiles.count {
                            it.folderPath == folder.fullPath || it.folderPath.startsWith(folder.fullPath + "/")
                        }
                        val backedCount = allFiles.count {
                            (it.folderPath == folder.fullPath || it.folderPath.startsWith(folder.fullPath + "/")) &&
                            (it.fileSyncStatus == SyncStatus.SYNCED || !it.telegramFileId.isNullOrBlank())
                        }
                        val isAutoDelete = securityPrefs.autoDeleteAfterBackup || folder.fullPath in permittedAutoDeleteFolders
                        val isAutoBackup = folder.fullPath in autoBackupFolders || (autoBackupFolders.isEmpty() && securityPrefs.autoBackupToTelegram)

                        VaultFolderCard(
                            folder = folder,
                            fileCount = count,
                            backedUpCount = backedCount,
                            isAutoBackupEnabled = isAutoBackup,
                            isAutoDeleteEnabled = isAutoDelete,
                            onToggleAutoBackup = { enabled ->
                                viewModel.setFolderAutoBackupEnabled(folder.fullPath, enabled)
                            },
                            onToggleAutoDelete = { enabled ->
                                viewModel.setFolderAutoDeletePermission(folder.fullPath, enabled)
                            },
                            onBackupNow = {
                                viewModel.queueFolderBackup(folder.fullPath)
                            },
                            onFreeSpaceNow = {
                                viewModel.freeUpStorageForFolder(folder.fullPath)
                            },
                            onClick = { viewModel.navigateToFolder(folder.fullPath) },
                            onBindTopic = { folderToBindTopic = folder },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Files in Current Directory
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (searchQuery.isNotBlank()) "Matching Files (${visibleFiles.size})" else "Files (${visibleFiles.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (visibleFiles.isEmpty() && currentPath == "/Scans") {
                    OutlinedButton(onClick = onNavigateToScanner) {
                        Text("Open Scanner")
                    }
                }
            }
        }

        if (visibleFiles.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.explorer_empty_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.explorer_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { folderTreeLauncher.launch(null) }) {
                                Text("Scan Folder")
                            }
                            OutlinedButton(onClick = onNavigateToScanner) {
                                Text("Scan Document")
                            }
                        }
                    }
                }
            }
        } else {
            items(visibleFiles, key = { it.id }) { file ->
                val (convertLabel, convertAction) = when (file.fileCategory) {
                    FileCategory.PDF -> "Convert PDF → Excel (.xlsx)" to { viewModel.convertPdfToExcel(file) }
                    FileCategory.EXCEL -> "Convert Excel → PDF" to { viewModel.convertSpreadsheetToPdf(file) }
                    FileCategory.PHOTO -> "Convert Image → PDF" to { viewModel.convertImageToPdf(file) }
                    else -> null to null
                }
                VaultFileRowCard(
                    file = file,
                    onOpen = { onOpenFile(file) },
                    onSyncTelegram = { viewModel.syncFileToTelegram(file) },
                    onShareTelegram = {
                        fileToShare = file
                        viewModel.loadShareableTelegramChats()
                    },
                    onDownloadToDevice = { viewModel.downloadFileToDevice(file) },
                    onMakeCloudOnly = { viewModel.freeUpStorageSpace(file) },
                    onToggleEncrypt = { viewModel.toggleOfflineEncryption(file) },
                    onToggleSecret = { viewModel.toggleSecretFile(file) },
                    onEditTags = { fileToEditTags = file },
                    onConvertAction = convertAction,
                    convertLabel = convertLabel,
                    onRenameMove = { fileToRenameMove = file },
                    onDelete = { viewModel.deleteFile(file) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showCreateFolderDialog) {
        CreateFolderDialog(
            currentPath = currentPath,
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name, accent, isSecret ->
                showCreateFolderDialog = false
                viewModel.createFolder(name, accent, isSecret)
            }
        )
    }

    fileToRenameMove?.let { target ->
        RenameMoveDialog(
            file = target,
            availableFolders = allFolders.map { it.fullPath },
            onDismiss = { fileToRenameMove = null },
            onConfirm = { newName, newFolder ->
                fileToRenameMove = null
                viewModel.renameOrMoveFile(target, newName, newFolder)
            }
        )
    }

    fileToShare?.let { target ->
        TelegramShareSheet(
            file = target,
            chats = shareableChats,
            isLoadingChats = isLoadingChats,
            onRefreshChats = { viewModel.loadShareableTelegramChats() },
            onDismiss = { fileToShare = null },
            onSelectChat = { chat, hideHeader ->
                fileToShare = null
                viewModel.shareFileToTelegramChat(target, chat, hideHeader)
            }
        )
    }

    if (showTransferManagerSheet) {
        TransferManagerSheet(
            viewModel = viewModel,
            onDismiss = { showTransferManagerSheet = false }
        )
    }

    if (showFilterSheet) {
        VaultFilterSheet(
            criteria = filterCriteria,
            availableTags = availableTags,
            onUpdateCriteria = { viewModel.updateFilterCriteria(it) },
            onResetCriteria = { viewModel.resetFilters() },
            onDismiss = { showFilterSheet = false }
        )
    }

    fileToEditTags?.let { target ->
        TagEditorDialog(
            file = target,
            allExistingTags = availableTags,
            onSaveTags = { viewModel.setFileTags(target, it) },
            onDismiss = { fileToEditTags = null }
        )
    }

    folderToBindTopic?.let { target ->
        TopicBinderDialog(
            folder = target,
            onBindTopic = { id, name -> viewModel.bindFolderToTelegramTopic(target, id, name) },
            onDismiss = { folderToBindTopic = null }
        )
    }

    if (showBackupHubSheet) {
        FolderBackupHubSheet(
            viewModel = viewModel,
            onDismiss = { showBackupHubSheet = false }
        )
    }

    if (showDedicatedSearchSheet) {
        DocumentSearchSheet(
            searchQuery = searchQuery,
            onQueryChange = { viewModel.updateSearchQuery(it) },
            filterCriteria = filterCriteria,
            availableTags = availableTags,
            tagCounts = tagCounts,
            onToggleTag = { viewModel.toggleTagFilter(it) },
            onSetOnlyDocuments = { viewModel.setOnlyDocumentsFilter(it) },
            onSetSearchEntireVault = { viewModel.setSearchEntireVault(it) },
            onClearAll = { viewModel.clearSearchAndFilters() },
            matchingFiles = visibleFiles,
            currentFolderPath = currentPath,
            onOpenFile = {
                showDedicatedSearchSheet = false
                onOpenFile(it)
            },
            onShareTelegram = {
                fileToShare = it
                viewModel.loadShareableTelegramChats()
            },
            onEditTags = { fileToEditTags = it },
            onDismiss = { showDedicatedSearchSheet = false }
        )
    }
}

@Composable
private fun VaultHeroCard(
    totalFiles: Int,
    totalBytes: Long,
    syncedCount: Int,
    encryptedCount: Int,
    autoBackupEnabled: Boolean,
    activeUploadCount: Int,
    telegramHandle: String,
    onSyncNow: () -> Unit,
    onOpenCloudSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(VaultMidnight)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_hero_vault_1795921170236),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            VaultObsidian.copy(alpha = 0.92f),
                            VaultMidnight.copy(alpha = 0.78f)
                        )
                    )
                )
        )
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TeleVault Drive",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = when {
                            activeUploadCount > 0 -> "Backing up $activeUploadCount file(s) to Telegram…"
                            autoBackupEnabled -> "Auto-Backup ON • $telegramHandle"
                            else -> "Connected • $telegramHandle"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (autoBackupEnabled) EmeraldSync else Color(0xFFA8C6DF)
                    )
                }
                Surface(
                    color = EmeraldSync.copy(alpha = 0.2f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, EmeraldSync.copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Telegram Connected",
                        tint = EmeraldSync,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                VaultStatMetric("INDEXED", "$totalFiles files")
                VaultStatMetric("VAULT SIZE", formatFileSize(totalBytes))
                VaultStatMetric("TG BACKUP", "$syncedCount/$totalFiles")
                VaultStatMetric("AES-256", "$encryptedCount locked")
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onSyncNow,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = VaultObsidian
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("hero_primary_sync_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudSync,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Backup Now",
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onOpenCloudSettings,
                    border = BorderStroke(1.dp, Color(0xFF47698A)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("hero_cloud_settings_button")
                ) {
                    Text("Backup Settings", color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun VaultStatMetric(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF8AA8C7)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ExplorerActionChip(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.testTag(tag)
    )
}

@Composable
private fun FolderBreadcrumbBar(
    currentPath: String,
    onNavigateTo: (String) -> Unit,
    onNavigateUp: () -> Unit
) {
    val segments = remember(currentPath) {
        val parts = currentPath.split("/").filter { it.isNotBlank() }
        val crumbs = mutableListOf("Vault" to "/")
        var acc = ""
        parts.forEach { part ->
            acc = "$acc/$part"
            crumbs.add(part to acc)
        }
        crumbs
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (currentPath != "/") {
            IconButton(
                onClick = onNavigateUp,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("folder_up_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Parent folder"
                )
            }
        }
        segments.forEachIndexed { idx, (label, fullPath) ->
            val isLast = idx == segments.lastIndex
            Surface(
                color = if (isLast) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onNavigateTo(fullPath) }
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isLast) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            if (!isLast) {
                Text("/", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
