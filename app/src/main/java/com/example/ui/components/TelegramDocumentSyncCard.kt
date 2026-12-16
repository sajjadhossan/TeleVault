package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import com.example.R
import com.example.data.model.formatFileSize
import com.example.data.sync.TelegramCloudDocumentSyncWorker
import com.example.data.sync.TelegramSyncState
import com.example.data.telegram.TelegramChatTarget
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSync
import com.example.viewmodel.VaultViewModel

@Composable
fun TelegramDocumentSyncCard(
    viewModel: VaultViewModel,
    modifier: Modifier = Modifier,
    initialFolderPath: String = "/Scans"
) {
    val shareableChats by viewModel.shareableChats.collectAsStateWithLifecycle()
    val securityPrefs by viewModel.securityPrefs.collectAsStateWithLifecycle()
    val workInfo by viewModel.documentSyncWorkInfo.collectAsStateWithLifecycle()
    val syncServiceState by viewModel.telegramSyncServiceState.collectAsStateWithLifecycle()

    var selectedChat by remember { mutableStateOf<TelegramChatTarget?>(null) }
    var customChatIdText by remember { mutableStateOf("") }
    var customTopicIdText by remember { mutableStateOf("") }
    var folderPathText by remember { mutableStateOf(initialFolderPath) }
    var forceResync by remember { mutableStateOf(false) }
    var requireWifi by remember { mutableStateOf(true) }
    var intervalHours by remember { mutableStateOf(6L) }
    var chatDropdownExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.loadShareableTelegramChats()
    }

    // Auto-select private vault group or saved messages if available
    LaunchedEffect(shareableChats, securityPrefs) {
        if (selectedChat == null && shareableChats.isNotEmpty()) {
            val privateGroup = shareableChats.firstOrNull { it.chatId == securityPrefs.privateVaultChatId }
            selectedChat = privateGroup ?: shareableChats.firstOrNull()
        }
    }

    val activeChatId: Long = selectedChat?.chatId ?: customChatIdText.toLongOrNull() ?: 0L
    val activeChatTitle: String = selectedChat?.title ?: if (customChatIdText.isNotBlank()) "Chat $customChatIdText" else "Saved Messages"
    val activeTopicId: Int? = customTopicIdText.toIntOrNull()

    val isWorkRunning = workInfo?.state == WorkInfo.State.RUNNING
    val isWorkEnqueued = workInfo?.state == WorkInfo.State.ENQUEUED
    val isWorkFinished = workInfo?.state?.isFinished == true

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("telegram_doc_sync_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudSync,
                        contentDescription = "Document Sync",
                        tint = ElectricCyan
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.doc_sync_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "WorkManager + TDLib Integration",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = if (isWorkRunning) ElectricCyan.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isWorkRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(10.dp),
                                strokeWidth = 1.5.dp,
                                color = ElectricCyan
                            )
                        }
                        Text(
                            text = when (workInfo?.state) {
                                WorkInfo.State.RUNNING -> "RUNNING"
                                WorkInfo.State.ENQUEUED -> "QUEUED"
                                WorkInfo.State.SUCCEEDED -> "SYNCED"
                                WorkInfo.State.FAILED -> "FAILED"
                                WorkInfo.State.CANCELLED -> "CANCELLED"
                                else -> "IDLE"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isWorkRunning) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.doc_sync_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Chat Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Target Telegram Cloud Chat",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { chatDropdownExpanded = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("doc_sync_chat_dropdown"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedChat?.title ?: if (customChatIdText.isNotBlank()) "Chat ID: $customChatIdText" else "Select Telegram Chat",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                selectedChat?.let {
                                    Text(
                                        text = "${it.typeLabel} • ID: ${it.chatId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Select Chat")
                        }
                    }

                    DropdownMenu(
                        expanded = chatDropdownExpanded,
                        onDismissRequest = { chatDropdownExpanded = false }
                    ) {
                        if (shareableChats.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("No Telegram chats loaded") },
                                onClick = {
                                    chatDropdownExpanded = false
                                    viewModel.loadShareableTelegramChats()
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

            // Folder & Resync options
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = folderPathText,
                    onValueChange = { folderPathText = it },
                    label = { Text("Folder Path", style = MaterialTheme.typography.labelSmall) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )

                OutlinedTextField(
                    value = customTopicIdText,
                    onValueChange = { customTopicIdText = it.filter { char -> char.isDigit() } },
                    label = { Text("Topic ID (Optional)", style = MaterialTheme.typography.labelSmall) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Force Re-sync All Documents",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Re-upload documents even if already synced",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = forceResync,
                    onCheckedChange = { forceResync = it },
                    modifier = Modifier.testTag("force_resync_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Wi-Fi Only Backup",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Restrict periodic background backups to unmetered Wi-Fi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = requireWifi,
                    onCheckedChange = { requireWifi = it },
                    modifier = Modifier.testTag("wifi_only_backup_switch")
                )
            }

            // Frequency selector
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Backup Interval Frequency",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(3L to "3h", 6L to "6h", 12L to "12h", 24L to "24h").forEach { (hours, label) ->
                        FilterChip(
                            selected = intervalHours == hours,
                            onClick = { intervalHours = hours },
                            label = { Text(label) },
                            modifier = Modifier.testTag("interval_chip_${hours}h")
                        )
                    }
                }
            }

            // Live WorkManager Progress
            AnimatedVisibility(visible = isWorkRunning || isWorkEnqueued || (workInfo != null && isWorkFinished)) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val progressData = workInfo?.progress
                        val outputData = workInfo?.outputData
                        val total = progressData?.getInt(TelegramCloudDocumentSyncWorker.KEY_TOTAL_COUNT, 0)
                            ?: outputData?.getInt(TelegramCloudDocumentSyncWorker.KEY_TOTAL_COUNT, 0) ?: 0
                        val synced = progressData?.getInt(TelegramCloudDocumentSyncWorker.KEY_SYNCED_COUNT, 0)
                            ?: outputData?.getInt(TelegramCloudDocumentSyncWorker.KEY_SYNCED_COUNT, 0) ?: 0
                        val failed = progressData?.getInt(TelegramCloudDocumentSyncWorker.KEY_FAILED_COUNT, 0)
                            ?: outputData?.getInt(TelegramCloudDocumentSyncWorker.KEY_FAILED_COUNT, 0) ?: 0
                        val currentFile = progressData?.getString(TelegramCloudDocumentSyncWorker.KEY_CURRENT_FILE)
                        val totalBytes = outputData?.getLong(TelegramCloudDocumentSyncWorker.KEY_TOTAL_BYTES, 0L) ?: 0L
                        val errorMsg = outputData?.getString(TelegramCloudDocumentSyncWorker.KEY_ERROR_MESSAGE)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when (workInfo?.state) {
                                    WorkInfo.State.RUNNING -> "Syncing in background ($synced/$total)…"
                                    WorkInfo.State.ENQUEUED -> "Sync enqueued, waiting for network…"
                                    WorkInfo.State.SUCCEEDED -> "Sync Complete! ($synced/$total documents)"
                                    WorkInfo.State.FAILED -> "Sync Failed"
                                    WorkInfo.State.CANCELLED -> "Sync Cancelled"
                                    else -> "Idle"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = when (workInfo?.state) {
                                    WorkInfo.State.SUCCEEDED -> EmeraldSync
                                    WorkInfo.State.FAILED -> MaterialTheme.colorScheme.error
                                    else -> ElectricCyan
                                }
                            )

                            if (totalBytes > 0L) {
                                Text(
                                    text = formatFileSize(totalBytes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (isWorkRunning) {
                            LinearProgressIndicator(
                                progress = {
                                    if (total > 0) (synced.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("doc_sync_progress_bar")
                            )
                            if (!currentFile.isNullOrBlank()) {
                                Text(
                                    text = "Current: $currentFile",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!errorMsg.isNullOrBlank()) {
                            Text(
                                text = "Error: $errorMsg",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            if (syncServiceState !is TelegramSyncState.Idle) {
                Surface(
                    color = when (syncServiceState) {
                        is TelegramSyncState.Success -> EmeraldSync.copy(alpha = 0.12f)
                        is TelegramSyncState.Error -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                        else -> ElectricCyan.copy(alpha = 0.12f)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("telegram_sync_service_status_banner")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when (val state = syncServiceState) {
                                    is TelegramSyncState.Connecting -> "Connecting to Telegram MTProto…"
                                    is TelegramSyncState.Syncing -> "Service Syncing [${state.currentIndex}/${state.totalCount}]"
                                    is TelegramSyncState.Success -> "Service Sync Finished: ${state.syncedCount} uploaded"
                                    is TelegramSyncState.Error -> "Service Sync Error: ${state.message}"
                                    else -> ""
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = when (syncServiceState) {
                                    is TelegramSyncState.Success -> EmeraldSync
                                    is TelegramSyncState.Error -> MaterialTheme.colorScheme.error
                                    else -> ElectricCyan
                                }
                            )

                            if (syncServiceState is TelegramSyncState.Syncing || syncServiceState is TelegramSyncState.Connecting) {
                                TextButton(
                                    onClick = { viewModel.stopTelegramFileSyncService() },
                                    modifier = Modifier.testTag("stop_telegram_file_sync_service_button")
                                ) {
                                    Text("Stop", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }

                        if (syncServiceState is TelegramSyncState.Syncing) {
                            val syncing = syncServiceState as TelegramSyncState.Syncing
                            LinearProgressIndicator(
                                progress = { syncing.progressPercent },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sync_service_progress_bar"),
                                color = ElectricCyan
                            )
                            Text(
                                text = "File: ${syncing.currentFileName} → ${syncing.targetChatTitle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        viewModel.syncDocumentsToSpecificChat(
                            targetChatId = activeChatId,
                            forumTopicId = activeTopicId,
                            chatTitle = activeChatTitle,
                            folderPath = folderPathText.ifBlank { "/Scans" },
                            forceResync = forceResync
                        )
                    },
                    enabled = !isWorkRunning,
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("doc_sync_now_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.doc_sync_button))
                }

                OutlinedButton(
                    onClick = {
                        viewModel.schedulePeriodicDocumentSync(
                            targetChatId = activeChatId,
                            forumTopicId = activeTopicId,
                            chatTitle = activeChatTitle,
                            folderPath = folderPathText.ifBlank { "/Scans" },
                            intervalHours = intervalHours,
                            requireWifi = requireWifi
                        )
                    },
                    enabled = !isWorkRunning,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("doc_sync_periodic_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Auto ${intervalHours}h")
                }

                if (isWorkRunning || isWorkEnqueued) {
                    IconButton(
                        onClick = { viewModel.cancelDocumentSync(activeChatId) },
                        modifier = Modifier.testTag("doc_sync_cancel_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel sync", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    viewModel.startTelegramFileSyncService(
                        targetChatId = activeChatId.takeIf { it != 0L },
                        topicId = activeTopicId,
                        folderPath = folderPathText.ifBlank { "/Scans" },
                        forceAll = forceResync
                    )
                },
                enabled = syncServiceState !is TelegramSyncState.Syncing,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("start_telegram_file_sync_service_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Start TDLib Foreground Service Sync")
            }
        }
    }
}
