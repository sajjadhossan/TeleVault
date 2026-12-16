package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.VaultDestinationMode
import com.example.data.model.SyncStatus
import com.example.data.model.UiState
import com.example.data.model.formatFileSize
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOutFromVault
import com.example.ui.components.StorageCleanerCard
import com.example.ui.components.StorageBreakdownChartCard
import com.example.ui.components.TelegramDocumentSyncCard
import com.example.ui.theme.AmberAudio
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSync
import com.example.viewmodel.VaultViewModel

@Composable
fun TelegramCloudScreen(
    viewModel: VaultViewModel,
    onNavigateToCloudFileManager: (() -> Unit)? = null,
    onNavigateToTrashBin: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val account = viewModel.telegramAccount
    val filesState by viewModel.filesState.collectAsStateWithLifecycle()
    val activitiesState by viewModel.activitiesState.collectAsStateWithLifecycle()
    val securityPrefs by viewModel.securityPrefs.collectAsStateWithLifecycle()
    val googleEmail by viewModel.googleCloudEmail.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.uploadProgressByPath.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val activeSessions by viewModel.activeSessions.collectAsStateWithLifecycle()
    val isLoadingSessions by viewModel.isLoadingSessions.collectAsStateWithLifecycle()
    val inactiveSessionTtlDays by viewModel.inactiveSessionTtlDays.collectAsStateWithLifecycle()
    val syncQueueSummary by viewModel.syncQueueSummary.collectAsStateWithLifecycle()
    val isRestoringCloud by viewModel.isRestoringCloud.collectAsStateWithLifecycle()
    val lastRestoreSummary by viewModel.lastRestoreSummary.collectAsStateWithLifecycle()

    val syncedCount = syncQueueSummary.syncedCount
    val pendingCount = syncQueueSummary.pendingCount + syncQueueSummary.failedCount
    val activities = (activitiesState as? UiState.Success)?.data.orEmpty()

    var pinDraft by remember { mutableStateOf("") }
    var googleAuthBusy by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("telegram_cloud_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        val isPrivateGroupMode = securityPrefs.vaultDestinationMode == VaultDestinationMode.PRIVATE_GROUP
        val activeDestinationLabel = if (isPrivateGroupMode) {
            securityPrefs.privateVaultChatTitle
        } else {
            "Saved Messages"
        }

        Column {
            Text(stringResource(R.string.cloud_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Connected to $activeDestinationLabel • Auto-Backup & 2GB+ Auto-Split Drive",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (onNavigateToCloudFileManager != null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ElectricCyan.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToCloudFileManager() }
                    .testTag("open_cloud_file_manager_banner")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ElectricCyan.copy(alpha = 0.2f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.CloudSync, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(22.dp))
                            }
                        }
                        Column {
                            Text(
                                text = "Offline Cloud File Manager",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Folders, local caching & swipe actions",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = onNavigateToCloudFileManager,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Open")
                    }
                }
            }
        }

        if (onNavigateToTrashBin != null) {
            val trashFiles by viewModel.trashFiles.collectAsStateWithLifecycle()
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.15f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToTrashBin() }
                    .testTag("open_trash_bin_banner")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.2f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(22.dp))
                            }
                        }
                        Column {
                            Text(
                                text = "Telegram Cloud Trash Bin",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${trashFiles.size} item(s) • Restore or permanent delete",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = onNavigateToTrashBin,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Trash")
                    }
                }
            }
        }

        // 1. Connected Telegram Account & Auto-Backup Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = ElectricCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Telegram Drive Account",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Surface(
                        color = EmeraldSync.copy(alpha = 0.16f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = connectionState.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSync,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Surface(
                    color = EmeraldSync.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldSync,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = account.displayName + (account.username?.let { " ($it)" } ?: ""),
                                style = MaterialTheme.typography.titleSmall,
                                color = EmeraldSync
                            )
                        }
                        Text(
                            text = "Phone: ${account.maskedPhone} • Target: $activeDestinationLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = buildString {
                                append("$syncedCount synced • ${syncQueueSummary.pendingCount} queued")
                                if (syncQueueSummary.failedCount > 0) {
                                    append(" • ${syncQueueSummary.failedCount} failed")
                                }
                                if (syncQueueSummary.chunkedFilesCount > 0) {
                                    append(" • ${syncQueueSummary.chunkedFilesCount} multi-part")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!syncQueueSummary.lastError.isNullOrBlank()) {
                            Text(
                                text = "Last error: ${syncQueueSummary.lastError}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                // Dedicated Private Vault Group vs Saved Messages Selector
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Groups,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.vault_destination_title),
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            if (isPrivateGroupMode) {
                                Surface(
                                    color = ElectricCyan.copy(alpha = 0.16f),
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = if (securityPrefs.privateVaultChatId != null) "GROUP READY" else "AUTO-SETUP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = isPrivateGroupMode,
                                onClick = { viewModel.setVaultDestinationMode(VaultDestinationMode.PRIVATE_GROUP) },
                                label = { Text("Private Group") },
                                modifier = Modifier.testTag("destination_private_group_chip")
                            )
                            FilterChip(
                                selected = !isPrivateGroupMode,
                                onClick = { viewModel.setVaultDestinationMode(VaultDestinationMode.SAVED_MESSAGES) },
                                label = { Text("Saved Messages") },
                                modifier = Modifier.testTag("destination_saved_messages_chip")
                            )
                        }

                        Text(
                            text = if (isPrivateGroupMode) {
                                "Files back up cleanly into folder-based Forum Topics inside your private supergroup (${securityPrefs.privateVaultChatTitle}) without cluttering Saved Messages."
                            } else {
                                "Files back up directly into your Telegram Saved Messages chat."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (isPrivateGroupMode) {
                            OutlinedButton(
                                onClick = { viewModel.setupOrRefreshPrivateVaultGroup() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("setup_private_vault_group_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (securityPrefs.privateVaultChatId != null) {
                                        "Verify Private Forum Group (${securityPrefs.privateVaultChatTitle})"
                                    } else {
                                        "Create / Connect Private Forum Group"
                                    }
                                )
                            }
                        }
                    }
                }

                // 2GB+ Auto-Split & SHA-256 Merge Status Pill
                Surface(
                    color = ElectricCyan.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auto_chunking_status_card")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Splitscreen,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.chunking_feature_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricCyan
                            )
                            Text(
                                text = stringResource(R.string.chunking_feature_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Auto-Backup Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-Backup to Telegram",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Automatically upload every added, scanned, or converted file to $activeDestinationLabel.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = securityPrefs.autoBackupToTelegram,
                        onCheckedChange = { viewModel.setAutoBackupToTelegram(it) },
                        modifier = Modifier.testTag("auto_backup_telegram_switch")
                    )
                }

                if (uploadProgress.isNotEmpty()) {
                    val avgProgress = uploadProgress.values.average().toFloat().coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Uploading ${uploadProgress.size} file(s) to $activeDestinationLabel… ${(avgProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                        LinearProgressIndicator(
                            progress = { avgProgress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { viewModel.syncAllPendingToTelegram() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cloud_sync_all_button")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Backup Pending ($pendingCount)")
                    }
                    OutlinedButton(
                        onClick = { viewModel.logOutTelegram() },
                        modifier = Modifier.testTag("telegram_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Log Out")
                    }
                }
                if (syncQueueSummary.failedCount > 0) {
                    OutlinedButton(
                        onClick = { viewModel.retryFailedUploads() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("retry_failed_uploads_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry ${syncQueueSummary.failedCount} Failed Upload(s)")
                    }
                }
            }
        }

        // 1A. Two-Way Cloud Sync & New-Phone Auto-Restore Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("two_way_cloud_restore_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, tint = EmeraldSync)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.cloud_restore_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Surface(
                        color = EmeraldSync.copy(alpha = 0.16f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = "AUTO-SYNC",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSync,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.cloud_restore_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                lastRestoreSummary?.let { summary ->
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                }

                Button(
                    onClick = { viewModel.restoreFromTelegramCloud(silentIfEmpty = false) },
                    enabled = !isRestoringCloud,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("restore_from_telegram_cloud_button")
                ) {
                    if (isRestoringCloud) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Scanning Telegram Cloud…")
                    } else {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.cloud_restore_button))
                    }
                }
            }
        }

        // 1B. Telegram Document Cloud Sync (WorkManager + TDLib)
        TelegramDocumentSyncCard(viewModel = viewModel)

        // 1C. Cloud-Only Storage Optimizer & Cleaner (Task 5)
        StorageCleanerCard(viewModel = viewModel)

        // 1D. Storage Breakdown Chart by File Types (Images, Docs, Videos, etc.)
        val allFiles = (filesState as? UiState.Success)?.data.orEmpty()
        StorageBreakdownChartCard(
            files = allFiles,
            initialCloudOnlyScope = true,
            title = "Cloud Storage Breakdown",
            subtitle = "Visual distribution across images, docs, videos & media",
            onCategorySelected = {
                onNavigateToCloudFileManager?.invoke()
            }
        )

        // 1E. Active Telegram Sessions Management Card (TDLib GetActiveSessions / TerminateSession)
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Devices, contentDescription = null, tint = ElectricCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Active Telegram Sessions", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Encrypted local DB • Auto-expire after $inactiveSessionTtlDays days",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = { viewModel.refreshTelegramSessions() },
                        enabled = !isLoadingSessions,
                        modifier = Modifier.testTag("refresh_sessions_button")
                    ) {
                        if (isLoadingSessions) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh active sessions")
                        }
                    }
                }

                if (activeSessions.isEmpty()) {
                    Text(
                        text = if (isLoadingSessions) "Loading active Telegram devices…" else "Tap refresh to view devices signed into your Telegram account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    activeSessions.take(6).forEach { session ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = session.deviceModel,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (session.isCurrent) {
                                            Surface(
                                                color = EmeraldSync.copy(alpha = 0.18f),
                                                shape = CircleShape
                                            ) {
                                                Text(
                                                    text = "THIS DEVICE",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EmeraldSync,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${session.applicationName} • ${session.platform}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = listOf(session.location, session.ipAddress)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!session.isCurrent) {
                                    IconButton(
                                        onClick = { viewModel.terminateTelegramSession(session.id) },
                                        modifier = Modifier.testTag("terminate_session_${session.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Terminate session ${session.deviceModel}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (activeSessions.any { !it.isCurrent }) {
                        OutlinedButton(
                            onClick = { viewModel.terminateAllOtherTelegramSessions() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("terminate_all_other_sessions_button")
                        ) {
                            Text("Terminate All Other Sessions")
                        }
                    }
                }
            }
        }

        // 2. Optional Google Cloud Multi-Device Metadata Sync
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, tint = ElectricCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Multi-Device Index Sync", style = MaterialTheme.typography.titleMedium)
                    }
                    Surface(
                        color = if (googleEmail != null) EmeraldSync.copy(alpha = 0.16f) else AmberAudio.copy(alpha = 0.16f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = if (googleEmail != null) "ACTIVE" else "OPTIONAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (googleEmail != null) EmeraldSync else AmberAudio,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                if (googleEmail != null) {
                    Text(
                        text = "Firestore folder index synced via $googleEmail.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            signOutFromVault(
                                credentialManager = credentialManager,
                                scope = scope,
                                onSignOutComplete = {
                                    viewModel.showMessage("Disconnected Google Cloud metadata sync.")
                                }
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("disconnect_google_sync_button")
                    ) {
                        Text("Disconnect Google Index Sync")
                    }
                } else {
                    Text(
                        text = "Optional: Connect Google to also sync folder structure and search metadata across devices via Firestore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            googleAuthBusy = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    googleAuthBusy = false
                                    viewModel.onGoogleCloudLinked()
                                },
                                onAuthError = { err ->
                                    googleAuthBusy = false
                                    viewModel.showMessage(err)
                                },
                                onAuthCancelled = {
                                    googleAuthBusy = false
                                },
                                scope = scope
                            )
                        },
                        enabled = !googleAuthBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("connect_google_sync_button")
                    ) {
                        Text(if (googleAuthBusy) "Connecting Google…" else stringResource(R.string.auth_google_sign_in))
                    }
                }
            }
        }

        // 3. Secure Offline Access & PIN Lock
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = EmeraldSync)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.offline_lock_title), style = MaterialTheme.typography.titleMedium)
                    }
                    Switch(
                        checked = securityPrefs.offlineLockEnabled,
                        onCheckedChange = { enabled ->
                            if (!enabled) {
                                viewModel.configureOfflinePin("", false)
                            } else if (pinDraft.length == 4) {
                                viewModel.configureOfflinePin(pinDraft, true)
                                pinDraft = ""
                            } else {
                                viewModel.showMessage("Enter a 4-digit PIN below first to enable offline lock.")
                            }
                        },
                        modifier = Modifier.testTag("offline_lock_switch")
                    )
                }

                Text(
                    text = "Offline files are cached in Room & encrypted on demand via Android KeyStore AES-256-GCM. Add a 4-digit PIN to guard offline access.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = pinDraft,
                        onValueChange = { pinDraft = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("4-Digit Vault PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("configure_offline_pin_input")
                    )
                    Button(
                        onClick = {
                            viewModel.configureOfflinePin(pinDraft, true)
                            pinDraft = ""
                        },
                        enabled = pinDraft.length == 4,
                        modifier = Modifier.testTag("save_offline_pin_button")
                    ) {
                        Text("Set PIN")
                    }
                }

                if (securityPrefs.offlineLockEnabled) {
                    OutlinedButton(
                        onClick = { viewModel.lockVaultNow() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Lock Vault Now")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Biometric Unlock (Fingerprint / Face)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Guards Secret Vault folders and private files with hardware biometric security.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = securityPrefs.biometricLockEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.toggleBiometricLock(enabled)
                        },
                        modifier = Modifier.testTag("biometric_lock_switch")
                    )
                }
            }
        }

        // 4. Appearance Theme Controls
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Material 3 Theme", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = securityPrefs.darkThemeOverride == null,
                        onClick = { viewModel.setDarkThemeOverride(null) },
                        label = { Text("System") }
                    )
                    FilterChip(
                        selected = securityPrefs.darkThemeOverride == true,
                        onClick = { viewModel.setDarkThemeOverride(true) },
                        label = { Text("Midnight Dark") }
                    )
                    FilterChip(
                        selected = securityPrefs.darkThemeOverride == false,
                        onClick = { viewModel.setDarkThemeOverride(false) },
                        label = { Text("Ice Light") }
                    )
                }
            }
        }

        // 5. Real-Time Backup & Sync Activity Log
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CloudDone, contentDescription = null, tint = ElectricCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Telegram Backup Activity (${activities.size})", style = MaterialTheme.typography.titleMedium)
                }

                if (activities.isEmpty()) {
                    Text(
                        text = "No backup events recorded yet. Add a file, scan a document, or convert a file to trigger automatic Telegram backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    activities.take(12).forEach { act ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = act.activityAction.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = ElectricCyan
                                    )
                                    Text(
                                        text = act.summary,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (act.bytesProcessed > 0) {
                                    Text(
                                        text = formatFileSize(act.bytesProcessed),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
