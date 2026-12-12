package com.example.ui.screens

import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoDelete
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.FileCategory
import com.example.data.model.FolderBackupProgress
import com.example.data.model.SyncStatus
import com.example.data.model.UiState
import com.example.data.model.VaultFile
import com.example.data.model.formatFileSize
import com.example.ui.components.FolderBackupHubSheet
import com.example.ui.components.GooglePhotosViewer
import com.example.ui.components.VaultFileRowCard
import com.example.ui.components.categoryColor
import com.example.ui.components.categoryIcon
import com.example.ui.theme.AmberAudio
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.VioletVideo
import com.example.viewmodel.VaultViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class GalleryViewMode(val label: String) {
    PHOTOS_TIMELINE("Photos"),
    ALBUMS_FOLDERS("Albums & Folders"),
    AUDIO_DOCS("Audio & Docs")
}

enum class MediaFilter(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos")
}

data class MediaDateSection(
    val dateLabel: String,
    val timestamp: Long,
    val items: List<VaultFile>
)

data class FolderAlbumInfo(
    val folderPath: String,
    val folderName: String,
    val photos: List<VaultFile>,
    val videos: List<VaultFile>,
    val latestFile: VaultFile?,
    val totalSizeBytes: Long,
    val isHidden: Boolean,
    val backedUpCount: Int,
    val totalCount: Int
) {
    val totalMediaCount: Int get() = photos.size + videos.size
    val isFullyBackedUp: Boolean get() = totalCount > 0 && backedUpCount >= totalCount
    val progressPercent: Float get() = if (totalCount == 0) 100f else (backedUpCount.toFloat() / totalCount * 100f).coerceIn(0f, 100f)
}

@Composable
fun GalleryScreen(
    viewModel: VaultViewModel,
    onOpenFile: (VaultFile) -> Unit
) {
    val filesState by viewModel.filesState.collectAsStateWithLifecycle()
    val allFiles = (filesState as? UiState.Success)?.data.orEmpty()
    val folderProgressList by viewModel.folderBackupProgressList.collectAsStateWithLifecycle()
    val securityPrefs by viewModel.securityPrefs.collectAsStateWithLifecycle()
    val permittedAutoDeleteFolders by viewModel.permittedAutoDeleteFolders.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var activeViewMode by remember { mutableStateOf(GalleryViewMode.PHOTOS_TIMELINE) }
    var activeMediaFilter by remember { mutableStateOf(MediaFilter.ALL) }
    var activeAlbum by remember { mutableStateOf<FolderAlbumInfo?>(null) }
    var activeFullScreenFile by remember { mutableStateOf<VaultFile?>(null) }
    var showBackupHubSheet by remember { mutableStateOf(false) }

    // Audio Player State for Audio & Docs tab
    var activeAudioFile by remember { mutableStateOf<VaultFile?>(null) }
    var isAudioPlaying by remember { mutableStateOf(false) }
    var audioPositionMs by remember { mutableIntStateOf(0) }
    var audioDurationMs by remember { mutableIntStateOf(1) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            }
            mediaPlayer = null
        }
    }

    LaunchedEffect(isAudioPlaying, mediaPlayer) {
        while (isAudioPlaying && mediaPlayer != null) {
            runCatching {
                audioPositionMs = mediaPlayer?.currentPosition ?: 0
                audioDurationMs = (mediaPlayer?.duration ?: 1).coerceAtLeast(1)
            }
            delay(350)
        }
    }

    fun playAudioTrack(file: VaultFile) {
        scope.launch {
            val readable = viewModel.resolveReadableFile(file)
            if (readable == null || !readable.exists()) {
                viewModel.showMessage("Audio file unavailable offline.")
                return@launch
            }
            runCatching {
                mediaPlayer?.stop()
                mediaPlayer?.release()
                val mp = MediaPlayer().apply {
                    setDataSource(readable.absolutePath)
                    prepare()
                    start()
                    setOnCompletionListener {
                        isAudioPlaying = false
                        audioPositionMs = 0
                    }
                }
                mediaPlayer = mp
                activeAudioFile = file
                audioDurationMs = mp.duration.coerceAtLeast(1)
                audioPositionMs = 0
                isAudioPlaying = true
            }.onFailure {
                viewModel.showMessage("Unable to play audio: ${it.localizedMessage}")
            }
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importMediaOrDocs(uris)
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importMediaOrDocs(uris)
    }

    // Google Photos Full-Screen Lightbox & Video Player Overlay
    if (activeFullScreenFile != null) {
        GooglePhotosViewer(
            file = activeFullScreenFile!!,
            viewModel = viewModel,
            onClose = { activeFullScreenFile = null },
            onOpenFullDetail = { file ->
                activeFullScreenFile = null
                onOpenFile(file)
            }
        )
        return
    }

    // Backup Hub Bottom Sheet
    if (showBackupHubSheet) {
        FolderBackupHubSheet(
            viewModel = viewModel,
            onDismiss = { showBackupHubSheet = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("gallery_screen")
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Google Photos Gallery",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Cloud backed up • Auto-delete storage saver",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { showBackupHubSheet = true },
                    modifier = Modifier.testTag("gallery_backup_hub_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudSync,
                        contentDescription = "Backup Hub",
                        tint = ElectricCyan
                    )
                }
                Button(
                    onClick = {
                        if (activeViewMode == GalleryViewMode.AUDIO_DOCS) {
                            docPicker.launch(arrayOf("audio/*", "application/pdf", "text/*"))
                        } else {
                            mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("gallery_add_media_btn")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add")
                }
            }
        }

        // Top Navigation Tabs (Photos Timeline | Albums & Folders | Audio & Docs)
        TabRow(
            selectedTabIndex = activeViewMode.ordinal,
            modifier = Modifier.fillMaxWidth()
        ) {
            GalleryViewMode.entries.forEach { mode ->
                Tab(
                    selected = activeViewMode == mode,
                    onClick = {
                        activeViewMode = mode
                        activeAlbum = null
                    },
                    text = {
                        Text(
                            text = mode.label,
                            fontWeight = if (activeViewMode == mode) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    modifier = Modifier.testTag("gallery_mode_${mode.name.lowercase()}")
                )
            }
        }

        // Content Area based on View Mode
        Box(modifier = Modifier.weight(1f)) {
            when (activeViewMode) {
                GalleryViewMode.PHOTOS_TIMELINE -> {
                    PhotosTimelineContent(
                        allFiles = allFiles,
                        activeMediaFilter = activeMediaFilter,
                        onFilterChange = { activeMediaFilter = it },
                        onItemClick = { activeFullScreenFile = it }
                    )
                }

                GalleryViewMode.ALBUMS_FOLDERS -> {
                    if (activeAlbum != null) {
                        // Detailed folder view
                        AlbumDetailView(
                            album = activeAlbum!!,
                            allFiles = allFiles,
                            isAutoDeletePermitted = securityPrefs.autoDeleteAfterBackup || activeAlbum!!.folderPath in permittedAutoDeleteFolders,
                            onToggleAutoDelete = { permitted ->
                                viewModel.setFolderAutoDeletePermission(activeAlbum!!.folderPath, permitted)
                            },
                            onBackupFolder = { viewModel.queueFolderBackup(activeAlbum!!.folderPath) },
                            onFreeUpFolder = { viewModel.freeUpStorageForFolder(activeAlbum!!.folderPath) },
                            onBack = { activeAlbum = null },
                            onItemClick = { activeFullScreenFile = it }
                        )
                    } else {
                        // Folders A to Z list
                        AlbumsFoldersContent(
                            allFiles = allFiles,
                            folderProgressList = folderProgressList,
                            permittedAutoDeleteFolders = permittedAutoDeleteFolders,
                            globalAutoDelete = securityPrefs.autoDeleteAfterBackup,
                            onSelectAlbum = { activeAlbum = it },
                            onToggleAutoDeletePermission = { path, permitted ->
                                viewModel.setFolderAutoDeletePermission(path, permitted)
                            },
                            onBackupFolder = { viewModel.queueFolderBackup(it) },
                            onFreeUpFolder = { viewModel.freeUpStorageForFolder(it) }
                        )
                    }
                }

                GalleryViewMode.AUDIO_DOCS -> {
                    AudioAndDocsContent(
                        allFiles = allFiles,
                        activeAudioFile = activeAudioFile,
                        isAudioPlaying = isAudioPlaying,
                        audioPositionMs = audioPositionMs,
                        audioDurationMs = audioDurationMs,
                        onPlayAudio = { playAudioTrack(it) },
                        onPauseToggle = {
                            if (isAudioPlaying) {
                                mediaPlayer?.pause()
                                isAudioPlaying = false
                            } else {
                                mediaPlayer?.start()
                                isAudioPlaying = true
                            }
                        },
                        onSeekAudio = { pos ->
                            audioPositionMs = pos
                            mediaPlayer?.seekTo(pos)
                        },
                        onStopAudio = {
                            runCatching {
                                mediaPlayer?.stop()
                                mediaPlayer?.release()
                            }
                            mediaPlayer = null
                            activeAudioFile = null
                            isAudioPlaying = false
                        },
                        onOpenFile = onOpenFile,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------
// TAB 1: PHOTOS TIMELINE (Date-wise grouping Google Photos style)
// -------------------------------------------------------------
@Composable
private fun PhotosTimelineContent(
    allFiles: List<VaultFile>,
    activeMediaFilter: MediaFilter,
    onFilterChange: (MediaFilter) -> Unit,
    onItemClick: (VaultFile) -> Unit
) {
    val mediaFiles = remember(allFiles, activeMediaFilter) {
        allFiles.filter { file ->
            when (activeMediaFilter) {
                MediaFilter.ALL -> file.fileCategory == FileCategory.PHOTO || file.fileCategory == FileCategory.VIDEO
                MediaFilter.PHOTOS -> file.fileCategory == FileCategory.PHOTO
                MediaFilter.VIDEOS -> file.fileCategory == FileCategory.VIDEO
            }
        }
    }

    val dateSections = remember(mediaFiles) {
        groupMediaByDate(mediaFiles)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Quick Filters Pill Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MediaFilter.entries.forEach { filter ->
                val count = when (filter) {
                    MediaFilter.ALL -> allFiles.count { it.fileCategory == FileCategory.PHOTO || it.fileCategory == FileCategory.VIDEO }
                    MediaFilter.PHOTOS -> allFiles.count { it.fileCategory == FileCategory.PHOTO }
                    MediaFilter.VIDEOS -> allFiles.count { it.fileCategory == FileCategory.VIDEO }
                }
                FilterChip(
                    selected = activeMediaFilter == filter,
                    onClick = { onFilterChange(filter) },
                    label = { Text("${filter.label} ($count)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.20f),
                        selectedLabelColor = ElectricCyan
                    ),
                    modifier = Modifier.testTag("media_filter_${filter.name.lowercase()}")
                )
            }
        }

        if (dateSections.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(52.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("No photos or videos found", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Add photos or videos via the Add button or run a phone backup scan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                dateSections.forEach { section ->
                    // Sticky Header with Date
                    item(key = "header_${section.dateLabel}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = section.dateLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${section.items.size} items",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Grid of 3 items per row (Google Photos layout)
                    val chunked = section.items.chunked(3)
                    items(chunked, key = { chunk -> chunk.first().id }) { rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            rowItems.forEach { mediaItem ->
                                Box(modifier = Modifier.weight(1f)) {
                                    GooglePhotosTile(
                                        file = mediaItem,
                                        onClick = { onItemClick(mediaItem) }
                                    )
                                }
                            }
                            // Fill blank space if row has fewer than 3 items
                            repeat(3 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// TAB 2: ALBUMS & FOLDERS (A to Z Discovery + Auto-Delete Toggle)
// -------------------------------------------------------------
@Composable
private fun AlbumsFoldersContent(
    allFiles: List<VaultFile>,
    folderProgressList: List<FolderBackupProgress>,
    permittedAutoDeleteFolders: Set<String>,
    globalAutoDelete: Boolean,
    onSelectAlbum: (FolderAlbumInfo) -> Unit,
    onToggleAutoDeletePermission: (String, Boolean) -> Unit,
    onBackupFolder: (String) -> Unit,
    onFreeUpFolder: (String) -> Unit
) {
    val albums = remember(allFiles, folderProgressList) {
        buildFolderAlbums(allFiles, folderProgressList)
    }

    if (albums.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Folder, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text("No folders discovered yet", style = MaterialTheme.typography.titleMedium)
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Device Folders (A to Z)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${albums.size} folders found",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(albums, key = { it.folderPath }) { album ->
                val isAutoDeletePermitted = globalAutoDelete || album.folderPath in permittedAutoDeleteFolders
                FolderAlbumCard(
                    album = album,
                    isAutoDeletePermitted = isAutoDeletePermitted,
                    onSelect = { onSelectAlbum(album) },
                    onToggleAutoDelete = { permitted ->
                        onToggleAutoDeletePermission(album.folderPath, permitted)
                    },
                    onBackupFolder = { onBackupFolder(album.folderPath) },
                    onFreeUpFolder = { onFreeUpFolder(album.folderPath) }
                )
            }
        }
    }
}

@Composable
private fun FolderAlbumCard(
    album: FolderAlbumInfo,
    isAutoDeletePermitted: Boolean,
    onSelect: () -> Unit,
    onToggleAutoDelete: (Boolean) -> Unit,
    onBackupFolder: () -> Unit,
    onFreeUpFolder: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onSelect)
            .testTag("album_card_${album.folderName}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Cover preview thumbnail
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    val latest = album.latestFile
                    if (latest != null && !latest.encryptedLocal && latest.localUri != null && File(latest.localUri).exists()) {
                        AsyncImage(
                            model = File(latest.localUri),
                            contentDescription = album.folderName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = if (album.isHidden) Icons.Default.VisibilityOff else Icons.Default.Folder,
                            contentDescription = null,
                            tint = if (album.isHidden) MaterialTheme.colorScheme.tertiary else ElectricCyan,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Folder Info
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = album.folderName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (album.isHidden) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "Hidden",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = album.folderPath,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${album.photos.size} Photos • ${album.videos.size} Videos • ${formatFileSize(album.totalSizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Cloud Status Pill (Green ✔ for backed up, Red ✖ for unbacked files)
                val unbackedCount = (album.totalCount - album.backedUpCount).coerceAtLeast(0)
                Surface(
                    shape = CircleShape,
                    color = if (album.isFullyBackedUp) EmeraldSync.copy(alpha = 0.16f) else Color(0xFFEF5350).copy(alpha = 0.16f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (album.isFullyBackedUp) Icons.Default.CheckCircle else Icons.Default.Close,
                            contentDescription = if (album.isFullyBackedUp) "Backed Up" else "Not Backed Up",
                            tint = if (album.isFullyBackedUp) EmeraldSync else Color(0xFFEF5350),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (album.isFullyBackedUp) "Backed Up ✔" else "$unbackedCount Not Backed ✖",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (album.isFullyBackedUp) EmeraldSync else Color(0xFFEF5350)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { album.progressPercent / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = if (album.isFullyBackedUp) EmeraldSync else Color(0xFFEF5350),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                strokeCap = StrokeCap.Round
            )

            // Auto-Delete Switch for this folder
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.AutoDelete, contentDescription = null, tint = EmeraldSync, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text("Auto-delete local copy after backup", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (isAutoDeletePermitted) "Permission active: frees phone space" else "Keeps local copy on phone",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = isAutoDeletePermitted,
                    onCheckedChange = onToggleAutoDelete,
                    modifier = Modifier.testTag("album_auto_delete_switch_${album.folderName}")
                )
            }

            // Action Buttons
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (album.backedUpCount > 0) {
                    OutlinedButton(
                        onClick = onFreeUpFolder,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("album_free_space_btn_${album.folderName}")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Free Up Space")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Button(
                    onClick = onBackupFolder,
                    enabled = !album.isFullyBackedUp,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (album.isFullyBackedUp) EmeraldSync else ElectricCyan,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier.testTag("album_backup_btn_${album.folderName}")
                ) {
                    Icon(
                        imageVector = if (album.isFullyBackedUp) Icons.Default.Check else Icons.Default.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (album.isFullyBackedUp) "Backed Up" else "Backup Folder")
                }
            }
        }
    }
}

// -------------------------------------------------------------
// ALBUM DETAIL VIEW (Media inside folder grouped by Date)
// -------------------------------------------------------------
@Composable
private fun AlbumDetailView(
    album: FolderAlbumInfo,
    allFiles: List<VaultFile>,
    isAutoDeletePermitted: Boolean,
    onToggleAutoDelete: (Boolean) -> Unit,
    onBackupFolder: () -> Unit,
    onFreeUpFolder: () -> Unit,
    onBack: () -> Unit,
    onItemClick: (VaultFile) -> Unit
) {
    BackHandler(onBack = onBack)

    var mediaFilter by remember { mutableStateOf(MediaFilter.ALL) }

    val filesInFolder = remember(allFiles, album.folderPath, mediaFilter) {
        val folderFiles = allFiles.filter {
            it.folderPath == album.folderPath || it.folderPath.startsWith("${album.folderPath}/")
        }
        when (mediaFilter) {
            MediaFilter.ALL -> folderFiles.filter { it.fileCategory == FileCategory.PHOTO || it.fileCategory == FileCategory.VIDEO }
            MediaFilter.PHOTOS -> folderFiles.filter { it.fileCategory == FileCategory.PHOTO }
            MediaFilter.VIDEOS -> folderFiles.filter { it.fileCategory == FileCategory.VIDEO }
        }
    }

    val dateSections = remember(filesInFolder) {
        groupMediaByDate(filesInFolder)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Album Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Folders")
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = album.folderName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${album.totalMediaCount} items • ${album.folderPath}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            val unbackedCount = (album.totalCount - album.backedUpCount).coerceAtLeast(0)
            Surface(
                shape = CircleShape,
                color = if (album.isFullyBackedUp) EmeraldSync.copy(alpha = 0.16f) else Color(0xFFEF5350).copy(alpha = 0.16f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = if (album.isFullyBackedUp) Icons.Default.CheckCircle else Icons.Default.Close,
                        contentDescription = if (album.isFullyBackedUp) "Backed Up" else "Not Backed Up",
                        tint = if (album.isFullyBackedUp) EmeraldSync else Color(0xFFEF5350),
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (album.isFullyBackedUp) "Backed Up ✔" else "$unbackedCount Not Backed ✖",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (album.isFullyBackedUp) EmeraldSync else Color(0xFFEF5350)
                    )
                }
            }
        }

        // Action banner: Auto-delete switch & Backup
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.AutoDelete, contentDescription = null, tint = EmeraldSync, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Auto-delete local copies on backup",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Switch(
                    checked = isAutoDeletePermitted,
                    onCheckedChange = onToggleAutoDelete
                )
            }
        }

        // Sub filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MediaFilter.entries.forEach { f ->
                FilterChip(
                    selected = mediaFilter == f,
                    onClick = { mediaFilter = f },
                    label = { Text(f.label) }
                )
            }
        }

        // Media items in date timeline
        if (dateSections.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No items found in this folder", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                dateSections.forEach { section ->
                    item(key = "album_date_${section.dateLabel}") {
                        Text(
                            text = section.dateLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    val chunked = section.items.chunked(3)
                    items(chunked, key = { it.first().id }) { rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            rowItems.forEach { mediaItem ->
                                Box(modifier = Modifier.weight(1f)) {
                                    GooglePhotosTile(
                                        file = mediaItem,
                                        onClick = { onItemClick(mediaItem) }
                                    )
                                }
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// GOOGLE PHOTOS TILE (Aspect ratio tile with video badge)
// -------------------------------------------------------------
@Composable
private fun GooglePhotosTile(
    file: VaultFile,
    onClick: () -> Unit
) {
    val isVideo = file.fileCategory == FileCategory.VIDEO
    val isBackedUp = file.fileSyncStatus == SyncStatus.SYNCED || !file.telegramFileId.isNullOrBlank()

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .testTag("gallery_tile_${file.id}")
    ) {
        val path = file.localPath
        if (!file.encryptedLocal && path != null && File(path).exists()) {
            AsyncImage(
                model = File(path),
                contentDescription = file.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isVideo) VioletVideo.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (file.encryptedLocal) Icons.Default.Lock
                    else if (isVideo) Icons.Default.PlayArrow
                    else Icons.Default.PhotoLibrary,
                    contentDescription = null,
                    tint = if (isVideo) VioletVideo else ElectricCyan,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        // Top right backup status indicator (Green ✔ for backed up, Red ✖ for not backed up)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(20.dp)
                .background(
                    if (isBackedUp) EmeraldSync else Color(0xFFD32F2F),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isBackedUp) Icons.Default.Check else Icons.Default.Close,
                contentDescription = if (isBackedUp) "Backed Up" else "Not Backed Up",
                tint = Color.White,
                modifier = Modifier.size(13.dp)
            )
        }

        // Bottom gradient overlay for video duration / filename
        if (isVideo) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))
                        )
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = formatFileSize(file.sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------
// TAB 3: AUDIO & VAULT DOCS
// -------------------------------------------------------------
@Composable
private fun AudioAndDocsContent(
    allFiles: List<VaultFile>,
    activeAudioFile: VaultFile?,
    isAudioPlaying: Boolean,
    audioPositionMs: Int,
    audioDurationMs: Int,
    onPlayAudio: (VaultFile) -> Unit,
    onPauseToggle: () -> Unit,
    onSeekAudio: (Int) -> Unit,
    onStopAudio: () -> Unit,
    onOpenFile: (VaultFile) -> Unit,
    viewModel: VaultViewModel
) {
    val audioAndDocs = remember(allFiles) {
        allFiles.filter {
            it.fileCategory == FileCategory.AUDIO ||
            it.fileCategory == FileCategory.PDF ||
            it.fileCategory == FileCategory.EXCEL ||
            it.fileCategory == FileCategory.DOCUMENT
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (audioAndDocs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No audio tracks or documents in vault", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(audioAndDocs, key = { it.id }) { item ->
                    if (item.fileCategory == FileCategory.AUDIO) {
                        AudioRowItem(
                            file = item,
                            isActive = activeAudioFile?.id == item.id,
                            isPlaying = activeAudioFile?.id == item.id && isAudioPlaying,
                            onPlay = { onPlayAudio(item) },
                            onOpen = { onOpenFile(item) }
                        )
                    } else {
                        VaultFileRowCard(
                            file = item,
                            onOpen = { onOpenFile(item) },
                            onSyncTelegram = { viewModel.syncFileToTelegram(item) },
                            onToggleEncrypt = { viewModel.toggleOfflineEncryption(item) },
                            onConvertAction = if (item.fileCategory == FileCategory.PDF) {
                                { viewModel.convertPdfToExcel(item) }
                            } else {
                                { viewModel.convertSpreadsheetToPdf(item) }
                            },
                            convertLabel = if (item.fileCategory == FileCategory.PDF) "Convert → Excel" else "Convert → PDF",
                            onRenameMove = { onOpenFile(item) },
                            onDelete = { viewModel.deleteFile(item) }
                        )
                    }
                }
            }
        }

        // Mini Audio Player Bar
        activeAudioFile?.let { track ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AudioFile, contentDescription = null, tint = AmberAudio)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(track.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${formatDurationMs(audioPositionMs)} / ${formatDurationMs(audioDurationMs)}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Row {
                            IconButton(onClick = onPauseToggle) {
                                Icon(
                                    imageVector = if (isAudioPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isAudioPlaying) "Pause" else "Play"
                                )
                            }
                            IconButton(onClick = onStopAudio) {
                                Icon(Icons.Default.Stop, contentDescription = "Stop")
                            }
                        }
                    }
                    Slider(
                        value = audioPositionMs.toFloat().coerceIn(0f, audioDurationMs.toFloat()),
                        onValueChange = { onSeekAudio(it.toInt()) },
                        valueRange = 0f..audioDurationMs.toFloat()
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioRowItem(
    file: VaultFile,
    isActive: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onOpen: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, if (isActive) AmberAudio else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = AmberAudio.copy(alpha = 0.2f),
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onPlay)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = AmberAudio,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${formatFileSize(file.sizeBytes)} • ${file.folderPath}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(8.dp))
            val isBackedUp = file.fileSyncStatus == SyncStatus.SYNCED || !file.telegramFileId.isNullOrBlank()
            Surface(
                shape = CircleShape,
                color = if (isBackedUp) EmeraldSync.copy(alpha = 0.16f) else Color(0xFFEF5350).copy(alpha = 0.16f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = if (isBackedUp) Icons.Default.CheckCircle else Icons.Default.Close,
                        contentDescription = if (isBackedUp) "Backed Up" else "Not Backed Up",
                        tint = if (isBackedUp) EmeraldSync else Color(0xFFEF5350),
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (isBackedUp) "Backed Up ✔" else "Not Backed ✖",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isBackedUp) EmeraldSync else Color(0xFFEF5350),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------
// HELPERS FOR DATE & FOLDER GROUPING
// -------------------------------------------------------------
fun groupMediaByDate(files: List<VaultFile>): List<MediaDateSection> {
    val grouped = linkedMapOf<String, MutableList<VaultFile>>()
    val dateFormatSameYear = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
    val dateFormatOtherYear = SimpleDateFormat("d MMMM yyyy", Locale.getDefault())

    val now = Calendar.getInstance()
    val todayYear = now.get(Calendar.YEAR)
    val todayDay = now.get(Calendar.DAY_OF_YEAR)

    val sorted = files.sortedWith(compareByDescending { file ->
        file.createdAt?.toDate()?.time
            ?: file.localPath?.let { runCatching { File(it).lastModified() }.getOrNull() }
            ?: 0L
    })

    for (file in sorted) {
        val timeMillis = file.createdAt?.toDate()?.time
            ?: file.localPath?.let { runCatching { File(it).lastModified() }.getOrNull() }
            ?: 0L

        val label = if (timeMillis <= 0L) {
            "Earlier"
        } else {
            val itemCal = Calendar.getInstance().apply { timeInMillis = timeMillis }
            val itemYear = itemCal.get(Calendar.YEAR)
            val itemDay = itemCal.get(Calendar.DAY_OF_YEAR)

            when {
                itemYear == todayYear && itemDay == todayDay -> "Today"
                itemYear == todayYear && itemDay == todayDay - 1 -> "Yesterday"
                itemYear == todayYear -> dateFormatSameYear.format(Date(timeMillis))
                else -> dateFormatOtherYear.format(Date(timeMillis))
            }
        }
        grouped.getOrPut(label) { mutableListOf() }.add(file)
    }

    return grouped.map { (label, items) ->
        val firstTimestamp = items.firstOrNull()?.let {
            it.createdAt?.toDate()?.time
                ?: it.localPath?.let { p -> runCatching { File(p).lastModified() }.getOrNull() }
        } ?: 0L
        MediaDateSection(label, firstTimestamp, items)
    }
}

fun buildFolderAlbums(
    allFiles: List<VaultFile>,
    folderProgressList: List<FolderBackupProgress>
): List<FolderAlbumInfo> {
    val mediaFiles = allFiles.filter { it.fileCategory == FileCategory.PHOTO || it.fileCategory == FileCategory.VIDEO }
    val byPath = mediaFiles.groupBy { it.folderPath }
    val allPaths = (byPath.keys + folderProgressList.map { it.folderFullPath })
        .filter { it.isNotBlank() && it != "/" }
        .toSet()

    val albums = allPaths.map { path ->
        val filesInFolder = byPath[path].orEmpty()
        val photos = filesInFolder.filter { it.fileCategory == FileCategory.PHOTO }
        val videos = filesInFolder.filter { it.fileCategory == FileCategory.VIDEO }
        val latest = filesInFolder.maxByOrNull {
            it.createdAt?.toDate()?.time
                ?: it.localPath?.let { p -> runCatching { File(p).lastModified() }.getOrNull() }
                ?: 0L
        }
        val folderProgress = folderProgressList.firstOrNull { it.folderFullPath == path }
        val folderName = folderProgress?.folderName
            ?: path.substringAfterLast('/').ifBlank { path }
        val totalSize = filesInFolder.sumOf { it.sizeBytes }
        val backedUp = filesInFolder.count { it.fileSyncStatus == SyncStatus.SYNCED || !it.telegramFileId.isNullOrBlank() }
        val isHidden = folderName.startsWith(".") || path.contains("/.")

        FolderAlbumInfo(
            folderPath = path,
            folderName = folderName,
            photos = photos,
            videos = videos,
            latestFile = latest,
            totalSizeBytes = totalSize,
            isHidden = isHidden,
            backedUpCount = folderProgress?.backedUpFiles ?: backedUp,
            totalCount = folderProgress?.totalFiles ?: filesInFolder.size
        )
    }

    return albums.sortedBy { it.folderName.lowercase() }
}

private fun formatDurationMs(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%d:%02d".format(min, sec)
}
