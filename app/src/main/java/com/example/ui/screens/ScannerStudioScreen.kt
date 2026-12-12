package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import java.util.concurrent.Executors
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.BrandingWatermark
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Refresh
import androidx.camera.core.Camera
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import java.util.Collections
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.ScanFilterMode
import com.example.data.model.VaultFile
import com.example.ui.components.TelegramDocumentSyncCard
import com.example.domain.DocumentPaperSize
import com.example.domain.DocumentProcessor
import com.example.domain.DocumentQuad
import com.example.domain.DocumentTextAnalysis
import com.example.domain.DocumentOrientationResult
import com.example.domain.DocumentClassifierModule
import com.example.domain.DocumentClassificationResult
import com.example.domain.HighlightStroke
import com.example.domain.NormalizedPoint
import com.example.domain.PdfQuality
import com.example.domain.WhiteoutStroke
import com.example.ui.components.SuggestedTagsCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSync
import com.example.viewmodel.VaultViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class StudioScanMode(val label: String, val subtitle: String) {
    DOCUMENT("Document", "A4 Multi-page"),
    BOOK_SPLIT("Book (2-Page)", "Dual Left/Right Split"),
    ID_CARD("ID Card / NID", "2-Side Stitch on A4"),
    RECEIPT("Receipt / Bill", "High-contrast B&W")
}

@Composable
fun ScannerStudioScreen(
    viewModel: VaultViewModel,
    onSavedAndOpen: (VaultFile) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var studioMode by remember { mutableStateOf(StudioScanMode.DOCUMENT) }
    var idCardFrontSide by remember { mutableStateOf<Bitmap?>(null) }
    var idCardBackSide by remember { mutableStateOf<Bitmap?>(null) }
    var idCardStep by remember { mutableIntStateOf(1) } // 1: Front, 2: Back, 3: Completed Stitched
    var showSignatureDialog by remember { mutableStateOf(false) }
    var showHighlighterDialog by remember { mutableStateOf(false) }
    var showWhiteoutDialog by remember { mutableStateOf(false) }
    var showBookSplitDialog by remember { mutableStateOf(false) }
    var bookLeftPage by remember { mutableStateOf<Bitmap?>(null) }
    var bookRightPage by remember { mutableStateOf<Bitmap?>(null) }
    var showOcrDialog by remember { mutableStateOf(false) }
    var ocrAnalysis by remember { mutableStateOf<DocumentTextAnalysis?>(null) }
    var pdfQuality by remember { mutableStateOf(PdfQuality.STANDARD) }
    var paperSize by remember { mutableStateOf(DocumentPaperSize.A4) }
    var lockWithPassword by remember { mutableStateOf(false) }
    var passwordLockInput by remember { mutableStateOf("") }
    var includePageNumbers by remember { mutableStateOf(true) }
    var customFooterNote by remember { mutableStateOf("TeleVault Document Archive") }
    var showGridManagerDialog by remember { mutableStateOf(false) }
    var showLongImageDialog by remember { mutableStateOf(false) }
    var includeLongImageHeader by remember { mutableStateOf(true) }
    var multiPageMode by remember { mutableStateOf(true) }
    var showMultiPageMergeDialog by remember { mutableStateOf(false) }
    var previewingQueuePageIndex by remember { mutableIntStateOf(-1) }

    // Hands-Free Auto-Capture states
    var autoShutterEnabled by remember { mutableStateOf(false) }
    var autoShutterCountdown by remember { mutableIntStateOf(0) }
    var continuousBatchMode by remember { mutableStateOf(false) }
    var showShutterFlash by remember { mutableStateOf(false) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraActive by remember { mutableStateOf(false) }
    var activeCamera by remember { mutableStateOf<Camera?>(null) }
    var hasTorch by remember { mutableStateOf(false) }
    var isTorchOn by remember { mutableStateOf(false) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var liveDetectedQuad by remember { mutableStateOf<DocumentQuad?>(null) }
    var isLiveDocDetected by remember { mutableStateOf(false) }
    var liveSteadyCount by remember { mutableIntStateOf(0) }

    var rawBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var quad by remember { mutableStateOf(DocumentQuad()) }
    var croppedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var filteredBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedFilter by remember { mutableStateOf(ScanFilterMode.MAGIC_COLOR) }
    var brightnessAdjust by remember { mutableIntStateOf(0) }
    var contrastAdjust by remember { mutableFloatStateOf(1.0f) }
    var showAdjustSliders by remember { mutableStateOf(false) }
    var autoCamScannerMode by remember { mutableStateOf(true) }
    var manualCornerAdjustment by remember { mutableStateOf(true) }
    var autoUprightRotation by remember { mutableStateOf(true) }
    var selectedCornerIndex by remember { mutableIntStateOf(0) }
    var watermarkText by remember { mutableStateOf("") }
    var isProcessing by remember { mutableStateOf(false) }
    var documentTitle by remember { mutableStateOf("Scan_${System.currentTimeMillis() % 10000}") }
    val scannedPages = remember { mutableStateListOf<Bitmap>() }
    var activeDocumentTags by remember { mutableStateOf(setOf<String>()) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) cameraActive = true
    }

    suspend fun processNewBitmap(bmp: Bitmap) {
        rawBitmap = bmp
        brightnessAdjust = 0
        contrastAdjust = 1.0f
        val detected = DocumentProcessor.detectDocumentQuad(bmp)
        quad = detected
        val defaultFilter = when (studioMode) {
            StudioScanMode.DOCUMENT, StudioScanMode.BOOK_SPLIT -> ScanFilterMode.MAGIC_COLOR
            StudioScanMode.ID_CARD -> ScanFilterMode.MAGIC_VIVID
            StudioScanMode.RECEIPT -> ScanFilterMode.THERMAL_RECEIPT
        }
        selectedFilter = defaultFilter

        if (manualCornerAdjustment) {
            // Present the interactive manual adjustment UI before perspective transformation
            cameraActive = false
            croppedBitmap = null
            filteredBitmap = null
            viewModel.showMessage("Tweak document corners or use D-Pad before crop (ম্যাগনিফাইং লুপ দিয়ে কর্নার মেলান)")
        } else {
            val cropped = DocumentProcessor.perspectiveCrop(bmp, detected)
            val (uprightCropped, orientResult) = if (autoUprightRotation) {
                DocumentProcessor.autoRotateToUpright(cropped)
            } else {
                Pair(cropped, DocumentOrientationResult(0, 1f, true, "Upright"))
            }
            val filtered = DocumentProcessor.applyScanFilter(uprightCropped, defaultFilter, 0, 1.0f)

            if (multiPageMode || continuousBatchMode) {
                scannedPages.add(filtered)
                if (!orientResult.isAlreadyUpright) {
                    viewModel.showMessage("Page ${scannedPages.size} auto-rotated ${orientResult.rotationDegrees}° to upright and added to queue!")
                } else {
                    viewModel.showMessage("Page ${scannedPages.size} added to multi-page queue! Ready for next page.")
                }
                showShutterFlash = true
                delay(120)
                showShutterFlash = false
                // Keep cameraActive = true for sequential scanning!
            } else {
                if (autoCamScannerMode) {
                    croppedBitmap = uprightCropped
                    filteredBitmap = filtered
                    if (!orientResult.isAlreadyUpright) {
                        viewModel.showMessage("Auto-rotated ${orientResult.rotationDegrees}° to upright! (স্বয়ংক্রিয় সোজা করা হয়েছে)")
                    }
                } else {
                    croppedBitmap = null
                    filteredBitmap = null
                }
                cameraActive = false
            }
        }
    }

    fun rotateCurrent(degrees: Float) {
        val bmp = croppedBitmap ?: return
        scope.launch {
            isProcessing = true
            val rotated = DocumentProcessor.rotateBitmap(bmp, degrees)
            croppedBitmap = rotated
            filteredBitmap = DocumentProcessor.applyScanFilter(
                source = rotated,
                mode = selectedFilter,
                brightness = brightnessAdjust,
                contrast = contrastAdjust
            )
            isProcessing = false
        }
    }

    fun triggerCapture() {
        if (isProcessing) return
        val capture = imageCapture ?: return
        val outFile = File(context.cacheDir, "cam_scan_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(outFile).build()
        isProcessing = true
        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    scope.launch {
                        val bmp = withContext(Dispatchers.IO) {
                            BitmapFactory.decodeFile(outFile.absolutePath)
                        }
                        if (bmp != null) {
                            processNewBitmap(bmp)
                        }
                        isProcessing = false
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    isProcessing = false
                    viewModel.showMessage("Capture failed: ${exception.message}")
                }
            }
        )
    }

    LaunchedEffect(cameraActive, autoShutterEnabled) {
        if (cameraActive && autoShutterEnabled) {
            while (cameraActive && autoShutterEnabled) {
                autoShutterCountdown = 2
                delay(750)
                autoShutterCountdown = 1
                delay(750)
                autoShutterCountdown = 0
                if (cameraActive && autoShutterEnabled && !isProcessing) {
                    triggerCapture()
                }
                delay(2000)
            }
        } else {
            autoShutterCountdown = 0
        }
    }

    val photoImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessing = true
                val bmp = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val options = BitmapFactory.Options().apply { inSampleSize = 1 }
                        BitmapFactory.decodeStream(stream, null, options)
                    }
                }
                if (bmp != null) {
                    processNewBitmap(bmp)
                }
                isProcessing = false
            }
        }
    }

    LaunchedEffect(croppedBitmap, selectedFilter, brightnessAdjust, contrastAdjust) {
        val base = croppedBitmap ?: return@LaunchedEffect
        isProcessing = true
        filteredBitmap = DocumentProcessor.applyScanFilter(
            source = base,
            mode = selectedFilter,
            brightness = brightnessAdjust,
            contrast = contrastAdjust
        )
        isProcessing = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("scanner_studio_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(stringResource(R.string.scanner_title), style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Auto-crop perspective deskew & illumination shadow clearing",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (scannedPages.isNotEmpty()) {
                Surface(
                    color = EmeraldSync.copy(alpha = 0.16f),
                    shape = CircleShape
                ) {
                    Text(
                        text = "${scannedPages.size} page(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldSync,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Studio Scan Mode Selector (Document, ID Card, Receipt)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StudioScanMode.entries.forEach { mode ->
                    val isSelected = studioMode == mode
                    Surface(
                        color = if (isSelected) EmeraldSync else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                studioMode = mode
                                when (mode) {
                                    StudioScanMode.DOCUMENT, StudioScanMode.BOOK_SPLIT -> selectedFilter = ScanFilterMode.MAGIC_COLOR
                                    StudioScanMode.ID_CARD -> selectedFilter = ScanFilterMode.MAGIC_VIVID
                                    StudioScanMode.RECEIPT -> selectedFilter = ScanFilterMode.THERMAL_RECEIPT
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = mode.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // ID Card Progress Tracker Pill
        if (studioMode == StudioScanMode.ID_CARD) {
            Surface(
                color = ElectricCyan.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Badge, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when (idCardStep) {
                                1 -> "Step 1: Scan Front Side (সামনের অংশ)"
                                2 -> "Step 2: Scan Back Side (পেছনের অংশ)"
                                else -> "Step 3: Stitched on A4 (প্রিন্ট রেডি)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = ElectricCyan
                        )
                    }
                    if (idCardStep == 3 || idCardFrontSide != null) {
                        TextButton(
                            onClick = {
                                idCardFrontSide = null
                                idCardBackSide = null
                                idCardStep = 1
                                rawBitmap = null
                                croppedBitmap = null
                                filteredBitmap = null
                            }
                        ) {
                            Text("Start New Card", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        when {
            // Mode 1: Live CameraX Scanner
            cameraActive && hasCameraPermission -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.Black)
                ) {
                    val infiniteTransition = rememberInfiniteTransition(label = "laser_beam")
                    val laserProgress by infiniteTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(2200, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "laser_progress"
                    )

                    AndroidView(
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            val providerFuture = ProcessCameraProvider.getInstance(ctx)
                            providerFuture.addListener({
                                runCatching {
                                    val provider = providerFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val capture = ImageCapture.Builder()
                                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                        .build()
                                    imageCapture = capture

                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()

                                    var lastAnalysisTimestamp = 0L
                                    val analysisExecutor = Executors.newSingleThreadExecutor()

                                    analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                        val currentMs = System.currentTimeMillis()
                                        if (currentMs - lastAnalysisTimestamp < 200L) {
                                            imageProxy.close()
                                            return@setAnalyzer
                                        }
                                        lastAnalysisTimestamp = currentMs

                                        try {
                                            val bmp = imageProxy.toBitmap()
                                            if (bmp != null) {
                                                scope.launch(Dispatchers.Default) {
                                                    val detected = DocumentProcessor.detectDocumentQuad(bmp)
                                                    val area = detected.computeArea()
                                                    val isRealDoc = area in 0.14f..0.94f
                                                    withContext(Dispatchers.Main) {
                                                        liveDetectedQuad = if (isRealDoc) detected else null
                                                        isLiveDocDetected = isRealDoc
                                                        if (isRealDoc) {
                                                            liveSteadyCount++
                                                            if (autoShutterEnabled && liveSteadyCount >= 6 && !isProcessing) {
                                                                liveSteadyCount = 0
                                                                triggerCapture()
                                                            }
                                                        } else {
                                                            liveSteadyCount = 0
                                                        }
                                                    }
                                                    bmp.recycle()
                                                }
                                            }
                                        } catch (_: Exception) {
                                        } finally {
                                            imageProxy.close()
                                        }
                                    }

                                    provider.unbindAll()
                                    val cam = provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        capture,
                                        analysis
                                    )
                                    activeCamera = cam
                                    hasTorch = cam.cameraInfo.hasFlashUnit()
                                }.onFailure {
                                    viewModel.showMessage("Camera unavailable on this device. Use Photo Picker import.")
                                    cameraActive = false
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // CamScanner Pro Animated Laser Scanning Guide & Corner Brackets
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val insetX = size.width * 0.08f
                        val insetY = size.height * 0.08f
                        val frameW = size.width - insetX * 2
                        val frameH = size.height - insetY * 2

                        // Live Computer Vision Document Boundary Polygon Overlay
                        val liveQuad = liveDetectedQuad
                        if (liveQuad != null) {
                            val tl = Offset(liveQuad.topLeft.x * size.width, liveQuad.topLeft.y * size.height)
                            val tr = Offset(liveQuad.topRight.x * size.width, liveQuad.topRight.y * size.height)
                            val br = Offset(liveQuad.bottomRight.x * size.width, liveQuad.bottomRight.y * size.height)
                            val bl = Offset(liveQuad.bottomLeft.x * size.width, liveQuad.bottomLeft.y * size.height)

                            val livePath = Path().apply {
                                moveTo(tl.x, tl.y)
                                lineTo(tr.x, tr.y)
                                lineTo(br.x, br.y)
                                lineTo(bl.x, bl.y)
                                close()
                            }
                            drawPath(livePath, color = EmeraldSync.copy(alpha = 0.22f))
                            drawPath(livePath, color = EmeraldSync, style = Stroke(width = 4.5f))

                            listOf(tl, tr, br, bl).forEach { pt ->
                                drawCircle(color = EmeraldSync, radius = 18f, center = pt)
                                drawCircle(color = Color.White, radius = 8f, center = pt)
                            }
                        } else {
                            // Outer framing border
                            drawRect(
                                color = ElectricCyan.copy(alpha = 0.55f),
                                topLeft = Offset(insetX, insetY),
                                size = androidx.compose.ui.geometry.Size(frameW, frameH),
                                style = Stroke(width = 2f)
                            )
                        }

                        // 4 CamScanner Corner Brackets
                        val cLen = 28f
                        val cStroke = 5f
                        // Top-Left
                        drawLine(EmeraldSync, Offset(insetX, insetY), Offset(insetX + cLen, insetY), cStroke)
                        drawLine(EmeraldSync, Offset(insetX, insetY), Offset(insetX, insetY + cLen), cStroke)
                        // Top-Right
                        drawLine(EmeraldSync, Offset(insetX + frameW, insetY), Offset(insetX + frameW - cLen, insetY), cStroke)
                        drawLine(EmeraldSync, Offset(insetX + frameW, insetY), Offset(insetX + frameW, insetY + cLen), cStroke)
                        // Bottom-Left
                        drawLine(EmeraldSync, Offset(insetX, insetY + frameH), Offset(insetX + cLen, insetY + frameH), cStroke)
                        drawLine(EmeraldSync, Offset(insetX, insetY + frameH), Offset(insetX, insetY + frameH - cLen), cStroke)
                        // Bottom-Right
                        drawLine(EmeraldSync, Offset(insetX + frameW, insetY + frameH), Offset(insetX + frameW - cLen, insetY + frameH), cStroke)
                        drawLine(EmeraldSync, Offset(insetX + frameW, insetY + frameH), Offset(insetX + frameW, insetY + frameH - cLen), cStroke)

                        // Sweeping Animated Laser Beam
                        val laserY = insetY + frameH * laserProgress
                        // Laser glow wash trail
                        val washTop = (laserY - 32f).coerceAtLeast(insetY)
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    ElectricCyan.copy(alpha = 0.0f),
                                    ElectricCyan.copy(alpha = 0.14f),
                                    EmeraldSync.copy(alpha = 0.28f)
                                ),
                                startY = washTop,
                                endY = laserY
                            ),
                            topLeft = Offset(insetX, washTop),
                            size = androidx.compose.ui.geometry.Size(frameW, (laserY - washTop).coerceAtLeast(1f))
                        )
                        // Radiant Laser Line
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    ElectricCyan,
                                    Color.White,
                                    EmeraldSync,
                                    ElectricCyan,
                                    Color.Transparent
                                ),
                                startX = insetX,
                                endX = insetX + frameW
                            ),
                            start = Offset(insetX, laserY),
                            end = Offset(insetX + frameW, laserY),
                            strokeWidth = 3.5f
                        )
                    }

                    // Flash effect overlay
                    if (showShutterFlash) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White.copy(alpha = 0.88f))
                        )
                    }

                    // Center Hands-Free Countdown Overlay
                    if (autoShutterEnabled && autoShutterCountdown > 0) {
                        Box(
                            modifier = Modifier.align(Alignment.Center),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.80f),
                                shape = CircleShape,
                                border = BorderStroke(3.dp, EmeraldSync)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "$autoShutterCountdown",
                                        style = MaterialTheme.typography.displayMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldSync
                                    )
                                    Text(
                                        text = "Auto-Capture Ready",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    // Top Status & Controls Strip (Torch, Hands-Free Shutter, Batch Mode)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.70f),
                            shape = CircleShape
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(if (isLiveDocDetected) EmeraldSync else if (autoShutterEnabled) EmeraldSync else ElectricCyan, CircleShape)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isLiveDocDetected) "✨ Document Detected" else if (autoShutterEnabled) "Auto-Align Active" else "Laser Scanning",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Auto-Shutter Toggle Chip
                            IconButton(
                                onClick = {
                                    autoShutterEnabled = !autoShutterEnabled
                                    if (autoShutterEnabled) {
                                        viewModel.showMessage("Hands-free auto-shutter ON: Hold steady to snap.")
                                    }
                                },
                                modifier = Modifier
                                    .size(38.dp)
                                    .background(if (autoShutterEnabled) EmeraldSync else Color.Black.copy(alpha = 0.65f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Timer,
                                    contentDescription = "Hands-free Auto Shutter (অটো শাটার)",
                                    tint = if (autoShutterEnabled) Color.Black else Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            // Continuous Batch Mode Toggle Chip
                            IconButton(
                                onClick = {
                                    continuousBatchMode = !continuousBatchMode
                                    if (continuousBatchMode) {
                                        viewModel.showMessage("Continuous batch mode ON: Keeps camera active for multi-page book scan.")
                                    }
                                },
                                modifier = Modifier
                                    .size(38.dp)
                                    .background(if (continuousBatchMode) ElectricCyan else Color.Black.copy(alpha = 0.65f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Layers,
                                    contentDescription = "Batch Mode (একটানা স্ক্যান)",
                                    tint = if (continuousBatchMode) Color.Black else Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            // Manual Corner Tweak Mode Toggle Chip
                            IconButton(
                                onClick = {
                                    manualCornerAdjustment = !manualCornerAdjustment
                                    viewModel.showMessage(
                                        if (manualCornerAdjustment) "Manual Corner Adjustment ON: Tweak corners before crop."
                                        else "Instant Auto-Crop ON: Direct perspective deskew."
                                    )
                                },
                                modifier = Modifier
                                    .size(38.dp)
                                    .background(if (manualCornerAdjustment) EmeraldSync else Color.Black.copy(alpha = 0.65f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Crop,
                                    contentDescription = "Manual Corner Adjustment (ম্যানুয়াল কর্নার এডজাস্টমেন্ট)",
                                    tint = if (manualCornerAdjustment) Color.Black else Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            // Auto-Upright Orientation Toggle Chip
                            IconButton(
                                onClick = {
                                    autoUprightRotation = !autoUprightRotation
                                    viewModel.showMessage(
                                        if (autoUprightRotation) "Auto-Upright ON: Rotates pages to upright reading position."
                                        else "Auto-Upright OFF: Retains raw camera angle."
                                    )
                                },
                                modifier = Modifier
                                    .size(38.dp)
                                    .background(if (autoUprightRotation) EmeraldSync else Color.Black.copy(alpha = 0.65f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.RotateRight,
                                    contentDescription = "Auto-Upright Orientation (স্বয়ংক্রিয় পৃষ্ঠা সোজা)",
                                    tint = if (autoUprightRotation) Color.Black else Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            if (hasTorch) {
                                IconButton(
                                    onClick = {
                                        isTorchOn = !isTorchOn
                                        activeCamera?.cameraControl?.enableTorch(isTorchOn)
                                    },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(if (isTorchOn) EmeraldSync else Color.Black.copy(alpha = 0.65f), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = if (isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                        contentDescription = "Toggle Camera Torch",
                                        tint = if (isTorchOn) Color.Black else Color.White,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Live Multi-Page Queue Dock & Camera Shutter Controls
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.85f),
                                        Color.Black.copy(alpha = 0.96f)
                                    )
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Multi-Page Document Queue Carousel
                        if (scannedPages.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .background(EmeraldSync, CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${scannedPages.size} Page(s) Queued • Sequential PDF Scan",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                TextButton(
                                    onClick = { scannedPages.clear() },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Clear Queue",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.70f)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                scannedPages.forEachIndexed { idx, pageBmp ->
                                    Box(
                                        modifier = Modifier
                                            .size(width = 64.dp, height = 86.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(
                                                1.5.dp,
                                                if (idx == scannedPages.size - 1) EmeraldSync else Color.White.copy(alpha = 0.35f),
                                                RoundedCornerShape(10.dp)
                                            )
                                            .background(Color.DarkGray)
                                            .clickable { previewingQueuePageIndex = idx }
                                    ) {
                                        Image(
                                            bitmap = pageBmp.asImageBitmap(),
                                            contentDescription = "Queued Page ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        // Page Number Badge
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.80f),
                                            shape = RoundedCornerShape(topEnd = 6.dp),
                                            modifier = Modifier.align(Alignment.BottomStart)
                                        ) {
                                            Text(
                                                text = "P${idx + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                        // Delete this page
                                        IconButton(
                                            onClick = { scannedPages.removeAt(idx) },
                                            modifier = Modifier
                                                .size(20.dp)
                                                .align(Alignment.TopEnd)
                                                .background(Color.Black.copy(alpha = 0.75f), CircleShape)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove page from queue",
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Bottom Shutter & Multi-Page Merge Controls Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left: Photo Gallery Import into Queue
                            IconButton(
                                onClick = {
                                    photoImportLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .size(46.dp)
                                    .background(Color.White.copy(alpha = 0.16f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = "Add Photo from Gallery to Queue",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            // Center: Shutter Button
                            Button(
                                onClick = { triggerCapture() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldSync,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(30.dp),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("camera_shutter_button")
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (autoShutterEnabled && autoShutterCountdown > 0) "Capturing in ${autoShutterCountdown}s"
                                    else if (scannedPages.isNotEmpty()) "Snap Page ${scannedPages.size + 1}"
                                    else stringResource(R.string.scanner_capture),
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Right: Merge Queue into Single PDF
                            if (scannedPages.isNotEmpty()) {
                                FilledTonalButton(
                                    onClick = { showMultiPageMergeDialog = true },
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = ElectricCyan,
                                        contentColor = Color.Black
                                    ),
                                    shape = RoundedCornerShape(24.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(46.dp)
                                        .testTag("merge_pdf_queue_button")
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Merge (${scannedPages.size})",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { cameraActive = false },
                                    shape = RoundedCornerShape(24.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text("Close", color = Color.White, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // Mode 2: Interactive 4-Corner Manual Adjustment & Deskew Stage
            rawBitmap != null && croppedBitmap == null -> {
                val bmp = rawBitmap!!
                val cropStepLabel = if (studioMode == StudioScanMode.ID_CARD) {
                    if (idCardStep == 1) "🪪 Step 1 of 2: Refine ID Front Corners (সামনের অংশ)"
                    else "🪪 Step 2 of 2: Refine ID Back Corners (পেছনের অংশ)"
                } else if (studioMode == StudioScanMode.BOOK_SPLIT) {
                    "📖 Align Book Page Boundaries (বইয়ের পাতার কর্নার মিলান)"
                } else {
                    "Tweak Document Corners (ম্যানুয়াল কর্নার এডজাস্টমেন্ট)"
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Title & Instructions Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = CircleShape,
                                    color = EmeraldSync.copy(alpha = 0.15f),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Crop,
                                            contentDescription = null,
                                            tint = EmeraldSync,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = cropStepLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Drag 4 corners or edges. Touch activates 2.4x magnifying loupe.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Interactive 4-Corner Canvas with Loupe
                        InteractiveQuadCropBox(
                            bitmap = bmp,
                            quad = quad,
                            onQuadChange = { quad = it },
                            selectedCorner = selectedCornerIndex,
                            onCornerSelected = { selectedCornerIndex = it }
                        )

                        // Corner Selector Chips
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Select Corner to Micro-Nudge (বাছাইকৃত কোণা):",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    0 to "TL (Top-Left)",
                                    1 to "TR (Top-Right)",
                                    2 to "BR (Bottom-Right)",
                                    3 to "BL (Bottom-Left)"
                                ).forEach { (cIdx, label) ->
                                    FilterChip(
                                        selected = selectedCornerIndex == cIdx,
                                        onClick = { selectedCornerIndex = cIdx },
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        // Precision Micro-Nudge D-Pad
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sub-Pixel Nudge (0.5%)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Target: ${when (selectedCornerIndex) { 0 -> "Top-Left (TL)"; 1 -> "Top-Right (TR)"; 2 -> "Bottom-Right (BR)"; else -> "Bottom-Left (BL)" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    IconButton(
                                        onClick = { quad = nudgeCorner(quad, selectedCornerIndex, -0.005f, 0f) },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(8.dp))
                                    ) {
                                        Text("◄", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        IconButton(
                                            onClick = { quad = nudgeCorner(quad, selectedCornerIndex, 0f, -0.005f) },
                                            modifier = Modifier
                                                .size(34.dp)
                                                .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(8.dp))
                                        ) {
                                            Text("▲", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                        IconButton(
                                            onClick = { quad = nudgeCorner(quad, selectedCornerIndex, 0f, 0.005f) },
                                            modifier = Modifier
                                                .size(34.dp)
                                                .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(8.dp))
                                        ) {
                                            Text("▼", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                    IconButton(
                                        onClick = { quad = nudgeCorner(quad, selectedCornerIndex, 0.005f, 0f) },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(8.dp))
                                    ) {
                                        Text("►", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }

                        // Quick Transform Tools
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        isProcessing = true
                                        quad = DocumentProcessor.detectDocumentQuad(bmp)
                                        isProcessing = false
                                        viewModel.showMessage("Re-detected document quad.")
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("auto_detect_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmeraldSync)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Auto-Detect", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    quad = DocumentQuad.fullFrame()
                                    viewModel.showMessage("Corners reset to full frame.")
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("full_frame_button")
                            ) {
                                Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Full Frame", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    quad = insetQuad(quad, 0.02f)
                                    viewModel.showMessage("Corners inset 2% to trim border shadows.")
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Inset 2%", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        isProcessing = true
                                        val orient = DocumentProcessor.detectDocumentOrientation(bmp)
                                        if (!orient.isAlreadyUpright) {
                                            val rotatedBmp = DocumentProcessor.rotateBitmap(bmp, orient.rotationDegrees.toFloat())
                                            rawBitmap = rotatedBmp
                                            var q = quad
                                            val times = (orient.rotationDegrees / 90) % 4
                                            for (i in 0 until times) {
                                                q = rotateQuad90Clockwise(q)
                                            }
                                            quad = q
                                            viewModel.showMessage("Auto-rotated ${orient.rotationDegrees}° to upright! (স্বয়ংক্রিয় সোজা করা হয়েছে)")
                                        } else {
                                            viewModel.showMessage("Document is already in upright position.")
                                        }
                                        isProcessing = false
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("auto_upright_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmeraldSync)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Auto-Upright", style = MaterialTheme.typography.labelSmall)
                            }

                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        isProcessing = true
                                        val rotatedBmp = DocumentProcessor.rotateBitmap(bmp, 90f)
                                        rawBitmap = rotatedBmp
                                        quad = rotateQuad90Clockwise(quad)
                                        isProcessing = false
                                        viewModel.showMessage("Rotated 90° clockwise.")
                                    }
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Rotate 90°", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        // Bottom Actions: Retake vs Apply Deskew & Crop
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    rawBitmap = null
                                    croppedBitmap = null
                                    filteredBitmap = null
                                    cameraActive = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("retake_scan_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retake", style = MaterialTheme.typography.labelMedium)
                            }

                            Button(
                                onClick = {
                                    scope.launch {
                                        isProcessing = true
                                        val cropped = DocumentProcessor.perspectiveCrop(bmp, quad)
                                        val (uprightCropped, orientResult) = if (autoUprightRotation) {
                                            DocumentProcessor.autoRotateToUpright(cropped)
                                        } else {
                                            Pair(cropped, DocumentOrientationResult(0, 1f, true, "Upright"))
                                        }
                                        val defaultFilter = when (studioMode) {
                                            StudioScanMode.DOCUMENT, StudioScanMode.BOOK_SPLIT -> ScanFilterMode.MAGIC_COLOR
                                            StudioScanMode.ID_CARD -> ScanFilterMode.MAGIC_VIVID
                                            StudioScanMode.RECEIPT -> ScanFilterMode.THERMAL_RECEIPT
                                        }
                                        selectedFilter = defaultFilter
                                        val filtered = DocumentProcessor.applyScanFilter(uprightCropped, defaultFilter, brightnessAdjust, contrastAdjust)

                                        if (studioMode == StudioScanMode.ID_CARD) {
                                            if (idCardStep == 1) {
                                                idCardFrontSide = filtered
                                                idCardStep = 2
                                                rawBitmap = null
                                                croppedBitmap = null
                                                filteredBitmap = null
                                                cameraActive = true
                                                viewModel.showMessage("ID Front cropped! Now capture or import Back side.")
                                            } else if (idCardStep == 2) {
                                                val front = idCardFrontSide
                                                if (front != null) {
                                                    val stitched = DocumentProcessor.stitchIdCardFrontAndBack(front, filtered, addGuidelines = true)
                                                    idCardBackSide = filtered
                                                    idCardStep = 3
                                                    croppedBitmap = stitched
                                                    selectedFilter = ScanFilterMode.ORIGINAL
                                                    filteredBitmap = stitched
                                                    documentTitle = "NID_Card_${System.currentTimeMillis() % 10000}"
                                                    viewModel.showMessage("Front & Back stitched cleanly onto single A4 page!")
                                                }
                                            }
                                        } else if (multiPageMode) {
                                            scannedPages.add(filtered)
                                            if (!orientResult.isAlreadyUpright) {
                                                viewModel.showMessage("Page ${scannedPages.size} auto-rotated ${orientResult.rotationDegrees}° to upright and added to queue!")
                                            } else {
                                                viewModel.showMessage("Page ${scannedPages.size} cropped & added to queue! Ready for next page.")
                                            }
                                            rawBitmap = null
                                            croppedBitmap = null
                                            filteredBitmap = null
                                            cameraActive = true
                                        } else {
                                            croppedBitmap = uprightCropped
                                            filteredBitmap = filtered
                                            if (!orientResult.isAlreadyUpright) {
                                                viewModel.showMessage("Auto-rotated ${orientResult.rotationDegrees}° to upright! (স্বয়ংক্রিয় সোজা করা হয়েছে)")
                                            } else {
                                                viewModel.showMessage("Perspective transformation applied! Ready to filter & save.")
                                            }
                                        }
                                        isProcessing = false
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.5f)
                                    .height(48.dp)
                                    .testTag("apply_deskew_crop_button")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Deskew & Crop", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Mode 3: CamScanner Magic Color Studio + Multi-Page PDF
            croppedBitmap != null -> {
                val displayBmp = filteredBitmap ?: croppedBitmap!!

                // Auto-Cropped to Document Boundaries Banner with 1-tap Refine Edges access
                Surface(
                    color = EmeraldSync.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EmeraldSync.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = EmeraldSync,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Auto-cropped to document boundaries",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldSync
                                )
                                Text(
                                    text = "ডকুমেন্টের বাউন্ডারি স্বয়ংক্রিয়ভাবে ডিটেক্ট ও ক্রপ করা হয়েছে",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                croppedBitmap = null
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(32.dp)
                                .testTag("refine_crop_edges_button")
                        ) {
                            Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Refine Edges", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // Top Status & Quick Tools Bar
                Surface(
                    color = EmeraldSync.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, EmeraldSync.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = EmeraldSync, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "CamScanner: ${selectedFilter.label}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldSync
                            )
                        }

                        // Quick Rotation & Adjust Buttons
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { rotateCurrent(-90f) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.RotateLeft,
                                    contentDescription = "Rotate 90 Left",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { rotateCurrent(90f) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.RotateRight,
                                    contentDescription = "Rotate 90 Right",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { showHighlighterDialog = true },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Highlight,
                                    contentDescription = "Fluorescent Highlighter Marker (হাইলাইটার মার্কার)",
                                    tint = Color(0xFFFACC15),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        isProcessing = true
                                        ocrAnalysis = DocumentProcessor.extractDocumentText(displayBmp)
                                        isProcessing = false
                                        showOcrDialog = true
                                    }
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.TextFields,
                                    contentDescription = "OCR Text Extractor (টেক্সট এক্সট্রাক্ট)",
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { showWhiteoutDialog = true },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoFixNormal,
                                    contentDescription = "Smart White-Out Eraser (হোয়াইট-আউট ইরেজার)",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { showSignatureDialog = true },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Draw,
                                    contentDescription = "Sign Document (ডিজিটাল স্বাক্ষর)",
                                    tint = EmeraldSync,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { showAdjustSliders = !showAdjustSliders },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Fine-Tune Sliders",
                                    tint = if (showAdjustSliders) EmeraldSync else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = displayBmp.asImageBitmap(),
                        contentDescription = "Enhanced scanned document",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isProcessing) {
                        CircularProgressIndicator()
                    }
                }

                // Open Book Dual-Page Split Action Banner
                if (studioMode == StudioScanMode.BOOK_SPLIT) {
                    Surface(
                        color = ElectricCyan.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Dual-Page Book Splitter", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Separates binding spine into Left & Right A4 pages", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        isProcessing = true
                                        val (left, right) = DocumentProcessor.splitBookPages(displayBmp)
                                        bookLeftPage = left
                                        bookRightPage = right
                                        showBookSplitDialog = true
                                        isProcessing = false
                                    }
                                }
                            ) {
                                Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Split Book (আলাদা করুন)")
                            }
                        }
                    }
                }

                // Filter Strip
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Filters (ক্যামস্ক্যানার ফিল্টার):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ScanFilterMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedFilter == mode,
                                onClick = { selectedFilter = mode },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("scan_filter_${mode.name.lowercase()}")
                            )
                        }
                    }
                }

                // Interactive Fine-Tuning Sliders Card (Brightness & Contrast)
                AnimatedVisibility(visible = showAdjustSliders) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Fine-Tuning (ব্রাইটনেস ও কনট্রাস্ট)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(
                                    onClick = {
                                        brightnessAdjust = 0
                                        contrastAdjust = 1.0f
                                    }
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reset")
                                }
                            }

                            // Brightness Slider (-50 to +50)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Brightness",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = if (brightnessAdjust > 0) "+$brightnessAdjust" else "$brightnessAdjust",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = brightnessAdjust.toFloat(),
                                onValueChange = { brightnessAdjust = it.roundToInt() },
                                valueRange = -50f..50f,
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Contrast Slider (0.6x to 2.0x)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Contrast",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = "%.2fx".format(contrastAdjust),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = contrastAdjust,
                                onValueChange = { contrastAdjust = it },
                                valueRange = 0.6f..2.0f,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            croppedBitmap = null
                            filteredBitmap = null
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Refine Edges")
                    }

                    if (studioMode == StudioScanMode.ID_CARD && idCardStep == 1) {
                        Button(
                            onClick = {
                                idCardFrontSide = displayBmp
                                idCardStep = 2
                                rawBitmap = null
                                croppedBitmap = null
                                filteredBitmap = null
                                viewModel.showMessage("Front side confirmed! Now capture or import Back side.")
                            },
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("id_card_confirm_front_button")
                        ) {
                            Text("Next: Back Side ➔")
                        }
                    } else if (studioMode == StudioScanMode.ID_CARD && idCardStep == 2) {
                        Button(
                            onClick = {
                                scope.launch {
                                    isProcessing = true
                                    val front = idCardFrontSide
                                    if (front != null) {
                                        val stitched = DocumentProcessor.stitchIdCardFrontAndBack(front, displayBmp, addGuidelines = true)
                                        idCardBackSide = displayBmp
                                        idCardStep = 3
                                        croppedBitmap = stitched
                                        selectedFilter = ScanFilterMode.ORIGINAL
                                        filteredBitmap = stitched
                                        documentTitle = "NID_Card_${System.currentTimeMillis() % 10000}"
                                        viewModel.showMessage("Front & Back stitched cleanly onto single A4 page!")
                                    }
                                    isProcessing = false
                                }
                            },
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("id_card_stitch_button")
                        ) {
                            Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Stitch onto A4")
                        }
                    } else {
                        Button(
                            onClick = {
                                val finalPage = if (watermarkText.isNotBlank()) {
                                    DocumentProcessor.applyWatermark(displayBmp, watermarkText)
                                } else {
                                    displayBmp
                                }
                                scannedPages.add(finalPage)
                                rawBitmap = null
                                croppedBitmap = null
                                filteredBitmap = null
                                if (studioMode == StudioScanMode.ID_CARD) {
                                    idCardStep = 1
                                    idCardFrontSide = null
                                    idCardBackSide = null
                                }
                                viewModel.showMessage("Added page ${scannedPages.size} to PDF tray.")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_scanned_page_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Page (${scannedPages.size + 1})")
                        }
                    }
                }

                // Multi-page tray with Reorder & Delete controls
                if (scannedPages.isNotEmpty()) {
                    ScannedPagesTray(scannedPages = scannedPages)
                }

                OutlinedTextField(
                    value = watermarkText,
                    onValueChange = { watermarkText = it },
                    label = { Text("Watermark / Stamp (e.g. CONFIDENTIAL)") },
                    trailingIcon = {
                        if (watermarkText.isNotBlank()) {
                            IconButton(onClick = { watermarkText = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear watermark")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick Watermark Preset Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("CONFIDENTIAL", "DO NOT COPY", "FOR VERIFICATION", "BANK SUBMISSION", "OFFICIAL COPY").forEach { preset ->
                        AssistChip(
                            onClick = { watermarkText = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = if (watermarkText == preset) EmeraldSync.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        )
                    }
                }

                // PDF Quality & Compression Presets
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PDF Quality & Size (সাইজ অপ্টিমাইজেশন):",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = pdfQuality.approxSizeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldSync
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PdfQuality.entries.forEach { q ->
                            FilterChip(
                                selected = pdfQuality == q,
                                onClick = { pdfQuality = q },
                                label = { Text(q.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Password & Security Lock Switch
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (lockWithPassword) EmeraldSync.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = if (lockWithPassword) EmeraldSync else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Password Security Lock (পাসওয়ার্ড লক)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            Switch(
                                checked = lockWithPassword,
                                onCheckedChange = { lockWithPassword = it }
                            )
                        }
                        if (lockWithPassword) {
                            OutlinedTextField(
                                value = passwordLockInput,
                                onValueChange = { passwordLockInput = it },
                                label = { Text("Security PIN / Password (পিন বা পাসওয়ার্ড)") },
                                placeholder = { Text("e.g. 1234 or SecretKey") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Official Page Numbering & Footer Note
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = EmeraldSync,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "A4 Page Numbering (পৃষ্ঠা নম্বর 1 of N)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            Switch(
                                checked = includePageNumbers,
                                onCheckedChange = { includePageNumbers = it }
                            )
                        }
                        OutlinedTextField(
                            value = customFooterNote,
                            onValueChange = { customFooterNote = it },
                            label = { Text("Footer Branding Note (ফুটার নোট)") },
                            placeholder = { Text("e.g. TeleVault Document Archive") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                OutlinedTextField(
                    value = documentTitle,
                    onValueChange = { documentTitle = it },
                    label = { Text("Document Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Smart Classification & Auto-Tags
                val classificationResult = remember(displayBmp, documentTitle) {
                    DocumentClassifierModule.classifyDocument(
                        bitmap = displayBmp,
                        textMetadata = documentTitle
                    )
                }

                LaunchedEffect(classificationResult.detectedType) {
                    if (activeDocumentTags.isEmpty()) {
                        activeDocumentTags = classificationResult.suggestedTags.toSet()
                    }
                }

                SuggestedTagsCard(
                    classificationResult = classificationResult,
                    selectedTags = activeDocumentTags,
                    onToggleTag = { tag ->
                        activeDocumentTags = if (activeDocumentTags.contains(tag)) {
                            activeDocumentTags - tag
                        } else {
                            activeDocumentTags + tag
                        }
                    },
                    onAddCustomTag = { tag ->
                        activeDocumentTags = activeDocumentTags + tag
                    },
                    onApplySuggestedTitle = { suggested ->
                        documentTitle = suggested
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val stampedCurrent = if (watermarkText.isNotBlank()) {
                                DocumentProcessor.applyWatermark(displayBmp, watermarkText)
                            } else {
                                displayBmp
                            }
                            val pages = scannedPages.toList() + stampedCurrent
                            viewModel.saveScannedDocument(
                                pages = pages,
                                title = documentTitle,
                                asPdf = true,
                                quality = pdfQuality,
                                passwordLock = if (lockWithPassword) passwordLockInput else null,
                                includePageNumbers = includePageNumbers,
                                customFooterNote = customFooterNote.ifBlank { null },
                                tags = activeDocumentTags.toList()
                            ) { saved ->
                                scannedPages.clear()
                                activeDocumentTags = emptySet()
                                rawBitmap = null
                                croppedBitmap = null
                                filteredBitmap = null
                                onSavedAndOpen(saved)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_scan_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.scanner_save_pdf))
                    }
                    OutlinedButton(
                        onClick = {
                            val stampedCurrent = if (watermarkText.isNotBlank()) {
                                DocumentProcessor.applyWatermark(displayBmp, watermarkText)
                            } else {
                                displayBmp
                            }
                            viewModel.saveScannedDocument(
                                pages = listOf(stampedCurrent),
                                title = documentTitle,
                                asPdf = false,
                                tags = activeDocumentTags.toList()
                            ) { saved ->
                                rawBitmap = null
                                croppedBitmap = null
                                filteredBitmap = null
                                activeDocumentTags = emptySet()
                                onSavedAndOpen(saved)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.scanner_save_image))
                    }
                }
            }

            // Mode 0: Scanner Landing Studio
            else -> {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_scanner_art_1795921168568),
                            contentDescription = "Document Scanner Studio",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "CamScanner-Grade Document Engine",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Automatically detects document borders, applies 4-point homography deskew, clears harsh illumination shadows, and compiles multi-page A4 PDFs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, EmeraldSync.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Auto Magic Color (CamScanner)", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Instant edge detection, homography deskew & paper whitening",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = autoCamScannerMode,
                                    onCheckedChange = { autoCamScannerMode = it }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, EmeraldSync.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Manual Corner Tweak (ম্যানুয়াল কর্নার এডজাস্টমেন্ট)", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Tweak 4 document corners with 2.4x loupe & D-pad before perspective transform",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = manualCornerAdjustment,
                                    onCheckedChange = { manualCornerAdjustment = it }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, EmeraldSync.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Auto-Upright Orientation (স্বয়ংক্রিয় পৃষ্ঠা সোজা)", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Detects sideways or upside-down pages and auto-rotates upright before queueing",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = autoUprightRotation,
                                    onCheckedChange = { autoUprightRotation = it }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (hasCameraPermission) cameraActive = true
                                    else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("launch_camera_scanner_button")
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Live Camera")
                            }
                            OutlinedButton(
                                onClick = {
                                    photoImportLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("import_scan_photo_button")
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("From Photo")
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                TelegramDocumentSyncCard(viewModel = viewModel, initialFolderPath = "/Scans")
            }
        }

        // Multi-Page Scan Tray
        if (scannedPages.isNotEmpty() && croppedBitmap == null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Queued Scan Pages (${scannedPages.size})", style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = { scannedPages.clear() }) {
                            Icon(Icons.Default.Delete, contentDescription = "Clear queued pages")
                        }
                    }
                    ScannedPagesTray(scannedPages = scannedPages)
                    OutlinedTextField(
                        value = documentTitle,
                        onValueChange = { documentTitle = it },
                        label = { Text("PDF File Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    val trayClassification = remember(scannedPages.firstOrNull(), documentTitle) {
                        DocumentClassifierModule.classifyDocument(
                            bitmap = scannedPages.firstOrNull(),
                            textMetadata = documentTitle
                        )
                    }

                    SuggestedTagsCard(
                        classificationResult = trayClassification,
                        selectedTags = activeDocumentTags,
                        onToggleTag = { tag ->
                            activeDocumentTags = if (activeDocumentTags.contains(tag)) {
                                activeDocumentTags - tag
                            } else {
                                activeDocumentTags + tag
                            }
                        },
                        onAddCustomTag = { tag ->
                            activeDocumentTags = activeDocumentTags + tag
                        },
                        onApplySuggestedTitle = { suggested ->
                            documentTitle = suggested
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.saveScannedDocument(
                                    pages = scannedPages.toList(),
                                    title = documentTitle,
                                    asPdf = true,
                                    quality = pdfQuality,
                                    passwordLock = if (lockWithPassword) passwordLockInput else null,
                                    includePageNumbers = includePageNumbers,
                                    customFooterNote = customFooterNote.ifBlank { null },
                                    syncWithTelegram = true,
                                    tags = activeDocumentTags.toList()
                                ) { saved ->
                                    scannedPages.clear()
                                    activeDocumentTags = emptySet()
                                    onSavedAndOpen(saved)
                                }
                            },
                            modifier = Modifier.weight(1.3f)
                        ) {
                            Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Compile & Sync (${scannedPages.size})")
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.saveScannedDocument(
                                    pages = scannedPages.toList(),
                                    title = documentTitle,
                                    asPdf = true,
                                    quality = pdfQuality,
                                    passwordLock = if (lockWithPassword) passwordLockInput else null,
                                    includePageNumbers = includePageNumbers,
                                    customFooterNote = customFooterNote.ifBlank { null },
                                    syncWithTelegram = false,
                                    tags = activeDocumentTags.toList()
                                ) { saved ->
                                    scannedPages.clear()
                                    activeDocumentTags = emptySet()
                                    onSavedAndOpen(saved)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save Local")
                        }
                    }
                }
            }
        }
    }

    if (showSignatureDialog) {
        val currentDisplay = filteredBitmap ?: croppedBitmap
        SignaturePadDialog(
            onDismiss = { showSignatureDialog = false },
            onApply = { sigBmp ->
                if (currentDisplay != null) {
                    val stamped = DocumentProcessor.overlaySignature(currentDisplay, sigBmp, 0.78f, 0.88f)
                    croppedBitmap = stamped
                    filteredBitmap = stamped
                    viewModel.showMessage("Digital signature stamped on document!")
                }
            }
        )
    }

    if (showHighlighterDialog) {
        val currentDisplay = filteredBitmap ?: croppedBitmap
        if (currentDisplay != null) {
            HighlighterMarkerDialog(
                sourceBitmap = currentDisplay,
                onDismiss = { showHighlighterDialog = false },
                onApply = { highlighted ->
                    croppedBitmap = highlighted
                    filteredBitmap = highlighted
                    viewModel.showMessage("Fluorescent highlighter applied to page!")
                }
            )
        }
    }

    if (showOcrDialog && ocrAnalysis != null) {
        OcrTextExtractorDialog(
            analysis = ocrAnalysis!!,
            documentTitle = documentTitle,
            viewModel = viewModel,
            onDismiss = { showOcrDialog = false }
        )
    }

    if (showWhiteoutDialog) {
        val currentDisplay = filteredBitmap ?: croppedBitmap
        if (currentDisplay != null) {
            MagicWhiteoutDialog(
                sourceBitmap = currentDisplay,
                onDismiss = { showWhiteoutDialog = false },
                onApply = { corrected ->
                    croppedBitmap = corrected
                    filteredBitmap = corrected
                    viewModel.showMessage("White-out correction applied to document!")
                }
            )
        }
    }

    if (showBookSplitDialog && bookLeftPage != null && bookRightPage != null) {
        BookSplitDialog(
            leftPage = bookLeftPage!!,
            rightPage = bookRightPage!!,
            onDismiss = { showBookSplitDialog = false },
            onAddBoth = {
                scannedPages.add(bookLeftPage!!)
                scannedPages.add(bookRightPage!!)
                rawBitmap = null
                croppedBitmap = null
                filteredBitmap = null
                viewModel.showMessage("Added both Left and Right pages to PDF tray (${scannedPages.size} pages)!")
            }
        )
    }

    if (showMultiPageMergeDialog) {
        MultiPageMergeQueueDialog(
            pages = scannedPages,
            initialTitle = documentTitle,
            initialPaperSize = paperSize,
            initialQuality = pdfQuality,
            initialLockWithPassword = lockWithPassword,
            initialPassword = passwordLockInput,
            initialIncludePageNumbers = includePageNumbers,
            initialCustomFooter = customFooterNote,
            onDismiss = { showMultiPageMergeDialog = false },
            onAddMorePages = {
                showMultiPageMergeDialog = false
                cameraActive = true
            },
            onMergeAndSave = { finalTitle, finalPaperSize, finalQuality, pwd, incNumbers, footer, syncTg, tags ->
                documentTitle = finalTitle
                paperSize = finalPaperSize
                pdfQuality = finalQuality
                lockWithPassword = pwd != null
                if (pwd != null) passwordLockInput = pwd
                includePageNumbers = incNumbers
                if (footer != null) customFooterNote = footer

                viewModel.saveScannedDocument(
                    pages = scannedPages.toList(),
                    title = finalTitle,
                    asPdf = true,
                    quality = finalQuality,
                    paperSize = finalPaperSize,
                    passwordLock = pwd,
                    includePageNumbers = incNumbers,
                    customFooterNote = footer,
                    syncWithTelegram = syncTg,
                    tags = tags
                ) { saved ->
                    scannedPages.clear()
                    activeDocumentTags = emptySet()
                    showMultiPageMergeDialog = false
                    cameraActive = false
                    onSavedAndOpen(saved)
                }
            }
        )
    }

    if (previewingQueuePageIndex in scannedPages.indices) {
        val currentPreviewIndex = previewingQueuePageIndex
        QueuePagePreviewDialog(
            pageBitmap = scannedPages[currentPreviewIndex],
            pageIndex = currentPreviewIndex,
            totalPages = scannedPages.size,
            onDismiss = { previewingQueuePageIndex = -1 },
            onRotate = {
                val rotated = DocumentProcessor.rotateBitmap(scannedPages[currentPreviewIndex], 90f)
                scannedPages[currentPreviewIndex] = rotated
            },
            onDelete = {
                scannedPages.removeAt(currentPreviewIndex)
                previewingQueuePageIndex = -1
            }
        )
    }
}

@Composable
private fun HighlighterMarkerDialog(
    sourceBitmap: Bitmap,
    onDismiss: () -> Unit,
    onApply: (Bitmap) -> Unit
) {
    val strokes = remember { mutableStateListOf<HighlightStroke>() }
    var currentPoints by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
    var selectedColorArgb by remember { mutableIntStateOf(0x66FACC15.toInt()) } // Neon Yellow
    var selectedThicknessDp by remember { mutableFloatStateOf(26f) }

    val colors = listOf(
        0x66FACC15.toInt() to "Neon Yellow",
        0x664ADE80.toInt() to "Neon Green",
        0x6638BDF8.toInt() to "Cyan Sky",
        0x66FB923C.toInt() to "Neon Orange",
        0x66F472B6.toInt() to "Rose Pink"
    )
    val thicknesses = listOf(14f to "Fine", 26f to "Medium", 42f to "Chisel")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Highlight,
                    contentDescription = null,
                    tint = Color(selectedColorArgb or 0xFF000000.toInt()),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("Fluorescent Highlighter (হাইলাইটার)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Multiply blending keeps underlying printed text sharp",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Color strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    colors.forEach { (argb, _) ->
                        val isSelected = selectedColorArgb == argb
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(argb or 0xFF000000.toInt()))
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray,
                                    shape = CircleShape
                                )
                                .clickable { selectedColorArgb = argb }
                        )
                    }
                }

                // Thickness strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    thicknesses.forEach { (dpVal, label) ->
                        FilterChip(
                            selected = selectedThicknessDp == dpVal,
                            onClick = { selectedThicknessDp = dpVal },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Interactive Drawing Canvas on Document
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .pointerInput(selectedColorArgb, selectedThicknessDp) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val nx = (offset.x / size.width).coerceIn(0f, 1f)
                                    val ny = (offset.y / size.height).coerceIn(0f, 1f)
                                    currentPoints = listOf(NormalizedPoint(nx, ny))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                    val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                    currentPoints = currentPoints + NormalizedPoint(nx, ny)
                                },
                                onDragEnd = {
                                    if (currentPoints.size >= 2) {
                                        strokes.add(HighlightStroke(currentPoints, selectedColorArgb, selectedThicknessDp))
                                    }
                                    currentPoints = emptyList()
                                },
                                onDragCancel = {
                                    currentPoints = emptyList()
                                }
                            )
                        }
                ) {
                    // Document image background
                    Image(
                        bitmap = sourceBitmap.asImageBitmap(),
                        contentDescription = "Document to highlight",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Overlay Strokes
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height

                        // Render finished strokes
                        for (stroke in strokes) {
                            if (stroke.points.size < 2) continue
                            val path = Path()
                            val first = stroke.points.first()
                            path.moveTo(first.x * w, first.y * h)
                            for (i in 1 until stroke.points.size) {
                                val pt = stroke.points[i]
                                path.lineTo(pt.x * w, pt.y * h)
                            }
                            drawPath(
                                path = path,
                                color = Color(stroke.colorArgb),
                                style = Stroke(
                                    width = stroke.strokeWidthDp,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        // Render active drawing stroke
                        if (currentPoints.size >= 2) {
                            val activePath = Path()
                            val first = currentPoints.first()
                            activePath.moveTo(first.x * w, first.y * h)
                            for (i in 1 until currentPoints.size) {
                                val pt = currentPoints[i]
                                activePath.lineTo(pt.x * w, pt.y * h)
                            }
                            drawPath(
                                path = activePath,
                                color = Color(selectedColorArgb),
                                style = Stroke(
                                    width = selectedThicknessDp,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }

                // Undo / Clear
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${strokes.size} stroke(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(
                            onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                            enabled = strokes.isNotEmpty()
                        ) {
                            Icon(Icons.Default.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Undo")
                        }
                        TextButton(
                            onClick = { strokes.clear() },
                            enabled = strokes.isNotEmpty()
                        ) {
                            Text("Clear")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = DocumentProcessor.applyHighlightStrokes(sourceBitmap, strokes.toList())
                    onApply(result)
                    onDismiss()
                }
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Apply to Page")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun OcrTextExtractorDialog(
    analysis: DocumentTextAnalysis,
    documentTitle: String,
    viewModel: VaultViewModel,
    onDismiss: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.TextFields, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("OCR Text Extraction (টেক্সট এক্সট্রাক্ট)", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header Stat Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = ElectricCyan.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${analysis.wordCount}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ElectricCyan)
                            Text("Words", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Surface(
                        color = EmeraldSync.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${analysis.lines.size}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = EmeraldSync)
                            Text("Lines", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${analysis.estimatedReadingSeconds}s", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Read Time", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // Document category pill
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Classification:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(analysis.documentCategory, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }

                // Extracted Key Entities
                if (analysis.detectedEntities.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Detected Parameters:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        analysis.detectedEntities.forEach { (k, v) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(k, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(v, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }

                // Full Formatted Extracted Text Area
                Text("Extracted Transcription:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = analysis.rawText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    clipboardManager.setText(AnnotatedString(analysis.rawText))
                    copied = true
                    viewModel.showMessage("Copied extracted text to clipboard! (ক্লিপবোর্ডে কপি করা হয়েছে)")
                }
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (copied) "Copied! (কপি সম্পন্ন)" else "Copy Text (কপি করুন)")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

private fun rotateQuad90Clockwise(q: DocumentQuad): DocumentQuad {
    fun rot(p: NormalizedPoint) = NormalizedPoint(
        (1f - p.y).coerceIn(0f, 1f),
        p.x.coerceIn(0f, 1f)
    )
    return DocumentQuad(
        topLeft = rot(q.bottomLeft),
        topRight = rot(q.topLeft),
        bottomRight = rot(q.topRight),
        bottomLeft = rot(q.bottomRight)
    )
}

private fun insetQuad(q: DocumentQuad, factor: Float = 0.02f): DocumentQuad {
    val cx = (q.topLeft.x + q.topRight.x + q.bottomRight.x + q.bottomLeft.x) / 4f
    val cy = (q.topLeft.y + q.topRight.y + q.bottomRight.y + q.bottomLeft.y) / 4f
    fun pull(p: NormalizedPoint) = NormalizedPoint(
        (p.x + (cx - p.x) * factor).coerceIn(0.01f, 0.99f),
        (p.y + (cy - p.y) * factor).coerceIn(0.01f, 0.99f)
    )
    return DocumentQuad(
        topLeft = pull(q.topLeft),
        topRight = pull(q.topRight),
        bottomRight = pull(q.bottomRight),
        bottomLeft = pull(q.bottomLeft)
    )
}

private fun nudgeCorner(quad: DocumentQuad, cornerIndex: Int, dx: Float, dy: Float): DocumentQuad {
    fun clamp(p: NormalizedPoint) = NormalizedPoint(
        (p.x + dx).coerceIn(0.005f, 0.995f),
        (p.y + dy).coerceIn(0.005f, 0.995f)
    )
    return when (cornerIndex) {
        0 -> quad.copy(topLeft = clamp(quad.topLeft))
        1 -> quad.copy(topRight = clamp(quad.topRight))
        2 -> quad.copy(bottomRight = clamp(quad.bottomRight))
        3 -> quad.copy(bottomLeft = clamp(quad.bottomLeft))
        else -> quad
    }
}

@Composable
private fun InteractiveQuadCropBox(
    bitmap: Bitmap,
    quad: DocumentQuad,
    onQuadChange: (DocumentQuad) -> Unit,
    selectedCorner: Int = -1,
    onCornerSelected: ((Int) -> Unit)? = null
) {
    var activeHandle by remember { mutableIntStateOf(-1) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio((bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)).coerceIn(0.65f, 1.5f))
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black)
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Document to crop",
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize()
        )
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(quad) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val tl = Offset(quad.topLeft.x * size.width, quad.topLeft.y * size.height)
                            val tr = Offset(quad.topRight.x * size.width, quad.topRight.y * size.height)
                            val br = Offset(quad.bottomRight.x * size.width, quad.bottomRight.y * size.height)
                            val bl = Offset(quad.bottomLeft.x * size.width, quad.bottomLeft.y * size.height)

                            val topMid = Offset((tl.x + tr.x) / 2f, (tl.y + tr.y) / 2f)
                            val rightMid = Offset((tr.x + br.x) / 2f, (tr.y + br.y) / 2f)
                            val bottomMid = Offset((br.x + bl.x) / 2f, (br.y + bl.y) / 2f)
                            val leftMid = Offset((bl.x + tl.x) / 2f, (bl.y + tl.y) / 2f)

                            val allHandles = listOf(tl, tr, br, bl, topMid, rightMid, bottomMid, leftMid)
                            var best = -1
                            var bestDist = 110f
                            allHandles.forEachIndexed { idx, p ->
                                val d = hypot(start.x - p.x, start.y - p.y)
                                if (d < bestDist) {
                                    bestDist = d
                                    best = idx
                                }
                            }
                            activeHandle = best
                            if (best in 0..3) {
                                onCornerSelected?.invoke(best)
                            }
                        },
                        onDragEnd = { activeHandle = -1 },
                        onDragCancel = { activeHandle = -1 },
                        onDrag = { change, dragAmount ->
                            if (activeHandle in 0..7) {
                                change.consume()
                                val dx = dragAmount.x / size.width.coerceAtLeast(1)
                                val dy = dragAmount.y / size.height.coerceAtLeast(1)

                                fun clampNorm(p: NormalizedPoint, dX: Float, dY: Float) = NormalizedPoint(
                                    (p.x + dX).coerceIn(0.01f, 0.99f),
                                    (p.y + dY).coerceIn(0.01f, 0.99f)
                                )

                                val updated = when (activeHandle) {
                                    0 -> quad.copy(topLeft = clampNorm(quad.topLeft, dx, dy))
                                    1 -> quad.copy(topRight = clampNorm(quad.topRight, dx, dy))
                                    2 -> quad.copy(bottomRight = clampNorm(quad.bottomRight, dx, dy))
                                    3 -> quad.copy(bottomLeft = clampNorm(quad.bottomLeft, dx, dy))
                                    // Midpoint 4 (Top Edge): Moves TL & TR together in Y
                                    4 -> quad.copy(
                                        topLeft = clampNorm(quad.topLeft, 0f, dy),
                                        topRight = clampNorm(quad.topRight, 0f, dy)
                                    )
                                    // Midpoint 5 (Right Edge): Moves TR & BR together in X
                                    5 -> quad.copy(
                                        topRight = clampNorm(quad.topRight, dx, 0f),
                                        bottomRight = clampNorm(quad.bottomRight, dx, 0f)
                                    )
                                    // Midpoint 6 (Bottom Edge): Moves BL & BR together in Y
                                    6 -> quad.copy(
                                        bottomLeft = clampNorm(quad.bottomLeft, 0f, dy),
                                        bottomRight = clampNorm(quad.bottomRight, 0f, dy)
                                    )
                                    // Midpoint 7 (Left Edge): Moves TL & BL together in X
                                    else -> quad.copy(
                                        topLeft = clampNorm(quad.topLeft, dx, 0f),
                                        bottomLeft = clampNorm(quad.bottomLeft, dx, 0f)
                                    )
                                }
                                onQuadChange(updated)
                            }
                        }
                    )
                }
        ) {
            val tl = Offset(quad.topLeft.x * size.width, quad.topLeft.y * size.height)
            val tr = Offset(quad.topRight.x * size.width, quad.topRight.y * size.height)
            val br = Offset(quad.bottomRight.x * size.width, quad.bottomRight.y * size.height)
            val bl = Offset(quad.bottomLeft.x * size.width, quad.bottomLeft.y * size.height)

            val topMid = Offset((tl.x + tr.x) / 2f, (tl.y + tr.y) / 2f)
            val rightMid = Offset((tr.x + br.x) / 2f, (tr.y + br.y) / 2f)
            val bottomMid = Offset((br.x + bl.x) / 2f, (br.y + bl.y) / 2f)
            val leftMid = Offset((bl.x + tl.x) / 2f, (bl.y + tl.y) / 2f)

            // Dimmed exterior mask using EvenOdd cutout
            val dimMaskPath = Path().apply {
                fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                moveTo(tl.x, tl.y)
                lineTo(tr.x, tr.y)
                lineTo(br.x, br.y)
                lineTo(bl.x, bl.y)
                close()
            }
            drawPath(dimMaskPath, color = Color.Black.copy(alpha = 0.52f))

            // Document inner highlight & boundary lines
            val quadPath = Path().apply {
                moveTo(tl.x, tl.y)
                lineTo(tr.x, tr.y)
                lineTo(br.x, br.y)
                lineTo(bl.x, bl.y)
                close()
            }
            drawPath(quadPath, color = ElectricCyan.copy(alpha = 0.10f))
            drawPath(quadPath, color = ElectricCyan, style = Stroke(width = 4.5f))

            // Boundary edge midpoints
            val midpoints = listOf(topMid, rightMid, bottomMid, leftMid)
            midpoints.forEachIndexed { mIdx, mPt ->
                val handleIdx = mIdx + 4
                drawCircle(
                    color = if (activeHandle == handleIdx) EmeraldSync else ElectricCyan.copy(alpha = 0.85f),
                    radius = 12f,
                    center = mPt
                )
                drawCircle(
                    color = Color.White,
                    radius = 6f,
                    center = mPt
                )
            }

            // Boundary corner handles
            listOf(tl, tr, br, bl).forEachIndexed { idx, pt ->
                val isSelected = (selectedCorner == idx)
                if (isSelected) {
                    drawCircle(
                        color = EmeraldSync,
                        radius = 34f,
                        center = pt,
                        style = Stroke(width = 3.5f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.5f),
                        radius = 40f,
                        center = pt,
                        style = Stroke(width = 1.5f)
                    )
                }
                drawCircle(
                    color = if (activeHandle == idx || isSelected) EmeraldSync else ElectricCyan,
                    radius = 24f,
                    center = pt
                )
                drawCircle(
                    color = Color.White,
                    radius = 10f,
                    center = pt
                )
            }

            // CamScanner 2.4x Magnifying Loupe during corner dragging
            if (activeHandle in 0..3) {
                val activePt = when (activeHandle) {
                    0 -> tl
                    1 -> tr
                    2 -> br
                    else -> bl
                }
                val loupeRadius = 88f
                val loupeCenterX = activePt.x.coerceIn(loupeRadius + 14f, size.width - loupeRadius - 14f)
                val loupeCenterY = if (activePt.y - 150f - loupeRadius > 10f) activePt.y - 150f else activePt.y + 150f
                val loupeCenter = Offset(loupeCenterX, loupeCenterY)

                val loupePath = Path().apply {
                    addOval(
                        Rect(
                            left = loupeCenterX - loupeRadius,
                            top = loupeCenterY - loupeRadius,
                            right = loupeCenterX + loupeRadius,
                            bottom = loupeCenterY + loupeRadius
                        )
                    )
                }

                drawContext.canvas.save()
                drawContext.canvas.clipPath(loupePath)

                val zoom = 2.4f
                val nCanvas = drawContext.canvas.nativeCanvas
                val loupeMatrix = android.graphics.Matrix().apply {
                    postTranslate(-activePt.x, -activePt.y)
                    postScale(zoom, zoom)
                    postTranslate(loupeCenterX, loupeCenterY)
                }
                val bmpScaleX = size.width / bitmap.width.toFloat()
                val bmpScaleY = size.height / bitmap.height.toFloat()
                val fullMatrix = android.graphics.Matrix().apply {
                    postScale(bmpScaleX, bmpScaleY)
                    postConcat(loupeMatrix)
                }
                val loupePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
                nCanvas.drawBitmap(bitmap, fullMatrix, loupePaint)

                // High-visibility crosshairs inside the loupe
                drawLine(
                    color = EmeraldSync,
                    start = Offset(loupeCenterX - 22f, loupeCenterY),
                    end = Offset(loupeCenterX + 22f, loupeCenterY),
                    strokeWidth = 3f
                )
                drawLine(
                    color = EmeraldSync,
                    start = Offset(loupeCenterX, loupeCenterY - 22f),
                    end = Offset(loupeCenterX, loupeCenterY + 22f),
                    strokeWidth = 3f
                )
                drawCircle(color = Color.White, radius = 4f, center = loupeCenter)

                drawContext.canvas.restore()

                // Loupe borders
                drawCircle(color = EmeraldSync, radius = loupeRadius, center = loupeCenter, style = Stroke(width = 4f))
                drawCircle(color = Color.White, radius = loupeRadius + 2f, center = loupeCenter, style = Stroke(width = 2f))
            }
        }
    }
}

@Composable
fun ScannedPagesTray(
    scannedPages: MutableList<Bitmap>,
    modifier: Modifier = Modifier
) {
    if (scannedPages.isEmpty()) return
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PDF Pages (${scannedPages.size}) • Reorder or Delete:",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Use ◀ ▶ arrows to reorder",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            scannedPages.forEachIndexed { idx, pageBmp ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .width(96.dp)
                        .height(130.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            bitmap = pageBmp.asImageBitmap(),
                            contentDescription = "Page ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Top bar: Page Number & Delete
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "P.${idx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Delete Page",
                                tint = Color(0xFFEF5350),
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { scannedPages.removeAt(idx) }
                            )
                        }

                        // Bottom bar: Reorder Left & Right
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(horizontal = 2.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (idx > 0) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Move Left",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { Collections.swap(scannedPages, idx, idx - 1) }
                                )
                            } else {
                                Spacer(modifier = Modifier.size(20.dp))
                            }

                            if (idx < scannedPages.size - 1) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Move Right",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { Collections.swap(scannedPages, idx, idx + 1) }
                                )
                            } else {
                                Spacer(modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SignaturePadDialog(
    onDismiss: () -> Unit,
    onApply: (Bitmap) -> Unit
) {
    val paths = remember { mutableStateListOf<Pair<Path, Color>>() }
    var currentPath by remember { mutableStateOf<Path?>(null) }
    var selectedColor by remember { mutableStateOf(Color(0xFF1E3A8A)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Draw, contentDescription = null, tint = EmeraldSync)
                Spacer(modifier = Modifier.width(8.dp))
                Text("E-Signature (ডিজিটাল স্বাক্ষর)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Sign below with finger/stylus. Your signature will be stamped on the document.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ink Color:", style = MaterialTheme.typography.labelSmall)
                    listOf(
                        Color(0xFF1E3A8A) to "Royal Blue",
                        Color(0xFF111827) to "Executive Black",
                        Color(0xFFDC2626) to "Seal Red"
                    ).forEach { (c, _) ->
                        Surface(
                            shape = CircleShape,
                            color = c,
                            border = if (selectedColor == c) BorderStroke(3.dp, EmeraldSync) else null,
                            modifier = Modifier
                                .size(28.dp)
                                .clickable { selectedColor = c }
                        ) {}
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(selectedColor) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        val p = Path().apply { moveTo(start.x, start.y) }
                                        currentPath = p
                                        paths.add(p to selectedColor)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        currentPath?.lineTo(change.position.x, change.position.y)
                                    },
                                    onDragEnd = { currentPath = null },
                                    onDragCancel = { currentPath = null }
                                )
                            }
                    ) {
                        paths.forEach { (p, col) ->
                            drawPath(p, color = col, style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }

                    if (paths.isEmpty()) {
                        Text(
                            text = "✍ Sign Here...",
                            color = Color.LightGray,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawLine(
                            color = Color(0xFFE0E0E0),
                            start = Offset(24f, size.height - 36f),
                            end = Offset(size.width - 24f, size.height - 36f),
                            strokeWidth = 2f
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { if (paths.isNotEmpty()) paths.removeAt(paths.size - 1) },
                        enabled = paths.isNotEmpty()
                    ) {
                        Icon(Icons.Default.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Undo")
                    }
                    TextButton(
                        onClick = { paths.clear() },
                        enabled = paths.isNotEmpty()
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (paths.isNotEmpty()) {
                        val bmpW = 600
                        val bmpH = 300
                        val sigBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                        val canvas = android.graphics.Canvas(sigBmp)
                        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            strokeWidth = 7f
                            style = android.graphics.Paint.Style.STROKE
                            strokeCap = android.graphics.Paint.Cap.ROUND
                            strokeJoin = android.graphics.Paint.Join.ROUND
                        }
                        paths.forEach { (p, col) ->
                            paint.color = col.toArgb()
                            canvas.drawPath(p.asAndroidPath(), paint)
                        }
                        onApply(sigBmp)
                    }
                    onDismiss()
                },
                enabled = paths.isNotEmpty()
            ) {
                Text("Stamp on Document")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun MagicWhiteoutDialog(
    sourceBitmap: Bitmap,
    onDismiss: () -> Unit,
    onApply: (Bitmap) -> Unit
) {
    val strokes = remember { mutableStateListOf<WhiteoutStroke>() }
    var currentPoints by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
    var selectedRadiusDp by remember { mutableFloatStateOf(24f) }

    val sizes = listOf(14f to "Fine (14dp)", 26f to "Medium (26dp)", 48f to "Broad (48dp)")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AutoFixNormal,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("Magic White-out Eraser (ইরেজার)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Touch to erase finger shadows, staples, or pencil marks",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Eraser size strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sizes.forEach { (r, label) ->
                        FilterChip(
                            selected = selectedRadiusDp == r,
                            onClick = { selectedRadiusDp = r },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Interactive White-Out Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .pointerInput(selectedRadiusDp) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val nx = (offset.x / size.width).coerceIn(0f, 1f)
                                    val ny = (offset.y / size.height).coerceIn(0f, 1f)
                                    currentPoints = listOf(NormalizedPoint(nx, ny))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                    val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                    currentPoints = currentPoints + NormalizedPoint(nx, ny)
                                },
                                onDragEnd = {
                                    if (currentPoints.isNotEmpty()) {
                                        strokes.add(WhiteoutStroke(currentPoints, selectedRadiusDp))
                                    }
                                    currentPoints = emptyList()
                                },
                                onDragCancel = {
                                    currentPoints = emptyList()
                                }
                            )
                        }
                ) {
                    Image(
                        bitmap = sourceBitmap.asImageBitmap(),
                        contentDescription = "Document to erase",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height

                        // Render finished white-out strokes
                        for (stroke in strokes) {
                            if (stroke.points.isEmpty()) continue
                            val strokeWidth = stroke.radiusDp
                            if (stroke.points.size == 1) {
                                val pt = stroke.points.first()
                                drawCircle(Color.White, strokeWidth / 2f, Offset(pt.x * w, pt.y * h))
                            } else {
                                val path = Path()
                                val first = stroke.points.first()
                                path.moveTo(first.x * w, first.y * h)
                                for (i in 1 until stroke.points.size) {
                                    val pt = stroke.points[i]
                                    path.lineTo(pt.x * w, pt.y * h)
                                }
                                drawPath(
                                    path = path,
                                    color = Color.White,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }

                        // Render active white-out stroke
                        if (currentPoints.isNotEmpty()) {
                            if (currentPoints.size == 1) {
                                val pt = currentPoints.first()
                                drawCircle(Color.White, selectedRadiusDp / 2f, Offset(pt.x * w, pt.y * h))
                            } else {
                                val path = Path()
                                val first = currentPoints.first()
                                path.moveTo(first.x * w, first.y * h)
                                for (i in 1 until currentPoints.size) {
                                    val pt = currentPoints[i]
                                    path.lineTo(pt.x * w, pt.y * h)
                                }
                                drawPath(
                                    path = path,
                                    color = Color.White,
                                    style = Stroke(width = selectedRadiusDp, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                }

                // Undo / Clear
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${strokes.size} correction(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(
                            onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                            enabled = strokes.isNotEmpty()
                        ) {
                            Icon(Icons.Default.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Undo")
                        }
                        TextButton(
                            onClick = { strokes.clear() },
                            enabled = strokes.isNotEmpty()
                        ) {
                            Text("Clear")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val corrected = DocumentProcessor.applyWhiteoutCorrection(sourceBitmap, strokes.toList())
                    onApply(corrected)
                    onDismiss()
                }
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Apply (মুছে ফেলুন)")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun BookSplitDialog(
    leftPage: Bitmap,
    rightPage: Bitmap,
    onDismiss: () -> Unit,
    onAddBoth: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.MenuBook, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Book Split (দুই পৃষ্ঠা প্রস্তুত)", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Spine valley detected and separated into Page 1 (Left) and Page 2 (Right).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        ) {
                            Image(
                                bitmap = leftPage.asImageBitmap(),
                                contentDescription = "Left Page",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Left Page (বাম পৃষ্ঠা)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        ) {
                            Image(
                                bitmap = rightPage.asImageBitmap(),
                                contentDescription = "Right Page",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Right Page (ডান পৃষ্ঠা)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAddBoth()
                    onDismiss()
                }
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Both to PDF (উভয় পৃষ্ঠা যুক্ত করুন)")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun MultiPageMergeQueueDialog(
    pages: MutableList<Bitmap>,
    initialTitle: String,
    initialPaperSize: DocumentPaperSize,
    initialQuality: PdfQuality,
    initialLockWithPassword: Boolean,
    initialPassword: String,
    initialIncludePageNumbers: Boolean,
    initialCustomFooter: String,
    onDismiss: () -> Unit,
    onAddMorePages: () -> Unit,
    onMergeAndSave: (
        title: String,
        paperSize: DocumentPaperSize,
        quality: PdfQuality,
        password: String?,
        includePageNumbers: Boolean,
        customFooter: String?,
        syncWithTelegram: Boolean,
        tags: List<String>
    ) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle.ifBlank { "Scanned_Document_${System.currentTimeMillis()}" }) }
    var selectedPaperSize by remember { mutableStateOf(initialPaperSize) }
    var selectedQuality by remember { mutableStateOf(initialQuality) }
    var lockWithPassword by remember { mutableStateOf(initialLockWithPassword) }
    var passwordInput by remember { mutableStateOf(initialPassword) }
    var includePageNumbers by remember { mutableStateOf(initialIncludePageNumbers) }
    var customFooter by remember { mutableStateOf(initialCustomFooter) }
    var syncWithTelegram by remember { mutableStateOf(true) }

    val dialogClassification = remember(pages.firstOrNull(), title) {
        DocumentClassifierModule.classifyDocument(
            bitmap = pages.firstOrNull(),
            textMetadata = title
        )
    }
    var dialogTags by remember { mutableStateOf(dialogClassification.suggestedTags.toSet()) }

    LaunchedEffect(dialogClassification.detectedType) {
        if (dialogTags.isEmpty()) {
            dialogTags = dialogClassification.suggestedTags.toSet()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = EmeraldSync.copy(alpha = 0.15f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = EmeraldSync,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Merge ${pages.size} Pages into PDF",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "ধারাবাহিক পৃষ্ঠা বিন্যাস ও একক PDF এ রূপান্তর",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Section 1: Page Queue Carousel
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Captured Queue (${pages.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Use ◀ ▶ to reorder, ↻ to rotate",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (pages.isEmpty()) {
                            Text(
                                text = "No pages in queue. Tap 'Capture More' below to scan pages.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pages.forEachIndexed { idx, bmp ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        color = Color.Black,
                                        modifier = Modifier
                                            .width(96.dp)
                                            .height(138.dp)
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = "Page ${idx + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )

                                            // Top overlay: Badge & Rotate & Delete
                                            Row(
                                                modifier = Modifier
                                                    .align(Alignment.TopCenter)
                                                    .fillMaxWidth()
                                                    .background(Color.Black.copy(alpha = 0.70f))
                                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "P.${idx + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.RotateRight,
                                                        contentDescription = "Rotate Page",
                                                        tint = Color.White,
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clickable {
                                                                pages[idx] = DocumentProcessor.rotateBitmap(pages[idx], 90f)
                                                            }
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Remove Page",
                                                        tint = Color(0xFFEF5350),
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clickable {
                                                                pages.removeAt(idx)
                                                            }
                                                    )
                                                }
                                            }

                                            // Bottom overlay: Reorder arrows
                                            Row(
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .fillMaxWidth()
                                                    .background(Color.Black.copy(alpha = 0.70f))
                                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (idx > 0) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = "Move Left",
                                                        tint = Color.White,
                                                        modifier = Modifier
                                                            .size(18.dp)
                                                            .clickable {
                                                                Collections.swap(pages, idx, idx - 1)
                                                            }
                                                    )
                                                } else {
                                                    Spacer(modifier = Modifier.size(18.dp))
                                                }

                                                if (idx < pages.size - 1) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                        contentDescription = "Move Right",
                                                        tint = Color.White,
                                                        modifier = Modifier
                                                            .size(18.dp)
                                                            .clickable {
                                                                Collections.swap(pages, idx, idx + 1)
                                                            }
                                                    )
                                                } else {
                                                    Spacer(modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onAddMorePages,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Capture More Pages (আরও পৃষ্ঠা স্ক্যান করুন)", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                // Section 2: PDF File Name
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("PDF Document Title") },
                    leadingIcon = { Icon(Icons.Default.Description, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                SuggestedTagsCard(
                    classificationResult = dialogClassification,
                    selectedTags = dialogTags,
                    onToggleTag = { tag ->
                        dialogTags = if (dialogTags.contains(tag)) dialogTags - tag else dialogTags + tag
                    },
                    onAddCustomTag = { tag ->
                        dialogTags = dialogTags + tag
                    },
                    onApplySuggestedTitle = { suggested ->
                        title = suggested
                    }
                )

                // Section 3: Paper Size
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Paper Dimensions (কাগজের সাইজ):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DocumentPaperSize.entries.forEach { pSize ->
                            FilterChip(
                                selected = selectedPaperSize == pSize,
                                onClick = { selectedPaperSize = pSize },
                                label = { Text(pSize.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                // Section 4: Compression & Quality
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Quality & Compression (রেজোলিউশন):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PdfQuality.entries.forEach { q ->
                            FilterChip(
                                selected = selectedQuality == q,
                                onClick = { selectedQuality = q },
                                label = { Text(q.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Section 5: Page Numbering & Watermark
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Include Page Numbers (Page X of Y)", style = MaterialTheme.typography.bodySmall)
                            Switch(
                                checked = includePageNumbers,
                                onCheckedChange = { includePageNumbers = it }
                            )
                        }
                        OutlinedTextField(
                            value = customFooter,
                            onValueChange = { customFooter = it },
                            label = { Text("Footer Stamp / Watermark Note") },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Section 6: Security Lock
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Password Lock Encryption", style = MaterialTheme.typography.bodySmall)
                            }
                            Switch(
                                checked = lockWithPassword,
                                onCheckedChange = { lockWithPassword = it }
                            )
                        }
                        if (lockWithPassword) {
                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                label = { Text("PIN / Passcode to Open PDF") },
                                singleLine = true,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sync with Telegram Cloud", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Automatically sync PDF after compiling",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = syncWithTelegram,
                            onCheckedChange = { syncWithTelegram = it }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onMergeAndSave(
                        title,
                        selectedPaperSize,
                        selectedQuality,
                        if (lockWithPassword && passwordInput.isNotBlank()) passwordInput else null,
                        includePageNumbers,
                        customFooter.ifBlank { null },
                        syncWithTelegram,
                        dialogTags.toList()
                    )
                },
                enabled = pages.isNotEmpty(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = if (syncWithTelegram) Icons.Default.CloudSync else Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (syncWithTelegram) "Merge & Sync (${pages.size})" else "Merge (${pages.size})")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(10.dp)) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun QueuePagePreviewDialog(
    pageBitmap: Bitmap,
    pageIndex: Int,
    totalPages: Int,
    onDismiss: () -> Unit,
    onRotate: () -> Unit,
    onDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Page ${pageIndex + 1} of $totalPages",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Page",
                        tint = Color(0xFFEF5350)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    Image(
                        bitmap = pageBitmap.asImageBitmap(),
                        contentDescription = "Preview Page ${pageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                OutlinedButton(
                    onClick = onRotate,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Rotate 90° Clockwise")
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = RoundedCornerShape(10.dp)) {
                Text("Done")
            }
        }
    )
}
