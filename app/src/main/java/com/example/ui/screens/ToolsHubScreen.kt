package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.FileCategory
import com.example.data.model.UiState
import com.example.data.model.VaultFile
import com.example.data.model.formatFileSize
import com.example.domain.CompressionPreviewResult
import com.example.domain.CropAspectPreset
import com.example.domain.ImageOutputFormat
import com.example.domain.NormalizedCropRect
import com.example.domain.PhotoOptimizerEngine
import com.example.ui.components.CreateSpreadsheetDialog
import com.example.ui.components.MultiImageToPdfDialog
import com.example.ui.theme.AmberAudio
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CoralPdf
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSync
import com.example.viewmodel.VaultViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class ConverterPickerMode(val title: String, val filter: FileCategory) {
    PDF_TO_EXCEL("Select PDF to Convert → Excel (.xlsx)", FileCategory.PDF),
    EXCEL_TO_PDF("Select Excel/CSV to Convert → PDF", FileCategory.EXCEL),
    PDF_TO_PNG("Select PDF to Export → PNG Pages", FileCategory.PDF),
    IMAGE_TO_PDF("Select Scanned Images to Compile → Single PDF", FileCategory.PHOTO),
    IMAGE_TRANSCODE("Select Photo to Convert → WEBP", FileCategory.PHOTO)
}

@Composable
fun ToolsHubScreen(
    viewModel: VaultViewModel,
    onOpenFile: (VaultFile) -> Unit,
    onNavigateToConverter: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val filesState by viewModel.filesState.collectAsStateWithLifecycle()
    val allFiles = (filesState as? UiState.Success)?.data.orEmpty()

    // Photo Crop & Compression Studio State
    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var sourceName by remember { mutableStateOf("photo.jpg") }
    var sourceBytes by remember { mutableStateOf(0L) }
    var aspectPreset by remember { mutableStateOf(CropAspectPreset.FREE) }
    var cropInset by remember { mutableFloatStateOf(0.05f) }
    var rotationDeg by remember { mutableIntStateOf(0) }
    var flipHorizontal by remember { mutableStateOf(false) }
    var quality by remember { mutableFloatStateOf(72f) }
    var maxDim by remember { mutableIntStateOf(1280) }
    var outputFormat by remember { mutableStateOf(ImageOutputFormat.JPEG) }
    var previewStats by remember { mutableStateOf<CompressionPreviewResult?>(null) }

    var activeConverterMode by remember { mutableStateOf<ConverterPickerMode?>(null) }
    var showCreateSpreadsheetDialog by remember { mutableStateOf(false) }
    var showMultiImageDialog by remember { mutableStateOf(false) }
    var selectedVaultImagesForMerge by remember { mutableStateOf<List<VaultFile>>(emptyList()) }
    var selectedUrisForMerge by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var vaultSelectedForMerge by remember { mutableStateOf<Set<String>>(emptySet()) }

    val multiImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedUrisForMerge = uris
            selectedVaultImagesForMerge = emptyList()
            showMultiImageDialog = true
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                    bmp to (bytes?.size?.toLong() ?: 0L)
                }
                if (loaded.first != null) {
                    sourceBitmap = loaded.first
                    sourceBytes = loaded.second
                    sourceName = "photo_${System.currentTimeMillis() % 10000}.jpg"
                    rotationDeg = 0
                    flipHorizontal = false
                    cropInset = 0.05f
                }
            }
        }
    }

    val cropRect = remember(aspectPreset, cropInset, sourceBitmap) {
        val inset = cropInset.coerceIn(0f, 0.35f)
        val base = NormalizedCropRect(inset, inset, 1f - inset, 1f - inset)
        val targetRatio = aspectPreset.ratio ?: return@remember base
        val bmp = sourceBitmap ?: return@remember base
        val imgRatio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
        val normH = (base.bottom - base.top)
        val normW = (base.right - base.left)
        val currentRatio = (normW * imgRatio) / normH.coerceAtLeast(0.01f)
        if (currentRatio > targetRatio) {
            val desiredW = (normH * targetRatio / imgRatio).coerceAtMost(normW)
            val pad = (1f - desiredW) / 2f
            NormalizedCropRect(pad, base.top, 1f - pad, base.bottom)
        } else {
            val desiredH = (normW * imgRatio / targetRatio).coerceAtMost(normH)
            val pad = (1f - desiredH) / 2f
            NormalizedCropRect(base.left, pad, base.right, 1f - pad)
        }
    }

    LaunchedEffect(sourceBitmap, cropRect, rotationDeg, flipHorizontal, quality, maxDim, outputFormat) {
        val bmp = sourceBitmap ?: return@LaunchedEffect
        val transformed = PhotoOptimizerEngine.cropAndTransform(bmp, cropRect, rotationDeg, flipHorizontal)
        previewStats = PhotoOptimizerEngine.estimateCompression(
            bitmap = transformed,
            originalFileBytes = sourceBytes.coerceAtLeast(1L),
            quality = quality.roundToInt(),
            maxDimension = maxDim,
            format = outputFormat
        )
        if (transformed != bmp) transformed.recycle()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("tools_hub_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text(stringResource(R.string.tools_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Built-in format conversion engine & photo compression studio",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onNavigateToConverter() }
                .testTag("open_conversion_studio_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Transform,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Format Conversion Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Image, PDF, and Text conversion utilities",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
                Button(
                    onClick = onNavigateToConverter,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("launch_conversion_studio_button")
                ) {
                    Text("Open")
                }
            }
        }

        // Section 1: Format Converters
        Text(
            text = stringResource(R.string.tools_format_converters),
            style = MaterialTheme.typography.titleMedium
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                ConverterToolCard(
                    title = "PDF → Excel",
                    subtitle = "Extract PDF to .xlsx",
                    icon = Icons.Default.TableChart,
                    accent = EmeraldSync,
                    tag = "tool_pdf_to_excel",
                    onClick = { activeConverterMode = ConverterPickerMode.PDF_TO_EXCEL },
                    modifier = Modifier.weight(1f)
                )
                ConverterToolCard(
                    title = "Excel → PDF",
                    subtitle = "Render .xlsx/.csv",
                    icon = Icons.Default.PictureAsPdf,
                    accent = CoralPdf,
                    tag = "tool_excel_to_pdf",
                    onClick = { activeConverterMode = ConverterPickerMode.EXCEL_TO_PDF },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                ConverterToolCard(
                    title = "PDF → PNG",
                    subtitle = "Render pages HD",
                    icon = Icons.Default.Image,
                    accent = ElectricCyan,
                    tag = "tool_pdf_to_png",
                    onClick = { activeConverterMode = ConverterPickerMode.PDF_TO_PNG },
                    modifier = Modifier.weight(1f)
                )
                ConverterToolCard(
                    title = "Images → Single PDF",
                    subtitle = "Merge scans + Sync",
                    icon = Icons.Default.PictureAsPdf,
                    accent = CoralPdf,
                    tag = "tool_images_to_pdf",
                    onClick = {
                        vaultSelectedForMerge = emptySet()
                        activeConverterMode = ConverterPickerMode.IMAGE_TO_PDF
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                ConverterToolCard(
                    title = "Photo → WEBP",
                    subtitle = "Modern web format",
                    icon = Icons.Default.Compress,
                    accent = AmberAudio,
                    tag = "tool_image_to_webp",
                    onClick = { activeConverterMode = ConverterPickerMode.IMAGE_TRANSCODE },
                    modifier = Modifier.weight(1f)
                )
                ConverterToolCard(
                    title = "New Excel",
                    subtitle = "Author .xlsx file",
                    icon = Icons.Default.AddBox,
                    accent = EmeraldSync,
                    tag = "tool_create_xlsx",
                    onClick = { showCreateSpreadsheetDialog = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Section 2: Interactive Photo Crop & File Size Reducer
        Text(
            text = stringResource(R.string.tools_photo_optimizer),
            style = MaterialTheme.typography.titleMedium
        )

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (sourceBitmap == null) "Load a photo to crop & compress" else sourceName,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (sourceBitmap == null) "Choose from Photo Picker or your vault"
                            else "Original: ${formatFileSize(sourceBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("pick_photo_optimizer_button")
                    ) {
                        Icon(Icons.Default.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                }

                // Quick load from existing vault photos
                val vaultPhotos = allFiles.filter { it.fileCategory == FileCategory.PHOTO && !it.encryptedLocal }
                if (sourceBitmap == null && vaultPhotos.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        vaultPhotos.take(6).forEach { vp ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    scope.launch {
                                        val file = viewModel.resolveReadableFile(vp) ?: return@launch
                                        val bmp = withContext(Dispatchers.IO) {
                                            BitmapFactory.decodeFile(file.absolutePath)
                                        }
                                        if (bmp != null) {
                                            sourceBitmap = bmp
                                            sourceName = vp.name
                                            sourceBytes = file.length()
                                        }
                                    }
                                },
                                label = { Text(vp.name.take(18)) }
                            )
                        }
                    }
                }

                sourceBitmap?.let { bmp ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio((bmp.width.toFloat() / bmp.height.coerceAtLeast(1)).coerceIn(0.8f, 1.6f))
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black)
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Photo to optimize",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val left = cropRect.left * size.width
                            val top = cropRect.top * size.height
                            val right = cropRect.right * size.width
                            val bottom = cropRect.bottom * size.height
                            drawRect(
                                color = ElectricCyan,
                                topLeft = Offset(left, top),
                                size = Size(right - left, bottom - top),
                                style = Stroke(width = 4f)
                            )
                        }
                    }

                    // Aspect Ratio Presets & Transform Controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CropAspectPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = aspectPreset == preset,
                                onClick = { aspectPreset = preset },
                                label = { Text(preset.label) }
                            )
                        }
                        OutlinedButton(onClick = { rotationDeg = (rotationDeg + 90) % 360 }) {
                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate 90")
                            Text("${rotationDeg}°")
                        }
                        OutlinedButton(onClick = { flipHorizontal = !flipHorizontal }) {
                            Icon(Icons.Default.Flip, contentDescription = "Flip horizontal")
                        }
                    }

                    // Crop Margin Slider
                    Column {
                        Text(
                            text = "Crop Margin: ${(cropInset * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = cropInset,
                            onValueChange = { cropInset = it },
                            valueRange = 0f..0.32f
                        )
                    }

                    // Quality Slider
                    Column {
                        Text(
                            text = "Compression Quality: ${quality.roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = quality,
                            onValueChange = { quality = it },
                            valueRange = 15f..100f
                        )
                    }

                    // Max Resolution & Output Format
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "Original", 1920 to "1920px", 1280 to "1280px", 800 to "800px").forEach { (px, label) ->
                            FilterChip(
                                selected = maxDim == px,
                                onClick = { maxDim = px },
                                label = { Text(label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ImageOutputFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = outputFormat == fmt,
                                onClick = { outputFormat = fmt },
                                label = { Text(fmt.label) }
                            )
                        }
                    }

                    // Live Size Reduction Telemetry
                    previewStats?.let { stats ->
                        Surface(
                            color = EmeraldSync.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, EmeraldSync.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${formatFileSize(stats.originalBytes)} → ${formatFileSize(stats.compressedBytes)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = EmeraldSync,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${stats.outputWidth} × ${stats.outputHeight} px • ${outputFormat.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (stats.savedPercent >= 0) "-${stats.savedPercent}% saved" else "+${-stats.savedPercent}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EmeraldSync,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                val transformed = PhotoOptimizerEngine.cropAndTransform(
                                    source = bmp,
                                    cropRect = cropRect,
                                    rotationDegrees = rotationDeg,
                                    flipHorizontal = flipHorizontal
                                )
                                viewModel.saveOptimizedPhoto(
                                    bitmap = transformed,
                                    baseName = sourceName,
                                    quality = quality.roundToInt(),
                                    maxDimension = maxDim,
                                    format = outputFormat,
                                    onSaved = onOpenFile
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_optimized_photo_button")
                    ) {
                        Icon(Icons.Default.Compress, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Cropped & Reduced File to Vault")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    // File Selector Dialog for Format Conversions
    activeConverterMode?.let { mode ->
        val eligibleFiles = allFiles.filter { it.fileCategory == mode.filter }
        AlertDialog(
            onDismissRequest = { activeConverterMode = null },
            title = { Text(mode.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (mode == ConverterPickerMode.IMAGE_TO_PDF) {
                        Button(
                            onClick = {
                                activeConverterMode = null
                                multiImagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.AddBox, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pick Multiple Scans from Gallery")
                        }

                        if (eligibleFiles.isNotEmpty()) {
                            Text(
                                text = "Or select scans from your vault (${vaultSelectedForMerge.size} selected):",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (eligibleFiles.isEmpty() && mode != ConverterPickerMode.IMAGE_TO_PDF) {
                        Text(
                            text = "No ${mode.filter.label} files found in your vault yet. Import or create one first.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        eligibleFiles.take(8).forEach { item ->
                            val isSelected = vaultSelectedForMerge.contains(item.id)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (mode == ConverterPickerMode.IMAGE_TO_PDF) {
                                            vaultSelectedForMerge = if (isSelected) {
                                                vaultSelectedForMerge - item.id
                                            } else {
                                                vaultSelectedForMerge + item.id
                                            }
                                        } else {
                                            activeConverterMode = null
                                            when (mode) {
                                                ConverterPickerMode.PDF_TO_EXCEL -> viewModel.convertPdfToExcel(item, onOpenFile)
                                                ConverterPickerMode.EXCEL_TO_PDF -> viewModel.convertSpreadsheetToPdf(item, onOpenFile)
                                                ConverterPickerMode.PDF_TO_PNG -> viewModel.convertPdfToImages(item)
                                                ConverterPickerMode.IMAGE_TRANSCODE -> viewModel.convertImageFormat(item, ImageOutputFormat.WEBP)
                                                else -> {}
                                            }
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "${formatFileSize(item.sizeBytes)} • ${item.folderPath}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (mode == ConverterPickerMode.IMAGE_TO_PDF) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { checked ->
                                                vaultSelectedForMerge = if (checked) {
                                                    vaultSelectedForMerge + item.id
                                                } else {
                                                    vaultSelectedForMerge - item.id
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (mode == ConverterPickerMode.IMAGE_TO_PDF && vaultSelectedForMerge.isNotEmpty()) {
                    Button(
                        onClick = {
                            val items = eligibleFiles.filter { vaultSelectedForMerge.contains(it.id) }
                            selectedVaultImagesForMerge = items
                            selectedUrisForMerge = emptyList()
                            activeConverterMode = null
                            showMultiImageDialog = true
                        }
                    ) {
                        Text("Merge (${vaultSelectedForMerge.size}) → PDF")
                    }
                } else {
                    TextButton(onClick = { activeConverterMode = null }) { Text("Close") }
                }
            }
        )
    }

    if (showMultiImageDialog) {
        MultiImageToPdfDialog(
            viewModel = viewModel,
            initialFiles = selectedVaultImagesForMerge,
            initialUris = selectedUrisForMerge,
            onDismiss = { showMultiImageDialog = false },
            onConverted = onOpenFile
        )
    }

    if (showCreateSpreadsheetDialog) {
        CreateSpreadsheetDialog(
            onDismiss = { showCreateSpreadsheetDialog = false },
            onConfirm = { name, rows ->
                showCreateSpreadsheetDialog = false
                viewModel.createNewSpreadsheet(name, rows, onOpenFile)
            }
        )
    }
}

@Composable
private fun ConverterToolCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
