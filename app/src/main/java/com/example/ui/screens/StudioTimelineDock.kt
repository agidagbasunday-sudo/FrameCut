package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EditorCatalog
import com.example.data.KeyframePoint
import com.example.data.TimelineClip
import com.example.data.TransitionEngine
import com.example.data.VideoProject
import com.example.ui.theme.AmberGold
import com.example.ui.theme.PrimaryAccent
import com.example.ui.theme.SecondaryAccent
import com.example.ui.theme.StudioDivider
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceRaised
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private val TrackGutterWidth = 34.dp
private val TimelineWellBg = Color(0xFF1A0714)
private val TrackLaneEmpty = Color(0xFF2B0E21)

private val VideoTrackHeight = 58.dp
private val OverlayTrackHeight = 36.dp
private val AudioTrackHeight = 44.dp
private val EffectsTrackHeight = 32.dp
private val CaptionsTrackHeight = 32.dp
private val TrackGap = 6.dp
private val TrailingAddButtonSpace = 56.dp
private val TotalTracksContentHeight = VideoTrackHeight +
    OverlayTrackHeight +
    AudioTrackHeight +
    EffectsTrackHeight +
    CaptionsTrackHeight +
    TrackGap * 4 +
    16.dp

/**
 * CapCut-inspired multi-track editing dock pinned below the video preview.
 * The timeline scrolls independently both vertically (between tracks) and
 * horizontally (across time) so the top bar, preview canvas, transport strip,
 * and bottom category bar remain visible at all times.
 */
@Composable
fun StudioTimelineDock(
    project: VideoProject,
    playheadMs: Long,
    clips: List<TimelineClip>,
    selectedClipIndex: Int,
    selectedBoundaryIndex: Int,
    filmstrip: List<Bitmap>,
    realWaveform: List<Float>,
    onScrub: (Long) -> Unit,
    onSelectBoundary: (Int) -> Unit,
    onAddClip: () -> Unit,
    onOpenTrackCategory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasReal = clips.isNotEmpty()
    val durationMs = if (hasReal) {
        clips.sumOf { it.trimmedDurationMs() }.coerceAtLeast(1000L)
    } else {
        project.durationMs.coerceAtLeast(1000L)
    }
    val safeDur = durationMs.toFloat().coerceAtLeast(1000f)
    val startFrac = if (hasReal) 0f else (project.trimStartMs / safeDur).coerceIn(0f, 0.92f)
    val endFrac = if (hasReal) 1f else (project.trimEndMs / safeDur).coerceIn(startFrac + 0.05f, 1f)
    val playFrac = (playheadMs / safeDur).coerceIn(0f, 1f)
    val clipCount = if (hasReal) clips.size else project.clipCount.toInt().coerceAtLeast(1)

    val imageStrip = remember(filmstrip) { filmstrip.map { it.asImageBitmap() } }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    val hScrollState = rememberScrollState()
    val vScrollState = rememberScrollState()

    val hasLayers = project.textOverlays.isNotEmpty() ||
        project.stickerOverlays.isNotEmpty() ||
        !project.overlayUri.isNullOrBlank()
    val hasEffect = project.effectId != "none" || project.filterId != "original"
    val hasTranscript = !project.transcriptText.isNullOrBlank()

    LaunchedEffect(playheadMs, zoomScale) {
        if (zoomScale > 1f && hScrollState.maxValue > 0) {
            val target = (playFrac * hScrollState.maxValue).roundToInt()
            if (abs(hScrollState.value - target) > 80) {
                hScrollState.scrollTo(target)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(TimelineWellBg),
    ) {
        HorizontalDivider(color = StudioDivider, thickness = 1.dp)

        // Fixed timecode ruler + single compact zoom pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .background(StudioSurface),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(TrackGutterWidth)
                    .fillMaxHeight()
                    .background(StudioSurface)
                    .clickable {
                        zoomScale = when (zoomScale) {
                            1f -> 2f
                            2f -> 4f
                            else -> 1f
                        }
                    }
                    .testTag("timeline_zoom_cycle_button"),
            ) {
                Text(
                    text = "${zoomScale.toInt()}×",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (zoomScale > 1f) SecondaryAccent else TextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                val contentWidth = maxWidth * zoomScale
                val density = LocalDensity.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(hScrollState),
                ) {
                    Canvas(
                        modifier = Modifier
                            .width(contentWidth + TrailingAddButtonSpace)
                            .fillMaxHeight()
                            .pointerInput(durationMs, zoomScale) {
                                detectTapGestures { offset ->
                                    val w = with(density) { contentWidth.toPx() }.coerceAtLeast(1f)
                                    val frac = (offset.x / w).coerceIn(0f, 1f)
                                    onScrub((frac * safeDur).toLong())
                                }
                            }
                            .pointerInput(durationMs, zoomScale) {
                                detectHorizontalDragGestures { change, _ ->
                                    val w = with(density) { contentWidth.toPx() }.coerceAtLeast(1f)
                                    val frac = (change.position.x / w).coerceIn(0f, 1f)
                                    onScrub((frac * safeDur).toLong())
                                }
                            },
                    ) {
                        val w = with(density) { contentWidth.toPx() }.coerceAtLeast(1f)
                        val h = size.height
                        val tickCount = (durationMs / 1000L).coerceIn(4L, 60L).toInt()
                        val majorStep = when {
                            zoomScale >= 4f -> 1
                            tickCount > 24 -> 5
                            tickCount > 12 -> 3
                            else -> 2
                        }
                        for (i in 0..tickCount) {
                            val x = (i.toFloat() / tickCount) * w
                            val isMajor = i % majorStep == 0
                            drawLine(
                                color = if (isMajor) TextTertiary else StudioDivider,
                                start = Offset(x, if (isMajor) h * 0.45f else h * 0.68f),
                                end = Offset(x, h),
                                strokeWidth = if (isMajor) 1.5f else 1f,
                            )
                        }
                        // Playhead cap on ruler
                        val px = playFrac * w
                        val tri = Path().apply {
                            moveTo(px - 6f, h * 0.25f)
                            lineTo(px + 6f, h * 0.25f)
                            lineTo(px, h)
                            close()
                        }
                        drawPath(tri, color = Color.White)
                    }

                    // Minimal numeric timestamps along the ruler
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .width(contentWidth)
                            .align(Alignment.TopStart)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        val stops = if (zoomScale >= 2f) 5 else 4
                        for (i in 0..stops) {
                            val ms = ((i.toFloat() / stops) * durationMs).toLong()
                            val totalSec = ms / 1000L
                            Text(
                                text = String.format(
                                    java.util.Locale.US,
                                    "%02d:%02d",
                                    totalSec / 60L,
                                    totalSec % 60L,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary,
                                fontSize = 9.sp,
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = StudioDivider, thickness = 1.dp)

        // Independently scrollable tracks viewport (vertical + horizontal)
        // Keeps the video preview and toolbar pinned while scrolling tracks!
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp)
                .background(TimelineWellBg),
        ) {
            val availableTrackWidth = (maxWidth - TrackGutterWidth).coerceAtLeast(180.dp)
            val scaledTrackWidth = availableTrackWidth * zoomScale
            val density = LocalDensity.current

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(vScrollState),
            ) {
                // Pinned left track-type icons gutter
                Column(
                    verticalArrangement = Arrangement.spacedBy(TrackGap),
                    modifier = Modifier
                        .width(TrackGutterWidth)
                        .background(StudioSurface)
                        .padding(vertical = 8.dp),
                ) {
                    TrackGutterIcon(
                        icon = Icons.Rounded.Videocam,
                        contentDescription = "Video track",
                        tint = TextPrimary,
                        height = VideoTrackHeight,
                        onClick = { onOpenTrackCategory("EDIT") },
                    )
                    TrackGutterIcon(
                        icon = Icons.Rounded.TextFields,
                        contentDescription = "Text and overlays track",
                        tint = if (hasLayers) PrimaryAccent else TextTertiary,
                        height = OverlayTrackHeight,
                        onClick = { onOpenTrackCategory("TEXT") },
                    )
                    TrackGutterIcon(
                        icon = if (project.muteOriginalAudio) Icons.Rounded.VolumeOff else Icons.Rounded.GraphicEq,
                        contentDescription = "Audio track",
                        tint = if (project.muteOriginalAudio) TextTertiary else SecondaryAccent,
                        height = AudioTrackHeight,
                        onClick = { onOpenTrackCategory("AUDIO") },
                    )
                    TrackGutterIcon(
                        icon = Icons.Rounded.AutoAwesome,
                        contentDescription = "Effects and filters track",
                        tint = if (hasEffect) PrimaryAccent else TextTertiary,
                        height = EffectsTrackHeight,
                        onClick = { onOpenTrackCategory("LOOKS") },
                    )
                    TrackGutterIcon(
                        icon = Icons.Rounded.Subtitles,
                        contentDescription = "Captions track",
                        tint = if (hasTranscript) AmberGold else TextTertiary,
                        height = CaptionsTrackHeight,
                        onClick = { onOpenTrackCategory("TEXT") },
                    )
                }

                // Horizontally scrollable multi-track lanes + playhead
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(hScrollState),
                ) {
                    Box(
                        modifier = Modifier
                            .width(scaledTrackWidth + TrailingAddButtonSpace)
                            .height(TotalTracksContentHeight)
                            .pointerInput(clips, durationMs, zoomScale) {
                                detectTapGestures { offset ->
                                    val w = with(density) { scaledTrackWidth.toPx() }.coerceAtLeast(1f)
                                    val videoBottomPx = with(density) { (VideoTrackHeight + 8.dp).toPx() }
                                    if (clips.size >= 2 && offset.y <= videoBottomPx) {
                                        val cuts = TransitionEngine.boundaryPositionsMs(clips)
                                        val hitIdx = cuts.indices.firstOrNull { i ->
                                            val cx = (cuts[i] / safeDur) * w
                                            abs(offset.x - cx) <= 28f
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
                                    val w = with(density) { scaledTrackWidth.toPx() }.coerceAtLeast(1f)
                                    val frac = (change.position.x / w).coerceIn(0f, 1f)
                                    onScrub((frac * safeDur).toLong())
                                }
                            },
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(TrackGap),
                            modifier = Modifier
                                .width(scaledTrackWidth + TrailingAddButtonSpace)
                                .padding(vertical = 8.dp),
                        ) {
                            // 1. Video Filmstrip Track + trailing '+' button
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.height(VideoTrackHeight),
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .width(scaledTrackWidth)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(8.dp)),
                                ) {
                                    val w = size.width
                                    val h = size.height

                                    drawRoundRect(
                                        color = TrackLaneEmpty,
                                        size = Size(w, h),
                                        cornerRadius = CornerRadius(12f, 12f),
                                    )

                                    if (imageStrip.isNotEmpty()) {
                                        val tileW = w / imageStrip.size.toFloat()
                                        imageStrip.forEachIndexed { idx, img ->
                                            drawImage(
                                                image = img,
                                                dstOffset = IntOffset((idx * tileW).toInt(), 0),
                                                dstSize = IntSize(tileW.toInt() + 1, h.toInt()),
                                            )
                                        }
                                    }

                                    if (hasReal) {
                                        var cursorX = 0f
                                        clips.forEachIndexed { i, clip ->
                                            val segW = ((clip.trimmedDurationMs() / safeDur) * w).coerceAtLeast(12f)
                                            val isSelected = i == selectedClipIndex
                                            if (imageStrip.isEmpty()) {
                                                drawRoundRect(
                                                    color = StudioSurfaceRaised,
                                                    topLeft = Offset(cursorX + 1f, 0f),
                                                    size = Size((segW - 2f).coerceAtLeast(4f), h),
                                                    cornerRadius = CornerRadius(10f, 10f),
                                                )
                                            }
                                            drawRoundRect(
                                                color = if (isSelected) Color.White else StudioDivider,
                                                topLeft = Offset(cursorX + 1f, 1f),
                                                size = Size((segW - 2f).coerceAtLeast(4f), h - 2f),
                                                cornerRadius = CornerRadius(10f, 10f),
                                                style = Stroke(width = if (isSelected) 4f else 1.5f),
                                            )
                                            // Solid CapCut-style white trim grab handles on selected clip
                                            if (isSelected && segW > 28f) {
                                                drawRoundRect(
                                                    color = Color.White,
                                                    topLeft = Offset(cursorX + 1f, 0f),
                                                    size = Size(10f, h),
                                                    cornerRadius = CornerRadius(6f, 6f),
                                                )
                                                drawRoundRect(
                                                    color = Color.White,
                                                    topLeft = Offset(cursorX + segW - 11f, 0f),
                                                    size = Size(10f, h),
                                                    cornerRadius = CornerRadius(6f, 6f),
                                                )
                                            }
                                            cursorX += segW
                                        }

                                        // Transition badges at clip cut boundaries
                                        if (clips.size >= 2) {
                                            var cutX = 0f
                                            for (i in 0 until clips.lastIndex) {
                                                val segW = ((clips[i].trimmedDurationMs() / safeDur) * w).coerceAtLeast(12f)
                                                cutX += segW
                                                val tid = TransitionEngine.effectiveTransitionId(clips[i], project.transitionId)
                                                val isSelBoundary = i == selectedBoundaryIndex
                                                val hasTrans = tid != "cut"
                                                val badgeSize = 22f
                                                drawRoundRect(
                                                    color = when {
                                                        isSelBoundary -> AmberGold
                                                        hasTrans -> Color.White
                                                        else -> StudioSurfaceRaised
                                                    },
                                                    topLeft = Offset(cutX - badgeSize / 2f, (h - badgeSize) / 2f),
                                                    size = Size(badgeSize, badgeSize),
                                                    cornerRadius = CornerRadius(6f, 6f),
                                                )
                                                val half = 5f
                                                val cx = cutX
                                                val cy = h / 2f
                                                val diamond = Path().apply {
                                                    moveTo(cx, cy - half)
                                                    lineTo(cx + half, cy)
                                                    lineTo(cx, cy + half)
                                                    lineTo(cx - half, cy)
                                                    close()
                                                }
                                                drawPath(
                                                    diamond,
                                                    color = if (hasTrans || isSelBoundary) StudioVoid else TextSecondary,
                                                )
                                            }
                                        }
                                    } else {
                                        val segCount = clipCount.coerceIn(1, 10)
                                        val segW = (w - (segCount - 1) * 4f) / segCount
                                        for (i in 0 until segCount) {
                                            val sx = i * (segW + 4f)
                                            drawRoundRect(
                                                color = StudioSurfaceRaised,
                                                topLeft = Offset(sx, 0f),
                                                size = Size(segW, h),
                                                cornerRadius = CornerRadius(10f, 10f),
                                            )
                                            drawRoundRect(
                                                color = StudioDivider,
                                                topLeft = Offset(sx, 0f),
                                                size = Size(segW, h),
                                                cornerRadius = CornerRadius(10f, 10f),
                                                style = Stroke(width = 1.5f),
                                            )
                                        }
                                        val tx = startFrac * w
                                        val tw = ((endFrac - startFrac) * w).coerceAtLeast(18f)
                                        drawRoundRect(
                                            color = PrimaryAccent.copy(alpha = 0.2f),
                                            topLeft = Offset(tx, 0f),
                                            size = Size(tw, h),
                                            cornerRadius = CornerRadius(10f, 10f),
                                        )
                                        drawRoundRect(
                                            color = Color.White,
                                            topLeft = Offset(tx, 0f),
                                            size = Size(8f, h),
                                            cornerRadius = CornerRadius(4f, 4f),
                                        )
                                        drawRoundRect(
                                            color = Color.White,
                                            topLeft = Offset((tx + tw - 8f).coerceAtLeast(0f), 0f),
                                            size = Size(8f, h),
                                            cornerRadius = CornerRadius(4f, 4f),
                                        )
                                    }

                                    // Keyframe diamonds
                                    project.keyframes.forEach { kf: KeyframePoint ->
                                        val kx = kf.timeFrac.toFloat().coerceIn(0f, 1f) * w
                                        val ky = h / 2f
                                        val d = Path().apply {
                                            moveTo(kx, ky - 7f)
                                            lineTo(kx + 7f, ky)
                                            lineTo(kx, ky + 7f)
                                            lineTo(kx - 7f, ky)
                                            close()
                                        }
                                        drawPath(d, color = AmberGold)
                                    }
                                }

                                // Trailing '+' add-clip button right at the end of the video track
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .padding(start = 6.dp)
                                        .minimumInteractiveComponentSize()
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White)
                                        .clickable(onClick = onAddClip)
                                        .testTag("timeline_add_clip_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add video clip",
                                        tint = StudioVoid,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }

                            // 2. Text / Stickers / Overlay Track
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .width(scaledTrackWidth)
                                    .height(OverlayTrackHeight)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        if (hasLayers) PrimaryAccent.copy(alpha = 0.24f) else TrackLaneEmpty
                                    )
                                    .border(
                                        1.dp,
                                        if (hasLayers) PrimaryAccent.copy(alpha = 0.55f) else Color.Transparent,
                                        RoundedCornerShape(7.dp),
                                    )
                                    .clickable { onOpenTrackCategory("TEXT") }
                                    .padding(horizontal = 10.dp),
                            ) {
                                Text(
                                    text = when {
                                        project.textOverlays.isNotEmpty() ->
                                            "${project.textOverlays.size} text layer${if (project.textOverlays.size == 1) "" else "s"}"
                                        project.stickerOverlays.isNotEmpty() ->
                                            "${project.stickerOverlays.size} sticker${if (project.stickerOverlays.size == 1) "" else "s"}"
                                        !project.overlayUri.isNullOrBlank() -> "Overlay active"
                                        else -> "Tap to add text"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasLayers) TextPrimary else TextTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            // 3. Audio Waveform Track
                            Box(
                                modifier = Modifier
                                    .width(scaledTrackWidth)
                                    .height(AudioTrackHeight)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(TrackLaneEmpty)
                                    .clickable { onOpenTrackCategory("AUDIO") },
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height
                                    val bars = if (realWaveform.isNotEmpty()) realWaveform.size else 52
                                    val barStep = w / bars
                                    for (b in 0 until bars) {
                                        val normAmp = if (realWaveform.isNotEmpty()) {
                                            realWaveform[b].coerceIn(0.08f, 1f)
                                        } else {
                                            (0.22f + 0.62f * abs(sin(b * 0.68f)))
                                        }
                                        val amp = normAmp * (h * 0.72f)
                                        val bx = b * barStep + barStep * 0.25f
                                        val inRange = (b.toFloat() / bars) in startFrac..endFrac
                                        val barColor = when {
                                            project.muteOriginalAudio -> Color(0xFF343647)
                                            inRange -> SecondaryAccent.copy(alpha = 0.85f)
                                            else -> Color(0xFF2B2E3E)
                                        }
                                        drawRoundRect(
                                            color = barColor,
                                            topLeft = Offset(bx, (h - amp) / 2f),
                                            size = Size((barStep * 0.52f).coerceAtLeast(2f), amp),
                                            cornerRadius = CornerRadius(2f, 2f),
                                        )
                                        if (project.beatMarkersEnabled && b % 6 == 0 && inRange) {
                                            drawCircle(
                                                color = AmberGold,
                                                radius = 3f,
                                                center = Offset(bx + barStep * 0.25f, h - 4f),
                                            )
                                        }
                                    }
                                }
                                if (!project.audioTrackLabel.isNullOrBlank()) {
                                    Text(
                                        text = project.audioTrackLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary,
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }

                            // 4. Effects & Filter Track
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .width(scaledTrackWidth)
                                    .height(EffectsTrackHeight)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        if (hasEffect) PrimaryAccent.copy(alpha = 0.20f) else TrackLaneEmpty
                                    )
                                    .clickable { onOpenTrackCategory("LOOKS") }
                                    .padding(horizontal = 10.dp),
                            ) {
                                Text(
                                    text = when {
                                        project.effectId != "none" ->
                                            "FX · ${EditorCatalog.effectById(project.effectId).label}"
                                        project.filterId != "original" -> "Color grade active"
                                        else -> "Effects & filters"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasEffect) PrimaryAccent else TextTertiary,
                                    maxLines = 1,
                                )
                            }

                            // 5. Captions Track
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .width(scaledTrackWidth)
                                    .height(CaptionsTrackHeight)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        if (hasTranscript) AmberGold.copy(alpha = 0.22f) else TrackLaneEmpty
                                    )
                                    .clickable { onOpenTrackCategory("TEXT") }
                                    .padding(horizontal = 10.dp),
                            ) {
                                Text(
                                    text = if (hasTranscript) "Captions synced" else "Auto captions",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasTranscript) AmberGold else TextTertiary,
                                    maxLines = 1,
                                )
                            }
                        }

                        // Vertical playhead line spanning all tracks inside the scroll view
                        val playheadOffsetPx = with(density) { (scaledTrackWidth * playFrac).roundToPx() }
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(playheadOffsetPx, 0) }
                                .width(2.dp)
                                .height(TotalTracksContentHeight)
                                .background(Color.White),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackGutterIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    height: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clickable(onClick = onClick),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
    }
}
