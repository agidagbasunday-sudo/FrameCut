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
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.Path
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
import com.example.data.VideoProject
import com.example.ui.theme.AmberGold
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

/**
 * Shared 4x5 color matrix array used by BOTH Compose ColorFilter (poster preview)
 * AND Android RenderEffect (real-time hardware grading on live ExoPlayer video frames).
 */
fun buildProColorMatrixValues(
    brightness: Float,
    contrast: Float,
    saturation: Float,
    warmth: Float,
    tint: Float,
    sharpen: Float,
): FloatArray {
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
    return satMatrix.values
}

fun buildProColorFilter(
    brightness: Float,
    contrast: Float,
    saturation: Float,
    warmth: Float,
    tint: Float,
    sharpen: Float,
): ColorFilter {
    return ColorFilter.colorMatrix(
        ColorMatrix(buildProColorMatrixValues(brightness, contrast, saturation, warmth, tint, sharpen))
    )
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

            "retro_sepia" -> {
                drawRect(color = Color(0xFFD99B4E).copy(alpha = 0.26f * clamped))
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0xFF3E2610).copy(alpha = 0.55f * clamped)),
                        center = Offset(w / 2f, h / 2f),
                        radius = w.coerceAtLeast(h) * 0.7f,
                    )
                )
            }

            "rec_hud" -> {
                val pad = 16f
                val corner = 24f
                val c = Color.White.copy(alpha = 0.85f * clamped)
                // Viewfinder corners
                drawLine(c, Offset(pad, pad), Offset(pad + corner, pad), 3f)
                drawLine(c, Offset(pad, pad), Offset(pad, pad + corner), 3f)
                drawLine(c, Offset(w - pad, pad), Offset(w - pad - corner, pad), 3f)
                drawLine(c, Offset(w - pad, pad), Offset(w - pad, pad + corner), 3f)
                drawLine(c, Offset(pad, h - pad), Offset(pad + corner, h - pad), 3f)
                drawLine(c, Offset(pad, h - pad), Offset(pad, h - pad - corner), 3f)
                drawLine(c, Offset(w - pad, h - pad), Offset(w - pad - corner, h - pad), 3f)
                drawLine(c, Offset(w - pad, h - pad), Offset(w - pad, h - pad - corner), 3f)
                // Blinking red REC dot
                val blink = if (sin(phase * 4f) > 0f) 1f else 0.25f
                drawCircle(
                    color = Color(0xFFFF3B5C).copy(alpha = blink * clamped),
                    radius = 7f,
                    center = Offset(pad + 18f, pad + 18f),
                )
            }

            "polaroid" -> {
                drawRect(color = Color.White.copy(alpha = 0.9f * clamped), topLeft = Offset.Zero, size = Size(w, 18f))
                drawRect(color = Color.White.copy(alpha = 0.9f * clamped), topLeft = Offset.Zero, size = Size(18f, h))
                drawRect(color = Color.White.copy(alpha = 0.9f * clamped), topLeft = Offset(w - 18f, 0f), size = Size(18f, h))
                drawRect(color = Color.White.copy(alpha = 0.92f * clamped), topLeft = Offset(0f, h - 42f), size = Size(w, 42f))
            }

            "glitch_rgb" -> {
                val shift = (6f + 16f * clamped) * sin(phase * 14f)
                drawRect(
                    color = Color(0xFFFF2D55).copy(alpha = 0.18f * clamped),
                    topLeft = Offset(shift, h * 0.18f),
                    size = Size(w, h * 0.12f),
                )
                drawRect(
                    color = Color(0xFF00E5C4).copy(alpha = 0.18f * clamped),
                    topLeft = Offset(-shift, h * 0.54f),
                    size = Size(w, h * 0.1f),
                )
                drawRect(
                    color = Color.White.copy(alpha = 0.12f * clamped),
                    topLeft = Offset(0f, h * abs(sin(phase * 5f))),
                    size = Size(w, 4f),
                )
            }

            "chromatic" -> {
                val shift = 3f + 8f * clamped
                drawRect(
                    color = Color(0xFFFF3B7F).copy(alpha = 0.16f * clamped),
                    topLeft = Offset(shift, h * 0.2f),
                    size = Size(w, 5f + 5f * clamped),
                )
                drawRect(
                    color = Color(0xFF00E5C4).copy(alpha = 0.16f * clamped),
                    topLeft = Offset(-shift, h * 0.72f),
                    size = Size(w, 5f + 5f * clamped),
                )
            }

            "prism_shift" -> {
                val ox = sin(phase * 3f) * 18f * clamped
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color(0xFFFF3B7F).copy(alpha = 0.18f * clamped),
                            Color.Transparent,
                            Color(0xFF00E5C4).copy(alpha = 0.18f * clamped),
                        )
                    ),
                    topLeft = Offset(ox, 0f),
                    size = Size(w, h),
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color(0xFF7C3AED).copy(alpha = 0.15f * clamped),
                            Color.Transparent,
                            Color(0xFFFFB547).copy(alpha = 0.15f * clamped),
                        )
                    ),
                )
            }

            "fire_rise" -> {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xFFFF4D1A).copy(alpha = 0.22f * clamped)),
                        startY = h * 0.5f,
                        endY = h,
                    )
                )
                repeat(5) { index ->
                    val x = w * (0.16f + index * 0.17f)
                    val sway = sin(phase * 2.4f + index) * w * 0.025f
                    val base = h * 0.98f
                    val tip = h * (0.61f + (index % 3) * 0.06f)
                    val flame = Path().apply {
                        moveTo(x - w * 0.07f, base)
                        quadraticTo(x - w * 0.02f, h * 0.8f, x + sway, tip)
                        quadraticTo(x + w * 0.09f, h * 0.8f, x + w * 0.07f, base)
                        close()
                    }
                    drawPath(
                        path = flame,
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFFFFE08A), Color(0xFFFF6B1A), Color(0xFFE32636)),
                            startY = tip,
                            endY = base,
                        ),
                        alpha = 0.58f * clamped,
                    )
                }
            }

            "thunder" -> {
                val flash = 0.12f + 0.12f * abs(sin(phase * 2.2f))
                drawRect(color = Color(0xFF9CCBFF).copy(alpha = flash * clamped))
                val bolt = Path().apply {
                    moveTo(w * 0.62f, h * 0.08f)
                    lineTo(w * 0.44f, h * 0.48f)
                    lineTo(w * 0.56f, h * 0.48f)
                    lineTo(w * 0.37f, h * 0.92f)
                    lineTo(w * 0.68f, h * 0.39f)
                    lineTo(w * 0.55f, h * 0.39f)
                    close()
                }
                drawPath(bolt, Color(0xFFE7F3FF).copy(alpha = 0.8f * clamped))
                drawPath(bolt, Color(0xFF60A5FA).copy(alpha = 0.45f * clamped), style = Stroke(width = 5f))
            }

            "cyber_grid" -> {
                val gridColor = LuminousTeal.copy(alpha = 0.25f * clamped)
                val step = (w / 7f).coerceAtLeast(20f)
                var x = step
                while (x < w) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, h), 1.5f)
                    x += step
                }
                val shiftY = ((phase * 30f) % step)
                var y = shiftY
                while (y < h) {
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), 1.5f)
                    y += step
                }
                drawRect(
                    color = ElectricCoral.copy(alpha = 0.35f * clamped),
                    style = Stroke(width = 6f),
                )
            }

            "strobe" -> {
                val pulse = if (sin(phase * 18f) > 0.4f) 0.42f else 0f
                drawRect(color = Color.White.copy(alpha = pulse * clamped))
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

            "sunset_flare" -> {
                val fx = w * (0.22f + 0.12f * sin(phase * 0.8f))
                val fy = h * 0.18f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFF7D1).copy(alpha = 0.7f * clamped),
                            Color(0xFFFF9F43).copy(alpha = 0.32f * clamped),
                            Color.Transparent,
                        ),
                        center = Offset(fx, fy),
                        radius = w * 0.6f,
                    ),
                    radius = w * 0.6f,
                    center = Offset(fx, fy),
                )
                drawCircle(
                    color = Color(0xFFFF4D6D).copy(alpha = 0.22f * clamped),
                    radius = 24f,
                    center = Offset(w * 0.65f, h * 0.62f),
                )
                drawCircle(
                    color = Color(0xFF00E5C4).copy(alpha = 0.2f * clamped),
                    radius = 14f,
                    center = Offset(w * 0.76f, h * 0.76f),
                )
            }

            "dream_bloom" -> {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFE5F1).copy(alpha = 0.28f * clamped),
                            Color(0xFFC084FC).copy(alpha = 0.14f * clamped),
                            Color.Transparent,
                        ),
                        center = Offset(w / 2f, h * 0.42f),
                        radius = w.coerceAtLeast(h) * 0.75f,
                    )
                )
            }

            "bokeh" -> {
                val count = (8 + 10 * clamped).toInt()
                val colors = listOf(Color(0xFFFFB547), Color(0xFFFF4D6D), Color(0xFF00E5C4), Color(0xFFC084FC))
                for (i in 0 until count) {
                    val bx = abs(sin(i * 3.7f + phase * 0.25f)) * w
                    val by = abs(cos(i * 2.9f + phase * 0.2f)) * h
                    val r = 16f + (i % 4) * 14f * clamped
                    drawCircle(
                        color = colors[i % colors.size].copy(alpha = 0.2f * clamped),
                        radius = r,
                        center = Offset(bx, by),
                    )
                }
            }

            "disco_pulse" -> {
                val tint = when (((phase * 3f).toInt()) % 4) {
                    0 -> ElectricCoral
                    1 -> LuminousTeal
                    2 -> AmberGold
                    else -> Color(0xFFA855F7)
                }
                val beat = 0.12f + 0.18f * abs(sin(phase * 9f))
                drawRect(color = tint.copy(alpha = beat * clamped))
            }

            "speed_lines" -> {
                val cx = w / 2f
                val cy = h / 2f
                val outer = w.coerceAtLeast(h) * 0.85f
                val rays = 24
                for (i in 0 until rays) {
                    val angle = (i * (360f / rays) + phase * 8f) * (Math.PI / 180.0)
                    val inner = outer * (0.42f + 0.12f * abs(sin(i * 2.1f + phase * 6f)))
                    drawLine(
                        color = Color.White.copy(alpha = 0.48f * clamped),
                        start = Offset(cx + (cos(angle) * inner).toFloat(), cy + (sin(angle) * inner).toFloat()),
                        end = Offset(cx + (cos(angle) * outer).toFloat(), cy + (sin(angle) * outer).toFloat()),
                        strokeWidth = 2.5f + (i % 3),
                    )
                }
            }

            "rain_streaks" -> {
                val count = (26 + 34 * clamped).toInt()
                for (i in 0 until count) {
                    val x = abs(sin(i * 19.3f)) * w
                    val y = ((abs(cos(i * 7.1f)) * h + phase * 180f * (1f + (i % 3) * 0.3f)) % (h + 40f)) - 20f
                    drawLine(
                        color = Color(0xFFD0E8FF).copy(alpha = 0.45f * clamped),
                        start = Offset(x, y),
                        end = Offset(x - 6f, y + 26f),
                        strokeWidth = 2f,
                    )
                }
            }

            "snow_drift" -> {
                val count = (24 + 30 * clamped).toInt()
                for (i in 0 until count) {
                    val x = (abs(sin(i * 11.7f)) * w + sin(phase * 1.4f + i) * 14f + w) % w
                    val y = ((abs(cos(i * 5.9f)) * h + phase * 55f * (0.8f + (i % 3) * 0.25f)) % (h + 12f))
                    drawCircle(
                        color = Color.White.copy(alpha = 0.65f * clamped),
                        radius = 2.2f + (i % 3) * 1.5f,
                        center = Offset(x, y),
                    )
                }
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

            "neon_edge" -> {
                drawRect(
                    brush = Brush.linearGradient(listOf(ElectricCoral, LuminousTeal)),
                    alpha = 0.85f * clamped,
                    style = Stroke(width = 10f),
                )
            }

            "mirror_frame" -> {
                drawLine(
                    brush = Brush.verticalGradient(listOf(ElectricCoral, LuminousTeal)),
                    start = Offset(w / 2f, 0f),
                    end = Offset(w / 2f, h),
                    strokeWidth = 3f,
                )
                drawRect(
                    color = LuminousTeal.copy(alpha = 0.14f * clamped),
                    topLeft = Offset(w / 2f, 0f),
                    size = Size(w / 2f, h),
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
        drawLine(guideColor, Offset(w / 3f, 0f), Offset(w / 3f, h), 1.5f)
        drawLine(guideColor, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h), 1.5f)
        drawLine(guideColor, Offset(0f, h / 3f), Offset(w, h / 3f), 1.5f)
        drawLine(guideColor, Offset(0f, h * 2f / 3f), Offset(w, h * 2f / 3f), 1.5f)
        drawRect(
            color = LuminousTeal.copy(alpha = 0.35f),
            topLeft = Offset(w * 0.08f, h * 0.08f),
            size = Size(w * 0.84f, h * 0.84f),
            style = Stroke(width = 1.5f),
        )
    }
}

private fun isVideoOverlayUri(uri: String): Boolean {
    val lower = uri.lowercase()
    return lower.endsWith(".mp4") || lower.endsWith(".mov") || lower.endsWith(".mkv") ||
        lower.endsWith(".webm") || lower.endsWith(".3gp") || lower.contains("/video/")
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
    isPlaying: Boolean = true,
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val boxW = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
        val boxH = with(density) { maxHeight.toPx().coerceAtLeast(1f) }

        // PiP Overlay Layer (plays REAL synced video if it's a video/reaction clip, else image)
        val pipUri = project.overlayUri
        if (!pipUri.isNullOrBlank()) {
            val pipSizeDp = (92f * project.overlayScale.toFloat().coerceIn(0.25f, 1.0f)).dp
            val pipShape = when (project.overlayMask) {
                "circle" -> CircleShape
                "full" -> RoundedCornerShape(0.dp)
                else -> RoundedCornerShape(12.dp)
            }
            val pipPx = with(density) { pipSizeDp.toPx() }
            val cx = (project.overlayX.toFloat() * boxW - pipPx / 2f).roundToInt()
            val cy = (project.overlayY.toFloat() * boxH - pipPx / 2f).roundToInt()
            val isVid = remember(pipUri) { isVideoOverlayUri(pipUri) }
            val pipMod = Modifier
                .offset { IntOffset(cx, cy) }
                .size(pipSizeDp)
                .alpha(project.overlayOpacity.toFloat().coerceIn(0.1f, 1f))
                .clip(pipShape)
                .border(2.dp, LuminousTeal.copy(alpha = 0.85f), pipShape)
                .pointerInput(pipUri, boxW, boxH) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val nx = (project.overlayX + dragAmount.x / boxW).coerceIn(0.1, 0.9)
                        val ny = (project.overlayY + dragAmount.y / boxH).coerceIn(0.1, 0.9)
                        onMovePip(nx, ny)
                    }
                }
            if (isVid) {
                PipVideoOverlaySurface(
                    videoUri = pipUri,
                    isPlaying = isPlaying,
                    volume = 1f,
                    modifier = pipMod,
                )
            } else {
                AsyncImage(
                    model = pipUri,
                    contentDescription = "Picture in picture overlay",
                    contentScale = ContentScale.Crop,
                    modifier = pipMod,
                )
            }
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
