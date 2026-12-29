package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.data.MediaUtils
import com.example.data.ProjectStatus
import com.example.data.PublishPlatform
import com.example.data.StudioCatalog
import com.example.data.VideoProject
import com.example.ui.components.AspectSafeGuidesOverlay
import com.example.ui.components.CanvasBackdropLayer
import com.example.ui.components.FrameCutPosterImage
import com.example.ui.components.InteractiveOverlaysLayer
import com.example.ui.components.ResolutionBadge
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

private enum class EditorTab(val label: String, val icon: ImageVector) {
    EDIT("Split", Icons.Rounded.ContentCut),
    SPEED("Speed", Icons.Rounded.Speed),
    TEXT("Text", Icons.Rounded.TextFields),
    STICKERS("Stickers", Icons.Rounded.EmojiEmotions),
    EFFECTS("Effects", Icons.Rounded.AutoAwesome),
    FILTERS("Filters", Icons.Rounded.FilterVintage),
    ADJUST("Adjust", Icons.Rounded.Tune),
    AUDIO("Audio", Icons.Rounded.AudioFile),
    OVERLAY("Overlay", Icons.Rounded.Layers),
    CANVAS("Canvas", Icons.Rounded.AspectRatio),
    KEYFRAME("Keyframe", Icons.Rounded.Diamond),
    TRANSITIONS("Transitions", Icons.Rounded.SwapHoriz),
    TRANSCRIBE("Captions", Icons.Rounded.Subtitles),
    EXPORT("Export", Icons.Rounded.IosShare),
}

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
    var activeTab by remember { mutableStateOf(EditorTab.EDIT) }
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

    val safeDur = project.durationMs.coerceAtLeast(1000L).toFloat()
    val playFrac = (playheadMs / safeDur).coerceIn(0f, 1f)

    // Smooth playback supporting Speed Curve and Reverse
    LaunchedEffect(
        isPlaying,
        project.trimStartMs,
        project.trimEndMs,
        project.playbackSpeed,
        project.speedCurveId,
        project.isReversed,
    ) {
        if (!isPlaying) return@LaunchedEffect
        val stepMs = 70L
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

    LaunchedEffect(transitionPulse) {
        if (transitionPulse) {
            delay(520L)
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

    val activeFilter = StudioCatalog.filterById(project.filterId)
    val colorFilter = remember(
        project.brightness, project.contrast, project.saturation,
        project.warmth, project.tint, project.sharpen,
    ) {
        buildProColorFilter(
            brightness = project.brightness.toFloat(),
            contrast = project.contrast.toFloat(),
            saturation = project.saturation.toFloat(),
            warmth = project.warmth.toFloat(),
            tint = project.tint.toFloat(),
            sharpen = project.sharpen.toFloat(),
        )
    }

    val kf = remember(project.keyframes, playFrac) {
        interpolateKeyframes(project.keyframes, playFrac)
    }

    val transitionScale by animateFloatAsState(
        targetValue = if (transitionPulse && project.transitionId == "whip_zoom") 1.18f else 1f,
        animationSpec = tween(320),
        label = "transitionScale",
    )
    val transitionAlpha by animateFloatAsState(
        targetValue = if (transitionPulse && project.transitionId == "crossfade") 0.35f else 1f,
        animationSpec = tween(320),
        label = "transitionAlpha",
    )
    val transitionShift by animateFloatAsState(
        targetValue = if (transitionPulse && project.transitionId == "slide_left") -80f else 0f,
        animationSpec = tween(260),
        label = "transitionShift",
    )

    val shakeShift = if (project.effectId == "shake" && isPlaying) {
        sin(vfxPhase * 24f) * 6f * project.effectIntensity.toFloat()
    } else 0f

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
                    text = "${project.aspectRatio} · ${project.fps}fps · ${activeFilter.label}${if (project.effectId != "none") " · ${EditorCatalog.effectById(project.effectId).label}" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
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
                        tint = LuminousTeal,
                    )
                }
            }
        }

        // Scrollable Workspace (Live Preview + Multi-Track Timeline + Active Tool Drawer)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Live Monitor Canvas
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(238.dp)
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
                    FrameCutPosterImage(
                        project = project,
                        contentDescription = "Graded video preview",
                        colorFilter = colorFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val baseZoom = project.zoomScale.toFloat() * kf.scale * transitionScale
                                scaleX = baseZoom * (if (project.flipHorizontal) -1f else 1f)
                                scaleY = baseZoom * (if (project.flipVertical) -1f else 1f)
                                rotationZ = project.rotationDeg.toFloat() + kf.rotationDeg
                                alpha = (project.opacity.toFloat() * kf.opacity * transitionAlpha).coerceIn(0.05f, 1f)
                                translationX = transitionShift + kf.offsetX + shakeShift
                                translationY = kf.offsetY
                            },
                    )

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

                    if (transitionPulse && project.transitionId == "film_flash") {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White.copy(alpha = 0.55f))
                        )
                    }
                    if (transitionPulse && project.transitionId == "glitch") {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(LuminousTeal.copy(alpha = 0.25f))
                        )
                    }

                    InteractiveOverlaysLayer(
                        project = project,
                        playFrac = playFrac,
                        selectedTextId = selectedTextId,
                        selectedStickerId = selectedStickerId,
                        onSelectText = { id ->
                            selectedTextId = id
                            activeTab = EditorTab.TEXT
                        },
                        onSelectSticker = { id ->
                            selectedStickerId = id
                            activeTab = EditorTab.STICKERS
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
                            .clickable { transitionPulse = true }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = StudioCatalog.transitionById(project.transitionId).label,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }

            val performSplit: () -> Unit = {
                if (project.clipCount >= 20L) {
                    onNotice("Maximum of 20 clip segments reached.")
                } else {
                    applyEdit { p -> p.copy(clipCount = (p.clipCount + 1L).coerceAtMost(20L)) }
                    transitionPulse = true
                    onNotice("Split clip at ${MediaUtils.formatTimecode(playheadMs)}.")
                }
            }

            // Multi-Track Timeline
            InteractiveTimeline(
                project = project,
                playheadMs = playheadMs,
                onScrub = { playheadMs = it },
                onSplit = performSplit,
                onTrimChange = { start, end ->
                    applyEdit { it.copy(trimStartMs = start, trimEndMs = end) }
                    if (playheadMs < start) playheadMs = start
                    if (playheadMs > end) playheadMs = end
                },
            )

            // Active Tool Drawer
            Surface(
                color = StudioSurface,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.large),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    when (activeTab) {
                        EditorTab.EDIT -> TrimToolPanel(
                            project = project,
                            playheadMs = playheadMs,
                            onUpdate = applyEdit,
                            onSplit = performSplit,
                            onDuplicate = {
                                applyEdit { p -> p.copy(clipCount = (p.clipCount + 1L).coerceAtMost(20L)) }
                                onNotice("Duplicated clip segment.")
                            },
                            onDeleteClip = {
                                applyEdit { p -> p.copy(clipCount = (p.clipCount - 1L).coerceAtLeast(1L)) }
                                onNotice("Removed clip segment.")
                            },
                            onFreezeFrame = {
                                applyEdit { p -> p.copy(freezeFrameCount = p.freezeFrameCount + 1L) }
                                onNotice("Inserted freeze frame at ${MediaUtils.formatTimecode(playheadMs)}.")
                            },
                        )

                        EditorTab.SPEED -> SpeedCurveToolPanel(
                            project = project,
                            playFrac = playFrac,
                            onUpdate = applyEdit,
                            onFreezeFrame = {
                                applyEdit { p -> p.copy(freezeFrameCount = p.freezeFrameCount + 1L) }
                                onNotice("Inserted freeze frame at ${MediaUtils.formatTimecode(playheadMs)}.")
                            },
                        )

                        EditorTab.TEXT -> TextToolPanel(
                            project = project,
                            selectedTextId = selectedTextId,
                            onSelectText = { selectedTextId = it },
                            onUpdate = applyEdit,
                        )

                        EditorTab.STICKERS -> StickersToolPanel(
                            project = project,
                            selectedStickerId = selectedStickerId,
                            onSelectSticker = { selectedStickerId = it },
                            onUpdate = applyEdit,
                        )

                        EditorTab.EFFECTS -> EffectsToolPanel(
                            project = project,
                            onUpdate = applyEdit,
                        )

                        EditorTab.FILTERS -> FiltersToolPanel(
                            project = project,
                            onUpdate = applyEdit,
                        )

                        EditorTab.ADJUST -> AdjustProToolPanel(
                            project = project,
                            onUpdate = applyEdit,
                        )

                        EditorTab.AUDIO -> AudioToolPanel(
                            project = project,
                            onUpdate = applyEdit,
                            onNotice = onNotice,
                        )

                        EditorTab.OVERLAY -> OverlayPipToolPanel(
                            project = project,
                            onUpdate = applyEdit,
                            onNotice = onNotice,
                        )

                        EditorTab.CANVAS -> CanvasTransformToolPanel(
                            project = project,
                            onUpdate = applyEdit,
                        )

                        EditorTab.KEYFRAME -> KeyframeToolPanel(
                            project = project,
                            playFrac = playFrac,
                            onJumpToFrac = { frac ->
                                playheadMs = (frac * safeDur).toLong().coerceIn(0L, project.durationMs)
                            },
                            onUpdate = applyEdit,
                        )

                        EditorTab.TRANSITIONS -> TransitionsToolPanel(
                            project = project,
                            onSelect = { id ->
                                applyEdit { it.copy(transitionId = id) }
                                transitionPulse = true
                            },
                        )

                        EditorTab.TRANSCRIBE -> TranscribeToolPanel(
                            project = project,
                            voiceNotes = voiceNotes,
                            transcriptState = transcriptState,
                            onVoiceNotesChange = { voiceNotes = it },
                            onStartDictation = {
                                val hasMic = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasMic) {
                                    try {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(
                                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                            )
                                            putExtra(
                                                RecognizerIntent.EXTRA_PROMPT,
                                                "Speak voiceover for auto-captions"
                                            )
                                        }
                                        speechLauncher.launch(intent)
                                    } catch (_: Exception) {
                                        onNotice("Speech dictation is unavailable on this device.")
                                    }
                                } else {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            onRunAiTranscribe = {
                                scope.launch {
                                    val frame = MediaUtils.loadFrameOrPoster(
                                        context,
                                        project,
                                        timeMs = playheadMs,
                                        maxDimension = 512,
                                    )
                                    onRunTranscribe(voiceNotes, frame)
                                }
                            },
                        )

                        EditorTab.EXPORT -> ExportToolPanel(
                            project = project,
                            isExporting = isExporting,
                            exportProgress = exportProgress,
                            onUpdate = applyEdit,
                            onStartExport = {
                                if (isExporting) return@ExportToolPanel
                                scope.launch {
                                    isExporting = true
                                    exportProgress = 0.05f
                                    for (step in 1..10) {
                                        delay(140L)
                                        exportProgress = step / 10f
                                    }
                                    isExporting = false
                                    onSaveCloud(ProjectStatus.EXPORTED)
                                    onNotice(
                                        if (project.resolution == "4K") {
                                            "4K AI Upscaled master ready & saved."
                                        } else {
                                            "1080p Full HD master ready & saved."
                                        }
                                    )
                                }
                            },
                            onOpenPublish = { platform ->
                                selectedPlatform = platform
                                showPublishSheet = true
                                onGenerateCaption(platform)
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }

        // Scrollable CapCut Bottom Tool Bar
        Surface(
            color = StudioSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, StudioSurfaceBorder),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                EditorTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    val tint = if (selected) ElectricCoral else TextSecondary
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) ElectricCoral.copy(alpha = 0.14f) else Color.Transparent
                            )
                            .clickable { activeTab = tab }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("editor_tab_${tab.name.lowercase()}"),
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = tint,
                            maxLines = 1,
                        )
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
                    sourceUri = project.sourceUri,
                )
            },
        )
    }
}

@Composable
private fun InteractiveTimeline(
    project: VideoProject,
    playheadMs: Long,
    onScrub: (Long) -> Unit,
    onSplit: () -> Unit,
    onTrimChange: (Long, Long) -> Unit,
) {
    val durationMs = project.durationMs
    val trimStartMs = project.trimStartMs
    val trimEndMs = project.trimEndMs
    val clipCount = project.clipCount.toInt()
    val hasTranscript = !project.transcriptText.isNullOrBlank()
    val hasLayers = project.textOverlays.isNotEmpty() || project.stickerOverlays.isNotEmpty() || !project.overlayUri.isNullOrBlank()
    val hasEffect = project.effectId != "none"

    val safeDur = durationMs.coerceAtLeast(1000L).toFloat()
    val startFrac = (trimStartMs / safeDur).coerceIn(0f, 0.92f)
    val endFrac = (trimEndMs / safeDur).coerceIn(startFrac + 0.05f, 1f)
    val playFrac = (playheadMs / safeDur).coerceIn(0f, 1f)

    Surface(
        color = StudioSurface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.medium),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "TIMELINE · $clipCount ${if (clipCount == 1) "CLIP" else "CLIPS"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
                Text(
                    text = "${MediaUtils.formatTimecode(trimStartMs)} – ${MediaUtils.formatTimecode(trimEndMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberGold,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .pointerInput(durationMs) {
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

                    // Video clips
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

                    // Active trim window + handles
                    val tx = startFrac * w
                    val tw = ((endFrac - startFrac) * w).coerceAtLeast(16f)
                    drawRoundRect(
                        color = ElectricCoral.copy(alpha = 0.24f),
                        topLeft = Offset(tx, videoY),
                        size = Size(tw, videoH),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                    drawRoundRect(
                        color = ElectricCoral,
                        topLeft = Offset(tx, videoY),
                        size = Size(10f, videoH),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                    drawRoundRect(
                        color = ElectricCoral,
                        topLeft = Offset((tx + tw - 10f).coerceAtLeast(0f), videoY),
                        size = Size(10f, videoH),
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

                    // Audio waveform + optional Beat Markers
                    val bars = 46
                    val barStep = w / bars
                    for (b in 0 until bars) {
                        val amp = (0.3f + 0.65f * abs(sin(b * 0.72f))) * audioH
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
                        .clickable {
                            val upper = (trimEndMs - 1000L).coerceAtLeast(0L)
                            val newStart = playheadMs.coerceIn(0L, upper)
                            onTrimChange(newStart, trimEndMs)
                        }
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
                        .clickable {
                            val maxDur = durationMs.coerceAtLeast(0L)
                            val lower = (trimStartMs + 1000L).coerceAtMost(maxDur)
                            val newEnd = playheadMs.coerceIn(lower, maxDur)
                            onTrimChange(trimStartMs, newEnd)
                        }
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
                        .clickable { onTrimChange(0L, durationMs) }
                        .padding(vertical = 8.dp),
                ) {
                    Text("Reset", style = MaterialTheme.typography.labelSmall, color = TextSecondary, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun EmptyEditorState(onCreateDefaultProject: () -> Unit) {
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
