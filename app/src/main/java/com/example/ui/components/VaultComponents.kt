package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoDelete
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FileCategory
import com.example.data.model.FolderAccent
import com.example.data.model.SyncStatus
import com.example.data.model.VaultFile
import com.example.data.model.VaultFolder
import com.example.data.model.formatFileSize
import com.example.ui.theme.AmberAudio
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CoralPdf
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.VioletVideo

fun categoryColor(category: FileCategory): Color = when (category) {
    FileCategory.PHOTO -> ElectricCyan
    FileCategory.VIDEO -> VioletVideo
    FileCategory.AUDIO -> AmberAudio
    FileCategory.PDF -> CoralPdf
    FileCategory.EXCEL -> EmeraldSync
    FileCategory.DOCUMENT -> CobaltBlue
    FileCategory.OTHER -> Color(0xFF7B93AD)
}

fun categoryIcon(category: FileCategory): ImageVector = when (category) {
    FileCategory.PHOTO -> Icons.Default.Image
    FileCategory.VIDEO -> Icons.Default.VideoFile
    FileCategory.AUDIO -> Icons.Default.AudioFile
    FileCategory.PDF -> Icons.Default.PictureAsPdf
    FileCategory.EXCEL -> Icons.Default.TableChart
    FileCategory.DOCUMENT -> Icons.Default.Description
    FileCategory.OTHER -> Icons.AutoMirrored.Filled.InsertDriveFile
}

fun folderAccentColor(raw: String): Color = when (FolderAccent.fromRaw(raw)) {
    FolderAccent.CYAN -> ElectricCyan
    FolderAccent.COBALT -> CobaltBlue
    FolderAccent.EMERALD -> EmeraldSync
    FolderAccent.AMBER -> AmberAudio
    FolderAccent.VIOLET -> VioletVideo
    FolderAccent.CORAL -> CoralPdf
}

@Composable
fun VaultFolderCard(
    folder: VaultFolder,
    fileCount: Int,
    onClick: () -> Unit,
    onBindTopic: (() -> Unit)? = null,
    backedUpCount: Int? = null,
    isAutoBackupEnabled: Boolean = false,
    isAutoDeleteEnabled: Boolean = false,
    onToggleAutoBackup: ((Boolean) -> Unit)? = null,
    onToggleAutoDelete: ((Boolean) -> Unit)? = null,
    onBackupNow: (() -> Unit)? = null,
    onFreeSpaceNow: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accent = folderAccentColor(folder.folderColor)
    var showMenu by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("folder_card_${folder.name}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (folder.isHidden) Icons.Default.VisibilityOff else Icons.Default.Folder,
                        contentDescription = folder.name,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.14f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = "$fileCount files",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier
                                .size(28.dp)
                                .testTag("folder_menu_btn_${folder.name}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Folder Options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            // 1. Auto-Backup Toggle
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("Auto-Backup to Cloud", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = if (isAutoBackupEnabled) "Syncs to Telegram automatically" else "Tap to enable auto-backup",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.CloudSync,
                                        contentDescription = null,
                                        tint = if (isAutoBackupEnabled) ElectricCyan else MaterialTheme.colorScheme.outline
                                    )
                                },
                                trailingIcon = {
                                    Switch(
                                        checked = isAutoBackupEnabled,
                                        onCheckedChange = {
                                            onToggleAutoBackup?.invoke(it)
                                            showMenu = false
                                        }
                                    )
                                },
                                onClick = {
                                    onToggleAutoBackup?.invoke(!isAutoBackupEnabled)
                                    showMenu = false
                                }
                            )

                            // 2. Auto-Delete After Backup (Free Space)
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text("Auto-Delete (Free Space)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = if (isAutoDeleteEnabled) "Frees phone space after cloud backup" else "Keeps local copy on phone",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.AutoDelete,
                                        contentDescription = null,
                                        tint = if (isAutoDeleteEnabled) EmeraldSync else MaterialTheme.colorScheme.outline
                                    )
                                },
                                trailingIcon = {
                                    Switch(
                                        checked = isAutoDeleteEnabled,
                                        onCheckedChange = {
                                            onToggleAutoDelete?.invoke(it)
                                            showMenu = false
                                        }
                                    )
                                },
                                onClick = {
                                    onToggleAutoDelete?.invoke(!isAutoDeleteEnabled)
                                    showMenu = false
                                }
                            )

                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                            // 3. Backup Folder Now
                            DropdownMenuItem(
                                text = { Text("Backup This Folder Now") },
                                leadingIcon = {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, tint = ElectricCyan)
                                },
                                onClick = {
                                    onBackupNow?.invoke()
                                    showMenu = false
                                }
                            )

                            // 4. Free Local Space
                            if (backedUpCount != null && backedUpCount > 0) {
                                DropdownMenuItem(
                                    text = { Text("Free Up Local Space ($backedUpCount)") },
                                    leadingIcon = {
                                        Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    },
                                    onClick = {
                                        onFreeSpaceNow?.invoke()
                                        showMenu = false
                                    }
                                )
                            }

                            // 5. Link Telegram Topic
                            if (onBindTopic != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(if (folder.telegramTopicId != null) "Topic: ${folder.telegramTopicName ?: folder.telegramTopicId}" else "Link Telegram Topic")
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Forum, contentDescription = null, tint = ElectricCyan)
                                    },
                                    onClick = {
                                        onBindTopic()
                                        showMenu = false
                                    }
                                )
                            }

                            // 6. Detailed Cloud & Space Settings Dialog
                            DropdownMenuItem(
                                text = { Text("Folder Cloud Settings…") },
                                leadingIcon = {
                                    Icon(Icons.Default.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                },
                                onClick = {
                                    showSettingsDialog = true
                                    showMenu = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = folder.fullPath,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                if (isAutoBackupEnabled) {
                    Surface(
                        color = ElectricCyan.copy(alpha = 0.16f),
                        shape = CircleShape
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Default.CloudSync, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(11.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Auto-Sync", style = MaterialTheme.typography.labelSmall, color = ElectricCyan, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (isAutoDeleteEnabled) {
                    Surface(
                        color = EmeraldSync.copy(alpha = 0.16f),
                        shape = CircleShape
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Default.AutoDelete, contentDescription = null, tint = EmeraldSync, modifier = Modifier.size(11.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Free Space", style = MaterialTheme.typography.labelSmall, color = EmeraldSync, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (folder.isHidden) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = "Hidden",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                if (folder.isSecret) {
                    Surface(
                        color = VioletVideo.copy(alpha = 0.20f),
                        shape = CircleShape
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Secret Folder",
                                tint = VioletVideo,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Secret",
                                style = MaterialTheme.typography.labelSmall,
                                color = VioletVideo
                            )
                        }
                    }
                }
            }

            if (backedUpCount != null && fileCount > 0) {
                val isFullyBackedUp = backedUpCount >= fileCount
                val unbackedCount = fileCount - backedUpCount
                Spacer(modifier = Modifier.height(8.dp))
                val pct = (backedUpCount.toFloat() / fileCount.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { pct },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = if (isFullyBackedUp) EmeraldSync else Color(0xFFEF5350),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (isFullyBackedUp) EmeraldSync.copy(alpha = 0.16f) else Color(0xFFEF5350).copy(alpha = 0.16f),
                        shape = CircleShape
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = if (isFullyBackedUp) Icons.Default.CheckCircle else Icons.Default.Close,
                                contentDescription = if (isFullyBackedUp) "Backed Up" else "Not Backed Up",
                                tint = if (isFullyBackedUp) EmeraldSync else Color(0xFFEF5350),
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (isFullyBackedUp) "Backed Up ✔" else "$unbackedCount Not Backed ✖",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isFullyBackedUp) EmeraldSync else Color(0xFFEF5350),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = "$backedUpCount/$fileCount (${(pct * 100).toInt()}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFullyBackedUp) EmeraldSync else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isFullyBackedUp) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }

    if (showSettingsDialog) {
        FolderCloudSettingsDialog(
            folder = folder,
            fileCount = fileCount,
            backedUpCount = backedUpCount,
            isAutoBackupEnabled = isAutoBackupEnabled,
            isAutoDeleteEnabled = isAutoDeleteEnabled,
            onToggleAutoBackup = { onToggleAutoBackup?.invoke(it) },
            onToggleAutoDelete = { onToggleAutoDelete?.invoke(it) },
            onBackupNow = onBackupNow,
            onFreeSpaceNow = onFreeSpaceNow,
            onDismiss = { showSettingsDialog = false }
        )
    }
}

@Composable
fun FolderCloudSettingsDialog(
    folder: VaultFolder,
    fileCount: Int,
    backedUpCount: Int?,
    isAutoBackupEnabled: Boolean,
    isAutoDeleteEnabled: Boolean,
    onToggleAutoBackup: (Boolean) -> Unit,
    onToggleAutoDelete: (Boolean) -> Unit,
    onBackupNow: (() -> Unit)?,
    onFreeSpaceNow: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val accent = folderAccentColor(folder.folderColor)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.2f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(text = folder.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(text = folder.fullPath, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Status summary card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total Files:", style = MaterialTheme.typography.bodySmall)
                            Text("$fileCount files", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        }
                        if (backedUpCount != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Cloud Backed:", style = MaterialTheme.typography.bodySmall)
                                Text("$backedUpCount files (${if (fileCount > 0) (backedUpCount * 100 / fileCount) else 100}%)", color = EmeraldSync, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                // 1. Auto-Backup Switch Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Auto-Backup to Cloud", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Automatically uploads scanned and new files to Telegram Cloud.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = isAutoBackupEnabled,
                        onCheckedChange = onToggleAutoBackup,
                        modifier = Modifier.testTag("dialog_auto_backup_switch_${folder.name}")
                    )
                }

                // 2. Auto-Delete After Backup (Free Space) Switch Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoDelete, contentDescription = null, tint = EmeraldSync, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Auto-Delete (Free Space)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Once verified in Telegram, local file is deleted to free phone space.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = isAutoDeleteEnabled,
                        onCheckedChange = onToggleAutoDelete,
                        modifier = Modifier.testTag("dialog_auto_delete_switch_${folder.name}")
                    )
                }

                // Immediate action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onBackupNow != null) {
                        Button(
                            onClick = {
                                onBackupNow()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Backup Now", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (onFreeSpaceNow != null && backedUpCount != null && backedUpCount > 0) {
                        OutlinedButton(
                            onClick = {
                                onFreeSpaceNow()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Free Space", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@Composable
fun VaultFileRowCard(
    file: VaultFile,
    onOpen: () -> Unit,
    onSyncTelegram: () -> Unit,
    onShareTelegram: (() -> Unit)? = null,
    onToggleEncrypt: () -> Unit,
    onConvertAction: (() -> Unit)? = null,
    convertLabel: String? = null,
    onDownloadToDevice: (() -> Unit)? = null,
    onMakeCloudOnly: (() -> Unit)? = null,
    onRenameMove: () -> Unit,
    onDelete: () -> Unit,
    onToggleSecret: (() -> Unit)? = null,
    onEditTags: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val cat = file.fileCategory
    val accent = categoryColor(cat)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .testTag("file_card_${file.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIcon(cat),
                    contentDescription = cat.label,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatFileSize(file.sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val isBackedUp = file.fileSyncStatus == SyncStatus.SYNCED || !file.telegramFileId.isNullOrBlank()
                    Surface(
                        color = if (isBackedUp)
                            EmeraldSync.copy(alpha = 0.16f)
                        else
                            Color(0xFFEF5350).copy(alpha = 0.16f),
                        shape = CircleShape
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = if (isBackedUp)
                                    Icons.Default.CheckCircle else Icons.Default.Close,
                                contentDescription = if (isBackedUp) "Backed Up" else "Not Backed Up",
                                tint = if (isBackedUp)
                                    EmeraldSync else Color(0xFFEF5350),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isBackedUp) "Backed Up ✔" else "Not Backed Up ✖",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isBackedUp)
                                    EmeraldSync else Color(0xFFEF5350)
                            )
                        }
                    }
                    if (file.isCloudOnly) {
                        Surface(
                            color = CobaltBlue.copy(alpha = 0.16f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = "Cloud Only",
                                style = MaterialTheme.typography.labelSmall,
                                color = CobaltBlue,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (file.chunkCount > 1) {
                        Surface(
                            color = ElectricCyan.copy(alpha = 0.16f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = "${file.chunkCount} parts",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (file.isSecret) {
                        Surface(
                            color = VioletVideo.copy(alpha = 0.20f),
                            shape = CircleShape
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = VioletVideo,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Secret",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VioletVideo
                                )
                            }
                        }
                    }
                    if (file.encryptedLocal) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "AES-256 Encrypted Offline",
                            tint = AmberAudio,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                if (file.tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        file.tags.take(3).forEach { tag ->
                            Surface(
                                color = ElectricCyan.copy(alpha = 0.14f),
                                shape = CircleShape,
                                modifier = Modifier.clickable(enabled = onEditTags != null) { onEditTags?.invoke() }
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (file.tags.size > 3) {
                            Text(
                                text = "+${file.tags.size - 3}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (!file.contentSnippet.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = file.contentSnippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("file_menu_${file.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "File options"
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(if (file.isCloudOnly && (file.fileCategory == FileCategory.VIDEO || file.fileCategory == FileCategory.AUDIO)) "Stream from Cloud" else "Open & View") },
                        onClick = { menuExpanded = false; onOpen() }
                    )
                    if (file.isCloudOnly && onDownloadToDevice != null) {
                        DropdownMenuItem(
                            text = { Text("Download to Device") },
                            onClick = { menuExpanded = false; onDownloadToDevice() }
                        )
                    }
                    if (!file.isCloudOnly && file.fileSyncStatus == SyncStatus.SYNCED && onMakeCloudOnly != null) {
                        DropdownMenuItem(
                            text = { Text("Make Cloud-Only (Free space)") },
                            onClick = { menuExpanded = false; onMakeCloudOnly() }
                        )
                    }
                    if (!file.isCloudOnly) {
                        DropdownMenuItem(
                            text = { Text("Sync to Telegram") },
                            onClick = { menuExpanded = false; onSyncTelegram() }
                        )
                    }
                    if (onShareTelegram != null) {
                        DropdownMenuItem(
                            text = { Text("Share to Telegram Chat") },
                            onClick = { menuExpanded = false; onShareTelegram() }
                        )
                    }
                    if (onEditTags != null) {
                        DropdownMenuItem(
                            text = { Text("Edit Tags (#Label)") },
                            leadingIcon = {
                                Icon(Icons.Default.Label, contentDescription = null)
                            },
                            onClick = { menuExpanded = false; onEditTags() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(if (file.encryptedLocal) "Decrypt Offline Copy" else "Lock with AES-256") },
                        onClick = { menuExpanded = false; onToggleEncrypt() }
                    )
                    if (onToggleSecret != null) {
                        DropdownMenuItem(
                            text = { Text(if (file.isSecret) "Remove from Secret Vault" else "Move to Secret Vault") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (file.isSecret) Icons.Default.LockOpen else Icons.Default.Lock,
                                    contentDescription = null
                                )
                            },
                            onClick = { menuExpanded = false; onToggleSecret() }
                        )
                    }
                    if (onConvertAction != null && convertLabel != null) {
                        DropdownMenuItem(
                            text = { Text(convertLabel) },
                            onClick = { menuExpanded = false; onConvertAction() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Rename / Move") },
                        onClick = { menuExpanded = false; onRenameMove() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
fun CreateFolderDialog(
    currentPath: String,
    onDismiss: () -> Unit,
    onConfirm: (String, FolderAccent, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedAccent by remember { mutableStateOf(FolderAccent.CYAN) }
    var isSecret by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Vault Folder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Parent: $currentPath",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_folder_name_input")
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FolderAccent.entries.take(4).forEach { accent ->
                        FilterChip(
                            selected = selectedAccent == accent,
                            onClick = { selectedAccent = accent },
                            label = { Text(accent.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Secret Folder", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Protected by Biometric / Face Unlock",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isSecret,
                        onCheckedChange = { isSecret = it },
                        modifier = Modifier.testTag("secret_folder_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim(), selectedAccent, isSecret) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_create_folder_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun RenameMoveDialog(
    file: VaultFile,
    availableFolders: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var newName by remember { mutableStateOf(file.name) }
    var selectedFolder by remember { mutableStateOf(file.folderPath) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename or Move File") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("File Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Destination Folder", style = MaterialTheme.typography.labelMedium)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    (listOf("/") + availableFolders).distinct().take(6).forEach { path ->
                        FilterChip(
                            selected = selectedFolder == path,
                            onClick = { selectedFolder = path },
                            label = { Text(path, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (newName.isNotBlank()) onConfirm(newName.trim(), selectedFolder) },
                enabled = newName.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CreateSpreadsheetDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, List<List<String>>) -> Unit
) {
    var workbookName by remember { mutableStateOf("Expense_Sheet") }
    var csvBody by remember {
        mutableStateOf(
            "Item,Category,Amount,Status\n" +
                "Cloud Backup,Infrastructure,0,Synced\n" +
                "Document Scan,Operations,12.50,Verified\n" +
                "Quarterly Audit,Finance,245.00,Pending"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Excel Workbook (.xlsx)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = workbookName,
                    onValueChange = { workbookName = it },
                    label = { Text("Workbook Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = csvBody,
                    onValueChange = { csvBody = it },
                    label = { Text("Rows (comma-separated)") },
                    minLines = 4,
                    maxLines = 7,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rows = csvBody.lines()
                        .filter { it.isNotBlank() }
                        .map { line -> line.split(",").map { it.trim() } }
                    if (rows.isNotEmpty()) onConfirm(workbookName.trim(), rows)
                },
                enabled = workbookName.isNotBlank() && csvBody.isNotBlank(),
                modifier = Modifier.testTag("confirm_create_xlsx_button")
            ) {
                Text("Build .xlsx")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun OfflinePinLockOverlay(
    onVerifyPin: (String) -> Boolean
) {
    var pinInput by remember { mutableStateOf("") }
    var wrongPin by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Vault Locked",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text("TeleVault Offline Lock", style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Enter your 4-digit offline vault passcode to unlock encrypted files.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(18.dp))
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { raw ->
                        wrongPin = false
                        val clean = raw.filter { it.isDigit() }.take(4)
                        pinInput = clean
                        if (clean.length == 4) {
                            if (!onVerifyPin(clean)) {
                                wrongPin = true
                                pinInput = ""
                            }
                        }
                    },
                    label = { Text("4-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    isError = wrongPin,
                    supportingText = if (wrongPin) {
                        { Text("Incorrect passcode. Try again.") }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("offline_pin_unlock_input")
                )
            }
        }
    }
}
