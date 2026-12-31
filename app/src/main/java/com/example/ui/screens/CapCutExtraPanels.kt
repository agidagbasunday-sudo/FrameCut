package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AudioSynthGenerator
import com.example.data.EditorCatalog
import com.example.data.VideoProject
import com.example.ui.theme.AmberGold
import com.example.ui.theme.PrimaryAccent
import com.example.ui.theme.SecondaryAccent
import com.example.ui.theme.StudioDivider
import com.example.ui.theme.StudioSurfaceRaised
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.util.Locale

data class ClipAnimFrame(
    val scale: Float = 1f,
    val alpha: Float = 1f,
    val translationXFrac: Float = 0f,
    val rotationDeg: Float = 0f,
    val blurPx: Float = 0f,
)

fun evaluateClipAnimation(
    animationId: String,
    easeCurveId: String,
    rawProgress: Float,
): ClipAnimFrame {
    if (animationId == "none") return ClipAnimFrame()
    val p = EditorCatalog.applyEase(easeCurveId, rawProgress.coerceIn(0f, 1f))
    return when (animationId) {
        "fade" -> ClipAnimFrame(alpha = p.coerceIn(0.05f, 1f))
        "zoom_in" -> ClipAnimFrame(scale = 0.72f + 0.28f * p, alpha = (0.35f + 0.65f * p).coerceIn(0f, 1f))
        "zoom_out" -> ClipAnimFrame(scale = 1.38f - 0.38f * p, alpha = (0.35f + 0.65f * p).coerceIn(0f, 1f))
        "slide_left" -> ClipAnimFrame(translationXFrac = (1f - p) * 0.45f, alpha = (0.25f + 0.75f * p).coerceIn(0f, 1f))
        "slide_right" -> ClipAnimFrame(translationXFrac = -(1f - p) * 0.45f, alpha = (0.25f + 0.75f * p).coerceIn(0f, 1f))
        "bounce" -> ClipAnimFrame(scale = 0.55f + 0.45f * p, alpha = (0.4f + 0.6f * p).coerceIn(0f, 1f))
        "spin" -> ClipAnimFrame(rotationDeg = (1f - p) * -28f, scale = 0.8f + 0.2f * p, alpha = (0.3f + 0.7f * p).coerceIn(0f, 1f))
        "blur_pop" -> ClipAnimFrame(scale = 1.18f - 0.18f * p, blurPx = (1f - p) * 16f, alpha = (0.35f + 0.65f * p).coerceIn(0f, 1f))
        else -> ClipAnimFrame()
    }
}

fun previewMaskShape(maskShapeId: String): Shape = when (maskShapeId) {
    "rounded" -> RoundedCornerShape(28.dp)
    "circle" -> androidx.compose.foundation.shape.CircleShape
    "diamond" -> GenericShape { size, _ ->
        moveTo(size.width / 2f, 0f)
        lineTo(size.width, size.height / 2f)
        lineTo(size.width / 2f, size.height)
        lineTo(0f, size.height / 2f)
        close()
    }
    "split_h" -> GenericShape { size, _ ->
        moveTo(0f, size.height * 0.14f)
        lineTo(size.width, size.height * 0.14f)
        lineTo(size.width, size.height * 0.86f)
        lineTo(0f, size.height * 0.86f)
        close()
    }
    "split_v" -> GenericShape { size, _ ->
        moveTo(size.width * 0.14f, 0f)
        lineTo(size.width * 0.86f, 0f)
        lineTo(size.width * 0.86f, size.height)
        lineTo(size.width * 0.14f, size.height)
        close()
    }
    "letterbox" -> GenericShape { size, _ ->
        val bar = size.height * 0.16f
        moveTo(0f, bar)
        lineTo(size.width, bar)
        lineTo(size.width, size.height - bar)
        lineTo(0f, size.height - bar)
        close()
    }
    else -> RectangleShape
}

@Composable
fun SfxToolPanel(
    project: VideoProject,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
    onPlaySfx: (uri: String, label: String) -> Unit,
    onNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeCat by remember { mutableStateOf("All") }
    val filtered = remember(activeCat) {
        if (activeCat == "All") EditorCatalog.sfxPresets
        else EditorCatalog.sfxPresets.filter { it.category == activeCat }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("SOUND EFFECTS (SFX)", style = MaterialTheme.typography.labelSmall, color = SecondaryAccent)
            if (!project.sfxTrackUri.isNullOrBlank()) {
                OutlinedButton(
                    onClick = {
                        onUpdate { it.copy(sfxTrackLabel = null, sfxTrackUri = null) }
                        onNotice("Removed SFX layer.")
                    },
                    modifier = Modifier.testTag("sfx_remove_button"),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = PrimaryAccent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear", color = PrimaryAccent)
                }
            }
        }

        if (!project.sfxTrackLabel.isNullOrBlank()) {
            Surface(
                color = PrimaryAccent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, PrimaryAccent.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = SecondaryAccent, modifier = Modifier.size(18.dp))
                        Text("Active SFX: ${project.sfxTrackLabel}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(16.dp))
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            EditorCatalog.sfxCategories.forEach { cat ->
                FilterChip(
                    selected = activeCat == cat,
                    onClick = { activeCat = cat },
                    label = { Text(cat) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioSurfaceRaised,
                        labelColor = TextSecondary,
                        selectedContainerColor = PrimaryAccent.copy(alpha = 0.22f),
                        selectedLabelColor = PrimaryAccent,
                    ),
                    modifier = Modifier.testTag("sfx_cat_${cat.lowercase()}"),
                )
            }
        }

        filtered.chunked(2).forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                row.forEach { sfx ->
                    val selected = project.sfxTrackLabel == sfx.label
                    Surface(
                        color = if (selected) PrimaryAccent.copy(alpha = 0.18f) else StudioSurfaceRaised,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .border(
                                1.dp,
                                if (selected) PrimaryAccent else StudioDivider,
                                RoundedCornerShape(12.dp),
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                scope.launch {
                                    val uri = AudioSynthGenerator.getOrCreateSfxUri(context, sfx)
                                    onUpdate { it.copy(sfxTrackLabel = sfx.label, sfxTrackUri = uri) }
                                    onPlaySfx(uri, sfx.label)
                                    onNotice("Added & playing SFX: ${sfx.label}")
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("sfx_item_${sfx.id}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sfx.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) PrimaryAccent else TextPrimary,
                                    maxLines = 1,
                                )
                                Text(
                                    text = "${sfx.category} · ${String.format(Locale.US, "%.1fs", sfx.durationSec)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Preview ${sfx.label}",
                                tint = SecondaryAccent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun VoiceEnhancerPanel(
    project: VideoProject,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
    onNotice: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("VOICE ENHANCER & EFFECTS", style = MaterialTheme.typography.labelSmall, color = SecondaryAccent)

        // 1-Tap Voice Enhancer Card
        Surface(
            color = if (project.voiceEnhancerEnabled) PrimaryAccent.copy(alpha = 0.14f) else StudioSurfaceRaised,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.5.dp,
                    if (project.voiceEnhancerEnabled) PrimaryAccent else StudioDivider,
                    RoundedCornerShape(14.dp),
                ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = SecondaryAccent)
                    Column {
                        Text("Voice Enhancer", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (project.voiceEnhancerEnabled) "Studio clarity + low-cut + warmth ON"
                            else "Crisp vocal boost & background rumble cut",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
                Switch(
                    checked = project.voiceEnhancerEnabled,
                    onCheckedChange = { on ->
                        onUpdate {
                            it.copy(
                                voiceEnhancerEnabled = on,
                                eqPresetId = if (on && it.eqPresetId == "flat") "vocal" else it.eqPresetId,
                                eqBandsDb = if (on && it.eqPresetId == "flat") {
                                    EditorCatalog.eqPresetById("vocal").bandsDb.map { v -> v.toDouble() }
                                } else it.eqBandsDb,
                            )
                        }
                        onNotice(if (on) "Voice Enhancer ON — vocals boosted cleanly." else "Voice Enhancer OFF.")
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = PrimaryAccent,
                    ),
                    modifier = Modifier.testTag("voice_enhancer_switch"),
                )
            }
        }

        // Quick Volume Increase / Boost Chips
        Text("Quick Volume Boost", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1.0 to "100%", 1.5 to "150%", 2.0 to "200% MAX").forEach { (vol, label) ->
                val selected = kotlin.math.abs(project.audioVolume - vol) < 0.08
                FilterChip(
                    selected = selected,
                    onClick = {
                        onUpdate { it.copy(audioVolume = vol, muteOriginalAudio = false) }
                        onNotice("Volume set to $label")
                    },
                    label = { Text(label) },
                    leadingIcon = { Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioSurfaceRaised,
                        labelColor = TextSecondary,
                        selectedContainerColor = PrimaryAccent.copy(alpha = 0.22f),
                        selectedLabelColor = PrimaryAccent,
                        selectedLeadingIconColor = PrimaryAccent,
                    ),
                    modifier = Modifier.testTag("voice_boost_${(vol * 100).toInt()}"),
                )
            }
        }

        Text("Voice Effects", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        EditorCatalog.voiceEffects.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { fx ->
                    val selected = project.voiceEffectId == fx.id
                    Surface(
                        color = if (selected) PrimaryAccent.copy(alpha = 0.18f) else StudioSurfaceRaised,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .border(1.dp, if (selected) PrimaryAccent else StudioDivider, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onUpdate { it.copy(voiceEffectId = fx.id) }
                                onNotice("Voice Effect: ${fx.label}")
                            }
                            .padding(12.dp)
                            .testTag("voice_fx_${fx.id}"),
                    ) {
                        Column {
                            Text(fx.label, style = MaterialTheme.typography.titleSmall, color = if (selected) PrimaryAccent else TextPrimary)
                            Text(fx.shortDesc, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MotionEaseToolPanel(
    project: VideoProject,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
    onReplayAnimation: () -> Unit,
    onNotice: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("ANIMATION, EASE & STABILIZER", style = MaterialTheme.typography.labelSmall, color = SecondaryAccent)
            OutlinedButton(
                onClick = onReplayAnimation,
                modifier = Modifier.testTag("animation_preview_button"),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Preview")
            }
        }

        Text("Clip Animation", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            EditorCatalog.clipAnimations.forEach { anim ->
                val selected = project.animationId == anim.id
                FilterChip(
                    selected = selected,
                    onClick = {
                        onUpdate { it.copy(animationId = anim.id) }
                        if (anim.id != "none") onReplayAnimation()
                    },
                    label = { Text(anim.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioSurfaceRaised,
                        labelColor = TextSecondary,
                        selectedContainerColor = PrimaryAccent.copy(alpha = 0.22f),
                        selectedLabelColor = PrimaryAccent,
                    ),
                    modifier = Modifier.testTag("clip_anim_${anim.id}"),
                )
            }
        }

        if (project.animationId != "none") {
            ProSliderRow(
                label = "Animation Duration",
                value = project.animationDurationSec.toFloat(),
                valueRange = 0.2f..2.5f,
                valueLabel = String.format(Locale.US, "%.1fs", project.animationDurationSec),
            ) { v -> onUpdate { it.copy(animationDurationSec = v.toDouble()) } }
        }

        Text("Ease Curve", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            EditorCatalog.easeCurves.forEach { curve ->
                val selected = project.easeCurveId == curve.id
                FilterChip(
                    selected = selected,
                    onClick = {
                        onUpdate { it.copy(easeCurveId = curve.id) }
                        if (project.animationId != "none") onReplayAnimation()
                    },
                    label = { Text(curve.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioSurfaceRaised,
                        labelColor = TextSecondary,
                        selectedContainerColor = SecondaryAccent.copy(alpha = 0.22f),
                        selectedLabelColor = SecondaryAccent,
                    ),
                    modifier = Modifier.testTag("ease_curve_${curve.id}"),
                )
            }
        }

        // Visual Ease Curve Graph
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(StudioSurfaceRaised)
                .border(1.dp, StudioDivider, RoundedCornerShape(10.dp))
                .padding(10.dp),
        ) {
            val steps = 32
            val path = Path()
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val e = EditorCatalog.applyEase(project.easeCurveId, t)
                val x = t * size.width
                val y = size.height - (e.coerceIn(-0.15f, 1.15f) * size.height * 0.85f + size.height * 0.08f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawLine(
                color = Color.White.copy(alpha = 0.1f),
                start = Offset(0f, size.height * 0.92f),
                end = Offset(size.width, size.height * 0.07f),
                strokeWidth = 2f,
            )
            drawPath(path = path, color = PrimaryAccent, style = Stroke(width = 4f))
        }

        // Video Stabilizer Card
        Surface(
            color = if (project.stabilizerEnabled) SuccessMint.copy(alpha = 0.12f) else StudioSurfaceRaised,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.5.dp,
                    if (project.stabilizerEnabled) SuccessMint else StudioDivider,
                    RoundedCornerShape(14.dp),
                ),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(12.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Video Stabilizer", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (project.stabilizerEnabled) "Active · ${EditorCatalog.stabilizerLevelById(project.stabilizerLevel).label} motion crop"
                            else "Reduces handheld camera shake smoothly",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Switch(
                        checked = project.stabilizerEnabled,
                        onCheckedChange = { on ->
                            onUpdate { it.copy(stabilizerEnabled = on) }
                            onNotice(if (on) "Stabilizer ON" else "Stabilizer OFF")
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StudioVoid,
                            checkedTrackColor = SuccessMint,
                        ),
                        modifier = Modifier.testTag("stabilizer_switch"),
                    )
                }
                if (project.stabilizerEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EditorCatalog.stabilizerLevels.forEach { lvl ->
                            FilterChip(
                                selected = project.stabilizerLevel == lvl.id,
                                onClick = { onUpdate { it.copy(stabilizerLevel = lvl.id) } },
                                label = { Text(lvl.label) },
                                modifier = Modifier.testTag("stabilizer_${lvl.id}"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MaskCutoutToolPanel(
    project: VideoProject,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
    onOpenBgRemover: () -> Unit,
    onOpenChromaKey: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("MASK, CUTOUT & OPACITY", style = MaterialTheme.typography.labelSmall, color = SecondaryAccent)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onOpenBgRemover,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryAccent, contentColor = Color.White),
                modifier = Modifier
                    .weight(1f)
                    .testTag("cutout_bg_remover_button"),
            ) {
                Icon(Icons.Rounded.LayersClear, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("BG Remover", maxLines = 1)
            }
            OutlinedButton(
                onClick = onOpenChromaKey,
                modifier = Modifier
                    .weight(1f)
                    .testTag("cutout_chroma_key_button"),
            ) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Chroma Key", maxLines = 1)
            }
        }

        Text("Shape Mask", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        EditorCatalog.maskShapes.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { mask ->
                    val selected = project.maskShapeId == mask.id
                    Surface(
                        color = if (selected) PrimaryAccent.copy(alpha = 0.2f) else StudioSurfaceRaised,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .border(
                                1.dp,
                                if (selected) PrimaryAccent else StudioDivider,
                                RoundedCornerShape(10.dp),
                            )
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onUpdate { it.copy(maskShapeId = mask.id) } }
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                            .testTag("mask_shape_${mask.id}"),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(mask.badge, style = MaterialTheme.typography.labelSmall, color = if (selected) PrimaryAccent else SecondaryAccent, fontWeight = FontWeight.Bold)
                            Text(mask.label, style = MaterialTheme.typography.labelSmall, color = if (selected) TextPrimary else TextSecondary, maxLines = 1)
                        }
                    }
                }
                repeat(4 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }

        if (project.maskShapeId != "none") {
            ProSliderRow(
                label = "Mask Feather / Soft Edge",
                value = project.maskFeather.toFloat(),
                valueRange = 0f..1f,
                valueLabel = "${(project.maskFeather * 100).toInt()}%",
            ) { v -> onUpdate { it.copy(maskFeather = v.toDouble()) } }
        }

        ProSliderRow(
            label = "Clip Opacity",
            value = project.opacity.toFloat(),
            valueRange = 0.1f..1f,
            valueLabel = "${(project.opacity * 100).toInt()}%",
        ) { v -> onUpdate { it.copy(opacity = v.toDouble()) } }
    }
}
