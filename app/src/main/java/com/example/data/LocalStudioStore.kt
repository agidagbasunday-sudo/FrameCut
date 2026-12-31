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
 * Open, sign-in-free local JSON store inside app-private filesDir so all edits
 * and cutouts persist immediately across restarts.
 */
class LocalStudioStore(private val context: Context) {
    private val projectsFile = File(context.filesDir, "framecut_projects.json")

    private val _projects = MutableStateFlow(loadProjects())

    fun observeProjects(): Flow<List<VideoProject>> = _projects.asStateFlow()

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

    suspend fun clearAllProjects(): Result<Unit> = withContext(Dispatchers.IO) {
        _projects.value = emptyList()
        saveProjects(emptyList())
        Result.success(Unit)
    }

    fun projectsFileSizeBytes(): Long = if (projectsFile.exists()) projectsFile.length() else 0L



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
                            thumbnailKey = o.optString("thumbnailKey", ""),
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
                            animationId = o.optString("animationId", "none"),
                            animationDurationSec = o.optDouble("animationDurationSec", 0.8).coerceIn(0.2, 3.0),
                            easeCurveId = o.optString("easeCurveId", "ease_in_out"),
                            maskShapeId = o.optString("maskShapeId", "none"),
                            maskFeather = o.optDouble("maskFeather", 0.0).coerceIn(0.0, 1.0),
                            stabilizerEnabled = o.optBoolean("stabilizerEnabled", false),
                            stabilizerLevel = o.optString("stabilizerLevel", "medium"),
                            voiceEnhancerEnabled = o.optBoolean("voiceEnhancerEnabled", false),
                            sfxTrackLabel = o.optString("sfxTrackLabel").takeIf { it.isNotBlank() },
                            sfxTrackUri = o.optString("sfxTrackUri").takeIf { it.isNotBlank() },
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
                    put("animationId", p.animationId)
                    put("animationDurationSec", p.animationDurationSec)
                    put("easeCurveId", p.easeCurveId)
                    put("maskShapeId", p.maskShapeId)
                    put("maskFeather", p.maskFeather)
                    put("stabilizerEnabled", p.stabilizerEnabled)
                    put("stabilizerLevel", p.stabilizerLevel)
                    put("voiceEnhancerEnabled", p.voiceEnhancerEnabled)
                    put("sfxTrackLabel", p.sfxTrackLabel.orEmpty())
                    put("sfxTrackUri", p.sfxTrackUri.orEmpty())
                })
            }
            projectsFile.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    private fun defaultProjects() = emptyList<VideoProject>()

    companion object {
        const val LOCAL_UID = "local_creator"
    }
}
