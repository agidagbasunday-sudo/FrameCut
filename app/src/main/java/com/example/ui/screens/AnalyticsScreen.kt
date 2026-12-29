package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AiTaskState
import com.example.data.AnalyticsRecord
import com.example.data.MediaUtils
import com.example.data.PublishPlatform
import com.example.data.UiState
import com.example.ui.components.ResolutionBadge
import com.example.ui.components.platformColor
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.LuminousTeal
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceRaised
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AnalyticsScreen(
    analyticsState: UiState<List<AnalyticsRecord>>,
    insightsState: AiTaskState<String>,
    onGenerateInsights: (List<AnalyticsRecord>) -> Unit,
    onUpdateMetrics: (id: String, views: Long, likes: Long, comments: Long, shares: Long, watchPct: Double) -> Unit,
    onLoadStarterPack: () -> Unit,
) {
    var selectedFilter by remember { mutableStateOf("ALL") }
    var editingRecord by remember { mutableStateOf<AnalyticsRecord?>(null) }

    val allRecords = (analyticsState as? UiState.Success)?.data.orEmpty()
    val filteredRecords = remember(allRecords, selectedFilter) {
        if (selectedFilter == "ALL") allRecords
        else allRecords.filter { it.platform == selectedFilter }
    }

    val totalViews = remember(filteredRecords) { filteredRecords.sumOf { it.views } }
    val totalInteractions = remember(filteredRecords) {
        filteredRecords.sumOf { it.likes + it.comments + it.shares }
    }
    val avgEngagement = if (totalViews > 0L) (totalInteractions.toDouble() / totalViews) * 100.0 else 0.0
    val avgWatch = if (filteredRecords.isNotEmpty()) {
        filteredRecords.map { it.avgWatchPercent }.average()
    } else 0.0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioVoid),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
        ) {
            // Header
            item {
                Column {
                    Text("PERFORMANCE", style = MaterialTheme.typography.labelSmall, color = LuminousTeal)
                    Text(
                        "Creator Analytics",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                    )
                }
            }

            // Platform filter chips
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    listOf("ALL" to "All Channels", "YOUTUBE" to "YouTube", "TIKTOK" to "TikTok", "INSTAGRAM" to "Reels", "LIVE" to "Live").forEach { (code, label) ->
                        FilterChip(
                            selected = selectedFilter == code,
                            onClick = { selectedFilter = code },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LuminousTeal.copy(alpha = 0.2f),
                                selectedLabelColor = LuminousTeal,
                            ),
                        )
                    }
                }
            }

            // KPI Bento Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        KpiMetricCard(
                            label = "TOTAL VIEWS",
                            value = MediaUtils.formatCompactCount(totalViews),
                            accent = ElectricCoral,
                            modifier = Modifier.weight(1f),
                        )
                        KpiMetricCard(
                            label = "ENGAGEMENT",
                            value = String.format(java.util.Locale.US, "%.1f%%", avgEngagement),
                            accent = LuminousTeal,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        KpiMetricCard(
                            label = "AVG WATCH",
                            value = String.format(java.util.Locale.US, "%.1f%%", avgWatch),
                            accent = AmberGold,
                            modifier = Modifier.weight(1f),
                        )
                        KpiMetricCard(
                            label = "PUBLISHED",
                            value = filteredRecords.size.toString(),
                            accent = SuccessMint,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Views Trend Canvas Area Chart
            item {
                Surface(
                    color = StudioSurface,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.large),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("VIEWS CURVE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Icon(
                                imageVector = Icons.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = LuminousTeal,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        ViewsTrendChart(
                            records = filteredRecords,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp),
                        )
                    }
                }
            }

            // Platform Breakdown Bars
            item {
                Surface(
                    color = StudioSurface,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.large),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Text("CHANNEL REACH", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        val maxViews = allRecords
                            .groupBy { it.safePlatform() }
                            .values
                            .maxOfOrNull { list -> list.sumOf { it.views } }
                            ?.coerceAtLeast(1L) ?: 1L
                        PublishPlatform.entries.forEach { platform ->
                            val pViews = allRecords.filter { it.safePlatform() == platform }.sumOf { it.views }
                            val color = platformColor(platform)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(platform.label, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                    Text(
                                        MediaUtils.formatCompactCount(pViews),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = color,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (pViews.toFloat() / maxViews.toFloat()).coerceIn(0f, 1f) },
                                    color = color,
                                    trackColor = StudioSurfaceRaised,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                )
                            }
                        }
                    }
                }
            }

            // Firebase AI Logic Insights Card
            item {
                Surface(
                    color = StudioSurface,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, LuminousTeal.copy(alpha = 0.45f), MaterialTheme.shapes.large),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = LuminousTeal,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "AI Growth Coach",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                )
                            }
                            Button(
                                onClick = { onGenerateInsights(allRecords) },
                                enabled = insightsState !is AiTaskState.Loading && insightsState !is AiTaskState.Streaming,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = LuminousTeal,
                                    contentColor = StudioVoid,
                                ),
                                modifier = Modifier.testTag("generate_insights_button"),
                            ) {
                                Text("Analyze", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        when (insightsState) {
                            is AiTaskState.Loading -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = LuminousTeal,
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "Reviewing watch time & platform velocity...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                    )
                                }
                            }
                            is AiTaskState.Streaming -> {
                                Text(insightsState.partial, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            }
                            is AiTaskState.Success -> {
                                Text(insightsState.result, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            }
                            is AiTaskState.Error -> {
                                Text(insightsState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            AiTaskState.Idle -> {
                                Text(
                                    "Tap Analyze to get Gemini tips on hook pacing, 4K upscaling lift, and your top-performing channel.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // Records List
            when (analyticsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                        ) {
                            CircularProgressIndicator(color = LuminousTeal)
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Text(analyticsState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    if (filteredRecords.isEmpty()) {
                        item {
                            Surface(
                                color = StudioSurface,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.medium),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(24.dp),
                                ) {
                                    Text(
                                        "No published metrics yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "Publish from Editor or end a Live session to track counts here.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                    )
                                    if (allRecords.isEmpty()) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Button(
                                            onClick = onLoadStarterPack,
                                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                                        ) {
                                            Text("Load Starter Analytics")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredRecords, key = { it.id }) { rec ->
                            AnalyticsRowCard(
                                record = rec,
                                onEdit = { editingRecord = rec },
                            )
                        }
                    }
                }
            }
        }
    }

    editingRecord?.let { rec ->
        EditMetricsDialog(
            record = rec,
            onDismiss = { editingRecord = null },
            onSave = { v, l, c, s, w ->
                editingRecord = null
                onUpdateMetrics(rec.id, v, l, c, s, w)
            },
        )
    }
}

@Composable
private fun KpiMetricCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = StudioSurface,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.medium),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ViewsTrendChart(
    records: List<AnalyticsRecord>,
    modifier: Modifier = Modifier,
) {
    val values = remember(records) {
        if (records.size >= 2) records.reversed().map { it.views.toFloat() }
        else listOf(0f, 120f, 80f, 240f, 190f, 320f)
    }
    val hasRealData = records.size >= 2

    Canvas(modifier = modifier) {
        val maxVal = values.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)
        val linePath = Path()
        val fillPath = Path()

        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = size.height - ((v / maxVal) * (size.height - 20f)) - 10f
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        val lineColor = if (hasRealData) LuminousTeal else StudioSurfaceBorder
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                0f to lineColor.copy(alpha = 0.34f),
                1f to lineColor.copy(alpha = 0.02f),
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 4f, cap = StrokeCap.Round),
        )
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = size.height - ((v / maxVal) * (size.height - 20f)) - 10f
            drawCircle(color = ElectricCoral, radius = 6f, center = Offset(x, y))
        }
    }
}

@Composable
private fun AnalyticsRowCard(
    record: AnalyticsRecord,
    onEdit: () -> Unit,
) {
    val p = record.safePlatform()
    val color = platformColor(p)
    Surface(
        color = StudioSurface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.medium),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(color.copy(alpha = 0.16f)),
            ) {
                Text(
                    text = p.shortTag,
                    style = MaterialTheme.typography.titleSmall,
                    color = color,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = record.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    ResolutionBadge(resolution = record.resolution)
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${MediaUtils.formatCompactCount(record.views)} views · ${MediaUtils.formatCompactCount(record.likes)} likes · ${String.format(java.util.Locale.US, "%.1f%%", record.engagementRate())} eng",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
                Text(
                    text = "${record.publishedAtLabel} · Avg watch ${String.format(java.util.Locale.US, "%.1f%%", record.avgWatchPercent)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary.copy(alpha = 0.75f),
                )
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("edit_metrics_${record.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Update metrics",
                    tint = LuminousTeal,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun EditMetricsDialog(
    record: AnalyticsRecord,
    onDismiss: () -> Unit,
    onSave: (views: Long, likes: Long, comments: Long, shares: Long, watchPct: Double) -> Unit,
) {
    var views by remember { mutableStateOf(record.views.toString()) }
    var likes by remember { mutableStateOf(record.likes.toString()) }
    var comments by remember { mutableStateOf(record.comments.toString()) }
    var shares by remember { mutableStateOf(record.shares.toString()) }
    var watch by remember { mutableStateOf(record.avgWatchPercent.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceRaised,
        title = { Text("Update Live Metrics", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = views,
                    onValueChange = { views = it.filter(Char::isDigit) },
                    label = { Text("Views") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = likes,
                    onValueChange = { likes = it.filter(Char::isDigit) },
                    label = { Text("Likes") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = comments,
                    onValueChange = { comments = it.filter(Char::isDigit) },
                    label = { Text("Comments") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = shares,
                    onValueChange = { shares = it.filter(Char::isDigit) },
                    label = { Text("Shares") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = watch,
                    onValueChange = { watch = it },
                    label = { Text("Avg Watch % (0-100)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        views.toLongOrNull() ?: record.views,
                        likes.toLongOrNull() ?: record.likes,
                        comments.toLongOrNull() ?: record.comments,
                        shares.toLongOrNull() ?: record.shares,
                        (watch.toDoubleOrNull() ?: record.avgWatchPercent).coerceIn(0.0, 100.0),
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = LuminousTeal, contentColor = StudioVoid),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
