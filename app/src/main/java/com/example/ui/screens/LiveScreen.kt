package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.LiveChatMessage
import com.example.data.MediaUtils
import com.example.data.PublishPlatform
import com.example.data.UiState
import com.example.ui.components.CameraPreviewSurface
import com.example.ui.components.StatusPill
import com.example.ui.components.platformColor
import com.example.ui.components.platformColorByCode
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.LuminousTeal
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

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
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var isLive by remember { mutableStateOf(false) }
    var liveElapsedMs by remember { mutableLongStateOf(0L) }
    var streamTitle by remember { mutableStateOf("Late Night Edit Session") }
    var ytEnabled by remember { mutableStateOf(true) }
    var ttEnabled by remember { mutableStateOf(true) }
    var igEnabled by remember { mutableStateOf(false) }
    var showChatOverlay by remember { mutableStateOf(true) }
    var draftChat by remember { mutableStateOf("") }
    var heartBurst by remember { mutableIntStateOf(0) }
    var sessionLikes by remember { mutableLongStateOf(0L) }
    var chatFilter by remember { mutableStateOf("ALL") }

    val listState = rememberLazyListState()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCameraPermission = result[Manifest.permission.CAMERA] == true
    }

    LaunchedEffect(isLive) {
        if (!isLive) return@LaunchedEffect
        while (isLive) {
            delay(1000L)
            liveElapsedMs += 1000L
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
            animation = tween(750, easing = LinearEasing),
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

    val activeDestinationsCount = listOf(ytEnabled, ttEnabled, igEnabled).count { it }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioVoid),
    ) {
        // Live Stage Camera or Backdrop
        if (hasCameraPermission && cameraError == null && isLive) {
            CameraPreviewSurface(
                useFrontCamera = useFrontCamera,
                onCameraError = { cameraError = it },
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
        }

        // Gradient readability scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to StudioVoid.copy(alpha = 0.72f),
                        0.38f to StudioVoid.copy(alpha = 0.2f),
                        0.72f to StudioVoid.copy(alpha = 0.76f),
                        1f to StudioVoid.copy(alpha = 0.96f),
                    )
                )
        )

        // Floating reaction hearts Canvas
        if (heartBurst > 0 || isLive) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseCount = if (heartBurst > 0) 6 else 3
                for (i in 0 until baseCount) {
                    val phase = (heartAnimProgress + i * 0.19f) % 1f
                    val x = size.width - 48f - (kotlin.math.sin(phase * 6.28f + i) * 32f)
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
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            // Top Telemetry & Multi-Platform Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(modifier = Modifier.alpha(if (isLive) pulseAlpha else 1f)) {
                            StatusPill(
                                label = if (isLive) "LIVE ${MediaUtils.formatTimecode(liveElapsedMs).take(5)}" else "STANDBY",
                                color = if (isLive) LivePulseRed else AmberGold,
                                icon = Icons.Rounded.Sensors,
                            )
                        }
                        Surface(
                            color = StudioVoid.copy(alpha = 0.68f),
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = "Broadcast destinations",
                                    tint = LuminousTeal,
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "$activeDestinationsCount CH · 6.2 Mbps",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                )
                            }
                        }
                    }

                    Row {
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
                        IconButton(
                            onClick = { useFrontCamera = !useFrontCamera },
                            modifier = Modifier.testTag("live_flip_camera_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cameraswitch,
                                contentDescription = stringResource(R.string.cd_flip_camera),
                                tint = TextPrimary,
                            )
                        }
                    }
                }

                // Multi-Platform Simultaneous Broadcast Toggles
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    BroadcastTargetChip(
                        platform = PublishPlatform.YOUTUBE,
                        enabled = ytEnabled,
                        onToggle = { ytEnabled = !ytEnabled },
                        modifier = Modifier.weight(1f),
                    )
                    BroadcastTargetChip(
                        platform = PublishPlatform.TIKTOK,
                        enabled = ttEnabled,
                        onToggle = { ttEnabled = !ttEnabled },
                        modifier = Modifier.weight(1f),
                    )
                    BroadcastTargetChip(
                        platform = PublishPlatform.INSTAGRAM,
                        enabled = igEnabled,
                        onToggle = { igEnabled = !igEnabled },
                        modifier = Modifier.weight(1f),
                    )
                }

                // Pinned Message Banner
                if (pinnedMessage != null) {
                    Surface(
                        color = AmberGold.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, AmberGold.copy(alpha = 0.6f), RoundedCornerShape(10.dp)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Pinned",
                                tint = AmberGold,
                                modifier = Modifier.size(15.dp),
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

            // Bottom Chat Overlay & Controls
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showChatOverlay) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            .height(175.dp),
                    ) {
                        if (filteredMessages.isEmpty()) {
                            Surface(
                                color = StudioVoid.copy(alpha = 0.58f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.align(Alignment.BottomStart),
                            ) {
                                Text(
                                    text = "Live multi-platform chat overlay. Send a message below or tap any bubble to pin.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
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

                // Primary Go Live / End Stream CTA
                Button(
                    onClick = {
                        if (!isLive) {
                            if (activeDestinationsCount == 0) {
                                onNotice("Select at least one platform to broadcast.")
                                return@Button
                            }
                            if (!hasCameraPermission) {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            }
                            liveElapsedMs = 0L
                            sessionLikes = 0L
                            isLive = true
                            onNotice("Broadcasting live to $activeDestinationsCount platform(s).")
                        } else {
                            isLive = false
                            onSaveLiveSession(
                                streamTitle,
                                (liveElapsedMs / 1000L).coerceAtLeast(1L) * activeDestinationsCount,
                                sessionLikes,
                                allMessages.size.toLong(),
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isLive) StudioSurface else LivePulseRed,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("go_live_button"),
                ) {
                    Icon(
                        imageVector = if (isLive) Icons.Rounded.StopCircle else Icons.Rounded.Sensors,
                        contentDescription = null,
                        tint = if (isLive) LivePulseRed else Color.White,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isLive) "End Stream & Save Analytics" else "Go Live Multi-Platform ($activeDestinationsCount)",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isLive) LivePulseRed else Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun BroadcastTargetChip(
    platform: PublishPlatform,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = platformColor(platform)
    Surface(
        color = if (enabled) color.copy(alpha = 0.22f) else StudioVoid.copy(alpha = 0.65f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .border(
                1.dp,
                if (enabled) color else StudioSurfaceBorder,
                RoundedCornerShape(10.dp),
            )
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 8.dp)
            .testTag("live_target_${platform.name.lowercase()}"),
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (enabled) color else TextSecondary)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = platform.shortTag,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) TextPrimary else TextSecondary,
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
