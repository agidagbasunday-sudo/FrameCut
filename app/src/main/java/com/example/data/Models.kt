package com.example.data

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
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
)

@Immutable
data class TransitionPreset(
    val id: String,
    val label: String,
    val shortDescription: String,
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

object StudioCatalog {
    val filters = listOf(
        FilterPreset("original", "Original", 0f, 1.0f, 1.0f),
        FilterPreset("cine_teal", "Cine Teal", -0.02f, 1.18f, 1.12f, 0x2200E5C4L),
        FilterPreset("neon_cyber", "Cyber", 0.04f, 1.28f, 1.42f, 0x24FF3B7FL),
        FilterPreset("golden_hour", "Golden", 0.06f, 1.12f, 1.28f, 0x28FFB547L),
        FilterPreset("noir_bw", "Noir", -0.04f, 1.38f, 0.0f),
        FilterPreset("kodak_warm", "Kodak", 0.03f, 1.08f, 1.18f, 0x1EFF8844L),
        FilterPreset("arctic_cool", "Arctic", 0.05f, 1.14f, 0.88f, 0x2244BBFFL),
        FilterPreset("vivid_pop", "Vivid", 0.02f, 1.22f, 1.55f),
    )

    val transitions = listOf(
        TransitionPreset("cut", "Cut", "Hard instant cut"),
        TransitionPreset("crossfade", "Crossfade", "Smooth opacity blend"),
        TransitionPreset("whip_zoom", "Whip Zoom", "Punchy motion scale"),
        TransitionPreset("slide_left", "Slide", "Kinetic directional swipe"),
        TransitionPreset("film_flash", "Flash", "Warm exposure burst"),
        TransitionPreset("glitch", "Glitch", "Chromatic frame split"),
    )

    val reactionStickers = listOf("FIRE", "OMG", "10/10", "NO WAY", "W CLIP", "WILD")

    @DrawableRes
    fun drawableForKey(key: String): Int = when (key) {
        "neon_city" -> R.drawable.img_sample_neon_city
        "alpine_drone" -> R.drawable.img_sample_alpine_drone
        "creator_desk" -> R.drawable.img_sample_creator_desk
        "live_stage" -> R.drawable.img_sample_live_stage
        else -> R.drawable.img_sample_neon_city
    }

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
    val thumbnailKey: String = "neon_city",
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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun safeStatus(): ProjectStatus =
        enumValues<ProjectStatus>().firstOrNull { it.name == status } ?: ProjectStatus.DRAFT

    fun trimmedDurationMs(): Long = (trimEndMs - trimStartMs).coerceAtLeast(1000L)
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
