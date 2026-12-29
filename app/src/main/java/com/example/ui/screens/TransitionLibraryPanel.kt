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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.StudioCatalog
import com.example.data.TransitionCategory
import com.example.data.TransitionEngine
import com.example.data.TransitionFrameState
import com.example.data.TransitionWipeType
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.LuminousTeal
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceRaised
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

/**
 * Full Transition Effects Library panel supporting Dissolve, Wipe, Zoom, and Cinema
 * transitions between timeline clips, per-junction duration control, Apply-to-All,
 * and instant animated preview.
 */
@Composable
fun TransitionLibraryPanel(
    activeTransitionId: String,
    activeDurationMs: Long,
    clipCount: Int,
    selectedBoundaryIndex: Int,
    onSelectTransition: (String) -> Unit,
    onDurationChange: (Long) -> Unit,
    onApplyToAll: () -> Unit,
    onPreview: () -> Unit,
) {
    var selectedCategory by remember { mutableStateOf(TransitionCategory.ALL) }
    val filtered = remember(selectedCategory) {
        TransitionEngine.transitionsForCategory(selectedCategory)
    }
    val hasMultiClips = clipCount >= 2
    val activePreset = StudioCatalog.transitionById(activeTransitionId)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Header row with Preview trigger
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "TRANSITION LIBRARY",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberGold,
                )
                Text(
                    text = if (hasMultiClips) {
                        "Clip ${selectedBoundaryIndex + 1} → Clip ${selectedBoundaryIndex + 2} · ${activePreset.label}"
                    } else {
                        "Default transition · Split a clip to place cuts"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasMultiClips) LuminousTeal else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = ElectricCoral.copy(alpha = 0.18f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, ElectricCoral.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .clickable(onClick = onPreview)
                    .testTag("transition_preview_button"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Preview transition",
                        tint = ElectricCoral,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "Preview",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCoral,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Category Filter Chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            TransitionEngine.allCategories.forEach { cat ->
                val active = selectedCategory == cat
                Surface(
                    color = if (active) LuminousTeal else StudioSurfaceRaised,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .border(
                            1.dp,
                            if (active) LuminousTeal else StudioSurfaceBorder,
                            RoundedCornerShape(50),
                        )
                        .clickable { selectedCategory = cat }
                        .testTag("transition_cat_${cat.name.lowercase()}"),
                ) {
                    Text(
                        text = cat.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) Color(0xFF0A0E16) else TextPrimary,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
            }
        }

        // Transition Grid (2 columns)
        filtered.chunked(2).forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                row.forEach { preset ->
                    val selected = activeTransitionId == preset.id
                    Surface(
                        color = if (selected) ElectricCoral.copy(alpha = 0.16f) else StudioSurfaceRaised,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .border(
                                1.dp,
                                if (selected) ElectricCoral else StudioSurfaceBorder,
                                RoundedCornerShape(12.dp),
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectTransition(preset.id) }
                            .testTag("transition_preset_${preset.id}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (selected) ElectricCoral.copy(alpha = 0.22f)
                                        else Color(0xFF141B26)
                                    ),
                            ) {
                                TransitionIconGlyph(
                                    transitionId = preset.id,
                                    tint = if (selected) ElectricCoral else LuminousTeal,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) ElectricCoral else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = preset.shortDescription,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                if (row.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // Duration control & Apply-to-All action
        if (activeTransitionId != "cut") {
            Surface(
                color = StudioSurfaceRaised,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(10.dp)),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Duration",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = String.format(Locale.US, "%.1fs", activeDurationMs / 1000f),
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Slider(
                        value = activeDurationMs.toFloat().coerceIn(200f, 1500f),
                        onValueChange = { raw ->
                            val snapped = ((raw / 50f).toInt() * 50L).coerceIn(200L, 1500L)
                            onDurationChange(snapped)
                        },
                        valueRange = 200f..1500f,
                        colors = SliderDefaults.colors(
                            thumbColor = AmberGold,
                            activeTrackColor = AmberGold,
                        ),
                    )
                }
            }
        }

        if (hasMultiClips) {
            Surface(
                color = LuminousTeal.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, LuminousTeal.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .clickable(onClick = onApplyToAll)
                    .testTag("transition_apply_all_button"),
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DoneAll,
                        contentDescription = "Apply transition to all clip cuts",
                        tint = LuminousTeal,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Apply \"${activePreset.label}\" to All ${clipCount - 1} Cuts",
                        style = MaterialTheme.typography.labelSmall,
                        color = LuminousTeal,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

/**
 * Draws a clear vector glyph inside each transition library card illustrating
 * dissolve overlap, wipe direction, iris circle, diagonal slash, zoom pulse, or FX.
 */
@Composable
fun TransitionIconGlyph(
    transitionId: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 2.2f, cap = StrokeCap.Round)
        when (transitionId) {
            "cut" -> {
                drawLine(tint, Offset(w * 0.5f, h * 0.15f), Offset(w * 0.5f, h * 0.85f), strokeWidth = 2.6f)
            }
            "crossfade", "blur_dip" -> {
                drawCircle(tint.copy(alpha = 0.5f), radius = w * 0.28f, center = Offset(w * 0.36f, h * 0.5f))
                drawCircle(tint, radius = w * 0.28f, center = Offset(w * 0.64f, h * 0.5f), style = stroke)
            }
            "black_fade", "white_fade", "film_flash" -> {
                val fill = if (transitionId == "black_fade") Color(0xFF0A0E16) else Color.White
                drawRect(fill.copy(alpha = 0.65f), Offset(w * 0.14f, h * 0.2f), Size(w * 0.72f, h * 0.6f))
                drawRect(tint, Offset(w * 0.14f, h * 0.2f), Size(w * 0.72f, h * 0.6f), style = stroke)
            }
            "wipe_left", "slide_left" -> {
                drawRect(tint.copy(alpha = 0.32f), Offset(w * 0.15f, h * 0.2f), Size(w * 0.36f, h * 0.6f))
                drawLine(tint, Offset(w * 0.52f, h * 0.15f), Offset(w * 0.52f, h * 0.85f), strokeWidth = 2.6f)
                drawLine(tint, Offset(w * 0.82f, h * 0.5f), Offset(w * 0.60f, h * 0.5f), strokeWidth = 2.2f)
                drawLine(tint, Offset(w * 0.68f, h * 0.36f), Offset(w * 0.58f, h * 0.5f), strokeWidth = 2.2f)
                drawLine(tint, Offset(w * 0.68f, h * 0.64f), Offset(w * 0.58f, h * 0.5f), strokeWidth = 2.2f)
            }
            "wipe_right", "slide_right" -> {
                drawRect(tint.copy(alpha = 0.32f), Offset(w * 0.49f, h * 0.2f), Size(w * 0.36f, h * 0.6f))
                drawLine(tint, Offset(w * 0.48f, h * 0.15f), Offset(w * 0.48f, h * 0.85f), strokeWidth = 2.6f)
                drawLine(tint, Offset(w * 0.18f, h * 0.5f), Offset(w * 0.40f, h * 0.5f), strokeWidth = 2.2f)
                drawLine(tint, Offset(w * 0.32f, h * 0.36f), Offset(w * 0.42f, h * 0.5f), strokeWidth = 2.2f)
                drawLine(tint, Offset(w * 0.32f, h * 0.64f), Offset(w * 0.42f, h * 0.5f), strokeWidth = 2.2f)
            }
            "wipe_up" -> {
                drawRect(tint.copy(alpha = 0.32f), Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.32f))
                drawLine(tint, Offset(w * 0.14f, h * 0.52f), Offset(w * 0.86f, h * 0.52f), strokeWidth = 2.4f)
                drawLine(tint, Offset(w * 0.5f, h * 0.82f), Offset(w * 0.5f, h * 0.60f), strokeWidth = 2.2f)
            }
            "wipe_down" -> {
                drawRect(tint.copy(alpha = 0.32f), Offset(w * 0.18f, h * 0.50f), Size(w * 0.64f, h * 0.32f))
                drawLine(tint, Offset(w * 0.14f, h * 0.48f), Offset(w * 0.86f, h * 0.48f), strokeWidth = 2.4f)
                drawLine(tint, Offset(w * 0.5f, h * 0.18f), Offset(w * 0.5f, h * 0.40f), strokeWidth = 2.2f)
            }
            "wipe_radial" -> {
                drawCircle(tint, radius = w * 0.36f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawCircle(tint.copy(alpha = 0.55f), radius = w * 0.18f, center = Offset(w * 0.5f, h * 0.5f))
            }
            "wipe_diagonal" -> {
                val tri = Path().apply {
                    moveTo(w * 0.14f, h * 0.16f)
                    lineTo(w * 0.86f, h * 0.16f)
                    lineTo(w * 0.14f, h * 0.84f)
                    close()
                }
                drawPath(tri, tint.copy(alpha = 0.35f))
                drawLine(tint, Offset(w * 0.14f, h * 0.84f), Offset(w * 0.86f, h * 0.16f), strokeWidth = 2.6f)
            }
            "whip_zoom", "zoom_blur", "zoom_bounce" -> {
                drawRect(tint, Offset(w * 0.16f, h * 0.18f), Size(w * 0.68f, h * 0.64f), style = stroke)
                drawRect(tint.copy(alpha = 0.6f), Offset(w * 0.32f, h * 0.32f), Size(w * 0.36f, h * 0.36f))
            }
            "zoom_out" -> {
                drawRect(tint.copy(alpha = 0.45f), Offset(w * 0.16f, h * 0.18f), Size(w * 0.68f, h * 0.64f), style = stroke)
                drawRect(tint, Offset(w * 0.34f, h * 0.34f), Size(w * 0.32f, h * 0.32f), style = stroke)
            }
            "zoom_rotate", "spin_in" -> {
                drawArc(
                    color = tint,
                    startAngle = -35f,
                    sweepAngle = 250f,
                    useCenter = false,
                    topLeft = Offset(w * 0.18f, h * 0.18f),
                    size = Size(w * 0.64f, h * 0.64f),
                    style = stroke,
                )
            }
            "glitch" -> {
                drawRect(Color(0xFF00E5C4), Offset(w * 0.14f, h * 0.24f), Size(w * 0.56f, h * 0.16f))
                drawRect(Color(0xFFFF4D6D), Offset(w * 0.30f, h * 0.46f), Size(w * 0.56f, h * 0.16f))
                drawRect(tint, Offset(w * 0.18f, h * 0.68f), Size(w * 0.48f, h * 0.12f))
            }
            else -> {
                drawLine(tint, Offset(w * 0.18f, h * 0.5f), Offset(w * 0.36f, h * 0.25f), strokeWidth = 2.4f)
                drawLine(tint, Offset(w * 0.36f, h * 0.25f), Offset(w * 0.62f, h * 0.75f), strokeWidth = 2.4f)
                drawLine(tint, Offset(w * 0.62f, h * 0.75f), Offset(w * 0.82f, h * 0.5f), strokeWidth = 2.4f)
            }
        }
    }
}

/**
 * Real-time wipe mask, black/white/flash dip, and glitch bar overlay rendered on top
 * of the live video monitor during active clip transitions.
 */
@Composable
fun TransitionWipeAndDipOverlay(
    frame: TransitionFrameState,
    modifier: Modifier = Modifier,
) {
    val hasOverlay = frame.wipeType != TransitionWipeType.NONE ||
        frame.dipAlpha > 0.01f ||
        frame.glitchAmount > 0.01f
    if (!hasOverlay) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Directional / Iris / Diagonal wipe masks
        when (frame.wipeType) {
            TransitionWipeType.LEFT -> {
                val edgeX = frame.wipeProgress.coerceIn(0f, 1f) * w
                drawRect(Color.Black, Offset(edgeX, 0f), Size((w - edgeX).coerceAtLeast(0f), h))
                drawLine(LuminousTeal.copy(alpha = 0.85f), Offset(edgeX, 0f), Offset(edgeX, h), strokeWidth = 4f)
            }
            TransitionWipeType.RIGHT -> {
                val maskW = (1f - frame.wipeProgress.coerceIn(0f, 1f)) * w
                drawRect(Color.Black, Offset(0f, 0f), Size(maskW, h))
                drawLine(LuminousTeal.copy(alpha = 0.85f), Offset(maskW, 0f), Offset(maskW, h), strokeWidth = 4f)
            }
            TransitionWipeType.UP -> {
                val edgeY = frame.wipeProgress.coerceIn(0f, 1f) * h
                drawRect(Color.Black, Offset(0f, edgeY), Size(w, (h - edgeY).coerceAtLeast(0f)))
                drawLine(LuminousTeal.copy(alpha = 0.85f), Offset(0f, edgeY), Offset(w, edgeY), strokeWidth = 4f)
            }
            TransitionWipeType.DOWN -> {
                val maskH = (1f - frame.wipeProgress.coerceIn(0f, 1f)) * h
                drawRect(Color.Black, Offset(0f, 0f), Size(w, maskH))
                drawLine(LuminousTeal.copy(alpha = 0.85f), Offset(0f, maskH), Offset(w, maskH), strokeWidth = 4f)
            }
            TransitionWipeType.RADIAL -> {
                val maxR = kotlin.math.hypot(w.toDouble(), h.toDouble()).toFloat() * 0.55f
                val r = (frame.wipeProgress.coerceIn(0f, 1f) * maxR).coerceAtLeast(1f)
                val outer = Path().apply { addRect(Rect(0f, 0f, w, h)) }
                val hole = Path().apply { addOval(Rect(w / 2f - r, h / 2f - r, w / 2f + r, h / 2f + r)) }
                val mask = Path.combine(PathOperation.Difference, outer, hole)
                drawPath(mask, Color.Black)
                drawCircle(LuminousTeal.copy(alpha = 0.8f), radius = r, center = Offset(w / 2f, h / 2f), style = Stroke(width = 4f))
            }
            TransitionWipeType.DIAGONAL -> {
                val t = frame.wipeProgress.coerceIn(0f, 1f)
                if (t < 0.99f) {
                    val cut = t * (w + h)
                    val edgeStart = Offset(cut.coerceIn(0f, w), (cut - w).coerceIn(0f, h))
                    val edgeEnd = Offset((cut - h).coerceIn(0f, w), cut.coerceIn(0f, h))
                    val maskPath = Path().apply {
                        moveTo(edgeStart.x, edgeStart.y)
                        lineTo(w, edgeStart.y)
                        lineTo(w, h)
                        lineTo(edgeEnd.x, h)
                        lineTo(edgeEnd.x, edgeEnd.y)
                        close()
                    }
                    drawPath(maskPath, Color.Black)
                    drawLine(LuminousTeal.copy(alpha = 0.9f), edgeStart, edgeEnd, strokeWidth = 5f)
                }
            }
            TransitionWipeType.NONE -> Unit
        }

        // Glitch chromatic split bands
        if (frame.glitchAmount > 0.01f) {
            val a = (frame.glitchAmount * 0.42f).coerceIn(0f, 0.55f)
            drawRect(Color(0xFF00E5C4).copy(alpha = a), Offset(0f, h * 0.18f), Size(w, h * 0.09f))
            drawRect(Color(0xFFFF3B6B).copy(alpha = a), Offset(0f, h * 0.46f), Size(w, h * 0.12f))
            drawRect(Color(0xFFFFFFFF).copy(alpha = a * 0.6f), Offset(0f, h * 0.74f), Size(w, h * 0.05f))
        }

        // Black / White / Warm Flash dip
        if (frame.dipAlpha > 0.01f) {
            drawRect(Color(frame.dipColorHex).copy(alpha = frame.dipAlpha.coerceIn(0f, 1f)))
        }
    }
}
