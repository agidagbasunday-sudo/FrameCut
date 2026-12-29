package com.example.data

import android.content.Context
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Open, sign-in-free local JSON store inside app-private filesDir so all edits,
 * cutouts, analytics, and live chat messages persist immediately across restarts.
 */
class LocalStudioStore(private val context: Context) {
    private val projectsFile = File(context.filesDir, "framecut_projects.json")
    private val analyticsFile = File(context.filesDir, "framecut_analytics.json")
    private val messagesFile = File(context.filesDir, "framecut_live_messages.json")

    private val _projects = MutableStateFlow(loadProjects())
    private val _analytics = MutableStateFlow(loadAnalytics())
    private val _messages = MutableStateFlow(loadMessages())

    fun observeProjects(): Flow<List<VideoProject>> = _projects.asStateFlow()
    fun observeAnalytics(): Flow<List<AnalyticsRecord>> = _analytics.asStateFlow()
    fun observeMessages(): Flow<List<LiveChatMessage>> = _messages.asStateFlow()

    suspend fun createProject(project: VideoProject): Result<VideoProject> = withContext(Dispatchers.IO) {
        val id = project.id.ifBlank { "local_${UUID.randomUUID().toString().take(8)}" }
        val now = Timestamp.now()
        val created = project.copy(id = id, userId = LOCAL_UID, createdAt = now, updatedAt = now)
        val updatedList = listOf(created) + _projects.value.filterNot { it.id == id }
        _projects.value = updatedList
        saveProjects(updatedList)
        Result.success(created)
    }

    suspend fun updateProject(project: VideoProject): Result<Unit> = withContext(Dispatchers.IO) {
        val now = Timestamp.now()
        val updated = project.copy(updatedAt = now)
        val updatedList = _projects.value.map { if (it.id == updated.id) updated else it }
        _projects.value = if (updatedList.any { it.id == updated.id }) updatedList else listOf(updated) + updatedList
        saveProjects(_projects.value)
        Result.success(Unit)
    }

    suspend fun deleteProject(projectId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val updatedList = _projects.value.filterNot { it.id == projectId }
        _projects.value = updatedList
        saveProjects(updatedList)
        Result.success(Unit)
    }

    suspend fun addAnalytics(record: AnalyticsRecord): Result<Unit> = withContext(Dispatchers.IO) {
        val id = record.id.ifBlank { "an_${UUID.randomUUID().toString().take(8)}" }
        val now = Timestamp.now()
        val created = record.copy(id = id, userId = LOCAL_UID, createdAt = now, updatedAt = now)
        val updatedList = listOf(created) + _analytics.value
        _analytics.value = updatedList
        saveAnalytics(updatedList)
        Result.success(Unit)
    }

    suspend fun updateAnalytics(
        recordId: String,
        views: Long,
        likes: Long,
        comments: Long,
        shares: Long,
        avgWatchPercent: Double,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val updatedList = _analytics.value.map { r ->
            if (r.id == recordId) {
                r.copy(
                    views = views,
                    likes = likes,
                    comments = comments,
                    shares = shares,
                    avgWatchPercent = avgWatchPercent,
                    updatedAt = Timestamp.now(),
                )
            } else r
        }
        _analytics.value = updatedList
        saveAnalytics(updatedList)
        Result.success(Unit)
    }

    suspend fun addLiveMessage(senderName: String, platform: String, text: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Message cannot be empty"))
            val msg = LiveChatMessage(
                id = "msg_${UUID.randomUUID().toString().take(8)}",
                userId = LOCAL_UID,
                senderName = senderName.ifBlank { "Creator" }.take(40),
                platform = platform.takeIf { it in setOf("HOST", "YOUTUBE", "TIKTOK", "INSTAGRAM") } ?: "HOST",
                text = trimmed.take(280),
                pinned = false,
                createdAt = Timestamp.now(),
            )
            val updatedList = (_messages.value + msg).takeLast(80)
            _messages.value = updatedList
            saveMessages(updatedList)
            Result.success(Unit)
        }

    suspend fun togglePinMessage(messageId: String, pinned: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            val updatedList = _messages.value.map { m ->
                if (m.id == messageId) m.copy(pinned = pinned) else m
            }
            _messages.value = updatedList
            saveMessages(updatedList)
            Result.success(Unit)
        }

    suspend fun loadStarterPack(): Result<Unit> = withContext(Dispatchers.IO) {
        val p = defaultProjects()
        val a = defaultAnalytics()
        _projects.value = p
        _analytics.value = a
        saveProjects(p)
        saveAnalytics(a)
        Result.success(Unit)
    }

    private fun loadProjects(): List<VideoProject> {
        if (!projectsFile.exists()) {
            val defaults = defaultProjects()
            saveProjects(defaults)
            return defaults
        }
        return try {
            val arr = JSONArray(projectsFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val tagsArr = o.optJSONArray("hashtags")
                    val tags = buildList {
                        if (tagsArr != null) {
                            for (j in 0 until tagsArr.length()) {
                                val t = tagsArr.optString(j)
                                if (t.isNotBlank()) add(t)
                            }
                        }
                    }
                    add(
                        VideoProject(
                            id = o.optString("id"),
                            userId = LOCAL_UID,
                            title = o.optString("title", "Untitled Edit"),
                            sourceUri = o.optString("sourceUri").takeIf { it.isNotBlank() },
                            thumbnailKey = o.optString("thumbnailKey", "neon_city"),
                            durationMs = o.optLong("durationMs", 15000L),
                            trimStartMs = o.optLong("trimStartMs", 0L),
                            trimEndMs = o.optLong("trimEndMs", 15000L),
                            aspectRatio = o.optString("aspectRatio", "9:16"),
                            filterId = o.optString("filterId", "cine_teal"),
                            transitionId = o.optString("transitionId", "crossfade"),
                            brightness = o.optDouble("brightness", 0.0),
                            contrast = o.optDouble("contrast", 1.0),
                            saturation = o.optDouble("saturation", 1.0),
                            playbackSpeed = o.optDouble("playbackSpeed", 1.0),
                            resolution = o.optString("resolution", "1080p"),
                            upscaleEnabled = o.optBoolean("upscaleEnabled", false),
                            fps = o.optLong("fps", 60L),
                            transcriptText = o.optString("transcriptText").takeIf { it.isNotBlank() },
                            hashtags = tags,
                            status = o.optString("status", ProjectStatus.DRAFT.name),
                            reactionProject = o.optBoolean("reactionProject", false),
                            clipCount = o.optLong("clipCount", 1L),
                            warmth = o.optDouble("warmth", 0.0),
                            tint = o.optDouble("tint", 0.0),
                            vignette = o.optDouble("vignette", 0.0),
                            sharpen = o.optDouble("sharpen", 0.0),
                            opacity = o.optDouble("opacity", 1.0),
                            effectId = o.optString("effectId", "none"),
                            effectIntensity = o.optDouble("effectIntensity", 0.65),
                            speedCurveId = o.optString("speedCurveId", "normal"),
                            isReversed = o.optBoolean("isReversed", false),
                            freezeFrameCount = o.optLong("freezeFrameCount", 0L),
                            canvasBgId = o.optString("canvasBgId", "blur"),
                            zoomScale = o.optDouble("zoomScale", 1.0),
                            rotationDeg = o.optDouble("rotationDeg", 0.0),
                            flipHorizontal = o.optBoolean("flipHorizontal", false),
                            flipVertical = o.optBoolean("flipVertical", false),
                            showGuides = o.optBoolean("showGuides", false),
                            audioTrackLabel = o.optString("audioTrackLabel").takeIf { it.isNotBlank() },
                            audioTrackUri = o.optString("audioTrackUri").takeIf { it.isNotBlank() },
                            audioVolume = o.optDouble("audioVolume", 1.0),
                            muteOriginalAudio = o.optBoolean("muteOriginalAudio", false),
                            audioFadeInSec = o.optDouble("audioFadeInSec", 0.0),
                            audioFadeOutSec = o.optDouble("audioFadeOutSec", 0.0),
                            voiceEffectId = o.optString("voiceEffectId", "original"),
                            beatMarkersEnabled = o.optBoolean("beatMarkersEnabled", false),
                            overlayUri = o.optString("overlayUri").takeIf { it.isNotBlank() },
                            overlayOpacity = o.optDouble("overlayOpacity", 1.0),
                            overlayScale = o.optDouble("overlayScale", 0.42),
                            overlayX = o.optDouble("overlayX", 0.72),
                            overlayY = o.optDouble("overlayY", 0.28),
                            overlayMask = o.optString("overlayMask", "rounded"),
                            textOverlays = EditorJsonCodec.decodeTextOverlays(o.optJSONArray("textOverlays")),
                            stickerOverlays = EditorJsonCodec.decodeStickers(o.optJSONArray("stickerOverlays")),
                            keyframes = EditorJsonCodec.decodeKeyframes(o.optJSONArray("keyframes")),
                            clips = EditorJsonCodec.decodeClips(o.optJSONArray("clips")),
                            thumbnailPath = o.optString("thumbnailPath").takeIf { it.isNotBlank() },
                            exportedVideoUri = o.optString("exportedVideoUri").takeIf { it.isNotBlank() },
                            exportedVideoPath = o.optString("exportedVideoPath").takeIf { it.isNotBlank() },
                            isUserImported = o.optBoolean("isUserImported", o.optString("sourceUri").isNotBlank()),
                            chromaKeyEnabled = o.optBoolean("chromaKeyEnabled", false),
                            chromaKeyColorHex = o.optLong("chromaKeyColorHex", 0xFF00B140L),
                            chromaKeyIntensity = o.optDouble("chromaKeyIntensity", 0.28),
                            chromaKeySmoothness = o.optDouble("chromaKeySmoothness", 0.14),
                            chromaKeySpill = o.optDouble("chromaKeySpill", 0.55),
                            chromaKeyBgId = o.optString("chromaKeyBgId", "studio_dark"),
                            chromaKeyBgUri = o.optString("chromaKeyBgUri").takeIf { it.isNotBlank() },
                            eqPresetId = o.optString("eqPresetId", "flat"),
                            eqBandsDb = run {
                                val eqArr = o.optJSONArray("eqBandsDb")
                                if (eqArr != null && eqArr.length() == 5) {
                                    List(5) { idx -> eqArr.optDouble(idx, 0.0).coerceIn(-12.0, 12.0) }
                                } else listOf(0.0, 0.0, 0.0, 0.0, 0.0)
                            },
                            noiseReductionEnabled = o.optBoolean("noiseReductionEnabled", false),
                            noiseReductionStrength = o.optDouble("noiseReductionStrength", 0.55),
                            noiseHighPassEnabled = o.optBoolean("noiseHighPassEnabled", true),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            defaultProjects()
        }
    }

    private fun saveProjects(list: List<VideoProject>) {
        try {
            val arr = JSONArray()
            list.forEach { p ->
                arr.put(JSONObject().apply {
                    put("id", p.id)
                    put("title", p.title)
                    put("sourceUri", p.sourceUri.orEmpty())
                    put("thumbnailKey", p.thumbnailKey)
                    put("durationMs", p.durationMs)
                    put("trimStartMs", p.trimStartMs)
                    put("trimEndMs", p.trimEndMs)
                    put("aspectRatio", p.aspectRatio)
                    put("filterId", p.filterId)
                    put("transitionId", p.transitionId)
                    put("brightness", p.brightness)
                    put("contrast", p.contrast)
                    put("saturation", p.saturation)
                    put("playbackSpeed", p.playbackSpeed)
                    put("resolution", p.resolution)
                    put("upscaleEnabled", p.upscaleEnabled)
                    put("fps", p.fps)
                    put("transcriptText", p.transcriptText.orEmpty())
                    put("hashtags", JSONArray(p.hashtags))
                    put("status", p.status)
                    put("reactionProject", p.reactionProject)
                    put("clipCount", p.clipCount)
                    put("warmth", p.warmth)
                    put("tint", p.tint)
                    put("vignette", p.vignette)
                    put("sharpen", p.sharpen)
                    put("opacity", p.opacity)
                    put("effectId", p.effectId)
                    put("effectIntensity", p.effectIntensity)
                    put("speedCurveId", p.speedCurveId)
                    put("isReversed", p.isReversed)
                    put("freezeFrameCount", p.freezeFrameCount)
                    put("canvasBgId", p.canvasBgId)
                    put("zoomScale", p.zoomScale)
                    put("rotationDeg", p.rotationDeg)
                    put("flipHorizontal", p.flipHorizontal)
                    put("flipVertical", p.flipVertical)
                    put("showGuides", p.showGuides)
                    put("audioTrackLabel", p.audioTrackLabel.orEmpty())
                    put("audioTrackUri", p.audioTrackUri.orEmpty())
                    put("audioVolume", p.audioVolume)
                    put("muteOriginalAudio", p.muteOriginalAudio)
                    put("audioFadeInSec", p.audioFadeInSec)
                    put("audioFadeOutSec", p.audioFadeOutSec)
                    put("voiceEffectId", p.voiceEffectId)
                    put("beatMarkersEnabled", p.beatMarkersEnabled)
                    put("overlayUri", p.overlayUri.orEmpty())
                    put("overlayOpacity", p.overlayOpacity)
                    put("overlayScale", p.overlayScale)
                    put("overlayX", p.overlayX)
                    put("overlayY", p.overlayY)
                    put("overlayMask", p.overlayMask)
                    put("textOverlays", EditorJsonCodec.encodeTextOverlays(p.textOverlays))
                    put("stickerOverlays", EditorJsonCodec.encodeStickers(p.stickerOverlays))
                    put("keyframes", EditorJsonCodec.encodeKeyframes(p.keyframes))
                    put("clips", EditorJsonCodec.encodeClips(p.clips))
                    put("thumbnailPath", p.thumbnailPath.orEmpty())
                    put("exportedVideoUri", p.exportedVideoUri.orEmpty())
                    put("exportedVideoPath", p.exportedVideoPath.orEmpty())
                    put("isUserImported", p.isUserImported)
                    put("chromaKeyEnabled", p.chromaKeyEnabled)
                    put("chromaKeyColorHex", p.chromaKeyColorHex)
                    put("chromaKeyIntensity", p.chromaKeyIntensity)
                    put("chromaKeySmoothness", p.chromaKeySmoothness)
                    put("chromaKeySpill", p.chromaKeySpill)
                    put("chromaKeyBgId", p.chromaKeyBgId)
                    put("chromaKeyBgUri", p.chromaKeyBgUri.orEmpty())
                    put("eqPresetId", p.eqPresetId)
                    put("eqBandsDb", JSONArray(p.eqBandsDb))
                    put("noiseReductionEnabled", p.noiseReductionEnabled)
                    put("noiseReductionStrength", p.noiseReductionStrength)
                    put("noiseHighPassEnabled", p.noiseHighPassEnabled)
                })
            }
            projectsFile.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    private fun loadAnalytics(): List<AnalyticsRecord> {
        if (!analyticsFile.exists()) {
            val defaults = defaultAnalytics()
            saveAnalytics(defaults)
            return defaults
        }
        return try {
            val arr = JSONArray(analyticsFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        AnalyticsRecord(
                            id = o.optString("id"),
                            userId = LOCAL_UID,
                            projectId = o.optString("projectId").takeIf { it.isNotBlank() },
                            title = o.optString("title"),
                            platform = o.optString("platform", PublishPlatform.YOUTUBE.name),
                            views = o.optLong("views"),
                            likes = o.optLong("likes"),
                            comments = o.optLong("comments"),
                            shares = o.optLong("shares"),
                            avgWatchPercent = o.optDouble("avgWatchPercent"),
                            resolution = o.optString("resolution", "1080p"),
                            publishedAtLabel = o.optString("publishedAtLabel", "Today"),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            defaultAnalytics()
        }
    }

    private fun saveAnalytics(list: List<AnalyticsRecord>) {
        try {
            val arr = JSONArray()
            list.forEach { r ->
                arr.put(JSONObject().apply {
                    put("id", r.id)
                    put("projectId", r.projectId.orEmpty())
                    put("title", r.title)
                    put("platform", r.platform)
                    put("views", r.views)
                    put("likes", r.likes)
                    put("comments", r.comments)
                    put("shares", r.shares)
                    put("avgWatchPercent", r.avgWatchPercent)
                    put("resolution", r.resolution)
                    put("publishedAtLabel", r.publishedAtLabel)
                })
            }
            analyticsFile.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    private fun loadMessages(): List<LiveChatMessage> {
        if (!messagesFile.exists()) {
            val defaults = defaultMessages()
            saveMessages(defaults)
            return defaults
        }
        return try {
            val arr = JSONArray(messagesFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        LiveChatMessage(
                            id = o.optString("id"),
                            userId = LOCAL_UID,
                            senderName = o.optString("senderName", "Host"),
                            platform = o.optString("platform", "HOST"),
                            text = o.optString("text"),
                            pinned = o.optBoolean("pinned", false),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            defaultMessages()
        }
    }

    private fun saveMessages(list: List<LiveChatMessage>) {
        try {
            val arr = JSONArray()
            list.forEach { m ->
                arr.put(JSONObject().apply {
                    put("id", m.id)
                    put("senderName", m.senderName)
                    put("platform", m.platform)
                    put("text", m.text)
                    put("pinned", m.pinned)
                })
            }
            messagesFile.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    private fun defaultProjects() = listOf(
        VideoProject(
            id = "starter_neon",
            userId = LOCAL_UID,
            title = "Tokyo Rain Night Reel",
            thumbnailKey = "neon_city",
            durationMs = 24000L,
            trimStartMs = 0L,
            trimEndMs = 21000L,
            aspectRatio = "9:16",
            filterId = "cine_teal",
            transitionId = "whip_zoom",
            resolution = "4K",
            upscaleEnabled = true,
            fps = 60L,
            transcriptText = "00:00 Rain turns every alley into a neon mirror.\n00:07 Color graded in Cine Teal and upscaled to 4K.\n00:14 Watch the full cut before you miss the drop.",
            hashtags = listOf("#CineTeal", "#TokyoNight", "#4KReel"),
            status = ProjectStatus.SYNCED.name,
            clipCount = 3L,
        ),
        VideoProject(
            id = "starter_alpine",
            userId = LOCAL_UID,
            title = "Alpine Golden Hour Drone",
            thumbnailKey = "alpine_drone",
            durationMs = 32000L,
            trimStartMs = 2000L,
            trimEndMs = 30000L,
            aspectRatio = "16:9",
            filterId = "golden_hour",
            transitionId = "crossfade",
            resolution = "4K",
            upscaleEnabled = true,
            fps = 30L,
            transcriptText = "00:00 Above the cloud deck right as golden hour hits.\n00:12 Smooth crossfades keep the horizon breathing.\n00:22 Save this for your next travel edit.",
            hashtags = listOf("#DroneCinematography", "#GoldenHour", "#4K"),
            status = ProjectStatus.EXPORTED.name,
            clipCount = 4L,
        ),
        VideoProject(
            id = "starter_desk",
            userId = LOCAL_UID,
            title = "Studio Mic Breakdown",
            thumbnailKey = "creator_desk",
            durationMs = 18000L,
            trimStartMs = 0L,
            trimEndMs = 18000L,
            aspectRatio = "9:16",
            filterId = "kodak_warm",
            transitionId = "slide_left",
            resolution = "1080p",
            upscaleEnabled = false,
            fps = 60L,
            hashtags = listOf("#CreatorSetup", "#TechShorts"),
            status = ProjectStatus.DRAFT.name,
            clipCount = 2L,
        ),
    )

    private fun defaultAnalytics() = listOf(
        AnalyticsRecord(
            id = "st_yt",
            userId = LOCAL_UID,
            title = "Tokyo Rain Night Reel",
            platform = PublishPlatform.YOUTUBE.name,
            views = 18420L,
            likes = 2140L,
            comments = 186L,
            shares = 412L,
            avgWatchPercent = 78.4,
            resolution = "4K",
            publishedAtLabel = "Dec 24",
        ),
        AnalyticsRecord(
            id = "st_tt",
            userId = LOCAL_UID,
            title = "Instant React: Drone Drop",
            platform = PublishPlatform.TIKTOK.name,
            views = 42910L,
            likes = 6830L,
            comments = 540L,
            shares = 1290L,
            avgWatchPercent = 86.2,
            resolution = "1080p",
            publishedAtLabel = "Dec 25",
        ),
        AnalyticsRecord(
            id = "st_ig",
            userId = LOCAL_UID,
            title = "Alpine Golden Hour Cut",
            platform = PublishPlatform.INSTAGRAM.name,
            views = 26350L,
            likes = 3920L,
            comments = 248L,
            shares = 890L,
            avgWatchPercent = 71.5,
            resolution = "4K",
            publishedAtLabel = "Dec 26",
        ),
    )

    private fun defaultMessages() = listOf(
        LiveChatMessage(
            id = "st_m1",
            userId = LOCAL_UID,
            senderName = "MayaVFX",
            platform = "YOUTUBE",
            text = "That Cine Teal LUT looks unreal in 4K!",
            pinned = false,
        ),
        LiveChatMessage(
            id = "st_m2",
            userId = LOCAL_UID,
            senderName = "ClipKing",
            platform = "TIKTOK",
            text = "Can you show the BG remover settings?",
            pinned = true,
        ),
    )

    companion object {
        const val LOCAL_UID = "local_creator"
    }
}
