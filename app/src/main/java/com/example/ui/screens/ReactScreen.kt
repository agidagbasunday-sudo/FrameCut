package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.MediaUtils
import com.example.data.ReactLayout
import com.example.data.StudioCatalog
import com.example.data.VideoProject
import com.example.ui.components.CameraPreviewSurface
import com.example.ui.components.FrameCutPosterImage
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
import kotlin.math.roundToInt

@Composable
fun ReactScreen(
    activeProject: VideoProject?,
    onSaveReactionToEditor: (title: String, sourceUri: String?, durationMs: Long) -> Unit,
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
    var cameraError by remember { mutableStateOf<String?>(null) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var micMuted by remember { mutableStateOf(false) }
    var layoutMode by remember { mutableStateOf(ReactLayout.BUBBLE_PIP) }
    var isRecording by remember { mutableStateOf(false) }
    var recordedMs by remember { mutableLongStateOf(0L) }
    var activeSticker by remember { mutableStateOf<String?>(null) }
    var pickedUri by remember(activeProject?.id, activeProject?.sourceUri) {
        mutableStateOf(activeProject?.sourceUri)
    }
    var pipOffsetX by remember { mutableFloatStateOf(0f) }
    var pipOffsetY by remember { mutableFloatStateOf(0f) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCameraPermission = result[Manifest.permission.CAMERA] == true
        if (!hasCameraPermission) {
            onNotice("Enable camera permission to record live Instant React facecam.")
        }
    }

    val clipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            pickedUri = uri.toString()
            onNotice("Loaded source clip for reaction.")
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

    val sourcePreviewProject = remember(activeProject, pickedUri) {
        (activeProject ?: VideoProject(title = "Viral Clip React", thumbnailKey = "alpine_drone"))
            .copy(sourceUri = pickedUri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioVoid),
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Column {
                Text("INSTANT REACT", style = MaterialTheme.typography.labelSmall, color = ElectricCoral)
                Text(
                    "Clipper Reaction Cam",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isRecording) {
                    StatusPill(
                        label = "REC ${MediaUtils.formatTimecode(recordedMs).take(5)}",
                        color = LivePulseRed,
                    )
                }
                IconButton(
                    onClick = {
                        clipPicker.launch(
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
            }
        }

        // Reaction Stage
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(MaterialTheme.shapes.large)
                .background(Color(0xFF070A0E))
                .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.large),
        ) {
            when (layoutMode) {
                ReactLayout.BUBBLE_PIP -> {
                    FrameCutPosterImage(
                        project = sourcePreviewProject,
                        contentDescription = "Clip being reacted to",
                        modifier = Modifier.fillMaxSize(),
                    )
                    // Draggable facecam bubble
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                            .offset { IntOffset(pipOffsetX.roundToInt(), pipOffsetY.roundToInt()) }
                            .size(width = 112.dp, height = 148.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(2.5.dp, LuminousTeal, RoundedCornerShape(16.dp))
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    pipOffsetX += dragAmount.x
                                    pipOffsetY += dragAmount.y
                                }
                            },
                    ) {
                        ReactorCameraTile(
                            hasPermission = hasCameraPermission,
                            useFrontCamera = useFrontCamera,
                            cameraError = cameraError,
                            onCameraError = { cameraError = it },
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
                            FrameCutPosterImage(
                                project = sourcePreviewProject,
                                contentDescription = "Source clip",
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(ElectricCoral)
                        )
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            ReactorCameraTile(
                                hasPermission = hasCameraPermission,
                                useFrontCamera = useFrontCamera,
                                cameraError = cameraError,
                                onCameraError = { cameraError = it },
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
                            FrameCutPosterImage(
                                project = sourcePreviewProject,
                                contentDescription = "Source clip",
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(2.dp)
                                .background(LuminousTeal)
                        )
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            ReactorCameraTile(
                                hasPermission = hasCameraPermission,
                                useFrontCamera = useFrontCamera,
                                cameraError = cameraError,
                                onCameraError = { cameraError = it },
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

            // Top-left source badge
            Surface(
                color = StudioVoid.copy(alpha = 0.7f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
            ) {
                Text(
                    text = sourcePreviewProject.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        // Reaction Controls Deck
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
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
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Pop Reaction Stickers row
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                            .padding(horizontal = 14.dp, vertical = 8.dp),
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

                // Big Record Reaction Button
                Surface(
                    shape = CircleShape,
                    color = if (isRecording) LivePulseRed else ElectricCoral,
                    modifier = Modifier
                        .size(68.dp)
                        .border(3.dp, TextPrimary.copy(alpha = 0.85f), CircleShape)
                        .clip(CircleShape)
                        .clickable {
                            if (!hasCameraPermission && !isRecording) {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            }
                            if (isRecording) {
                                isRecording = false
                                onNotice("Reaction captured (${MediaUtils.formatTimecode(recordedMs).take(5)}). Tap Save to edit.")
                            } else {
                                recordedMs = 0L
                                isRecording = true
                            }
                        }
                        .testTag("react_record_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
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
                        scope.launch {
                            onSaveReactionToEditor(
                                "React: ${sourcePreviewProject.title}",
                                pickedUri,
                                recordedMs.coerceAtLeast(12000L),
                            )
                        }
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
private fun ReactorCameraTile(
    hasPermission: Boolean,
    useFrontCamera: Boolean,
    cameraError: String?,
    onCameraError: (String) -> Unit,
    onRequestPermission: () -> Unit,
) {
    if (hasPermission && cameraError == null) {
        CameraPreviewSurface(
            useFrontCamera = useFrontCamera,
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
