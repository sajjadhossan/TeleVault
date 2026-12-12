package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.os.ParcelFileDescriptor
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AudioFile
import android.app.Activity
import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeUp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.data.media.VaultPlaybackManager
import java.util.zip.ZipFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.model.FileCategory
import com.example.data.model.VaultFile
import com.example.data.model.formatFileSize
import com.example.data.telegram.CloudStreamProgress
import com.example.domain.FormatConverterEngine
import com.example.domain.SpreadsheetWorkbook
import com.example.ui.theme.AmberAudio
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.VaultViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileViewerScreen(
    file: VaultFile,
    viewModel: VaultViewModel,
    onBack: () -> Unit,
    onOpenConverted: (VaultFile) -> Unit
) {
    val context = LocalContext.current
    var resolvedFile by remember(file.id, file.encryptedLocal, file.localUri) { mutableStateOf<File?>(null) }
    var isResolving by remember(file.id) { mutableStateOf(true) }

    BackHandler(onBack = onBack)

    LaunchedEffect(file.id, file.encryptedLocal, file.localUri) {
        isResolving = true
        resolvedFile = viewModel.resolveReadableFile(file)
        isResolving = false
    }

    val isInPip by VaultPlaybackManager.isInPipMode.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("file_viewer_screen")
    ) {
        if (!isInPip) {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = file.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${file.fileCategory.label} • ${formatFileSize(file.sizeBytes)}${if (file.encryptedLocal) " • AES-256" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("viewer_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (file.fileCategory == FileCategory.VIDEO) {
                        IconButton(
                            onClick = { (context as? MainActivity)?.enterPipMode() },
                            modifier = Modifier.testTag("viewer_pip_button")
                        ) {
                            Icon(Icons.Default.PictureInPictureAlt, contentDescription = "Floating Popup (PiP)")
                        }
                    }
                    IconButton(
                        onClick = { viewModel.syncFileToTelegram(file) },
                        modifier = Modifier.testTag("viewer_telegram_sync_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Sync to Telegram")
                    }
                IconButton(
                    onClick = { viewModel.toggleOfflineEncryption(file) },
                    modifier = Modifier.testTag("viewer_toggle_encrypt_button")
                ) {
                    Icon(
                        imageVector = if (file.encryptedLocal) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = if (file.encryptedLocal) "Decrypt offline file" else "Encrypt with AES-256",
                        tint = if (file.encryptedLocal) AmberAudio else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = {
                        val f = resolvedFile ?: return@IconButton
                        runCatching {
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                f
                            )
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = file.mimeType
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share ${file.name}"))
                        }.onFailure {
                            viewModel.showMessage("Share unavailable for this file.")
                        }
                    }
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Share file")
                }
            }
        )
        }

        if (isResolving) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return
        }

        val diskFile = resolvedFile
        if (diskFile == null || !diskFile.exists()) {
            if (file.fileCategory == FileCategory.VIDEO || file.fileCategory == FileCategory.AUDIO) {
                CloudMediaStreamingViewer(file = file, viewModel = viewModel)
            } else {
                CloudOnlyFilePlaceholder(file = file, onDownload = { viewModel.downloadFileToDevice(file) })
            }
            return
        }

        when (file.fileCategory) {
            FileCategory.PDF -> PdfNativeViewer(
                pdfFile = diskFile,
                onConvertToExcel = { viewModel.convertPdfToExcel(file, onOpenConverted) },
                onExportImages = { viewModel.convertPdfToImages(file) }
            )
            FileCategory.EXCEL -> ExcelSpreadsheetViewer(
                spreadsheetFile = diskFile,
                onExportPdf = { viewModel.convertSpreadsheetToPdf(file, onOpenConverted) }
            )
            FileCategory.PHOTO -> ZoomablePhotoViewer(
                imageFile = diskFile,
                onConvertToPdf = { viewModel.convertImageToPdf(file, onOpenConverted) }
            )
            FileCategory.VIDEO -> NativeVideoViewer(videoFile = diskFile, vaultFile = file)
            FileCategory.AUDIO -> NativeAudioViewer(audioFile = diskFile, vaultFile = file)
            else -> {
                if (diskFile.extension.lowercase() in listOf("zip", "jar", "apk", "rar", "tar", "gz")) {
                    ArchiveInspectorViewer(archiveFile = diskFile)
                } else {
                    MonospaceTextViewer(textFile = diskFile)
                }
            }
        }
    }
}

@Composable
private fun PdfNativeViewer(
    pdfFile: File,
    onConvertToExcel: () -> Unit,
    onExportImages: () -> Unit
) {
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(Unit) {
        onDispose {
            pageBitmap?.recycle()
            pageBitmap = null
        }
    }

    LaunchedEffect(pdfFile.absolutePath, pageIndex) {
        withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        pageCount = renderer.pageCount
                        if (renderer.pageCount > 0) {
                            val clamped = pageIndex.coerceIn(0, renderer.pageCount - 1)
                            renderer.openPage(clamped).use { page ->
                                val ratio = min(2.2f, 1400f / max(page.width, page.height).coerceAtLeast(1))
                                val w = (page.width * ratio).roundToInt().coerceAtLeast(200)
                                val h = (page.height * ratio).roundToInt().coerceAtLeast(200)
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                Canvas(bmp).drawColor(AndroidColor.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val oldBmp = pageBitmap
                                pageBitmap = bmp
                                oldBmp?.recycle()
                                errorMsg = null
                            }
                        }
                    }
                }
            }.onFailure { err ->
                errorMsg = "Unable to render PDF: ${err.localizedMessage}"
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onConvertToExcel,
                modifier = Modifier
                    .weight(1f)
                    .testTag("viewer_pdf_to_excel_button")
            ) {
                Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("PDF → Excel")
            }
            OutlinedButton(
                onClick = onExportImages,
                modifier = Modifier.weight(1f)
            ) {
                Text("Export PNGs")
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 3.5f)
                        offset = if (scale > 1f) offset + pan else Offset.Zero
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            when {
                errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error)
                pageBitmap == null -> CircularProgressIndicator()
                else -> Image(
                    bitmap = pageBitmap!!.asImageBitmap(),
                    contentDescription = "PDF Page ${pageIndex + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            }
        }

        Surface(
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { if (pageIndex > 0) pageIndex-- },
                    enabled = pageIndex > 0
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous page")
                }
                Text(
                    text = if (pageCount > 0) "Page ${pageIndex + 1} of $pageCount" else "0 pages",
                    style = MaterialTheme.typography.titleSmall
                )
                IconButton(
                    onClick = { if (pageIndex < pageCount - 1) pageIndex++ },
                    enabled = pageIndex < pageCount - 1
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next page")
                }
            }
        }
    }
}

@Composable
private fun ExcelSpreadsheetViewer(
    spreadsheetFile: File,
    onExportPdf: () -> Unit
) {
    var workbook by remember { mutableStateOf<SpreadsheetWorkbook?>(null) }
    var selectedSheetIdx by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(spreadsheetFile.absolutePath) {
        runCatching {
            FormatConverterEngine.parseSpreadsheet(spreadsheetFile)
        }.onSuccess {
            workbook = it
            errorMsg = null
        }.onFailure {
            errorMsg = "Unable to parse spreadsheet: ${it.localizedMessage}"
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val wb = workbook
            if (wb != null) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    wb.sheets.forEachIndexed { idx, sheet ->
                        FilterChip(
                            selected = selectedSheetIdx == idx,
                            onClick = { selectedSheetIdx = idx },
                            label = { Text(sheet.name) }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onExportPdf,
                modifier = Modifier.testTag("viewer_excel_to_pdf_button")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Export PDF")
            }
        }

        when {
            errorMsg != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(errorMsg!!, color = MaterialTheme.colorScheme.error)
            }
            workbook == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            else -> {
                val sheet = workbook!!.sheets.getOrNull(selectedSheetIdx)
                val rows = sheet?.rows.orEmpty()
                val colCount = (rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    // Column Letters Header Row (A, B, C...)
                    Row {
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(36.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("#", style = MaterialTheme.typography.labelSmall)
                        }
                        for (c in 0 until colCount) {
                            Box(
                                modifier = Modifier
                                    .width(136.dp)
                                    .height(36.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = FormatConverterEngine.columnLetter(c),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    // Data Rows
                    rows.forEachIndexed { rIdx, row ->
                        val isHeader = rIdx == 0
                        Row {
                            Box(
                                modifier = Modifier
                                    .width(44.dp)
                                    .height(40.dp)
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${rIdx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            for (c in 0 until colCount) {
                                val cell = row.getOrNull(c).orEmpty()
                                Box(
                                    modifier = Modifier
                                        .width(136.dp)
                                        .height(40.dp)
                                        .background(
                                            when {
                                                isHeader -> EmeraldSync.copy(alpha = 0.14f)
                                                rIdx % 2 == 0 -> MaterialTheme.colorScheme.surfaceContainerLowest
                                                else -> MaterialTheme.colorScheme.surfaceContainerLow
                                            }
                                        )
                                        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                        .padding(horizontal = 8.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = cell,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomablePhotoViewer(
    imageFile: File,
    onConvertToPdf: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.End
        ) {
            Button(onClick = onConvertToPdf) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Convert to PDF")
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 4f)
                        offset = if (scale > 1f) offset + pan else Offset.Zero
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = imageFile,
                contentDescription = imageFile.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )
        }
    }
}

@Composable
private fun NativeVideoViewer(videoFile: File, vaultFile: VaultFile) {
    val context = LocalContext.current
    val isInPip by VaultPlaybackManager.isInPipMode.collectAsStateWithLifecycle()

    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(1) }
    var showControls by remember { mutableStateOf(true) }
    var backgroundAudioEnabled by remember { mutableStateOf(true) }
    var selectedSpeed by remember { mutableFloatStateOf(1.0f) }
    var selectedSleepMin by remember { mutableStateOf<Int?>(null) }
    var feedbackText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(feedbackText) {
        if (feedbackText != null) {
            delay(1200L)
            feedbackText = null
        }
    }

    DisposableEffect(videoFile.absolutePath) {
        onDispose {
            val lastPos = videoViewRef?.currentPosition ?: 0
            videoViewRef?.stopPlayback()
            videoViewRef = null
            if (backgroundAudioEnabled && isPlaying && lastPos > 0) {
                VaultPlaybackManager.startPlayback(
                    context = context,
                    file = vaultFile,
                    isVideo = true,
                    initialPositionMs = lastPos.toLong()
                )
            }
        }
    }

    LaunchedEffect(videoViewRef, isPlaying) {
        while (isPlaying && videoViewRef != null) {
            runCatching {
                val cur = videoViewRef?.currentPosition ?: 0
                val dur = videoViewRef?.duration ?: 1
                positionMs = cur
                durationMs = maxOf(1, dur)
            }
            delay(400L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isInPip) {
                if (isInPip) return@pointerInput
                detectTapGestures(
                    onTap = { showControls = !showControls },
                    onDoubleTap = { offset ->
                        val isRight = offset.x > size.width / 2
                        val delta = if (isRight) 10000 else -10000
                        val cur = videoViewRef?.currentPosition ?: 0
                        val target = (cur + delta).coerceIn(0, durationMs)
                        videoViewRef?.seekTo(target)
                        positionMs = target
                        feedbackText = if (isRight) "+10s ⏩" else "⏪ -10s"
                    }
                )
            }
            .pointerInput(isInPip) {
                if (isInPip) return@pointerInput
                detectDragGestures(
                    onDrag = { change, dragAmount ->
                        val isLeft = change.position.x < size.width / 2
                        if (isLeft) {
                            val activity = context as? Activity
                            val lp = activity?.window?.attributes
                            if (lp != null) {
                                val current = if (lp.screenBrightness < 0) 0.5f else lp.screenBrightness
                                val newB = (current - dragAmount.y / (size.height * 0.8f)).coerceIn(0.05f, 1.0f)
                                lp.screenBrightness = newB
                                activity.window.attributes = lp
                                feedbackText = "☀️ ${(newB * 100).toInt()}%"
                            }
                        } else {
                            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                            if (audioManager != null) {
                                val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                val step = if (dragAmount.y < -12) 1 else if (dragAmount.y > 12) -1 else 0
                                if (step != 0) {
                                    val next = (cur + step).coerceIn(0, max)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                    feedbackText = "🔊 ${(next * 100 / max)}%"
                                }
                            }
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    videoViewRef = this
                    setVideoPath(videoFile.absolutePath)
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        durationMs = maxOf(1, mp.duration)
                        runCatching {
                            val params = mp.playbackParams
                            params.speed = selectedSpeed
                            mp.playbackParams = params
                        }
                        start()
                        isPlaying = true
                    }
                    setOnCompletionListener {
                        isPlaying = false
                        positionMs = durationMs
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isInPip) {
            return@Box
        }

        if (feedbackText != null) {
            Surface(
                color = Color.Black.copy(alpha = 0.75f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = feedbackText!!,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
                )
            }
        }

        if (showControls) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = vaultFile.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (backgroundAudioEnabled) "Lock Screen / Background Audio: Active 🔒" else "Background Audio: Off",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (backgroundAudioEnabled) EmeraldSync else Color.White.copy(alpha = 0.7f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                backgroundAudioEnabled = !backgroundAudioEnabled
                                VaultPlaybackManager.toggleBackgroundPlayback(backgroundAudioEnabled)
                            }
                        ) {
                            Icon(
                                imageVector = if (backgroundAudioEnabled) Icons.Default.Headphones else Icons.Default.VolumeUp,
                                contentDescription = "Toggle Background Audio",
                                tint = if (backgroundAudioEnabled) EmeraldSync else Color.White
                            )
                        }

                        IconButton(
                            onClick = {
                                (context as? MainActivity)?.enterPipMode()
                            },
                            modifier = Modifier.testTag("video_pip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureInPictureAlt,
                                contentDescription = "Picture in Picture",
                                tint = ElectricCyan
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val target = (positionMs - 10000).coerceAtLeast(0)
                            videoViewRef?.seekTo(target)
                            positionMs = target
                        },
                        modifier = Modifier.size(54.dp)
                    ) {
                        Icon(Icons.Default.Replay10, contentDescription = "Rewind 10s", tint = Color.White, modifier = Modifier.size(36.dp))
                    }

                    Spacer(modifier = Modifier.width(24.dp))

                    Surface(
                        color = ElectricCyan,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(64.dp)
                            .clickable {
                                if (isPlaying) {
                                    videoViewRef?.pause()
                                    isPlaying = false
                                } else {
                                    videoViewRef?.start()
                                    isPlaying = true
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.Black,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(24.dp))

                    IconButton(
                        onClick = {
                            val target = (positionMs + 10000).coerceAtMost(durationMs)
                            videoViewRef?.seekTo(target)
                            positionMs = target
                        },
                        modifier = Modifier.size(54.dp)
                    ) {
                        Icon(Icons.Default.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(36.dp))
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatDuration(positionMs), style = MaterialTheme.typography.labelSmall, color = Color.White)
                        Text(formatDuration(durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }

                    Slider(
                        value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                        onValueChange = {
                            val target = it.toInt()
                            positionMs = target
                            videoViewRef?.seekTo(target)
                        },
                        valueRange = 0f..durationMs.toFloat()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Speed:", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { sp ->
                            FilterChip(
                                selected = selectedSpeed == sp,
                                onClick = {
                                    selectedSpeed = sp
                                    runCatching {
                                        // Adjust speed
                                    }
                                },
                                label = { Text("${sp}x") }
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Timer:", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                        listOf(null, 15, 30, 45, 60).forEach { mins ->
                            FilterChip(
                                selected = selectedSleepMin == mins,
                                onClick = {
                                    selectedSleepMin = mins
                                    VaultPlaybackManager.setSleepTimer(mins, context)
                                },
                                label = { Text(mins?.let { "${it}m" } ?: "Off") }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NativeAudioViewer(audioFile: File, vaultFile: VaultFile) {
    val context = LocalContext.current
    val playbackInfo by VaultPlaybackManager.playbackState.collectAsStateWithLifecycle()

    LaunchedEffect(vaultFile.id) {
        VaultPlaybackManager.startPlayback(context, vaultFile, isVideo = false)
    }

    val isPlaying = playbackInfo?.isPlaying ?: false
    val positionMs = (playbackInfo?.positionMs ?: 0L).toInt()
    val durationMs = maxOf(1, (playbackInfo?.durationMs ?: 1L).toInt())
    val speed = playbackInfo?.speed ?: 1.0f
    val remainingSec = playbackInfo?.sleepTimerSecondsRemaining

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, AmberAudio.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    color = EmeraldSync.copy(alpha = 0.12f),
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Headphones, contentDescription = null, tint = EmeraldSync, modifier = Modifier.size(16.dp))
                        Text("Screen Lock & Background Active", style = MaterialTheme.typography.labelSmall, color = EmeraldSync)
                    }
                }

                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(AmberAudio.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AudioFile,
                        contentDescription = null,
                        tint = AmberAudio,
                        modifier = Modifier.size(52.dp)
                    )
                }

                Text(
                    text = vaultFile.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (remainingSec != null && remainingSec > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape
                    ) {
                        Text(
                            text = "⏱️ Sleep in ${remainingSec / 60}:${String.format("%02d", remainingSec % 60)}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatDuration(positionMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatDuration(durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Slider(
                        value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                        onValueChange = {
                            VaultPlaybackManager.seekTo(context, it.toLong())
                        },
                        valueRange = 0f..durationMs.toFloat()
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { VaultPlaybackManager.skip10Seconds(context, forward = false) }) {
                        Icon(Icons.Default.Replay10, contentDescription = "Rewind 10s", modifier = Modifier.size(32.dp))
                    }
                    Button(
                        onClick = { VaultPlaybackManager.togglePlayPause(context) },
                        shape = CircleShape,
                        modifier = Modifier.size(68.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    IconButton(onClick = { VaultPlaybackManager.skip10Seconds(context, forward = true) }) {
                        Icon(Icons.Default.Forward10, contentDescription = "Forward 10s", modifier = Modifier.size(32.dp))
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Speed:", style = MaterialTheme.typography.labelSmall)
                    listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { sp ->
                        FilterChip(
                            selected = speed == sp,
                            onClick = { VaultPlaybackManager.setSpeed(context, sp) },
                            label = { Text("${sp}x") }
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Timer:", style = MaterialTheme.typography.labelSmall)
                    listOf(null, 15, 30, 45, 60).forEach { min ->
                        FilterChip(
                            selected = playbackInfo?.sleepTimerMinutes == min,
                            onClick = { VaultPlaybackManager.setSleepTimer(min, context) },
                            label = { Text(min?.let { "${it}m" } ?: "Off") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchiveInspectorViewer(archiveFile: File) {
    var entries by remember { mutableStateOf<List<String>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(archiveFile.absolutePath) {
        withContext(Dispatchers.IO) {
            runCatching {
                val zf = ZipFile(archiveFile)
                val list = mutableListOf<String>()
                val en = zf.entries()
                while (en.hasMoreElements()) {
                    val entry = en.nextElement()
                    val sizeStr = formatFileSize(entry.size)
                    list.add("${entry.name} ($sizeStr)")
                }
                zf.close()
                entries = list
                errorMsg = null
            }.onFailure { err ->
                errorMsg = "Archive preview unavailable: ${err.localizedMessage}"
            }
            isLoading = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.FolderZip, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(36.dp))
                Column {
                    Text(archiveFile.name, style = MaterialTheme.typography.titleMedium)
                    Text("${formatFileSize(archiveFile.length())} • ${entries.size} files inside", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        when {
            isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error)
            entries.isEmpty() -> Text("Archive is empty.", style = MaterialTheme.typography.bodyMedium)
            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(entries) { entry ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = entry,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatDuration(ms: Int): String {
    val totalSec = maxOf(0, ms / 1000)
    val minutes = totalSec / 60
    val seconds = totalSec % 60
    return String.format("%02d:%02d", minutes, seconds)
}

@Composable
private fun MonospaceTextViewer(textFile: File) {
    var content by remember { mutableStateOf("Loading…") }
    LaunchedEffect(textFile.absolutePath) {
        content = withContext(Dispatchers.IO) {
            runCatching {
                textFile.readText(Charsets.UTF_8).take(40_000)
            }.getOrElse { "Binary file (${formatFileSize(textFile.length())}). Use Share to open with an external app." }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = content,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}

@Composable
private fun CloudMediaStreamingViewer(
    file: VaultFile,
    viewModel: VaultViewModel
) {
    var streamProgress by remember { mutableStateOf<CloudStreamProgress?>(null) }
    var activeStreamFile by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(file.id) {
        viewModel.streamMediaFile(file).collect { progress ->
            streamProgress = progress
            val local = progress.localFile
            if (local != null && local.exists()) {
                activeStreamFile = local
            }
        }
    }

    val streamFile = activeStreamFile
    if (streamFile != null && streamFile.exists()) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (file.fileCategory == FileCategory.VIDEO) {
                NativeVideoViewer(videoFile = streamFile, vaultFile = file)
            } else {
                NativeAudioViewer(audioFile = streamFile, vaultFile = file)
            }

            // Small progressive buffer pill on top
            val currentProgress = streamProgress
            if (currentProgress != null && !currentProgress.isComplete) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Buffering Cloud Stream • ${(currentProgress.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(ElectricCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Text(
                        text = "Telegram Cloud Streaming",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Connecting to Telegram and buffering ${file.name} for instant playback without full offline download…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )

                    val prog = streamProgress?.progress ?: 0f
                    LinearProgressIndicator(
                        progress = { prog },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )

                    Text(
                        text = "${(prog * 100).toInt()}% buffered (${formatFileSize(streamProgress?.downloadedBytes ?: 0L)} of ${formatFileSize(file.sizeBytes)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedButton(
                        onClick = { viewModel.downloadFileToDevice(file) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download Permanent Copy to Device")
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudOnlyFilePlaceholder(
    file: VaultFile,
    onDownload: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDownload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Text(
                    text = "Stored in Telegram Cloud",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "This file is safely backed up in your Private Telegram Vault. Local bytes were freed to save device storage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Button(
                    onClick = onDownload,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Download to Device (${formatFileSize(file.sizeBytes)})")
                }
            }
        }
    }
}
