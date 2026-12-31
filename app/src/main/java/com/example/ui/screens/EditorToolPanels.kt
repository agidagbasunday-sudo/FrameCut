package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AiCaptionResult
import com.example.data.AiTaskState
import com.example.data.AiTranscriptResult
import com.example.data.MediaUtils
import com.example.data.PublishPlatform
import com.example.data.StudioCatalog
import com.example.data.VideoProject
import com.example.ui.components.FrameCutPosterImage
import com.example.ui.components.buildGradingColorFilter
import com.example.ui.components.platformColor
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.LuminousTeal
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceRaised
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun FiltersToolPanel(
    project: VideoProject,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
) {
    var activeCategory by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf("All")
    }
    val visiblePresets = androidx.compose.runtime.remember(activeCategory) {
        StudioCatalog.filtersForCategory(activeCategory)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("COLOR LUT PRESETS", style = MaterialTheme.typography.labelSmall, color = LuminousTeal)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            StudioCatalog.filterCategories.forEach { cat ->
                val selected = activeCategory == cat
                androidx.compose.material3.FilterChip(
                    selected = selected,
                    onClick = { activeCategory = cat },
                    label = { Text(cat) },
                    modifier = Modifier.testTag("sheet_filter_cat_${cat.lowercase()}"),
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            visiblePresets.forEach { preset ->
                val selected = project.filterId == preset.id
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(66.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onUpdate {
                                it.copy(
                                    filterId = preset.id,
                                    brightness = 0.0,
                                    contrast = 1.0,
                                    saturation = 1.0,
                                )
                            }
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 64.dp, height = 46.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) ElectricCoral else StudioSurfaceBorder,
                                shape = RoundedCornerShape(8.dp),
                            ),
                    ) {
                        FrameCutPosterImage(
                            project = project,
                            contentDescription = preset.label,
                            colorFilter = buildGradingColorFilter(
                                preset.brightness,
                                preset.contrast,
                                preset.saturation,
                            ),
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                        )
                        if (preset.tintHex != 0L) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .background(androidx.compose.ui.graphics.Color(preset.tintHex)),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) ElectricCoral else TextSecondary,
                    )
                }
            }
        }

        LabeledSlider(
            label = "Brightness",
            value = project.brightness.toFloat(),
            valueRange = -0.4f..0.4f,
            onValueChange = { v -> onUpdate { it.copy(brightness = v.toDouble()) } },
        )
        LabeledSlider(
            label = "Contrast",
            value = project.contrast.toFloat(),
            valueRange = 0.6f..1.8f,
            onValueChange = { v -> onUpdate { it.copy(contrast = v.toDouble()) } },
        )
        LabeledSlider(
            label = "Saturation",
            value = project.saturation.toFloat(),
            valueRange = 0f..2f,
            onValueChange = { v -> onUpdate { it.copy(saturation = v.toDouble()) } },
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(
                String.format(java.util.Locale.US, "%.2f", value),
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = LuminousTeal,
                activeTrackColor = LuminousTeal,
            ),
        )
    }
}

@Composable
fun TransitionsToolPanel(
    project: VideoProject,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("TRANSITION EFFECTS", style = MaterialTheme.typography.labelSmall, color = AmberGold)
        StudioCatalog.transitions.chunked(2).forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                row.forEach { preset ->
                    val selected = project.transitionId == preset.id
                    Surface(
                        color = if (selected) ElectricCoral.copy(alpha = 0.16f) else StudioSurfaceRaised,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                1.dp,
                                if (selected) ElectricCoral else StudioSurfaceBorder,
                                RoundedCornerShape(10.dp),
                            )
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(preset.id) },
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) ElectricCoral else TextPrimary,
                            )
                            Text(
                                text = preset.shortDescription,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TrimToolPanel(
    project: VideoProject,
    playheadMs: Long,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
    onSplit: () -> Unit,
    onDuplicate: () -> Unit = {},
    onDeleteClip: () -> Unit = {},
    onFreezeFrame: () -> Unit = {},
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("TIMELINE EDIT & CLIPS", style = MaterialTheme.typography.labelSmall, color = ElectricCoral)

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Active cut: ${MediaUtils.formatTimecode(project.trimmedDurationMs())}",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            OutlinedButton(
                onClick = onSplit,
                modifier = Modifier.testTag("split_clip_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCut,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Split @ ${MediaUtils.formatTimecode(playheadMs).take(5)}")
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            FilterChip(
                selected = false,
                onClick = onDuplicate,
                label = { Text("Duplicate") },
            )
            FilterChip(
                selected = false,
                onClick = onDeleteClip,
                label = { Text("Delete Clip") },
            )
            FilterChip(
                selected = project.freezeFrameCount > 0L,
                onClick = onFreezeFrame,
                label = { Text("Freeze (${project.freezeFrameCount})") },
            )
            FilterChip(
                selected = project.isReversed,
                onClick = { onUpdate { it.copy(isReversed = !it.isReversed) } },
                label = { Text(if (project.isReversed) "Reversed" else "Reverse") },
            )
        }

        val maxStartSec = ((project.trimEndMs - 500L).coerceAtLeast(1000L) / 1000f)
        val minEndSec = ((project.trimStartMs + 500L).coerceAtMost(project.durationMs.coerceAtLeast(1000L)) / 1000f)
        val maxEndSec = (project.durationMs / 1000f).coerceAtLeast(minEndSec + 0.5f)
        LabeledSlider(
            label = "Trim Start (sec)",
            value = (project.trimStartMs / 1000f).coerceIn(0f, maxStartSec),
            valueRange = 0f..maxStartSec,
            onValueChange = { sec ->
                onUpdate { p ->
                    val upper = (p.trimEndMs - 500L).coerceAtLeast(0L)
                    p.copy(trimStartMs = (sec * 1000f).toLong().coerceIn(0L, upper))
                }
            },
        )
        LabeledSlider(
            label = "Trim End (sec)",
            value = (project.trimEndMs / 1000f).coerceIn(minEndSec, maxEndSec),
            valueRange = minEndSec..maxEndSec,
            onValueChange = { sec ->
                onUpdate { p ->
                    val safeDur = p.durationMs.coerceAtLeast(500L)
                    val lower = (p.trimStartMs + 500L).coerceAtMost(safeDur)
                    p.copy(trimEndMs = (sec * 1000f).toLong().coerceIn(lower, safeDur))
                }
            },
        )

        Text("Playback Speed", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            listOf(0.5, 1.0, 1.5, 2.0, 4.0).forEach { spd ->
                FilterChip(
                    selected = project.playbackSpeed == spd,
                    onClick = { onUpdate { it.copy(playbackSpeed = spd) } },
                    label = { Text("${spd}x") },
                )
            }
        }
    }
}

@Composable
fun TranscribeToolPanel(
    project: VideoProject,
    voiceNotes: String,
    transcriptState: AiTaskState<AiTranscriptResult>,
    onVoiceNotesChange: (String) -> Unit,
    onCaptionTextChange: (String) -> Unit,
    onStartDictation: () -> Unit,
    onRunAiTranscribe: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("AI CAPTIONS · REVIEW BEFORE EXPORT", style = MaterialTheme.typography.labelSmall, color = LuminousTeal)

        OutlinedTextField(
            value = voiceNotes,
            onValueChange = onVoiceNotesChange,
            label = { Text("Optional dictated dialogue") },
            placeholder = { Text("Dictate the words spoken in the clip for more accurate subtitles.") },
            supportingText = { Text("AI suggestions use the preview frame and these notes, not the clip audio.") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedButton(
                onClick = onStartDictation,
                modifier = Modifier
                    .weight(1f)
                    .testTag("dictate_voiceover_button"),
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Dictate")
            }
            Button(
                onClick = onRunAiTranscribe,
                enabled = transcriptState !is AiTaskState.Loading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LuminousTeal,
                    contentColor = StudioVoid,
                ),
                modifier = Modifier
                    .weight(1.4f)
                    .testTag("auto_transcribe_button"),
            ) {
                if (transcriptState is AiTaskState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = StudioVoid,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Generate Captions")
                }
            }
        }

        OutlinedTextField(
            value = project.transcriptText.orEmpty(),
            onValueChange = onCaptionTextChange,
            label = { Text("Editable subtitle cues") },
            placeholder = { Text("Generate captions, then edit each line here.") },
            supportingText = { Text("Use one caption per line; keep timestamps to control when each caption appears.") },
            minLines = 2,
            maxLines = 6,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("caption_editor_field"),
        )

        when (transcriptState) {
            is AiTaskState.Error -> {
                Text(
                    text = transcriptState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            is AiTaskState.Success -> {
                Surface(
                    color = StudioSurfaceRaised,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, LuminousTeal.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Text(
                            text = "Hook: ${transcriptState.result.hookLine}",
                            style = MaterialTheme.typography.titleSmall,
                            color = AmberGold,
                        )
                        transcriptState.result.cues.forEach { cue ->
                            Text(
                                text = "${cue.timestamp}  ${cue.text}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                            )
                        }
                        if (transcriptState.result.hashtags.isNotEmpty()) {
                            Text(
                                text = transcriptState.result.hashtags.joinToString(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = LuminousTeal,
                            )
                        }
                    }
                }
            }
            else -> {
                if (!project.transcriptText.isNullOrBlank()) {
                    Surface(
                        color = StudioSurfaceRaised,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = project.transcriptText,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExportToolPanel(
    project: VideoProject,
    isExporting: Boolean,
    exportProgress: Float,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit = {},
    onOpenPublish: (PublishPlatform) -> Unit,
) {
    val activeQuality = com.example.data.StudioCatalog.exportQualityById(project.resolution)
    val (outW, outH) = com.example.data.VideoExportEngine.resolveOutputDimensions(project.aspectRatio, activeQuality.id)
    val estMb = com.example.data.VideoExportEngine.estimateExportSizeMb(project.trimmedDurationMs(), activeQuality.id, project.fps)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("EXPORT QUALITY", style = MaterialTheme.typography.labelSmall, color = ElectricCoral)
            Text(
                text = "${outW}×${outH} · ~${String.format(java.util.Locale.US, "%.1f", estMb)} MB",
                style = MaterialTheme.typography.labelSmall,
                color = LuminousTeal,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            com.example.data.StudioCatalog.exportQualities.forEach { tier ->
                val selected = activeQuality.id == tier.id
                val accent = when (tier.id) {
                    "4K" -> LuminousTeal
                    "2K" -> AmberGold
                    "1K" -> ElectricCoral
                    else -> ElectricCoral
                }
                val bitrateAdj = when {
                    project.fps >= 60L -> (tier.bitrateMbps * 1.25).toInt()
                    project.fps <= 24L -> (tier.bitrateMbps * 0.9).toInt()
                    else -> tier.bitrateMbps
                }
                Surface(
                    color = if (selected) accent.copy(alpha = 0.16f) else StudioSurfaceRaised,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .width(104.dp)
                        .border(
                            1.5.dp,
                            if (selected) accent else StudioSurfaceBorder,
                            RoundedCornerShape(12.dp),
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onUpdate {
                                it.copy(
                                    resolution = tier.id,
                                    upscaleEnabled = (tier.id == "4K" || tier.id == "2K"),
                                )
                            }
                        }
                        .testTag("export_res_${tier.id.lowercase()}"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = tier.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selected) accent else TextPrimary,
                        )
                        Text(
                            text = "${bitrateAdj} Mbps",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) TextPrimary else TextSecondary,
                        )
                        Text(
                            text = tier.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Detail Enhancement (2K/4K Super-Res)",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Text(
                    "Sharpens edges & boosts clarity for high-resolution exports.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            Switch(
                checked = project.upscaleEnabled,
                onCheckedChange = { enabled ->
                    onUpdate {
                        it.copy(
                            upscaleEnabled = enabled,
                            resolution = if (enabled && it.resolution !in setOf("2K", "4K")) "4K" else it.resolution,
                        )
                    }
                },
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(24L, 30L, 60L).forEach { fps ->
                FilterChip(
                    selected = project.fps == fps,
                    onClick = { onUpdate { it.copy(fps = fps) } },
                    label = { Text("${fps} fps") },
                )
            }
        }

        if (isExporting) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(
                    progress = { exportProgress },
                    color = LuminousTeal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
                Text(
                    text = "Rendering ${activeQuality.label} (${outW}×${outH}) · ${project.fps}fps (${(exportProgress * 100).toInt()}%)...",
                    style = MaterialTheme.typography.labelSmall,
                    color = LuminousTeal,
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Button(
                onClick = onStartExport,
                enabled = !isExporting,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("export_render_button"),
            ) {
                Icon(Icons.Rounded.Hd, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Export ${activeQuality.label} MP4",
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            if (isExporting) {
                androidx.compose.material3.OutlinedButton(
                    onClick = onCancelExport,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("export_cancel_button"),
                ) {
                    Text("Cancel", style = MaterialTheme.typography.titleSmall)
                }
            }
        }

        Text("DIRECT PUBLISH", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            listOf(
                PublishPlatform.YOUTUBE,
                PublishPlatform.TIKTOK,
                PublishPlatform.INSTAGRAM,
            ).forEach { p ->
                val color = platformColor(p)
                Surface(
                    color = color.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenPublish(p) }
                        .testTag("publish_${p.name.lowercase()}_button"),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                    ) {
                        Text(
                            text = p.shortTag,
                            style = MaterialTheme.typography.titleMedium,
                            color = color,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = p.label.substringBefore(' '),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PublishDialog(
    project: VideoProject,
    platform: PublishPlatform,
    captionState: AiTaskState<AiCaptionResult>,
    onPlatformChange: (PublishPlatform) -> Unit,
    onDismiss: () -> Unit,
    onPublish: (title: String, caption: String, hashtags: List<String>) -> Unit,
) {
    var title by remember(project.id) { mutableStateOf(project.title) }
    var caption by remember(project.id) {
        mutableStateOf(project.transcriptText?.lines()?.firstOrNull().orEmpty())
    }
    var tags by remember(project.id) {
        mutableStateOf(project.hashtags.joinToString(" "))
    }

    LaunchedEffect(captionState) {
        if (captionState is AiTaskState.Success) {
            title = captionState.result.title
            caption = captionState.result.caption
            tags = captionState.result.hashtags.joinToString(" ")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceRaised,
        title = {
            Text("Publish to ${platform.label}", style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        PublishPlatform.YOUTUBE,
                        PublishPlatform.TIKTOK,
                        PublishPlatform.INSTAGRAM,
                    ).forEach { p ->
                        FilterChip(
                            selected = platform == p,
                            onClick = { onPlatformChange(p) },
                            label = { Text(p.shortTag) },
                        )
                    }
                }
                if (captionState is AiTaskState.Loading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = LuminousTeal,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Tuning title & hashtags with AI...",
                            style = MaterialTheme.typography.bodySmall,
                            color = LuminousTeal,
                        )
                    }
                } else if (captionState is AiTaskState.Error) {
                    Text(
                        text = captionState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100) },
                    label = { Text("Post Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(400) },
                    label = { Text("Caption") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it.take(180) },
                    label = { Text("Hashtags") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedTags = tags.split(Regex("\\s+")).filter { it.startsWith("#") }
                    onPublish(title, caption, parsedTags)
                },
                colors = ButtonDefaults.buttonColors(containerColor = platformColor(platform)),
                modifier = Modifier.testTag("confirm_publish_button"),
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Publish Now", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
