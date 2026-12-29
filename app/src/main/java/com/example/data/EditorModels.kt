package com.example.data

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

@Keep
@Immutable
data class TextOverlayItem(
    val id: String = "",
    val text: String = "Tap to edit",
    val styleId: String = "bold",
    val colorHex: Long = 0xFFFFFFFFL,
    val bgEnabled: Boolean = true,
    val scale: Double = 1.0,
    val xFrac: Double = 0.5,
    val yFrac: Double = 0.35,
    val animationId: String = "none",
    val startFrac: Double = 0.0,
    val endFrac: Double = 1.0,
)

@Keep
@Immutable
data class StickerOverlayItem(
    val id: String = "",
    val glyph: String = "🔥",
    val category: String = "Trending",
    val scale: Double = 1.0,
    val xFrac: Double = 0.72,
    val yFrac: Double = 0.28,
    val rotationDeg: Double = 0.0,
)

@Keep
@Immutable
data class KeyframePoint(
    val id: String = "",
    val timeFrac: Double = 0.0,
    val scale: Double = 1.0,
    val rotationDeg: Double = 0.0,
    val opacity: Double = 1.0,
    val offsetX: Double = 0.0,
    val offsetY: Double = 0.0,
)

@Immutable
data class TextStylePreset(
    val id: String,
    val label: String,
)

@Immutable
data class TextAnimationPreset(
    val id: String,
    val label: String,
)

@Immutable
data class StickerPreset(
    val glyph: String,
    val label: String,
    val category: String,
)

@Immutable
data class VideoEffectPreset(
    val id: String,
    val label: String,
    val badge: String,
)

@Immutable
data class SpeedCurvePreset(
    val id: String,
    val label: String,
    val points: List<Float>,
)

@Immutable
data class VoiceEffectPreset(
    val id: String,
    val label: String,
    val shortDesc: String,
)

@Immutable
data class CanvasBgPreset(
    val id: String,
    val label: String,
    val startHex: Long,
    val endHex: Long,
    val isBlur: Boolean = false,
)

@Immutable
data class AudioTrackPreset(
    val id: String,
    val label: String,
    val bpm: Int,
    val mood: String,
)

object EditorCatalog {
    val aspectRatios = listOf("9:16", "16:9", "1:1", "4:5", "21:9")

    val textStyles = listOf(
        TextStylePreset("clean", "Clean"),
        TextStylePreset("bold", "Bold"),
        TextStylePreset("neon", "Neon"),
        TextStylePreset("editorial", "Editorial"),
        TextStylePreset("mono", "Mono"),
        TextStylePreset("typewriter", "Type"),
    )

    val textColors = listOf(
        0xFFFFFFFFL,
        0xFF0E131CL,
        0xFFFF4D6DL,
        0xFF00E5C4L,
        0xFFFFB547L,
        0xFF60A5FAL,
        0xFFC084FCL,
        0xFF4ADE80L,
    )

    val textAnimations = listOf(
        TextAnimationPreset("none", "None"),
        TextAnimationPreset("fade", "Fade"),
        TextAnimationPreset("pop", "Pop"),
        TextAnimationPreset("bounce", "Bounce"),
        TextAnimationPreset("slide", "Slide"),
        TextAnimationPreset("typewriter", "Typewriter"),
    )

    val stickerCategories = listOf("Trending", "Reactions", "Badges", "Arrows")

    val stickers = listOf(
        StickerPreset("🔥", "Fire", "Trending"),
        StickerPreset("✨", "Sparkle", "Trending"),
        StickerPreset("⚡", "Volt", "Trending"),
        StickerPreset("🎬", "Clapper", "Trending"),
        StickerPreset("💎", "Diamond", "Trending"),
        StickerPreset("🚀", "Boost", "Trending"),
        StickerPreset("😱", "Shock", "Reactions"),
        StickerPreset("😂", "Laugh", "Reactions"),
        StickerPreset("🤯", "Mind", "Reactions"),
        StickerPreset("❤️", "Heart", "Reactions"),
        StickerPreset("👀", "Look", "Reactions"),
        StickerPreset("👏", "Clap", "Reactions"),
        StickerPreset("NEW", "New", "Badges"),
        StickerPreset("LIVE", "Live", "Badges"),
        StickerPreset("PRO", "Pro", "Badges"),
        StickerPreset("4K", "4K", "Badges"),
        StickerPreset("TOP", "Top", "Badges"),
        StickerPreset("HOT", "Hot", "Badges"),
        StickerPreset("➜", "Right", "Arrows"),
        StickerPreset("⬇", "Down", "Arrows"),
        StickerPreset("⬆", "Up", "Arrows"),
        StickerPreset("★", "Star", "Arrows"),
        StickerPreset("✔", "Check", "Arrows"),
        StickerPreset("◎", "Target", "Arrows"),
    )

    val effects = listOf(
        VideoEffectPreset("none", "None", "OFF"),
        VideoEffectPreset("film_grain", "Film Grain", "FILM"),
        VideoEffectPreset("vhs", "VHS Retro", "RETRO"),
        VideoEffectPreset("glitch_rgb", "Glitch RGB", "RGB"),
        VideoEffectPreset("light_leak", "Light Leak", "WARM"),
        VideoEffectPreset("vignette_glow", "Vignette", "CINE"),
        VideoEffectPreset("sparkle", "Sparkle", "GLOW"),
        VideoEffectPreset("chromatic", "Chromatic", "EDGE"),
        VideoEffectPreset("shake", "Impact Shake", "BEAT"),
        VideoEffectPreset("neon_edge", "Neon Frame", "NEON"),
        VideoEffectPreset("cinemascope", "Cinema Bars", "2.39"),
        VideoEffectPreset("soft_blur", "Soft Edge", "BLUR"),
    )

    val speedCurves = listOf(
        SpeedCurvePreset("normal", "Normal", listOf(1.0f, 1.0f, 1.0f, 1.0f, 1.0f)),
        SpeedCurvePreset("montage", "Montage", listOf(0.8f, 1.8f, 0.5f, 2.2f, 1.0f)),
        SpeedCurvePreset("hero", "Hero", listOf(2.0f, 1.4f, 0.4f, 1.4f, 2.0f)),
        SpeedCurvePreset("bullet", "Bullet", listOf(1.8f, 0.4f, 0.35f, 0.4f, 2.0f)),
        SpeedCurvePreset("jump_cut", "Jump Cut", listOf(0.6f, 2.6f, 0.6f, 2.6f, 0.6f)),
        SpeedCurvePreset("flash", "Flash", listOf(2.8f, 1.0f, 0.7f, 1.2f, 2.6f)),
    )

    val voiceEffects = listOf(
        VoiceEffectPreset("original", "Original", "Natural voice"),
        VoiceEffectPreset("deep", "Deep", "Rich bass tone"),
        VoiceEffectPreset("chipmunk", "High Pitch", "Bright fast voice"),
        VoiceEffectPreset("echo", "Studio Echo", "Warm room tail"),
        VoiceEffectPreset("radio", "Radio", "Lo-fi broadcast"),
        VoiceEffectPreset("robot", "Synth", "Metallic vocal"),
    )

    val canvasBgs = listOf(
        CanvasBgPreset("blur", "Blur Fill", 0xFF151C28L, 0xFF0A0D14L, isBlur = true),
        CanvasBgPreset("obsidian", "Obsidian", 0xFF06080CL, 0xFF06080CL),
        CanvasBgPreset("chalk", "Studio White", 0xFFF3F4F6L, 0xFFE5E7EBL),
        CanvasBgPreset("coral_dusk", "Coral Dusk", 0xFFFF4D6DL, 0xFF2B1022L),
        CanvasBgPreset("teal_abyss", "Teal Abyss", 0xFF00B8A9L, 0xFF09131CL),
        CanvasBgPreset("gold_sunset", "Gold Sunset", 0xFFFFB547L, 0xFF311912L),
        CanvasBgPreset("cyber_violet", "Cyber Glow", 0xFF7C3AEDL, 0xFF0F172AL),
        CanvasBgPreset("slate_mist", "Slate Mist", 0xFF334155L, 0xFF0F172AL),
    )

    val audioTracks = listOf(
        AudioTrackPreset("lofi_drift", "Lo-Fi Drift", 84, "Chill"),
        AudioTrackPreset("phonk_drop", "Phonk Drop", 132, "Hype"),
        AudioTrackPreset("neon_synth", "Neon Synth", 118, "Retro"),
        AudioTrackPreset("acoustic_reel", "Acoustic Reel", 96, "Warm"),
        AudioTrackPreset("epic_rise", "Epic Rise", 110, "Cinema"),
        AudioTrackPreset("beat_punch", "Beat Punch", 126, "Vlog"),
    )

    val overlayMasks = listOf("full", "rounded", "circle")

    fun effectById(id: String): VideoEffectPreset =
        effects.firstOrNull { it.id == id } ?: effects.first()

    fun speedCurveById(id: String): SpeedCurvePreset =
        speedCurves.firstOrNull { it.id == id } ?: speedCurves.first()

    fun voiceEffectById(id: String): VoiceEffectPreset =
        voiceEffects.firstOrNull { it.id == id } ?: voiceEffects.first()

    fun canvasBgById(id: String): CanvasBgPreset =
        canvasBgs.firstOrNull { it.id == id } ?: canvasBgs.first()

    fun sampleSpeedCurve(curveId: String, timeFrac: Float): Float {
        val pts = speedCurveById(curveId).points
        if (pts.isEmpty()) return 1f
        val clamped = timeFrac.coerceIn(0f, 1f)
        val scaled = clamped * (pts.size - 1)
        val idx = scaled.toInt().coerceIn(0, pts.lastIndex)
        val next = (idx + 1).coerceAtMost(pts.lastIndex)
        val frac = scaled - idx
        return pts[idx] + (pts[next] - pts[idx]) * frac
    }
}

object EditorJsonCodec {
    fun encodeTextOverlays(items: List<TextOverlayItem>): JSONArray = JSONArray().apply {
        items.forEach { t ->
            put(JSONObject().apply {
                put("id", t.id)
                put("text", t.text)
                put("styleId", t.styleId)
                put("colorHex", t.colorHex)
                put("bgEnabled", t.bgEnabled)
                put("scale", t.scale)
                put("xFrac", t.xFrac)
                put("yFrac", t.yFrac)
                put("animationId", t.animationId)
                put("startFrac", t.startFrac)
                put("endFrac", t.endFrac)
            })
        }
    }

    fun decodeTextOverlays(arr: JSONArray?): List<TextOverlayItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    TextOverlayItem(
                        id = o.optString("id", "txt_$i"),
                        text = o.optString("text", "Text"),
                        styleId = o.optString("styleId", "bold"),
                        colorHex = o.optLong("colorHex", 0xFFFFFFFFL),
                        bgEnabled = o.optBoolean("bgEnabled", true),
                        scale = o.optDouble("scale", 1.0),
                        xFrac = o.optDouble("xFrac", 0.5),
                        yFrac = o.optDouble("yFrac", 0.35),
                        animationId = o.optString("animationId", "none"),
                        startFrac = o.optDouble("startFrac", 0.0),
                        endFrac = o.optDouble("endFrac", 1.0),
                    )
                )
            }
        }
    }

    fun encodeStickers(items: List<StickerOverlayItem>): JSONArray = JSONArray().apply {
        items.forEach { s ->
            put(JSONObject().apply {
                put("id", s.id)
                put("glyph", s.glyph)
                put("category", s.category)
                put("scale", s.scale)
                put("xFrac", s.xFrac)
                put("yFrac", s.yFrac)
                put("rotationDeg", s.rotationDeg)
            })
        }
    }

    fun decodeStickers(arr: JSONArray?): List<StickerOverlayItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    StickerOverlayItem(
                        id = o.optString("id", "stk_$i"),
                        glyph = o.optString("glyph", "🔥"),
                        category = o.optString("category", "Trending"),
                        scale = o.optDouble("scale", 1.0),
                        xFrac = o.optDouble("xFrac", 0.72),
                        yFrac = o.optDouble("yFrac", 0.28),
                        rotationDeg = o.optDouble("rotationDeg", 0.0),
                    )
                )
            }
        }
    }

    fun encodeKeyframes(items: List<KeyframePoint>): JSONArray = JSONArray().apply {
        items.forEach { k ->
            put(JSONObject().apply {
                put("id", k.id)
                put("timeFrac", k.timeFrac)
                put("scale", k.scale)
                put("rotationDeg", k.rotationDeg)
                put("opacity", k.opacity)
                put("offsetX", k.offsetX)
                put("offsetY", k.offsetY)
            })
        }
    }

    fun decodeKeyframes(arr: JSONArray?): List<KeyframePoint> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    KeyframePoint(
                        id = o.optString("id", "kf_$i"),
                        timeFrac = o.optDouble("timeFrac", 0.0),
                        scale = o.optDouble("scale", 1.0),
                        rotationDeg = o.optDouble("rotationDeg", 0.0),
                        opacity = o.optDouble("opacity", 1.0),
                        offsetX = o.optDouble("offsetX", 0.0),
                        offsetY = o.optDouble("offsetY", 0.0),
                    )
                )
            }
        }
    }
}
