package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiCaptionResult
import com.example.data.AiStudioRepository
import com.example.data.AiTaskState
import com.example.data.AiTranscriptResult
import com.example.data.FrameCutRepository
import com.example.data.LocalStudioStore
import com.example.data.ProjectStatus
import com.example.data.PublishPlatform
import com.example.data.StudioSettings
import com.example.data.StudioSettingsStore
import com.example.data.TimelineClip
import com.example.data.UiState
import com.example.data.VideoProject
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class CloudSyncStatus(val label: String) {
    SYNCED("Backed up"),
    SYNCING("Backing up…"),
    OFFLINE("Local only"),
    ERROR("Sync issue"),
}

class FrameCutViewModel(
    private val localStore: LocalStudioStore,
    private val cloudRepository: FrameCutRepository?,
    private val settingsStore: StudioSettingsStore,
    private val aiRepository: AiStudioRepository,
    val currentUserId: String,
    val userDisplayName: String,
) : ViewModel() {

    private val isCloudEnabled: Boolean get() = cloudRepository != null

    private val _cloudSyncStatus = MutableStateFlow(
        if (cloudRepository != null) CloudSyncStatus.SYNCING else CloudSyncStatus.OFFLINE
    )
    val cloudSyncStatus: StateFlow<CloudSyncStatus> = _cloudSyncStatus.asStateFlow()

    private val _lastBackupError = MutableStateFlow<String?>(null)
    val lastBackupError: StateFlow<String?> = _lastBackupError.asStateFlow()

    /**
     * When signed out (cloudRepository == null), emits pure local device projects with zero
     * Firestore listeners or network calls. When signed in, merges real-time Firestore cloud
     * backups with local device-only paths and unsynced local drafts.
     */
    val projectsState: StateFlow<UiState<List<VideoProject>>> = run {
        val repo = cloudRepository
        if (repo == null) {
            localStore.observeProjects()
                .map<List<VideoProject>, UiState<List<VideoProject>>> { localList ->
                    _cloudSyncStatus.value = CloudSyncStatus.OFFLINE
                    UiState.Success(localList)
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                    initialValue = UiState.Loading,
                )
        } else {
            val cloudProjectsFlow = repo.observeProjects(currentUserId)
                .map<List<VideoProject>, UiState<List<VideoProject>>> { projects ->
                    _cloudSyncStatus.value = CloudSyncStatus.SYNCED
                    _lastBackupError.value = null
                    UiState.Success(projects)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing cloud projects", rootError)
                    _cloudSyncStatus.value = CloudSyncStatus.ERROR
                    _lastBackupError.value = rootError.localizedMessage ?: "Cloud sync unavailable."
                    emit(UiState.Error(rootError.localizedMessage ?: "Cloud sync unavailable."))
                }

            combine(cloudProjectsFlow, localStore.observeProjects()) { cloudState, localList ->
                when (cloudState) {
                    is UiState.Success -> {
                        val localById = localList.associateBy { it.id }
                        val mergedCloud = cloudState.data.map { remote ->
                            val local = localById[remote.id]
                            if (local != null) {
                                remote.copy(
                                    thumbnailPath = local.thumbnailPath ?: remote.thumbnailPath,
                                    exportedVideoPath = local.exportedVideoPath ?: remote.exportedVideoPath,
                                    clips = remote.clips.mapIndexed { idx, rc ->
                                        val lc = local.clips.firstOrNull { it.id == rc.id } ?: local.clips.getOrNull(idx)
                                        if (lc != null && rc.thumbnailPath.isNullOrBlank()) {
                                            rc.copy(thumbnailPath = lc.thumbnailPath)
                                        } else rc
                                    },
                                )
                            } else remote
                        }
                        val cloudIds = mergedCloud.mapTo(mutableSetOf()) { it.id }
                        val unsyncedLocal = localList.filter { it.id.isNotBlank() && it.id !in cloudIds && it.id.startsWith("local_") }
                        UiState.Success(unsyncedLocal + mergedCloud)
                    }

                    is UiState.Error -> {
                        if (localList.isNotEmpty()) {
                            UiState.Success(localList)
                        } else {
                            cloudState
                        }
                    }

                    UiState.Loading -> {
                        if (localList.isNotEmpty()) {
                            UiState.Success(localList)
                        } else {
                            UiState.Loading
                        }
                    }
                }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )
        }
    }

    val settingsState: StateFlow<StudioSettings> = settingsStore.settings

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

    private var autoSaveJob: Job? = null

    fun selectProject(project: VideoProject) {
        _selectedProject.value = project
        _transcriptState.value = AiTaskState.Idle
        _captionState.value = AiTaskState.Idle
    }

    fun updateSettings(transform: (StudioSettings) -> StudioSettings) {
        settingsStore.update(transform)
    }

    fun resetSettings() {
        settingsStore.resetDefaults()
        _bannerMessage.value = "Settings reset to studio defaults."
    }

    fun clearAllProjects() {
        viewModelScope.launch {
            _isSyncing.value = true
            val repo = cloudRepository
            if (repo == null) {
                localStore.clearAllProjects()
                _selectedProject.value = null
                _isSyncing.value = false
                _cloudSyncStatus.value = CloudSyncStatus.OFFLINE
                _bannerMessage.value = "All local projects deleted."
                return@launch
            }
            _cloudSyncStatus.value = CloudSyncStatus.SYNCING
            val cloudResult = repo.deleteAllProjects()
            localStore.clearAllProjects()
            _selectedProject.value = null
            _isSyncing.value = false
            cloudResult.onSuccess {
                _cloudSyncStatus.value = CloudSyncStatus.SYNCED
                _bannerMessage.value = "All projects deleted from device and cloud."
            }.onFailure { err ->
                _cloudSyncStatus.value = CloudSyncStatus.ERROR
                _bannerMessage.value = err.localizedMessage ?: "Cleared local projects; cloud delete failed."
            }
        }
    }

    fun backupAllProjectsToCloud() {
        val repo = cloudRepository
        if (repo == null) {
            _bannerMessage.value = "Sign in with Google to enable cloud backup."
            return
        }
        val currentProjects = (projectsState.value as? UiState.Success)?.data.orEmpty()
        if (currentProjects.isEmpty()) {
            _bannerMessage.value = "No projects to back up yet."
            return
        }
        viewModelScope.launch {
            _isSyncing.value = true
            _cloudSyncStatus.value = CloudSyncStatus.SYNCING
            var backedUp = 0
            var failed = 0
            for (proj in currentProjects) {
                val res = repo.upsertProjectBackup(proj.copy(status = ProjectStatus.SYNCED.name))
                res.onSuccess { synced ->
                    localStore.updateProject(synced)
                    backedUp++
                }.onFailure {
                    failed++
                }
            }
            _isSyncing.value = false
            if (failed == 0) {
                _cloudSyncStatus.value = CloudSyncStatus.SYNCED
                _lastBackupError.value = null
                _bannerMessage.value = "Backed up $backedUp project${if (backedUp == 1) "" else "s"} to Firestore."
            } else {
                _cloudSyncStatus.value = CloudSyncStatus.ERROR
                _bannerMessage.value = "Backed up $backedUp; $failed failed. Check connection and retry."
            }
        }
    }

    fun projectsJsonSizeBytes(): Long = localStore.projectsFileSizeBytes()

    fun updateDraft(transform: (VideoProject) -> VideoProject) {
        val current = _selectedProject.value ?: return
        val updated = transform(current)
        _selectedProject.value = updated
        if (settingsState.value.autoSaveEnabled && updated.id.isNotBlank()) {
            autoSaveJob?.cancel()
            autoSaveJob = viewModelScope.launch {
                delay(700L)
                localStore.updateProject(updated)
                val repo = cloudRepository ?: return@launch
                _cloudSyncStatus.value = CloudSyncStatus.SYNCING
                repo.upsertProjectBackup(updated)
                    .onSuccess {
                        _cloudSyncStatus.value = CloudSyncStatus.SYNCED
                        _lastBackupError.value = null
                    }
                    .onFailure { err ->
                        _cloudSyncStatus.value = CloudSyncStatus.ERROR
                        _lastBackupError.value = err.localizedMessage
                    }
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
        overlayScale: Double? = null,
        overlayX: Double = 0.72,
        overlayY: Double = 0.28,
        onCreated: (VideoProject) -> Unit = {},
    ) {
        val prefs = settingsState.value
        viewModelScope.launch {
            _isSyncing.value = true
            val initialClips = if (!sourceUri.isNullOrBlank()) {
                listOf(
                    TimelineClip(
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
            val repo = cloudRepository
            val draft = VideoProject(
                userId = currentUserId,
                title = title,
                sourceUri = sourceUri,
                thumbnailKey = thumbnailKey,
                thumbnailPath = thumbnailPath,
                durationMs = durationMs,
                trimStartMs = 0L,
                trimEndMs = durationMs,
                aspectRatio = aspectRatio.ifBlank { prefs.defaultAspectRatio },
                filterId = "original",
                transitionId = if (reactionProject) "cut" else prefs.defaultTransitionId,
                resolution = prefs.defaultResolution,
                upscaleEnabled = prefs.defaultResolution == "4K",
                fps = prefs.defaultFps,
                showGuides = prefs.showGuidesByDefault,
                status = if (repo != null) ProjectStatus.SYNCED.name else ProjectStatus.DRAFT.name,
                reactionProject = reactionProject,
                clipCount = initialClips.size.coerceAtLeast(1).toLong(),
                clips = initialClips,
                overlayUri = overlayUri,
                overlayMask = overlayMask,
                overlayScale = (overlayScale ?: if (reactionProject) 0.56 else 0.42).coerceIn(0.25, 1.0),
                overlayX = overlayX.coerceIn(0.1, 0.9),
                overlayY = overlayY.coerceIn(0.1, 0.9),
                isUserImported = isUserImported,
            )

            if (repo == null) {
                val localRes = localStore.createProject(draft)
                _isSyncing.value = false
                localRes.onSuccess { saved ->
                    _selectedProject.value = saved
                    _cloudSyncStatus.value = CloudSyncStatus.OFFLINE
                    _bannerMessage.value = "\"${saved.title}\" created on device."
                    onCreated(saved)
                }.onFailure { err ->
                    _bannerMessage.value = err.localizedMessage ?: "Could not save project."
                }
                return@launch
            }

            _cloudSyncStatus.value = CloudSyncStatus.SYNCING
            val cloudResult = repo.createProject(draft)
            val savedProject = cloudResult.getOrNull() ?: run {
                _cloudSyncStatus.value = CloudSyncStatus.ERROR
                localStore.createProject(draft.copy(status = ProjectStatus.DRAFT.name)).getOrNull()
            }
            if (savedProject != null) {
                if (cloudResult.isSuccess) {
                    _cloudSyncStatus.value = CloudSyncStatus.SYNCED
                    _lastBackupError.value = null
                    localStore.createProject(savedProject)
                }
                _selectedProject.value = savedProject
                _bannerMessage.value = if (cloudResult.isSuccess) {
                    "\"${savedProject.title}\" saved & backed up to cloud."
                } else {
                    "\"${savedProject.title}\" saved locally. Cloud backup pending."
                }
                _isSyncing.value = false
                onCreated(savedProject)
            } else {
                _isSyncing.value = false
                _bannerMessage.value = cloudResult.exceptionOrNull()?.localizedMessage ?: "Could not save project."
            }
        }
    }

    fun applyCutoutToProject(
        targetProject: VideoProject?,
        cutoutUri: String,
        title: String,
        onDone: (VideoProject) -> Unit = {},
    ) {
        val prefs = settingsState.value
        viewModelScope.launch {
            _isSyncing.value = true
            val repo = cloudRepository
            val target = if (targetProject != null && targetProject.id.isNotBlank()) {
                targetProject.copy(
                    sourceUri = cutoutUri,
                    clips = emptyList(),
                    thumbnailPath = null,
                    isUserImported = true,
                    status = if (repo != null) ProjectStatus.SYNCED.name else ProjectStatus.DRAFT.name,
                )
            } else {
                VideoProject(
                    userId = currentUserId,
                    title = title.ifBlank { "BG Removed Cutout" },
                    sourceUri = cutoutUri,
                    thumbnailKey = "",
                    thumbnailPath = null,
                    isUserImported = true,
                    durationMs = 15000L,
                    trimStartMs = 0L,
                    trimEndMs = 15000L,
                    aspectRatio = prefs.defaultAspectRatio,
                    filterId = "original",
                    transitionId = prefs.defaultTransitionId,
                    resolution = prefs.defaultResolution,
                    upscaleEnabled = prefs.defaultResolution == "4K",
                    fps = prefs.defaultFps,
                    showGuides = prefs.showGuidesByDefault,
                    status = if (repo != null) ProjectStatus.SYNCED.name else ProjectStatus.DRAFT.name,
                    clipCount = 1L,
                )
            }

            if (repo == null) {
                val finalLocal = if (target.id.isBlank()) {
                    localStore.createProject(target).getOrNull()
                } else {
                    localStore.updateProject(target)
                    target
                }
                _isSyncing.value = false
                if (finalLocal != null) {
                    _selectedProject.value = finalLocal
                    _bannerMessage.value = "Cutout applied to \"${finalLocal.title}\"."
                    onDone(finalLocal)
                } else {
                    _bannerMessage.value = "Could not apply cutout."
                }
                return@launch
            }

            _cloudSyncStatus.value = CloudSyncStatus.SYNCING
            val cloudResult = repo.upsertProjectBackup(target)
            val finalProj = cloudResult.getOrNull() ?: run {
                _cloudSyncStatus.value = CloudSyncStatus.ERROR
                if (target.id.isBlank()) localStore.createProject(target).getOrNull()
                else {
                    localStore.updateProject(target)
                    target
                }
            }
            if (finalProj != null) {
                if (cloudResult.isSuccess) {
                    _cloudSyncStatus.value = CloudSyncStatus.SYNCED
                    localStore.updateProject(finalProj)
                }
                _selectedProject.value = finalProj
                _bannerMessage.value = "Cutout applied & backed up for \"${finalProj.title}\"."
                _isSyncing.value = false
                onDone(finalProj)
            } else {
                _isSyncing.value = false
                _bannerMessage.value = cloudResult.exceptionOrNull()?.localizedMessage ?: "Could not apply cutout."
            }
        }
    }

    fun saveProjectToCloud(project: VideoProject? = _selectedProject.value, markStatus: ProjectStatus? = null) {
        val target = project ?: return
        viewModelScope.launch {
            _isSyncing.value = true
            val repo = cloudRepository
            if (repo == null) {
                val localStatus = if (markStatus == ProjectStatus.EXPORTED || markStatus == ProjectStatus.PUBLISHED) {
                    markStatus
                } else {
                    ProjectStatus.DRAFT
                }
                val savedLocal = target.copy(status = localStatus.name)
                localStore.updateProject(savedLocal)
                if (_selectedProject.value?.id == target.id) {
                    _selectedProject.value = savedLocal
                }
                _isSyncing.value = false
                _cloudSyncStatus.value = CloudSyncStatus.OFFLINE
                _bannerMessage.value = "Saved \"${savedLocal.title}\" on this device. Sign in to enable cloud backup."
                return@launch
            }
            _cloudSyncStatus.value = CloudSyncStatus.SYNCING
            val nextStatus = markStatus ?: ProjectStatus.SYNCED
            val toSave = target.copy(status = nextStatus.name)
            val cloudResult = repo.upsertProjectBackup(toSave)
            _isSyncing.value = false
            cloudResult.onSuccess { synced ->
                localStore.updateProject(synced)
                if (_selectedProject.value?.id == target.id || target.id.isBlank()) {
                    _selectedProject.value = synced
                }
                _cloudSyncStatus.value = CloudSyncStatus.SYNCED
                _lastBackupError.value = null
                _bannerMessage.value = "Backed up \"${synced.title}\" to Firestore (${synced.resolution})."
            }.onFailure { err ->
                localStore.updateProject(toSave.copy(status = ProjectStatus.DRAFT.name))
                _cloudSyncStatus.value = CloudSyncStatus.ERROR
                _lastBackupError.value = err.localizedMessage
                _bannerMessage.value = err.localizedMessage ?: "Cloud backup failed; saved locally."
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            val repo = cloudRepository
            if (repo == null) {
                localStore.deleteProject(projectId)
                if (_selectedProject.value?.id == projectId) _selectedProject.value = null
                _bannerMessage.value = "Project removed from this device."
                return@launch
            }
            _cloudSyncStatus.value = CloudSyncStatus.SYNCING
            val cloudResult = repo.deleteProject(projectId)
            localStore.deleteProject(projectId)
            if (_selectedProject.value?.id == projectId) _selectedProject.value = null
            cloudResult.onSuccess {
                _cloudSyncStatus.value = CloudSyncStatus.SYNCED
                _bannerMessage.value = "Project removed from device and cloud."
            }.onFailure { err ->
                _cloudSyncStatus.value = CloudSyncStatus.ERROR
                _bannerMessage.value = err.localizedMessage ?: "Removed locally; cloud delete failed."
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
                val subtitleLines = result.cues
                    .mapNotNull { cue ->
                        cue.text.trim().takeIf { it.isNotEmpty() }?.let { "${cue.timestamp.trim()} $it" }
                    }
                val updated = project.copy(
                    transcriptText = subtitleLines.joinToString("\n").ifBlank { result.fullText },
                    hashtags = result.hashtags,
                    status = if (cloudRepository != null) ProjectStatus.SYNCED.name else project.status,
                )
                _selectedProject.value = updated
                if (updated.id.isNotBlank()) {
                    localStore.updateProject(updated)
                    cloudRepository?.upsertProjectBackup(updated)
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
                cloudRepository?.upsertProjectBackup(updated)
            }
            _selectedProject.value = updated
            _bannerMessage.value = "Shared \"${title.ifBlank { updated.title }}\" to ${platform.label}."
        }
    }

    private companion object {
        const val TAG = "FrameCutVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
