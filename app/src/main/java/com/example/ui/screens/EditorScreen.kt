package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.platform.LocalContext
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
    AUDIO("Music", Icons.Rounded.AudioFile, EditorCategory.AUDIO),
    VOLUME("Volume & EQ", Icons.Rounded.VolumeUp, EditorCategory.AUDIO),
    TEXT("Text", Icons.Rounded.TextFields, EditorCategory.TEXT),
    FILTERS("Filters", Icons.Rounded.FilterVintage, EditorCategory.LOOKS),
    ADJUST("Adjust", Icons.Rounded.Tune, EditorCategory.LOOKS),
    EFFECTS("Effects", Icons.Rounded.AutoAwesome, EditorCategory.LOOKS),
    TRANSITIONS("Transitions", Icons.Rounded.SwapHoriz, EditorCategory.LOOKS),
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
) {
    if (project == null) {
        EmptyEditorState(onCreateDefaultProject = onCreateDefaultProject)
        return
    }

    val context = LocalContext.current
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

    val shakeShift = if (project.effectId == "shake" && isPlaying) {
        sin(vfxPhase * 24f) * 7f * project.effectIntensity.toFloat()
    } else 0f
    val liveBlurPx = when {
        transitionFrame.blurPx > 0.5f -> transitionFrame.blurPx
        project.effectId == "soft_blur" -> (8f * project.effectIntensity.toFloat()).coerceAtLeast(1f)
        else -> 0f
    }

    val activeCaptionLine = remember(project.transcriptText, playheadMs, project.durationMs) {
        val lines = project.transcriptText
            ?.lines()
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        if (lines.isEmpty()) null
        else {
            val fraction = (playheadMs - project.trimStartMs).toFloat() /
                project.trimmedDurationMs().coerceAtLeast(1000L).toFloat()
            val idx = (fraction * lines.size).toInt().coerceIn(0, lines.lastIndex)
            lines[idx].replace(Regex("^\\d{2}:\\d{2}\\s*"), "")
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioVoid),
    ) {
        // Editor Header with Undo / Redo + Save
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${project.aspectRatio} · ${project.fps}fps · ${activeFilter.label}${if (project.chromaKeyEnabled) " · Chroma Key" else ""}${if (project.effectId != "none") " · ${EditorCatalog.effectById(project.effectId).label}" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (project.chromaKeyEnabled) Color(0xFF00E676) else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                        tint = if (undoStack.isNotEmpty()) TextPrimary else TextSecondary.copy(alpha = 0.35f),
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
                        tint = if (redoStack.isNotEmpty()) TextPrimary else TextSecondary.copy(alpha = 0.35f),
                    )
                }
                ResolutionBadge(
                    resolution = project.resolution,
                    upscaleEnabled = project.upscaleEnabled,
                )
                IconButton(
                    onClick = { onSaveCloud(ProjectStatus.SYNCED) },
                    enabled = !isSyncing,
                    modifier = Modifier.testTag("editor_cloud_save_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = stringResource(R.string.cd_cloud_sync),
                        tint = SecondaryAccent,
                    )
                }
                Button(
                    onClick = { showExportDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryAccent, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .testTag("editor_header_export_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.IosShare,
                        contentDescription = "Export Video",
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Export",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Workspace (Large Central Preview + Playback Controls + Multi-Track Timeline)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Live Monitor Canvas
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 180.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(Color(0xFF06080C))
                    .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.large),
            ) {
                CanvasBackdropLayer(project = project)

                Box(
                    modifier = Modifier
                        .padding(8.dp)
                        .aspectRatio(monitorRatio)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black),
                ) {
                    val transformModifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val baseZoom = project.zoomScale.toFloat() * kf.scale * transitionFrame.scale
                            scaleX = baseZoom * (if (project.flipHorizontal) -1f else 1f)
                            scaleY = baseZoom * (if (project.flipVertical) -1f else 1f)
                            rotationZ = project.rotationDeg.toFloat() + kf.rotationDeg + transitionFrame.rotationDeg
                            alpha = (project.opacity.toFloat() * kf.opacity * transitionFrame.alpha).coerceIn(0.04f, 1f)
                            translationX = kf.offsetX + shakeShift + (size.width * transitionFrame.translationXFrac)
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
                            activeTab = EditorTab.TEXT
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

                // Aspect ratio quick chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                ) {
                    listOf("9:16", "16:9", "1:1").forEach { ratio ->
                        val selected = project.aspectRatio == ratio
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (selected) ElectricCoral else StudioVoid.copy(alpha = 0.72f)
                                )
                                .clickable { applyEdit { it.copy(aspectRatio = ratio) } }
                                .padding(horizontal = 7.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = ratio,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }

            // Transport Bar & Timecode
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = ElectricCoral,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { isPlaying = !isPlaying }
                            .testTag("editor_play_pause_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = TextPrimary,
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "${MediaUtils.formatTimecode(playheadMs)}${if (project.isReversed) " ◀" else ""}",
                            style = MaterialTheme.typography.titleSmall,
                            color = LuminousTeal,
                        )
                        Text(
                            text = "Cut ${MediaUtils.formatTimecode(project.trimmedDurationMs())} · ${project.clipCount} clips · ${project.keyframes.size} ◆",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = LuminousTeal.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.dp, LuminousTeal.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenBgRemover(project) }
                            .testTag("editor_bg_remove_button")
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.LayersClear,
                                contentDescription = "Remove background",
                                tint = LuminousTeal,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("BG Cut", style = MaterialTheme.typography.labelSmall, color = LuminousTeal)
                        }
                    }
                    Surface(
                        color = StudioSurfaceRaised,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(8.dp))
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                activeTab = EditorTab.TRANSITIONS
                                activeSheetCategory = EditorCategory.LOOKS
                                transitionPreviewToken++
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = "Open transition library",
                                tint = AmberGold,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = StudioCatalog.transitionById(selectedBoundaryTransitionId).label,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }


            // Multi-Track Timeline
            InteractiveTimeline(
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
                onSplit = performSplit,
                onSetIn = {
                    if (hasRealVideo) {
                        val list = activeClips.toMutableList()
                        val idx = selectedClipIndex.coerceIn(0, list.lastIndex)
                        var offset = 0L
                        for (i in 0 until idx) offset += list[i].trimmedDurationMs()
                        val c = list[idx]
                        val localPlay = (playheadMs - offset).coerceIn(0L, c.trimmedDurationMs())
                        val maxIn = (c.outMs - 300L).coerceAtLeast(0L)
                        val updated = c.copy(inMs = (c.inMs + localPlay).coerceIn(0L, maxIn))
                        list[idx] = updated
                        val newTotal = list.sumOf { it.trimmedDurationMs() }
                        applyEdit {
                            it.copy(
                                clips = list,
                                trimStartMs = if (list.size == 1) updated.inMs else 0L,
                                trimEndMs = if (list.size == 1) updated.outMs else newTotal,
                            )
                        }
                        playheadMs = offset
                        seekRequestMs = offset
                        onNotice("Set In on clip #${idx + 1} (${MediaUtils.formatTimecode(updated.trimmedDurationMs())}).")
                    } else {
                        val upper = (project.trimEndMs - 1000L).coerceAtLeast(0L)
                        val newStart = playheadMs.coerceIn(0L, upper)
                        applyEdit { it.copy(trimStartMs = newStart) }
                        if (playheadMs < newStart) playheadMs = newStart
                    }
                },
                onSetOut = {
                    if (hasRealVideo) {
                        val list = activeClips.toMutableList()
                        val idx = selectedClipIndex.coerceIn(0, list.lastIndex)
                        var offset = 0L
                        for (i in 0 until idx) offset += list[i].trimmedDurationMs()
                        val c = list[idx]
                        val localPlay = (playheadMs - offset).coerceIn(0L, c.trimmedDurationMs())
                        val minOut = (c.inMs + 300L).coerceAtMost(c.sourceDurationMs)
                        val updated = c.copy(outMs = (c.inMs + localPlay).coerceIn(minOut, c.sourceDurationMs))
                        list[idx] = updated
                        val newTotal = list.sumOf { it.trimmedDurationMs() }
                        applyEdit {
                            it.copy(
                                clips = list,
                                trimStartMs = if (list.size == 1) updated.inMs else 0L,
                                trimEndMs = if (list.size == 1) updated.outMs else newTotal,
                            )
                        }
                        if (playheadMs > newTotal) {
                            playheadMs = newTotal
                            seekRequestMs = newTotal
                        }
                        onNotice("Set Out on clip #${idx + 1} (${MediaUtils.formatTimecode(updated.trimmedDurationMs())}).")
                    } else {
                        val maxDur = project.durationMs.coerceAtLeast(0L)
                        val lower = (project.trimStartMs + 1000L).coerceAtMost(maxDur)
                        val newEnd = playheadMs.coerceIn(lower, maxDur)
                        applyEdit { it.copy(trimEndMs = newEnd) }
                        if (playheadMs > newEnd) playheadMs = newEnd
                    }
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
            )

            Spacer(modifier = Modifier.height(4.dp))
        }

        // Five-Category Bottom Studio Toolbar
        Surface(
            color = StudioSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, StudioDivider),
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        EditorMoreActionCard(
                            icon = Icons.Rounded.LayersClear,
                            title = "BG Remover",
                            subtitle = "Chroma key cutout",
                            accent = SecondaryAccent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("more_bg_remover_button"),
                            onClick = {
                                activeSheetCategory = null
                                onOpenBgRemover(project)
                            },
                        )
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
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        EditorMoreActionCard(
                            icon = Icons.Rounded.Share,
                            title = "Publish",
                            subtitle = "Social captions & share",
                            accent = AmberGold,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("more_publish_button"),
                            onClick = {
                                activeSheetCategory = null
                                showPublishSheet = true
                                onGenerateCaption(selectedPlatform)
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
                                onNotice = onNotice,
                            )

                            EditorTab.AUDIO -> AudioToolPanel(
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

                            EditorTab.VOLUME -> VolumeToolPanel(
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
private fun InteractiveTimeline(
    project: VideoProject,
    playheadMs: Long,
    clips: List<TimelineClip>,
    selectedClipIndex: Int,
    selectedBoundaryIndex: Int,
    filmstrip: List<android.graphics.Bitmap>,
    realWaveform: List<Float>,
    onScrub: (Long) -> Unit,
    onSelectBoundary: (Int) -> Unit,
    onSplit: () -> Unit,
    onSetIn: () -> Unit,
    onSetOut: () -> Unit,
    onResetTrim: () -> Unit,
) {
    val hasReal = clips.isNotEmpty()
    val durationMs = if (hasReal) clips.sumOf { it.trimmedDurationMs() }.coerceAtLeast(1000L) else project.durationMs
    val trimStartMs = project.trimStartMs
    val trimEndMs = project.trimEndMs
    val clipCount = if (hasReal) clips.size else project.clipCount.toInt()
    val hasTranscript = !project.transcriptText.isNullOrBlank()
    val hasLayers = project.textOverlays.isNotEmpty() || project.stickerOverlays.isNotEmpty() || !project.overlayUri.isNullOrBlank()
    val hasEffect = project.effectId != "none"

    val safeDur = durationMs.coerceAtLeast(1000L).toFloat()
    val startFrac = if (hasReal) 0f else (trimStartMs / safeDur).coerceIn(0f, 0.92f)
    val endFrac = if (hasReal) 1f else (trimEndMs / safeDur).coerceIn(startFrac + 0.05f, 1f)
    val playFrac = (playheadMs / safeDur).coerceIn(0f, 1f)
    val imageStrip = remember(filmstrip) { filmstrip.map { it.asImageBitmap() } }
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    val timelineScrollState = rememberScrollState()

    LaunchedEffect(playheadMs, zoomScale) {
        if (zoomScale > 1f && timelineScrollState.maxValue > 0) {
            val frac = (playheadMs / safeDur).coerceIn(0f, 1f)
            val targetScroll = (frac * timelineScrollState.maxValue).toInt()
            timelineScrollState.scrollTo(targetScroll)
        }
    }

    Surface(
        color = StudioSurface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioDivider, MaterialTheme.shapes.medium),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "TIMELINE · $clipCount ${if (clipCount == 1) "CLIP" else "CLIPS"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasReal) SecondaryAccent else TextSecondary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    // Timeline zoom buttons: 1x, 2x, 4x
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        listOf(1.0f to "1x", 2.0f to "2x", 4.0f to "4x").forEach { (scale, label) ->
                            val selected = zoomScale == scale
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (selected) PrimaryAccent else StudioSurfaceRaised)
                                    .clickable { zoomScale = scale }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("timeline_zoom_$label"),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
                Text(
                    text = if (hasReal) MediaUtils.formatTimecode(durationMs)
                    else "${MediaUtils.formatTimecode(trimStartMs)} – ${MediaUtils.formatTimecode(trimEndMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberGold,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val trackWidth = maxWidth * zoomScale
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .horizontalScroll(timelineScrollState),
                ) {
                    Box(
                        modifier = Modifier
                            .width(trackWidth)
                            .height(104.dp)
                            .pointerInput(clips, durationMs, zoomScale) {
                                detectTapGestures { offset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    if (clips.size >= 2) {
                                        val cuts = TransitionEngine.boundaryPositionsMs(clips)
                                        val hitIdx = cuts.indices.firstOrNull { i ->
                                            val cx = (cuts[i] / safeDur) * w
                                            kotlin.math.abs(offset.x - cx) <= 26f
                                        }
                                        if (hitIdx != null) {
                                            onSelectBoundary(hitIdx)
                                            return@detectTapGestures
                                        }
                                    }
                                    val frac = (offset.x / w).coerceIn(0f, 1f)
                                    onScrub((frac * safeDur).toLong())
                                }
                            }
                            .pointerInput(durationMs, zoomScale) {
                                detectHorizontalDragGestures { change, _ ->
                                    val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    val targetMs = (frac * safeDur).toLong()
                                    onScrub(targetMs)
                                }
                            },
                    ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val videoY = 6f
                    val videoH = size.height * 0.34f
                    val layerY = videoY + videoH + 5f
                    val layerH = size.height * 0.13f
                    val fxY = layerY + layerH + 4f
                    val fxH = size.height * 0.09f
                    val audioY = fxY + fxH + 5f
                    val audioH = size.height * 0.18f
                    val capY = audioY + audioH + 4f
                    val capH = size.height * 0.09f

                    // Draw real filmstrip thumbnails across the video track background
                    if (imageStrip.isNotEmpty()) {
                        val tileW = w / imageStrip.size.toFloat()
                        imageStrip.forEachIndexed { idx, img ->
                            drawImage(
                                image = img,
                                dstOffset = androidx.compose.ui.unit.IntOffset((idx * tileW).toInt(), videoY.toInt()),
                                dstSize = androidx.compose.ui.unit.IntSize(tileW.toInt() + 1, videoH.toInt()),
                            )
                        }
                    }

                    // Video clip segments (proportional to real TimelineClip lengths when real video is loaded)
                    if (hasReal) {
                        var cursorX = 0f
                        clips.forEachIndexed { i, clip ->
                            val segW = ((clip.trimmedDurationMs() / safeDur) * w).coerceAtLeast(10f)
                            val isSelected = i == selectedClipIndex
                            drawRoundRect(
                                color = if (imageStrip.isEmpty()) Color(0xFF1F2B3E) else Color.Black.copy(alpha = 0.22f),
                                topLeft = Offset(cursorX + 1.5f, videoY),
                                size = Size((segW - 3f).coerceAtLeast(4f), videoH),
                                cornerRadius = CornerRadius(6f, 6f),
                            )
                            drawRoundRect(
                                color = if (isSelected) LuminousTeal else ElectricCoral.copy(alpha = 0.65f),
                                topLeft = Offset(cursorX + 1.5f, videoY),
                                size = Size((segW - 3f).coerceAtLeast(4f), videoH),
                                cornerRadius = CornerRadius(6f, 6f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = if (isSelected) 3f else 1.5f),
                            )
                            cursorX += segW
                        }
                        // Draw tappable transition badges centered on every clip cut boundary
                        if (clips.size >= 2) {
                            var cutX = 0f
                            for (i in 0 until clips.lastIndex) {
                                val segW = ((clips[i].trimmedDurationMs() / safeDur) * w).coerceAtLeast(10f)
                                cutX += segW
                                val tid = TransitionEngine.effectiveTransitionId(clips[i], project.transitionId)
                                val isSelBoundary = i == selectedBoundaryIndex
                                val hasTransition = tid != "cut"
                                val badgeColor = when {
                                    isSelBoundary -> AmberGold
                                    hasTransition -> ElectricCoral
                                    else -> Color(0xFF475569)
                                }
                                val cy = videoY + videoH / 2f
                                val half = if (isSelBoundary) 9.5f else 7.5f
                                val diamond = Path().apply {
                                    moveTo(cutX, cy - half)
                                    lineTo(cutX + half, cy)
                                    lineTo(cutX, cy + half)
                                    lineTo(cutX - half, cy)
                                    close()
                                }
                                drawPath(diamond, color = badgeColor)
                                drawPath(
                                    diamond,
                                    color = Color(0xFF0A0E16),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f),
                                )
                            }
                        }
                    } else {
                        val segCount = clipCount.coerceIn(1, 10)
                        val segW = (w - (segCount - 1) * 4f) / segCount
                        for (i in 0 until segCount) {
                            val sx = i * (segW + 4f)
                            drawRoundRect(
                                color = Color(0xFF1F2B3E),
                                topLeft = Offset(sx, videoY),
                                size = Size(segW, videoH),
                                cornerRadius = CornerRadius(6f, 6f),
                            )
                        }
                    }

                    // Active trim window + handles
                    val tx = startFrac * w
                    val tw = ((endFrac - startFrac) * w).coerceAtLeast(16f)
                    if (!hasReal) {
                        drawRoundRect(
                            color = ElectricCoral.copy(alpha = 0.24f),
                            topLeft = Offset(tx, videoY),
                            size = Size(tw, videoH),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                    }
                    drawRoundRect(
                        color = ElectricCoral,
                        topLeft = Offset(tx, videoY),
                        size = Size(8f, videoH),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                    drawRoundRect(
                        color = ElectricCoral,
                        topLeft = Offset((tx + tw - 8f).coerceAtLeast(0f), videoY),
                        size = Size(8f, videoH),
                        cornerRadius = CornerRadius(4f, 4f),
                    )

                    // Text / Stickers / PiP track
                    drawRoundRect(
                        color = if (hasLayers) ElectricCoral.copy(alpha = 0.45f) else Color(0xFF1C2330),
                        topLeft = Offset(tx, layerY),
                        size = Size(tw, layerH),
                        cornerRadius = CornerRadius(4f, 4f),
                    )

                    // VFX track
                    drawRoundRect(
                        color = if (hasEffect) Color(0xFF9F7AEA).copy(alpha = 0.55f) else Color(0xFF19202C),
                        topLeft = Offset(tx, fxY),
                        size = Size(tw, fxH),
                        cornerRadius = CornerRadius(4f, 4f),
                    )

                    // Real extracted audio waveform peaks (fallback sine bars only when no audio decoded yet)
                    val bars = if (realWaveform.isNotEmpty()) realWaveform.size else 46
                    val barStep = w / bars
                    for (b in 0 until bars) {
                        val normAmp = if (realWaveform.isNotEmpty()) {
                            realWaveform[b].coerceIn(0.08f, 1f)
                        } else {
                            (0.3f + 0.65f * abs(sin(b * 0.72f)))
                        }
                        val amp = normAmp * audioH
                        val bx = b * barStep + barStep * 0.25f
                        val inRange = (b.toFloat() / bars) in startFrac..endFrac
                        val color = when {
                            project.muteOriginalAudio -> Color(0xFF394252)
                            inRange -> LuminousTeal.copy(alpha = 0.85f)
                            else -> Color(0xFF283446)
                        }
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(bx, audioY + (audioH - amp) / 2f),
                            size = Size(barStep * 0.5f, amp),
                            cornerRadius = CornerRadius(2f, 2f),
                        )
                        if (project.beatMarkersEnabled && b % 6 == 0 && inRange) {
                            drawCircle(
                                color = AmberGold,
                                radius = 3.2f,
                                center = Offset(bx + barStep * 0.25f, audioY + audioH + 1f),
                            )
                        }
                    }

                    // Captions track
                    drawRoundRect(
                        color = if (hasTranscript) AmberGold.copy(alpha = 0.65f) else Color(0xFF232C3C),
                        topLeft = Offset(tx, capY),
                        size = Size(tw, capH),
                        cornerRadius = CornerRadius(4f, 4f),
                    )

                    // Golden diamond Keyframe markers
                    project.keyframes.forEach { kf: KeyframePoint ->
                        val kx = kf.timeFrac.toFloat().coerceIn(0f, 1f) * w
                        val ky = videoY + videoH / 2f
                        val diamond = Path().apply {
                            moveTo(kx, ky - 7f)
                            lineTo(kx + 7f, ky)
                            lineTo(kx, ky + 7f)
                            lineTo(kx - 7f, ky)
                            close()
                        }
                        drawPath(diamond, color = AmberGold)
                    }

                    // Playhead
                    val px = playFrac * w
                    drawLine(
                        color = Color.White,
                        start = Offset(px, 0f),
                        end = Offset(px, size.height),
                        strokeWidth = 3f,
                    )
                    drawCircle(color = Color.White, radius = 6.5f, center = Offset(px, 6.5f))
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    color = ElectricCoral,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onSplit)
                        .testTag("timeline_split_button")
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCut,
                            contentDescription = "Split clip",
                            tint = TextPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Split",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Surface(
                    color = StudioSurfaceRaised,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onSetIn)
                        .padding(vertical = 8.dp),
                ) {
                    Text("Set In", style = MaterialTheme.typography.labelSmall, color = ElectricCoral, textAlign = TextAlign.Center)
                }
                Surface(
                    color = StudioSurfaceRaised,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onSetOut)
                        .padding(vertical = 8.dp),
                ) {
                    Text("Set Out", style = MaterialTheme.typography.labelSmall, color = ElectricCoral, textAlign = TextAlign.Center)
                }
                Surface(
                    color = StudioSurfaceRaised,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onResetTrim)
                        .padding(vertical = 8.dp),
                ) {
                    Text("Reset", style = MaterialTheme.typography.labelSmall, color = TextSecondary, textAlign = TextAlign.Center)
                }
            }
        }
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
