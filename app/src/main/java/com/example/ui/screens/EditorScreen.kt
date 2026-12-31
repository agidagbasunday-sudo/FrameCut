package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShapeLine
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import com.example.ui.theme.PrimaryAccent
import com.example.ui.theme.SecondaryAccent
import com.example.ui.theme.StudioDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AiCaptionResult
import com.example.data.AiTaskState
import com.example.data.AiTranscriptResult
import com.example.data.EditorCatalog
import com.example.data.KeyframePoint
import com.example.data.MediaImporter
import com.example.data.MediaUtils
import com.example.data.ProjectStatus
import com.example.data.PublishPlatform
import com.example.data.StudioCatalog
import com.example.data.TimelineClip
import com.example.data.TransitionEngine
import com.example.data.TransitionFrameState
import com.example.data.VideoExportEngine
import com.example.data.VideoProject
import java.util.Locale
import com.example.ui.components.AspectSafeGuidesOverlay
import com.example.ui.components.CanvasBackdropLayer
import com.example.ui.components.FrameCutPosterImage
import com.example.ui.components.InteractiveOverlaysLayer
import com.example.ui.components.RealVideoPlayerSurface
import com.example.ui.components.ResolutionBadge
import com.example.ui.components.SyncedAudioTrackPlayer
import com.example.ui.components.TimelineFilterBar
import com.example.ui.components.VideoEffectOverlay
import com.example.ui.components.buildProColorFilter
import com.example.ui.components.interpolateKeyframes
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.LuminousTeal
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceRaised
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

private enum class EditorCategory(val label: String, val icon: ImageVector) {
    EDIT("Edit", Icons.Rounded.ContentCut),
    AUDIO("Audio", Icons.Rounded.AudioFile),
    TEXT("Text", Icons.Rounded.TextFields),
    LOOKS("Looks", Icons.Rounded.FilterVintage),
    MORE("More", Icons.Rounded.MoreHoriz),
}

private enum class EditorTab(val label: String, val icon: ImageVector, val category: EditorCategory) {
    MEDIA("Media", Icons.Rounded.MovieCreation, EditorCategory.EDIT),
    SPEED("Speed", Icons.Rounded.Speed, EditorCategory.EDIT),
    CROP("Crop", Icons.Rounded.Crop, EditorCategory.EDIT),
    MOTION("Motion", Icons.Rounded.Animation, EditorCategory.EDIT),
    KEYFRAMES("Keyframes", Icons.Rounded.Diamond, EditorCategory.EDIT),
    CUTOUT("Mask", Icons.Rounded.ShapeLine, EditorCategory.EDIT),
    AUDIO("Sounds", Icons.Rounded.AudioFile, EditorCategory.AUDIO),
    SFX("SFX", Icons.Rounded.GraphicEq, EditorCategory.AUDIO),
    ENHANCE("Voice FX", Icons.Rounded.RecordVoiceOver, EditorCategory.AUDIO),
    VOLUME("Volume & EQ", Icons.Rounded.VolumeUp, EditorCategory.AUDIO),
    TEXT("Text", Icons.Rounded.TextFields, EditorCategory.TEXT),
    STICKERS("Stickers", Icons.Rounded.EmojiEmotions, EditorCategory.TEXT),
    CAPTIONS("Captions", Icons.Rounded.Subtitles, EditorCategory.TEXT),
    FILTERS("Filters", Icons.Rounded.FilterVintage, EditorCategory.LOOKS),
    ADJUST("Adjust", Icons.Rounded.Tune, EditorCategory.LOOKS),
    EFFECTS("Effects", Icons.Rounded.AutoAwesome, EditorCategory.LOOKS),
    TRANSITIONS("Transitions", Icons.Rounded.SwapHoriz, EditorCategory.LOOKS),
    PIP("PIP", Icons.Rounded.PictureInPictureAlt, EditorCategory.MORE),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    project: VideoProject?,
    isSyncing: Boolean,
    transcriptState: AiTaskState<AiTranscriptResult>,
    captionState: AiTaskState<AiCaptionResult>,
    onUpdateDraft: ((VideoProject) -> VideoProject) -> Unit,
    onSaveCloud: (ProjectStatus?) -> Unit,
    onRunTranscribe: (spokenNotes: String, frameBitmap: android.graphics.Bitmap?) -> Unit,
    onGenerateCaption: (PublishPlatform) -> Unit,
    onRecordPublished: (PublishPlatform, String) -> Unit,
    onOpenBgRemover: (VideoProject) -> Unit,
    onNotice: (String) -> Unit,
    onCreateDefaultProject: () -> Unit,
    onBack: () -> Unit = {},
    decoderFallbackEnabled: Boolean = true,
    hapticsEnabled: Boolean = true,
) {
    if (project == null) {
        EmptyEditorState(onCreateDefaultProject = onCreateDefaultProject)
        return
    }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(EditorTab.MEDIA) }
    var activeSheetCategory by remember { mutableStateOf<EditorCategory?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    var showExportDialog by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var playheadMs by remember(project.id) { mutableLongStateOf(project.trimStartMs) }
    var transitionPulse by remember { mutableStateOf(false) }
    var vfxPhase by remember { mutableFloatStateOf(0f) }
    var voiceNotes by remember(project.id) { mutableStateOf("") }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var isExporting by remember { mutableStateOf(false) }
    var showPublishSheet by remember { mutableStateOf(false) }
    var selectedPlatform by remember { mutableStateOf(PublishPlatform.YOUTUBE) }
    var selectedTextId by remember(project.id) { mutableStateOf<String?>(null) }
    var selectedStickerId by remember(project.id) { mutableStateOf<String?>(null) }
    var selectedClipIndex by remember(project.id) { mutableStateOf(0) }
    var selectedBoundaryIndex by remember(project.id) { mutableStateOf(0) }
    var defaultTransitionDurationMs by remember(project.id) { mutableLongStateOf(550L) }
    var transitionPreviewToken by remember { mutableStateOf(0) }
    var isPreviewingTransition by remember { mutableStateOf(false) }
    val transitionPreviewAnim = remember { Animatable(0f) }
    var seekRequestMs by remember(project.id) { mutableStateOf<Long?>(null) }
    var playerError by remember(project.id, project.sourceUri) { mutableStateOf<String?>(null) }
    var playerDiagnostic by remember(project.id, project.sourceUri) { mutableStateOf<com.example.data.PlaybackDiagnosticReport?>(null) }
    var playerRetrySignal by remember(project.id, project.sourceUri) { mutableStateOf(0) }
    var isTranscodingCompat by remember(project.id, project.sourceUri) { mutableStateOf(false) }
    var compatProgress by remember(project.id, project.sourceUri) { mutableFloatStateOf(0f) }
    var exportJob by remember { mutableStateOf<Job?>(null) }
    var filmstrip by remember(project.id, project.sourceUri) { mutableStateOf<List<android.graphics.Bitmap>>(emptyList()) }
    var realWaveform by remember(project.id, project.sourceUri) { mutableStateOf<List<Float>>(emptyList()) }

    var freezeBadgeVisible by remember { mutableStateOf(false) }
    var isFullScreenPreview by remember { mutableStateOf(false) }
    var showPipInMore by remember { mutableStateOf(false) }
    var sfxPreviewUri by remember { mutableStateOf<String?>(null) }
    var sfxPlayToken by remember { mutableStateOf(0) }
    var sfxPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var animPreviewToken by remember { mutableStateOf(0) }
    val clipAnimAnimatable = remember { Animatable(1f) }

    BackHandler(enabled = isFullScreenPreview) {
        isFullScreenPreview = false
    }

    LaunchedEffect(activeSheetCategory) {
        if (activeSheetCategory != EditorCategory.MORE) {
            showPipInMore = false
        }
    }

    LaunchedEffect(sfxPlayToken) {
        val uriStr = sfxPreviewUri ?: return@LaunchedEffect
        if (sfxPlayToken <= 0) return@LaunchedEffect
        try {
            sfxPlayer?.release()
            val mp = MediaPlayer().apply {
                setDataSource(context, Uri.parse(uriStr))
                setVolume(1f, 1f)
                setOnPreparedListener { player ->
                    try {
                        player.start()
                    } catch (_: Exception) {
                        player.release()
                        if (sfxPlayer === player) sfxPlayer = null
                    }
                }
                setOnCompletionListener { player ->
                    try {
                        player.release()
                    } catch (_: Exception) {
                    }
                    if (sfxPlayer === player) sfxPlayer = null
                }
                setOnErrorListener { player, _, _ ->
                    try {
                        player.release()
                    } catch (_: Exception) {
                    }
                    if (sfxPlayer === player) sfxPlayer = null
                    true
                }
                prepareAsync()
            }
            sfxPlayer = mp
        } catch (_: Exception) {
            onNotice("Could not play SFX preview.")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                sfxPlayer?.release()
            } catch (_: Exception) {
            }
            sfxPlayer = null
        }
    }

    LaunchedEffect(animPreviewToken, project.animationId, project.animationDurationSec) {
        if (project.animationId == "none") {
            clipAnimAnimatable.snapTo(1f)
        } else if (animPreviewToken > 0) {
            val durMs = (project.animationDurationSec * 1000.0).toInt().coerceIn(250, 2600)
            clipAnimAnimatable.snapTo(0f)
            clipAnimAnimatable.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durMs, easing = LinearEasing),
            )
        }
    }

    val primarySourceUri = project.clips.firstOrNull()?.sourceUri ?: project.sourceUri
    val isImageCutout = remember(primarySourceUri) {
        val lower = primarySourceUri?.lowercase().orEmpty()
        lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp")
    }
    val activeClips = remember(
        project.clips, project.sourceUri, project.trimStartMs, project.trimEndMs,
        project.durationMs, project.playbackSpeed, project.muteOriginalAudio, project.audioVolume, isImageCutout,
    ) {
        if (isImageCutout) emptyList() else project.resolvedClips()
    }
    val hasRealVideo = activeClips.isNotEmpty()
    val safeDur = (if (hasRealVideo) activeClips.sumOf { it.trimmedDurationMs() } else project.durationMs)
        .coerceAtLeast(1000L).toFloat()
    val playFrac = (playheadMs / safeDur).coerceIn(0f, 1f)

    // Load real video filmstrip & real PCM audio waveform peaks once per imported video
    LaunchedEffect(project.id, project.sourceUri) {
        val primarySrc = activeClips.firstOrNull()?.sourceUri ?: project.sourceUri
        if (!primarySrc.isNullOrBlank()) {
            val dur = activeClips.firstOrNull()?.sourceDurationMs ?: project.durationMs
            filmstrip = MediaImporter.extractFilmstrip(context, primarySrc, dur, count = 8)
            realWaveform = MediaImporter.extractAudioWaveform(context, primarySrc, buckets = 48)
        } else {
            filmstrip = emptyList()
            realWaveform = emptyList()
        }
    }

    // Undo / Redo history stack scoped per project
    val undoStack = remember(project.id) { mutableStateListOf<VideoProject>() }
    val redoStack = remember(project.id) { mutableStateListOf<VideoProject>() }
    var lastPushTimeMs by remember(project.id) { mutableLongStateOf(0L) }

    val applyEdit: ((VideoProject) -> VideoProject) -> Unit = { transform ->
        val now = System.currentTimeMillis()
        if (now - lastPushTimeMs > 380L) {
            if (undoStack.size >= 30) undoStack.removeAt(0)
            undoStack.add(project)
            redoStack.clear()
            lastPushTimeMs = now
        }
        onUpdateDraft(transform)
    }

    // Thread-safe live Chroma Key uniform holder updated at 60fps with zero decoder teardown
    val chromaKeyParams = remember(project.id) {
        com.example.data.ChromaKeyParams().apply { updateFrom(project) }
    }
    chromaKeyParams.updateFrom(project)

    // Thread-safe live 5-band EQ + Noise Reduction DSP parameter holder
    val audioDspParams = remember(project.id) {
        com.example.data.AudioDspParams().apply { updateFrom(project) }
    }
    audioDspParams.updateFrom(project)

    // Synchronized background music player with real-time Fade In / Fade Out volume ramping
    val liveAudioFade = com.example.ui.components.computeFadeGain(
        positionMs = playheadMs,
        totalDurationMs = safeDur.toLong(),
        fadeInSec = project.audioFadeInSec.toFloat(),
        fadeOutSec = project.audioFadeOutSec.toFloat(),
    )
    SyncedAudioTrackPlayer(
        audioUri = project.audioTrackUri,
        isPlaying = isPlaying,
        volume = project.audioVolume.toFloat().coerceIn(0f, 1f),
        gainMultiplier = liveAudioFade,
    )

    // Real-time Reverse stepping on real video + fallback playback timer for demo/image scenes
    LaunchedEffect(
        hasRealVideo,
        isPlaying,
        project.trimStartMs,
        project.trimEndMs,
        project.playbackSpeed,
        project.speedCurveId,
        project.isReversed,
        safeDur,
    ) {
        if (!isPlaying) return@LaunchedEffect
        val stepMs = 70L
        if (hasRealVideo && !project.isReversed) {
            // Forward ExoPlayer drives real position; just tick VFX animation phase smoothly
            while (isPlaying) {
                delay(stepMs)
                vfxPhase += 0.14f
            }
            return@LaunchedEffect
        }
        if (hasRealVideo && project.isReversed) {
            val totalMs = safeDur.toLong().coerceAtLeast(1000L)
            while (isPlaying) {
                delay(stepMs)
                vfxPhase += 0.14f
                val curFrac = (playheadMs / safeDur).coerceIn(0f, 1f)
                val curveMult = EditorCatalog.sampleSpeedCurve(project.speedCurveId, curFrac)
                val stepDelta = (stepMs * project.playbackSpeed * curveMult).toLong().coerceAtLeast(24L)
                val next = playheadMs - stepDelta
                val wrapped = if (next <= 0L) {
                    transitionPulse = true
                    totalMs
                } else next
                playheadMs = wrapped
                seekRequestMs = wrapped
            }
            return@LaunchedEffect
        }
        while (isPlaying) {
            delay(stepMs)
            vfxPhase += 0.14f
            val curFrac = (playheadMs / safeDur).coerceIn(0f, 1f)
            val curveMult = EditorCatalog.sampleSpeedCurve(project.speedCurveId, curFrac)
            val stepDelta = (stepMs * project.playbackSpeed * curveMult).toLong().coerceAtLeast(16L)
            if (project.isReversed) {
                val next = playheadMs - stepDelta
                if (next <= project.trimStartMs) {
                    playheadMs = project.trimEndMs
                    transitionPulse = true
                } else {
                    playheadMs = next
                }
            } else {
                val next = playheadMs + stepDelta
                if (next >= project.trimEndMs) {
                    playheadMs = project.trimStartMs
                    transitionPulse = true
                } else {
                    playheadMs = next
                }
            }
        }
    }

    LaunchedEffect(freezeBadgeVisible) {
        if (freezeBadgeVisible) {
            delay(1400L)
            freezeBadgeVisible = false
        }
    }

    val safeBoundaryIdx = if (activeClips.size >= 2) {
        selectedBoundaryIndex.coerceIn(0, activeClips.size - 2)
    } else 0
    val selectedBoundaryTransitionId = if (activeClips.size >= 2) {
        TransitionEngine.effectiveTransitionId(activeClips[safeBoundaryIdx], project.transitionId)
    } else {
        project.transitionId
    }
    val selectedBoundaryDurationMs = if (activeClips.size >= 2) {
        TransitionEngine.effectiveDurationMs(activeClips[safeBoundaryIdx])
    } else {
        defaultTransitionDurationMs.coerceIn(200L, 1500L)
    }

    LaunchedEffect(transitionPulse, transitionPreviewToken) {
        if (transitionPulse || transitionPreviewToken > 0) {
            val animDur = selectedBoundaryDurationMs.coerceIn(280L, 1400L).toInt()
            if (selectedBoundaryTransitionId != "cut") {
                isPreviewingTransition = true
                transitionPreviewAnim.snapTo(0f)
                transitionPreviewAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = animDur, easing = LinearEasing),
                )
                isPreviewingTransition = false
            }
            transitionPulse = false
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val spoken = matches?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            voiceNotes = if (voiceNotes.isBlank()) spoken else "$voiceNotes $spoken"
            onNotice("Captured voiceover dictation.")
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            try {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak voiceover for auto-captions")
                }
                speechLauncher.launch(intent)
            } catch (_: Exception) {
                onNotice("Speech dictation is not available on this device.")
            }
        } else {
            onNotice("Microphone permission denied. Type notes or tap Auto-Transcribe.")
        }
    }

    val mediaAddClipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val imported = MediaImporter.importVideo(context, uri)
                imported.onSuccess { info ->
                    val newClip = TimelineClip(
                        id = "clip_${System.currentTimeMillis()}_${activeClips.size}",
                        sourceUri = info.localUri,
                        title = info.title,
                        thumbnailPath = info.thumbnailPath,
                        sourceDurationMs = info.durationMs,
                        inMs = 0L,
                        outMs = info.durationMs,
                    )
                    val updated = activeClips + newClip
                    applyEdit { p ->
                        p.copy(
                            clips = updated,
                            clipCount = updated.size.toLong(),
                            durationMs = updated.sumOf { it.trimmedDurationMs() },
                            trimEndMs = updated.sumOf { it.trimmedDurationMs() },
                        )
                    }
                    onNotice("Added clip: ${info.title}")
                }.onFailure { err ->
                    onNotice(err.localizedMessage ?: "Could not import clip.")
                }
            }
        }
    }

    val mediaReplaceClipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val imported = MediaImporter.importVideo(context, uri)
                imported.onSuccess { info ->
                    if (hasRealVideo) {
                        val list = activeClips.toMutableList()
                        val idx = selectedClipIndex.coerceIn(0, list.lastIndex)
                        val old = list[idx]
                        list[idx] = old.copy(
                            sourceUri = info.localUri,
                            title = info.title,
                            thumbnailPath = info.thumbnailPath,
                            sourceDurationMs = info.durationMs,
                            inMs = 0L,
                            outMs = info.durationMs,
                        )
                        val total = list.sumOf { it.trimmedDurationMs() }
                        applyEdit { p ->
                            p.copy(
                                sourceUri = if (idx == 0) info.localUri else p.sourceUri,
                                clips = list,
                                clipCount = list.size.toLong(),
                                durationMs = total,
                                trimEndMs = total,
                            )
                        }
                        onNotice("Replaced clip #${idx + 1} with ${info.title}.")
                    } else {
                        val newClip = TimelineClip(
                            id = "clip_${System.currentTimeMillis()}_0",
                            sourceUri = info.localUri,
                            title = info.title,
                            thumbnailPath = info.thumbnailPath,
                            sourceDurationMs = info.durationMs,
                            inMs = 0L,
                            outMs = info.durationMs,
                        )
                        applyEdit { p ->
                            p.copy(
                                sourceUri = info.localUri,
                                thumbnailPath = info.thumbnailPath,
                                clips = listOf(newClip),
                                clipCount = 1L,
                                durationMs = info.durationMs,
                                trimStartMs = 0L,
                                trimEndMs = info.durationMs,
                            )
                        }
                        onNotice("Loaded clip: ${info.title}.")
                    }
                }.onFailure { err ->
                    onNotice(err.localizedMessage ?: "Could not replace clip.")
                }
            }
        }
    }

    val activeFilter = StudioCatalog.filterById(project.filterId)
    val combinedBrightness = (project.brightness.toFloat() + activeFilter.brightness).coerceIn(-0.6f, 0.6f)
    val combinedContrast = (project.contrast.toFloat() * activeFilter.contrast).coerceIn(0.4f, 2.2f)
    val combinedSaturation = (project.saturation.toFloat() * activeFilter.saturation).coerceIn(0f, 2.2f)
    val colorMatrixValues = remember(
        combinedBrightness, combinedContrast, combinedSaturation,
        project.warmth, project.tint, project.sharpen,
    ) {
        com.example.ui.components.buildProColorMatrixValues(
            brightness = combinedBrightness,
            contrast = combinedContrast,
            saturation = combinedSaturation,
            warmth = project.warmth.toFloat(),
            tint = project.tint.toFloat(),
            sharpen = project.sharpen.toFloat(),
        )
    }
    val colorFilter = remember(colorMatrixValues) {
        androidx.compose.ui.graphics.ColorFilter.colorMatrix(
            androidx.compose.ui.graphics.ColorMatrix(colorMatrixValues)
        )
    }

    val kf = remember(project.keyframes, playFrac) {
        interpolateKeyframes(project.keyframes, playFrac)
    }

    val activeBoundaryTransition = remember(activeClips, playheadMs, project.transitionId) {
        TransitionEngine.detectActiveTransition(activeClips, playheadMs, project.transitionId)
    }
    val activeTransitionIdForOverlay = when {
        isPreviewingTransition -> selectedBoundaryTransitionId
        activeBoundaryTransition != null -> activeBoundaryTransition.transitionId
        else -> null
    }
    val activeTransitionDurationMs = when {
        isPreviewingTransition -> selectedBoundaryDurationMs
        activeBoundaryTransition != null -> activeBoundaryTransition.durationMs
        else -> 0L
    }
    val transitionFrame = remember(
        isPreviewingTransition,
        transitionPreviewAnim.value,
        selectedBoundaryTransitionId,
        activeBoundaryTransition,
    ) {
        when {
            isPreviewingTransition -> TransitionEngine.evaluateFrame(
                selectedBoundaryTransitionId,
                transitionPreviewAnim.value,
            )
            activeBoundaryTransition != null -> TransitionEngine.evaluateFrame(
                activeBoundaryTransition.transitionId,
                activeBoundaryTransition.progress,
            )
            else -> TransitionFrameState()
        }
    }

    val clipAnimFrame = evaluateClipAnimation(
        animationId = project.animationId,
        easeCurveId = project.easeCurveId,
        rawProgress = clipAnimAnimatable.value,
    )
    val stabZoom = if (project.stabilizerEnabled) {
        EditorCatalog.stabilizerLevelById(project.stabilizerLevel).cropZoom
    } else 1f
    val shakeShift = if (project.effectId == "shake" && isPlaying) {
        sin(vfxPhase * 24f) * 7f * project.effectIntensity.toFloat()
    } else 0f
    val liveBlurPx = when {
        transitionFrame.blurPx > 0.5f -> transitionFrame.blurPx
        clipAnimFrame.blurPx > 0.5f -> clipAnimFrame.blurPx
        project.effectId == "soft_blur" -> (8f * project.effectIntensity.toFloat()).coerceAtLeast(1f)
        else -> 0f
    }

    val captionDurationMs = project.trimmedDurationMs()
    val activeCaptionLine = remember(
        project.transcriptText,
        playheadMs,
        project.trimStartMs,
        captionDurationMs,
    ) {
        val lines = project.transcriptText
            ?.lines()
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        if (lines.isEmpty()) null
        else {
            val timestampedLines = lines.mapNotNull { line ->
                val match = Regex("""^((?:\d{2}:)?\d{2}:\d{2})\s*(.*)$""").matchEntire(line)
                    ?: return@mapNotNull null
                val parts = match.groupValues[1].split(':').mapNotNull(String::toLongOrNull)
                if (parts.size !in 2..3) return@mapNotNull null
                val seconds = if (parts.size == 3) {
                    parts[0] * 3600L + parts[1] * 60L + parts[2]
                } else {
                    parts[0] * 60L + parts[1]
                }
                seconds * 1000L to match.groupValues[2].trim()
            }
            if (timestampedLines.isNotEmpty()) {
                val elapsedMs = (playheadMs - project.trimStartMs).coerceAtLeast(0L)
                (timestampedLines.lastOrNull { it.first <= elapsedMs } ?: timestampedLines.first()).second
            } else {
                val fraction = (playheadMs - project.trimStartMs).toFloat() /
                    captionDurationMs.coerceAtLeast(1000L).toFloat()
                lines[(fraction * lines.size).toInt().coerceIn(0, lines.lastIndex)]
            }
        }
    }

    val monitorRatio = when (project.aspectRatio) {
        "16:9" -> 16f / 9f
        "1:1" -> 1f
        "21:9" -> 21f / 9f
        "4:5" -> 4f / 5f
        else -> 9f / 16f
    }

    val performSplit: () -> Unit = {
        if (hasRealVideo) {
            val list = activeClips.toMutableList()
            var acc = 0L
            var splitDone = false
            for (i in list.indices) {
                val c = list[i]
                val clipDur = c.trimmedDurationMs()
                val startGlobal = acc
                val endGlobal = acc + clipDur
                if (playheadMs > startGlobal + 250L && playheadMs < endGlobal - 250L) {
                    val localCutMs = c.inMs + (playheadMs - startGlobal)
                    val first = c.copy(
                        id = "clip_${System.currentTimeMillis()}_${i}a",
                        outMs = localCutMs,
                    )
                    val second = c.copy(
                        id = "clip_${System.currentTimeMillis()}_${i}b",
                        inMs = localCutMs,
                    )
                    list.removeAt(i)
                    list.add(i, second)
                    list.add(i, first)
                    selectedClipIndex = i + 1
                    splitDone = true
                    break
                }
                acc = endGlobal
            }
            if (!splitDone) {
                val idx = selectedClipIndex.coerceIn(0, list.lastIndex)
                val c = list[idx]
                if (c.trimmedDurationMs() < 600L) {
                    onNotice("Clip is too short to split further.")
                } else {
                    val midMs = c.inMs + (c.trimmedDurationMs() / 2L)
                    val first = c.copy(id = "clip_${System.currentTimeMillis()}_a", outMs = midMs)
                    val second = c.copy(id = "clip_${System.currentTimeMillis()}_b", inMs = midMs)
                    list.removeAt(idx)
                    list.add(idx, second)
                    list.add(idx, first)
                    selectedClipIndex = idx + 1
                    splitDone = true
                }
            }
            if (splitDone) {
                applyEdit { p -> p.copy(clips = list, clipCount = list.size.toLong()) }
                transitionPulse = true
                onNotice("Split clip into ${list.size} real segments at ${MediaUtils.formatTimecode(playheadMs)}.")
            }
        } else {
            if (project.clipCount >= 20L) {
                onNotice("Maximum of 20 clip segments reached.")
            } else {
                applyEdit { p -> p.copy(clipCount = (p.clipCount + 1L).coerceAtMost(20L)) }
                transitionPulse = true
                onNotice("Split clip at ${MediaUtils.formatTimecode(playheadMs)}.")
            }
        }
    }

    val performSwitchClip: (Int) -> Unit = { delta ->
        if (!hasRealVideo || activeClips.size < 2) {
            onNotice("Add at least two clips to switch clip order.")
        } else {
            val list = activeClips.toMutableList()
            val idx = selectedClipIndex.coerceIn(0, list.lastIndex)
            val target = idx + delta
            if (target !in list.indices) {
                onNotice(if (delta < 0) "Clip is already first." else "Clip is already last.")
            } else {
                val moved = list[idx]
                list[idx] = list[target]
                list[target] = moved
                selectedClipIndex = target
                applyEdit { p -> p.copy(clips = list, clipCount = list.size.toLong()) }
                onNotice("Switched clip #${idx + 1} with #${target + 1}.")
            }
        }
    }

    val performCaptureFrame: () -> Unit = {
        scope.launch {
            val res = MediaUtils.captureAndSaveFrame(context, project, playheadMs)
            res.onSuccess { name ->
                onNotice("Captured frame $name to Pictures/FrameCut.")
            }.onFailure { err ->
                onNotice(err.localizedMessage ?: "Could not capture frame.")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioVoid),
    ) {
        // Ultra-minimal CapCut-style Editor Top Bar (hidden in full-screen preview)
        if (!isFullScreenPreview) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(StudioVoid)
                .padding(horizontal = 6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("editor_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Studio",
                        tint = TextPrimary,
                    )
                }
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(end = 6.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioSurfaceRaised)
                        .border(1.dp, StudioDivider, RoundedCornerShape(8.dp))
                        .clickable { showExportDialog = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("editor_resolution_pill"),
                ) {
                    Text(
                        text = if (project.upscaleEnabled) "4K" else project.resolution,
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryAccent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                IconButton(
                    onClick = { isFullScreenPreview = true },
                    modifier = Modifier.testTag("editor_fullscreen_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fullscreen,
                        contentDescription = "Full screen preview",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Button(
                    onClick = { showExportDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryAccent,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 14.dp,
                        vertical = 6.dp,
                    ),
                    modifier = Modifier.testTag("editor_header_export_button"),
                ) {
                    Text(
                        text = "Export",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        }

        // Pinned Central Video Preview Stage (expands to full screen cleanly with single decoder)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(min = 160.dp)
                .background(Color(0xFF06080C)),
        ) {
            CanvasBackdropLayer(project = project)

            Box(
                modifier = Modifier
                    .padding(horizontal = if (isFullScreenPreview) 4.dp else 6.dp, vertical = if (isFullScreenPreview) 4.dp else 6.dp)
                    .aspectRatio(monitorRatio)
                    .clip(previewMaskShape(project.maskShapeId))
                    .background(Color.Black),
            ) {
                    val transformModifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val baseZoom = project.zoomScale.toFloat() * stabZoom * kf.scale * transitionFrame.scale * clipAnimFrame.scale
                            scaleX = baseZoom * (if (project.flipHorizontal) -1f else 1f)
                            scaleY = baseZoom * (if (project.flipVertical) -1f else 1f)
                            rotationZ = project.rotationDeg.toFloat() + kf.rotationDeg + transitionFrame.rotationDeg + clipAnimFrame.rotationDeg
                            alpha = (project.opacity.toFloat() * kf.opacity * transitionFrame.alpha * clipAnimFrame.alpha).coerceIn(0.04f, 1f)
                            translationX = kf.offsetX + shakeShift + (size.width * (transitionFrame.translationXFrac + clipAnimFrame.translationXFrac))
                            translationY = kf.offsetY + (size.height * transitionFrame.translationYFrac)
                        }

                    if (hasRealVideo && playerError == null) {
                        RealVideoPlayerSurface(
                            clips = activeClips,
                            isPlaying = isPlaying && !project.isReversed,
                            playbackSpeed = project.playbackSpeed.toFloat(),
                            speedCurveId = project.speedCurveId,
                            volume = project.audioVolume.toFloat().coerceIn(0f, 1f),
                            muted = project.muteOriginalAudio,
                            seekRequestMs = seekRequestMs,
                            onSeekConsumed = { seekRequestMs = null },
                            onPositionChanged = { globalMs, clipIdx ->
                                if (!project.isReversed) {
                                    playheadMs = globalMs
                                }
                                selectedClipIndex = clipIdx
                            },
                            onError = { err -> playerError = err },
                            onErrorDiagnostic = { report -> playerDiagnostic = report },
                            colorMatrixValues = colorMatrixValues,
                            blurRadiusPx = liveBlurPx,
                            retrySignal = playerRetrySignal,
                            chromaKeyEnabled = project.chromaKeyEnabled,
                            chromaKeyParams = chromaKeyParams,
                            chromaKeyBgUri = project.chromaKeyBgUri,
                            audioDspParams = audioDspParams,
                            voiceEffectId = project.voiceEffectId,
                            fadeInSec = project.audioFadeInSec.toFloat(),
                            fadeOutSec = project.audioFadeOutSec.toFloat(),
                            enableDecoderFallback = decoderFallbackEnabled,
                            modifier = transformModifier,
                        )
                    } else if (playerError != null) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF141821))
                                .padding(12.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = if (isTranscodingCompat) {
                                        "Converting to compatible H.264... ${(compatProgress * 100).toInt()}%"
                                    } else {
                                        playerError.orEmpty()
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isTranscodingCompat) LuminousTeal else ElectricCoral,
                                    textAlign = TextAlign.Center,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!isTranscodingCompat && playerDiagnostic != null) {
                                    Text(
                                        text = playerDiagnostic!!.conciseDetails(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (!isTranscodingCompat) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            color = StudioSurfaceRaised,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(8.dp))
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    playerError = null
                                                    playerDiagnostic = null
                                                    playerRetrySignal++
                                                }
                                                .testTag("playback_retry_button")
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                text = "Retry",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        val failingUri = activeClips.firstOrNull()?.sourceUri ?: project.sourceUri
                                        if (!failingUri.isNullOrBlank() && (playerDiagnostic?.canOfferTranscode != false)) {
                                            Surface(
                                                color = LuminousTeal,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        scope.launch {
                                                            isTranscodingCompat = true
                                                            compatProgress = 0f
                                                            val res = com.example.data.VideoCodecCompatibility.transcodeToCompatibleH264(
                                                                context = context,
                                                                sourceUriString = failingUri,
                                                                onProgress = { p -> compatProgress = p },
                                                            )
                                                            isTranscodingCompat = false
                                                            res.onSuccess { compatFile ->
                                                                val compatUri = android.net.Uri.fromFile(compatFile).toString()
                                                                applyEdit { p ->
                                                                    val updatedClips = p.resolvedClips().map { c ->
                                                                        if (c.sourceUri == failingUri) {
                                                                            c.copy(sourceUri = compatUri)
                                                                        } else c
                                                                    }
                                                                    p.copy(
                                                                        sourceUri = compatUri,
                                                                        clips = updatedClips,
                                                                    )
                                                                }
                                                                playerError = null
                                                                playerDiagnostic = null
                                                                playerRetrySignal++
                                                                onNotice("Converted compatible H.264 copy (original video preserved).")
                                                            }.onFailure { err ->
                                                                onNotice(err.localizedMessage ?: "Compatibility conversion failed.")
                                                            }
                                                        }
                                                    }
                                                    .testTag("playback_convert_h264_button")
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                            ) {
                                                Text(
                                                    text = "Convert to H.264",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = StudioVoid,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        FrameCutPosterImage(
                            project = project,
                            contentDescription = "Project preview",
                            colorFilter = colorFilter,
                            modifier = transformModifier,
                        )
                    }

                    if (activeFilter.tintHex != 0L) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(activeFilter.tintHex))
                        )
                    }

                    VideoEffectOverlay(
                        effectId = project.effectId,
                        intensity = project.effectIntensity.toFloat(),
                        vignette = project.vignette.toFloat(),
                        phase = vfxPhase,
                    )

                    TransitionWipeAndDipOverlay(frame = transitionFrame)
                    if (activeTransitionIdForOverlay != null && activeTransitionIdForOverlay != "cut") {
                        val activeLabel = StudioCatalog.transitionById(activeTransitionIdForOverlay).label
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ElectricCoral.copy(alpha = 0.88f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "${activeLabel.uppercase(Locale.US)} · ${String.format(Locale.US, "%.1fs", activeTransitionDurationMs / 1000f)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    if (freezeBadgeVisible) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(LuminousTeal.copy(alpha = 0.9f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "FREEZE · ${MediaUtils.formatTimecode(playheadMs).take(5)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioVoid,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    InteractiveOverlaysLayer(
                        project = project,
                        playFrac = playFrac,
                        selectedTextId = selectedTextId,
                        selectedStickerId = selectedStickerId,
                        isPlaying = isPlaying,
                        onSelectText = { id ->
                            selectedTextId = id
                            activeTab = EditorTab.TEXT
                            activeSheetCategory = EditorCategory.TEXT
                        },
                        onSelectSticker = { id ->
                            selectedStickerId = id
                            activeTab = EditorTab.STICKERS
                            activeSheetCategory = EditorCategory.TEXT
                        },
                        onMoveText = { id, nx, ny ->
                            applyEdit { p ->
                                p.copy(textOverlays = p.textOverlays.map {
                                    if (it.id == id) it.copy(xFrac = nx, yFrac = ny) else it
                                })
                            }
                        },
                        onMoveSticker = { id, nx, ny ->
                            applyEdit { p ->
                                p.copy(stickerOverlays = p.stickerOverlays.map {
                                    if (it.id == id) it.copy(xFrac = nx, yFrac = ny) else it
                                })
                            }
                        },
                        onMovePip = { nx, ny ->
                            applyEdit { it.copy(overlayX = nx, overlayY = ny) }
                        },
                    )

                    if (project.showGuides) {
                        AspectSafeGuidesOverlay()
                    }

                    if (!activeCaptionLine.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioVoid.copy(alpha = 0.78f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = activeCaptionLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
            }

            if (isFullScreenPreview) {
                Surface(
                    color = StudioVoid.copy(alpha = 0.84f),
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp, start = 20.dp, end = 20.dp)
                        .border(1.dp, StudioDivider, RoundedCornerShape(28.dp)),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        IconButton(
                            onClick = { isPlaying = !isPlaying },
                            modifier = Modifier.testTag("fullscreen_play_pause_button"),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = PrimaryAccent,
                            )
                        }
                        Text(
                            text = "${MediaUtils.formatTimecode(playheadMs).take(5)} / ${MediaUtils.formatTimecode(safeDur.toLong()).take(5)}",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = TextPrimary,
                        )
                        IconButton(
                            onClick = { isFullScreenPreview = false },
                            modifier = Modifier.testTag("fullscreen_exit_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FullscreenExit,
                                contentDescription = "Exit full screen",
                                tint = SecondaryAccent,
                            )
                        }
                    }
                }
            }
        }

        if (!isFullScreenPreview) {
        // Sleek Pinned Transport Strip (Timecode left, Play/Pause center, Undo/Redo/Split right)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .background(StudioVoid)
                .padding(horizontal = 12.dp),
        ) {
            // Left: compact monospaced timecode
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                val curSec = MediaUtils.formatTimecode(playheadMs).take(5)
                val totalSec = MediaUtils.formatTimecode(safeDur.toLong()).take(5)
                Text(
                    text = curSec,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = " / $totalSec",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = TextSecondary,
                )
            }

            // Center: crisp Play / Pause control
            IconButton(
                onClick = { isPlaying = !isPlaying },
                modifier = Modifier.testTag("editor_play_pause_button"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(PrimaryAccent),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Right: minimal Undo / Redo / Split icon trio
            Row(
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                IconButton(
                    onClick = {
                        if (undoStack.isNotEmpty()) {
                            val prev = undoStack.removeAt(undoStack.lastIndex)
                            redoStack.add(project)
                            onUpdateDraft { prev }
                        }
                    },
                    enabled = undoStack.isNotEmpty(),
                    modifier = Modifier.testTag("editor_undo_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo",
                        tint = if (undoStack.isNotEmpty()) TextPrimary else TextSecondary.copy(alpha = 0.3f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = {
                        if (redoStack.isNotEmpty()) {
                            val next = redoStack.removeAt(redoStack.lastIndex)
                            undoStack.add(project)
                            onUpdateDraft { next }
                        }
                    },
                    enabled = redoStack.isNotEmpty(),
                    modifier = Modifier.testTag("editor_redo_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Redo",
                        tint = if (redoStack.isNotEmpty()) TextPrimary else TextSecondary.copy(alpha = 0.3f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = {
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        performSplit()
                    },
                    modifier = Modifier.testTag("timeline_split_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCut,
                        contentDescription = "Split clip at playhead",
                        tint = SecondaryAccent,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }

        // Dedicated Video Filter Selection Bar (Cinematic / Vintage / Vibrant presets)
        TimelineFilterBar(
            project = project,
            previewFrame = filmstrip.firstOrNull(),
            onSelectFilter = { preset ->
                applyEdit {
                    it.copy(
                        filterId = preset.id,
                        brightness = 0.0,
                        contrast = 1.0,
                        saturation = 1.0,
                    )
                }
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            },
            onOpenAdjust = {
                activeTab = EditorTab.ADJUST
                activeSheetCategory = EditorCategory.LOOKS
            },
        )

        // Independently scrollable CapCut-style Multi-Track Timeline Dock
        // Keeps Header, Video Preview, Transport Strip, and Bottom Toolbar always visible!
        StudioTimelineDock(
            project = project,
            playheadMs = playheadMs,
            clips = activeClips,
            selectedClipIndex = selectedClipIndex,
            selectedBoundaryIndex = safeBoundaryIdx,
            filmstrip = filmstrip,
            realWaveform = realWaveform,
            onScrub = { targetMs ->
                playheadMs = targetMs
                if (hasRealVideo) seekRequestMs = targetMs
            },
            onSelectBoundary = { bIdx ->
                selectedBoundaryIndex = bIdx
                activeTab = EditorTab.TRANSITIONS
                activeSheetCategory = EditorCategory.LOOKS
                val cuts = TransitionEngine.boundaryPositionsMs(activeClips)
                cuts.getOrNull(bIdx)?.let { cutMs ->
                    playheadMs = cutMs
                    if (hasRealVideo) seekRequestMs = cutMs
                }
                transitionPreviewToken++
            },
            onAddClip = {
                mediaAddClipPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                )
            },
            onOpenTrackCategory = { catName ->
                val cat = when (catName) {
                    "TEXT" -> EditorCategory.TEXT
                    "AUDIO" -> EditorCategory.AUDIO
                    "LOOKS" -> EditorCategory.LOOKS
                    else -> EditorCategory.EDIT
                }
                if (activeTab.category != cat) {
                    activeTab = EditorTab.entries.first { it.category == cat }
                }
                activeSheetCategory = cat
            },
        )

        // Five-Category Bottom Studio Toolbar (pinned)
        HorizontalDivider(color = StudioDivider, thickness = 1.dp)
        Surface(
            color = StudioSurface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                EditorCategory.entries.forEach { category ->
                    val selected = activeSheetCategory == category
                    val tint = if (selected) PrimaryAccent else TextSecondary
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) PrimaryAccent.copy(alpha = 0.16f) else Color.Transparent
                            )
                            .clickable {
                                if (activeSheetCategory == category) {
                                    activeSheetCategory = null
                                } else {
                                    if (category != EditorCategory.MORE && activeTab.category != category) {
                                        activeTab = EditorTab.entries.first { it.category == category }
                                    }
                                    activeSheetCategory = category
                                }
                            }
                            .padding(vertical = 8.dp)
                            .testTag("editor_category_${category.name.lowercase()}"),
                    ) {
                        Icon(
                            imageVector = category.icon,
                            contentDescription = category.label,
                            tint = tint,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = tint,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        }
    }

    // Expandable Bottom Sheet for Selected Toolbar Category
    val openCategory = activeSheetCategory
    if (openCategory != null) {
        ModalBottomSheet(
            onDismissRequest = { activeSheetCategory = null },
            sheetState = sheetState,
            containerColor = StudioSurface,
            contentColor = TextPrimary,
            dragHandle = { BottomSheetDefaults.DragHandle(color = StudioDivider) },
            modifier = Modifier.testTag("editor_tool_sheet"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = openCategory.label,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    IconButton(
                        onClick = { activeSheetCategory = null },
                        modifier = Modifier.testTag("editor_sheet_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close panel",
                            tint = TextSecondary,
                        )
                    }
                }

                if (openCategory == EditorCategory.MORE) {
                    if (showPipInMore) {
                        TextButton(
                            onClick = { showPipInMore = false },
                            modifier = Modifier.testTag("more_pip_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to More",
                                tint = SecondaryAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Back to More", color = SecondaryAccent)
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            OverlayPipToolPanel(
                                project = project,
                                onUpdate = applyEdit,
                                onNotice = onNotice,
                            )
                        }
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 410.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                EditorMoreActionCard(
                                    icon = Icons.Rounded.PictureInPictureAlt,
                                    title = "PIP / Overlay",
                                    subtitle = "Layer video or photo",
                                    accent = SecondaryAccent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("more_pip_button"),
                                    onClick = { showPipInMore = true },
                                )
                                EditorMoreActionCard(
                                    icon = Icons.Rounded.LayersClear,
                                    title = "BG Remover",
                                    subtitle = "Cutout background",
                                    accent = PrimaryAccent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("more_bg_remover_button"),
                                    onClick = {
                                        activeSheetCategory = null
                                        onOpenBgRemover(project)
                                    },
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                EditorMoreActionCard(
                                    icon = Icons.Rounded.ShapeLine,
                                    title = "Mask & Cutout",
                                    subtitle = "Shape mask & opacity",
                                    accent = AmberGold,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("more_mask_button"),
                                    onClick = {
                                        activeTab = EditorTab.CUTOUT
                                        activeSheetCategory = EditorCategory.EDIT
                                    },
                                )
                                EditorMoreActionCard(
                                    icon = Icons.Rounded.CameraAlt,
                                    title = "Capture Frame",
                                    subtitle = "Save PNG snapshot",
                                    accent = LuminousTeal,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("more_capture_button"),
                                    onClick = {
                                        activeSheetCategory = null
                                        performCaptureFrame()
                                    },
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                EditorMoreActionCard(
                                    icon = Icons.Rounded.Animation,
                                    title = "Stabilizer",
                                    subtitle = if (project.stabilizerEnabled) "Active" else "Smooth shake",
                                    accent = SecondaryAccent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("more_stabilizer_button"),
                                    onClick = {
                                        activeTab = EditorTab.MOTION
                                        activeSheetCategory = EditorCategory.EDIT
                                    },
                                )
                                EditorMoreActionCard(
                                    icon = Icons.Rounded.Fullscreen,
                                    title = "Full Screen",
                                    subtitle = "Unobstructed preview",
                                    accent = PrimaryAccent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("more_fullscreen_button"),
                                    onClick = {
                                        activeSheetCategory = null
                                        isFullScreenPreview = true
                                    },
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                EditorMoreActionCard(
                                    icon = Icons.Rounded.IosShare,
                                    title = "Export MP4",
                                    subtitle = "${project.resolution} · ${project.fps}fps",
                                    accent = PrimaryAccent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("more_export_button"),
                                    onClick = {
                                        activeSheetCategory = null
                                        showExportDialog = true
                                    },
                                )
                                EditorMoreActionCard(
                                    icon = Icons.Rounded.Save,
                                    title = "Save Studio",
                                    subtitle = if (isSyncing) "Saving..." else "Sync draft changes",
                                    accent = SecondaryAccent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("more_save_button"),
                                    onClick = {
                                        onSaveCloud(ProjectStatus.SYNCED)
                                        activeSheetCategory = null
                                    },
                                )
                            }
                            EditorMoreActionCard(
                                icon = Icons.Rounded.Share,
                                title = "Publish",
                                subtitle = "Social captions & direct share",
                                accent = AmberGold,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("more_publish_button"),
                                onClick = {
                                    activeSheetCategory = null
                                    showPublishSheet = true
                                    onGenerateCaption(selectedPlatform)
                                },
                            )
                            // Canvas ratio quick chips
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Canvas Ratio",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextSecondary,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                ) {
                                    listOf("9:16", "16:9", "1:1", "4:5", "21:9").forEach { ratio ->
                                        val selected = project.aspectRatio == ratio
                                        FilterChip(
                                            selected = selected,
                                            onClick = { applyEdit { it.copy(aspectRatio = ratio) } },
                                            label = {
                                                Text(
                                                    text = ratio,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = StudioSurfaceRaised,
                                                labelColor = TextSecondary,
                                                selectedContainerColor = PrimaryAccent.copy(alpha = 0.22f),
                                                selectedLabelColor = PrimaryAccent,
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = selected,
                                                borderColor = StudioDivider,
                                                selectedBorderColor = PrimaryAccent,
                                            ),
                                            modifier = Modifier.testTag("aspect_ratio_chip_${ratio.replace(":", "_")}"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val subTools = EditorTab.entries.filter { it.category == openCategory }
                    if (subTools.size > 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            subTools.forEach { tab ->
                                val selected = tab == activeTab
                                FilterChip(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = StudioSurfaceRaised,
                                        labelColor = TextSecondary,
                                        iconColor = TextSecondary,
                                        selectedContainerColor = PrimaryAccent.copy(alpha = 0.22f),
                                        selectedLabelColor = PrimaryAccent,
                                        selectedLeadingIconColor = PrimaryAccent,
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = StudioDivider,
                                        selectedBorderColor = PrimaryAccent,
                                    ),
                                    modifier = Modifier.testTag("editor_subtool_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        when (activeTab) {
                            EditorTab.MEDIA -> MediaToolPanel(
                                project = project,
                                playheadMs = playheadMs,
                                onAddClip = {
                                    mediaAddClipPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                onUpdate = applyEdit,
                                onSplit = performSplit,
                                onDuplicate = {
                                    if (hasRealVideo) {
                                        val list = activeClips.toMutableList()
                                        val idx = selectedClipIndex.coerceIn(0, list.lastIndex)
                                        val copy = list[idx].copy(id = "clip_${System.currentTimeMillis()}_dup")
                                        list.add(idx + 1, copy)
                                        applyEdit { p -> p.copy(clips = list, clipCount = list.size.toLong()) }
                                        onNotice("Duplicated clip #${idx + 1}.")
                                    } else {
                                        applyEdit { p -> p.copy(clipCount = (p.clipCount + 1L).coerceAtMost(20L)) }
                                        onNotice("Duplicated clip segment.")
                                    }
                                },
                                onDeleteClip = {
                                    if (hasRealVideo) {
                                        if (activeClips.size <= 1) {
                                            onNotice("Cannot delete the only clip in the project.")
                                        } else {
                                            val list = activeClips.toMutableList()
                                            val idx = selectedClipIndex.coerceIn(0, list.lastIndex)
                                            list.removeAt(idx)
                                            selectedClipIndex = (idx - 1).coerceAtLeast(0)
                                            applyEdit { p -> p.copy(clips = list, clipCount = list.size.toLong()) }
                                            onNotice("Deleted clip #${idx + 1}.")
                                        }
                                    } else {
                                        applyEdit { p -> p.copy(clipCount = (p.clipCount - 1L).coerceAtLeast(1L)) }
                                        onNotice("Removed clip segment.")
                                    }
                                },
                                onFreezeFrame = {
                                    isPlaying = false
                                    freezeBadgeVisible = true
                                    if (hasRealVideo) seekRequestMs = playheadMs
                                    applyEdit { p -> p.copy(freezeFrameCount = p.freezeFrameCount + 1L) }
                                    onNotice("Frozen at ${MediaUtils.formatTimecode(playheadMs)}.")
                                },
                                onResetTrim = {
                                    if (hasRealVideo) {
                                        val reset = activeClips.map { c -> c.copy(inMs = 0L, outMs = c.sourceDurationMs) }
                                        applyEdit {
                                            it.copy(
                                                trimStartMs = 0L,
                                                trimEndMs = reset.sumOf { c -> c.sourceDurationMs },
                                                clips = reset,
                                            )
                                        }
                                        playheadMs = 0L
                                        seekRequestMs = 0L
                                        onNotice("Reset clip trim bounds to full length.")
                                    } else {
                                        applyEdit { it.copy(trimStartMs = 0L, trimEndMs = it.durationMs) }
                                        playheadMs = 0L
                                    }
                                },
                                onReplaceClip = {
                                    mediaReplaceClipPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                onSwitchLeft = { performSwitchClip(-1) },
                                onSwitchRight = { performSwitchClip(1) },
                                onCaptureFrame = performCaptureFrame,
                                onNotice = onNotice,
                            )

                            EditorTab.MOTION -> MotionEaseToolPanel(
                                project = project,
                                onUpdate = applyEdit,
                                onReplayAnimation = { animPreviewToken++ },
                                onNotice = onNotice,
                            )

                            EditorTab.KEYFRAMES -> KeyframeToolPanel(
                                project = project,
                                playFrac = playFrac,
                                onJumpToFrac = { frac ->
                                    val targetMs = (frac * safeDur).toLong().coerceIn(0L, safeDur.toLong())
                                    playheadMs = targetMs
                                    if (hasRealVideo) seekRequestMs = targetMs
                                },
                                onUpdate = applyEdit,
                            )

                            EditorTab.CUTOUT -> MaskCutoutToolPanel(
                                project = project,
                                onUpdate = applyEdit,
                                onOpenBgRemover = {
                                    activeSheetCategory = null
                                    onOpenBgRemover(project)
                                },
                                onOpenChromaKey = {
                                    activeTab = EditorTab.EFFECTS
                                    activeSheetCategory = EditorCategory.LOOKS
                                },
                            )

                            EditorTab.AUDIO -> AudioToolPanel(
                                project = project,
                                onUpdate = applyEdit,
                                onNotice = onNotice,
                            )

                            EditorTab.SFX -> SfxToolPanel(
                                project = project,
                                onUpdate = applyEdit,
                                onPlaySfx = { uri, _ ->
                                    sfxPreviewUri = uri
                                    sfxPlayToken++
                                },
                                onNotice = onNotice,
                            )

                            EditorTab.ENHANCE -> VoiceEnhancerPanel(
                                project = project,
                                onUpdate = applyEdit,
                                onNotice = onNotice,
                            )

                            EditorTab.TEXT -> TextToolPanel(
                                project = project,
                                selectedTextId = selectedTextId,
                                onSelectText = { selectedTextId = it },
                                onUpdate = applyEdit,
                            )

                            EditorTab.EFFECTS -> EffectsToolPanel(
                                project = project,
                                onUpdate = applyEdit,
                                onNotice = onNotice,
                            )

                            EditorTab.FILTERS -> FiltersToolPanel(
                                project = project,
                                onUpdate = applyEdit,
                            )

                            EditorTab.TRANSITIONS -> TransitionLibraryPanel(
                                activeTransitionId = selectedBoundaryTransitionId,
                                activeDurationMs = selectedBoundaryDurationMs,
                                clipCount = if (hasRealVideo) activeClips.size else project.clipCount.toInt(),
                                selectedBoundaryIndex = safeBoundaryIdx,
                                onSelectTransition = { id ->
                                    val defaultDur = StudioCatalog.transitionById(id).defaultDurationMs
                                        .let { if (it > 0L) it else selectedBoundaryDurationMs }
                                    if (activeClips.size >= 2) {
                                        val list = activeClips.toMutableList()
                                        val bIdx = safeBoundaryIdx
                                        list[bIdx] = list[bIdx].copy(
                                            transitionAfterId = id,
                                            transitionDurationMs = defaultDur.coerceIn(200L, 1500L),
                                        )
                                        applyEdit { it.copy(clips = list, transitionId = id) }
                                    } else {
                                        defaultTransitionDurationMs = defaultDur.coerceIn(200L, 1500L)
                                        applyEdit { it.copy(transitionId = id) }
                                    }
                                    transitionPreviewToken++
                                },
                                onDurationChange = { durMs ->
                                    val clamped = durMs.coerceIn(200L, 1500L)
                                    if (activeClips.size >= 2) {
                                        val list = activeClips.toMutableList()
                                        val bIdx = safeBoundaryIdx
                                        list[bIdx] = list[bIdx].copy(transitionDurationMs = clamped)
                                        applyEdit { it.copy(clips = list) }
                                    } else {
                                        defaultTransitionDurationMs = clamped
                                    }
                                    transitionPreviewToken++
                                },
                                onApplyToAll = {
                                    if (activeClips.size >= 2) {
                                        val updated = activeClips.map { c ->
                                            c.copy(
                                                transitionAfterId = selectedBoundaryTransitionId,
                                                transitionDurationMs = selectedBoundaryDurationMs,
                                            )
                                        }
                                        applyEdit { it.copy(clips = updated, transitionId = selectedBoundaryTransitionId) }
                                        onNotice("Applied ${StudioCatalog.transitionById(selectedBoundaryTransitionId).label} to all ${activeClips.size - 1} cuts.")
                                        transitionPreviewToken++
                                    }
                                },
                                onPreview = {
                                    transitionPreviewToken++
                                },
                            )

                            EditorTab.SPEED -> SpeedCurveToolPanel(
                                project = project,
                                playFrac = playFrac,
                                onUpdate = applyEdit,
                                onFreezeFrame = {
                                    isPlaying = false
                                    freezeBadgeVisible = true
                                    if (hasRealVideo) seekRequestMs = playheadMs
                                    applyEdit { p -> p.copy(freezeFrameCount = p.freezeFrameCount + 1L) }
                                    onNotice("Frozen frame held at ${MediaUtils.formatTimecode(playheadMs)}.")
                                },
                            )

                            EditorTab.ADJUST -> AdjustProToolPanel(
                                project = project,
                                onUpdate = applyEdit,
                            )

                            EditorTab.CROP -> CropToolPanel(
                                project = project,
                                onUpdate = applyEdit,
                            )

                            EditorTab.STICKERS -> StickersToolPanel(
                                project = project,
                                selectedStickerId = selectedStickerId,
                                onSelectSticker = { selectedStickerId = it },
                                onUpdate = applyEdit,
                            )

                            EditorTab.CAPTIONS -> TranscribeToolPanel(
                                project = project,
                                voiceNotes = voiceNotes,
                                transcriptState = transcriptState,
                                onVoiceNotesChange = { voiceNotes = it },
                                onCaptionTextChange = { text ->
                                    applyEdit { it.copy(transcriptText = text) }
                                },
                                onStartDictation = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        try {
                                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                putExtra(
                                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                                )
                                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak voiceover for auto-captions")
                                            }
                                            speechLauncher.launch(intent)
                                        } catch (_: Exception) {
                                            onNotice("Speech dictation is not available on this device.")
                                        }
                                    } else {
                                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                onRunAiTranscribe = {
                                    scope.launch {
                                        val frame = MediaUtils.loadFrameOrPoster(context, project, playheadMs, maxDimension = 768)
                                        onRunTranscribe(voiceNotes, frame)
                                    }
                                },
                            )

                            EditorTab.VOLUME -> VolumeToolPanel(
                                project = project,
                                onUpdate = applyEdit,
                                onNotice = onNotice,
                            )

                            EditorTab.PIP -> OverlayPipToolPanel(
                                project = project,
                                onUpdate = applyEdit,
                                onNotice = onNotice,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPublishSheet) {
        PublishDialog(
            project = project,
            platform = selectedPlatform,
            captionState = captionState,
            onPlatformChange = { p ->
                selectedPlatform = p
                onGenerateCaption(p)
            },
            onDismiss = { showPublishSheet = false },
            onPublish = { finalTitle, finalCaption, tags ->
                showPublishSheet = false
                onRecordPublished(selectedPlatform, finalTitle)
                MediaUtils.launchPlatformShare(
                    context = context,
                    platform = selectedPlatform,
                    title = finalTitle,
                    caption = finalCaption,
                    hashtags = tags,
                    sourceUri = project.exportedVideoUri ?: project.sourceUri,
                )
            },
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { if (!isExporting) showExportDialog = false },
            containerColor = StudioSurfaceRaised,
            title = {
                Text(
                    text = "Export Studio Video",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ExportToolPanel(
                        project = project,
                        isExporting = isExporting,
                        exportProgress = exportProgress,
                        onUpdate = applyEdit,
                        onStartExport = {
                            if (isExporting) return@ExportToolPanel
                            if (!hasRealVideo) {
                                onNotice("Import a real video from your phone gallery to render an MP4.")
                                return@ExportToolPanel
                            }
                            exportJob = scope.launch {
                                isExporting = true
                                exportProgress = 0.02f
                                val result = VideoExportEngine.exportProjectToMp4(
                                    context = context,
                                    project = project,
                                    onProgress = { pct -> exportProgress = pct },
                                )
                                isExporting = false
                                result.onSuccess { outcome ->
                                    onUpdateDraft {
                                        it.copy(
                                            status = ProjectStatus.EXPORTED.name,
                                            exportedVideoUri = outcome.shareUri.toString(),
                                            exportedVideoPath = outcome.internalFile.absolutePath,
                                        )
                                    }
                                    onSaveCloud(ProjectStatus.EXPORTED)
                                    onNotice(
                                        "Saved ${outcome.displayName} (${VideoExportEngine.formatFileSize(outcome.sizeBytes)}) to Movies/FrameCut."
                                    )
                                }.onFailure { err ->
                                    exportProgress = 0f
                                    if (err !is kotlinx.coroutines.CancellationException) {
                                        onNotice(err.localizedMessage ?: "Export failed. Try 1080p or check free storage.")
                                    }
                                }
                                exportJob = null
                            }
                        },
                        onCancelExport = {
                            exportJob?.cancel()
                            exportJob = null
                            isExporting = false
                            exportProgress = 0f
                            onNotice("Export cancelled.")
                        },
                        onOpenPublish = { platform ->
                            selectedPlatform = platform
                            showExportDialog = false
                            showPublishSheet = true
                            onGenerateCaption(platform)
                        },
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                if (!isExporting) {
                    TextButton(onClick = { showExportDialog = false }) {
                        Text("Close", color = TextSecondary)
                    }
                }
            },
        )
    }
}

@Composable
fun EmptyEditorState(onCreateDefaultProject: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(StudioVoid)
            .padding(24.dp),
    ) {
        Surface(
            color = StudioSurface,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.large),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = LuminousTeal,
                    modifier = Modifier.size(44.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text("Open or create a cut", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Select a project from Studio or spin up a fresh 4K timeline right away.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(18.dp))
                Surface(
                    color = ElectricCoral,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onCreateDefaultProject)
                        .testTag("empty_editor_create_button"),
                ) {
                    Text(
                        text = "Create New Timeline",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorMoreActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = StudioSurfaceRaised,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .border(1.dp, StudioDivider, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
