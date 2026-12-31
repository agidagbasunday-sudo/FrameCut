package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Cloud backup repository for FrameCut projects in Firebase Firestore.
 * Stores complete project metadata, timeline edits, color grading, VFX, audio/EQ,
 * chroma key, text overlays, stickers, keyframes, and transcripts per authenticated user.
 * Device-local thumbnail/export absolute paths remain strictly on-device in LocalStudioStore.
 */
class FrameCutRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to back up projects to the cloud.")

    private fun projectsRef(uid: String) =
        db.collection("users").document(uid).collection("projects")

    fun observeProjects(userId: String): Flow<List<VideoProject>> = flow {
        val path = "users/$userId/projects"
        emitAll(
            projectsRef(userId)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VideoProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createProject(project: VideoProject): Result<VideoProject> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val sanitizedId = project.id.takeIf { VALID_ID_REGEX.matches(it) }
            val docRef = if (sanitizedId != null) {
                projectsRef(uid).document(sanitizedId)
            } else {
                projectsRef(uid).document()
            }
            docPath = docRef.path

            val (payload, normalized) = buildSanitizedProjectPayload(project, uid, isCreate = true)
            docRef.set(payload).await()
            Result.success(
                normalized.copy(
                    id = docRef.id,
                    userId = uid,
                    thumbnailPath = project.thumbnailPath,
                    exportedVideoPath = project.exportedVideoPath,
                    createdAt = Timestamp.now(),
                    updatedAt = Timestamp.now(),
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProject(project: VideoProject): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/${project.id}"
        return try {
            val uid = requireUserId()
            require(project.id.isNotBlank() && VALID_ID_REGEX.matches(project.id)) {
                "Invalid project ID for cloud backup"
            }
            val docRef = projectsRef(uid).document(project.id)
            docPath = docRef.path
            val (updates, _) = buildSanitizedProjectPayload(project, uid, isCreate = false)
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Safely backs up a project regardless of whether it already exists in Firestore,
     * preserving immutable userId/createdAt on updates.
     */
    suspend fun upsertProjectBackup(project: VideoProject): Result<VideoProject> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/${project.id}"
        return try {
            val uid = requireUserId()
            val sanitizedId = project.id.takeIf { VALID_ID_REGEX.matches(it) }
            val docRef = if (sanitizedId != null) {
                projectsRef(uid).document(sanitizedId)
            } else {
                projectsRef(uid).document()
            }
            docPath = docRef.path

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val (updates, normalized) = buildSanitizedProjectPayload(project, uid, isCreate = false)
                docRef.update(updates).await()
                Result.success(
                    normalized.copy(
                        id = docRef.id,
                        userId = uid,
                        thumbnailPath = project.thumbnailPath,
                        exportedVideoPath = project.exportedVideoPath,
                        createdAt = existingSnap.getTimestamp("createdAt") ?: project.createdAt,
                        updatedAt = Timestamp.now(),
                    )
                )
            } else {
                val (payload, normalized) = buildSanitizedProjectPayload(project, uid, isCreate = true)
                docRef.set(payload).await()
                Result.success(
                    normalized.copy(
                        id = docRef.id,
                        userId = uid,
                        thumbnailPath = project.thumbnailPath,
                        exportedVideoPath = project.exportedVideoPath,
                        createdAt = Timestamp.now(),
                        updatedAt = Timestamp.now(),
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank() && VALID_ID_REGEX.matches(projectId))
            val docRef = projectsRef(uid).document(projectId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllProjects(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            path = "users/$uid/projects"
            val snapshot = projectsRef(uid).get().await()
            if (snapshot.isEmpty) return Result.success(Unit)
            val batch = db.batch()
            snapshot.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun buildSanitizedProjectPayload(
        project: VideoProject,
        uid: String,
        isCreate: Boolean,
    ): Pair<Map<String, Any>, VideoProject> {
        val safeDuration = project.durationMs.coerceIn(300L, 36_000_000L)
        val safeStart = project.trimStartMs.coerceIn(0L, (safeDuration - 1L).coerceAtLeast(0L))
        val safeEnd = project.trimEndMs.coerceIn((safeStart + 1L).coerceAtMost(safeDuration), safeDuration)
        val safeTitle = project.title.trim().ifBlank { "Untitled Edit" }.take(120)
        val safeThumbKey = project.thumbnailKey.trim().take(40)
        val safeRatio = project.aspectRatio.takeIf { it in ALLOWED_ASPECT_RATIOS } ?: "9:16"
        val safeFilter = project.filterId.trim().ifBlank { "original" }.take(40)
        val safeTransition = project.transitionId.trim().ifBlank { "cut" }.take(40)
        val safeRes = if (project.resolution in StudioCatalog.allowedResolutions) project.resolution else "1080p"
        val safeFps = project.fps.takeIf { it in ALLOWED_FPS } ?: 60L
        val safeStatus = project.safeStatus().name
        val safeClipCount = project.clipCount.coerceIn(1L, 50L)
        val safeEffectId = project.effectId.trim().ifBlank { "none" }.take(40)
        val safeSpeedCurveId = project.speedCurveId.trim().ifBlank { "normal" }.take(40)
        val safeFreezeCount = project.freezeFrameCount.coerceIn(0L, 100L)
        val safeCanvasBg = project.canvasBgId.trim().ifBlank { "blur" }.take(40)
        val safeVoiceEffect = project.voiceEffectId.trim().ifBlank { "original" }.take(40)
        val safeOverlayMask = project.overlayMask.takeIf { it in ALLOWED_OVERLAY_MASKS } ?: "rounded"
        val safeChromaHex = project.chromaKeyColorHex.coerceIn(0L, 4_294_967_295L)
        val safeChromaBg = project.chromaKeyBgId.trim().ifBlank { "studio_dark" }.take(40)
        val safeEqPreset = project.eqPresetId.trim().ifBlank { "flat" }.take(40)
        val safeEqBands = if (project.eqBandsDb.size == 5) {
            project.eqBandsDb.map { it.coerceIn(-12.0, 12.0) }
        } else {
            listOf(0.0, 0.0, 0.0, 0.0, 0.0)
        }
        val safeAnimationId = project.animationId.trim().ifBlank { "none" }.take(40)
        val safeEaseCurveId = project.easeCurveId.trim().ifBlank { "ease_in_out" }.take(40)
        val safeMaskShapeId = project.maskShapeId.takeIf { it in ALLOWED_MASK_SHAPES } ?: "none"
        val safeStabilizerLevel = project.stabilizerLevel.takeIf { it in ALLOWED_STABILIZER_LEVELS } ?: "medium"
        val safeHashtags = project.hashtags.mapNotNull { it.trim().take(40).takeIf(String::isNotEmpty) }.take(15)

        val safeTextMaps = project.textOverlays.take(50).map { t ->
            mapOf(
                "id" to t.id.take(80),
                "text" to t.text.take(400),
                "styleId" to t.styleId.take(40),
                "colorHex" to t.colorHex,
                "bgEnabled" to t.bgEnabled,
                "scale" to t.scale.coerceIn(0.25, 4.0),
                "xFrac" to t.xFrac.coerceIn(0.0, 1.0),
                "yFrac" to t.yFrac.coerceIn(0.0, 1.0),
                "animationId" to t.animationId.take(40),
                "startFrac" to t.startFrac.coerceIn(0.0, 1.0),
                "endFrac" to t.endFrac.coerceIn(0.0, 1.0),
            )
        }
        val safeStickerMaps = project.stickerOverlays.take(50).map { s ->
            mapOf(
                "id" to s.id.take(80),
                "glyph" to s.glyph.take(32),
                "category" to s.category.take(40),
                "scale" to s.scale.coerceIn(0.25, 4.0),
                "xFrac" to s.xFrac.coerceIn(0.0, 1.0),
                "yFrac" to s.yFrac.coerceIn(0.0, 1.0),
                "rotationDeg" to s.rotationDeg.coerceIn(-360.0, 360.0),
            )
        }
        val safeKeyframeMaps = project.keyframes.take(100).map { k ->
            mapOf(
                "id" to k.id.take(80),
                "timeFrac" to k.timeFrac.coerceIn(0.0, 1.0),
                "scale" to k.scale.coerceIn(0.25, 5.0),
                "rotationDeg" to k.rotationDeg.coerceIn(-360.0, 360.0),
                "opacity" to k.opacity.coerceIn(0.0, 1.0),
                "offsetX" to k.offsetX.coerceIn(-1.0, 1.0),
                "offsetY" to k.offsetY.coerceIn(-1.0, 1.0),
            )
        }
        val safeClipMaps = project.clips.take(50).map { c ->
            mapOf(
                "id" to c.id.take(80),
                "sourceUri" to c.sourceUri.take(1000),
                "title" to c.title.take(120),
                "sourceDurationMs" to c.sourceDurationMs.coerceIn(300L, 36_000_000L),
                "inMs" to c.inMs.coerceIn(0L, 36_000_000L),
                "outMs" to c.outMs.coerceIn(0L, 36_000_000L),
                "speed" to c.speed.coerceIn(0.25, 4.0),
                "volume" to c.volume.coerceIn(0.0, 2.0),
                "muted" to c.muted,
                "transitionAfterId" to c.transitionAfterId.take(40),
                "transitionDurationMs" to c.transitionDurationMs.coerceIn(0L, 5000L),
            )
        }

        val map = mutableMapOf<String, Any?>(
            "title" to safeTitle,
            "sourceUri" to project.sourceUri?.takeIf { it.isNotBlank() }?.take(1000),
            "thumbnailKey" to safeThumbKey,
            "durationMs" to safeDuration,
            "trimStartMs" to safeStart,
            "trimEndMs" to safeEnd,
            "aspectRatio" to safeRatio,
            "filterId" to safeFilter,
            "transitionId" to safeTransition,
            "brightness" to project.brightness.coerceIn(-1.0, 1.0),
            "contrast" to project.contrast.coerceIn(0.5, 2.0),
            "saturation" to project.saturation.coerceIn(0.0, 2.0),
            "playbackSpeed" to project.playbackSpeed.coerceIn(0.25, 4.0),
            "resolution" to safeRes,
            "upscaleEnabled" to project.upscaleEnabled,
            "fps" to safeFps,
            "transcriptText" to project.transcriptText?.takeIf { it.isNotBlank() }?.take(8000),
            "hashtags" to safeHashtags,
            "status" to safeStatus,
            "reactionProject" to project.reactionProject,
            "clipCount" to safeClipCount,
            "warmth" to project.warmth.coerceIn(-1.0, 1.0),
            "tint" to project.tint.coerceIn(-1.0, 1.0),
            "vignette" to project.vignette.coerceIn(0.0, 1.0),
            "sharpen" to project.sharpen.coerceIn(0.0, 1.0),
            "opacity" to project.opacity.coerceIn(0.0, 1.0),
            "effectId" to safeEffectId,
            "effectIntensity" to project.effectIntensity.coerceIn(0.0, 1.0),
            "speedCurveId" to safeSpeedCurveId,
            "isReversed" to project.isReversed,
            "freezeFrameCount" to safeFreezeCount,
            "canvasBgId" to safeCanvasBg,
            "zoomScale" to project.zoomScale.coerceIn(0.25, 5.0),
            "rotationDeg" to project.rotationDeg.coerceIn(-360.0, 360.0),
            "flipHorizontal" to project.flipHorizontal,
            "flipVertical" to project.flipVertical,
            "showGuides" to project.showGuides,
            "audioTrackLabel" to project.audioTrackLabel?.takeIf { it.isNotBlank() }?.take(80),
            "audioTrackUri" to project.audioTrackUri?.takeIf { it.isNotBlank() }?.take(1000),
            "audioVolume" to project.audioVolume.coerceIn(0.0, 2.0),
            "muteOriginalAudio" to project.muteOriginalAudio,
            "audioFadeInSec" to project.audioFadeInSec.coerceIn(0.0, 10.0),
            "audioFadeOutSec" to project.audioFadeOutSec.coerceIn(0.0, 10.0),
            "voiceEffectId" to safeVoiceEffect,
            "beatMarkersEnabled" to project.beatMarkersEnabled,
            "overlayUri" to project.overlayUri?.takeIf { it.isNotBlank() }?.take(1000),
            "overlayOpacity" to project.overlayOpacity.coerceIn(0.0, 1.0),
            "overlayScale" to project.overlayScale.coerceIn(0.1, 2.0),
            "overlayX" to project.overlayX.coerceIn(0.0, 1.0),
            "overlayY" to project.overlayY.coerceIn(0.0, 1.0),
            "overlayMask" to safeOverlayMask,
            "textOverlays" to safeTextMaps,
            "stickerOverlays" to safeStickerMaps,
            "keyframes" to safeKeyframeMaps,
            "clips" to safeClipMaps,
            "exportedVideoUri" to project.exportedVideoUri?.takeIf { it.isNotBlank() }?.take(1000),
            "isUserImported" to project.isUserImported,
            "chromaKeyEnabled" to project.chromaKeyEnabled,
            "chromaKeyColorHex" to safeChromaHex,
            "chromaKeyIntensity" to project.chromaKeyIntensity.coerceIn(0.0, 1.0),
            "chromaKeySmoothness" to project.chromaKeySmoothness.coerceIn(0.0, 1.0),
            "chromaKeySpill" to project.chromaKeySpill.coerceIn(0.0, 1.0),
            "chromaKeyBgId" to safeChromaBg,
            "chromaKeyBgUri" to project.chromaKeyBgUri?.takeIf { it.isNotBlank() }?.take(1000),
            "eqPresetId" to safeEqPreset,
            "eqBandsDb" to safeEqBands,
            "noiseReductionEnabled" to project.noiseReductionEnabled,
            "noiseReductionStrength" to project.noiseReductionStrength.coerceIn(0.0, 1.0),
            "noiseHighPassEnabled" to project.noiseHighPassEnabled,
            "animationId" to safeAnimationId,
            "animationDurationSec" to project.animationDurationSec.coerceIn(0.2, 3.0),
            "easeCurveId" to safeEaseCurveId,
            "maskShapeId" to safeMaskShapeId,
            "maskFeather" to project.maskFeather.coerceIn(0.0, 1.0),
            "stabilizerEnabled" to project.stabilizerEnabled,
            "stabilizerLevel" to safeStabilizerLevel,
            "voiceEnhancerEnabled" to project.voiceEnhancerEnabled,
            "sfxTrackLabel" to project.sfxTrackLabel?.takeIf { it.isNotBlank() }?.take(80),
            "sfxTrackUri" to project.sfxTrackUri?.takeIf { it.isNotBlank() }?.take(1000),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (isCreate) {
            map["userId"] = uid
            map["createdAt"] = FieldValue.serverTimestamp()
        }

        val cleanMap = buildMap<String, Any> {
            map.forEach { (k, v) -> if (v != null) put(k, v) }
        }
        val normalized = project.copy(
            title = safeTitle,
            thumbnailKey = safeThumbKey,
            durationMs = safeDuration,
            trimStartMs = safeStart,
            trimEndMs = safeEnd,
            aspectRatio = safeRatio,
            filterId = safeFilter,
            transitionId = safeTransition,
            resolution = safeRes,
            fps = safeFps,
            status = safeStatus,
            clipCount = safeClipCount,
            effectId = safeEffectId,
            speedCurveId = safeSpeedCurveId,
            freezeFrameCount = safeFreezeCount,
            canvasBgId = safeCanvasBg,
            voiceEffectId = safeVoiceEffect,
            overlayMask = safeOverlayMask,
            chromaKeyColorHex = safeChromaHex,
            chromaKeyBgId = safeChromaBg,
            eqPresetId = safeEqPreset,
            eqBandsDb = safeEqBands,
            hashtags = safeHashtags,
            animationId = safeAnimationId,
            easeCurveId = safeEaseCurveId,
            maskShapeId = safeMaskShapeId,
            stabilizerLevel = safeStabilizerLevel,
        )
        return cleanMap to normalized
    }

    companion object {
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
        private val ALLOWED_ASPECT_RATIOS = setOf("16:9", "9:16", "1:1", "4:5", "21:9")
        private val ALLOWED_FPS = setOf(24L, 30L, 60L)
        private val ALLOWED_OVERLAY_MASKS = setOf("full", "rounded", "circle")
        private val ALLOWED_MASK_SHAPES = setOf("none", "rounded", "circle", "diamond", "split_h", "split_v", "letterbox")
        private val ALLOWED_STABILIZER_LEVELS = setOf("low", "medium", "high")
    }
}
