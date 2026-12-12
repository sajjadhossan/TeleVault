package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.FileCategory
import com.example.data.model.UiState
import com.example.data.model.VaultFile
import com.example.data.model.formatFileSize
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSync
import com.example.viewmodel.VaultViewModel

enum class CacheTabFilter(val label: String) {
    ALL_CACHED("All Cached"),
    PINNED_ONLY("📌 Pinned Offline"),
    UNPINNED("Normal Cache"),
    CLOUD_ONLY("☁️ Cloud Only")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineCacheManagerScreen(
    viewModel: VaultViewModel,
    onOpenFile: (VaultFile) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val filesState by viewModel.filesState.collectAsStateWithLifecycle()
    val storageReport by viewModel.storageUsageReport.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(CacheTabFilter.ALL_CACHED) }
    var selectedCategoryFilter by remember { mutableStateOf<FileCategory?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showBulkClearDialog by remember { mutableStateOf(false) }
    var categoryToClear by remember { mutableStateOf<FileCategory?>(null) }
    var fileToClearCache by remember { mutableStateOf<VaultFile?>(null) }

    LaunchedEffect(Unit) {
        viewModel.loadStorageUsage()
    }

    val allFiles = (filesState as? UiState.Success)?.data.orEmpty()

    // Calculated metrics
    val localFiles = remember(allFiles) { allFiles.filter { !it.isCloudOnly } }
    val pinnedFiles = remember(allFiles) { allFiles.filter { it.offlinePinned } }
    val pinnedLocalFiles = remember(pinnedFiles) { pinnedFiles.filter { !it.isCloudOnly } }
    val pinnedCloudFiles = remember(pinnedFiles) { pinnedFiles.filter { it.isCloudOnly } }
    val unpinnedCachedFiles = remember(localFiles) { localFiles.filter { !it.offlinePinned } }

    val totalCachedBytes = remember(localFiles) { localFiles.sumOf { it.sizeBytes } }
    val pinnedCachedBytes = remember(pinnedLocalFiles) { pinnedLocalFiles.sumOf { it.sizeBytes } }
    val unpinnedCachedBytes = remember(unpinnedCachedFiles) { unpinnedCachedFiles.sumOf { it.sizeBytes } }

    // Filtered Files List
    val displayedFiles = remember(allFiles, selectedTab, selectedCategoryFilter, searchQuery) {
        allFiles.filter { file ->
            // Tab filter
            val tabMatch = when (selectedTab) {
                CacheTabFilter.ALL_CACHED -> !file.isCloudOnly
                CacheTabFilter.PINNED_ONLY -> file.offlinePinned
                CacheTabFilter.UNPINNED -> !file.isCloudOnly && !file.offlinePinned
                CacheTabFilter.CLOUD_ONLY -> file.isCloudOnly
            }
            // Category filter
            val catMatch = selectedCategoryFilter == null || file.fileCategory == selectedCategoryFilter
            // Search query
            val queryClean = searchQuery.trim().removePrefix("#")
            val queryMatch = queryClean.isBlank() ||
                file.name.contains(queryClean, ignoreCase = true) ||
                file.tags.any { it.contains(queryClean, ignoreCase = true) }

            tabMatch && catMatch && queryMatch
        }.sortedWith(
            compareByDescending<VaultFile> { it.offlinePinned }
                .thenByDescending { !it.isCloudOnly }
                .thenByDescending { it.sizeBytes }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.cache_manager_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.cache_manager_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("cache_manager_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.loadStorageUsage() },
                        modifier = Modifier.testTag("cache_manager_refresh_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh cache metrics")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .testTag("offline_cache_manager_screen")
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Storage Telemetry Hero Card
            item {
                CacheOverviewCard(
                    totalCachedBytes = totalCachedBytes,
                    pinnedCachedBytes = pinnedCachedBytes,
                    unpinnedCachedBytes = unpinnedCachedBytes,
                    localFileCount = localFiles.size,
                    pinnedCount = pinnedFiles.size,
                    pinnedNeedDownloadCount = pinnedCloudFiles.size,
                    onClearUnpinned = { showBulkClearDialog = true },
                    onDownloadAllPinned = { viewModel.downloadAllPinnedFiles() },
                    onPrioritizeAllDocuments = {
                        val docs = allFiles.filter {
                            it.fileCategory == FileCategory.PDF ||
                                it.fileCategory == FileCategory.DOCUMENT ||
                                it.folderPath.startsWith("/Scans")
                        }
                        viewModel.setFilesOfflinePinned(docs, true)
                    }
                )
            }

            // Category Cache Breakdown Strip
            item {
                Text(
                    text = "Cache by Category",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedCategoryFilter == null,
                        onClick = { selectedCategoryFilter = null },
                        label = { Text("All (${formatFileSize(totalCachedBytes)})") },
                        modifier = Modifier.testTag("cache_cat_all")
                    )

                    FileCategory.entries.forEach { cat ->
                        val catFiles = localFiles.filter { it.fileCategory == cat }
                        val catBytes = catFiles.sumOf { it.sizeBytes }
                        val isSelected = selectedCategoryFilter == cat

                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedCategoryFilter = if (isSelected) null else cat
                            },
                            label = {
                                Text("${cat.label} (${formatFileSize(catBytes)})")
                            },
                            trailingIcon = if (catBytes > 0) {
                                {
                                    IconButton(
                                        onClick = { categoryToClear = cat },
                                        modifier = Modifier.size(16.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "Clear ${cat.label} cache",
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyan.copy(alpha = 0.20f),
                                selectedLabelColor = ElectricCyan
                            ),
                            modifier = Modifier.testTag("cache_cat_${cat.name.lowercase()}")
                        )
                    }
                }
            }

            // Tab Filter Bar
            item {
                TabRow(
                    selectedTabIndex = selectedTab.ordinal,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    CacheTabFilter.entries.forEach { tab ->
                        Tab(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            text = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.testTag("cache_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            // Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search cached documents by name or #tag…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cache_search_input")
                )
            }

            // List Header Counter
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Files (${displayedFiles.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Total: ${formatFileSize(displayedFiles.sumOf { it.sizeBytes })}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ElectricCyan
                    )
                }
            }

            // Files List
            if (displayedFiles.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No files match the cache criteria",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Try selecting a different tab or clearing your search query.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(displayedFiles, key = { it.id }) { file ->
                    CacheFileCard(
                        file = file,
                        onOpen = { onOpenFile(file) },
                        onTogglePin = { viewModel.toggleFileOfflinePinned(file) },
                        onClearCache = { fileToClearCache = file },
                        onDownload = { viewModel.downloadFileToDevice(file) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    // Bulk Clear Unpinned Dialog
    if (showBulkClearDialog) {
        AlertDialog(
            onDismissRequest = { showBulkClearDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.CleaningServices,
                    contentDescription = null,
                    tint = EmeraldSync,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { Text(stringResource(R.string.cache_clear_dialog_title)) },
            text = { Text(stringResource(R.string.cache_clear_dialog_desc)) },
            confirmButton = {
                Button(
                    onClick = {
                        showBulkClearDialog = false
                        viewModel.clearAllUnpinnedCache()
                    },
                    modifier = Modifier.testTag("confirm_clear_unpinned_button")
                ) {
                    Text("Free Up Space")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkClearDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Category Clear Dialog
    categoryToClear?.let { cat ->
        AlertDialog(
            onDismissRequest = { categoryToClear = null },
            title = { Text("Clear ${cat.label} Cache?") },
            text = {
                Text(
                    "Cached ${cat.label} files will be removed from your device to save space. Pinned ${cat.label} documents will be preserved, and all files remain safe in Telegram Cloud."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = categoryToClear
                        categoryToClear = null
                        if (target != null) {
                            viewModel.clearCacheForCategory(target, preservePinned = true)
                        }
                    }
                ) {
                    Text("Clear ${cat.label}")
                }
            },
            dismissButton = {
                TextButton(onClick = { categoryToClear = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Individual File Cache Clear Dialog
    fileToClearCache?.let { file ->
        AlertDialog(
            onDismissRequest = { fileToClearCache = null },
            title = { Text("Clear Cache for ${file.name}?") },
            text = {
                Text(
                    "The local copy (${formatFileSize(file.sizeBytes)}) will be removed. The file remains backed up in Telegram and can be streamed or re-downloaded at any time."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = fileToClearCache
                        fileToClearCache = null
                        if (target != null) {
                            viewModel.freeUpStorageSpace(targetFile = target)
                        }
                    }
                ) {
                    Text("Free Space")
                }
            },
            dismissButton = {
                TextButton(onClick = { fileToClearCache = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CacheOverviewCard(
    totalCachedBytes: Long,
    pinnedCachedBytes: Long,
    unpinnedCachedBytes: Long,
    localFileCount: Int,
    pinnedCount: Int,
    pinnedNeedDownloadCount: Int,
    onClearUnpinned: () -> Unit,
    onDownloadAllPinned: () -> Unit,
    onPrioritizeAllDocuments: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cache_overview_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = ElectricCyan.copy(alpha = 0.15f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Storage,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Device Storage Cache",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$localFileCount local files cached (${formatFileSize(totalCachedBytes)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Storage Breakdown Bar
            val pinnedRatio = if (totalCachedBytes > 0) (pinnedCachedBytes.toFloat() / totalCachedBytes).coerceIn(0f, 1f) else 0f

            Column(modifier = Modifier.fillMaxWidth()) {
                LinearProgressIndicator(
                    progress = { pinnedRatio },
                    color = ElectricCyan,
                    trackColor = EmeraldSync.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ElectricCyan)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Pinned Priority: ${formatFileSize(pinnedCachedBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(EmeraldSync)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Normal Cache: ${formatFileSize(unpinnedCachedBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(12.dp))

            // Quick Actions Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onClearUnpinned,
                    enabled = unpinnedCachedBytes > 0,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldSync,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("clear_unpinned_cache_button")
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.cache_clear_unpinned),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (pinnedNeedDownloadCount > 0) {
                    OutlinedButton(
                        onClick = onDownloadAllPinned,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("download_all_pinned_button")
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Download ($pinnedNeedDownloadCount)",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            AssistChip(
                onClick = onPrioritizeAllDocuments,
                label = { Text("📌 Prioritize All Scanned Documents & PDFs") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(14.dp)
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prioritize_all_documents_chip")
            )
        }
    }
}

@Composable
private fun CacheFileCard(
    file: VaultFile,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onClearCache: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fileIcon = when (file.fileCategory) {
        FileCategory.PDF, FileCategory.DOCUMENT -> Icons.Default.Description
        FileCategory.PHOTO -> Icons.Default.Image
        FileCategory.VIDEO -> Icons.Default.Movie
        FileCategory.AUDIO -> Icons.Default.MusicNote
        else -> Icons.Default.Folder
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(
            1.dp,
            if (file.offlinePinned) ElectricCyan.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("cache_file_card_${file.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // File Type Badge
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (file.offlinePinned) ElectricCyan.copy(alpha = 0.20f)
                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = fileIcon,
                            contentDescription = null,
                            tint = if (file.offlinePinned) ElectricCyan else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Name and Path
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${file.folderPath} • ${formatFileSize(file.sizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Priority Pin Button
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.testTag("pin_file_button_${file.id}")
                ) {
                    Icon(
                        imageVector = if (file.offlinePinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (file.offlinePinned) "Unpin offline priority" else "Pin offline priority",
                        tint = if (file.offlinePinned) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Clear or Download Action
                if (!file.isCloudOnly) {
                    IconButton(
                        onClick = onClearCache,
                        modifier = Modifier.testTag("clear_file_cache_button_${file.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CleaningServices,
                            contentDescription = "Free space (clear local cache)",
                            tint = EmeraldSync
                        )
                    }
                } else {
                    IconButton(
                        onClick = onDownload,
                        modifier = Modifier.testTag("download_file_button_${file.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = "Download for offline access",
                            tint = ElectricCyan
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Badges Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Priority Badge
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (file.offlinePinned) ElectricCyan.copy(alpha = 0.18f)
                    else MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Text(
                        text = if (file.offlinePinned) "📌 Pinned Priority" else "Normal Cache",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (file.offlinePinned) FontWeight.Bold else FontWeight.Normal,
                        color = if (file.offlinePinned) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                // Availability Badge
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (!file.isCloudOnly) EmeraldSync.copy(alpha = 0.18f)
                    else Color(0xFF90CAF9).copy(alpha = 0.18f)
                ) {
                    Text(
                        text = if (!file.isCloudOnly) "📱 Available Offline" else "☁️ Cloud Only",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (!file.isCloudOnly) EmeraldSync else Color(0xFF64B5F6),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                // Content Tags
                file.tags.take(2).forEach { tag ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
