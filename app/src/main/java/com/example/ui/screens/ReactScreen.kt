package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.EditorCatalog
import com.example.data.MediaImporter
import com.example.data.MediaUtils
import com.example.data.ReactLayout
import com.example.data.StudioCatalog
import com.example.data.TimelineClip
import com.example.data.VideoProject
import com.example.ui.components.ReactCameraRecorderSurface
import com.example.ui.components.RealVideoPlayerSurface
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.LuminousTeal
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceRaised
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@Composable
fun ReactScreen(
    activeProject: VideoProject?,
    onSaveReactionToEditor: (
        title: String,
        sourceUri: String?,
        durationMs: Long,
        overlayUri: String?,
        overlayMask: String,
        thumbnailPath: String?,
        aspectRatio: String,
        overlayScale: Double,
        overlayX: Double,
        overlayY: Double,
    ) -> Unit,
    onNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var micMuted by remember { mutableStateOf(false) }
    var sourceMuted by remember { mutableStateOf(false) }
    var sourceVolume by remember { mutableFloatStateOf(0.85f) }
    var layoutMode by remember { mutableStateOf(ReactLayout.BUBBLE_PIP) }
    var useCountdown by remember { mutableStateOf(true) }
    var countdownSec by remember { mutableIntStateOf(0) }
    var pendingAutoRecord by remember { mutableStateOf(false) }

    var isImporting by remember { mutableStateOf(false) }
    var isVideoPlaying by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordedMs by remember { mutableLongStateOf(0L) }
    var sourcePositionMs by remember { mutableLongStateOf(0L) }
    var seekRequestMs by remember { mutableStateOf<Long?>(null) }
    var restartSignal by remember { mutableIntStateOf(0) }

    var activeSticker by remember { mutableStateOf<String?>(null) }
    var pipXFrac by remember { mutableFloatStateOf(0.72f) }
    var pipYFrac by remember { mutableFloatStateOf(0.28f) }
    var pipScale by remember { mutableFloatStateOf(1f) }

    // Loaded downloaded video state (independent of demo projects)
    var loadedTitle by remember(activeProject?.id) {
        mutableStateOf(activeProject?.takeIf { it.isUserImported }?.title)
    }
    var pickedUri by remember(activeProject?.id, activeProject?.sourceUri) {
        mutableStateOf(activeProject?.takeIf { !it.sourceUri.isNullOrBlank() }?.sourceUri)
    }
    var pickedDurationMs by remember(activeProject?.id) {
        mutableLongStateOf(activeProject?.durationMs?.coerceAtLeast(1000L) ?: 15000L)
    }
    var pickedThumbPath by remember(activeProject?.id) {
        mutableStateOf(activeProject?.thumbnailPath)
    }
    var pickedAspect by remember(activeProject?.id) {
        mutableStateOf(activeProject?.aspectRatio ?: "9:16")
    }

    // Real CameraX VideoCapture state
    var videoCaptureRef by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var lastRecordedFileUri by remember { mutableStateOf<String?>(null) }
    var lastRecordedDurationMs by remember { mutableLongStateOf(0L) }

    val handleImportedUri: (Uri) -> Unit = { uri ->
        scope.launch {
            isImporting = true
            val res = MediaImporter.importVideo(context, uri)
            isImporting = false
            res.onSuccess { info ->
                pickedUri = info.localUri
                loadedTitle = info.title
                pickedDurationMs = info.durationMs.coerceAtLeast(1000L)
                pickedThumbPath = info.thumbnailPath
                pickedAspect = info.aspectRatio
                sourcePositionMs = 0L
                restartSignal++
                isVideoPlaying = true
                lastRecordedFileUri = null
                onNotice("Loaded \"${info.title}\" — tap Record to react live!")
            }.onFailure { err ->
                onNotice(err.localizedMessage ?: "Unable to import selected video.")
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val camOk = result[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val audOk = result[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        hasCameraPermission = camOk
        hasAudioPermission = audOk
        if (!camOk) {
            pendingAutoRecord = false
            onNotice("Enable camera permission to record live Instant React facecam.")
        } else if (pendingAutoRecord) {
            pendingAutoRecord = false
            if (useCountdown) countdownSec = 3 else {
                // Defer slightly via LaunchedEffect-friendly state trigger using countdownSec = 1 or flag
                countdownSec = 1
            }
        }
    }

    // Gallery / Photo Picker for downloaded videos
    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) handleImportedUri(uri)
    }

    // System File Picker (great for Downloads folder, Telegram, WhatsApp, Chrome downloads)
    val filesPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) handleImportedUri(uri)
    }

    val startRealRecording: () -> Unit = {
        val vc = videoCaptureRef
        lastRecordedFileUri = null
        recordedMs = 0L
        if (pickedUri != null) {
            restartSignal++
            isVideoPlaying = true
        }
        if (vc != null && hasCameraPermission) {
            try {
                val outDir = File(context.filesDir, "media").apply { mkdirs() }
                val outFile = File(outDir, "react_${System.currentTimeMillis()}.mp4")
                val outputOptions = FileOutputOptions.Builder(outFile).build()
                var pending = vc.output.prepareRecording(context, outputOptions)
                if (hasAudioPermission && !micMuted) {
                    try {
                        pending = pending.withAudioEnabled()
                    } catch (_: SecurityException) {
                    }
                }
                isRecording = true
                activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                    when (event) {
                        is VideoRecordEvent.Finalize -> {
                            isRecording = false
                            activeRecording = null
                            if (!event.hasError() && outFile.exists() && outFile.length() > 0L) {
                                lastRecordedFileUri = Uri.fromFile(outFile).toString()
                                lastRecordedDurationMs = recordedMs.coerceAtLeast(1500L)
                                onNotice("Reaction recorded! Tap \"Edit Together\" to combine & export.")
                            } else {
                                val errMsg = event.cause?.localizedMessage ?: "Recording stopped."
                                if (outFile.exists() && outFile.length() > 1024L) {
                                    lastRecordedFileUri = Uri.fromFile(outFile).toString()
                                    lastRecordedDurationMs = recordedMs.coerceAtLeast(1500L)
                                    onNotice("Reaction saved. Ready to edit!")
                                } else {
                                    onNotice("Facecam recording issue: $errMsg")
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            } catch (e: Exception) {
                isRecording = true
                onNotice("Playing along in live mode (camera recorder busy: ${e.localizedMessage ?: "unavailable"}).")
            }
        } else {
            isRecording = true
            if (!hasCameraPermission) {
                permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
            } else {
                onNotice("Playing video along — live camera preview active.")
            }
        }
    }

    val stopRealRecording: () -> Unit = {
        val rec = activeRecording
        if (rec != null) {
            rec.stop()
            activeRecording = null
        } else {
            isRecording = false
            onNotice("Stopped reaction (${MediaUtils.formatTimecode(recordedMs).take(5)}). Tap Save to edit.")
        }
        isVideoPlaying = false
    }

    // Countdown before synchronized recording
    LaunchedEffect(countdownSec) {
        if (countdownSec > 0) {
            delay(1000L)
            countdownSec -= 1
            if (countdownSec == 0) {
                startRealRecording()
            }
        }
    }

    LaunchedEffect(isRecording) {
        if (!isRecording) return@LaunchedEffect
        while (isRecording) {
            delay(100L)
            recordedMs += 100L
        }
    }

    LaunchedEffect(activeSticker) {
        if (activeSticker != null) {
            delay(1100L)
            activeSticker = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                activeRecording?.stop()
            } catch (_: Exception) {
            }
        }
    }

    val reactClips = remember(pickedUri, pickedDurationMs, loadedTitle) {
        val uri = pickedUri
        if (uri.isNullOrBlank()) emptyList()
        else listOf(
            TimelineClip(
                id = "react_src",
                sourceUri = uri,
                title = loadedTitle ?: "Uploaded Video",
                thumbnailPath = pickedThumbPath,
                sourceDurationMs = pickedDurationMs,
                inMs = 0L,
                outMs = pickedDurationMs,
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioVoid),
    ) {
        // Header with Gallery + Downloads File Picker
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("INSTANT REACT", style = MaterialTheme.typography.labelSmall, color = ElectricCoral)
                Text(
                    text = loadedTitle ?: "Upload & React Live",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isRecording) {
                    StatusPill(
                        label = "REC ${MediaUtils.formatTimecode(recordedMs).take(5)}",
                        color = LivePulseRed,
                    )
                }
                IconButton(
                    onClick = {
                        galleryPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    modifier = Modifier.testTag("react_pick_clip_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = stringResource(R.string.cd_import_video),
                        tint = LuminousTeal,
                    )
                }
                IconButton(
                    onClick = { filesPicker.launch(arrayOf("video/*")) },
                    modifier = Modifier.testTag("react_pick_file_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = "Pick downloaded video from files",
                        tint = AmberGold,
                    )
                }
            }
        }

        // Reaction Stage
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .clip(MaterialTheme.shapes.large)
                .background(Color(0xFF070A0E))
                .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.large),
        ) {
            val density = LocalDensity.current
            val outputRatio = when (pickedAspect) {
                "16:9" -> 16f / 9f
                "1:1" -> 1f
                "4:5" -> 4f / 5f
                "21:9" -> 21f / 9f
                else -> 9f / 16f
            }
            val outputWidth = minOf(maxWidth, maxHeight * outputRatio)
            val outputHeight = outputWidth / outputRatio
            val maxPipScale = minOf(
                1.8f,
                outputWidth / 116.dp,
                outputHeight / 154.dp,
            ).coerceAtLeast(0f)
            val actualPipScale = pipScale.coerceAtMost(maxPipScale)
            val pipWidth = 116.dp * actualPipScale
            val pipHeight = 154.dp * actualPipScale
            val insetX = minOf(14.dp, ((outputWidth - pipWidth) / 2f).coerceAtLeast(0.dp))
            val insetY = minOf(14.dp, ((outputHeight - pipHeight) / 2f).coerceAtLeast(0.dp))
            val outputWidthPx = with(density) { outputWidth.toPx().coerceAtLeast(1f) }
            val outputHeightPx = with(density) { outputHeight.toPx().coerceAtLeast(1f) }
            val pipWidthPx = with(density) { pipWidth.toPx() }
            val pipHeightPx = with(density) { pipHeight.toPx() }
            val minPipX = with(density) { (insetX.toPx() + pipWidthPx / 2f) / outputWidthPx }
            val maxPipX = 1f - minPipX
            val minPipY = with(density) { (insetY.toPx() + pipHeightPx / 2f) / outputHeightPx }
            val maxPipY = 1f - minPipY
            val pipLeftPx = pipXFrac.coerceIn(minPipX, maxPipX) * outputWidthPx - pipWidthPx / 2f
            val pipTopPx = pipYFrac.coerceIn(minPipY, maxPipY) * outputHeightPx - pipHeightPx / 2f

            LaunchedEffect(pipScale, outputWidth, outputHeight) {
                if (outputWidth > 0.dp && outputHeight > 0.dp) {
                    pipScale = pipScale.coerceAtMost(maxPipScale)
                    pipXFrac = pipXFrac.coerceIn(minPipX, maxPipX)
                    pipYFrac = pipYFrac.coerceIn(minPipY, maxPipY)
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(width = outputWidth, height = outputHeight),
            ) {
                when (layoutMode) {
                    ReactLayout.BUBBLE_PIP -> {
                        ReactSourceStage(
                            clips = reactClips,
                            isPlaying = isVideoPlaying,
                            volume = sourceVolume,
                            muted = sourceMuted,
                            seekRequestMs = seekRequestMs,
                            restartSignal = restartSignal,
                            isImporting = isImporting,
                            onSeekConsumed = { seekRequestMs = null },
                            onPositionChanged = { ms -> sourcePositionMs = ms },
                            onPickGallery = {
                                galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            },
                            onPickFiles = { filesPicker.launch(arrayOf("video/*")) },
                            onError = onNotice,
                            modifier = Modifier.fillMaxSize(),
                        )
                        // Draggable live facecam bubble
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset { IntOffset(pipLeftPx.roundToInt(), pipTopPx.roundToInt()) }
                                .size(width = pipWidth, height = pipHeight)
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    2.5.dp,
                                    if (isRecording) LivePulseRed else LuminousTeal,
                                    RoundedCornerShape(16.dp),
                                )
                                .pointerInput(outputWidthPx, outputHeightPx, minPipX, maxPipX, minPipY, maxPipY) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        pipXFrac = (pipXFrac + dragAmount.x / outputWidthPx).coerceIn(minPipX, maxPipX)
                                        pipYFrac = (pipYFrac + dragAmount.y / outputHeightPx).coerceIn(minPipY, maxPipY)
                                    }
                                }
                                .testTag("react_camera_pip"),
                        ) {
                            ReactorCameraTile(
                                hasPermission = hasCameraPermission,
                                useFrontCamera = useFrontCamera,
                                cameraError = cameraError,
                                onCameraError = { cameraError = it },
                                onVideoCaptureReady = { vc -> videoCaptureRef = vc },
                                onRequestPermission = {
                                    permissionLauncher.launch(
                                        arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                    )
                                },
                            )
                        }
                    }

                    ReactLayout.SPLIT_VERTICAL -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                ReactSourceStage(
                                    clips = reactClips,
                                    isPlaying = isVideoPlaying,
                                    volume = sourceVolume,
                                    muted = sourceMuted,
                                    seekRequestMs = seekRequestMs,
                                    restartSignal = restartSignal,
                                    isImporting = isImporting,
                                    onSeekConsumed = { seekRequestMs = null },
                                    onPositionChanged = { ms -> sourcePositionMs = ms },
                                    onPickGallery = {
                                        galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                    },
                                    onPickFiles = { filesPicker.launch(arrayOf("video/*")) },
                                    onError = onNotice,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(if (isRecording) LivePulseRed else ElectricCoral)
                            )
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                ReactorCameraTile(
                                    hasPermission = hasCameraPermission,
                                    useFrontCamera = useFrontCamera,
                                    cameraError = cameraError,
                                    onCameraError = { cameraError = it },
                                    onVideoCaptureReady = { vc -> videoCaptureRef = vc },
                                    onRequestPermission = {
                                        permissionLauncher.launch(
                                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                        )
                                    },
                                )
                            }
                        }
                    }

                    ReactLayout.SPLIT_HORIZONTAL -> {
                        Row(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                ReactSourceStage(
                                    clips = reactClips,
                                    isPlaying = isVideoPlaying,
                                    volume = sourceVolume,
                                    muted = sourceMuted,
                                    seekRequestMs = seekRequestMs,
                                    restartSignal = restartSignal,
                                    isImporting = isImporting,
                                    onSeekConsumed = { seekRequestMs = null },
                                    onPositionChanged = { ms -> sourcePositionMs = ms },
                                    onPickGallery = {
                                        galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                    },
                                    onPickFiles = { filesPicker.launch(arrayOf("video/*")) },
                                    onError = onNotice,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(2.dp)
                                    .background(if (isRecording) LivePulseRed else LuminousTeal)
                            )
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                ReactorCameraTile(
                                    hasPermission = hasCameraPermission,
                                    useFrontCamera = useFrontCamera,
                                    cameraError = cameraError,
                                    onCameraError = { cameraError = it },
                                    onVideoCaptureReady = { vc -> videoCaptureRef = vc },
                                    onRequestPermission = {
                                        permissionLauncher.launch(
                                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                        )
                                    },
                                )
                            }
                        }
                    }
                }

                // Countdown Overlay (3-2-1)
                if (countdownSec > 0) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(StudioVoid.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = "$countdownSec",
                            style = MaterialTheme.typography.displayLarge,
                            color = ElectricCoral,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }

                // Pop sticker overlay
                androidx.compose.animation.AnimatedVisibility(
                    visible = activeSticker != null,
                    enter = scaleIn() + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp),
                ) {
                    Surface(
                        color = ElectricCoral,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.border(2.dp, AmberGold, RoundedCornerShape(14.dp)),
                    ) {
                        Text(
                            text = activeSticker.orEmpty(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }

        // Source video play-along scrubber & quick controls (when a video is loaded)
        if (reactClips.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
            ) {
                IconButton(
                    onClick = { isVideoPlaying = !isVideoPlaying },
                    modifier = Modifier.testTag("react_play_pause_button"),
                ) {
                    Icon(
                        imageVector = if (isVideoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isVideoPlaying) "Pause video" else "Play video",
                        tint = LuminousTeal,
                    )
                }
                IconButton(
                    onClick = {
                        restartSignal++
                        sourcePositionMs = 0L
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay,
                        contentDescription = "Restart video",
                        tint = TextSecondary,
                    )
                }
                Slider(
                    value = (sourcePositionMs.toFloat() / pickedDurationMs.toFloat()).coerceIn(0f, 1f),
                    onValueChange = { frac ->
                        val target = (frac * pickedDurationMs).toLong()
                        sourcePositionMs = target
                        seekRequestMs = target
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = ElectricCoral,
                        activeTrackColor = ElectricCoral,
                    ),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { sourceMuted = !sourceMuted }) {
                    Icon(
                        imageVector = if (sourceMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = if (sourceMuted) "Unmute source video" else "Mute source video",
                        tint = if (sourceMuted) ElectricCoral else TextSecondary,
                    )
                }
            }
        }

        // Reaction Saved Banner (ready to combine in Editor)
        if (lastRecordedFileUri != null && !isRecording) {
            Surface(
                color = LuminousTeal.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .border(1.dp, LuminousTeal, RoundedCornerShape(12.dp)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = LuminousTeal, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Facecam captured (${MediaUtils.formatTimecode(lastRecordedDurationMs).take(5)})",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = {
                            onSaveReactionToEditor(
                                "React: ${loadedTitle ?: "Clip"}",
                                pickedUri ?: lastRecordedFileUri,
                                if (pickedUri != null) pickedDurationMs else lastRecordedDurationMs.coerceAtLeast(3000L),
                                if (pickedUri != null) lastRecordedFileUri else null,
                                if (layoutMode == ReactLayout.BUBBLE_PIP) "circle" else "rounded",
                                pickedThumbPath,
                                pickedAspect,
                                if (layoutMode == ReactLayout.BUBBLE_PIP) (0.56f * pipScale).coerceIn(0.25f, 1f).toDouble() else 0.56,
                                if (layoutMode == ReactLayout.BUBBLE_PIP) pipXFrac.toDouble() else 0.72,
                                if (layoutMode == ReactLayout.BUBBLE_PIP) pipYFrac.toDouble() else 0.28,
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LuminousTeal, contentColor = StudioVoid),
                        modifier = Modifier.testTag("react_open_editor_button"),
                    ) {
                        Text("Edit Together", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Reaction Controls Deck
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            // Layout switcher
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ReactLayout.entries.forEach { mode ->
                    val selected = layoutMode == mode
                    Surface(
                        color = if (selected) LuminousTeal.copy(alpha = 0.16f) else StudioSurfaceRaised,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .border(
                                1.dp,
                                if (selected) LuminousTeal else StudioSurfaceBorder,
                                RoundedCornerShape(10.dp),
                            )
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { layoutMode = mode }
                            .padding(vertical = 8.dp)
                            .testTag("react_layout_${mode.name.lowercase()}"),
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) LuminousTeal else TextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (layoutMode == ReactLayout.BUBBLE_PIP) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IconButton(
                        onClick = { pipScale = (pipScale - 0.15f).coerceAtLeast(0.7f) },
                        modifier = Modifier.testTag("react_camera_size_down"),
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Make facecam smaller", tint = TextSecondary)
                    }
                    Text(
                        text = "Facecam ${(pipScale * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                    IconButton(
                        onClick = { pipScale = (pipScale + 0.15f).coerceAtMost(1.8f) },
                        modifier = Modifier.testTag("react_camera_size_up"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Make facecam larger", tint = LuminousTeal)
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "OUTPUT",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
                EditorCatalog.aspectRatios.forEach { ratio ->
                    val selected = pickedAspect == ratio
                    Surface(
                        color = if (selected) LuminousTeal.copy(alpha = 0.16f) else StudioSurfaceRaised,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(
                                1.dp,
                                if (selected) LuminousTeal else StudioSurfaceBorder,
                                RoundedCornerShape(999.dp),
                            )
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                pickedAspect = ratio
                                onNotice("Reaction output set to $ratio.")
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("react_aspect_${ratio.replace(':', '_')}"),
                    ) {
                        Text(
                            text = ratio,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) LuminousTeal else TextSecondary,
                        )
                    }
                }
            }

            // Pop Reaction Stickers row
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                StudioCatalog.reactionStickers.forEach { tag ->
                    Surface(
                        color = StudioSurface,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(999.dp))
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { activeSticker = tag }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Primary Camera Transport Controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = { micMuted = !micMuted },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(StudioSurfaceRaised)
                        .testTag("react_mic_button"),
                ) {
                    Icon(
                        imageVector = if (micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = stringResource(R.string.cd_toggle_mic),
                        tint = if (micMuted) ElectricCoral else TextPrimary,
                    )
                }

                IconButton(
                    onClick = {
                        useCountdown = !useCountdown
                        onNotice(if (useCountdown) "3-2-1 Countdown ON" else "Instant Record (no countdown)")
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (useCountdown) AmberGold.copy(alpha = 0.2f) else StudioSurfaceRaised)
                        .testTag("react_countdown_toggle"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = "Toggle 3 second countdown",
                        tint = if (useCountdown) AmberGold else TextSecondary,
                    )
                }

                // Big Record Reaction Button
                Surface(
                    shape = CircleShape,
                    color = if (isRecording) LivePulseRed else ElectricCoral,
                    modifier = Modifier
                        .size(66.dp)
                        .border(3.dp, TextPrimary.copy(alpha = 0.85f), CircleShape)
                        .clip(CircleShape)
                        .clickable {
                            if (countdownSec > 0) {
                                countdownSec = 0
                                return@clickable
                            }
                            if (isRecording) {
                                stopRealRecording()
                            } else if (!hasCameraPermission || !hasAudioPermission) {
                                pendingAutoRecord = true
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            } else if (useCountdown) {
                                countdownSec = 3
                            } else {
                                startRealRecording()
                            }
                        }
                        .testTag("react_record_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isRecording || countdownSec > 0) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                            contentDescription = if (isRecording) "Stop reaction" else "Record reaction",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                IconButton(
                    onClick = { useFrontCamera = !useFrontCamera },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(StudioSurfaceRaised)
                        .testTag("react_flip_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = stringResource(R.string.cd_flip_camera),
                        tint = TextPrimary,
                    )
                }

                IconButton(
                    onClick = {
                        onSaveReactionToEditor(
                            "React: ${loadedTitle ?: "Clip"}",
                            pickedUri ?: lastRecordedFileUri,
                            if (pickedUri != null) pickedDurationMs else recordedMs.coerceAtLeast(10000L),
                            if (pickedUri != null) lastRecordedFileUri else null,
                            if (layoutMode == ReactLayout.BUBBLE_PIP) "circle" else "rounded",
                            pickedThumbPath,
                            pickedAspect,
                            if (layoutMode == ReactLayout.BUBBLE_PIP) (0.56f * pipScale).coerceIn(0.25f, 1f).toDouble() else 0.56,
                            if (layoutMode == ReactLayout.BUBBLE_PIP) pipXFrac.toDouble() else 0.72,
                            if (layoutMode == ReactLayout.BUBBLE_PIP) pipYFrac.toDouble() else 0.28,
                        )
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(LuminousTeal.copy(alpha = 0.18f))
                        .testTag("react_save_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = "Save reaction project",
                        tint = LuminousTeal,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReactSourceStage(
    clips: List<TimelineClip>,
    isPlaying: Boolean,
    volume: Float,
    muted: Boolean,
    seekRequestMs: Long?,
    restartSignal: Int,
    isImporting: Boolean,
    onSeekConsumed: () -> Unit,
    onPositionChanged: (Long) -> Unit,
    onPickGallery: () -> Unit,
    onPickFiles: () -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        isImporting -> {
            Box(contentAlignment = Alignment.Center, modifier = modifier.background(Color(0xFF0A0F18))) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(color = LuminousTeal)
                    Text("Importing video...", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                }
            }
        }
        clips.isNotEmpty() -> {
            RealVideoPlayerSurface(
                clips = clips,
                isPlaying = isPlaying,
                playbackSpeed = 1f,
                speedCurveId = "normal",
                volume = volume,
                muted = muted,
                seekRequestMs = seekRequestMs,
                onSeekConsumed = onSeekConsumed,
                onPositionChanged = { ms, _ -> onPositionChanged(ms) },
                onError = onError,
                restartSignal = restartSignal,
                modifier = modifier,
            )
        }
        else -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .background(Color(0xFF0B1019))
                    .padding(20.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        tint = LuminousTeal,
                        modifier = Modifier.size(40.dp),
                    )
                    Text(
                        text = "Upload a Downloaded Video",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Pick any clip from your Gallery or Downloads folder, then hit Record to react live while it plays.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onPickGallery,
                            colors = ButtonDefaults.buttonColors(containerColor = LuminousTeal, contentColor = StudioVoid),
                            modifier = Modifier.testTag("react_empty_gallery_button"),
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Gallery")
                        }
                        OutlinedButton(
                            onClick = onPickFiles,
                            modifier = Modifier.testTag("react_empty_files_button"),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp), tint = AmberGold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Downloads", color = AmberGold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReactorCameraTile(
    hasPermission: Boolean,
    useFrontCamera: Boolean,
    cameraError: String?,
    onCameraError: (String) -> Unit,
    onVideoCaptureReady: (VideoCapture<Recorder>?) -> Unit,
    onRequestPermission: () -> Unit,
) {
    if (hasPermission && cameraError == null) {
        ReactCameraRecorderSurface(
            useFrontCamera = useFrontCamera,
            onVideoCaptureReady = onVideoCaptureReady,
            onCameraError = onCameraError,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(StudioSurfaceRaised)
                .padding(10.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = stringResource(R.string.cd_camera_preview),
                    tint = LuminousTeal,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = cameraError ?: "Facecam",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
                if (!hasPermission) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = onRequestPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LuminousTeal,
                            contentColor = StudioVoid,
                        ),
                    ) {
                        Text("Enable", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
