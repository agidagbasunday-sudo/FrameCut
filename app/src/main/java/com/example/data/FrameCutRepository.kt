package com.example.data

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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FrameCutRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync with FrameCut Cloud.")

    private fun projectsRef(uid: String) =
        db.collection("users").document(uid).collection("projects")

    private fun analyticsRef(uid: String) =
        db.collection("users").document(uid).collection("analytics")

    private fun liveMessagesRef(uid: String) =
        db.collection("users").document(uid).collection("liveMessages")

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

    fun observeAnalytics(userId: String): Flow<List<AnalyticsRecord>> = flow {
        val path = "users/$userId/analytics"
        emitAll(
            analyticsRef(userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AnalyticsRecord::class.java,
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

    fun observeLiveMessages(userId: String): Flow<List<LiveChatMessage>> = flow {
        val path = "users/$userId/liveMessages"
        emitAll(
            liveMessagesRef(userId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(60)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LiveChatMessage::class.java,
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
            val safeDuration = project.durationMs.coerceIn(1000L, 36_000_000L)
            val safeStart = project.trimStartMs.coerceIn(0L, safeDuration - 1000L)
            val safeEnd = project.trimEndMs.coerceIn(safeStart + 500L, safeDuration)
            val docRef = projectsRef(uid).document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to project.title.trim().ifBlank { "Untitled Edit" }.take(120),
                "sourceUri" to project.sourceUri?.take(1000),
                "thumbnailKey" to project.thumbnailKey.takeIf {
                    it in setOf("neon_city", "alpine_drone", "creator_desk", "live_stage", "custom")
                }.orEmpty().ifEmpty { "neon_city" },
                "durationMs" to safeDuration,
                "trimStartMs" to safeStart,
                "trimEndMs" to safeEnd,
                "aspectRatio" to project.aspectRatio.takeIf { it in setOf("16:9", "9:16", "1:1") }.orEmpty().ifEmpty { "9:16" },
                "filterId" to project.filterId.take(40).ifBlank { "original" },
                "transitionId" to project.transitionId.take(40).ifBlank { "cut" },
                "brightness" to project.brightness.coerceIn(-1.0, 1.0),
                "contrast" to project.contrast.coerceIn(0.5, 2.0),
                "saturation" to project.saturation.coerceIn(0.0, 2.0),
                "playbackSpeed" to project.playbackSpeed.coerceIn(0.25, 4.0),
                "resolution" to (if (project.resolution in StudioCatalog.allowedResolutions) project.resolution else "1080p"),
                "upscaleEnabled" to project.upscaleEnabled,
                "fps" to (project.fps.takeIf { it in setOf(24L, 30L, 60L) } ?: 60L),
                "transcriptText" to project.transcriptText?.take(8000),
                "hashtags" to project.hashtags.take(15).map { it.take(40) },
                "status" to project.safeStatus().name,
                "reactionProject" to project.reactionProject,
                "clipCount" to project.clipCount.coerceIn(1L, 50L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(
                project.copy(
                    id = docRef.id,
                    userId = uid,
                    durationMs = safeDuration,
                    trimStartMs = safeStart,
                    trimEndMs = safeEnd,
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
            require(project.id.isNotBlank()) { "Project ID cannot be blank" }
            val safeDuration = project.durationMs.coerceIn(1000L, 36_000_000L)
            val safeStart = project.trimStartMs.coerceIn(0L, safeDuration - 500L)
            val safeEnd = project.trimEndMs.coerceIn(safeStart + 1L, safeDuration)
            val docRef = projectsRef(uid).document(project.id)
            docPath = docRef.path

            val updates = mutableMapOf<String, Any?>(
                "title" to project.title.trim().ifBlank { "Untitled Edit" }.take(120),
                "thumbnailKey" to project.thumbnailKey,
                "durationMs" to safeDuration,
                "trimStartMs" to safeStart,
                "trimEndMs" to safeEnd,
                "aspectRatio" to project.aspectRatio.takeIf { it in setOf("16:9", "9:16", "1:1") }.orEmpty().ifEmpty { "9:16" },
                "filterId" to project.filterId.take(40).ifBlank { "original" },
                "transitionId" to project.transitionId.take(40).ifBlank { "cut" },
                "brightness" to project.brightness.coerceIn(-1.0, 1.0),
                "contrast" to project.contrast.coerceIn(0.5, 2.0),
                "saturation" to project.saturation.coerceIn(0.0, 2.0),
                "playbackSpeed" to project.playbackSpeed.coerceIn(0.25, 4.0),
                "resolution" to (if (project.resolution in StudioCatalog.allowedResolutions) project.resolution else "1080p"),
                "upscaleEnabled" to project.upscaleEnabled,
                "fps" to (project.fps.takeIf { it in setOf(24L, 30L, 60L) } ?: 60L),
                "hashtags" to project.hashtags.take(15).map { it.take(40) },
                "status" to project.safeStatus().name,
                "reactionProject" to project.reactionProject,
                "clipCount" to project.clipCount.coerceIn(1L, 50L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            project.sourceUri?.let { updates["sourceUri"] = it.take(1000) }
            project.transcriptText?.let { updates["transcriptText"] = it.take(8000) }

            docRef.update(updates.filterValues { it != null }).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank())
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

    suspend fun logAnalyticsRecord(record: AnalyticsRecord): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/analytics"
        return try {
            val uid = requireUserId()
            val docRef = analyticsRef(uid).document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "projectId" to record.projectId?.takeIf { it.isNotBlank() }?.take(128),
                "title" to record.title.trim().ifBlank { "Published Cut" }.take(120),
                "platform" to record.safePlatform().name,
                "views" to record.views.coerceIn(0L, 1_000_000_000L),
                "likes" to record.likes.coerceIn(0L, 1_000_000_000L),
                "comments" to record.comments.coerceIn(0L, 1_000_000_000L),
                "shares" to record.shares.coerceIn(0L, 1_000_000_000L),
                "avgWatchPercent" to record.avgWatchPercent.coerceIn(0.0, 100.0),
                "resolution" to (if (record.resolution in StudioCatalog.allowedResolutions) record.resolution else "1080p"),
                "publishedAtLabel" to record.publishedAtLabel.ifBlank { todayLabel() }.take(40),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAnalyticsMetrics(
        recordId: String,
        views: Long,
        likes: Long,
        comments: Long,
        shares: Long,
        avgWatchPercent: Double,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/analytics/$recordId"
        return try {
            val uid = requireUserId()
            require(recordId.isNotBlank())
            val docRef = analyticsRef(uid).document(recordId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "views" to views.coerceIn(0L, 1_000_000_000L),
                    "likes" to likes.coerceIn(0L, 1_000_000_000L),
                    "comments" to comments.coerceIn(0L, 1_000_000_000L),
                    "shares" to shares.coerceIn(0L, 1_000_000_000L),
                    "avgWatchPercent" to avgWatchPercent.coerceIn(0.0, 100.0),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendLiveMessage(senderName: String, platform: String, text: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/liveMessages"
        return try {
            val uid = requireUserId()
            val trimmed = text.trim()
            require(trimmed.isNotEmpty()) { "Message cannot be empty" }
            val safePlatform = platform.takeIf { it in setOf("HOST", "YOUTUBE", "TIKTOK", "INSTAGRAM") } ?: "HOST"
            val docRef = liveMessagesRef(uid).document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "senderName" to senderName.trim().ifBlank { "Creator" }.take(40),
                "platform" to safePlatform,
                "text" to trimmed.take(280),
                "pinned" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePinLiveMessage(messageId: String, pinned: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/liveMessages/$messageId"
        return try {
            val uid = requireUserId()
            require(messageId.isNotBlank())
            val docRef = liveMessagesRef(uid).document(messageId)
            docPath = docRef.path
            docRef.update("pinned", pinned).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun loadStarterStudioPack(): Result<Unit> {
        return try {
            val starters = listOf(
                VideoProject(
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
            starters.forEach { createProject(it).getOrThrow() }

            val starterAnalytics = listOf(
                AnalyticsRecord(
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
            starterAnalytics.forEach { logAnalyticsRecord(it).getOrThrow() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        fun todayLabel(): String =
            SimpleDateFormat("MMM d", Locale.US).format(Date())
    }
}
