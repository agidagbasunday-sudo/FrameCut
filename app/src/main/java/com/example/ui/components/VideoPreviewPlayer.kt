package com.example.ui.components

import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.example.data.AudioDspParams
import com.example.data.AudioDspProcessor
import com.example.data.ChromaKeyGlEffect
import com.example.data.ChromaKeyParams
import com.example.data.EditorCatalog
import com.example.data.TimelineClip
import kotlinx.coroutines.delay

/**
 * Plays a real multi-clip timeline sequence using Media3 ExoPlayer rendered into a TextureView.
 * TextureView keeps Compose clipping, graphicsLayer grading/transforms, VFX, and draggable
 * text/sticker overlays layered cleanly above the real video frames.
 *
 * On Android 12+ (API 31+), hardware-accelerated RenderEffect applies live color grading
 * (Filters + Exposure/Contrast/Saturation/Warmth/Tint/Sharpen) and optional blur directly
 * to every decoded video frame in real time.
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
    colorMatrixValues: FloatArray? = null,
    blurRadiusPx: Float = 0f,
    restartSignal: Int = 0,
    chromaKeyEnabled: Boolean = false,
    chromaKeyParams: ChromaKeyParams? = null,
    chromaKeyBgUri: String? = null,
    audioDspParams: AudioDspParams? = null,
    voiceEffectId: String = "original",
    fadeInSec: Float = 0f,
    fadeOutSec: Float = 0f,
) {
    val context = LocalContext.current
    val clipKey = remember(clips) {
        clips.joinToString("|") { "${it.id}:${it.sourceUri}:${it.inMs}:${it.outMs}:${it.speed}:${it.muted}" }
    }

    val exoPlayer = remember(context) {
        val renderersFactory = if (audioDspParams != null) {
            object : DefaultRenderersFactory(context) {
                override fun buildAudioSink(
                    ctx: android.content.Context,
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
        ExoPlayer.Builder(context, renderersFactory).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            playWhenReady = false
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

    LaunchedEffect(clipKey) {
        if (clips.isEmpty()) {
            exoPlayer.clearMediaItems()
            return@LaunchedEffect
        }
        val items = clips.mapNotNull { clip ->
            val uri = try { Uri.parse(clip.sourceUri) } catch (_: Exception) { null } ?: return@mapNotNull null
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
        }
        if (items.isNotEmpty()) {
            val prevIdx = exoPlayer.currentMediaItemIndex.coerceIn(0, items.lastIndex)
            val prevPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            exoPlayer.setMediaItems(items, prevIdx, prevPos)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = isPlaying
        }
    }

    LaunchedEffect(restartSignal) {
        if (restartSignal > 0 && clips.isNotEmpty()) {
            exoPlayer.seekTo(0, 0L)
        }
    }

    LaunchedEffect(chromaKeyEnabled, chromaKeyBgUri, chromaKeyParams) {
        try {
            if (chromaKeyEnabled && chromaKeyParams != null) {
                exoPlayer.setVideoEffects(
                    listOf(ChromaKeyGlEffect(chromaKeyParams, chromaKeyBgUri))
                )
            } else {
                exoPlayer.setVideoEffects(emptyList())
            }
            if (clips.isNotEmpty()) {
                val curIdx = exoPlayer.currentMediaItemIndex
                val curPos = exoPlayer.currentPosition
                exoPlayer.prepare()
                if (curIdx >= 0 && curPos > 0L) {
                    exoPlayer.seekTo(curIdx, curPos)
                }
            }
        } catch (e: Exception) {
            Log.w("RealVideoPlayer", "Chroma key video effect unavailable", e)
            onError("Chroma Key preview unavailable on this device decoder.")
        }
    }

    LaunchedEffect(isPlaying) {
        exoPlayer.playWhenReady = isPlaying
        if (isPlaying) exoPlayer.play() else exoPlayer.pause()
    }

    val voicePitch = when (voiceEffectId) {
        "deep" -> 0.72f
        "chipmunk" -> 1.42f
        else -> 1.0f
    }

    LaunchedEffect(playbackSpeed, muted, volume, voicePitch) {
        val safeSpeed = playbackSpeed.coerceIn(0.25f, 4.0f)
        exoPlayer.playbackParameters = PlaybackParameters(safeSpeed, voicePitch)
        exoPlayer.volume = if (muted) 0f else volume.coerceIn(0f, 1f)
    }

    LaunchedEffect(seekRequestMs, clips) {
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
            override fun onPlayerError(error: PlaybackException) {
                Log.e("RealVideoPlayer", "Playback failed", error)
                onError(error.localizedMessage ?: "Unable to play this video file.")
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.clearVideoSurface()
            exoPlayer.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                exoPlayer.setVideoTextureView(this)
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        exoPlayer.setVideoTextureView(this@apply)
                    }
                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}
                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean = true
                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
                }
            }
        },
        update = { view ->
            exoPlayer.setVideoTextureView(view)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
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
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            playWhenReady = false
        }
    }

    LaunchedEffect(videoUri) {
        try {
            player.setMediaItem(MediaItem.fromUri(Uri.parse(videoUri)))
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
                player.setVideoTextureView(this)
            }
        },
        update = { view -> player.setVideoTextureView(view) },
        modifier = modifier,
    )
}

/**
 * Plays an imported background music/audio track synced to the editor play/pause state.
 */
@Composable
fun SyncedAudioTrackPlayer(
    audioUri: String?,
    isPlaying: Boolean,
    volume: Float,
    gainMultiplier: Float = 1f,
) {
    val context = LocalContext.current
    val player = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
        }
    }

    LaunchedEffect(audioUri) {
        if (audioUri.isNullOrBlank()) {
            player.stop()
            player.clearMediaItems()
        } else {
            try {
                player.setMediaItem(MediaItem.fromUri(Uri.parse(audioUri)))
                player.prepare()
                player.playWhenReady = isPlaying
            } catch (_: Exception) {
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
