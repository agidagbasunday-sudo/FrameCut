package com.example.data

import androidx.compose.runtime.Immutable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

enum class TransitionCategory(val label: String) {
    ALL("All"),
    DISSOLVE("Dissolve"),
    WIPE("Wipe"),
    ZOOM("Zoom"),
    CINEMA("Cinema"),
}

enum class TransitionWipeType {
    NONE,
    LEFT,
    RIGHT,
    UP,
    DOWN,
    RADIAL,
    DIAGONAL,
}

@Immutable
data class TransitionFrameState(
    val alpha: Float = 1f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val translationXFrac: Float = 0f,
    val translationYFrac: Float = 0f,
    val blurPx: Float = 0f,
    val dipAlpha: Float = 0f,
    val dipColorHex: Long = 0xFF000000L,
    val wipeType: TransitionWipeType = TransitionWipeType.NONE,
    val wipeProgress: Float = 1f,
    val glitchAmount: Float = 0f,
)

@Immutable
data class ActiveClipTransition(
    val boundaryIndex: Int,
    val transitionId: String,
    val progress: Float, // 0f = outgoing clip start, 0.5f = exact cut seam, 1f = incoming clip end
    val isIncoming: Boolean,
    val durationMs: Long,
)

/**
 * Pure, deterministic transition math & boundary resolver shared between the live
 * Compose editor preview and unit tests.
 */
object TransitionEngine {

    val allCategories: List<TransitionCategory> = TransitionCategory.entries

    fun transitionsForCategory(category: TransitionCategory): List<TransitionPreset> {
        if (category == TransitionCategory.ALL) return StudioCatalog.transitions
        return StudioCatalog.transitions.filter {
            it.category.equals(category.label, ignoreCase = true) ||
                (category == TransitionCategory.DISSOLVE && it.id == "cut")
        }
    }

    fun effectiveTransitionId(clip: TimelineClip, fallbackTransitionId: String): String =
        clip.transitionAfterId.ifBlank { fallbackTransitionId }.ifBlank { "cut" }

    fun effectiveDurationMs(clip: TimelineClip): Long =
        clip.transitionDurationMs.coerceIn(200L, 1500L)

    /**
     * Returns clip boundary cut positions in global timeline milliseconds.
     * A timeline with N clips has N - 1 boundaries: boundary i sits between clip[i] and clip[i + 1].
     */
    fun boundaryPositionsMs(clips: List<TimelineClip>): List<Long> {
        if (clips.size < 2) return emptyList()
        var acc = 0L
        return buildList {
            for (i in 0 until clips.lastIndex) {
                acc += clips[i].trimmedDurationMs()
                add(acc)
            }
        }
    }

    /**
     * Detects whether [playheadMs] currently falls inside any clip boundary transition window.
     */
    fun detectActiveTransition(
        clips: List<TimelineClip>,
        playheadMs: Long,
        fallbackTransitionId: String,
    ): ActiveClipTransition? {
        if (clips.size < 2) return null
        val boundaries = boundaryPositionsMs(clips)
        for (i in boundaries.indices) {
            val clip = clips[i]
            val transId = effectiveTransitionId(clip, fallbackTransitionId)
            if (transId == "cut") continue

            val dur = effectiveDurationMs(clip)
            val leftLen = clip.trimmedDurationMs()
            val rightLen = clips[i + 1].trimmedDurationMs()
            val safeHalf = (dur / 2L)
                .coerceAtMost((leftLen / 2L).coerceAtLeast(100L))
                .coerceAtMost((rightLen / 2L).coerceAtLeast(100L))
            val cutMs = boundaries[i]
            val startMs = cutMs - safeHalf
            val endMs = cutMs + safeHalf
            if (playheadMs in startMs..endMs && endMs > startMs) {
                val p = ((playheadMs - startMs).toFloat() / (endMs - startMs).toFloat()).coerceIn(0f, 1f)
                return ActiveClipTransition(
                    boundaryIndex = i,
                    transitionId = transId,
                    progress = p,
                    isIncoming = playheadMs >= cutMs,
                    durationMs = safeHalf * 2L,
                )
            }
        }
        return null
    }

    /**
     * Computes visual transform/overlay state at normalized [progress] in `0f..1f`.
     * At `0f` and `1f` the frame is neutral; at `0.5f` (the cut seam) the effect peaks.
     */
    fun evaluateFrame(transitionId: String, rawProgress: Float): TransitionFrameState {
        val p = rawProgress.coerceIn(0f, 1f)
        if (transitionId == "cut" || p <= 0f || p >= 1f) return TransitionFrameState()

        val isOutgoing = p < 0.5f
        // Triangle peak: 0 -> 1 (at cut) -> 0
        val linearPeak = if (isOutgoing) (p * 2f) else ((1f - p) * 2f)
        val peak = easeInOutCubic(linearPeak.coerceIn(0f, 1f))
        val localIn = if (isOutgoing) 1f else easeOutCubic(((p - 0.5f) * 2f).coerceIn(0f, 1f))
        val localOut = if (isOutgoing) easeInCubic((p * 2f).coerceIn(0f, 1f)) else 0f

        return when (transitionId) {
            // Dissolve family
            "crossfade" -> TransitionFrameState(
                alpha = (1f - peak * 0.88f).coerceIn(0.12f, 1f),
            )
            "black_fade" -> TransitionFrameState(
                dipAlpha = peak,
                dipColorHex = 0xFF000000L,
            )
            "white_fade" -> TransitionFrameState(
                dipAlpha = peak * 0.96f,
                dipColorHex = 0xFFFFFFFFL,
            )
            "blur_dip" -> TransitionFrameState(
                alpha = (1f - peak * 0.35f).coerceIn(0.65f, 1f),
                blurPx = peak * 22f,
            )
            "film_flash" -> TransitionFrameState(
                dipAlpha = peak.pow(1.4f) * 0.88f,
                dipColorHex = 0xFFFFF4D6L,
                scale = 1f + peak * 0.04f,
            )

            // Wipe & push family
            "wipe_left" -> TransitionFrameState(
                wipeType = TransitionWipeType.LEFT,
                wipeProgress = if (isOutgoing) (1f - localOut) else localIn,
            )
            "wipe_right" -> TransitionFrameState(
                wipeType = TransitionWipeType.RIGHT,
                wipeProgress = if (isOutgoing) (1f - localOut) else localIn,
            )
            "wipe_up" -> TransitionFrameState(
                wipeType = TransitionWipeType.UP,
                wipeProgress = if (isOutgoing) (1f - localOut) else localIn,
            )
            "wipe_down" -> TransitionFrameState(
                wipeType = TransitionWipeType.DOWN,
                wipeProgress = if (isOutgoing) (1f - localOut) else localIn,
            )
            "wipe_radial" -> TransitionFrameState(
                wipeType = TransitionWipeType.RADIAL,
                wipeProgress = if (isOutgoing) (1f - localOut) else localIn,
            )
            "wipe_diagonal" -> TransitionFrameState(
                wipeType = TransitionWipeType.DIAGONAL,
                wipeProgress = if (isOutgoing) (1f - localOut) else localIn,
            )
            "slide_left" -> TransitionFrameState(
                translationXFrac = if (isOutgoing) -localOut * 0.95f else (1f - localIn) * 0.95f,
                alpha = 1f - peak * 0.25f,
            )
            "slide_right" -> TransitionFrameState(
                translationXFrac = if (isOutgoing) localOut * 0.95f else -(1f - localIn) * 0.95f,
                alpha = 1f - peak * 0.25f,
            )

            // Zoom family
            "whip_zoom" -> TransitionFrameState(
                scale = if (isOutgoing) 1f + localOut * 0.55f else 0.72f + localIn * 0.28f,
                alpha = (1f - peak * 0.35f).coerceIn(0.65f, 1f),
                blurPx = peak * 6f,
            )
            "zoom_out" -> TransitionFrameState(
                scale = if (isOutgoing) 1f - localOut * 0.38f else 1.48f - localIn * 0.48f,
                alpha = (1f - peak * 0.35f).coerceIn(0.65f, 1f),
            )
            "zoom_blur" -> TransitionFrameState(
                scale = 1f + peak * 0.42f,
                blurPx = peak * 20f,
                alpha = (1f - peak * 0.22f).coerceIn(0.78f, 1f),
            )
            "zoom_rotate" -> TransitionFrameState(
                scale = if (isOutgoing) 1f + localOut * 0.48f else 1.38f - localIn * 0.38f,
                rotationDeg = if (isOutgoing) localOut * 18f else -(1f - localIn) * 18f,
                blurPx = peak * 5f,
            )
            "zoom_bounce" -> {
                val spring = if (isOutgoing) {
                    1f - localOut * 0.28f
                } else {
                    easeOutBack(localIn, overshoot = 1.85f).let { 0.68f + it * 0.32f }
                }
                TransitionFrameState(
                    scale = spring.coerceIn(0.6f, 1.35f),
                    alpha = (1f - peak * 0.2f).coerceIn(0.8f, 1f),
                )
            }

            // Cinema FX family
            "spin_in" -> TransitionFrameState(
                rotationDeg = if (isOutgoing) localOut * 95f else -(1f - localIn) * 95f,
                scale = 1f + peak * 0.22f,
                alpha = (1f - peak * 0.30f).coerceIn(0.7f, 1f),
            )
            "glitch" -> TransitionFrameState(
                glitchAmount = peak,
                translationXFrac = sin(p * PI.toFloat() * 14f) * peak * 0.045f,
            )
            "shake_cut" -> TransitionFrameState(
                translationXFrac = sin(p * PI.toFloat() * 16f) * peak * 0.055f,
                translationYFrac = cos(p * PI.toFloat() * 12f) * peak * 0.03f,
                scale = 1f + peak * 0.08f,
            )

            else -> TransitionFrameState(alpha = (1f - peak * 0.8f).coerceIn(0.2f, 1f))
        }
    }

    private fun easeInOutCubic(t: Float): Float =
        if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f

    private fun easeInCubic(t: Float): Float = t * t * t

    private fun easeOutCubic(t: Float): Float = 1f - (1f - t).pow(3)

    private fun easeOutBack(t: Float, overshoot: Float = 1.70158f): Float {
        val c3 = overshoot + 1f
        return 1f + c3 * (t - 1f).pow(3) + overshoot * (t - 1f).pow(2)
    }
}
