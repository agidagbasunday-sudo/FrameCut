package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.Locale
import kotlin.coroutines.resume

data class VideoExportOutcome(
    val galleryUri: Uri,
    val internalFile: File,
    val shareUri: Uri,
    val sizeBytes: Long,
    val displayName: String,
)

/**
 * Real Media3 Transformer rendering engine that trims, concatenates, grades, rotates,
 * burns in text/sticker overlays, scales to 1080p/4K, writes a playable MP4, and publishes
 * it directly into the device Gallery (Movies/FrameCut).
 */
@OptIn(UnstableApi::class)
object VideoExportEngine {
    private const val TAG = "VideoExportEngine"

    suspend fun exportProjectToMp4(
        context: Context,
        project: VideoProject,
        onProgress: (Float) -> Unit,
    ): Result<VideoExportOutcome> {
        val clips = project.resolvedClips().filter { MediaImporter.isReadableUri(context, it.sourceUri) }
        if (clips.isEmpty()) {
            return Result.failure(
                IllegalStateException("No readable video clip found. Import a video from your phone first.")
            )
        }

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTitle = project.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(36).ifBlank { "FrameCut" }
        val fileName = "${safeTitle}_${System.currentTimeMillis()}.mp4"
        val outFile = File(exportDir, fileName)

        val (targetW, targetH) = resolveOutputDimensions(project.aspectRatio, project.resolution)

        val dspParams = AudioDspParams().apply { updateFrom(project) }
        val audioProcessors = if (!dspParams.isNeutral()) {
            listOf<androidx.media3.common.audio.AudioProcessor>(AudioDspProcessor(dspParams))
        } else emptyList()

        val videoEffects = buildVideoEffects(project, targetW, targetH)
        var clipOffsetMs = 0L
        val editedItems = clips.mapIndexed { idx, clip ->
            val clipVideoEffects = project.transcriptText
                ?.takeIf { it.isNotBlank() }
                ?.let { subtitleText ->
                    videoEffects + OverlayEffect(
                        listOf(
                            createSubtitleOverlay(
                                subtitleText = subtitleText,
                                width = targetW.coerceAtMost(1080),
                                height = targetH.coerceAtMost(1920),
                                durationMs = project.trimmedDurationMs(),
                                clipOffsetMs = clipOffsetMs,
                            )
                        )
                    )
                } ?: videoEffects
            val inTransId = if (idx > 0) {
                TransitionEngine.effectiveTransitionId(clips[idx - 1], project.transitionId)
            } else {
                "cut"
            }
            val inDurMs = if (idx > 0) TransitionEngine.effectiveDurationMs(clips[idx - 1]) else 0L
            val outTransId = if (idx < clips.lastIndex) {
                TransitionEngine.effectiveTransitionId(clip, project.transitionId)
            } else {
                "cut"
            }
            val outDurMs = if (idx < clips.lastIndex) TransitionEngine.effectiveDurationMs(clip) else 0L

            val clipEffects = if (inTransId != "cut" || outTransId != "cut") {
                val transEffect = TransitionGlEffect(
                    clipDurationMs = clip.trimmedDurationMs(),
                    inTransitionId = inTransId,
                    inDurationMs = inDurMs,
                    outTransitionId = outTransId,
                    outDurationMs = outDurMs,
                )
                listOf<Effect>(transEffect) + clipVideoEffects
            } else {
                clipVideoEffects
            }

            val mediaItem = MediaItem.Builder()
                .setUri(Uri.parse(clip.sourceUri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.inMs.coerceAtLeast(0L))
                        .setEndPositionMs(clip.outMs.coerceAtLeast(clip.inMs + 200L))
                        .build()
                )
                .build()
            clipOffsetMs += clip.trimmedDurationMs()
            EditedMediaItem.Builder(mediaItem)
                .setRemoveAudio(project.muteOriginalAudio || clip.muted)
                .setEffects(Effects(audioProcessors, clipEffects))
                .build()
        }

        val videoSequence = EditedMediaItemSequence.Builder(editedItems).build()
        val sequences = mutableListOf(videoSequence)

        // Mix imported background audio track into the exported MP4 when available & readable
        val audioUri = project.audioTrackUri?.takeIf { it.isNotBlank() && MediaImporter.isReadableUri(context, it) }
        if (audioUri != null) {
            val totalMs = clips.sumOf { it.trimmedDurationMs() }.coerceAtLeast(500L)
            val audioMediaItem = MediaItem.Builder()
                .setUri(Uri.parse(audioUri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(0L)
                        .setEndPositionMs(totalMs)
                        .build()
                )
                .build()
            val audioEditedItem = EditedMediaItem.Builder(audioMediaItem)
                .setRemoveVideo(true)
                .build()
            sequences.add(EditedMediaItemSequence.Builder(listOf(audioEditedItem)).build())
        }

        // Mix imported SFX track into the exported MP4 when available & readable
        val sfxUri = project.sfxTrackUri?.takeIf { it.isNotBlank() && MediaImporter.isReadableUri(context, it) }
        if (sfxUri != null) {
            val totalMs = clips.sumOf { it.trimmedDurationMs() }.coerceAtLeast(500L)
            val sfxMediaItem = MediaItem.Builder()
                .setUri(Uri.parse(sfxUri))
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(0L)
                        .setEndPositionMs(totalMs)
                        .build()
                )
                .build()
            val sfxEditedItem = EditedMediaItem.Builder(sfxMediaItem)
                .setRemoveVideo(true)
                .build()
            sequences.add(EditedMediaItemSequence.Builder(listOf(sfxEditedItem)).build())
        }

        val composition = Composition.Builder(sequences).build()

        val mainHandler = Handler(Looper.getMainLooper())
        val exportResult = suspendCancellableCoroutine<Result<File>> { cont ->
            mainHandler.post {
                try {
                    val progressHolder = ProgressHolder()
                    var transformerRef: Transformer? = null
                    val pollRunnable = object : Runnable {
                        override fun run() {
                            val t = transformerRef ?: return
                            val state = t.getProgress(progressHolder)
                            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                                onProgress((progressHolder.progress / 100f).coerceIn(0f, 0.99f))
                            }
                            if (cont.isActive) {
                                mainHandler.postDelayed(this, 180L)
                            }
                        }
                    }

                    val targetBitrateBps = resolveTargetBitrateBps(project.resolution, project.fps)
                    val encoderFactory = DefaultEncoderFactory.Builder(context)
                        .setRequestedVideoEncoderSettings(
                            VideoEncoderSettings.Builder()
                                .setBitrate(targetBitrateBps)
                                .build()
                        )
                        .setEnableFallback(true)
                        .build()

                    val transformer = Transformer.Builder(context)
                        .setEncoderFactory(encoderFactory)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                mainHandler.removeCallbacks(pollRunnable)
                                onProgress(1f)
                                if (cont.isActive) cont.resume(Result.success(outFile))
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException,
                            ) {
                                mainHandler.removeCallbacks(pollRunnable)
                                Log.e(TAG, "Transformer export failed", exportException)
                                if (cont.isActive) {
                                    cont.resume(
                                        Result.failure(
                                            IllegalStateException(
                                                exportException.localizedMessage
                                                    ?: "Video encoding failed (${exportException.errorCodeName})."
                                            )
                                        )
                                    )
                                }
                            }
                        })
                        .build()

                    transformerRef = transformer
                    transformer.start(composition, outFile.absolutePath)
                    mainHandler.postDelayed(pollRunnable, 150L)

                    cont.invokeOnCancellation {
                        mainHandler.post {
                            mainHandler.removeCallbacks(pollRunnable)
                            try {
                                transformer.cancel()
                            } catch (_: Exception) {
                            }
                            try {
                                if (outFile.exists()) {
                                    outFile.delete()
                                }
                            } catch (_: Exception) {
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Unable to start Transformer", e)
                    if (cont.isActive) cont.resume(Result.failure(e))
                }
            }
        }

        val renderedFile = exportResult.getOrElse { return Result.failure(it) }
        if (!renderedFile.exists() || renderedFile.length() == 0L) {
            return Result.failure(IllegalStateException("Rendered MP4 file is empty."))
        }

        return withContext(Dispatchers.IO) {
            try {
                val galleryUri = saveMp4ToGallery(context, renderedFile, fileName)
                val shareUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    renderedFile,
                )
                Result.success(
                    VideoExportOutcome(
                        galleryUri = galleryUri ?: shareUri,
                        internalFile = renderedFile,
                        shareUri = shareUri,
                        sizeBytes = renderedFile.length(),
                        displayName = fileName,
                    )
                )
            } catch (e: Exception) {
                Log.w(TAG, "Gallery copy failed, falling back to cache FileProvider URI", e)
                val shareUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    renderedFile,
                )
                Result.success(
                    VideoExportOutcome(
                        galleryUri = shareUri,
                        internalFile = renderedFile,
                        shareUri = shareUri,
                        sizeBytes = renderedFile.length(),
                        displayName = fileName,
                    )
                )
            }
        }
    }

    private fun makeEven(px: Int): Int = (px - (px % 2)).coerceAtLeast(2)

    fun resolveTargetBitrateBps(resolution: String, fps: Long): Int {
        val preset = StudioCatalog.exportQualityById(resolution)
        val fpsFactor = when {
            fps >= 60L -> 1.25
            fps <= 24L -> 0.9
            else -> 1.0
        }
        return (preset.bitrateMbps * 1_000_000.0 * fpsFactor).toInt()
    }

    fun estimateExportSizeMb(durationMs: Long, resolution: String, fps: Long): Double {
        val sec = (durationMs / 1000.0).coerceAtLeast(1.0)
        val videoBps = resolveTargetBitrateBps(resolution, fps).toDouble()
        val audioBps = 192_000.0
        return ((videoBps + audioBps) * sec / 8.0) / (1024.0 * 1024.0)
    }

    fun resolveOutputDimensions(aspectRatio: String, resolution: String): Pair<Int, Int> {
        val preset = StudioCatalog.exportQualityById(resolution)
        val shortEdge = makeEven(preset.shortEdgePx)
        val long16x9 = makeEven((shortEdge * 16) / 9)
        return when (aspectRatio) {
            "16:9" -> long16x9 to shortEdge
            "1:1" -> shortEdge to shortEdge
            "4:5" -> shortEdge to makeEven((shortEdge * 5) / 4)
            "21:9" -> makeEven((shortEdge * 21) / 9) to shortEdge
            else -> shortEdge to long16x9
        }
    }

    private fun buildVideoEffects(project: VideoProject, targetW: Int, targetH: Int): List<Effect> {
        val effects = mutableListOf<Effect>()

        // 1. Scale / crop to target aspect & resolution
        effects.add(Presentation.createForWidthAndHeight(targetW, targetH, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP))

        // 1b. GPU Chroma Key (green/blue/custom screen removal + replacement background)
        if (project.chromaKeyEnabled) {
            val ckParams = ChromaKeyParams().apply { updateFrom(project) }
            effects.add(ChromaKeyGlEffect(ckParams, project.chromaKeyBgUri))
        }

        // 2. Transform (zoom, stabilizer crop, flip, rotation)
        val stabZoom = if (project.stabilizerEnabled) {
            EditorCatalog.stabilizerLevelById(project.stabilizerLevel).cropZoom
        } else 1f
        val sx = (project.zoomScale.toFloat() * stabZoom).coerceIn(0.5f, 2.5f) * (if (project.flipHorizontal) -1f else 1f)
        val sy = (project.zoomScale.toFloat() * stabZoom).coerceIn(0.5f, 2.5f) * (if (project.flipVertical) -1f else 1f)
        val rot = project.rotationDeg.toFloat()
        if (kotlin.math.abs(sx - 1f) > 0.01f || kotlin.math.abs(sy - 1f) > 0.01f || kotlin.math.abs(rot) > 0.5f) {
            effects.add(
                ScaleAndRotateTransformation.Builder()
                    .setScale(sx, sy)
                    .setRotationDegrees(-rot)
                    .build()
            )
        }

        // 3. Combined FilterPreset + Adjust Pro color grading
        val filter = StudioCatalog.filterById(project.filterId)
        val combinedContrast = (project.contrast.toFloat() * filter.contrast).coerceIn(0.4f, 2.2f)
        val contrastVal = (combinedContrast - 1f).coerceIn(-0.6f, 0.8f)
        if (kotlin.math.abs(contrastVal) > 0.02f) {
            effects.add(Contrast(contrastVal))
        }
        val combinedSat = (project.saturation.toFloat() * filter.saturation).coerceIn(0f, 2.2f)
        val satVal = ((combinedSat - 1f) * 100f).coerceIn(-100f, 100f)
        if (kotlin.math.abs(satVal) > 2f) {
            effects.add(HslAdjustment.Builder().adjustSaturation(satVal).build())
        }
        val bright = 1f + (project.brightness.toFloat() + filter.brightness).coerceIn(-0.45f, 0.45f)
        val warmth = project.warmth.toFloat().coerceIn(-1f, 1f)
        val tint = project.tint.toFloat().coerceIn(-1f, 1f)
        val rScale = (bright + warmth * 0.16f).coerceIn(0.2f, 2.0f)
        val gScale = (bright + tint * 0.10f).coerceIn(0.2f, 2.0f)
        val bScale = (bright - warmth * 0.16f).coerceIn(0.2f, 2.0f)
        if (kotlin.math.abs(rScale - 1f) > 0.02f || kotlin.math.abs(gScale - 1f) > 0.02f || kotlin.math.abs(bScale - 1f) > 0.02f) {
            effects.add(
                RgbAdjustment.Builder()
                    .setRedScale(rScale)
                    .setGreenScale(gScale)
                    .setBlueScale(bScale)
                    .build()
            )
        }

        // 4. Burn in VFX frames/tints + text & sticker overlays onto a transparent bitmap layer
        val hasVisualOverlay = project.textOverlays.isNotEmpty() ||
            project.stickerOverlays.isNotEmpty() ||
            project.effectId != "none" ||
            project.vignette > 0.03 ||
            filter.tintHex != 0L
        if (hasVisualOverlay) {
            val overlayBmp = renderOverlayBitmap(project, targetW.coerceAtMost(1080), targetH.coerceAtMost(1920))
            if (overlayBmp != null) {
                val bitmapOverlay = BitmapOverlay.createStaticBitmapOverlay(overlayBmp)
                effects.add(OverlayEffect(listOf(bitmapOverlay)))
            }
        }

        return effects
    }

    private fun createSubtitleOverlay(
        subtitleText: String,
        width: Int,
        height: Int,
        durationMs: Long,
        clipOffsetMs: Long,
    ): BitmapOverlay {
        val lines = subtitleText.lines().map(String::trim).filter(String::isNotEmpty)
        val parsedCues = lines.mapNotNull { line ->
            val match = Regex("""^((?:\d{2}:)?\d{2}:\d{2})\s*(.*)$""").matchEntire(line)
                ?: return@mapNotNull null
            val parts = match.groupValues[1].split(':').mapNotNull(String::toLongOrNull)
            if (parts.size !in 2..3) return@mapNotNull null
            val text = match.groupValues[2].trim()
            if (text.isEmpty()) return@mapNotNull null
            val seconds = if (parts.size == 3) {
                parts[0] * 3600L + parts[1] * 60L + parts[2]
            } else {
                parts[0] * 60L + parts[1]
            }
            seconds * 1000L to text
        }
        val cues = if (parsedCues.size == lines.size && parsedCues.isNotEmpty()) {
            parsedCues
        } else {
            lines.mapIndexed { index, line ->
                (durationMs * index / lines.size.coerceAtLeast(1)) to
                    line.replace(Regex("""^(?:\d{2}:)?\d{2}:\d{2}\s*"""), "")
            }
        }
        val emptyBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

        return object : BitmapOverlay() {
            private var lastCueIndex = Int.MIN_VALUE
            private var lastBitmap = emptyBitmap

            override fun getBitmap(presentationTimeUs: Long): Bitmap {
                val absoluteTimeUs = presentationTimeUs + clipOffsetMs * 1_000L
                val cueIndex = cues.indexOfLast { it.first * 1_000L <= absoluteTimeUs }
                if (cueIndex != lastCueIndex) {
                    lastBitmap = if (cueIndex >= 0) {
                        renderSubtitleBitmap(cues[cueIndex].second, width, height)
                    } else {
                        emptyBitmap
                    }
                    lastCueIndex = cueIndex
                }
                return lastBitmap
            }
        }
    }

    private fun renderSubtitleBitmap(text: String, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = (width * 0.052f).coerceIn(32f, 64f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val maxTextWidth = width * 0.86f
        val lines = mutableListOf<String>()
        var current = ""
        text.trim().split(Regex("\\s+")).forEach { word ->
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (current.isNotEmpty() && textPaint.measureText(candidate) > maxTextWidth) {
                lines.add(current)
                current = word
            } else {
                current = candidate
            }
        }
        if (current.isNotEmpty()) lines.add(current)
        val visibleLines = lines.take(2)
        if (visibleLines.isEmpty()) return bitmap

        val lineHeight = textPaint.textSize * 1.18f
        val boxWidth = (visibleLines.maxOf { textPaint.measureText(it) } + textPaint.textSize * 0.9f)
            .coerceAtMost(width * 0.94f)
        val boxHeight = lineHeight * visibleLines.size + textPaint.textSize * 0.45f
        val boxBottom = height * 0.9f
        val box = RectF(
            (width - boxWidth) / 2f,
            boxBottom - boxHeight,
            (width + boxWidth) / 2f,
            boxBottom,
        )
        canvas.drawRoundRect(
            box,
            textPaint.textSize * 0.22f,
            textPaint.textSize * 0.22f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(205, 8, 10, 15) },
        )
        val firstBaseline = box.top + textPaint.textSize * 0.95f
        visibleLines.forEachIndexed { index, line ->
            canvas.drawText(line, width / 2f, firstBaseline + index * lineHeight, textPaint)
        }
        return bitmap
    }

    private fun renderOverlayBitmap(project: VideoProject, w: Int, h: Int): Bitmap? = try {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val filter = StudioCatalog.filterById(project.filterId)
        val fxAlpha = (project.effectIntensity.toFloat().coerceIn(0.1f, 1f) * 255f).toInt()

        // Filter tint wash
        if (filter.tintHex != 0L) {
            val tintPaint = Paint().apply { color = filter.tintHex.toInt() }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), tintPaint)
        }

        // Burned-in VFX frames & washes matching live preview
        when (project.effectId) {
            "cinemascope" -> {
                val barH = h * (0.11f + 0.05f * project.effectIntensity.toFloat())
                val p = Paint().apply { color = Color.BLACK }
                canvas.drawRect(0f, 0f, w.toFloat(), barH, p)
                canvas.drawRect(0f, h - barH, w.toFloat(), h.toFloat(), p)
            }
            "polaroid" -> {
                val p = Paint().apply { color = Color.argb(235, 255, 255, 255) }
                val edge = w * 0.055f
                canvas.drawRect(0f, 0f, w.toFloat(), edge, p)
                canvas.drawRect(0f, 0f, edge, h.toFloat(), p)
                canvas.drawRect(w - edge, 0f, w.toFloat(), h.toFloat(), p)
                canvas.drawRect(0f, h - edge * 2.4f, w.toFloat(), h.toFloat(), p)
            }
            "retro_sepia" -> {
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { color = Color.argb((fxAlpha * 0.28f).toInt(), 217, 155, 78) })
            }
            "neon_edge" -> {
                val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 18f
                    color = Color.argb((fxAlpha * 0.85f).toInt(), 0, 229, 196)
                }
                canvas.drawRect(9f, 9f, w - 9f, h - 9f, stroke)
            }
            "chromatic" -> {
                val bandHeight = h * 0.008f
                val red = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((fxAlpha * 0.16f).toInt(), 255, 59, 127)
                }
                val teal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((fxAlpha * 0.16f).toInt(), 0, 229, 196)
                }
                canvas.drawRect(0f, h * 0.2f, w.toFloat(), h * 0.2f + bandHeight, red)
                canvas.drawRect(0f, h * 0.72f, w.toFloat(), h * 0.72f + bandHeight, teal)
            }
            "prism_shift" -> {
                val prism = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f,
                        0f,
                        w.toFloat(),
                        h.toFloat(),
                        intArrayOf(
                            Color.argb((fxAlpha * 0.18f).toInt(), 255, 59, 127),
                            Color.TRANSPARENT,
                            Color.argb((fxAlpha * 0.18f).toInt(), 0, 229, 196),
                        ),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), prism)
            }
            "fire_rise" -> {
                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f,
                        h * 0.5f,
                        0f,
                        h.toFloat(),
                        intArrayOf(Color.TRANSPARENT, Color.argb((fxAlpha * 0.22f).toInt(), 255, 77, 26)),
                        null,
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, h * 0.5f, w.toFloat(), h.toFloat(), glow)
                for (index in 0..4) {
                    val x = w * (0.16f + index * 0.17f)
                    val base = h * 0.98f
                    val tip = h * (0.61f + (index % 3) * 0.06f)
                    val flame = Path().apply {
                        moveTo(x - w * 0.07f, base)
                        cubicTo(x - w * 0.02f, h * 0.8f, x - w * 0.04f, h * 0.7f, x, tip)
                        cubicTo(x + w * 0.03f, h * 0.7f, x + w * 0.09f, h * 0.8f, x + w * 0.07f, base)
                        close()
                    }
                    val flamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        alpha = (fxAlpha * 0.58f).toInt()
                        shader = LinearGradient(
                            x,
                            tip,
                            x,
                            base,
                            intArrayOf(Color.rgb(255, 224, 138), Color.rgb(255, 107, 26), Color.rgb(227, 38, 54)),
                            null,
                            Shader.TileMode.CLAMP,
                        )
                    }
                    canvas.drawPath(flame, flamePaint)
                }
            }
            "thunder" -> {
                val bolt = Path().apply {
                    moveTo(w * 0.62f, h * 0.08f)
                    lineTo(w * 0.44f, h * 0.48f)
                    lineTo(w * 0.56f, h * 0.48f)
                    lineTo(w * 0.37f, h * 0.92f)
                    lineTo(w * 0.68f, h * 0.39f)
                    lineTo(w * 0.55f, h * 0.39f)
                    close()
                }
                canvas.drawPath(
                    bolt,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb((fxAlpha * 0.8f).toInt(), 231, 243, 255)
                    },
                )
            }
            "rec_hud" -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(220, 255, 59, 92) }
                canvas.drawCircle(64f, 64f, 18f, p)
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 36f
                    typeface = Typeface.MONOSPACE
                }
                canvas.drawText("REC", 96f, 76f, tp)
            }
        }

        // Optional vignette
        if (project.vignette > 0.03 || project.effectId == "vignette_glow") {
            val strength = if (project.effectId == "vignette_glow") maxOf(project.vignette.toFloat(), project.effectIntensity.toFloat() * 0.75f)
            else project.vignette.toFloat()
            val grad = android.graphics.RadialGradient(
                w / 2f, h / 2f, maxOf(w, h) * 0.7f,
                intArrayOf(Color.TRANSPARENT, Color.argb((strength.coerceIn(0f, 1f) * 185).toInt(), 0, 0, 0)),
                null,
                android.graphics.Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = grad })
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 12, 16, 24)
        }

        project.textOverlays.forEach { item ->
            val cx = (item.xFrac.toFloat() * w).coerceIn(40f, w - 40f)
            val cy = (item.yFrac.toFloat() * h).coerceIn(60f, h - 60f)
            textPaint.color = item.colorHex.toInt()
            textPaint.textSize = (46f * item.scale.toFloat().coerceIn(0.6f, 2.2f))
            textPaint.typeface = when (item.styleId) {
                "mono", "typewriter" -> Typeface.MONOSPACE
                "editorial" -> Typeface.create(Typeface.SERIF, Typeface.ITALIC)
                else -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            if (item.bgEnabled) {
                val tw = textPaint.measureText(item.text)
                val padX = 22f
                val padY = 14f
                val rect = RectF(
                    cx - tw / 2f - padX,
                    cy - textPaint.textSize - padY,
                    cx + tw / 2f + padX,
                    cy + padY + 8f,
                )
                canvas.drawRoundRect(rect, 16f, 16f, bgPaint)
            }
            canvas.drawText(item.text, cx, cy, textPaint)
        }

        project.stickerOverlays.forEach { stk ->
            val cx = (stk.xFrac.toFloat() * w).coerceIn(36f, w - 36f)
            val cy = (stk.yFrac.toFloat() * h).coerceIn(36f, h - 36f)
            val isBadge = stk.category == "Badges"
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(stk.rotationDeg.toFloat())
            if (isBadge) {
                textPaint.textSize = 34f * stk.scale.toFloat().coerceIn(0.6f, 2.2f)
                textPaint.color = Color.WHITE
                val tw = textPaint.measureText(stk.glyph)
                bgPaint.color = Color.rgb(255, 77, 109)
                canvas.drawRoundRect(
                    RectF(-tw / 2f - 20f, -textPaint.textSize - 10f, tw / 2f + 20f, 18f),
                    14f, 14f, bgPaint,
                )
                canvas.drawText(stk.glyph, 0f, 0f, textPaint)
            } else {
                textPaint.textSize = 68f * stk.scale.toFloat().coerceIn(0.5f, 2.5f)
                textPaint.color = Color.WHITE
                canvas.drawText(stk.glyph, 0f, 0f, textPaint)
            }
            canvas.restore()
        }

        bmp
    } catch (e: Exception) {
        Log.w(TAG, "Overlay bitmap render skipped", e)
        null
    }

    private fun saveMp4ToGallery(context: Context, sourceFile: File, displayName: String): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/FrameCut")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { out ->
            FileInputStream(sourceFile).use { input ->
                input.copyTo(out, bufferSize = 64 * 1024)
            }
        } ?: return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        return uri
    }

    fun formatFileSize(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f MB", mb.coerceAtLeast(0.1))
    }
}
