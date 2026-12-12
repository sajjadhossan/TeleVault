package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.VaultFolder
import com.example.ui.theme.ElectricCyan

@Composable
fun TopicBinderDialog(
    folder: VaultFolder,
    onBindTopic: (Int?, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var topicIdInput by remember(folder.id) {
        mutableStateOf(folder.telegramTopicId?.toString() ?: "")
    }
    var topicNameInput by remember(folder.id) {
        mutableStateOf(folder.telegramTopicName ?: "")
    }

    val isCurrentlyBound = folder.telegramTopicId != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Forum,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Link Telegram Topic", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Link folder \"${folder.name}\" to a Telegram Supergroup Topic. Files synced within this folder can be automatically routed to this forum thread.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = topicNameInput,
                    onValueChange = { topicNameInput = it },
                    label = { Text("Topic Name") },
                    placeholder = { Text("e.g. Work Invoices, Family Media") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("topic_name_input")
                )

                OutlinedTextField(
                    value = topicIdInput,
                    onValueChange = { topicIdInput = it.filter { char -> char.isDigit() } },
                    label = { Text("Topic ID (Forum Thread ID)") },
                    placeholder = { Text("e.g. 1042") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("topic_id_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedId = topicIdInput.trim().toIntOrNull()
                    val cleanName = topicNameInput.trim().ifBlank { null }
                    onBindTopic(parsedId, cleanName)
                    onDismiss()
                },
                modifier = Modifier.testTag("save_topic_binding_button")
            ) {
                Text(if (isCurrentlyBound) "Update Link" else "Link Topic")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isCurrentlyBound) {
                    OutlinedButton(
                        onClick = {
                            onBindTopic(null, null)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("unbind_topic_button")
                    ) {
                        Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Unlink")
                    }
                }
                OutlinedButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
