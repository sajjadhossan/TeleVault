package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.default.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.VaultFolder
import com.example.ui.theme.ElectricCyan
import com.example.viewmodel.VaultViewModel

fun categoryColor(category: String): Color {
    return when (category.lowercase()) {
        "images", "image", "photo" -> Color(0xFF4CAF50)
        "documents", "document", "pdf" -> Color(0xFF2196F3)
        "videos", "video", "media" -> Color(0xFFFF9800)
        "audio", "music" -> Color(0xFFE91E63)
        "archives", "zip" -> Color(0xFF9C27B0)
        else -> Color(0xFF607D8B)
    }
}

fun categoryColor(category: com.example.data.model.FileCategory): Color {
    return categoryColor(category.name)
}

fun categoryIcon(category: String): ImageVector {
    return when (category.lowercase()) {
        "images", "image", "photo" -> Icons.Default.Image
        "documents", "document", "pdf" -> Icons.Default.Description
        "videos", "video", "media" -> Icons.Default.Movie
        "audio", "music" -> Icons.Default.MusicNote
        "archives", "zip" -> Icons.Default.FolderZip
        else -> Icons.Default.InsertDriveFile
    }
}

fun categoryIcon(category: com.example.data.model.FileCategory): ImageVector {
    return categoryIcon(category.name)
}

@Composable
fun OfflinePinLockOverlay(
    isLocked: Boolean,
    onUnlockWithPin: (String) -> Unit,
    onBiometricRequested: () -> Unit
) {
    if (!isLocked) return

    var pinInput by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.92f))
            .zIndex(100f),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.850f)
                .padding(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Locked",
                    tint = ElectricCyan,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "TeleVault Secure Locked",
                    style = MaterialTheme.colorScheme.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Enter your 4-digit PIN or use Biometric unlock",
                    style = MaterialTheme.colorScheme.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(20.dp))
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 4) pinInput = it },
                    label = { Text("Secure PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = { onUnlockWithPin(pinInput) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Unlock Vault")
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onBiometricRequested,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Use Biometrics")
                }
            }
        }
    }
}

@Composable
fun FolderCloudSettingsDialog(
    folder: VaultFolder,
    autoBackupEnabled: Boolean,
    autoDeleteEnabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (Boolean, Boolean) -> Unit
) {
    var backup by remember { mutableStateOf(autoBackupEnabled) }
    var delete by remember { mutableStateOf(autoDeleteEnabled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Folder Settings: ${folder.name}") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("Configure automatic cloud sync and storage cleanup for this folder.")
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Auto-backup to Telegram")
                    Switch(checked = backup, onCheckedChange = { backup = it })
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Delete local after backup")
                    Switch(checked = delete, onCheckedChange = { delete = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(backup, delete) }) {
                Text("Save")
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
fun StorageCleanerCard(
    deviceFreeBytes: Long,
    totalBytes: Long,
    onCleanClicked: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Storage, contentDescription = null, tint = ElectricCyan)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Device Storage Optimizer", fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onCleanClicked) {
                    Text("Clean Now")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { 0.65f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = ElectricCyan
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Telegram Cloud has freed up space on your device.",
                style = MaterialTheme.colorScheme.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun StorageCleanerCard(
    viewModel: VaultViewModel,
    deviceFreeBytes: Long,
    totalBytes: Long,
    onCleanClicked: () -> Unit
) {
    StorageCleanerCard(deviceFreeBytes = deviceFreeBytes, totalBytes = totalBytes, onCleanClicked = onCleanClicked)
}

@Composable
fun StorageCleanerCard(
    viewModel: VaultViewModel
) {
    StorageCleanerCard(deviceFreeBytes = 0L, totalBytes = 100L, onCleanClicked = {})
}
