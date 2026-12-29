package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.EditorCatalog
import com.example.data.KeyframePoint
import com.example.data.StickerOverlayItem
import com.example.data.TextOverlayItem
import com.example.data.VideoProject
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.LuminousTeal
import com.example.ui.theme.StudioVoid
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class InterpolatedKeyframe(
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
)

fun interpolateKeyframes(
    keyframes: List<KeyframePoint>,
    timeFrac: Float,
): InterpolatedKeyframe {
    if (keyframes.isEmpty()) return InterpolatedKeyframe()
    val sorted = keyframes.sortedBy { it.timeFrac }
    val clamped = timeFrac.coerceIn(0f, 1f).toDouble()
    if (sorted.size == 1 || clamped <= sorted.first().timeFrac) {
        val k = sorted.first()
        return InterpolatedKeyframe(
            scale = k.scale.toFloat(),
            rotationDeg = k.rotationDeg.toFloat(),
            opacity = k.opacity.toFloat().coerceIn(0.1f, 1f),
            offsetX = k.offsetX.toFloat(),
            offsetY = k.offsetY.toFloat(),
        )
    }
    if (clamped >= sorted.last().timeFrac) {
        val k = sorted.last()
        return InterpolatedKeyframe(
            scale = k.scale.toFloat(),
            rotationDeg = k.rotationDeg.toFloat(),
            opacity = k.opacity.toFloat().coerceIn(0.1f, 1f),
            offsetX = k.offsetX.toFloat(),
            offsetY = k.offsetY.toFloat(),
        )
    }
    for (i in 0 until sorted.lastIndex) {
        val a = sorted[i]
        val b = sorted[i + 1]
        if (clamped in a.timeFrac..b.timeFrac) {
            val span = (b.timeFrac - a.timeFrac).coerceAtLeast(0.0001)
            val t = ((clamped - a.timeFrac) / span).toFloat()
            return InterpolatedKeyframe(
                scale = lerpF(a.scale.toFloat(), b.scale.toFloat(), t),
                rotationDeg = lerpF(a.rotationDeg.toFloat(), b.rotationDeg.toFloat(), t),
                opacity = lerpF(a.opacity.toFloat(), b.opacity.toFloat(), t).coerceIn(0.1f, 1f),
                offsetX = lerpF(a.offsetX.toFloat(), b.offsetX.toFloat(), t),
                offsetY = lerpF(a.offsetY.toFloat(), b.offsetY.toFloat(), t),
            )
        }
    }
    return InterpolatedKeyframe()
}

private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

fun buildProColorFilter(
    brightness: Float,
    contrast: Float,
    saturation: Float,
    warmth: Float,
    tint: Float,
    sharpen: Float,
): ColorFilter {
    val satMatrix = ColorMatrix().apply { setToSaturation(saturation.coerceIn(0f, 2.2f)) }
    val c = (contrast + sharpen * 0.28f).coerceIn(0.4f, 2.3f)
    val t = (-0.5f * c + 0.5f) * 255f + (brightness * 120f)
    val rGain = (1f + warmth * 0.18f).coerceIn(0.6f, 1.4f)
    val gGain = (1f + tint * 0.12f).coerceIn(0.6f, 1.4f)
    val bGain = (1f - warmth * 0.18f).coerceIn(0.6f, 1.4f)
    val matrixArray = floatArrayOf(
        c * rGain, 0f, 0f, 0f, t + warmth * 18f,
        0f, c * gGain, 0f, 0f, t + tint * 10f,
        0f, 0f, c * bGain, 0f, t - warmth * 18f,
        0f, 0f, 0f, 1f, 0f,
    )
    satMatrix.timesAssign(ColorMatrix(matrixArray))
    return ColorFilter.colorMatrix(satMatrix)
}

@Composable
fun CanvasBackdropLayer(
    project: VideoProject,
    modifier: Modifier = Modifier,
) {
    val bg = EditorCatalog.canvasBgById(project.canvasBgId)
    if (bg.isBlur) {
        FrameCutPosterImage(
            project = project,
            contentDescription = "Blurred canvas background",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .fillMaxSize()
                .blur(18.dp)
                .alpha(0.45f),
        )
    } else {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(Color(bg.startHex), Color(bg.endHex))
                    )
                )
        )
    }
}

@Composable
fun VideoEffectOverlay(
    effectId: String,
    intensity: Float,
    vignette: Float,
    phase: Float,
    modifier: Modifier = Modifier,
) {
    val clamped = intensity.coerceIn(0f, 1f)
    val vig = vignette.coerceIn(0f, 1f)
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        when (effectId) {
            "film_grain" -> {
                val count = (45 + 75 * clamped).toInt()
                for (i in 0 until count) {
                    val x = abs(sin(i * 12.9898f + phase * 3.1f)) * w
                    val y = abs(cos(i * 78.233f + phase * 2.4f)) * h
                    drawCircle(
                        color = if (i % 2 == 0) Color.White.copy(alpha = 0.22f * clamped)
                        else Color.Black.copy(alpha = 0.24f * clamped),
                        radius = 1.6f + (i % 3) * 0.6f,
                        center = Offset(x, y),
                    )
                }
            }

            "vhs" -> {
                var y = 0f
                while (y < h) {
                    drawLine(
                        color = Color.Black.copy(alpha = 0.22f * clamped),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 2f,
                    )
                    y += 8f
                }
                val barY = ((phase * 0.35f) % 1f) * h
                drawRect(
                    color = Color.White.copy(alpha = 0.14f * clamped),
                    topLeft = Offset(0f, barY),
                    size = Size(w, 12f),
                )
            }

            "glitch_rgb" -> {
                val shift = (6f + 16f * clamped) * sin(phase * 14f)
                drawRect(
                    color = Color(0xFFFF2D55).copy(alpha = 0.16f * clamped),
                    topLeft = Offset(shift, h * 0.18f),
                    size = Size(w, h * 0.12f),
                )
                drawRect(
                    color = Color(0xFF00E5C4).copy(alpha = 0.16f * clamped),
                    topLeft = Offset(-shift, h * 0.54f),
                    size = Size(w, h * 0.1f),
                )
            }

            "light_leak" -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFB547).copy(alpha = 0.55f * clamped),
                            Color(0xFFFF4D6D).copy(alpha = 0.22f * clamped),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.1f, h * 0.2f),
                        radius = w * 0.85f,
                    ),
                    radius = w * 0.85f,
                    center = Offset(w * 0.1f, h * 0.2f),
                )
            }

            "vignette_glow" -> {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.65f * clamped),
                        ),
                        center = Offset(w / 2f, h / 2f),
                        radius = w.coerceAtLeast(h) * 0.68f,
                    )
                )
            }

            "sparkle" -> {
                val count = (10 + 14 * clamped).toInt()
                for (i in 0 until count) {
                    val sx = abs(sin(i * 4.17f + 0.7f)) * w
                    val sy = abs(cos(i * 3.13f + 0.2f)) * h
                    val r = (4f + 8f * abs(sin(phase * 3f + i))) * (0.5f + clamped * 0.6f)
                    drawCircle(
                        color = Color(0xFFFFF1B8).copy(alpha = 0.45f * clamped),
                        radius = r,
                        center = Offset(sx, sy),
                    )
                }
            }

            "chromatic" -> {
                drawRect(
                    color = Color(0xFFFF3B7F).copy(alpha = 0.35f * clamped),
                    style = Stroke(width = 8f),
                )
                drawRect(
                    color = Color(0xFF00E5C4).copy(alpha = 0.35f * clamped),
                    topLeft = Offset(4f, 4f),
                    size = Size((w - 8f).coerceAtLeast(0f), (h - 8f).coerceAtLeast(0f)),
                    style = Stroke(width = 4f),
                )
            }

            "neon_edge" -> {
                drawRect(
                    brush = Brush.linearGradient(listOf(ElectricCoral, LuminousTeal)),
                    alpha = 0.85f * clamped,
                    style = Stroke(width = 10f),
                )
            }

            "cinemascope" -> {
                val barH = h * (0.11f + 0.05f * clamped)
                drawRect(color = Color.Black, topLeft = Offset.Zero, size = Size(w, barH))
                drawRect(color = Color.Black, topLeft = Offset(0f, h - barH), size = Size(w, barH))
            }

            "soft_blur" -> {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.22f * clamped),
                        ),
                        center = Offset(w / 2f, h / 2f),
                        radius = w.coerceAtLeast(h) * 0.72f,
                    )
                )
            }
        }

        if (vig > 0.02f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.72f * vig),
                    ),
                    center = Offset(w / 2f, h / 2f),
                    radius = w.coerceAtLeast(h) * 0.65f,
                )
            )
        }
    }
}

@Composable
fun AspectSafeGuidesOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val guideColor = Color.White.copy(alpha = 0.32f)
        // Rule of thirds
        drawLine(guideColor, Offset(w / 3f, 0f), Offset(w / 3f, h), 1.5f)
        drawLine(guideColor, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h), 1.5f)
        drawLine(guideColor, Offset(0f, h / 3f), Offset(w, h / 3f), 1.5f)
        drawLine(guideColor, Offset(0f, h * 2f / 3f), Offset(w, h * 2f / 3f), 1.5f)
        // Safe action margin
        drawRect(
            color = LuminousTeal.copy(alpha = 0.35f),
            topLeft = Offset(w * 0.08f, h * 0.08f),
            size = Size(w * 0.84f, h * 0.84f),
            style = Stroke(width = 1.5f),
        )
    }
}

@Composable
fun InteractiveOverlaysLayer(
    project: VideoProject,
    playFrac: Float,
    selectedTextId: String?,
    selectedStickerId: String?,
    onSelectText: (String) -> Unit,
    onSelectSticker: (String) -> Unit,
    onMoveText: (id: String, xFrac: Double, yFrac: Double) -> Unit,
    onMoveSticker: (id: String, xFrac: Double, yFrac: Double) -> Unit,
    onMovePip: (xFrac: Double, yFrac: Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val boxW = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
        val boxH = with(density) { maxHeight.toPx().coerceAtLeast(1f) }

        // PiP Overlay Layer
        if (!project.overlayUri.isNullOrBlank()) {
            val pipSizeDp = (88f * project.overlayScale.toFloat().coerceIn(0.2f, 0.9f)).dp
            val pipShape = when (project.overlayMask) {
                "circle" -> CircleShape
                "full" -> RoundedCornerShape(0.dp)
                else -> RoundedCornerShape(10.dp)
            }
            val pipPx = with(density) { pipSizeDp.toPx() }
            val cx = (project.overlayX.toFloat() * boxW - pipPx / 2f).roundToInt()
            val cy = (project.overlayY.toFloat() * boxH - pipPx / 2f).roundToInt()
            AsyncImage(
                model = project.overlayUri,
                contentDescription = "Picture in picture overlay",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .offset { IntOffset(cx, cy) }
                    .size(pipSizeDp)
                    .alpha(project.overlayOpacity.toFloat().coerceIn(0.1f, 1f))
                    .clip(pipShape)
                    .border(1.5.dp, Color.White.copy(alpha = 0.7f), pipShape)
                    .pointerInput(project.overlayUri, boxW, boxH) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val nx = (project.overlayX + dragAmount.x / boxW).coerceIn(0.1, 0.9)
                            val ny = (project.overlayY + dragAmount.y / boxH).coerceIn(0.1, 0.9)
                            onMovePip(nx, ny)
                        }
                    },
            )
        }

        // Draggable Text Overlays
        project.textOverlays.forEach { item ->
            val visible = playFrac.toDouble() in item.startFrac..item.endFrac
            if (!visible) return@forEach
            val isSelected = item.id == selectedTextId
            val animAlpha = if (item.animationId == "fade") {
                (0.35f + 0.65f * abs(sin(playFrac * 6f))).coerceIn(0.35f, 1f)
            } else 1f
            val animScale = when (item.animationId) {
                "pop" -> 1f + 0.08f * sin(playFrac * 12f)
                else -> 1f
            }
            val animShiftY = when (item.animationId) {
                "bounce" -> -8f * abs(sin(playFrac * 10f))
                "slide" -> 10f * sin(playFrac * 6f)
                else -> 0f
            }
            val displayText = if (item.animationId == "typewriter") {
                val count = ((item.text.length * ((playFrac * 1.4f).coerceIn(0.25f, 1f)))).toInt()
                    .coerceIn(1, item.text.length.coerceAtLeast(1))
                item.text.take(count)
            } else item.text

            val textColor = Color(item.colorHex)
            val fontFamily = when (item.styleId) {
                "mono", "typewriter" -> FontFamily.Monospace
                "editorial" -> FontFamily.Serif
                else -> FontFamily.Default
            }
            val weight = when (item.styleId) {
                "bold", "neon" -> FontWeight.ExtraBold
                "editorial" -> FontWeight.SemiBold
                else -> FontWeight.Medium
            }
            val fontStyle = if (item.styleId == "editorial") FontStyle.Italic else FontStyle.Normal
            val ox = (item.xFrac.toFloat() * boxW - 56f).roundToInt()
            val oy = (item.yFrac.toFloat() * boxH - 18f).roundToInt()

            Box(
                modifier = Modifier
                    .offset { IntOffset(ox, oy) }
                    .graphicsLayer {
                        alpha = animAlpha
                        scaleX = item.scale.toFloat().coerceIn(0.6f, 2.2f) * animScale
                        scaleY = item.scale.toFloat().coerceIn(0.6f, 2.2f) * animScale
                        translationY = animShiftY
                    }
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        when {
                            item.styleId == "neon" -> StudioVoid.copy(alpha = 0.6f)
                            item.bgEnabled -> StudioVoid.copy(alpha = 0.78f)
                            else -> Color.Transparent
                        }
                    )
                    .border(
                        width = if (isSelected) 1.5.dp else if (item.styleId == "neon") 1.dp else 0.dp,
                        color = when {
                            isSelected -> ElectricCoral
                            item.styleId == "neon" -> textColor.copy(alpha = 0.85f)
                            else -> Color.Transparent
                        },
                        shape = RoundedCornerShape(6.dp),
                    )
                    .clickable { onSelectText(item.id) }
                    .pointerInput(item.id, boxW, boxH) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val nx = (item.xFrac + dragAmount.x / boxW).coerceIn(0.08, 0.92)
                            val ny = (item.yFrac + dragAmount.y / boxH).coerceIn(0.08, 0.92)
                            onMoveText(item.id, nx, ny)
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = displayText,
                    color = textColor,
                    fontSize = 13.sp,
                    fontWeight = weight,
                    fontStyle = fontStyle,
                    fontFamily = fontFamily,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Draggable Stickers & Badges
        project.stickerOverlays.forEach { stk ->
            val isSelected = stk.id == selectedStickerId
            val isBadge = stk.category == "Badges"
            val ox = (stk.xFrac.toFloat() * boxW - 22f).roundToInt()
            val oy = (stk.yFrac.toFloat() * boxH - 22f).roundToInt()
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset { IntOffset(ox, oy) }
                    .graphicsLayer {
                        scaleX = stk.scale.toFloat().coerceIn(0.5f, 2.5f)
                        scaleY = stk.scale.toFloat().coerceIn(0.5f, 2.5f)
                        rotationZ = stk.rotationDeg.toFloat()
                    }
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isBadge) ElectricCoral else Color.Transparent)
                    .border(
                        width = if (isSelected) 1.5.dp else 0.dp,
                        color = if (isSelected) LuminousTeal else Color.Transparent,
                        shape = RoundedCornerShape(8.dp),
                    )
                    .clickable { onSelectSticker(stk.id) }
                    .pointerInput(stk.id, boxW, boxH) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val nx = (stk.xFrac + dragAmount.x / boxW).coerceIn(0.06, 0.94)
                            val ny = (stk.yFrac + dragAmount.y / boxH).coerceIn(0.06, 0.94)
                            onMoveSticker(stk.id, nx, ny)
                        }
                    }
                    .padding(horizontal = if (isBadge) 8.dp else 4.dp, vertical = 3.dp),
            ) {
                Text(
                    text = stk.glyph,
                    color = Color.White,
                    fontSize = if (isBadge) 11.sp else 24.sp,
                    fontWeight = if (isBadge) FontWeight.ExtraBold else FontWeight.Normal,
                )
            }
        }
    }
}
