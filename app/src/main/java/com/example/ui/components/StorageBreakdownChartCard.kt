package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FileCategory
import com.example.data.model.SyncStatus
import com.example.data.model.VaultFile
import com.example.data.model.formatFileSize
import com.example.ui.theme.AmberAudio
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.CoralPdf
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.VioletVideo
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class ChartStyle {
    DONUT,
    STACKED_BAR
}

data class CategoryStorageSlice(
    val category: FileCategory,
    val title: String,
    val totalBytes: Long,
    val fileCount: Int,
    val cloudBytes: Long,
    val offlineBytes: Long,
    val color: Color,
    val icon: ImageVector,
    val percentageOfTotal: Float
)

data class StorageBreakdownSummary(
    val totalBytes: Long,
    val totalFiles: Int,
    val cloudOnlyBytes: Long,
    val offlineCachedBytes: Long,
    val slices: List<CategoryStorageSlice>,
    val largestCategory: CategoryStorageSlice?,
    val localDeviceSpaceSavedBytes: Long,
    val telegramCloudConsumedBytes: Long,
    val spaceSavingEfficiencyPercent: Float
)

fun computeStorageBreakdown(
    files: List<VaultFile>,
    cloudOnlyScope: Boolean = false
): StorageBreakdownSummary {
    val relevantFiles = if (cloudOnlyScope) {
        files.filter { it.telegramFileId != null || it.syncStatus == SyncStatus.SYNCED.name }
    } else {
        files
    }

    val totalBytes = relevantFiles.sumOf { it.sizeBytes }
    val totalFiles = relevantFiles.size

    val grouped = relevantFiles.groupBy { it.fileCategory }

    val rawSlices = FileCategory.entries.mapNotNull { cat ->
        val catFiles = grouped[cat].orEmpty()
        val catBytes = catFiles.sumOf { it.sizeBytes }
        if (catBytes <= 0L && catFiles.isEmpty()) return@mapNotNull null

        val cloudBytes = catFiles.filter { it.isCloudOnly }.sumOf { it.sizeBytes }
        val offlineBytes = catFiles.filter { !it.isCloudOnly }.sumOf { it.sizeBytes }
        val pct = if (totalBytes > 0L) (catBytes.toFloat() / totalBytes.toFloat()) * 100f else 0f

        CategoryStorageSlice(
            category = cat,
            title = when (cat) {
                FileCategory.PHOTO -> "Images & Photos"
                FileCategory.DOCUMENT -> "Documents"
                FileCategory.PDF -> "PDF Documents"
                FileCategory.VIDEO -> "Videos & Media"
                FileCategory.AUDIO -> "Audio & Music"
                FileCategory.EXCEL -> "Spreadsheets"
                FileCategory.OTHER -> "Other Files"
            },
            totalBytes = catBytes,
            fileCount = catFiles.size,
            cloudBytes = cloudBytes,
            offlineBytes = offlineBytes,
            color = categoryColor(cat),
            icon = categoryIcon(cat),
            percentageOfTotal = pct
        )
    }.sortedByDescending { it.totalBytes }

    val cloudOnlyBytes = relevantFiles.filter { it.isCloudOnly }.sumOf { it.sizeBytes }
    val offlineCachedBytes = relevantFiles.filter { !it.isCloudOnly }.sumOf { it.sizeBytes }
    val telegramCloudConsumedBytes = relevantFiles.filter { it.telegramFileId != null || it.syncStatus == SyncStatus.SYNCED.name }.sumOf { it.sizeBytes }
    val localDeviceSpaceSavedBytes = cloudOnlyBytes
    val spaceSavingEfficiency = if (totalBytes > 0L) (localDeviceSpaceSavedBytes.toFloat() / totalBytes.toFloat()) * 100f else 0f

    return StorageBreakdownSummary(
        totalBytes = totalBytes,
        totalFiles = totalFiles,
        cloudOnlyBytes = cloudOnlyBytes,
        offlineCachedBytes = offlineCachedBytes,
        slices = rawSlices,
        largestCategory = rawSlices.firstOrNull(),
        localDeviceSpaceSavedBytes = localDeviceSpaceSavedBytes,
        telegramCloudConsumedBytes = telegramCloudConsumedBytes,
        spaceSavingEfficiencyPercent = spaceSavingEfficiency
    )
}

@Composable
fun StorageBreakdownChartCard(
    files: List<VaultFile>,
    modifier: Modifier = Modifier,
    initialCloudOnlyScope: Boolean = true,
    title: String = "Cloud Storage Breakdown",
    subtitle: String = "Usage by file type across Telegram cloud",
    onCategorySelected: ((FileCategory) -> Unit)? = null
) {
    var isCloudOnlyScope by remember { mutableStateOf(initialCloudOnlyScope) }
    var chartStyle by remember { mutableStateOf(ChartStyle.DONUT) }
    var selectedCategory by remember { mutableStateOf<FileCategory?>(null) }

    val summary = remember(files, isCloudOnlyScope) {
        computeStorageBreakdown(files, cloudOnlyScope = isCloudOnlyScope)
    }

    val activeSlice = remember(summary, selectedCategory) {
        summary.slices.firstOrNull { it.category == selectedCategory }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("storage_breakdown_chart_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Row with Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = ElectricCyan.copy(alpha = 0.16f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (chartStyle == ChartStyle.DONUT) Icons.Default.DonutLarge else Icons.Default.BarChart,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Chart Style Toggle (Donut vs Stacked Bar)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (chartStyle == ChartStyle.DONUT) ElectricCyan.copy(alpha = 0.22f) else Color.Transparent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { chartStyle = ChartStyle.DONUT }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("toggle_donut_chart")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PieChart,
                            contentDescription = "Donut chart view",
                            tint = if (chartStyle == ChartStyle.DONUT) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (chartStyle == ChartStyle.STACKED_BAR) ElectricCyan.copy(alpha = 0.22f) else Color.Transparent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { chartStyle = ChartStyle.STACKED_BAR }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("toggle_bar_chart")
                    ) {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = "Bar chart view",
                            tint = if (chartStyle == ChartStyle.STACKED_BAR) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Scope filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = isCloudOnlyScope,
                    onClick = { isCloudOnlyScope = true },
                    label = { Text("☁️ Cloud Storage Only") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.2f),
                        selectedLabelColor = ElectricCyan
                    ),
                    modifier = Modifier.testTag("filter_scope_cloud_only")
                )
                FilterChip(
                    selected = !isCloudOnlyScope,
                    onClick = { isCloudOnlyScope = false },
                    label = { Text("🗄️ Total Vault Storage") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldSync.copy(alpha = 0.2f),
                        selectedLabelColor = EmeraldSync
                    ),
                    modifier = Modifier.testTag("filter_scope_all_vault")
                )
            }

            if (summary.totalBytes == 0L || summary.slices.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(36.dp))
                        Text(
                            text = "No storage data available",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (isCloudOnlyScope) "Sync files to Telegram to visualize cloud distribution." else "Import or scan files into the vault to view storage charts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                // Interactive Chart Display
                if (chartStyle == ChartStyle.DONUT) {
                    DonutChartInteractiveView(
                        summary = summary,
                        selectedCategory = selectedCategory,
                        activeSlice = activeSlice,
                        onSliceTap = { cat ->
                            selectedCategory = if (selectedCategory == cat) null else cat
                        }
                    )
                } else {
                    StackedBarChartView(
                        summary = summary,
                        selectedCategory = selectedCategory,
                        onSliceTap = { cat ->
                            selectedCategory = if (selectedCategory == cat) null else cat
                        }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Cloud Storage Consumed vs Local Device Space Saved Comparison Card
                SpaceSavingsComparisonCard(summary = summary)

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Category Legends & Proportional Metrics
                Text(
                    text = "Storage by Type (${summary.slices.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.slices.forEach { slice ->
                        val isSelected = selectedCategory == slice.category
                        CategoryStorageRowItem(
                            slice = slice,
                            isSelected = isSelected,
                            onClick = {
                                selectedCategory = if (isSelected) null else slice.category
                            },
                            onFilterClick = onCategorySelected?.let {
                                { it(slice.category) }
                            }
                        )
                    }
                }

                // Highlight/Action Banner if category selected
                if (activeSlice != null && onCategorySelected != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = activeSlice.color.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, activeSlice.color.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Selected: ${activeSlice.title}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = activeSlice.color
                                )
                                Text(
                                    text = "${formatFileSize(activeSlice.totalBytes)} (${String.format("%.1f", activeSlice.percentageOfTotal)}%) across ${activeSlice.fileCount} file(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = { onCategorySelected(activeSlice.category) },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("filter_selected_category_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Text("Filter Files")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DonutChartInteractiveView(
    summary: StorageBreakdownSummary,
    selectedCategory: FileCategory?,
    activeSlice: CategoryStorageSlice?,
    onSliceTap: (FileCategory) -> Unit
) {
    var animationTarget by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(summary) {
        animationTarget = 1f
    }

    val animatedSweepRatio by animateFloatAsState(
        targetValue = animationTarget,
        animationSpec = tween(durationMillis = 850),
        label = "donut_chart_sweep"
    )

    val density = LocalDensity.current
    val strokeWidthPx = with(density) { 24.dp.toPx() }
    val highlightedStrokeWidthPx = with(density) { 32.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(230.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(210.dp)
                .testTag("storage_chart_donut_canvas")
                .pointerInput(summary) {
                    detectTapGestures { offset ->
                        val centerX = size.width / 2f
                        val centerY = size.height / 2f
                        val dx = offset.x - centerX
                        val dy = offset.y - centerY
                        val dist = sqrt((dx * dx + dy * dy).toDouble()).toFloat()

                        val outerRadius = (size.width.coerceAtMost(size.height) / 2f)
                        val innerRadius = outerRadius - highlightedStrokeWidthPx

                        if (dist in (innerRadius - 20f)..(outerRadius + 20f)) {
                            // Compute angle from top (-90 degrees)
                            val angleRad = atan2(dy.toDouble(), dx.toDouble())
                            var angleDeg = Math.toDegrees(angleRad).toFloat()
                            if (angleDeg < 0) angleDeg += 360f
                            // Adjust so 0 deg is at 12 o'clock (270 deg in standard coord)
                            val adjustedAngle = (angleDeg + 90f) % 360f

                            var currentStart = 0f
                            for (slice in summary.slices) {
                                val sweep = (slice.percentageOfTotal / 100f) * 360f
                                if (adjustedAngle in currentStart..(currentStart + sweep)) {
                                    onSliceTap(slice.category)
                                    break
                                }
                                currentStart += sweep
                            }
                        }
                    }
                }
        ) {
            val canvasSize = size.width.coerceAtMost(size.height)
            val baseRadius = (canvasSize - highlightedStrokeWidthPx) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            var startAngle = -90f

            summary.slices.forEach { slice ->
                val sliceSweep = (slice.percentageOfTotal / 100f) * 360f * animatedSweepRatio
                val isSelected = selectedCategory == slice.category
                val currentStroke = if (isSelected) highlightedStrokeWidthPx else strokeWidthPx

                val gapAngle = if (summary.slices.size > 1) 2.5f else 0f
                val effectiveSweep = (sliceSweep - gapAngle).coerceAtLeast(0.5f)

                drawArc(
                    color = slice.color,
                    startAngle = startAngle + (gapAngle / 2f),
                    sweepAngle = effectiveSweep,
                    useCenter = false,
                    topLeft = Offset(center.x - baseRadius, center.y - baseRadius),
                    size = Size(baseRadius * 2f, baseRadius * 2f),
                    style = Stroke(width = currentStroke, cap = StrokeCap.Round)
                )

                startAngle += sliceSweep
            }
        }

        // Center Content Overlay
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(32.dp)
        ) {
            if (activeSlice != null) {
                Icon(
                    imageVector = activeSlice.icon,
                    contentDescription = null,
                    tint = activeSlice.color,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatFileSize(activeSlice.totalBytes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${String.format("%.1f", activeSlice.percentageOfTotal)}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = activeSlice.color,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = activeSlice.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Cloud,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatFileSize(summary.totalBytes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${summary.totalFiles} Cloud Files",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Tap slice for details",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@Composable
private fun StackedBarChartView(
    summary: StorageBreakdownSummary,
    selectedCategory: FileCategory?,
    onSliceTap: (FileCategory) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Multi-color Stacked Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .testTag("storage_chart_stacked_bar")
        ) {
            summary.slices.forEach { slice ->
                val isSelected = selectedCategory == slice.category
                val weight = (slice.percentageOfTotal / 100f).coerceAtLeast(0.015f)
                Box(
                    modifier = Modifier
                        .weight(weight)
                        .height(24.dp)
                        .background(slice.color.copy(alpha = if (selectedCategory == null || isSelected) 1f else 0.4f))
                        .clickable { onSliceTap(slice.category) }
                )
            }
        }

        // Summary labels under the bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Total: ${formatFileSize(summary.totalBytes)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (summary.largestCategory != null) {
                Text(
                    text = "Dominant: ${summary.largestCategory.title} (${String.format("%.0f", summary.largestCategory.percentageOfTotal)}%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = summary.largestCategory.color,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun CategoryStorageRowItem(
    slice: CategoryStorageSlice,
    isSelected: Boolean,
    onClick: () -> Unit,
    onFilterClick: (() -> Unit)? = null
) {
    val borderColor = if (isSelected) slice.color else Color.Transparent
    val containerColor = if (isSelected) slice.color.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainer

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, if (isSelected) slice.color else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("storage_slice_item_${slice.category.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Category Icon with Color Indicator
            Surface(
                shape = CircleShape,
                color = slice.color.copy(alpha = 0.2f),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = slice.icon,
                        contentDescription = null,
                        tint = slice.color,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Title, Percentage Bar, and Counts
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = slice.title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = formatFileSize(slice.totalBytes),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = slice.color
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Progress ratio bar for this specific category
                LinearProgressIndicator(
                    progress = { (slice.percentageOfTotal / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = slice.color,
                    trackColor = slice.color.copy(alpha = 0.15f)
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Extra telemetry details (cloud vs local and file count)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${slice.fileCount} file(s) • ${String.format("%.1f", slice.percentageOfTotal)}% of storage",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (slice.cloudBytes > 0L) {
                            Text(
                                text = "☁️ ${formatFileSize(slice.cloudBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                        }
                        if (slice.offlineBytes > 0L) {
                            Text(
                                text = "📱 ${formatFileSize(slice.offlineBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSync
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpaceSavingsComparisonCard(summary: StorageBreakdownSummary) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("space_savings_comparison_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                        imageVector = Icons.Default.Cloud,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Telegram Cloud vs Local Space",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = EmeraldSync.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${String.format("%.0f", summary.spaceSavingEfficiencyPercent)}% Saved",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldSync,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Dual metric row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "☁️ Telegram Cloud Consumed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatFileSize(summary.telegramCloudConsumedBytes),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = ElectricCyan
                    )
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        text = "📱 Device Space Saved",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatFileSize(summary.localDeviceSpaceSavedBytes),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldSync
                    )
                }
            }

            // Comparison progress bar
            val totalRef = (summary.telegramCloudConsumedBytes + summary.localDeviceSpaceSavedBytes).coerceAtLeast(1L)
            val savedRatio = (summary.localDeviceSpaceSavedBytes.toFloat() / totalRef.toFloat()).coerceIn(0f, 1f)

            LinearProgressIndicator(
                progress = { savedRatio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = EmeraldSync,
                trackColor = ElectricCyan.copy(alpha = 0.25f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Local cache: ${formatFileSize(summary.offlineCachedBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Text(
                    text = "Cloud-only: ${formatFileSize(summary.cloudOnlyBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

