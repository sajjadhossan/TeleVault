package com.example.ui.screens

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
import com.example.domain.DocumentPaperSize
import com.example.domain.ImageOutputFormat
import com.example.domain.PdfQuality
import com.example.ui.components.MultiImageToPdfDialog
import com.example.ui.theme.AmberAudio
import com.example.ui.theme.CoralPdf
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSync
import com.example.viewmodel.VaultViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

enum class ConversionCategoryTab(val label: String) {
    ALL("All Tools"),
    IMAGE("🖼️ Image Tools"),
    PDF("📄 PDF Tools"),
    TEXT("📝 Text & Data")
}

data class ConversionToolItem(
    val id: String,
    val title: String,
    val description: String,
    val sourceFormat: String,
    val targetFormat: String,
    val categoryTab: ConversionCategoryTab,
    val icon: ImageVector,
    val accentColor: Color,
    val requiredSourceCategory: FileCategory?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormatConversionUtilityScreen(
    viewModel: VaultViewModel,
    onOpenFile: (VaultFile) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val filesState by viewModel.filesState.collectAsStateWithLifecycle()
    val allFiles = (filesState as? UiState.Success)?.data.orEmpty()

    var selectedTab by remember { mutableStateOf(ConversionCategoryTab.ALL) }
    var activeToolItem by remember { mutableStateOf<ConversionToolItem?>(null) }
    var showTextNoteDialog by remember { mutableStateOf(false) }
    var showTranscodeDialog by remember { mutableStateOf<VaultFile?>(null) }
    var showMultiImageDialog by remember { mutableStateOf(false) }
    var selectedUrisForMerge by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var selectedVaultImagesForMerge by remember { mutableStateOf<List<VaultFile>>(emptyList()) }

    // Multi-Image picker launcher
    val multiImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedUrisForMerge = uris
            selectedVaultImagesForMerge = emptyList()
            showMultiImageDialog = true
        }
    }

    // System Document Picker for external files
    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.importMediaOrDocs(listOf(uri))
            }
        }
    }

    val tools = remember {
        listOf(
            // Image Tools
            ConversionToolItem(
                id = "tool_img_transcode",
                title = "Image Format Transcoder",
                description = "Convert photos between JPEG, PNG, and WEBP with customizable quality compression.",
                sourceFormat = "JPG/PNG/WEBP",
                targetFormat = "WEBP / PNG / JPG",
                categoryTab = ConversionCategoryTab.IMAGE,
                icon = Icons.Default.Compress,
                accentColor = AmberAudio,
                requiredSourceCategory = FileCategory.PHOTO
            ),
            ConversionToolItem(
                id = "tool_img_to_pdf",
                title = "Single Image → PDF",
                description = "Convert any scanned document photo or graphic into an A4 print-ready PDF.",
                sourceFormat = "Image (JPEG/PNG)",
                targetFormat = "PDF Document",
                categoryTab = ConversionCategoryTab.IMAGE,
                icon = Icons.Default.PictureAsPdf,
                accentColor = CoralPdf,
                requiredSourceCategory = FileCategory.PHOTO
            ),
            ConversionToolItem(
                id = "tool_multi_img_pdf",
                title = "Multiple Scans → Unified PDF",
                description = "Merge multiple images or document scans into a sequential, paginated PDF with quality options.",
                sourceFormat = "Multiple Images",
                targetFormat = "Multi-Page PDF",
                categoryTab = ConversionCategoryTab.IMAGE,
                icon = Icons.Default.PictureAsPdf,
                accentColor = ElectricCyan,
                requiredSourceCategory = FileCategory.PHOTO
            ),
            ConversionToolItem(
                id = "tool_pdf_to_images",
                title = "PDF → High-Res Images",
                description = "Render and extract individual pages from a PDF document as high-definition PNG images.",
                sourceFormat = "PDF Document",
                targetFormat = "PNG Images",
                categoryTab = ConversionCategoryTab.IMAGE,
                icon = Icons.Default.Image,
                accentColor = ElectricCyan,
                requiredSourceCategory = FileCategory.PDF
            ),

            // PDF Tools
            ConversionToolItem(
                id = "tool_pdf_to_text",
                title = "PDF → Plain Text (.txt)",
                description = "Extract all text, paragraphs, and indexed content from a PDF document into editable text.",
                sourceFormat = "PDF Document",
                targetFormat = "Plain Text (.txt)",
                categoryTab = ConversionCategoryTab.PDF,
                icon = Icons.Default.Description,
                accentColor = EmeraldSync,
                requiredSourceCategory = FileCategory.PDF
            ),
            ConversionToolItem(
                id = "tool_pdf_to_excel",
                title = "PDF → Excel Workbook (.xlsx)",
                description = "Extract structured tables, rows, and page records from PDF into a genuine Excel spreadsheet.",
                sourceFormat = "PDF Document",
                targetFormat = "Excel (.xlsx)",
                categoryTab = ConversionCategoryTab.PDF,
                icon = Icons.Default.TableChart,
                accentColor = EmeraldSync,
                requiredSourceCategory = FileCategory.PDF
            ),

            // Text & Spreadsheet Tools
            ConversionToolItem(
                id = "tool_text_to_pdf",
                title = "Text / Markdown → PDF Document",
                description = "Format and paginate plain text notes, markdown, or logs into a styled PDF document.",
                sourceFormat = "Text (.txt / .md)",
                targetFormat = "PDF Document",
                categoryTab = ConversionCategoryTab.TEXT,
                icon = Icons.Default.Description,
                accentColor = CoralPdf,
                requiredSourceCategory = FileCategory.DOCUMENT
            ),
            ConversionToolItem(
                id = "tool_sheet_to_pdf",
                title = "Excel / CSV → Styled PDF",
                description = "Render spreadsheets into clean zebra-striped tabular reports with column dividers.",
                sourceFormat = "Excel / CSV",
                targetFormat = "PDF Table Report",
                categoryTab = ConversionCategoryTab.TEXT,
                icon = Icons.Default.PictureAsPdf,
                accentColor = CoralPdf,
                requiredSourceCategory = FileCategory.EXCEL
            ),
            ConversionToolItem(
                id = "tool_sheet_to_csv",
                title = "Excel (.xlsx) → CSV Text",
                description = "Extract workbook sheets into standard comma-separated text for easy data interchange.",
                sourceFormat = "Excel (.xlsx)",
                targetFormat = "CSV Text (.csv)",
                categoryTab = ConversionCategoryTab.TEXT,
                icon = Icons.Default.TableChart,
                accentColor = AmberAudio,
                requiredSourceCategory = FileCategory.EXCEL
            ),
            ConversionToolItem(
                id = "tool_csv_to_excel",
                title = "CSV Text → Excel Workbook (.xlsx)",
                description = "Compile comma-delimited tabular text into an official OOXML Excel spreadsheet.",
                sourceFormat = "CSV Text (.csv)",
                targetFormat = "Excel (.xlsx)",
                categoryTab = ConversionCategoryTab.TEXT,
                icon = Icons.Default.TableChart,
                accentColor = EmeraldSync,
                requiredSourceCategory = FileCategory.DOCUMENT
            )
        )
    }

    val filteredTools = remember(tools, selectedTab) {
        when (selectedTab) {
            ConversionCategoryTab.ALL -> tools
            ConversionCategoryTab.IMAGE -> tools.filter { it.categoryTab == ConversionCategoryTab.IMAGE }
            ConversionCategoryTab.PDF -> tools.filter { it.categoryTab == ConversionCategoryTab.PDF }
            ConversionCategoryTab.TEXT -> tools.filter { it.categoryTab == ConversionCategoryTab.TEXT }
        }
    }

    // Recent conversions in /Converted or /Documents
    val recentConvertedFiles = remember(allFiles) {
        allFiles.filter { it.folderPath.startsWith("/Converted") || it.folderPath.startsWith("/Documents") }
            .sortedByDescending { it.id }
            .take(6)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.converter_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.converter_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("converter_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showTextNoteDialog = true },
                        modifier = Modifier.testTag("converter_quick_text_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "New Text Document to PDF"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .testTag("format_conversion_utility_screen")
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Studio Banner
            item {
                ConverterHeroBanner(
                    onNewNoteToPdf = { showTextNoteDialog = true },
                    onMergeScans = {
                        selectedVaultImagesForMerge = allFiles.filter { it.fileCategory == FileCategory.PHOTO }
                        selectedUrisForMerge = emptyList()
                        showMultiImageDialog = true
                    }
                )
            }

            // Category Tabs
            item {
                TabRow(
                    selectedTabIndex = selectedTab.ordinal,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    ConversionCategoryTab.entries.forEach { tab ->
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
                            modifier = Modifier.testTag("converter_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            // Quick External Source Import Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            documentPicker.launch(
                                arrayOf(
                                    "application/pdf",
                                    "text/*",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "text/csv"
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("converter_browse_docs_button")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Browse Device File", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            multiImagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("converter_pick_gallery_button")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Gallery Photos", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }

            // Tool Cards Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Available Conversion Engines (${filteredTools.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Conversion Tool Cards
            items(filteredTools, key = { it.id }) { tool ->
                ConversionToolCard(
                    tool = tool,
                    onClick = {
                        if (tool.id == "tool_multi_img_pdf") {
                            selectedVaultImagesForMerge = allFiles.filter { it.fileCategory == FileCategory.PHOTO }
                            selectedUrisForMerge = emptyList()
                            showMultiImageDialog = true
                        } else {
                            activeToolItem = tool
                        }
                    }
                )
            }

            // Recent Conversions Section
            if (recentConvertedFiles.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.converter_recent_conversions),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                items(recentConvertedFiles, key = { it.id }) { file ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenFile(file) }
                            .testTag("recent_converted_file_${file.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = ElectricCyan.copy(alpha = 0.15f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Transform,
                                            contentDescription = null,
                                            tint = ElectricCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = file.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${file.folderPath} • ${formatFileSize(file.sizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(onClick = { onOpenFile(file) }) {
                                Text("Open")
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }

    // Modal File Picker for Active Conversion Tool
    activeToolItem?.let { tool ->
        val eligibleFiles = allFiles.filter { file ->
            val catMatch = tool.requiredSourceCategory == null || file.fileCategory == tool.requiredSourceCategory
            val localValid = !file.isCloudOnly
            catMatch && localValid
        }

        AlertDialog(
            onDismissRequest = { activeToolItem = null },
            icon = {
                Icon(
                    imageVector = tool.icon,
                    contentDescription = null,
                    tint = tool.accentColor,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { Text(tool.title) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Select a source file from your vault to convert to ${tool.targetFormat}:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (eligibleFiles.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "No compatible ${tool.requiredSourceCategory?.label ?: "source"} files available offline.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        activeToolItem = null
                                        documentPicker.launch(arrayOf("*/*"))
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Browse from Device")
                                }
                            }
                        }
                    } else {
                        eligibleFiles.take(6).forEach { file ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val selected = file
                                        activeToolItem = null
                                        when (tool.id) {
                                            "tool_img_transcode" -> {
                                                showTranscodeDialog = selected
                                            }
                                            "tool_img_to_pdf" -> {
                                                viewModel.convertImageToPdf(selected, onOpenFile)
                                            }
                                            "tool_pdf_to_text" -> {
                                                viewModel.convertPdfToText(selected, onOpenFile)
                                            }
                                            "tool_pdf_to_excel" -> {
                                                viewModel.convertPdfToExcel(selected, onOpenFile)
                                            }
                                            "tool_pdf_to_images" -> {
                                                viewModel.convertPdfToImages(selected)
                                            }
                                            "tool_text_to_pdf" -> {
                                                viewModel.convertTextToPdf(selected, onConverted = onOpenFile)
                                            }
                                            "tool_sheet_to_pdf" -> {
                                                viewModel.convertSpreadsheetToPdf(selected, onOpenFile)
                                            }
                                            "tool_sheet_to_csv" -> {
                                                viewModel.convertSpreadsheetToCsv(selected, onOpenFile)
                                            }
                                            "tool_csv_to_excel" -> {
                                                viewModel.convertCsvToExcel(selected, onOpenFile)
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
                                        Text(
                                            text = file.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${file.folderPath} • ${formatFileSize(file.sizeBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.Transform,
                                        contentDescription = "Convert",
                                        tint = tool.accentColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { activeToolItem = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Text to PDF Authoring Dialog
    if (showTextNoteDialog) {
        TextToPdfDialog(
            onDismiss = { showTextNoteDialog = false },
            onGeneratePdf = { rawText, title, paperSize, pageNumbers ->
                showTextNoteDialog = false
                viewModel.convertRawTextToPdf(
                    rawText = rawText,
                    title = title,
                    paperSize = paperSize,
                    includePageNumbers = pageNumbers,
                    onConverted = onOpenFile
                )
            }
        )
    }

    // Image Transcoding Dialog
    showTranscodeDialog?.let { file ->
        ImageTranscodeDialog(
            file = file,
            onDismiss = { showTranscodeDialog = null },
            onTranscode = { format, quality ->
                showTranscodeDialog = null
                viewModel.convertImageFormat(file, format)
            }
        )
    }

    // Multi-Image to PDF Merge Dialog
    if (showMultiImageDialog) {
        MultiImageToPdfDialog(
            viewModel = viewModel,
            initialFiles = selectedVaultImagesForMerge,
            initialUris = selectedUrisForMerge,
            onDismiss = { showMultiImageDialog = false },
            onConverted = { converted ->
                showMultiImageDialog = false
                onOpenFile(converted)
            }
        )
    }
}

@Composable
private fun ConverterHeroBanner(
    onNewNoteToPdf: () -> Unit,
    onMergeScans: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("converter_hero_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = ElectricCyan.copy(alpha = 0.15f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Transform,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Document & Media Converter",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "High-fidelity conversion across Image, PDF, and Text",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Pills representing the 3 capabilities
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CapabilityBadge(icon = Icons.Default.Image, label = "Image Transcode", color = AmberAudio)
                CapabilityBadge(icon = Icons.Default.PictureAsPdf, label = "PDF Operations", color = CoralPdf)
                CapabilityBadge(icon = Icons.Default.Description, label = "Text & Sheets", color = EmeraldSync)
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(12.dp))

            // Quick Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onNewNoteToPdf,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoralPdf,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_text_to_pdf_banner_button")
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Text → PDF", style = MaterialTheme.typography.labelSmall)
                }

                Button(
                    onClick = onMergeScans,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_merge_scans_banner_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Merge Scans", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun CapabilityBadge(
    icon: ImageVector,
    label: String,
    color: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.15f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ConversionToolCard(
    tool: ConversionToolItem,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("converter_card_${tool.id}")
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
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tool.accentColor.copy(alpha = 0.16f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = tool.icon,
                            contentDescription = null,
                            tint = tool.accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tool.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tool.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Conversion Flow Format Tag: [Source] → [Target]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Text(
                            text = tool.sourceFormat,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = " → ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = tool.accentColor.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = tool.targetFormat,
                            style = MaterialTheme.typography.labelSmall,
                            color = tool.accentColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                TextButton(
                    onClick = onClick,
                    modifier = Modifier.testTag("action_btn_${tool.id}")
                ) {
                    Text("Select File")
                }
            }
        }
    }
}

@Composable
private fun TextToPdfDialog(
    onDismiss: () -> Unit,
    onGeneratePdf: (text: String, title: String, paperSize: DocumentPaperSize, pageNumbers: Boolean) -> Unit
) {
    var title by remember { mutableStateOf("Meeting Notes") }
    var textContent by remember {
        mutableStateOf(
            "Project Review & Action Items\n\n" +
                "Date: ${java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())}\n\n" +
                "1. Multi-page document scan queue implemented\n" +
                "2. Perspective crop corners calibrated\n" +
                "3. Background WorkManager TDLib sync operational\n" +
                "4. Offline Cache Manager active with file prioritization\n" +
                "5. Document and media format conversion utility complete\n"
        )
    }
    var selectedPaperSize by remember { mutableStateOf(DocumentPaperSize.A4) }
    var includePageNumbers by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Generate PDF from Text") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Document Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("text_to_pdf_title_input")
                )

                OutlinedTextField(
                    value = textContent,
                    onValueChange = { textContent = it },
                    label = { Text("Content / Notes") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .testTag("text_to_pdf_content_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Paper Size:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(DocumentPaperSize.A4, DocumentPaperSize.US_LETTER).forEach { size ->
                            FilterChip(
                                selected = selectedPaperSize == size,
                                onClick = { selectedPaperSize = size },
                                label = { Text(size.label) }
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = includePageNumbers,
                        onCheckedChange = { includePageNumbers = it }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Include page numbers in footer", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onGeneratePdf(textContent, title, selectedPaperSize, includePageNumbers) },
                enabled = textContent.isNotBlank(),
                modifier = Modifier.testTag("generate_text_pdf_button")
            ) {
                Text("Render PDF")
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
private fun ImageTranscodeDialog(
    file: VaultFile,
    onDismiss: () -> Unit,
    onTranscode: (format: ImageOutputFormat, quality: Int) -> Unit
) {
    var targetFormat by remember { mutableStateOf(ImageOutputFormat.WEBP) }
    var quality by remember { mutableFloatStateOf(85f) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Transcode ${file.name}") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Original format: ${file.mimeType} (${formatFileSize(file.sizeBytes)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Target Format:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ImageOutputFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = targetFormat == fmt,
                            onClick = { targetFormat = fmt },
                            label = { Text(fmt.label) }
                        )
                    }
                }

                Text("Quality: ${quality.roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = quality,
                    onValueChange = { quality = it },
                    valueRange = 20f..100f
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onTranscode(targetFormat, quality.roundToInt()) },
                modifier = Modifier.testTag("confirm_transcode_button")
            ) {
                Text("Convert")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
