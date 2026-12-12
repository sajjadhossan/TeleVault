package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.VaultFile
import com.example.data.model.VaultFilterCriteria
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSync

/**
 * Reusable, interactive search surface enabling quick filtering by document name,
 * content snippet, and multi-content tags with live file counts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentSearchSurface(
    searchQuery: String,
    onQueryChange: (String) -> Unit,
    filterCriteria: VaultFilterCriteria,
    availableTags: List<String>,
    tagCounts: Map<String, Int>,
    onToggleTag: (String) -> Unit,
    onSetOnlyDocuments: (Boolean) -> Unit,
    onSetSearchEntireVault: (Boolean) -> Unit,
    onClearAll: () -> Unit,
    totalMatchingCount: Int,
    currentFolderPath: String,
    modifier: Modifier = Modifier
) {
    val hasActiveFilters = searchQuery.isNotBlank() ||
        filterCriteria.selectedTags.isNotEmpty() ||
        filterCriteria.selectedTag != null ||
        filterCriteria.onlyDocuments ||
        filterCriteria.searchEntireVault

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(
            1.dp,
            if (hasActiveFilters) ElectricCyan.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("document_search_surface")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Main Search Input Field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        text = stringResource(R.string.doc_search_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search icon",
                        tint = if (searchQuery.isNotBlank()) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.testTag("document_search_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search input"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("document_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Primary Scope and Type Filter Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // "Documents Only" filter chip
                FilterChip(
                    selected = filterCriteria.onlyDocuments,
                    onClick = { onSetOnlyDocuments(!filterCriteria.onlyDocuments) },
                    label = { Text(stringResource(R.string.doc_search_docs_only)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                        selectedLabelColor = ElectricCyan
                    ),
                    modifier = Modifier.testTag("filter_documents_only_chip")
                )

                // "Entire Repository" vs "Current Folder" scope toggle
                FilterChip(
                    selected = filterCriteria.searchEntireVault,
                    onClick = { onSetSearchEntireVault(!filterCriteria.searchEntireVault) },
                    label = {
                        Text(
                            if (filterCriteria.searchEntireVault) stringResource(R.string.doc_search_entire_vault)
                            else stringResource(R.string.doc_search_current_folder)
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (filterCriteria.searchEntireVault) Icons.Default.Public else Icons.Default.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldSync.copy(alpha = 0.20f),
                        selectedLabelColor = EmeraldSync
                    ),
                    modifier = Modifier.testTag("filter_scope_entire_vault_chip")
                )

                // Quick Clear All button if active
                if (hasActiveFilters) {
                    AssistChip(
                        onClick = onClearAll,
                        label = { Text(stringResource(R.string.doc_search_clear_all)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                            labelColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier.testTag("clear_search_filters_button")
                    )
                }
            }

            // Tags Strip (Content Tags with live counts)
            if (availableTags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Tag,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.doc_search_tags_header),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (filterCriteria.selectedTags.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "(${filterCriteria.selectedTags.size} selected)",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Scrollable Tag Chips Row with live file counts
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    availableTags.forEach { tag ->
                        val isSelected = filterCriteria.selectedTags.contains(tag) ||
                            filterCriteria.selectedTag.equals(tag, ignoreCase = true)
                        val count = tagCounts[tag] ?: 0

                        FilterChip(
                            selected = isSelected,
                            onClick = { onToggleTag(tag) },
                            label = {
                                Text("#$tag ($count)")
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                                selectedLabelColor = ElectricCyan
                            ),
                            modifier = Modifier.testTag("filter_tag_chip_$tag")
                        )
                    }
                }
            }

            // Results Counter & Feedback Banner
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val summaryText = buildString {
                        append("Found $totalMatchingCount document")
                        if (totalMatchingCount != 1) append("s")
                        if (searchQuery.isNotBlank()) append(" matching \"$searchQuery\"")
                        if (filterCriteria.selectedTags.isNotEmpty()) {
                            append(" with ${filterCriteria.selectedTags.joinToString { "#$it" }}")
                        } else if (filterCriteria.selectedTag != null) {
                            append(" with #${filterCriteria.selectedTag}")
                        }
                        if (filterCriteria.onlyDocuments) append(" [Docs]")
                        if (filterCriteria.searchEntireVault) append(" in Entire Vault")
                        else append(" in $currentFolderPath")
                    }

                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (hasActiveFilters) {
                        Text(
                            text = "Filter Active",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ElectricCyan,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-featured modal search sheet allowing users to quickly search, filter,
 * view matching documents, and trigger quick document actions (open, share, tag).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentSearchSheet(
    searchQuery: String,
    onQueryChange: (String) -> Unit,
    filterCriteria: VaultFilterCriteria,
    availableTags: List<String>,
    tagCounts: Map<String, Int>,
    onToggleTag: (String) -> Unit,
    onSetOnlyDocuments: (Boolean) -> Unit,
    onSetSearchEntireVault: (Boolean) -> Unit,
    onClearAll: () -> Unit,
    matchingFiles: List<VaultFile>,
    currentFolderPath: String,
    onOpenFile: (VaultFile) -> Unit,
    onShareTelegram: (VaultFile) -> Unit,
    onEditTags: (VaultFile) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.testTag("document_search_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // Sheet Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.doc_search_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close search sheet")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Embedded Interactive Search Surface
            DocumentSearchSurface(
                searchQuery = searchQuery,
                onQueryChange = onQueryChange,
                filterCriteria = filterCriteria,
                availableTags = availableTags,
                tagCounts = tagCounts,
                onToggleTag = onToggleTag,
                onSetOnlyDocuments = onSetOnlyDocuments,
                onSetSearchEntireVault = onSetSearchEntireVault,
                onClearAll = onClearAll,
                totalMatchingCount = matchingFiles.size,
                currentFolderPath = currentFolderPath
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Matching Documents List
            if (matchingFiles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.doc_search_no_results),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.doc_search_no_results_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onClearAll,
                            modifier = Modifier.testTag("empty_search_clear_button")
                        ) {
                            Text(stringResource(R.string.doc_search_clear_all))
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("document_search_results_list"),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(matchingFiles, key = { it.id }) { file ->
                        DocumentSearchResultCard(
                            file = file,
                            selectedTags = filterCriteria.selectedTags,
                            onOpen = { onOpenFile(file) },
                            onShareTelegram = { onShareTelegram(file) },
                            onEditTags = { onEditTags(file) },
                            onTagClick = { tag -> onToggleTag(tag) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Card for an individual matching document item in search results.
 */
@Composable
fun DocumentSearchResultCard(
    file: VaultFile,
    selectedTags: Set<String>,
    onOpen: () -> Unit,
    onShareTelegram: () -> Unit,
    onEditTags: () -> Unit,
    onTagClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("search_result_${file.id}")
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
                // File Type Badge
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ElectricCyan.copy(alpha = 0.15f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Name & Metadata
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${file.folderPath} • ${formatBytes(file.sizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Quick Action Buttons
                IconButton(
                    onClick = onEditTags,
                    modifier = Modifier.testTag("search_edit_tags_${file.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tag,
                        contentDescription = "Edit tags",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Content Snippet if present
            if (!file.contentSnippet.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = file.contentSnippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }

            // Document Tags Row
            if (file.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    file.tags.forEach { tag ->
                        val isMatched = selectedTags.contains(tag)
                        Surface(
                            shape = CircleShape,
                            color = if (isMatched) ElectricCyan.copy(alpha = 0.25f)
                            else MaterialTheme.colorScheme.surfaceContainerHighest,
                            border = if (isMatched) BorderStroke(1.dp, ElectricCyan) else null,
                            modifier = Modifier
                                .clickable { onTagClick(tag) }
                                .testTag("result_tag_${file.id}_$tag")
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isMatched) FontWeight.Bold else FontWeight.Normal,
                                color = if (isMatched) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
    val value = bytes / Math.pow(1024.0, digitGroups.toDouble())
    return "%.1f %s".format(value, units[digitGroups.coerceIn(0, units.size - 1)])
}
