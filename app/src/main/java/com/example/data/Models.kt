package com.example.data

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Streaming(val partial: String) : AiTaskState<Nothing>
    data class Success<T>(val result: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

enum class ProjectStatus { DRAFT, SYNCED, EXPORTED, PUBLISHED }
enum class PublishPlatform(val label: String, val shortTag: String, val packageName: String) {
    YOUTUBE("YouTube Shorts", "YT", "com.google.android.youtube"),
    TIKTOK("TikTok", "TT", "com.zhiliaoapp.musically"),
    INSTAGRAM("Instagram Reels", "IG", "com.instagram.android"),
    LIVE("Live Stream", "LIVE", ""),
}

enum class ReactLayout(val label: String) {
    BUBBLE_PIP("Bubble PiP"),
    SPLIT_VERTICAL("Top / Bottom"),
    SPLIT_HORIZONTAL("Side by Side"),
}

@Immutable
data class FilterPreset(
    val id: String,
    val label: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val tintHex: Long = 0x00000000L,
    val category: String = "Cinematic",
)

@Immutable
data class TransitionPreset(
    val id: String,
    val label: String,
    val shortDescription: String,
    val category: String = "Dissolve",
    val defaultDurationMs: Long = 500L,
)

@Immutable
data class TranscriptCue(
    val timestamp: String,
    val text: String,
)

@Immutable
data class AiTranscriptResult(
    val fullText: String,
    val cues: List<TranscriptCue>,
    val hookLine: String,
    val hashtags: List<String>,
)

@Immutable
data class AiCaptionResult(
    val title: String,
    val caption: String,
    val hashtags: List<String>,
)

@Immutable
data class ExportQualityPreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val shortEdgePx: Int,
    val bitrateMbps: Int,
    val badgeTag: String,
)

object StudioCatalog {
    val exportQualities = listOf(
        ExportQualityPreset("720p", "720p", "HD · Fast share", 720, 8, "HD"),
        ExportQualityPreset("1080p", "1080p", "Full HD · Crisp", 1080, 16, "FHD"),
        ExportQualityPreset("1K", "1K", "Studio 1K · High", 1080, 24, "1K"),
        ExportQualityPreset("2K", "2K", "Quad HD · Pro", 1440, 36, "2K"),
        ExportQualityPreset("4K", "4K", "Ultra HD · Master", 2160, 55, "4K"),
    )

    val allowedResolutions = exportQualities.map { it.id }.toSet()

    fun exportQualityById(id: String): ExportQualityPreset =
        exportQualities.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: exportQualities[1]

    val filterCategories = listOf("All", "Cinematic", "Vintage", "Vibrant")

    val filters = listOf(
        FilterPreset("original", "Original", 0f, 1.0f, 1.0f, 0x00000000L, "Basic"),
        // Cinematic
        FilterPreset("cine_teal", "Cine Teal", -0.02f, 1.18f, 1.12f, 0x2200E5C4L, "Cinematic"),
        FilterPreset("teal_orange", "Teal+Orange", 0.01f, 1.24f, 1.26f, 0x24FF7B2AL, "Cinematic"),
        FilterPreset("moody_dark", "Moody", -0.10f, 1.32f, 0.78f, 0x22101828L, "Cinematic"),
        FilterPreset("noir_bw", "Noir", -0.04f, 1.38f, 0.0f, 0x00000000L, "Cinematic"),
        FilterPreset("arctic_cool", "Arctic", 0.05f, 1.14f, 0.88f, 0x2244BBFFL, "Cinematic"),
        FilterPreset("emerald", "Emerald", -0.02f, 1.16f, 1.15f, 0x2410B981L, "Cinematic"),
        // Vintage
        FilterPreset("vintage_90s", "90s Film", 0.03f, 0.94f, 0.82f, 0x28C49A6CL, "Vintage"),
        FilterPreset("kodak_warm", "Kodak", 0.03f, 1.08f, 1.18f, 0x1EFF8844L, "Vintage"),
        FilterPreset("matte_fade", "Matte", 0.05f, 0.86f, 0.86f, 0x18FFFFFFL, "Vintage"),
        FilterPreset("sepia_gold", "Sepia", 0.01f, 1.08f, 0.42f, 0x33D99B4EL, "Vintage"),
        FilterPreset("dreamy_peach", "Peach", 0.07f, 1.04f, 1.16f, 0x24FF9E80L, "Vintage"),
        // Vibrant
        FilterPreset("vivid_pop", "Vivid", 0.02f, 1.22f, 1.55f, 0x00000000L, "Vibrant"),
        FilterPreset("golden_hour", "Golden", 0.06f, 1.12f, 1.28f, 0x28FFB547L, "Vibrant"),
        FilterPreset("neon_cyber", "Cyber", 0.04f, 1.28f, 1.42f, 0x24FF3B7FL, "Vibrant"),
        FilterPreset("hdr_crisp", "HDR Crisp", 0.03f, 1.36f, 1.34f, 0x00000000L, "Vibrant"),
    )

    fun filtersForCategory(category: String): List<FilterPreset> {
        if (category == "All") return filters
        return listOf(filters.first()) + filters.filter { it.category == category }
    }

    val transitions = listOf(
        // Basic / Dissolve
        TransitionPreset("cut", "Cut", "Instant hard cut", "Dissolve", 0L),
        TransitionPreset("crossfade", "Dissolve", "Smooth opacity crossfade", "Dissolve", 600L),
        TransitionPreset("black_fade", "Fade Black", "Dip through cinema black", "Dissolve", 700L),
        TransitionPreset("white_fade", "Fade White", "Bright exposure dissolve", "Dissolve", 600L),
        TransitionPreset("blur_dip", "Blur Dissolve", "Soft defocus blend", "Dissolve", 650L),
        TransitionPreset("film_flash", "Flash", "Warm exposure burst", "Dissolve", 450L),
        // Wipe & Push
        TransitionPreset("wipe_left", "Wipe Left", "Clean horizontal edge wipe", "Wipe", 550L),
        TransitionPreset("wipe_right", "Wipe Right", "Reverse horizontal wipe", "Wipe", 550L),
        TransitionPreset("wipe_up", "Wipe Up", "Vertical rising curtain", "Wipe", 550L),
        TransitionPreset("wipe_down", "Wipe Down", "Vertical falling curtain", "Wipe", 550L),
        TransitionPreset("wipe_radial", "Iris Wipe", "Circular expanding reveal", "Wipe", 650L),
        TransitionPreset("wipe_diagonal", "Diag Wipe", "Slanted cinema slash", "Wipe", 550L),
        TransitionPreset("slide_left", "Push Left", "Directional slide push", "Wipe", 500L),
        TransitionPreset("slide_right", "Push Right", "Reverse slide push", "Wipe", 500L),
        // Zoom
        TransitionPreset("whip_zoom", "Zoom In", "Punchy forward zoom", "Zoom", 450L),
        TransitionPreset("zoom_out", "Zoom Out", "Smooth pull-back reveal", "Zoom", 500L),
        TransitionPreset("zoom_blur", "Zoom Blur", "Radial motion blur pulse", "Zoom", 550L),
        TransitionPreset("zoom_rotate", "Zoom Twist", "Scale & subtle twist snap", "Zoom", 500L),
        TransitionPreset("zoom_bounce", "Pop Zoom", "Elastic overshoot zoom", "Zoom", 550L),
        // Cinema FX
        TransitionPreset("spin_in", "Spin", "Kinetic snap rotation", "Cinema", 500L),
        TransitionPreset("glitch", "Glitch", "Chromatic RGB split", "Cinema", 400L),
        TransitionPreset("shake_cut", "Shake", "Beat-drop camera shake", "Cinema", 420L),
    )

    val reactionStickers = listOf("FIRE", "OMG", "10/10", "NO WAY", "W CLIP", "WILD", "DEAD", "HYPE")

    @DrawableRes
    fun drawableForKeyOrNull(key: String): Int? = when (key) {
        "neon_city" -> R.drawable.img_sample_neon_city
        "alpine_drone" -> R.drawable.img_sample_alpine_drone
        "creator_desk" -> R.drawable.img_sample_creator_desk
        "live_stage" -> R.drawable.img_sample_live_stage
        else -> null
    }

    @DrawableRes
    fun drawableForKey(key: String): Int = drawableForKeyOrNull(key) ?: R.drawable.img_sample_neon_city

    fun filterById(id: String): FilterPreset =
        filters.firstOrNull { it.id == id } ?: filters.first()

    fun transitionById(id: String): TransitionPreset =
        transitions.firstOrNull { it.id == id } ?: transitions.first()
}

@Keep
@IgnoreExtraProperties
@Immutable
data class VideoProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "Untitled Edit",
    val sourceUri: String? = null,
    val thumbnailKey: String = "",
    val durationMs: Long = 15000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 15000L,
    val aspectRatio: String = "9:16",
    val filterId: String = "cine_teal",
    val transitionId: String = "crossfade",
    val brightness: Double = 0.0,
    val contrast: Double = 1.0,
    val saturation: Double = 1.0,
    val playbackSpeed: Double = 1.0,
    val resolution: String = "1080p",
    val upscaleEnabled: Boolean = false,
    val fps: Long = 60L,
    val transcriptText: String? = null,
    val hashtags: List<String> = emptyList(),
    val status: String = ProjectStatus.DRAFT.name,
    val reactionProject: Boolean = false,
    val clipCount: Long = 1L,
    // Adjust Pro
    val warmth: Double = 0.0,
    val tint: Double = 0.0,
    val vignette: Double = 0.0,
    val sharpen: Double = 0.0,
    val opacity: Double = 1.0,
    // VFX & Speed
    val effectId: String = "none",
    val effectIntensity: Double = 0.65,
    val speedCurveId: String = "normal",
    @get:PropertyName("isReversed") @PropertyName("isReversed")
    val isReversed: Boolean = false,
    val freezeFrameCount: Long = 0L,
    // Canvas & Transform
    val canvasBgId: String = "blur",
    val zoomScale: Double = 1.0,
    val rotationDeg: Double = 0.0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val showGuides: Boolean = false,
    // Audio & Voice
    val audioTrackLabel: String? = null,
    val audioTrackUri: String? = null,
    val audioVolume: Double = 1.0,
    val muteOriginalAudio: Boolean = false,
    val audioFadeInSec: Double = 0.0,
    val audioFadeOutSec: Double = 0.0,
    val voiceEffectId: String = "original",
    val beatMarkersEnabled: Boolean = false,
    // PiP / Overlay Layer
    val overlayUri: String? = null,
    val overlayOpacity: Double = 1.0,
    val overlayScale: Double = 0.42,
    val overlayX: Double = 0.72,
    val overlayY: Double = 0.28,
    val overlayMask: String = "rounded",
    // Editable Layers
    val textOverlays: List<TextOverlayItem> = emptyList(),
    val stickerOverlays: List<StickerOverlayItem> = emptyList(),
    val keyframes: List<KeyframePoint> = emptyList(),
    // Real Media & Multi-Clip Timeline
    val clips: List<TimelineClip> = emptyList(),
    val thumbnailPath: String? = null,
    val exportedVideoUri: String? = null,
    val exportedVideoPath: String? = null,
    @get:PropertyName("isUserImported") @PropertyName("isUserImported")
    val isUserImported: Boolean = false,
    // Chroma Key (Green Screen)
    val chromaKeyEnabled: Boolean = false,
    val chromaKeyColorHex: Long = 0xFF00B140L,
    val chromaKeyIntensity: Double = 0.28,
    val chromaKeySmoothness: Double = 0.14,
    val chromaKeySpill: Double = 0.55,
    val chromaKeyBgId: String = "studio_dark",
    val chromaKeyBgUri: String? = null,
    // Multi-Band Audio EQ & Noise Reduction
    val eqPresetId: String = "flat",
    val eqBandsDb: List<Double> = listOf(0.0, 0.0, 0.0, 0.0, 0.0),
    val noiseReductionEnabled: Boolean = false,
    val noiseReductionStrength: Double = 0.55,
    val noiseHighPassEnabled: Boolean = true,
    // Pro Studio Motion, Mask, Stabilizer, Voice Enhancer & SFX
    val animationId: String = "none",
    val animationDurationSec: Double = 0.8,
    val easeCurveId: String = "ease_in_out",
    val maskShapeId: String = "none",
    val maskFeather: Double = 0.0,
    val stabilizerEnabled: Boolean = false,
    val stabilizerLevel: String = "medium",
    val voiceEnhancerEnabled: Boolean = false,
    val sfxTrackLabel: String? = null,
    val sfxTrackUri: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun safeStatus(): ProjectStatus =
        enumValues<ProjectStatus>().firstOrNull { it.name == status } ?: ProjectStatus.DRAFT

    fun hasRealVideo(): Boolean =
        clips.any { it.sourceUri.isNotBlank() } || !sourceUri.isNullOrBlank()

    fun resolvedClips(): List<TimelineClip> {
        if (clips.isNotEmpty()) return clips
        val src = sourceUri?.takeIf { it.isNotBlank() } ?: return emptyList()
        val safeDur = durationMs.coerceAtLeast(300L)
        val safeIn = trimStartMs.coerceIn(0L, (safeDur - 200L).coerceAtLeast(0L))
        val safeOut = trimEndMs.coerceIn((safeIn + 200L).coerceAtMost(safeDur), safeDur)
        return listOf(
            TimelineClip(
                id = "clip_${id.ifBlank { "main" }}_0",
                sourceUri = src,
                title = title,
                thumbnailPath = thumbnailPath,
                sourceDurationMs = safeDur,
                inMs = safeIn,
                outMs = safeOut,
                speed = playbackSpeed.coerceIn(0.25, 4.0),
                volume = if (muteOriginalAudio) 0.0 else audioVolume.coerceIn(0.0, 2.0),
                muted = muteOriginalAudio,
            )
        )
    }

    fun trimmedDurationMs(): Long {
        if (clips.isNotEmpty()) {
            return clips.sumOf { it.trimmedDurationMs() }.coerceAtLeast(300L)
        }
        return (trimEndMs - trimStartMs).coerceAtLeast(1000L)
    }
}

@Keep
@IgnoreExtraProperties
@Immutable
data class AnalyticsRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String? = null,
    val title: String = "",
    val platform: String = PublishPlatform.YOUTUBE.name,
    val views: Long = 0L,
    val likes: Long = 0L,
    val comments: Long = 0L,
    val shares: Long = 0L,
    val avgWatchPercent: Double = 0.0,
    val resolution: String = "1080p",
    val publishedAtLabel: String = "Today",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun safePlatform(): PublishPlatform =
        enumValues<PublishPlatform>().firstOrNull { it.name == platform } ?: PublishPlatform.YOUTUBE

    fun engagementRate(): Double {
        if (views <= 0L) return 0.0
        return ((likes + comments + shares).toDouble() / views.toDouble()) * 100.0
    }
}

@Keep
@IgnoreExtraProperties
@Immutable
data class LiveChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val senderName: String = "Host",
    val platform: String = "HOST",
    val text: String = "",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)
