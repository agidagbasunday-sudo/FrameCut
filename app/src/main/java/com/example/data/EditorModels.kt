package com.example.data

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.firestore.IgnoreExtraProperties
import org.json.JSONArray
import org.json.JSONObject

@Keep
@IgnoreExtraProperties
@Immutable
data class TimelineClip(
    val id: String = "",
    val sourceUri: String = "",
    val title: String = "Clip",
    val thumbnailPath: String? = null,
    val sourceDurationMs: Long = 15000L,
    val inMs: Long = 0L,
    val outMs: Long = 15000L,
    val speed: Double = 1.0,
    val volume: Double = 1.0,
    val muted: Boolean = false,
    val transitionAfterId: String = "",
    val transitionDurationMs: Long = 550L,
) {
    fun trimmedDurationMs(): Long = (outMs - inMs).coerceAtLeast(300L)
}

@Keep
@IgnoreExtraProperties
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
@IgnoreExtraProperties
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
@IgnoreExtraProperties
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
    val category: String = "Basic",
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

@Immutable
data class ChromaKeyColorPreset(
    val id: String,
    val label: String,
    val colorHex: Long,
)

@Immutable
data class ChromaKeyBgPreset(
    val id: String,
    val label: String,
    val topHex: Long,
    val bottomHex: Long,
)

@Immutable
data class EqPreset(
    val id: String,
    val label: String,
    val bandsDb: List<Float>,
)

@Immutable
data class SfxPreset(
    val id: String,
    val label: String,
    val category: String,
    val durationSec: Float,
)

@Immutable
data class ClipAnimationPreset(
    val id: String,
    val label: String,
    val category: String,
)

@Immutable
data class EaseCurvePreset(
    val id: String,
    val label: String,
    val shortDesc: String,
)

@Immutable
data class MaskShapePreset(
    val id: String,
    val label: String,
    val badge: String,
)

@Immutable
data class StabilizerLevelPreset(
    val id: String,
    val label: String,
    val cropZoom: Float,
)

object EditorCatalog {
    val aspectRatios = listOf("9:16", "16:9", "1:1", "4:5", "21:9")

    val effectCategories = listOf("All", "Retro", "Glitch", "Light", "Motion", "Weather", "Frame")

    val sfxCategories = listOf("All", "Whoosh", "Pop", "Impact", "UI", "Accent")

    val sfxPresets = listOf(
        SfxPreset("whoosh", "Whoosh", "Whoosh", 0.65f),
        SfxPreset("whip", "Whip Pan", "Whoosh", 0.45f),
        SfxPreset("riser", "Cinema Riser", "Whoosh", 1.8f),
        SfxPreset("pop", "Clean Pop", "Pop", 0.22f),
        SfxPreset("bubble", "Bubble Pop", "Pop", 0.28f),
        SfxPreset("ding", "Bell Ding", "Accent", 0.9f),
        SfxPreset("chime", "Sparkle Chime", "Accent", 1.1f),
        SfxPreset("boom", "Sub Boom", "Impact", 1.1f),
        SfxPreset("bass_drop", "Bass Drop", "Impact", 1.35f),
        SfxPreset("click", "UI Click", "UI", 0.14f),
        SfxPreset("shutter", "Camera Shutter", "UI", 0.26f),
        SfxPreset("glitch_zap", "Glitch Zap", "Impact", 0.42f),
    )

    val clipAnimations = listOf(
        ClipAnimationPreset("none", "None", "Basic"),
        ClipAnimationPreset("fade", "Fade In", "Basic"),
        ClipAnimationPreset("zoom_in", "Zoom In", "Motion"),
        ClipAnimationPreset("zoom_out", "Zoom Out", "Motion"),
        ClipAnimationPreset("slide_left", "Slide Left", "Motion"),
        ClipAnimationPreset("slide_right", "Slide Right", "Motion"),
        ClipAnimationPreset("bounce", "Bounce Pop", "Combo"),
        ClipAnimationPreset("spin", "Spin Reveal", "Combo"),
        ClipAnimationPreset("blur_pop", "Blur Pop", "Combo"),
    )

    val easeCurves = listOf(
        EaseCurvePreset("linear", "Linear", "Constant speed"),
        EaseCurvePreset("ease_in", "Ease In", "Starts slow"),
        EaseCurvePreset("ease_out", "Ease Out", "Ends soft"),
        EaseCurvePreset("ease_in_out", "Ease In-Out", "Balanced S-curve"),
        EaseCurvePreset("cubic", "Cubic Snap", "Punchy cinema"),
        EaseCurvePreset("bounce", "Bounce", "Elastic overshoot"),
    )

    val maskShapes = listOf(
        MaskShapePreset("none", "None", "OFF"),
        MaskShapePreset("rounded", "Rounded", "RND"),
        MaskShapePreset("circle", "Circle", "CIR"),
        MaskShapePreset("diamond", "Diamond", "DIA"),
        MaskShapePreset("split_h", "Split H", "H"),
        MaskShapePreset("split_v", "Split V", "V"),
        MaskShapePreset("letterbox", "Film Crop", "2.39"),
    )

    val stabilizerLevels = listOf(
        StabilizerLevelPreset("low", "Gentle", 1.04f),
        StabilizerLevelPreset("medium", "Balanced", 1.08f),
        StabilizerLevelPreset("high", "Action Lock", 1.14f),
    )

    fun clipAnimationById(id: String): ClipAnimationPreset =
        clipAnimations.firstOrNull { it.id == id } ?: clipAnimations.first()

    fun easeCurveById(id: String): EaseCurvePreset =
        easeCurves.firstOrNull { it.id == id } ?: easeCurves[3]

    fun maskShapeById(id: String): MaskShapePreset =
        maskShapes.firstOrNull { it.id == id } ?: maskShapes.first()

    fun stabilizerLevelById(id: String): StabilizerLevelPreset =
        stabilizerLevels.firstOrNull { it.id == id } ?: stabilizerLevels[1]

    fun applyEase(curveId: String, rawT: Float): Float {
        val t = rawT.coerceIn(0f, 1f)
        return when (curveId) {
            "linear" -> t
            "ease_in" -> t * t
            "ease_out" -> 1f - (1f - t) * (1f - t)
            "cubic" -> if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).let { it * it * it } / 2f
            "bounce" -> {
                val c1 = 1.70158f
                val c3 = c1 + 1f
                1f + c3 * (t - 1f).let { it * it * it } + c1 * (t - 1f).let { it * it }
            }
            else -> t * t * (3f - 2f * t) // ease_in_out
        }
    }

    val chromaKeyColors = listOf(
        ChromaKeyColorPreset("green", "Green", 0xFF00B140L),
        ChromaKeyColorPreset("neon_green", "Bright", 0xFF00E639L),
        ChromaKeyColorPreset("blue", "Blue", 0xFF0047BBL),
        ChromaKeyColorPreset("cyan", "Cyan", 0xFF00C2FFL),
        ChromaKeyColorPreset("magenta", "Pink", 0xFFFF00AAL),
        ChromaKeyColorPreset("white", "White", 0xFFF4F6F8L),
        ChromaKeyColorPreset("black", "Black", 0xFF0C1018L),
    )

    val chromaKeyBackgrounds = listOf(
        ChromaKeyBgPreset("canvas", "Canvas BG", 0xFF151C28L, 0xFF0A0D14L),
        ChromaKeyBgPreset("studio_dark", "Obsidian", 0xFF0A0E16L, 0xFF182235L),
        ChromaKeyBgPreset("studio_white", "White", 0xFFF8FAFCL, 0xFFE2E8F0L),
        ChromaKeyBgPreset("coral_dusk", "Coral Dusk", 0xFFFF4D6DL, 0xFF2B1022L),
        ChromaKeyBgPreset("teal_abyss", "Teal Glow", 0xFF00B8A9L, 0xFF09131CL),
        ChromaKeyBgPreset("gold_sunset", "Sunset", 0xFFFFB547L, 0xFF3E1C11L),
        ChromaKeyBgPreset("cyber_studio", "Cyber", 0xFF7C3AEDL, 0xFF0F172AL),
        ChromaKeyBgPreset("newsroom", "Newsroom", 0xFF1E3A8AL, 0xFF0B1120L),
    )

    fun chromaKeyBgById(id: String): ChromaKeyBgPreset =
        chromaKeyBackgrounds.firstOrNull { it.id == id } ?: chromaKeyBackgrounds[1]

    val eqBandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6k", "12k")

    val eqPresets = listOf(
        EqPreset("flat", "Flat", listOf(0f, 0f, 0f, 0f, 0f)),
        EqPreset("vocal", "Vocal Boost", listOf(-2f, 1f, 4f, 6f, 3f)),
        EqPreset("podcast", "Podcast", listOf(-3f, 2f, 3f, 5f, 2f)),
        EqPreset("bass", "Bass Boost", listOf(8f, 5f, 0f, -1f, 1f)),
        EqPreset("air", "Crisp Air", listOf(-1f, -1f, 1f, 4f, 7f)),
        EqPreset("cinema", "Cinema", listOf(6f, 2f, -1f, 3f, 4f)),
        EqPreset("warm", "Warmth", listOf(4f, 4f, 1f, -2f, -2f)),
        EqPreset("de_boom", "De-Boom", listOf(-7f, -4f, 1f, 3f, 2f)),
    )

    fun eqPresetById(id: String): EqPreset =
        eqPresets.firstOrNull { it.id == id } ?: eqPresets.first()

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
        VideoEffectPreset("none", "None", "OFF", "All"),
        // Retro & Film
        VideoEffectPreset("film_grain", "Film Grain", "FILM", "Retro"),
        VideoEffectPreset("vhs", "VHS Retro", "VHS", "Retro"),
        VideoEffectPreset("retro_sepia", "90s Sepia", "90S", "Retro"),
        VideoEffectPreset("rec_hud", "Camcorder", "REC", "Retro"),
        VideoEffectPreset("polaroid", "Polaroid", "INSTA", "Retro"),
        // Glitch & Cyber
        VideoEffectPreset("glitch_rgb", "Glitch RGB", "RGB", "Glitch"),
        VideoEffectPreset("chromatic", "Chromatic", "EDGE", "Glitch"),
        VideoEffectPreset("prism_shift", "Prism", "PRISM", "Glitch"),
        VideoEffectPreset("cyber_grid", "Cyber Grid", "GRID", "Glitch"),
        VideoEffectPreset("strobe", "Strobe", "FLASH", "Glitch"),
        // Light & Glow
        VideoEffectPreset("light_leak", "Light Leak", "WARM", "Light"),
        VideoEffectPreset("sunset_flare", "Lens Flare", "SUN", "Light"),
        VideoEffectPreset("dream_bloom", "Dream Bloom", "HALO", "Light"),
        VideoEffectPreset("sparkle", "Sparkle", "GLOW", "Light"),
        VideoEffectPreset("bokeh", "Soft Bokeh", "BOKEH", "Light"),
        VideoEffectPreset("soft_blur", "Soft Edge", "BLUR", "Light"),
        // Motion & Party
        VideoEffectPreset("shake", "Impact Shake", "BEAT", "Motion"),
        VideoEffectPreset("disco_pulse", "Party Pulse", "CLUB", "Motion"),
        VideoEffectPreset("speed_lines", "Anime Lines", "ZOOM", "Motion"),
        VideoEffectPreset("rain_streaks", "Rain", "RAIN", "Motion"),
        VideoEffectPreset("snow_drift", "Snowfall", "SNOW", "Motion"),
        VideoEffectPreset("fire_rise", "Fire Rise", "FIRE", "Weather"),
        VideoEffectPreset("thunder", "Thunder", "BOLT", "Weather"),
        // Frame & Cinema
        VideoEffectPreset("vignette_glow", "Vignette", "CINE", "Frame"),
        VideoEffectPreset("neon_edge", "Neon Frame", "NEON", "Frame"),
        VideoEffectPreset("cinemascope", "Cinema Bars", "2.39", "Frame"),
        VideoEffectPreset("mirror_frame", "Split Glow", "DUAL", "Frame"),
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

    fun encodeClips(items: List<TimelineClip>): JSONArray = JSONArray().apply {
        items.forEach { c ->
            put(JSONObject().apply {
                put("id", c.id)
                put("sourceUri", c.sourceUri)
                put("title", c.title)
                put("thumbnailPath", c.thumbnailPath.orEmpty())
                put("sourceDurationMs", c.sourceDurationMs)
                put("inMs", c.inMs)
                put("outMs", c.outMs)
                put("speed", c.speed)
                put("volume", c.volume)
                put("muted", c.muted)
                put("transitionAfterId", c.transitionAfterId)
                put("transitionDurationMs", c.transitionDurationMs)
            })
        }
    }

    fun decodeClips(arr: JSONArray?): List<TimelineClip> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val src = o.optString("sourceUri")
                if (src.isBlank()) continue
                val dur = o.optLong("sourceDurationMs", 15000L).coerceAtLeast(300L)
                val inMs = o.optLong("inMs", 0L).coerceIn(0L, dur - 200L)
                val outMs = o.optLong("outMs", dur).coerceIn(inMs + 200L, dur)
                add(
                    TimelineClip(
                        id = o.optString("id", "clip_$i"),
                        sourceUri = src,
                        title = o.optString("title", "Clip ${i + 1}"),
                        thumbnailPath = o.optString("thumbnailPath").takeIf { it.isNotBlank() },
                        sourceDurationMs = dur,
                        inMs = inMs,
                        outMs = outMs,
                        speed = o.optDouble("speed", 1.0).coerceIn(0.25, 4.0),
                        volume = o.optDouble("volume", 1.0).coerceIn(0.0, 2.0),
                        muted = o.optBoolean("muted", false),
                        transitionAfterId = o.optString("transitionAfterId", ""),
                        transitionDurationMs = o.optLong("transitionDurationMs", 550L).coerceIn(200L, 1500L),
                    )
                )
            }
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
