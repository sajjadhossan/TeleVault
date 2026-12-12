package com.example.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.formatFileSize
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSync
import com.example.viewmodel.VaultViewModel

@Composable
fun StorageCleanerCard(
    viewModel: VaultViewModel,
    modifier: Modifier = Modifier
) {
    val report by viewModel.storageUsageReport.collectAsStateWithLifecycle()
    var showConfirmDialog by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("storage_cleaner_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CleaningServices,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Cloud-Only Storage Cleaner",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Free up phone memory safely",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Storage Meter Bar
            val total = (report.syncedLocalBytes + report.cloudOnlyBytes + report.localOnlyBytes).coerceAtLeast(1L)
            val syncedFrac = (report.syncedLocalBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            val cloudOnlyFrac = (report.cloudOnlyBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            val localOnlyFrac = (report.localOnlyBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                if (syncedFrac > 0f) {
                    Box(
                        modifier = Modifier
                            .weight(syncedFrac.coerceAtLeast(0.01f))
                            .height(10.dp)
                            .background(EmeraldSync)
                    )
                }
                if (cloudOnlyFrac > 0f) {
                    Box(
                        modifier = Modifier
                            .weight(cloudOnlyFrac.coerceAtLeast(0.01f))
                            .height(10.dp)
                            .background(ElectricCyan)
                    )
                }
                if (localOnlyFrac > 0f) {
                    Box(
                        modifier = Modifier
                            .weight(localOnlyFrac.coerceAtLeast(0.01f))
                            .height(10.dp)
                            .background(CobaltBlue)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Storage Legend Breakdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(EmeraldSync))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Synced (Cleanable)", style = MaterialTheme.typography.labelSmall)
                    }
                    Text(
                        text = formatFileSize(report.syncedLocalBytes),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldSync
                    )
                }

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(ElectricCyan))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cloud Only", style = MaterialTheme.typography.labelSmall)
                    }
                    Text(
                        text = formatFileSize(report.cloudOnlyBytes),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ElectricCyan
                    )
                }

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(CobaltBlue))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unsynced", style = MaterialTheme.typography.labelSmall)
                    }
                    Text(
                        text = formatFileSize(report.localOnlyBytes),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = CobaltBlue
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Freeing up space removes the local binary copy while preserving the file in your Telegram Cloud Vault. You can stream media instantly or re-download anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = { showConfirmDialog = true },
                enabled = report.canFreeUpBytes > 0L,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("free_up_space_button")
            ) {
                Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (report.canFreeUpBytes > 0L)
                        "Free Up ${formatFileSize(report.canFreeUpBytes)} on Device"
                    else
                        "All Synced Files are Cloud-Only"
                )
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            icon = {
                Icon(
                    Icons.Default.CloudDone,
                    contentDescription = null,
                    tint = EmeraldSync,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text("Free Up ${formatFileSize(report.canFreeUpBytes)}?")
            },
            text = {
                Text(
                    "This will remove the local cached copies for ${report.syncedLocalCount} file(s) that are already securely backed up to your Telegram Cloud.\n\n" +
                        "The files will remain indexed in TeleVault with instant cloud video/audio streaming and one-tap re-download at any time."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        viewModel.freeUpStorageSpace()
                    }
                ) {
                    Text("Free Up Space")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
