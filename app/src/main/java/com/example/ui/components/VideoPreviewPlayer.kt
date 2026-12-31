package com.example.ui.components

import android.content.Context
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.os.Build
import android.util.Log
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import com.example.data.AudioDspParams
import com.example.data.AudioDspProcessor
import com.example.data.ChromaKeyGlEffect
import com.example.data.ChromaKeyParams
import com.example.data.EditorCatalog
import com.example.data.PlaybackDiagnosticReport
import com.example.data.TimelineClip
import com.example.data.VideoCodecCompatibility
import com.example.data.VideoTrackInspection
import kotlinx.coroutines.delay

private const val PLAYER_TAG = "FrameCutPlayback"

/**
 * Returns true only when a clip's in/out points actually trim away part of the source video.
 * Skipping [MediaItem.ClippingConfiguration] on full-length clips avoids unnecessary clipping
 * wrappers in ExoPlayer.
 */
fun shouldApplyClipping(clip: TimelineClip): Boolean {
    if (clip.inMs > 0L) return true
    if (clip.sourceDurationMs > 0L && clip.outMs < clip.sourceDurationMs - 50L) return true
    return false
}

@OptIn(UnstableApi::class)
private fun buildRenderersFactory(
    context: Context,
    audioDspParams: AudioDspParams?,
    preferSoftwareVideoDecoder: Boolean,
    enableDecoderFallback: Boolean = true,
): DefaultRenderersFactory {
    val selector = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
        val defaults = MediaCodecSelector.DEFAULT.getDecoderInfos(
            mimeType,
            requiresSecureDecoder,
            requiresTunnelingDecoder,
        )
        if (preferSoftwareVideoDecoder && mimeType.startsWith("video/", ignoreCase = true)) {
            VideoCodecCompatibility.orderSoftwareFirst(defaults) { it.name }
        } else {
            defaults
        }
    }

    val factory = if (audioDspParams != null) {
        object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                ctx: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(ctx)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(AudioDspProcessor(audioDspParams)))
                    .build()
            }
        }
    } else {
        DefaultRenderersFactory(context)
    }

    return factory
        .setEnableDecoderFallback(enableDecoderFallback)
        .setMediaCodecSelector(selector)
}

/**
 * Plays a real multi-clip timeline sequence using Media3 ExoPlayer rendered into a TextureView.
 * TextureView keeps Compose clipping, graphicsLayer grading/transforms, VFX, and draggable
 * text/sticker overlays layered cleanly above the real video frames.
 *
 * Includes:
 * - Decoder fallback (`DefaultRenderersFactory.setEnableDecoderFallback(true)`)
 * - Automatic retry with software video decoder priority (`c2.android.*` / `OMX.google.*`)
 * - Direct `content://` and `file://` URI playback via `MediaItem.fromUri()`
 * - Proper `TextureView.SurfaceTextureListener` attach/detach lifecycle
 * - Full `MediaCodec`/`DecoderInitializationException` diagnostic reporting
 */
@OptIn(UnstableApi::class)
@Composable
fun RealVideoPlayerSurface(
    clips: List<TimelineClip>,
    isPlaying: Boolean,
    playbackSpeed: Float,
    speedCurveId: String,
    volume: Float,
    muted: Boolean,
    seekRequestMs: Long?,
    onSeekConsumed: () -> Unit,
    onPositionChanged: (globalMs: Long, activeClipIndex: Int) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
    onErrorDiagnostic: ((PlaybackDiagnosticReport) -> Unit)? = null,
    onFirstFrameRendered: (() -> Unit)? = null,
    colorMatrixValues: FloatArray? = null,
    blurRadiusPx: Float = 0f,
    restartSignal: Int = 0,
    retrySignal: Int = 0,
    chromaKeyEnabled: Boolean = false,
    chromaKeyParams: ChromaKeyParams? = null,
    chromaKeyBgUri: String? = null,
    audioDspParams: AudioDspParams? = null,
    voiceEffectId: String = "original",
    fadeInSec: Float = 0f,
    fadeOutSec: Float = 0f,
    enableDecoderFallback: Boolean = true,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val sourceUrisKey = remember(clips) {
        clips.joinToString("|") { it.sourceUri }
    }
    val clipKey = remember(clips) {
        clips.joinToString("|") { "${it.id}:${it.sourceUri}:${it.inMs}:${it.outMs}:${it.speed}:${it.muted}" }
    }

    // Automatic fallback flags reset whenever a different video or explicit retry occurs
    var useSoftwareDecoder by remember(sourceUrisKey, retrySignal) { mutableStateOf(false) }
    var disableEffectsForFallback by remember(sourceUrisKey, retrySignal) { mutableStateOf(false) }
    var lastAppliedChromaActive by remember(context, useSoftwareDecoder, retrySignal) { mutableStateOf<Boolean?>(null) }
    var lastLoadedSourceUrisKey by remember(context, useSoftwareDecoder, retrySignal) { mutableStateOf("") }
    var lastInspection by remember(sourceUrisKey) { mutableStateOf<VideoTrackInspection?>(null) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    var lastRenderEffectKey by remember { mutableStateOf("") }

    // Inspect the active video track asynchronously so diagnostics report exact codec/profile
    LaunchedEffect(sourceUrisKey) {
        val firstUri = clips.firstOrNull()?.sourceUri
        lastInspection = if (!firstUri.isNullOrBlank()) {
            VideoCodecCompatibility.inspectMedia(context, firstUri)
        } else {
            null
        }
    }

    val exoPlayer = remember(context, useSoftwareDecoder, retrySignal, enableDecoderFallback) {
        Log.i(
            PLAYER_TAG,
            "Creating ExoPlayer (decoderFallback=$enableDecoderFallback, preferSoftware=$useSoftwareDecoder)",
        )
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 1500,
                /* maxBufferMs = */ 5000,
                /* bufferForPlaybackMs = */ 250,
                /* bufferForPlaybackAfterRebufferMs = */ 500,
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        ExoPlayer.Builder(
            context,
            buildRenderersFactory(
                context = context,
                audioDspParams = audioDspParams,
                preferSoftwareVideoDecoder = useSoftwareDecoder,
                enableDecoderFallback = enableDecoderFallback,
            ),
        )
            .setLoadControl(loadControl)
            .build().apply {
                repeatMode = Player.REPEAT_MODE_ALL
                playWhenReady = false
                videoScalingMode = androidx.media3.common.C.VIDEO_SCALING_MODE_SCALE_TO_FIT
                setSeekParameters(SeekParameters.CLOSEST_SYNC)
            }
    }

    val currentPlayer by rememberUpdatedState(exoPlayer)
    val currentIsPlaying by rememberUpdatedState(isPlaying)

    // Switch between CLOSEST_SYNC for instant timeline scrubbing and EXACT when active playback starts
    LaunchedEffect(exoPlayer, isPlaying) {
        exoPlayer.setSeekParameters(
            if (isPlaying) SeekParameters.EXACT else SeekParameters.CLOSEST_SYNC
        )
    }

    // Re-attach an already-available TextureView surface when ExoPlayer is rebuilt for software fallback
    LaunchedEffect(exoPlayer, textureViewRef) {
        val tv = textureViewRef ?: return@LaunchedEffect
        if (tv.isAvailable) {
            exoPlayer.setVideoTextureView(tv)
        }
    }

    // Pause cleanly when the host Activity/Lifecycle pauses without releasing the player prematurely
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    exoPlayer.pause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (currentIsPlaying) exoPlayer.play()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val clipOffsets = remember(clips) {
        var acc = 0L
        clips.map { c ->
            val start = acc
            acc += c.trimmedDurationMs()
            start
        }
    }
    val totalDurationMs = remember(clips) {
        clips.sumOf { it.trimmedDurationMs() }.coerceAtLeast(300L)
    }

    LaunchedEffect(exoPlayer, clipKey) {
        if (clips.isEmpty()) {
            exoPlayer.clearMediaItems()
            lastLoadedSourceUrisKey = ""
            return@LaunchedEffect
        }
        val items = clips.mapNotNull { clip ->
            val uri = VideoCodecCompatibility.parseMediaUri(clip.sourceUri) ?: return@mapNotNull null
            if (shouldApplyClipping(clip)) {
                val safeEnd = clip.outMs.coerceAtLeast(clip.inMs + 200L)
                MediaItem.Builder()
                    .setMediaId(clip.id)
                    .setUri(uri)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clip.inMs.coerceAtLeast(0L))
                            .setEndPositionMs(safeEnd)
                            .build()
                    )
                    .build()
            } else {
                // Direct MediaItem.fromUri() preserves original content:// and file:// URIs verbatim
                MediaItem.fromUri(uri).buildUpon().setMediaId(clip.id).build()
            }
        }
        if (items.isNotEmpty()) {
            val isSameSource = lastLoadedSourceUrisKey == sourceUrisKey && lastLoadedSourceUrisKey.isNotEmpty()
            if (isSameSource) {
                val prevIdx = exoPlayer.currentMediaItemIndex.coerceIn(0, items.lastIndex)
                val prevPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                exoPlayer.setMediaItems(items, prevIdx, prevPos)
            } else {
                exoPlayer.setMediaItems(items, /* resetPosition= */ true)
                exoPlayer.seekTo(0, 0L)
                lastLoadedSourceUrisKey = sourceUrisKey
            }
            exoPlayer.prepare()
            exoPlayer.playWhenReady = isPlaying
            Log.i(
                PLAYER_TAG,
                "Prepared ${items.size} media item(s) sameSource=$isSameSource firstUri=${clips.first().sourceUri}",
            )
        }
    }

    LaunchedEffect(exoPlayer, restartSignal) {
        if (restartSignal > 0 && clips.isNotEmpty()) {
            exoPlayer.seekTo(0, 0L)
        }
    }

    // Only apply / clear GL VideoEffects when Chroma Key actually toggles so we never
    // race a second prepare() against initial decoder setup when Chroma Key is OFF.
    LaunchedEffect(exoPlayer, chromaKeyEnabled, chromaKeyBgUri, chromaKeyParams, disableEffectsForFallback) {
        val wantChroma = chromaKeyEnabled && !disableEffectsForFallback && chromaKeyParams != null
        if (lastAppliedChromaActive == null && !wantChroma) {
            lastAppliedChromaActive = false
            return@LaunchedEffect
        }
        if (lastAppliedChromaActive == wantChroma && !wantChroma) {
            return@LaunchedEffect
        }
        try {
            val curIdx = exoPlayer.currentMediaItemIndex
            val curPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (wantChroma && chromaKeyParams != null) {
                exoPlayer.setVideoEffects(
                    listOf(ChromaKeyGlEffect(chromaKeyParams, chromaKeyBgUri))
                )
            } else {
                exoPlayer.setVideoEffects(emptyList())
            }
            lastAppliedChromaActive = wantChroma
            if (clips.isNotEmpty() && lastLoadedSourceUrisKey.isNotEmpty()) {
                exoPlayer.prepare()
                if (curIdx >= 0 && curPos > 0L) {
                    exoPlayer.seekTo(curIdx, curPos)
                }
            }
        } catch (e: Exception) {
            Log.w(PLAYER_TAG, "Chroma key video effect unavailable; disabling for preview", e)
            disableEffectsForFallback = true
        }
    }

    LaunchedEffect(exoPlayer, isPlaying) {
        exoPlayer.playWhenReady = isPlaying
        if (isPlaying) exoPlayer.play() else exoPlayer.pause()
    }

    val voicePitch = when (voiceEffectId) {
        "deep" -> 0.72f
        "chipmunk" -> 1.42f
        else -> 1.0f
    }

    LaunchedEffect(exoPlayer, playbackSpeed, muted, volume, voicePitch) {
        val safeSpeed = playbackSpeed.coerceIn(0.25f, 4.0f)
        exoPlayer.playbackParameters = PlaybackParameters(safeSpeed, voicePitch)
        exoPlayer.volume = if (muted) 0f else volume.coerceIn(0f, 1f)
    }

    LaunchedEffect(exoPlayer, seekRequestMs, clips) {
        val target = seekRequestMs ?: return@LaunchedEffect
        if (clips.isNotEmpty()) {
            val clamped = target.coerceIn(0L, totalDurationMs)
            var foundIdx = clips.lastIndex
            var localOffset = 0L
            for (i in clips.indices) {
                val start = clipOffsets[i]
                val end = start + clips[i].trimmedDurationMs()
                if (clamped in start..end) {
                    foundIdx = i
                    localOffset = (clamped - start).coerceAtLeast(0L)
                    break
                }
            }
            exoPlayer.seekTo(foundIdx, localOffset)
        }
        onSeekConsumed()
    }

    LaunchedEffect(exoPlayer, clips, speedCurveId, playbackSpeed, muted, volume, voicePitch, fadeInSec, fadeOutSec) {
        while (true) {
            if (clips.isNotEmpty()) {
                val idx = exoPlayer.currentMediaItemIndex.coerceIn(0, clips.lastIndex)
                val baseOffset = clipOffsets.getOrElse(idx) { 0L }
                val posInClip = exoPlayer.currentPosition.coerceAtLeast(0L)
                val clip = clips[idx]
                val globalMs = (baseOffset + posInClip).coerceIn(0L, totalDurationMs)
                onPositionChanged(globalMs, idx)

                val frac = (globalMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                val curveMult = EditorCatalog.sampleSpeedCurve(speedCurveId, frac)
                val effectiveSpeed = (playbackSpeed * clip.speed.toFloat() * curveMult).coerceIn(0.25f, 4.0f)
                val curParams = exoPlayer.playbackParameters
                if (kotlin.math.abs(curParams.speed - effectiveSpeed) > 0.04f ||
                    kotlin.math.abs(curParams.pitch - voicePitch) > 0.03f
                ) {
                    exoPlayer.playbackParameters = PlaybackParameters(effectiveSpeed, voicePitch)
                }
                val fadeMult = computeFadeGain(globalMs, totalDurationMs, fadeInSec, fadeOutSec)
                val targetVol = if (muted || clip.muted) 0f else (volume * clip.volume.toFloat() * fadeMult).coerceIn(0f, 1f)
                if (kotlin.math.abs(exoPlayer.volume - targetVol) > 0.015f) {
                    exoPlayer.volume = targetVol
                }
            }
            delay(80L)
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                Log.i(PLAYER_TAG, "First video frame rendered (preferSoftware=$useSoftwareDecoder)")
                onFirstFrameRendered?.invoke()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val vSize = exoPlayer.videoSize
                    Log.i(
                        PLAYER_TAG,
                        "Player STATE_READY size=${vSize.width}x${vSize.height} durationMs=${exoPlayer.duration}",
                    )
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val report = VideoCodecCompatibility.buildDiagnosticReport(error, lastInspection)

                // Stage 1 automatic recovery: retry with software decoder priority
                if (report.isDecoderFailure && !useSoftwareDecoder) {
                    Log.w(PLAYER_TAG, "Hardware video decoder failed; retrying with software decoder priority")
                    useSoftwareDecoder = true
                    return
                }

                // Stage 2 automatic recovery: disable GL VideoEffects if Chroma Key triggered surface/codec issue
                if (chromaKeyEnabled && !disableEffectsForFallback) {
                    Log.w(PLAYER_TAG, "Disabling Chroma Key GL preview effect after error and retrying")
                    disableEffectsForFallback = true
                    return
                }

                onErrorDiagnostic?.invoke(report)
                onError(report.userSummary)
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            textureViewRef?.let { tv ->
                try {
                    exoPlayer.clearVideoTextureView(tv)
                } catch (_: Exception) {
                }
            }
            exoPlayer.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                textureViewRef = this
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        Log.d(PLAYER_TAG, "TextureView surface available (${width}x$height)")
                        currentPlayer.setVideoTextureView(this@apply)
                    }

                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        Log.d(PLAYER_TAG, "TextureView surface destroyed; detaching from ExoPlayer")
                        try {
                            currentPlayer.clearVideoTextureView(this@apply)
                        } catch (_: Exception) {
                        }
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
                }
            }
        },
        update = { view ->
            // Do NOT re-call exoPlayer.setVideoTextureView(view) on every Compose recomposition.
            // Surface attach/detach is managed exclusively by SurfaceTextureListener and LaunchedEffect.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val matrixKey = colorMatrixValues?.joinToString(",") { "%.2f".format(it) }.orEmpty()
                val nextKey = "$matrixKey|${"%.1f".format(blurRadiusPx)}"
                if (nextKey != lastRenderEffectKey) {
                    val colorEffect = colorMatrixValues?.let {
                        RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(it))
                    }
                    val blurEffect = if (blurRadiusPx > 0.5f) {
                        RenderEffect.createBlurEffect(blurRadiusPx, blurRadiusPx, Shader.TileMode.CLAMP)
                    } else null
                    val combined = when {
                        colorEffect != null && blurEffect != null ->
                            RenderEffect.createChainEffect(blurEffect, colorEffect)
                        colorEffect != null -> colorEffect
                        blurEffect != null -> blurEffect
                        else -> null
                    }
                    view.setRenderEffect(combined)
                    lastRenderEffectKey = nextKey
                }
            }
        },
        modifier = modifier,
    )
}

/**
 * Lightweight synchronized PiP video player for real recorded reaction facecams
 * or imported video overlays inside the Editor canvas.
 */
@OptIn(UnstableApi::class)
@Composable
fun PipVideoOverlaySurface(
    videoUri: String,
    isPlaying: Boolean,
    volume: Float,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember(context) {
        ExoPlayer.Builder(
            context,
            buildRenderersFactory(
                context = context,
                audioDspParams = null,
                preferSoftwareVideoDecoder = false,
            ),
        ).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            playWhenReady = false
        }
    }

    LaunchedEffect(videoUri) {
        try {
            val uri = VideoCodecCompatibility.parseMediaUri(videoUri) ?: return@LaunchedEffect
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.playWhenReady = isPlaying
        } catch (e: Exception) {
            Log.w("PipVideoOverlay", "Unable to load PiP video", e)
        }
    }

    LaunchedEffect(isPlaying) {
        player.playWhenReady = isPlaying
        if (isPlaying) player.play() else player.pause()
    }

    LaunchedEffect(volume) {
        player.volume = volume.coerceIn(0f, 1f)
    }

    DisposableEffect(player) {
        onDispose {
            player.clearVideoSurface()
            player.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        player.setVideoTextureView(this@apply)
                    }
                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}
                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        try {
                            player.clearVideoTextureView(this@apply)
                        } catch (_: Exception) {
                        }
                        return true
                    }
                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
                }
            }
        },
        modifier = modifier,
    )
}

/**
 * Plays an imported background music/audio track synced to the editor play/pause state.
 */
@OptIn(UnstableApi::class)
@Composable
fun SyncedAudioTrackPlayer(
    audioUri: String?,
    isPlaying: Boolean,
    volume: Float,
    gainMultiplier: Float = 1f,
) {
    val context = LocalContext.current
    val player = remember(context) {
        ExoPlayer.Builder(
            context,
            DefaultRenderersFactory(context).setEnableDecoderFallback(true),
        ).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
        }
    }

    LaunchedEffect(audioUri) {
        if (audioUri.isNullOrBlank()) {
            player.stop()
            player.clearMediaItems()
        } else {
            try {
                val uri = VideoCodecCompatibility.parseMediaUri(audioUri) ?: return@LaunchedEffect
                player.setMediaItem(MediaItem.fromUri(uri))
                player.prepare()
                player.playWhenReady = isPlaying
            } catch (e: Exception) {
                Log.w(PLAYER_TAG, "Unable to load audio track $audioUri", e)
            }
        }
    }

    LaunchedEffect(isPlaying) {
        if (!audioUri.isNullOrBlank()) {
            player.playWhenReady = isPlaying
            if (isPlaying) player.play() else player.pause()
        }
    }

    LaunchedEffect(volume, gainMultiplier) {
        player.volume = (volume * gainMultiplier).coerceIn(0f, 1f)
    }

    DisposableEffect(player) {
        onDispose {
            player.release()
        }
    }
}

fun computeFadeGain(
    positionMs: Long,
    totalDurationMs: Long,
    fadeInSec: Float,
    fadeOutSec: Float,
): Float {
    val durMs = totalDurationMs.coerceAtLeast(1L).toFloat()
    val posMs = positionMs.coerceIn(0L, totalDurationMs).toFloat()
    val inMs = (fadeInSec.coerceAtLeast(0f) * 1000f).coerceAtMost(durMs)
    val outMs = (fadeOutSec.coerceAtLeast(0f) * 1000f).coerceAtMost(durMs)
    val fadeInFactor = if (inMs > 20f && posMs < inMs) (posMs / inMs).coerceIn(0f, 1f) else 1f
    val remMs = (durMs - posMs).coerceAtLeast(0f)
    val fadeOutFactor = if (outMs > 20f && remMs < outMs) (remMs / outMs).coerceIn(0f, 1f) else 1f
    return (fadeInFactor * fadeOutFactor).coerceIn(0f, 1f)
}
