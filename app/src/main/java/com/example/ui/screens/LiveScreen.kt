package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.LiveBroadcastEngine
import com.example.data.LiveCatalog
import com.example.data.LiveChatMessage
import com.example.data.LiveConnectionStatus
import com.example.data.LiveDestinationConfig
import com.example.data.LiveDestinationStore
import com.example.data.MediaUtils
import com.example.data.UiState
import com.example.ui.components.LiveCameraEncoderSurface
import com.example.ui.components.StatusPill
import com.example.ui.components.platformColorByCode
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.InstagramMagenta
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.LuminousTeal
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceRaised
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.YouTubeRed
import java.util.Locale
import kotlin.math.sin

private fun destinationBrandColor(id: String): Color = when (id.lowercase()) {
    "youtube" -> YouTubeRed
    "tiktok" -> TikTokCyan
    "instagram" -> InstagramMagenta
    "facebook" -> Color(0xFF1877F2)
    "twitch" -> Color(0xFF9146FF)
    else -> LuminousTeal
}

private fun formatBitrate(kbps: Int): String = when {
    kbps >= 1000 -> String.format(Locale.US, "%.1f Mbps", kbps / 1000f)
    kbps > 0 -> "$kbps kbps"
    else -> "0 kbps"
}

@Composable
fun LiveScreen(
    userDisplayName: String,
    messagesState: UiState<List<LiveChatMessage>>,
    onSendMessage: (senderName: String, platform: String, text: String) -> Unit,
    onTogglePin: (messageId: String, pinned: Boolean) -> Unit,
    onSaveLiveSession: (title: String, peakViewers: Long, likes: Long, chatCount: Long) -> Unit,
    onNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val store = remember(context) { LiveDestinationStore(context) }
    val engine = remember(context) { LiveBroadcastEngine(context) }
    val telemetry by engine.telemetry.collectAsStateWithLifecycle()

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
    var torchEnabled by remember { mutableStateOf(false) }
    var micMuted by remember { mutableStateOf(false) }

    var destinations by remember { mutableStateOf(store.loadDestinations()) }
    var streamTitle by remember { mutableStateOf(store.loadStreamTitle()) }
    var qualityId by remember { mutableStateOf(store.loadQualityId()) }
    var saveBackup by remember { mutableStateOf(store.loadBackupEnabled()) }

    var isBroadcasting by remember { mutableStateOf(false) }
    var pendingAutoStart by remember { mutableStateOf(false) }
    var showDestinationsDialog by remember { mutableStateOf(false) }
    var showNoKeyPrompt by remember { mutableStateOf(false) }
    var showTitleDialog by remember { mutableStateOf(false) }

    var showChatOverlay by remember { mutableStateOf(true) }
    var draftChat by remember { mutableStateOf("") }
    var heartBurst by remember { mutableIntStateOf(0) }
    var sessionLikes by remember { mutableLongStateOf(0L) }
    var chatFilter by remember { mutableStateOf("ALL") }

    val listState = rememberLazyListState()
    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }

    val persistSettings: (List<LiveDestinationConfig>, String, String, Boolean) -> Unit = { dests, title, qId, backup ->
        store.saveAll(dests, title, qId, backup)
    }

    val startBroadcastNow: (Boolean) -> Unit = { backupOnly ->
        val preset = LiveCatalog.qualityById(qualityId)
        val targets = if (backupOnly) {
            destinations.map { it.copy(enabled = false) }
        } else {
            destinations
        }
        sessionLikes = 0L
        engine.micMuted = micMuted
        engine.useFrontCamera = useFrontCamera
        isBroadcasting = true
        engine.start(
            destinations = targets,
            preset = preset,
            recordBackupMp4 = saveBackup || backupOnly,
            frontCamera = useFrontCamera,
            onStatusEvent = { msg -> mainHandler.post { onNotice(msg) } },
        )
        if (backupOnly) {
            onNotice("Live backup recording started (${preset.label}). Add stream keys anytime to simulcast.")
        } else {
            val count = targets.count { it.enabled && it.hasValidEndpoint() }
            onNotice("Connecting live to $count platform(s) at ${preset.label}...")
        }
    }

    val stopBroadcastNow: () -> Unit = {
        val activeCount = destinations.count { it.enabled && it.hasValidEndpoint() }.coerceAtLeast(1)
        val elapsedSec = (telemetry.elapsedMs / 1000L).coerceAtLeast(1L)
        val savedPath = engine.stop()
        isBroadcasting = false
        val allCount = (messagesState as? UiState.Success)?.data?.size?.toLong() ?: 0L
        onSaveLiveSession(
            streamTitle,
            elapsedSec * activeCount,
            sessionLikes,
            allCount,
        )
        if (!savedPath.isNullOrBlank()) {
            onNotice("Broadcast ended & backup saved to Movies/FrameCut.")
        } else {
            onNotice("Broadcast ended & session analytics saved.")
        }
    }

    val attemptGoLive: () -> Unit = {
        val enabled = destinations.filter { it.enabled }
        if (enabled.isEmpty()) {
            showDestinationsDialog = true
            onNotice("Enable a platform and add its stream key to go live.")
        } else if (!hasCameraPermission || !hasAudioPermission) {
            pendingAutoStart = true
            // Permission launcher triggered via lambda below
        } else {
            val valid = enabled.filter { it.hasValidEndpoint() }
            if (valid.isEmpty()) {
                showNoKeyPrompt = true
            } else {
                startBroadcastNow(false)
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
        if (camOk) cameraError = null
        if (pendingAutoStart) {
            pendingAutoStart = false
            if (camOk && audOk) {
                val valid = destinations.filter { it.enabled && it.hasValidEndpoint() }
                if (valid.isEmpty()) {
                    showNoKeyPrompt = true
                } else {
                    startBroadcastNow(false)
                }
            } else {
                onNotice("Camera and microphone permissions are required to broadcast live.")
            }
        }
    }

    LaunchedEffect(micMuted) {
        engine.micMuted = micMuted
    }
    LaunchedEffect(useFrontCamera) {
        engine.useFrontCamera = useFrontCamera
        if (useFrontCamera && torchEnabled) torchEnabled = false
    }

    DisposableEffect(engine) {
        onDispose {
            if (engine.isRunning()) {
                engine.stop()
            }
        }
    }

    val allMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    val filteredMessages = remember(allMessages, chatFilter) {
        if (chatFilter == "ALL") allMessages
        else allMessages.filter { it.platform.equals(chatFilter, ignoreCase = true) }
    }
    val pinnedMessage = remember(allMessages) { allMessages.lastOrNull { it.pinned } }

    LaunchedEffect(filteredMessages.size) {
        if (filteredMessages.isNotEmpty()) {
            listState.animateScrollToItem(filteredMessages.lastIndex)
        }
    }

    val pulseAlpha by rememberInfiniteTransition(label = "livePulse").animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseAlpha",
    )

    val previewBackdrop = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_sample_live_stage)
    } else null

    val heartAnimProgress by rememberInfiniteTransition(label = "hearts").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "heartFloat",
    )

    val enabledDestinations = destinations.filter { it.enabled }
    val readyDestinations = enabledDestinations.filter { it.hasValidEndpoint() }
    val liveDestinationsCount = telemetry.destinationStates.values.count { it.status == LiveConnectionStatus.LIVE }
    val isLiveNow = isBroadcasting && telemetry.isStreaming
    val isConnectingNow = isBroadcasting && !telemetry.isStreaming

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioVoid),
    ) {
        // Real Live Camera Preview ALWAYS visible in both Standby and Live
        if (hasCameraPermission && cameraError == null) {
            LiveCameraEncoderSurface(
                useFrontCamera = useFrontCamera,
                torchEnabled = torchEnabled,
                onFrame = { proxy -> engine.onCameraFrame(proxy) },
                onCameraError = { err -> cameraError = err },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            AsyncImage(
                model = R.drawable.img_sample_live_stage,
                contentDescription = "Live broadcast backdrop",
                placeholder = previewBackdrop,
                error = previewBackdrop,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // Clear CTA to enable real camera preview when permission isn't granted yet
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(StudioVoid.copy(alpha = 0.45f)),
            ) {
                Surface(
                    color = StudioSurface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .padding(horizontal = 28.dp)
                        .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(16.dp)),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(18.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = null,
                            tint = LuminousTeal,
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            text = cameraError ?: "Enable Camera & Mic for Real Live Video",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                        )
                        Button(
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = LuminousTeal, contentColor = StudioVoid),
                            modifier = Modifier.testTag("live_enable_camera_button"),
                        ) {
                            Text("Enable Camera & Mic", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Gradient readability scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to StudioVoid.copy(alpha = 0.78f),
                        0.32f to StudioVoid.copy(alpha = 0.14f),
                        0.68f to StudioVoid.copy(alpha = 0.72f),
                        1f to StudioVoid.copy(alpha = 0.96f),
                    )
                )
        )

        // Floating reaction hearts Canvas
        if (heartBurst > 0 || isLiveNow) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseCount = if (heartBurst > 0) 6 else 3
                for (i in 0 until baseCount) {
                    val phase = (heartAnimProgress + i * 0.19f) % 1f
                    val x = size.width - 48f - (sin(phase * 6.28f + i) * 32f)
                    val y = size.height * (0.72f - phase * 0.45f)
                    val color = if (i % 2 == 0) LivePulseRed else LuminousTeal
                    drawCircle(
                        color = color.copy(alpha = (1f - phase) * 0.8f),
                        radius = 10f + (i % 3) * 3f,
                        center = Offset(x, y),
                    )
                }
            }
        }

        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            // Top Telemetry, Title & Multi-Platform Destinations
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(modifier = Modifier.alpha(if (isLiveNow || isConnectingNow) pulseAlpha else 1f)) {
                            StatusPill(
                                label = when {
                                    isLiveNow -> "LIVE ${MediaUtils.formatTimecode(telemetry.elapsedMs).take(5)}"
                                    isConnectingNow -> "CONNECTING…"
                                    else -> "STANDBY"
                                },
                                color = when {
                                    isLiveNow -> LivePulseRed
                                    isConnectingNow -> AmberGold
                                    else -> LuminousTeal
                                },
                                icon = Icons.Rounded.Sensors,
                            )
                        }
                        Surface(
                            color = StudioVoid.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = "Stream telemetry",
                                    tint = if (isLiveNow) LuminousTeal else TextSecondary,
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isBroadcasting) {
                                        "${formatBitrate(telemetry.bitrateKbps)} · ${telemetry.currentFps}fps"
                                    } else {
                                        "${readyDestinations.size}/${enabledDestinations.size} Ready · ${LiveCatalog.qualityById(qualityId).id}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showDestinationsDialog = true },
                            modifier = Modifier.testTag("live_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Configure stream keys & RTMP destinations",
                                tint = AmberGold,
                            )
                        }
                        IconButton(
                            onClick = { showChatOverlay = !showChatOverlay },
                            modifier = Modifier.testTag("toggle_live_chat_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                contentDescription = "Toggle chat overlay",
                                tint = if (showChatOverlay) LuminousTeal else TextSecondary,
                            )
                        }
                    }
                }

                // Editable Stream Title chip + Live Mic VU Meter
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        color = StudioVoid.copy(alpha = 0.68f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .border(1.dp, StudioSurfaceBorder.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showTitleDialog = true }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("live_title_chip"),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit stream title",
                                tint = TextSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = streamTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Live Mic VU Level Meter
                    Surface(
                        color = StudioVoid.copy(alpha = 0.68f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .width(86.dp)
                            .height(34.dp)
                            .border(1.dp, StudioSurfaceBorder.copy(alpha = 0.6f), RoundedCornerShape(8.dp)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        ) {
                            Icon(
                                imageVector = if (micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = "Mic level",
                                tint = if (micMuted) ElectricCoral else LuminousTeal,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.White.copy(alpha = 0.14f)),
                            ) {
                                val meterFrac = if (micMuted) 0f else telemetry.audioLevel.coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(meterFrac)
                                        .background(
                                            when {
                                                meterFrac > 0.85f -> LivePulseRed
                                                meterFrac > 0.55f -> AmberGold
                                                else -> LuminousTeal
                                            }
                                        ),
                                )
                            }
                        }
                    }
                }

                // 6-Platform Simultaneous Broadcast Row with Real Status Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    destinations.forEach { dest ->
                        val destState = telemetry.destinationStates[dest.id]
                        BroadcastTargetChip(
                            dest = dest,
                            status = destState?.status ?: LiveConnectionStatus.OFFLINE,
                            onToggle = {
                                if (isBroadcasting) {
                                    showDestinationsDialog = true
                                    return@BroadcastTargetChip
                                }
                                val updated = destinations.map {
                                    if (it.id == dest.id) it.copy(enabled = !it.enabled) else it
                                }
                                destinations = updated
                                persistSettings(updated, streamTitle, qualityId, saveBackup)
                                if (!dest.enabled && !dest.hasValidEndpoint()) {
                                    showDestinationsDialog = true
                                }
                            },
                        )
                    }
                }

                // Live Error/Status strip if any destination reported an issue
                val failedDests = telemetry.destinationStates.filter { it.value.status == LiveConnectionStatus.ERROR }
                if (failedDests.isNotEmpty()) {
                    val firstId = failedDests.keys.first()
                    val firstLabel = destinations.firstOrNull { it.id == firstId }?.label ?: firstId
                    val firstMsg = failedDests[firstId]?.message.orEmpty()
                    Surface(
                        color = LivePulseRed.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, LivePulseRed.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                            .clickable { showDestinationsDialog = true },
                    ) {
                        Text(
                            text = "$firstLabel: $firstMsg · Tap to edit key",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }

                // Pinned Message Banner
                if (pinnedMessage != null) {
                    Surface(
                        color = AmberGold.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, AmberGold.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Pinned",
                                tint = AmberGold,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${pinnedMessage.senderName}: ${pinnedMessage.text}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // Bottom Chat Overlay, Studio Control Bar & Go Live CTA
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                if (showChatOverlay) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        listOf("ALL", "HOST", "YOUTUBE", "TIKTOK", "INSTAGRAM").forEach { code ->
                            val short = when (code) {
                                "YOUTUBE" -> "YT"
                                "TIKTOK" -> "TT"
                                "INSTAGRAM" -> "IG"
                                else -> code
                            }
                            FilterChip(
                                selected = chatFilter == code,
                                onClick = { chatFilter = code },
                                label = { Text(short, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = platformColorByCode(code).copy(alpha = 0.25f),
                                    selectedLabelColor = platformColorByCode(code),
                                ),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp),
                    ) {
                        if (filteredMessages.isEmpty()) {
                            Surface(
                                color = StudioVoid.copy(alpha = 0.58f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.align(Alignment.BottomStart),
                            ) {
                                Text(
                                    text = "Multi-platform live chat overlay. Tap any bubble to pin on screen.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                contentPadding = PaddingValues(vertical = 2.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(filteredMessages, key = { it.id }) { msg ->
                                    LiveChatBubble(
                                        message = msg,
                                        onTogglePin = { onTogglePin(msg.id, !msg.pinned) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Studio Quick Controls Row (Mic, Torch, Quality, Backup, Flip, Share)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                micMuted = !micMuted
                                onNotice(if (micMuted) "Microphone muted" else "Microphone live")
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (micMuted) ElectricCoral.copy(alpha = 0.25f) else StudioVoid.copy(alpha = 0.7f))
                                .testTag("live_mic_mute_button"),
                        ) {
                            Icon(
                                imageVector = if (micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = if (micMuted) "Unmute microphone" else "Mute microphone",
                                tint = if (micMuted) ElectricCoral else TextPrimary,
                            )
                        }
                        IconButton(
                            onClick = {
                                if (useFrontCamera) {
                                    onNotice("Switch to back camera to use torch light.")
                                } else {
                                    torchEnabled = !torchEnabled
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (torchEnabled) AmberGold.copy(alpha = 0.25f) else StudioVoid.copy(alpha = 0.7f))
                                .testTag("live_torch_button"),
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                contentDescription = "Toggle camera flash light",
                                tint = if (torchEnabled) AmberGold else TextPrimary,
                            )
                        }
                        IconButton(
                            onClick = { useFrontCamera = !useFrontCamera },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(StudioVoid.copy(alpha = 0.7f))
                                .testTag("live_flip_camera_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cameraswitch,
                                contentDescription = stringResource(R.string.cd_flip_camera),
                                tint = TextPrimary,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Quality preset cycle chip
                        Surface(
                            color = StudioVoid.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .border(1.dp, LuminousTeal.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !isBroadcasting) {
                                    val ids = LiveCatalog.qualityPresets.map { it.id }
                                    val next = ids[(ids.indexOf(qualityId) + 1) % ids.size]
                                    qualityId = next
                                    persistSettings(destinations, streamTitle, next, saveBackup)
                                    onNotice("Stream quality: ${LiveCatalog.qualityById(next).label}")
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("live_quality_chip"),
                        ) {
                            Text(
                                text = LiveCatalog.qualityById(qualityId).id,
                                style = MaterialTheme.typography.labelSmall,
                                color = LuminousTeal,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        // Local backup toggle
                        IconButton(
                            onClick = {
                                if (!isBroadcasting) {
                                    saveBackup = !saveBackup
                                    persistSettings(destinations, streamTitle, qualityId, saveBackup)
                                    onNotice(if (saveBackup) "Local MP4 backup ON" else "Local MP4 backup OFF")
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (saveBackup) LuminousTeal.copy(alpha = 0.22f) else StudioVoid.copy(alpha = 0.7f))
                                .testTag("live_backup_toggle"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = "Toggle local MP4 live backup",
                                tint = if (saveBackup) LuminousTeal else TextSecondary,
                            )
                        }
                        // Share live announcement
                        IconButton(
                            onClick = {
                                val targetNames = enabledDestinations.joinToString(", ") { it.label }.ifBlank { "FrameCut Live" }
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "I'm going LIVE: \"$streamTitle\" on $targetNames! Watch now.",
                                    )
                                }
                                try {
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Live Stream"))
                                } catch (_: Exception) {
                                    onNotice("Unable to open share sheet.")
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(StudioVoid.copy(alpha = 0.7f))
                                .testTag("live_share_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share live stream announcement",
                                tint = TextPrimary,
                            )
                        }
                    }
                }

                // Host Chat Composer + Reaction Heart Button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = draftChat,
                        onValueChange = { draftChat = it.take(240) },
                        placeholder = { Text("Send live overlay message...") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = StudioSurface.copy(alpha = 0.9f),
                            unfocusedContainerColor = StudioSurface.copy(alpha = 0.78f),
                            focusedBorderColor = LuminousTeal,
                            unfocusedBorderColor = StudioSurfaceBorder,
                        ),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("live_chat_input"),
                    )
                    IconButton(
                        onClick = {
                            if (draftChat.isNotBlank()) {
                                val sender = userDisplayName.substringBefore(' ').ifBlank { "Host" }
                                onSendMessage(sender, "HOST", draftChat)
                                draftChat = ""
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(LuminousTeal)
                            .testTag("live_chat_send_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.cd_send_message),
                            tint = StudioVoid,
                        )
                    }
                    IconButton(
                        onClick = {
                            heartBurst++
                            sessionLikes++
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(LivePulseRed.copy(alpha = 0.22f))
                            .testTag("live_heart_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Send stream heart",
                            tint = LivePulseRed,
                        )
                    }
                }

                // Primary Go Live / End Broadcast CTA
                Button(
                    onClick = {
                        if (isBroadcasting) {
                            stopBroadcastNow()
                        } else if (!hasCameraPermission || !hasAudioPermission) {
                            pendingAutoStart = true
                            permissionLauncher.launch(
                                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                            )
                        } else {
                            attemptGoLive()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isBroadcasting) StudioSurface else LivePulseRed,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("go_live_button"),
                ) {
                    Icon(
                        imageVector = if (isBroadcasting) Icons.Rounded.StopCircle else Icons.Rounded.Sensors,
                        contentDescription = null,
                        tint = if (isBroadcasting) LivePulseRed else Color.White,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isLiveNow -> "End Broadcast (${if (liveDestinationsCount > 0) "$liveDestinationsCount Live" else "Backup"})"
                            isConnectingNow -> "Cancel Connecting..."
                            readyDestinations.isNotEmpty() -> "Go Live Now (${readyDestinations.size} Platform${if (readyDestinations.size > 1) "s" else ""})"
                            else -> "Go Live / Add Stream Keys"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isBroadcasting) LivePulseRed else Color.White,
                    )
                }
            }
        }
    }

    if (showTitleDialog) {
        StreamTitleDialog(
            currentTitle = streamTitle,
            onDismiss = { showTitleDialog = false },
            onSave = { newTitle ->
                streamTitle = newTitle.ifBlank { "Studio Live" }
                persistSettings(destinations, streamTitle, qualityId, saveBackup)
                showTitleDialog = false
            },
        )
    }

    if (showNoKeyPrompt) {
        AlertDialog(
            onDismissRequest = { showNoKeyPrompt = false },
            containerColor = StudioSurfaceRaised,
            title = { Text("Add Platform Stream Key", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "To broadcast live directly to YouTube, TikTok, Instagram, Facebook, or Twitch, enter your platform's RTMP URL and Stream Key. Or record a local live backup MP4 right now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNoKeyPrompt = false
                        showDestinationsDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LuminousTeal, contentColor = StudioVoid),
                    modifier = Modifier.testTag("live_open_keys_dialog_button"),
                ) {
                    Text("Set Stream Keys", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNoKeyPrompt = false
                        startBroadcastNow(true)
                    },
                    modifier = Modifier.testTag("live_backup_only_button"),
                ) {
                    Text("Record Backup Only", color = AmberGold)
                }
            },
        )
    }

    if (showDestinationsDialog) {
        DestinationsConfigDialog(
            destinations = destinations,
            onDismiss = { showDestinationsDialog = false },
            onOpenStudioUrl = { url ->
                if (url.isNotBlank()) {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    } catch (_: Exception) {
                        onNotice("No browser available to open platform live studio.")
                    }
                }
            },
            onSave = { updated ->
                destinations = updated
                persistSettings(updated, streamTitle, qualityId, saveBackup)
                showDestinationsDialog = false
                val ready = updated.count { it.enabled && it.hasValidEndpoint() }
                onNotice("Saved live destinations ($ready ready to broadcast).")
            },
        )
    }
}

@Composable
private fun StreamTitleDialog(
    currentTitle: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember(currentTitle) { mutableStateOf(currentTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceRaised,
        title = { Text("Stream Title", style = MaterialTheme.typography.titleMedium) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(100) },
                label = { Text("Broadcast title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("live_title_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(text.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = LuminousTeal, contentColor = StudioVoid),
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun DestinationsConfigDialog(
    destinations: List<LiveDestinationConfig>,
    onDismiss: () -> Unit,
    onOpenStudioUrl: (String) -> Unit,
    onSave: (List<LiveDestinationConfig>) -> Unit,
) {
    var draft by remember(destinations) { mutableStateOf(destinations) }
    var visibleKeys by remember { mutableStateOf(setOf<String>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceRaised,
        title = {
            Text("RTMP / RTMPS Live Destinations", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    "Stream keys stay privately on your device. Toggle each platform ON to simulcast simultaneously.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                draft.forEach { d ->
                    val accent = destinationBrandColor(d.id)
                    val keyVisible = visibleKeys.contains(d.id)
                    Surface(
                        color = StudioSurface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (d.enabled) accent.copy(alpha = 0.7f) else StudioSurfaceBorder,
                                RoundedCornerShape(12.dp),
                            ),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(accent),
                                    )
                                    Text(d.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                }
                                Switch(
                                    checked = d.enabled,
                                    onCheckedChange = { checked ->
                                        draft = draft.map { if (it.id == d.id) it.copy(enabled = checked) else it }
                                    },
                                    modifier = Modifier.testTag("dest_switch_${d.id}"),
                                )
                            }
                            if (d.enabled) {
                                OutlinedTextField(
                                    value = d.serverUrl,
                                    onValueChange = { url ->
                                        draft = draft.map { if (it.id == d.id) it.copy(serverUrl = url) else it }
                                    },
                                    label = { Text("RTMP / RTMPS Server URL") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("dest_url_${d.id}"),
                                )
                                OutlinedTextField(
                                    value = d.streamKey,
                                    onValueChange = { key ->
                                        draft = draft.map { if (it.id == d.id) it.copy(streamKey = key) else it }
                                    },
                                    label = { Text("Stream Key") },
                                    singleLine = true,
                                    visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(
                                            onClick = {
                                                visibleKeys = if (keyVisible) visibleKeys - d.id else visibleKeys + d.id
                                            },
                                        ) {
                                            Icon(
                                                imageVector = if (keyVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = if (keyVisible) "Hide stream key" else "Show stream key",
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("dest_key_${d.id}"),
                                )
                                if (d.studioUrl.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { onOpenStudioUrl(d.studioUrl) },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Open ${d.label} Studio Key Page")
                                    }
                                }
                                Text(d.hint, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft) },
                colors = ButtonDefaults.buttonColors(containerColor = LuminousTeal, contentColor = StudioVoid),
                modifier = Modifier.testTag("save_live_destinations_button"),
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun BroadcastTargetChip(
    dest: LiveDestinationConfig,
    status: LiveConnectionStatus,
    onToggle: () -> Unit,
) {
    val brand = destinationBrandColor(dest.id)
    val dotColor = when (status) {
        LiveConnectionStatus.LIVE -> LivePulseRed
        LiveConnectionStatus.CONNECTING -> AmberGold
        LiveConnectionStatus.ERROR -> ElectricCoral
        LiveConnectionStatus.OFFLINE -> when {
            dest.enabled && dest.hasValidEndpoint() -> brand
            dest.enabled -> AmberGold
            else -> TextSecondary
        }
    }
    Surface(
        color = if (dest.enabled) brand.copy(alpha = 0.22f) else StudioVoid.copy(alpha = 0.68f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(
                1.dp,
                if (dest.enabled) brand else StudioSurfaceBorder,
                RoundedCornerShape(10.dp),
            )
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("live_target_${dest.id}"),
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = dest.shortTag,
                style = MaterialTheme.typography.labelSmall,
                color = if (dest.enabled) TextPrimary else TextSecondary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun LiveChatBubble(
    message: LiveChatMessage,
    onTogglePin: () -> Unit,
) {
    val badgeColor = platformColorByCode(message.platform)
    Surface(
        color = StudioVoid.copy(alpha = 0.68f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .border(
                1.dp,
                if (message.pinned) AmberGold else StudioSurfaceBorder.copy(alpha = 0.5f),
                RoundedCornerShape(10.dp),
            )
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onTogglePin),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(badgeColor.copy(alpha = 0.25f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = message.platform.take(2),
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "${message.senderName}: ",
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary.copy(alpha = 0.92f),
                modifier = Modifier.weight(1f, fill = false),
            )
            if (message.pinned) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = "Pinned",
                    tint = AmberGold,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}
