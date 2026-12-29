package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiCaptionResult
import com.example.data.AiStudioRepository
import com.example.data.AiTaskState
import com.example.data.AiTranscriptResult
import com.example.data.AnalyticsRecord
import com.example.data.FrameCutRepository
import com.example.data.LiveChatMessage
import com.example.data.LocalStudioStore
import com.example.data.ProjectStatus
import com.example.data.PublishPlatform
import com.example.data.UiState
import com.example.data.VideoProject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FrameCutViewModel(
    private val localStore: LocalStudioStore,
    private val aiRepository: AiStudioRepository,
    val currentUserId: String = LocalStudioStore.LOCAL_UID,
    val userDisplayName: String = "Creator",
) : ViewModel() {

    val projectsState: StateFlow<UiState<List<VideoProject>>> =
        localStore.observeProjects()
            .map<List<VideoProject>, UiState<List<VideoProject>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing projects", error)
                emit(UiState.Error(error.message ?: "Failed to load projects."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val analyticsState: StateFlow<UiState<List<AnalyticsRecord>>> =
        localStore.observeAnalytics()
            .map<List<AnalyticsRecord>, UiState<List<AnalyticsRecord>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing analytics", error)
                emit(UiState.Error(error.message ?: "Failed to load analytics."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val liveMessagesState: StateFlow<UiState<List<LiveChatMessage>>> =
        localStore.observeMessages()
            .map<List<LiveChatMessage>, UiState<List<LiveChatMessage>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing live chat", error)
                emit(UiState.Error(error.message ?: "Failed to load live chat."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    private val _selectedProject = MutableStateFlow<VideoProject?>(null)
    val selectedProject: StateFlow<VideoProject?> = _selectedProject.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _transcriptState = MutableStateFlow<AiTaskState<AiTranscriptResult>>(AiTaskState.Idle)
    val transcriptState: StateFlow<AiTaskState<AiTranscriptResult>> = _transcriptState.asStateFlow()

    private val _captionState = MutableStateFlow<AiTaskState<AiCaptionResult>>(AiTaskState.Idle)
    val captionState: StateFlow<AiTaskState<AiCaptionResult>> = _captionState.asStateFlow()

    private val _insightsState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val insightsState: StateFlow<AiTaskState<String>> = _insightsState.asStateFlow()

    private var autoSaveJob: Job? = null

    fun selectProject(project: VideoProject) {
        _selectedProject.value = project
        _transcriptState.value = AiTaskState.Idle
        _captionState.value = AiTaskState.Idle
    }

    fun updateDraft(transform: (VideoProject) -> VideoProject) {
        val current = _selectedProject.value ?: return
        val updated = transform(current)
        _selectedProject.value = updated
        if (updated.id.isNotBlank()) {
            autoSaveJob?.cancel()
            autoSaveJob = viewModelScope.launch {
                delay(450L)
                localStore.updateProject(updated)
            }
        }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun resetCaptionState() {
        _captionState.value = AiTaskState.Idle
    }

    fun showNotice(message: String) {
        _bannerMessage.value = message
    }

    fun loadStarterPack() {
        viewModelScope.launch {
            _isSyncing.value = true
            val result = localStore.loadStarterPack()
            _isSyncing.value = false
            result.onSuccess {
                _bannerMessage.value = "Starter studio reel & analytics loaded."
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Failed to load starter projects."
            }
        }
    }

    fun createProjectFromImport(
        title: String,
        sourceUri: String?,
        thumbnailKey: String,
        durationMs: Long,
        aspectRatio: String,
        reactionProject: Boolean = false,
        thumbnailPath: String? = null,
        isUserImported: Boolean = !sourceUri.isNullOrBlank(),
        overlayUri: String? = null,
        overlayMask: String = "rounded",
        onCreated: (VideoProject) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            val initialClips = if (!sourceUri.isNullOrBlank()) {
                listOf(
                    com.example.data.TimelineClip(
                        id = "clip_${System.currentTimeMillis()}_0",
                        sourceUri = sourceUri,
                        title = title,
                        thumbnailPath = thumbnailPath,
                        sourceDurationMs = durationMs.coerceAtLeast(300L),
                        inMs = 0L,
                        outMs = durationMs.coerceAtLeast(300L),
                    )
                )
            } else emptyList()
            val draft = VideoProject(
                title = title,
                sourceUri = sourceUri,
                thumbnailKey = thumbnailKey,
                thumbnailPath = thumbnailPath,
                durationMs = durationMs,
                trimStartMs = 0L,
                trimEndMs = durationMs,
                aspectRatio = aspectRatio,
                filterId = "original",
                transitionId = if (reactionProject) "cut" else "crossfade",
                resolution = "1080p",
                upscaleEnabled = false,
                fps = 60L,
                status = ProjectStatus.DRAFT.name,
                reactionProject = reactionProject,
                clipCount = initialClips.size.coerceAtLeast(1).toLong(),
                clips = initialClips,
                overlayUri = overlayUri,
                overlayMask = overlayMask,
                overlayScale = if (reactionProject) 0.56 else 0.42,
                overlayX = 0.72,
                overlayY = 0.28,
                isUserImported = isUserImported,
            )
            val result = localStore.createProject(draft)
            _isSyncing.value = false
            result.onSuccess { created ->
                _selectedProject.value = created
                _bannerMessage.value = "Saved \"${created.title}\" to Studio."
                onCreated(created)
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Could not save project."
            }
        }
    }

    fun applyCutoutToProject(
        targetProject: VideoProject?,
        cutoutUri: String,
        title: String,
        onDone: (VideoProject) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            val saved = if (targetProject != null && targetProject.id.isNotBlank()) {
                val updated = targetProject.copy(
                    sourceUri = cutoutUri,
                    clips = emptyList(),
                    thumbnailPath = null,
                    isUserImported = true,
                    status = ProjectStatus.SYNCED.name,
                )
                localStore.updateProject(updated).map { updated }
            } else {
                val fresh = VideoProject(
                    title = title.ifBlank { "BG Removed Cutout" },
                    sourceUri = cutoutUri,
                    thumbnailKey = "creator_desk",
                    thumbnailPath = null,
                    isUserImported = true,
                    durationMs = 15000L,
                    trimStartMs = 0L,
                    trimEndMs = 15000L,
                    aspectRatio = "9:16",
                    filterId = "natural",
                    transitionId = "crossfade",
                    resolution = "1080p",
                    upscaleEnabled = false,
                    fps = 60L,
                    status = ProjectStatus.SYNCED.name,
                    clipCount = 1L,
                )
                localStore.createProject(fresh)
            }
            _isSyncing.value = false
            saved.onSuccess { proj ->
                _selectedProject.value = proj
                _bannerMessage.value = "Cutout applied to \"${proj.title}\"."
                onDone(proj)
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Could not apply cutout."
            }
        }
    }

    fun saveProjectToCloud(project: VideoProject? = _selectedProject.value, markStatus: ProjectStatus? = null) {
        val target = project ?: return
        viewModelScope.launch {
            _isSyncing.value = true
            val toSave = if (markStatus != null) target.copy(status = markStatus.name) else target
            val result = if (toSave.id.isBlank()) {
                localStore.createProject(toSave).map { created ->
                    _selectedProject.value = created
                }
            } else {
                localStore.updateProject(toSave).also {
                    if (it.isSuccess) _selectedProject.value = toSave
                }
            }
            _isSyncing.value = false
            result.onSuccess {
                _bannerMessage.value = "Project saved (${toSave.resolution})."
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Could not save project."
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            val result = localStore.deleteProject(projectId)
            result.onSuccess {
                if (_selectedProject.value?.id == projectId) _selectedProject.value = null
                _bannerMessage.value = "Project removed."
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Failed to delete project."
            }
        }
    }

    fun runAutoTranscription(spokenNotes: String, frameBitmap: Bitmap?) {
        val project = _selectedProject.value ?: return
        viewModelScope.launch {
            _transcriptState.value = AiTaskState.Loading
            try {
                val result = aiRepository.generateAutoTranscript(project, spokenNotes, frameBitmap)
                _transcriptState.value = AiTaskState.Success(result)
                val updated = project.copy(
                    transcriptText = result.fullText,
                    hashtags = result.hashtags,
                    status = ProjectStatus.SYNCED.name,
                )
                _selectedProject.value = updated
                if (updated.id.isNotBlank()) {
                    localStore.updateProject(updated)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Transcription timed out", e)
                _transcriptState.value = AiTaskState.Error("Transcription timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Transcription failed", e)
                _transcriptState.value = AiTaskState.Error(
                    e.localizedMessage ?: "Automatic transcription failed."
                )
            }
        }
    }

    fun generatePublishCaption(platform: PublishPlatform) {
        val project = _selectedProject.value ?: return
        viewModelScope.launch {
            _captionState.value = AiTaskState.Loading
            try {
                val result = aiRepository.generatePlatformCaption(project, platform)
                _captionState.value = AiTaskState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Caption generation timed out", e)
                _captionState.value = AiTaskState.Error("Caption generation timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Caption generation failed", e)
                _captionState.value = AiTaskState.Error(
                    e.localizedMessage ?: "Could not generate caption."
                )
            }
        }
    }

    fun recordPublishedPost(platform: PublishPlatform, title: String) {
        val project = _selectedProject.value ?: return
        viewModelScope.launch {
            val updated = project.copy(status = ProjectStatus.PUBLISHED.name)
            if (updated.id.isNotBlank()) {
                localStore.updateProject(updated)
            }
            _selectedProject.value = updated
            val record = AnalyticsRecord(
                projectId = updated.id.ifBlank { null },
                title = title.ifBlank { updated.title },
                platform = platform.name,
                views = 0L,
                likes = 0L,
                comments = 0L,
                shares = 0L,
                avgWatchPercent = 0.0,
                resolution = updated.resolution,
                publishedAtLabel = FrameCutRepository.todayLabel(),
            )
            localStore.addAnalytics(record).onSuccess {
                _bannerMessage.value = "Tracked on ${platform.label} analytics."
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Failed to record analytics."
            }
        }
    }

    fun recordLiveSessionAnalytics(title: String, peakViewers: Long, likes: Long, chatCount: Long) {
        viewModelScope.launch {
            val record = AnalyticsRecord(
                title = title.ifBlank { "Live Studio Broadcast" },
                platform = PublishPlatform.LIVE.name,
                views = peakViewers,
                likes = likes,
                comments = chatCount,
                shares = (likes / 12L).coerceAtLeast(0L),
                avgWatchPercent = 64.0,
                resolution = "1080p",
                publishedAtLabel = FrameCutRepository.todayLabel(),
            )
            localStore.addAnalytics(record).onSuccess {
                _bannerMessage.value = "Live stream stats saved to Analytics."
            }
        }
    }

    fun updateAnalytics(
        recordId: String,
        views: Long,
        likes: Long,
        comments: Long,
        shares: Long,
        avgWatchPercent: Double,
    ) {
        viewModelScope.launch {
            localStore.updateAnalytics(
                recordId, views, likes, comments, shares, avgWatchPercent
            ).onSuccess {
                _bannerMessage.value = "Metrics updated."
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Could not update metrics."
            }
        }
    }

    fun sendLiveChatMessage(senderName: String, platform: String, text: String) {
        viewModelScope.launch {
            localStore.addLiveMessage(senderName, platform, text).onFailure { err ->
                _bannerMessage.value = err.message ?: "Failed to send message."
            }
        }
    }

    fun togglePinMessage(messageId: String, pinned: Boolean) {
        viewModelScope.launch {
            localStore.togglePinMessage(messageId, pinned).onFailure { err ->
                _bannerMessage.value = err.message ?: "Could not pin message."
            }
        }
    }

    fun generateAnalyticsInsights(records: List<AnalyticsRecord>) {
        viewModelScope.launch {
            _insightsState.value = AiTaskState.Loading
            try {
                val final = aiRepository.streamAnalyticsInsights(records) { partial ->
                    _insightsState.value = AiTaskState.Streaming(partial)
                }
                if (final.isNotBlank()) {
                    _insightsState.value = AiTaskState.Success(final)
                } else {
                    _insightsState.value = AiTaskState.Error("No insights returned.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Insights timed out", e)
                _insightsState.value = AiTaskState.Error("Insights timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Insights failed", e)
                _insightsState.value = AiTaskState.Error(
                    e.localizedMessage ?: "Failed to analyze performance."
                )
            }
        }
    }

    private companion object {
        const val TAG = "FrameCutVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
