package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.VaultFile
import com.example.data.model.formatFileSize
import com.example.data.telegram.TelegramChatTarget
import com.example.domain.DocumentPaperSize
import com.example.domain.PdfQuality
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CoralPdf
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSync
import com.example.viewmodel.VaultViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale

/**
 * Dialog to compile multiple scanned photos / images into a single clean PDF document
 * with custom quality, paper size, page numbering, and background sync to a specific Telegram chat.
 */
@Composable
fun MultiImageToPdfDialog(
    viewModel: VaultViewModel,
    initialFiles: List<VaultFile> = emptyList(),
    initialUris: List<Uri> = emptyList(),
    onDismiss: () -> Unit,
    onConverted: (VaultFile) -> Unit
) {
    val context = LocalContext.current
    val shareableChats by viewModel.shareableChats.collectAsStateWithLifecycle()
    val securityPrefs by viewModel.securityPrefs.collectAsStateWithLifecycle()

    val dateStamp = remember { SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date()) }
    var title by remember { mutableStateOf("Scanned_Doc_$dateStamp") }
    var paperSize by remember { mutableStateOf(DocumentPaperSize.A4) }
    var quality by remember { mutableStateOf(PdfQuality.STANDARD) }
    var includePageNumbers by remember { mutableStateOf(true) }
    var customFooterNote by remember { mutableStateOf("TeleVault Document Scanner") }

    // Telegram sync options
    var syncWithTelegram by remember { mutableStateOf(true) }
    var selectedChat by remember { mutableStateOf<TelegramChatTarget?>(null) }
    var customChatIdText by remember { mutableStateOf("") }
    var customTopicIdText by remember { mutableStateOf("") }
    var chatDropdownExpanded by remember { mutableStateOf(false) }

    // Selected items to merge: either VaultFiles or picked Uris
    val selectedVaultFiles = remember { mutableStateListOf<VaultFile>().apply { addAll(initialFiles) } }
    val selectedUris = remember { mutableStateListOf<Uri>().apply { addAll(initialUris) } }

    var isConverting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.loadShareableTelegramChats()
    }

    LaunchedEffect(shareableChats, securityPrefs) {
        if (selectedChat == null && shareableChats.isNotEmpty()) {
            val privateGroup = shareableChats.firstOrNull { it.chatId == securityPrefs.privateVaultChatId }
            selectedChat = privateGroup ?: shareableChats.firstOrNull()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { newUris ->
        if (newUris.isNotEmpty()) {
            selectedUris.addAll(newUris)
        }
    }

    val totalItems = selectedVaultFiles.size + selectedUris.size
    val activeChatId = selectedChat?.chatId ?: customChatIdText.toLongOrNull() ?: securityPrefs.privateVaultChatId ?: 0L
    val activeChatTitle = selectedChat?.title ?: if (customChatIdText.isNotBlank()) "Chat $customChatIdText" else "Saved Messages"
    val activeTopicId = customTopicIdText.toIntOrNull()

    AlertDialog(
        onDismissRequest = { if (!isConverting) onDismiss() },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("multi_image_to_pdf_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = CoralPdf.copy(alpha = 0.16f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = CoralPdf,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "Merge Images to Single PDF",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$totalItems scanned page(s) ready to compile",
                        style = MaterialTheme.typography.labelSmall,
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
                // Section 1: Page Carousel / Reordering
                Surface(
                    shape = RoundedCornerShape(14.dp),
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
                                text = "Pages in PDF ($totalItems)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = CobaltBlue
                            )
                            Text(
                                text = "Use ◀ ▶ to reorder",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (totalItems == 0) {
                            Text(
                                text = "No images selected yet. Tap 'Add Images' below.",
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
                                // 1. Vault files in queue
                                selectedVaultFiles.forEachIndexed { idx, vf ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.width(95.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "Page ${idx + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = ElectricCyan
                                            )
                                            Text(
                                                text = vf.name.take(12),
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                if (idx > 0) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = "Move Left",
                                                        modifier = Modifier
                                                            .size(18.dp)
                                                            .clickable {
                                                                Collections.swap(selectedVaultFiles, idx, idx - 1)
                                                            }
                                                    )
                                                } else {
                                                    Spacer(modifier = Modifier.size(18.dp))
                                                }
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Remove",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .clickable { selectedVaultFiles.removeAt(idx) }
                                                )
                                                if (idx < selectedVaultFiles.size - 1) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                        contentDescription = "Move Right",
                                                        modifier = Modifier
                                                            .size(18.dp)
                                                            .clickable {
                                                                Collections.swap(selectedVaultFiles, idx, idx + 1)
                                                            }
                                                    )
                                                } else {
                                                    Spacer(modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }

                                // 2. Picked Uris in queue
                                selectedUris.forEachIndexed { idx, uri ->
                                    val pageNum = selectedVaultFiles.size + idx + 1
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.width(95.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "Page $pageNum",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldSync
                                            )
                                            AsyncImage(
                                                model = uri,
                                                contentDescription = "Scanned Page",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(60.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                if (idx > 0) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = "Move Left",
                                                        modifier = Modifier
                                                            .size(18.dp)
                                                            .clickable {
                                                                Collections.swap(selectedUris, idx, idx - 1)
                                                            }
                                                    )
                                                } else {
                                                    Spacer(modifier = Modifier.size(18.dp))
                                                }
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Remove",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .clickable { selectedUris.removeAt(idx) }
                                                )
                                                if (idx < selectedUris.size - 1) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                        contentDescription = "Move Right",
                                                        modifier = Modifier
                                                            .size(18.dp)
                                                            .clickable {
                                                                Collections.swap(selectedUris, idx, idx + 1)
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
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add More Scans from Gallery", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                // Section 2: PDF Title
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("PDF Document Title") },
                    leadingIcon = { Icon(Icons.Default.Description, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("multi_image_pdf_title_input")
                )

                // Section 3: Paper Dimensions
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Paper Dimensions:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DocumentPaperSize.entries.forEach { pSize ->
                            FilterChip(
                                selected = paperSize == pSize,
                                onClick = { paperSize = pSize },
                                label = { Text(pSize.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                // Section 4: Quality Preset
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Quality & Compression:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PdfQuality.entries.forEach { q ->
                            FilterChip(
                                selected = quality == q,
                                onClick = { quality = q },
                                label = { Text(q.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                // Section 5: Header/Footer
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
                    value = customFooterNote,
                    onValueChange = { customFooterNote = it },
                    label = { Text("Footer Watermark Note (Optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Section 6: Telegram Cloud Sync
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CloudSync, contentDescription = null, tint = EmeraldSync, modifier = Modifier.size(20.dp))
                                Column {
                                    Text(
                                        text = "Sync to Telegram Cloud",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Immediately backup compiled PDF via WorkManager",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = syncWithTelegram,
                                onCheckedChange = { syncWithTelegram = it },
                                modifier = Modifier.testTag("multi_image_pdf_sync_switch")
                            )
                        }

                        AnimatedVisibility(visible = syncWithTelegram) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Target Telegram Chat",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )

                                Box(modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { chatDropdownExpanded = true },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("multi_image_pdf_chat_selector")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = selectedChat?.title ?: if (customChatIdText.isNotBlank()) "Chat ID: $customChatIdText" else "Saved Messages",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = chatDropdownExpanded,
                                        onDismissRequest = { chatDropdownExpanded = false }
                                    ) {
                                        if (shareableChats.isEmpty()) {
                                            DropdownMenuItem(
                                                text = { Text("Saved Messages (Default)") },
                                                onClick = {
                                                    selectedChat = null
                                                    chatDropdownExpanded = false
                                                }
                                            )
                                        } else {
                                            shareableChats.forEach { chat ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Column {
                                                            Text(chat.title, fontWeight = FontWeight.SemiBold)
                                                            Text(
                                                                "${chat.typeLabel} • ${chat.chatId}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    },
                                                    onClick = {
                                                        selectedChat = chat
                                                        customChatIdText = ""
                                                        chatDropdownExpanded = false
                                                    }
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
        },
        confirmButton = {
            Button(
                onClick = {
                    if (totalItems == 0 || isConverting) return@Button
                    isConverting = true

                    // If we have selected vault files and no uris, call convertVaultImagesToPdf
                    if (selectedVaultFiles.isNotEmpty() && selectedUris.isEmpty()) {
                        viewModel.convertVaultImagesToPdf(
                            vaultFiles = selectedVaultFiles.toList(),
                            title = title,
                            quality = quality,
                            paperSize = paperSize,
                            includePageNumbers = includePageNumbers,
                            customFooterNote = customFooterNote.ifBlank { null },
                            targetTelegramChatId = if (syncWithTelegram) activeChatId else null,
                            forumTopicId = if (syncWithTelegram) activeTopicId else null,
                            chatTitle = if (syncWithTelegram) activeChatTitle else null,
                            syncWithTelegram = syncWithTelegram
                        ) { saved ->
                            isConverting = false
                            onConverted(saved)
                            onDismiss()
                        }
                    } else {
                        // Mix of Uris and Vault files: resolve files and call convertImageUrisToPdf / convertMultipleImagesToPdf
                        val urisToProcess = selectedUris.toMutableList()
                        // Add URIs of vault files if present
                        selectedVaultFiles.forEach { vf ->
                            vf.localUri?.let { urisToProcess.add(Uri.parse(it)) }
                        }

                        viewModel.convertImageUrisToPdf(
                            context = context,
                            uris = urisToProcess,
                            title = title,
                            quality = quality,
                            paperSize = paperSize,
                            includePageNumbers = includePageNumbers,
                            customFooterNote = customFooterNote.ifBlank { null },
                            targetTelegramChatId = if (syncWithTelegram) activeChatId else null,
                            forumTopicId = if (syncWithTelegram) activeTopicId else null,
                            chatTitle = if (syncWithTelegram) activeChatTitle else null,
                            syncWithTelegram = syncWithTelegram
                        ) { saved ->
                            isConverting = false
                            onConverted(saved)
                            onDismiss()
                        }
                    }
                },
                enabled = totalItems > 0 && !isConverting,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("multi_image_pdf_convert_button")
            ) {
                if (isConverting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Converting & Syncing…")
                } else {
                    Icon(
                        imageVector = if (syncWithTelegram) Icons.Default.CloudSync else Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (syncWithTelegram) "Convert & Sync ($totalItems)" else "Convert ($totalItems)"
                    )
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isConverting,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
