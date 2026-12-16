package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.PieChart
import com.example.ui.components.categoryColor
import com.example.ui.components.categoryIcon
import com.example.ui.components.folderAccentColor
import com.example.ui.components.StorageBreakdownChartCard
import com.example.ui.components.FolderCloudSettingsDialog
import com.example.data.model.SyncStatus
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.VaultDestinationMode
import com.example.data.model.FileCategory
import com.example.data.model.FolderAccent
import com.example.data.model.UiState
import com.example.data.model.VaultFile
import com.example.data.model.VaultFolder
import com.example.data.model.formatFileSize
import com.example.ui.theme.AmberAudio
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSync
import com.example.viewmodel.VaultViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CloudCacheFilter(val label: String) {
    ALL("All Files"),
    OFFLINE_ONLY("📱 Offline Ready"),
    CLOUD_ONLY("☁️ Cloud Only"),
    PINNED_ONLY("📌 Pinned")
}

enum class CloudSortOption(val label: String) {
    NEWEST("Newest First"),
    OLDEST("Oldest First"),
    NAME_AZ("Name (A-Z)"),
    SIZE_DESC("Largest First")
}

/**
 * Offline-ready Cloud File Manager screen with:
 * - Full folder hierarchy & breadcrumb navigation for Telegram Saved Messages and Private Group Forum Topics
 * - Local caching status (Offline Ready vs Cloud Only, Pinned priorities)
 * - Real-time search and multi-criteria filtering
 * - Swipe actions: Swipe right to Download/Pin, Swipe left to Free Space/Move
 * - Multi-selection and batch folder move / drag-and-drop drop targets
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudFileManagerScreen(
    viewModel: VaultViewModel,
    onOpenFile: (VaultFile) -> Unit,
    onBack: () -> Unit
) {
    val filesState by viewModel.filesState.collectAsStateWithLifecycle()
    val foldersState by viewModel.foldersState.collectAsStateWithLifecycle()
    val securityPrefs by viewModel.securityPrefs.collectAsStateWithLifecycle()

    var currentFolder by remember { mutableStateOf("/") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCacheFilter by remember { mutableStateOf(CloudCacheFilter.ALL) }
    var selectedCategoryFilter by remember { mutableStateOf<FileCategory?>(null) }
    var sortOption by remember { mutableStateOf(CloudSortOption.NEWEST) }
    var showSortMenu by remember { mutableStateOf(false) }
    var isStorageChartExpanded by remember { mutableStateOf(false) }

    // Multi-select and dialogs
    var isSelectionMode by remember { mutableStateOf(false) }
    val selectedFiles = remember { mutableStateListOf<VaultFile>() }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var fileToMove by remember { mutableStateOf<VaultFile?>(null) }
    var showBatchMoveDialog by remember { mutableStateOf(false) }
    var fileToFreeSpace by remember { mutableStateOf<VaultFile?>(null) }
    var folderForCloudSettings by remember { mutableStateOf<VaultFolder?>(null) }
    val autoBackupFolders by viewModel.autoBackupEnabledFolders.collectAsStateWithLifecycle()
    val permittedAutoDeleteFolders by viewModel.permittedAutoDeleteFolders.collectAsStateWithLifecycle()

    // Back handler: navigate up directory tree first, or pop back to previous screen
    BackHandler {
        if (isSelectionMode) {
            isSelectionMode = false
            selectedFiles.clear()
        } else if (currentFolder != "/") {
            val parent = currentFolder.substringBeforeLast('/', "").ifBlank { "/" }
            currentFolder = parent
        } else {
            onBack()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadStorageUsage()
    }

    val allFiles = (filesState as? UiState.Success)?.data.orEmpty()
    val allFolders = (foldersState as? UiState.Success)?.data.orEmpty()

    // Subfolders in current folder
    val subfoldersInCurrent = remember(allFolders, currentFolder) {
        allFolders.filter { folder ->
            val normalized = folder.fullPath.trimEnd('/')
            val curr = currentFolder.trimEnd('/')
            if (curr.isEmpty() || curr == "/") {
                folder.parentPath == "/" && folder.fullPath != "/"
            } else {
                folder.parentPath == curr
            }
        }.sortedBy { it.name.lowercase() }
    }

    // Storage summary calculations
    val totalFilesCount = allFiles.size
    val cachedFiles = remember(allFiles) { allFiles.filter { !it.isCloudOnly } }
    val cloudOnlyFiles = remember(allFiles) { allFiles.filter { it.isCloudOnly } }
    val pinnedFiles = remember(allFiles) { allFiles.filter { it.offlinePinned } }
    val cachedSizeBytes = remember(cachedFiles) { cachedFiles.sumOf { it.sizeBytes } }
    val cloudOnlySizeBytes = remember(cloudOnlyFiles) { cloudOnlyFiles.sumOf { it.sizeBytes } }
    val totalVaultSizeBytes = cachedSizeBytes + cloudOnlySizeBytes

    // Files in current directory
    val filesInCurrentDir = remember(allFiles, currentFolder) {
        allFiles.filter { file ->
            val fileDir = file.folderPath.ifBlank { "/" }
            if (currentFolder == "/") {
                fileDir == "/"
            } else {
                fileDir.equals(currentFolder, ignoreCase = true)
            }
        }
    }

    // Filtered & sorted files list
    val displayedFiles = remember(
        filesInCurrentDir,
        searchQuery,
        selectedCacheFilter,
        selectedCategoryFilter,
        sortOption
    ) {
        filesInCurrentDir.filter { file ->
            val matchesSearch = searchQuery.isBlank() ||
                file.name.contains(searchQuery, ignoreCase = true) ||
                file.tags.any { it.contains(searchQuery, ignoreCase = true) } ||
                file.contentSnippet?.contains(searchQuery, ignoreCase = true) == true

            val matchesCache = when (selectedCacheFilter) {
                CloudCacheFilter.ALL -> true
                CloudCacheFilter.OFFLINE_ONLY -> !file.isCloudOnly
                CloudCacheFilter.CLOUD_ONLY -> file.isCloudOnly
                CloudCacheFilter.PINNED_ONLY -> file.offlinePinned
            }

            val matchesCat = selectedCategoryFilter == null || file.fileCategory == selectedCategoryFilter

            matchesSearch && matchesCache && matchesCat
        }.let { list ->
            when (sortOption) {
                CloudSortOption.NEWEST -> list.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
                CloudSortOption.OLDEST -> list.sortedBy { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
                CloudSortOption.NAME_AZ -> list.sortedBy { it.name.lowercase() }
                CloudSortOption.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("cloud_file_manager_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isSelectionMode) "${selectedFiles.size} Selected" else "Cloud File Manager",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (securityPrefs.vaultDestinationMode == VaultDestinationMode.PRIVATE_GROUP)
                                "Telegram: ${securityPrefs.privateVaultChatTitle}"
                            else
                                "Telegram Saved Messages",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (isSelectionMode) {
                                isSelectionMode = false
                                selectedFiles.clear()
                            } else if (currentFolder != "/") {
                                val parent = currentFolder.substringBeforeLast('/', "").ifBlank { "/" }
                                currentFolder = parent
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier.testTag("cloud_manager_back_button")
                    ) {
                        Icon(
                            imageVector = if (isSelectionMode) Icons.Default.Clear else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Navigate Back"
                        )
                    }
                },
                actions = {
                    if (isSelectionMode) {
                        IconButton(
                            onClick = {
                                if (selectedFiles.size == displayedFiles.size) {
                                    selectedFiles.clear()
                                } else {
                                    selectedFiles.clear()
                                    selectedFiles.addAll(displayedFiles)
                                }
                            },
                            modifier = Modifier.testTag("select_all_files_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = "Select All")
                        }
                    } else {
                        IconButton(
                            onClick = { isStorageChartExpanded = !isStorageChartExpanded },
                            modifier = Modifier.testTag("toggle_storage_chart_top_button")
                        ) {
                            Icon(
                                Icons.Default.PieChart,
                                contentDescription = "Storage Breakdown Chart",
                                tint = if (isStorageChartExpanded) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = { showCreateFolderDialog = true },
                            modifier = Modifier.testTag("create_folder_top_button")
                        ) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = "Create New Folder", tint = ElectricCyan)
                        }

                        IconButton(
                            onClick = { showSortMenu = true },
                            modifier = Modifier.testTag("sort_options_button")
                        ) {
                            Icon(Icons.Default.Sort, contentDescription = "Sort Files")
                        }

                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            CloudSortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    trailingIcon = {
                                        if (sortOption == option) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = ElectricCyan)
                                        }
                                    },
                                    onClick = {
                                        sortOption = option
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            if (!isSelectionMode) {
                FloatingActionButton(
                    onClick = { showCreateFolderDialog = true },
                    containerColor = ElectricCyan,
                    contentColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.testTag("fab_create_folder")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Create Folder")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 1. Storage & Caching Overview Bar
            StorageAndOfflineOverviewCard(
                cachedBytes = cachedSizeBytes,
                cloudOnlyBytes = cloudOnlySizeBytes,
                totalFiles = totalFilesCount,
                cachedCount = cachedFiles.size,
                pinnedCount = pinnedFiles.size,
                isChartExpanded = isStorageChartExpanded,
                onToggleChart = { isStorageChartExpanded = !isStorageChartExpanded },
                onCacheAllPinned = { viewModel.downloadAllPinnedFiles() },
                onClearUnpinned = { viewModel.clearAllUnpinnedCache() }
            )

            // 1B. Storage Breakdown Chart (Donut / Stacked Bar by Image, Doc, Video, etc.)
            AnimatedVisibility(
                visible = isStorageChartExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    StorageBreakdownChartCard(
                        files = allFiles,
                        initialCloudOnlyScope = true,
                        title = "Cloud Storage Breakdown",
                        subtitle = "Touch slices to inspect or filter files",
                        onCategorySelected = { category ->
                            selectedCategoryFilter = category
                            isStorageChartExpanded = false
                        }
                    )
                }
            }

            // 2. Interactive Folder Breadcrumb Bar
            FolderBreadcrumbBar(
                currentPath = currentFolder,
                onNavigateToPath = { currentFolder = it }
            )

            // 3. Search and Quick Filter Chips
            SearchAndFilterHeader(
                searchQuery = searchQuery,
                onSearchChange = { searchQuery = it },
                selectedCacheFilter = selectedCacheFilter,
                onCacheFilterSelect = { selectedCacheFilter = it },
                selectedCategoryFilter = selectedCategoryFilter,
                onCategoryFilterSelect = { selectedCategoryFilter = it }
            )

            // 4. Subfolders Row (Drop Target & Quick Navigation)
            if (subfoldersInCurrent.isNotEmpty()) {
                SubfoldersRowSection(
                    folders = subfoldersInCurrent,
                    isSelectionMode = isSelectionMode,
                    selectedFilesCount = selectedFiles.size,
                    onFolderClick = { folder ->
                        if (isSelectionMode && selectedFiles.isNotEmpty()) {
                            viewModel.moveFilesToFolder(selectedFiles.toList(), folder.fullPath)
                            isSelectionMode = false
                            selectedFiles.clear()
                        } else {
                            currentFolder = folder.fullPath
                        }
                    },
                    onFolderOptionsClick = { folder ->
                        folderForCloudSettings = folder
                    }
                )
            }

            // 5. Swipeable Files List
            if (displayedFiles.isEmpty()) {
                EmptyFolderState(
                    folderPath = currentFolder,
                    hasFilter = searchQuery.isNotBlank() || selectedCacheFilter != CloudCacheFilter.ALL,
                    onResetFilter = {
                        searchQuery = ""
                        selectedCacheFilter = CloudCacheFilter.ALL
                        selectedCategoryFilter = null
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .testTag("cloud_files_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = displayedFiles,
                        key = { it.id }
                    ) { file ->
                        SwipeableTelegramFileItem(
                            file = file,
                            isSelected = selectedFiles.contains(file),
                            isSelectionMode = isSelectionMode,
                            onToggleSelect = {
                                if (selectedFiles.contains(file)) {
                                    selectedFiles.remove(file)
                                    if (selectedFiles.isEmpty()) isSelectionMode = false
                                } else {
                                    selectedFiles.add(file)
                                }
                            },
                            onLongClick = {
                                if (!isSelectionMode) {
                                    isSelectionMode = true
                                    selectedFiles.add(file)
                                }
                            },
                            onClick = {
                                if (isSelectionMode) {
                                    if (selectedFiles.contains(file)) {
                                        selectedFiles.remove(file)
                                        if (selectedFiles.isEmpty()) isSelectionMode = false
                                    } else {
                                        selectedFiles.add(file)
                                    }
                                } else {
                                    onOpenFile(file)
                                }
                            },
                            onCacheOffline = { viewModel.downloadFileToDevice(file) },
                            onFreeSpace = { fileToFreeSpace = file },
                            onTogglePin = { viewModel.toggleFileOfflinePinned(file) },
                            onMoveToFolder = { fileToMove = file }
                        )
                    }
                }
            }

            // 6. Multi-Selection Batch Actions Bar
            AnimatedVisibility(
                visible = isSelectionMode && selectedFiles.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                BatchActionBar(
                    selectedCount = selectedFiles.size,
                    onCacheSelected = {
                        selectedFiles.forEach { viewModel.downloadFileToDevice(it) }
                        isSelectionMode = false
                        selectedFiles.clear()
                    },
                    onFreeSpaceSelected = {
                        val ids = selectedFiles.map { it.id }
                        viewModel.freeUpStorageSpace(targetFile = null, preservePinned = false)
                        isSelectionMode = false
                        selectedFiles.clear()
                    },
                    onMoveSelected = { showBatchMoveDialog = true },
                    onPinSelected = {
                        viewModel.setFilesOfflinePinned(selectedFiles.toList(), true)
                        isSelectionMode = false
                        selectedFiles.clear()
                    },
                    onCancel = {
                        isSelectionMode = false
                        selectedFiles.clear()
                    }
                )
            }
        }
    }

    // Dialogs
    if (showCreateFolderDialog) {
        CreateFolderModalDialog(
            parentPath = currentFolder,
            onDismiss = { showCreateFolderDialog = false },
            onCreate = { name, accent ->
                viewModel.createFolder(name, accent, false)
                showCreateFolderDialog = false
            }
        )
    }

    if (fileToMove != null) {
        val target = fileToMove!!
        MoveFileToFolderDialog(
            file = target,
            folders = allFolders,
            currentPath = target.folderPath,
            onDismiss = { fileToMove = null },
            onMove = { destinationPath ->
                viewModel.moveFileToFolder(target, destinationPath)
                fileToMove = null
            }
        )
    }

    if (showBatchMoveDialog && selectedFiles.isNotEmpty()) {
        MoveBatchFilesDialog(
            files = selectedFiles.toList(),
            folders = allFolders,
            onDismiss = { showBatchMoveDialog = false },
            onMove = { destinationPath ->
                viewModel.moveFilesToFolder(selectedFiles.toList(), destinationPath)
                showBatchMoveDialog = false
                isSelectionMode = false
                selectedFiles.clear()
            }
        )
    }

    if (fileToFreeSpace != null) {
        val f = fileToFreeSpace!!
        FreeSpaceConfirmDialog(
            file = f,
            onDismiss = { fileToFreeSpace = null },
            onConfirm = {
                viewModel.freeUpStorageSpace(targetFile = f, preservePinned = false)
                fileToFreeSpace = null
            }
        )
    }

    if (folderForCloudSettings != null) {
        val f = folderForCloudSettings!!
        val isAutoDelete = securityPrefs.autoDeleteAfterBackup || f.fullPath in permittedAutoDeleteFolders
        val isAutoBackup = f.fullPath in autoBackupFolders || (autoBackupFolders.isEmpty() && securityPrefs.autoBackupToTelegram)
        val filesInFolder = allFiles.filter { it.folderPath == f.fullPath || it.folderPath.startsWith(f.fullPath + "/") }
        val backedCount = filesInFolder.count { it.fileSyncStatus == SyncStatus.SYNCED || !it.telegramFileId.isNullOrBlank() }

        FolderCloudSettingsDialog(
            folder = f,
            fileCount = filesInFolder.size,
            backedUpCount = backedCount,
            isAutoBackupEnabled = isAutoBackup,
            isAutoDeleteEnabled = isAutoDelete,
            onToggleAutoBackup = { viewModel.setFolderAutoBackupEnabled(f.fullPath, it) },
            onToggleAutoDelete = { viewModel.setFolderAutoDeletePermission(f.fullPath, it) },
            onBackupNow = { viewModel.queueFolderBackup(f.fullPath) },
            onFreeSpaceNow = { viewModel.freeUpStorageForFolder(f.fullPath) },
            onDismiss = { folderForCloudSettings = null }
        )
    }
}

@Composable
private fun StorageAndOfflineOverviewCard(
    cachedBytes: Long,
    cloudOnlyBytes: Long,
    totalFiles: Int,
    cachedCount: Int,
    pinnedCount: Int,
    isChartExpanded: Boolean,
    onToggleChart: () -> Unit,
    onCacheAllPinned: () -> Unit,
    onClearUnpinned: () -> Unit
) {
    val totalBytes = cachedBytes + cloudOnlyBytes
    val cacheRatio = if (totalBytes > 0) (cachedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("storage_offline_overview_card"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Storage, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Telegram Drive Storage",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${formatFileSize(cachedBytes)} cached • ${formatFileSize(cloudOnlyBytes)} cloud",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LinearProgressIndicator(
                progress = { cacheRatio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = EmeraldSync,
                trackColor = ElectricCyan.copy(alpha = 0.2f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "📱 $cachedCount / $totalFiles Offline",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldSync,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "📌 $pinnedCount Pinned",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberAudio,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip(
                        onClick = onToggleChart,
                        label = { Text(if (isChartExpanded) "Hide Chart" else "Chart", style = MaterialTheme.typography.labelSmall) },
                        leadingIcon = { Icon(Icons.Default.PieChart, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = if (isChartExpanded) ElectricCyan.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface,
                            labelColor = ElectricCyan
                        ),
                        modifier = Modifier.testTag("overview_toggle_chart_button")
                    )
                    AssistChip(
                        onClick = onCacheAllPinned,
                        label = { Text("Cache Pinned", style = MaterialTheme.typography.labelSmall) },
                        leadingIcon = { Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = EmeraldSync
                        ),
                        modifier = Modifier.testTag("overview_cache_pinned_button")
                    )
                    AssistChip(
                        onClick = onClearUnpinned,
                        label = { Text("Free Space", style = MaterialTheme.typography.labelSmall) },
                        leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.testTag("overview_free_space_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderBreadcrumbBar(
    currentPath: String,
    onNavigateToPath: (String) -> Unit
) {
    val segments = remember(currentPath) {
        val parts = currentPath.split("/").filter { it.isNotBlank() }
        val list = mutableListOf("/" to "Root Vault")
        var accum = ""
        for (p in parts) {
            accum = "$accum/$p"
            list.add(accum to p)
        }
        list
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("folder_breadcrumb_bar"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        segments.forEachIndexed { index, (path, label) ->
            val isCurrent = path == currentPath || (currentPath == "/" && path == "/")
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isCurrent) ElectricCyan.copy(alpha = 0.16f) else Color.Transparent,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onNavigateToPath(path) }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("breadcrumb_segment_${label.lowercase()}")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (path == "/") Icons.Default.Folder else Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = if (isCurrent) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                        color = if (isCurrent) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (index < segments.size - 1) {
                Text(
                    text = " › ",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@Composable
private fun SearchAndFilterHeader(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedCacheFilter: CloudCacheFilter,
    onCacheFilterSelect: (CloudCacheFilter) -> Unit,
    selectedCategoryFilter: FileCategory?,
    onCategoryFilterSelect: (FileCategory?) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search by name, #tag, or content snippet…") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ElectricCyan) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_filter_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CloudCacheFilter.entries.forEach { filter ->
                val selected = selectedCacheFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onCacheFilterSelect(filter) },
                    label = { Text(filter.label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.2f),
                        selectedLabelColor = ElectricCyan
                    ),
                    modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                )
            }

            listOf<Pair<FileCategory, String>>(
                FileCategory.DOCUMENT to "📄 Docs",
                FileCategory.PHOTO to "🖼️ Photos",
                FileCategory.PDF to "📑 PDF",
                FileCategory.VIDEO to "🎥 Videos",
                FileCategory.AUDIO to "🎵 Audio"
            ).forEach { (cat, label) ->
                val selected = selectedCategoryFilter == cat
                FilterChip(
                    selected = selected,
                    onClick = { onCategoryFilterSelect(if (selected) null else cat) },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldSync.copy(alpha = 0.2f),
                        selectedLabelColor = EmeraldSync
                    ),
                    modifier = Modifier.testTag("category_chip_${cat.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun SubfoldersRowSection(
    folders: List<VaultFolder>,
    isSelectionMode: Boolean,
    selectedFilesCount: Int,
    onFolderClick: (VaultFolder) -> Unit,
    onFolderOptionsClick: ((VaultFolder) -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isSelectionMode) "Drop Target / Move to Folder" else "Folders (${folders.size})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (isSelectionMode) ElectricCyan else MaterialTheme.colorScheme.onSurface
            )
            if (isSelectionMode) {
                Text(
                    text = "Tap a folder to move $selectedFilesCount file(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
            modifier = Modifier.testTag("subfolders_row")
        ) {
            items(folders, key = { it.id }) { folder ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelectionMode) ElectricCyan.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        if (isSelectionMode) ElectricCyan else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onFolderClick(folder) }
                        .testTag("folder_card_${folder.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val folderColor = folderAccentColor(folder.folderColor)
                        Surface(
                            shape = CircleShape,
                            color = folderColor.copy(alpha = 0.2f),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isSelectionMode) Icons.Default.DriveFileMove else Icons.Default.Folder,
                                    contentDescription = null,
                                    tint = folderColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${folder.itemCount} items",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (!isSelectionMode && onFolderOptionsClick != null) {
                            IconButton(
                                onClick = { onFolderOptionsClick(folder) },
                                modifier = Modifier
                                    .size(24.dp)
                                    .testTag("subfolder_more_btn_${folder.name.lowercase()}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Folder options",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Material 3 Swipe-to-Dismiss / Swipe-to-Action item.
 * - Swipe Start-to-End (Left-to-Right):
 *     If Cloud-Only -> Cache / Download to Device
 *     If Cached -> Pin / Unpin Offline Priority
 * - Swipe End-to-Start (Right-to-Left):
 *     If Cached -> Free Space (keep in Telegram Cloud)
 *     If Cloud-Only -> Move to Folder
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableTelegramFileItem(
    file: VaultFile,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onToggleSelect: () -> Unit,
    onLongClick: () -> Unit,
    onClick: () -> Unit,
    onCacheOffline: () -> Unit,
    onFreeSpace: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveToFolder: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    if (file.isCloudOnly) {
                        onCacheOffline()
                    } else {
                        onTogglePin()
                    }
                    false // smoothly snaps back after triggering action
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    if (!file.isCloudOnly) {
                        onFreeSpace()
                    } else {
                        onMoveToFolder()
                    }
                    false // smoothly snaps back after triggering action
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val color by animateColorAsState(
                targetValue = when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> {
                        if (file.isCloudOnly) EmeraldSync.copy(alpha = 0.85f) else AmberAudio.copy(alpha = 0.85f)
                    }
                    SwipeToDismissBoxValue.EndToStart -> {
                        if (!file.isCloudOnly) ElectricCyan.copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                    }
                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                },
                label = "swipe_bg_color"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(color)
                    .padding(horizontal = 20.dp),
                contentAlignment = if (direction == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                if (direction == SwipeToDismissBoxValue.StartToEnd) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (file.isCloudOnly) Icons.Default.CloudDownload else Icons.Default.PushPin,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = if (file.isCloudOnly) "Download to Cache" else "Toggle Offline Pin",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                    }
                } else if (direction == SwipeToDismissBoxValue.EndToStart) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (!file.isCloudOnly) "Free Local Space" else "Move to Folder",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                        Icon(
                            imageVector = if (!file.isCloudOnly) Icons.Default.DeleteSweep else Icons.AutoMirrored.Filled.DriveFileMove,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        },
        modifier = Modifier.testTag("swipe_file_item_${file.id}")
    ) {
        TelegramFileCard(
            file = file,
            isSelected = isSelected,
            isSelectionMode = isSelectionMode,
            onToggleSelect = onToggleSelect,
            onClick = onClick,
            onLongClick = onLongClick,
            onCacheOffline = onCacheOffline,
            onFreeSpace = onFreeSpace,
            onTogglePin = onTogglePin,
            onMoveToFolder = onMoveToFolder
        )
    }
}

@Composable
private fun TelegramFileCard(
    file: VaultFile,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onToggleSelect: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCacheOffline: () -> Unit,
    onFreeSpace: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveToFolder: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("file_card_${file.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected)
                ElectricCyan.copy(alpha = 0.14f)
            else
                MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(
            1.dp,
            if (isSelected) ElectricCyan else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    modifier = Modifier.testTag("checkbox_${file.id}")
                )
                Spacer(modifier = Modifier.width(6.dp))
            }

            // Category Icon
            val catColor = categoryColor(file.fileCategory)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = catColor.copy(alpha = 0.16f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = categoryIcon(file.fileCategory),
                        contentDescription = null,
                        tint = catColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // File Details & Badges
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = formatFileSize(file.sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                    val timeMs = file.updatedAt?.toDate()?.time ?: file.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    Text(
                        text = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timeMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Availability Badges
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (file.isCloudOnly) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ElectricCyan.copy(alpha = 0.14f),
                            border = BorderStroke(0.8.dp, ElectricCyan.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Cloud, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(11.dp))
                                Text("Cloud Only", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = EmeraldSync.copy(alpha = 0.14f),
                            border = BorderStroke(0.8.dp, EmeraldSync.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Smartphone, contentDescription = null, tint = EmeraldSync, modifier = Modifier.size(11.dp))
                                Text("Offline Ready", style = MaterialTheme.typography.labelSmall, color = EmeraldSync)
                            }
                        }
                    }

                    if (file.offlinePinned) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = AmberAudio.copy(alpha = 0.16f),
                            border = BorderStroke(0.8.dp, AmberAudio.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(Icons.Default.PushPin, contentDescription = null, tint = AmberAudio, modifier = Modifier.size(10.dp))
                                Text("Pinned", style = MaterialTheme.typography.labelSmall, color = AmberAudio)
                            }
                        }
                    }
                }
            }

            // Quick Action Buttons
            if (!isSelectionMode) {
                if (file.isCloudOnly) {
                    IconButton(
                        onClick = onCacheOffline,
                        modifier = Modifier.testTag("action_cache_${file.id}")
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = "Cache to Device", tint = EmeraldSync)
                    }
                } else {
                    IconButton(
                        onClick = onFreeSpace,
                        modifier = Modifier.testTag("action_free_space_${file.id}")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Free Local Space", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More actions")
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Move to Folder…") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onMoveToFolder()
                            }
                        )

                        DropdownMenuItem(
                            text = { Text(if (file.offlinePinned) "Unpin from Priority" else "Pin for Offline Priority") },
                            leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null, tint = AmberAudio) },
                            onClick = {
                                showMenu = false
                                onTogglePin()
                            }
                        )

                        if (!file.isCloudOnly) {
                            DropdownMenuItem(
                                text = { Text("Free Space (Cloud Only)") },
                                leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showMenu = false
                                    onFreeSpace()
                                }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Download to Cache") },
                                leadingIcon = { Icon(Icons.Default.CloudDownload, contentDescription = null, tint = EmeraldSync) },
                                onClick = {
                                    showMenu = false
                                    onCacheOffline()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchActionBar(
    selectedCount: Int,
    onCacheSelected: () -> Unit,
    onFreeSpaceSelected: () -> Unit,
    onMoveSelected: () -> Unit,
    onPinSelected: () -> Unit,
    onCancel: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("batch_action_bar"),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$selectedCount file(s)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = ElectricCyan
            )

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = onCacheSelected, modifier = Modifier.testTag("batch_cache_button")) {
                    Icon(Icons.Default.CloudDownload, contentDescription = "Cache Selected", tint = EmeraldSync)
                }
                IconButton(onClick = onFreeSpaceSelected, modifier = Modifier.testTag("batch_free_space_button")) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Free Space Selected", tint = MaterialTheme.colorScheme.error)
                }
                IconButton(onClick = onMoveSelected, modifier = Modifier.testTag("batch_move_button")) {
                    Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = "Move Selected", tint = ElectricCyan)
                }
                IconButton(onClick = onPinSelected, modifier = Modifier.testTag("batch_pin_button")) {
                    Icon(Icons.Default.PushPin, contentDescription = "Pin Selected", tint = AmberAudio)
                }
                IconButton(onClick = onCancel, modifier = Modifier.testTag("batch_cancel_button")) {
                    Icon(Icons.Default.Clear, contentDescription = "Cancel Selection")
                }
            }
        }
    }
}

@Composable
private fun CreateFolderModalDialog(
    parentPath: String,
    onDismiss: () -> Unit,
    onCreate: (String, FolderAccent) -> Unit
) {
    var folderName by remember { mutableStateOf("") }
    var selectedAccent by remember { mutableStateOf(FolderAccent.CYAN) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Cloud Folder", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Creating in: $parentPath",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it.replace("/", "_") },
                    label = { Text("Folder Name") },
                    placeholder = { Text("e.g. Scans, Work, Receipts") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_folder_name_input")
                )

                Text("Folder Color Accent:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FolderAccent.entries.forEach { accent ->
                        val accentColor = folderAccentColor(accent.name)
                        Surface(
                            shape = CircleShape,
                            color = accentColor,
                            border = if (selectedAccent == accent) BorderStroke(2.dp, Color.White) else null,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { selectedAccent = accent }
                        ) {
                            if (selectedAccent == accent) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(folderName, selectedAccent) },
                enabled = folderName.trim().isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color.Black),
                modifier = Modifier.testTag("create_folder_confirm_button")
            ) {
                Text("Create Folder")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun MoveFileToFolderDialog(
    file: VaultFile,
    folders: List<VaultFolder>,
    currentPath: String,
    onDismiss: () -> Unit,
    onMove: (String) -> Unit
) {
    val destinations = remember(folders) {
        listOf("/" to "Root Vault (/)", "/Documents" to "Documents", "/Scans" to "Scans", "/Media" to "Media") +
            folders.map { it.fullPath to it.name }
    }.distinctBy { it.first }

    var selectedDestination by remember { mutableStateOf(destinations.firstOrNull { it.first != currentPath }?.first ?: "/") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move File to Folder", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Move \"${file.name}\" to:",
                    style = MaterialTheme.typography.bodySmall
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                ) {
                    items(destinations) { (path, label) ->
                        val isCurrent = path.equals(currentPath, ignoreCase = true)
                        val isSelected = selectedDestination == path
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) ElectricCyan.copy(alpha = 0.16f) else Color.Transparent,
                            border = if (isSelected) BorderStroke(1.dp, ElectricCyan) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !isCurrent) { selectedDestination = path }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = null, tint = if (isSelected) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    Text(path, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (isCurrent) {
                                    Text("Current", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onMove(selectedDestination) },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color.Black),
                modifier = Modifier.testTag("confirm_move_file_button")
            ) {
                Text("Move Here")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun MoveBatchFilesDialog(
    files: List<VaultFile>,
    folders: List<VaultFolder>,
    onDismiss: () -> Unit,
    onMove: (String) -> Unit
) {
    val destinations = remember(folders) {
        listOf("/" to "Root Vault (/)", "/Documents" to "Documents", "/Scans" to "Scans", "/Media" to "Media") +
            folders.map { it.fullPath to it.name }
    }.distinctBy { it.first }

    var selectedDestination by remember { mutableStateOf(destinations.first().first) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move ${files.size} Files", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Select destination folder:")
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                ) {
                    items(destinations) { (path, label) ->
                        val isSelected = selectedDestination == path
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) ElectricCyan.copy(alpha = 0.16f) else Color.Transparent,
                            border = if (isSelected) BorderStroke(1.dp, ElectricCyan) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedDestination = path }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Folder, contentDescription = null, tint = if (isSelected) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    Text(path, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onMove(selectedDestination) },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color.Black),
                modifier = Modifier.testTag("confirm_batch_move_button")
            ) {
                Text("Move All")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun FreeSpaceConfirmDialog(
    file: VaultFile,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Free Local Storage", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Remove \"${file.name}\" from device storage to free ${formatFileSize(file.sizeBytes)}?")
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ElectricCyan.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.CloudDone, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Text(
                            text = "File remains safely backed up in Telegram. You can stream or re-download it anytime.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = Color.White),
                modifier = Modifier.testTag("confirm_free_space_button")
            ) {
                Text("Free Space")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun EmptyFolderState(
    folderPath: String,
    hasFilter: Boolean,
    onResetFilter: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = ElectricCyan.copy(alpha = 0.12f),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (hasFilter) Icons.Default.Search else Icons.Default.FolderOpen,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Text(
                text = if (hasFilter) "No matching files" else "Folder is Empty",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = if (hasFilter)
                    "Try clearing your search query or changing the filter chip."
                else
                    "No files found in $folderPath. Upload or move files here.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (hasFilter) {
                OutlinedButton(onClick = onResetFilter) {
                    Text("Clear Filters")
                }
            }
        }
    }
}
