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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import com.example.data.MediaUtils
import com.example.data.ProjectStatus
import com.example.data.PublishPlatform
import com.example.data.StudioCatalog
import com.example.data.VideoProject
import com.example.ui.components.FrameCutPosterImage
import com.example.ui.components.ResolutionBadge
import com.example.ui.components.buildGradingColorFilter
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
import kotlin.math.sin

private enum class EditorTab(val label: String, val icon: ImageVector) {
    FILTERS("Filters", Icons.Rounded.FilterVintage),
    TRANSITIONS("Transitions", Icons.Rounded.SwapHoriz),
    TRIM("Trim", Icons.Rounded.ContentCut),
    TRANSCRIBE("Transcribe", Icons.Rounded.Subtitles),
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
    var activeTab by remember { mutableStateOf(EditorTab.FILTERS) }
    var isPlaying by remember { mutableStateOf(false) }
    var playheadMs by remember(project.id) { mutableLongStateOf(project.trimStartMs) }
    var transitionPulse by remember { mutableStateOf(false) }
    var voiceNotes by remember(project.id) { mutableStateOf("") }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var isExporting by remember { mutableStateOf(false) }
    var showPublishSheet by remember { mutableStateOf(false) }
    var selectedPlatform by remember { mutableStateOf(PublishPlatform.YOUTUBE) }

    // Advance playhead smoothly when playing
    LaunchedEffect(isPlaying, project.trimStartMs, project.trimEndMs, project.playbackSpeed) {
        if (!isPlaying) return@LaunchedEffect
        val stepMs = 80L
        while (isPlaying) {
            delay(stepMs)
            val advance = (stepMs * project.playbackSpeed).toLong().coerceAtLeast(20L)
            val next = playheadMs + advance
            if (next >= project.trimEndMs) {
                playheadMs = project.trimStartMs
                transitionPulse = true
            } else {
                playheadMs = next
            }
        }
    }

    LaunchedEffect(transitionPulse) {
        if (transitionPulse) {
            delay(520L)
            transitionPulse = false
        }
    }

    // Real SpeechRecognizer intent for voiceover dictation notes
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
    val colorFilter = remember(project.brightness, project.contrast, project.saturation) {
        buildGradingColorFilter(
            brightness = project.brightness.toFloat(),
            contrast = project.contrast.toFloat(),
            saturation = project.saturation.toFloat(),
        )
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
        else -> 4f / 5f
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioVoid),
    ) {
        // Editor Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${project.aspectRatio} · ${project.fps}fps · ${activeFilter.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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

        // Scrollable Workspace (Preview + Timeline + Active Tool Drawer)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Live Monitor Canvas
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(232.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(Color(0xFF06080C))
                    .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.large),
            ) {
                Box(
                    modifier = Modifier
                        .padding(8.dp)
                        .aspectRatio(monitorRatio)
                        .clip(RoundedCornerShape(10.dp)),
                ) {
                    FrameCutPosterImage(
                        project = project,
                        contentDescription = "Graded video preview",
                        colorFilter = colorFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = transitionScale
                                scaleY = transitionScale
                                alpha = transitionAlpha
                                translationX = transitionShift
                            },
                    )

                    if (activeFilter.tintHex != 0L) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(activeFilter.tintHex))
                        )
                    }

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

                    // Live caption overlay
                    if (!activeCaptionLine.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioVoid.copy(alpha = 0.78f))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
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

                // Aspect ratio quick chips in top-left
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                ) {
                    listOf("9:16", "16:9", "1:1").forEach { ratio ->
                        val selected = project.aspectRatio == ratio
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (selected) ElectricCoral else StudioVoid.copy(alpha = 0.72f)
                                )
                                .clickable { onUpdateDraft { it.copy(aspectRatio = ratio) } }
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
                            text = MediaUtils.formatTimecode(playheadMs),
                            style = MaterialTheme.typography.titleSmall,
                            color = LuminousTeal,
                        )
                        Text(
                            text = "Trim ${MediaUtils.formatTimecode(project.trimmedDurationMs())} · ${project.clipCount} clips",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "BG Remove",
                                style = MaterialTheme.typography.labelSmall,
                                color = LuminousTeal,
                            )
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
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = StudioCatalog.transitionById(project.transitionId).label,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }

            // Interactive Multi-Track Timeline
            InteractiveTimeline(
                durationMs = project.durationMs,
                trimStartMs = project.trimStartMs,
                trimEndMs = project.trimEndMs,
                playheadMs = playheadMs,
                clipCount = project.clipCount.toInt(),
                hasTranscript = !project.transcriptText.isNullOrBlank(),
                onScrub = { playheadMs = it },
                onTrimChange = { start, end ->
                    onUpdateDraft { it.copy(trimStartMs = start, trimEndMs = end) }
                    if (playheadMs < start) playheadMs = start
                    if (playheadMs > end) playheadMs = end
                },
            )

            // Active Tool Content Panel
            Surface(
                color = StudioSurface,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.large),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    when (activeTab) {
                        EditorTab.FILTERS -> FiltersToolPanel(
                            project = project,
                            onUpdate = onUpdateDraft,
                        )

                        EditorTab.TRANSITIONS -> TransitionsToolPanel(
                            project = project,
                            onSelect = { id ->
                                onUpdateDraft { it.copy(transitionId = id) }
                                transitionPulse = true
                            },
                        )

                        EditorTab.TRIM -> TrimToolPanel(
                            project = project,
                            playheadMs = playheadMs,
                            onUpdate = onUpdateDraft,
                            onSplit = {
                                onUpdateDraft { p ->
                                    p.copy(clipCount = (p.clipCount + 1L).coerceAtMost(20L))
                                }
                                onNotice("Split clip at ${MediaUtils.formatTimecode(playheadMs)}.")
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
                            onUpdate = onUpdateDraft,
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
                                            "4K AI Upscaled master ready & synced."
                                        } else {
                                            "1080p Full HD master ready & synced."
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

        // Bottom Editor Tool Tab Strip
        Surface(
            color = StudioSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, StudioSurfaceBorder),
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                EditorTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    val tint = if (selected) ElectricCoral else TextSecondary
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) ElectricCoral.copy(alpha = 0.14f) else Color.Transparent
                            )
                            .clickable { activeTab = tab }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("editor_tab_${tab.name.lowercase()}"),
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = tint,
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
    durationMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    playheadMs: Long,
    clipCount: Int,
    hasTranscript: Boolean,
    onScrub: (Long) -> Unit,
    onTrimChange: (Long, Long) -> Unit,
) {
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
                Text("TIMELINE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Text(
                    text = "${MediaUtils.formatTimecode(trimStartMs)} – ${MediaUtils.formatTimecode(trimEndMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberGold,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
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
                    val videoTrackY = 4f
                    val videoTrackH = size.height * 0.44f
                    val audioTrackY = videoTrackY + videoTrackH + 8f
                    val audioTrackH = size.height * 0.24f
                    val capTrackY = audioTrackY + audioTrackH + 6f
                    val capTrackH = size.height * 0.14f

                    // Video clip segments
                    val segCount = clipCount.coerceIn(1, 8)
                    val segW = (w - (segCount - 1) * 4f) / segCount
                    for (i in 0 until segCount) {
                        val sx = i * (segW + 4f)
                        drawRoundRect(
                            color = Color(0xFF1F2B3E),
                            topLeft = Offset(sx, videoTrackY),
                            size = Size(segW, videoTrackH),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                    }

                    // Active trim window highlight
                    val tx = startFrac * w
                    val tw = ((endFrac - startFrac) * w).coerceAtLeast(16f)
                    drawRoundRect(
                        color = ElectricCoral.copy(alpha = 0.24f),
                        topLeft = Offset(tx, videoTrackY),
                        size = Size(tw, videoTrackH),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                    // In / Out trim handles
                    drawRoundRect(
                        color = ElectricCoral,
                        topLeft = Offset(tx, videoTrackY),
                        size = Size(10f, videoTrackH),
                        cornerRadius = CornerRadius(4f, 4f),
                    )
                    drawRoundRect(
                        color = ElectricCoral,
                        topLeft = Offset((tx + tw - 10f).coerceAtLeast(0f), videoTrackY),
                        size = Size(10f, videoTrackH),
                        cornerRadius = CornerRadius(4f, 4f),
                    )

                    // Audio waveform track
                    val bars = 46
                    val barStep = w / bars
                    for (b in 0 until bars) {
                        val amp = (0.3f + 0.65f * kotlin.math.abs(sin(b * 0.72f))) * audioTrackH
                        val bx = b * barStep + barStep * 0.25f
                        val inRange = (b.toFloat() / bars) in startFrac..endFrac
                        drawRoundRect(
                            color = if (inRange) LuminousTeal.copy(alpha = 0.85f) else Color(0xFF283446),
                            topLeft = Offset(bx, audioTrackY + (audioTrackH - amp) / 2f),
                            size = Size(barStep * 0.5f, amp),
                            cornerRadius = CornerRadius(2f, 2f),
                        )
                    }

                    // Caption track bar
                    drawRoundRect(
                        color = if (hasTranscript) AmberGold.copy(alpha = 0.65f) else Color(0xFF232C3C),
                        topLeft = Offset(tx, capTrackY),
                        size = Size(tw, capTrackH),
                        cornerRadius = CornerRadius(4f, 4f),
                    )

                    // Playhead line
                    val px = playFrac * w
                    drawLine(
                        color = Color.White,
                        start = Offset(px, 0f),
                        end = Offset(px, size.height),
                        strokeWidth = 3f,
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 7f,
                        center = Offset(px, 7f),
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    color = StudioSurfaceRaised,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            val newStart = playheadMs.coerceIn(0L, trimEndMs - 1000L)
                            onTrimChange(newStart, trimEndMs)
                        }
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        text = "Set In",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCoral,
                        textAlign = TextAlign.Center,
                    )
                }
                Surface(
                    color = StudioSurfaceRaised,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            val newEnd = playheadMs.coerceIn(trimStartMs + 1000L, durationMs)
                            onTrimChange(trimStartMs, newEnd)
                        }
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        text = "Set Out",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCoral,
                        textAlign = TextAlign.Center,
                    )
                }
                Surface(
                    color = StudioSurfaceRaised,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onTrimChange(0L, durationMs) }
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                    )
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
                Text(
                    text = "Open or create a cut",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                )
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
