package com.example.data

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.exoplayer.mediacodec.MediaCodecRenderer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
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
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

data class VideoDecoderInfo(
    val name: String,
    val isSoftware: Boolean,
    val supportedProfiles: List<String>,
)

data class VideoTrackInspection(
    val uriString: String,
    val containerMime: String,
    val videoMime: String?,
    val audioMime: String?,
    val width: Int,
    val height: Int,
    val frameRate: Float,
    val profile: Int?,
    val level: Int?,
    val profileLabel: String,
    val durationMs: Long,
    val availableDecoders: List<VideoDecoderInfo>,
    val hasHardwareDecoder: Boolean,
    val hasSoftwareDecoder: Boolean,
    val isFormatSupported: Boolean,
    val compatibilityNote: String,
)

data class PlaybackDiagnosticReport(
    val userSummary: String,
    val errorCodeName: String,
    val decoderName: String?,
    val mimeType: String?,
    val diagnosticInfo: String?,
    val codecExceptionInfo: String?,
    val causeChain: String,
    val isDecoderFailure: Boolean,
    val canOfferTranscode: Boolean,
) {
    fun conciseDetails(): String = buildString {
        append(errorCodeName)
        if (!mimeType.isNullOrBlank()) append(" · $mimeType")
        if (!decoderName.isNullOrBlank()) append(" · $decoderName")
        if (!diagnosticInfo.isNullOrBlank()) append("\n$diagnosticInfo")
        if (!codecExceptionInfo.isNullOrBlank() && codecExceptionInfo != diagnosticInfo) {
            append("\n$codecExceptionInfo")
        }
    }
}

/**
 * Inspects real video codecs/profiles against the device MediaCodecList, builds rich
 * diagnostic reports from Media3 PlaybackExceptions, prioritizes software decoders on
 * fallback, and optionally transcodes incompatible clips into a safe H.264/AAC MP4
 * copy without destroying the original imported video.
 */
object VideoCodecCompatibility {
    private const val TAG = "FrameCutPlayback"
    private const val MEDIA_DIR = "media"

    fun isSoftwareDecoderName(name: String): Boolean {
        val lower = name.lowercase(Locale.US)
        return lower.startsWith("omx.google.") ||
            lower.startsWith("c2.android.") ||
            lower.contains(".sw.") ||
            lower.contains("software")
    }

    /**
     * Checks whether a URI string points to a `content://` or `file://` source and
     * preserves `content://` URIs verbatim without converting them to filesystem paths.
     */
    fun parseMediaUri(uriString: String): Uri? {
        val trimmed = uriString.trim()
        if (trimmed.isEmpty()) return null
        val uri = Uri.parse(trimmed)
        return if (uri.scheme.isNullOrBlank()) {
            // Bare absolute path fallback for legacy local imports only
            if (trimmed.startsWith("/")) Uri.fromFile(File(trimmed)) else null
        } else {
            uri
        }
    }

    fun isContentUri(uriString: String): Boolean =
        uriString.trim().startsWith("content://", ignoreCase = true)

    fun listAvailableVideoDecoders(mimeType: String): List<VideoDecoderInfo> {
        if (mimeType.isBlank()) return emptyList()
        return try {
            val codecList = MediaCodecList(MediaCodecList.ALL_CODECS)
            codecList.codecInfos
                .filter { !it.isEncoder }
                .mapNotNull { info ->
                    val matchedType = info.supportedTypes.firstOrNull {
                        it.equals(mimeType, ignoreCase = true)
                    } ?: return@mapNotNull null
                    val caps = try {
                        info.getCapabilitiesForType(matchedType)
                    } catch (_: Exception) {
                        null
                    }
                    val profiles = caps?.profileLevels
                        ?.map { pl -> formatProfileName(mimeType, pl.profile) }
                        ?.distinct()
                        .orEmpty()
                    val isSw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        info.isSoftwareOnly || isSoftwareDecoderName(info.name)
                    } else {
                        isSoftwareDecoderName(info.name)
                    }
                    VideoDecoderInfo(
                        name = info.name,
                        isSoftware = isSw,
                        supportedProfiles = profiles,
                    )
                }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to enumerate MediaCodecList for $mimeType", e)
            emptyList()
        }
    }

    /**
     * Sorts decoder names/items so software decoders (`c2.android.*`, `OMX.google.*`)
     * are tried first during fallback recovery.
     */
    fun <T> orderSoftwareFirst(items: List<T>, nameOf: (T) -> String): List<T> {
        val (sw, hw) = items.partition { isSoftwareDecoderName(nameOf(it)) }
        return sw + hw
    }

    fun selectCompatibleDimensions(srcW: Int, srcH: Int, maxLongEdge: Int = 1280): Pair<Int, Int> {
        val safeW = srcW.coerceAtLeast(16)
        val safeH = srcH.coerceAtLeast(16)
        val longEdge = maxOf(safeW, safeH)
        val scale = if (longEdge > maxLongEdge) maxLongEdge.toFloat() / longEdge.toFloat() else 1f
        val outW = ((safeW * scale).toInt() / 2 * 2).coerceAtLeast(2)
        val outH = ((safeH * scale).toInt() / 2 * 2).coerceAtLeast(2)
        return outW to outH
    }

    suspend fun inspectMedia(context: Context, uriString: String): VideoTrackInspection =
        withContext(Dispatchers.IO) {
            val containerMime = runCatching {
                val u = parseMediaUri(uriString)
                if (u != null) context.contentResolver.getType(u).orEmpty() else ""
            }.getOrDefault("")

            val extractor = MediaExtractor()
            var videoMime: String? = null
            var audioMime: String? = null
            var width = 0
            var height = 0
            var fps = 0f
            var profile: Int? = null
            var level: Int? = null
            var durationMs = 0L
            var videoFormat: MediaFormat? = null

            try {
                val uri = parseMediaUri(uriString)
                    ?: error("Invalid media URI: $uriString")
                if (uri.scheme.equals("file", ignoreCase = true)) {
                    val path = uri.path ?: error("Empty file URI path")
                    extractor.setDataSource(path)
                } else {
                    // Use ContentResolver-backed DataSource directly for content:// URIs
                    extractor.setDataSource(context, uri, null)
                }

                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (videoMime == null && mime.startsWith("video/")) {
                        videoMime = mime
                        videoFormat = fmt
                        width = if (fmt.containsKey(MediaFormat.KEY_WIDTH)) fmt.getInteger(MediaFormat.KEY_WIDTH) else 0
                        height = if (fmt.containsKey(MediaFormat.KEY_HEIGHT)) fmt.getInteger(MediaFormat.KEY_HEIGHT) else 0
                        fps = when {
                            fmt.containsKey(MediaFormat.KEY_FRAME_RATE) -> runCatching {
                                fmt.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat()
                            }.getOrElse {
                                runCatching { fmt.getFloat(MediaFormat.KEY_FRAME_RATE) }.getOrDefault(0f)
                            }
                            else -> 0f
                        }
                        if (fmt.containsKey(MediaFormat.KEY_PROFILE)) {
                            profile = runCatching { fmt.getInteger(MediaFormat.KEY_PROFILE) }.getOrNull()
                        }
                        if (fmt.containsKey(MediaFormat.KEY_LEVEL)) {
                            level = runCatching { fmt.getInteger(MediaFormat.KEY_LEVEL) }.getOrNull()
                        }
                        if (fmt.containsKey(MediaFormat.KEY_DURATION)) {
                            durationMs = (fmt.getLong(MediaFormat.KEY_DURATION) / 1000L).coerceAtLeast(0L)
                        }
                    } else if (audioMime == null && mime.startsWith("audio/")) {
                        audioMime = mime
                        if (durationMs == 0L && fmt.containsKey(MediaFormat.KEY_DURATION)) {
                            durationMs = (fmt.getLong(MediaFormat.KEY_DURATION) / 1000L).coerceAtLeast(0L)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "MediaExtractor inspection failed for $uriString", e)
            } finally {
                try {
                    extractor.release()
                } catch (_: Exception) {
                }
            }

            val decoders = if (!videoMime.isNullOrBlank()) listAvailableVideoDecoders(videoMime) else emptyList()
            val hasHw = decoders.any { !it.isSoftware }
            val hasSw = decoders.any { it.isSoftware }
            val profileLabel = if (!videoMime.isNullOrBlank() && profile != null) {
                val pName = formatProfileName(videoMime, profile)
                if (level != null) "$pName (L$level)" else pName
            } else {
                "Default"
            }

            val formatSupported = if (videoFormat != null && !videoMime.isNullOrBlank()) {
                checkFormatSupport(videoMime, videoFormat)
            } else {
                decoders.isNotEmpty()
            }

            val note = when {
                videoMime == null -> "No readable video track found in this file."
                decoders.isEmpty() -> "No decoder available on this device for $videoMime."
                !formatSupported -> "$videoMime $profileLabel (${width}×${height}) exceeds hardware/software decoder capabilities. Converting to standard H.264 is recommended."
                !hasHw && hasSw -> "Using software decoder for $videoMime (${width}×${height})."
                else -> "Compatible $videoMime ($profileLabel, ${width}×${height}${if (fps > 0f) ", ${fps.toInt()}fps" else ""})."
            }

            Log.i(
                TAG,
                "Inspection uri=$uriString container=$containerMime video=$videoMime audio=$audioMime " +
                    "size=${width}x${height} fps=$fps profile=$profileLabel hw=$hasHw sw=$hasSw " +
                    "supported=$formatSupported decoders=${decoders.joinToString { "${it.name}(${if (it.isSoftware) "SW" else "HW"})" }}",
            )

            VideoTrackInspection(
                uriString = uriString,
                containerMime = containerMime,
                videoMime = videoMime,
                audioMime = audioMime,
                width = width,
                height = height,
                frameRate = fps,
                profile = profile,
                level = level,
                profileLabel = profileLabel,
                durationMs = durationMs,
                availableDecoders = decoders,
                hasHardwareDecoder = hasHw,
                hasSoftwareDecoder = hasSw,
                isFormatSupported = formatSupported,
                compatibilityNote = note,
            )
        }

    private fun checkFormatSupport(mimeType: String, format: MediaFormat): Boolean {
        return try {
            val codecList = MediaCodecList(MediaCodecList.ALL_CODECS)
            val found = codecList.findDecoderForFormat(format)
            if (!found.isNullOrBlank()) return true
            // Fallback check ignoring frame rate/level metadata quirks
            val minimal = MediaFormat.createVideoFormat(
                mimeType,
                if (format.containsKey(MediaFormat.KEY_WIDTH)) format.getInteger(MediaFormat.KEY_WIDTH) else 1280,
                if (format.containsKey(MediaFormat.KEY_HEIGHT)) format.getInteger(MediaFormat.KEY_HEIGHT) else 720,
            )
            !codecList.findDecoderForFormat(minimal).isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    @OptIn(UnstableApi::class)
    fun buildDiagnosticReport(
        error: PlaybackException,
        inspection: VideoTrackInspection? = null,
    ): PlaybackDiagnosticReport {
        var decoderName: String? = null
        var mimeType: String? = inspection?.videoMime
        var diagnosticInfo: String? = null
        var codecExceptionInfo: String? = null
        val causes = mutableListOf<String>()

        var cursor: Throwable? = error
        var depth = 0
        while (cursor != null && depth < 8) {
            val msg = cursor.message?.take(220).orEmpty()
            causes.add("${cursor.javaClass.simpleName}${if (msg.isNotBlank()) ": $msg" else ""}")
            if (cursor is MediaCodecRenderer.DecoderInitializationException) {
                decoderName = cursor.codecInfo?.name ?: decoderName
                mimeType = cursor.mimeType ?: mimeType
                diagnosticInfo = cursor.diagnosticInfo ?: diagnosticInfo
            }
            if (cursor is MediaCodec.CodecException) {
                codecExceptionInfo = buildString {
                    append(cursor.diagnosticInfo)
                    append(" (code=${cursor.errorCode}, recoverable=${cursor.isRecoverable}, transient=${cursor.isTransient})")
                }
            }
            cursor = cursor.cause
            depth++
        }

        val codeName = PlaybackException.getErrorCodeName(error.errorCode)
        val isDecoderFailure = error.errorCode in setOf(
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        ) || causes.any {
            it.contains("MediaCodecVideoRenderer", ignoreCase = true) ||
                it.contains("DecoderInitializationException", ignoreCase = true) ||
                it.contains("CodecException", ignoreCase = true)
        }

        val formatDesc = buildString {
            if (!mimeType.isNullOrBlank()) append(mimeType)
            if (inspection != null && inspection.width > 0 && inspection.height > 0) {
                if (isNotEmpty()) append(" · ")
                append("${inspection.width}×${inspection.height}")
            }
            if (inspection != null && inspection.profileLabel != "Default") {
                if (isNotEmpty()) append(" · ")
                append(inspection.profileLabel)
            }
        }

        val summary = when {
            isDecoderFailure && !decoderName.isNullOrBlank() ->
                "Decoder \"$decoderName\" could not decode this video${if (formatDesc.isNotBlank()) " ($formatDesc)" else ""}. Tap Convert to H.264 for a compatible copy."
            isDecoderFailure ->
                "This video's encoding${if (formatDesc.isNotBlank()) " ($formatDesc)" else ""} failed to initialize on your device decoder. Tap Convert to H.264 to create a playable copy."
            error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                "The video file could not be opened. Re-select it from your gallery."
            error.errorCode == PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
                "Permission to read this video expired. Re-select it from your gallery."
            else ->
                error.localizedMessage ?: "Unable to play this video ($codeName)."
        }

        val report = PlaybackDiagnosticReport(
            userSummary = summary,
            errorCodeName = codeName,
            decoderName = decoderName,
            mimeType = mimeType,
            diagnosticInfo = diagnosticInfo,
            codecExceptionInfo = codecExceptionInfo,
            causeChain = causes.joinToString(" -> "),
            isDecoderFailure = isDecoderFailure,
            canOfferTranscode = isDecoderFailure || inspection?.isFormatSupported == false,
        )

        Log.e(
            TAG,
            "PlaybackException code=$codeName decoder=${report.decoderName} mime=${report.mimeType} " +
                "diag=${report.diagnosticInfo} codecEx=${report.codecExceptionInfo} " +
                "chain=${report.causeChain}",
            error,
        )
        return report
    }

    /**
     * Optional non-destructive compatibility transcode: creates a new H.264/AAC MP4 copy
     * capped at 1280px (or source size if smaller) so even High-10/HEVC/oversized/high-level
     * videos play reliably on every Android device while keeping the original file intact.
     */
    @OptIn(UnstableApi::class)
    suspend fun transcodeToCompatibleH264(
        context: Context,
        sourceUriString: String,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val inspection = inspectMedia(context, sourceUriString)
        val uri = parseMediaUri(sourceUriString)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid source URI."))

        val mediaDir = File(context.filesDir, MEDIA_DIR).apply { mkdirs() }
        val outFile = File(mediaDir, "vid_compat_${UUID.randomUUID().toString().take(8)}.mp4")
        val (targetW, targetH) = selectCompatibleDimensions(
            srcW = if (inspection.width > 0) inspection.width else 1280,
            srcH = if (inspection.height > 0) inspection.height else 720,
            maxLongEdge = 1280,
        )

        val effects = Effects(
            emptyList(),
            listOf<Effect>(
                Presentation.createForWidthAndHeight(
                    targetW,
                    targetH,
                    Presentation.LAYOUT_SCALE_TO_FIT,
                )
            ),
        )
        val editedItem = EditedMediaItem.Builder(MediaItem.fromUri(uri))
            .setEffects(effects)
            .build()
        val composition = Composition.Builder(
            androidx.media3.transformer.EditedMediaItemSequence.Builder(listOf(editedItem)).build()
        ).build()

        val mainHandler = Handler(Looper.getMainLooper())
        val result = suspendCancellableCoroutine<Result<File>> { cont ->
            mainHandler.post {
                try {
                    val progressHolder = ProgressHolder()
                    var transformerRef: Transformer? = null
                    val poll = object : Runnable {
                        override fun run() {
                            val t = transformerRef ?: return
                            if (t.getProgress(progressHolder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                                onProgress((progressHolder.progress / 100f).coerceIn(0f, 0.99f))
                            }
                            if (cont.isActive) {
                                mainHandler.postDelayed(this, 180L)
                            }
                        }
                    }

                    val encoderFactory = DefaultEncoderFactory.Builder(context)
                        .setRequestedVideoEncoderSettings(
                            VideoEncoderSettings.Builder()
                                .setBitrate(4_500_000)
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
                                mainHandler.removeCallbacks(poll)
                                onProgress(1f)
                                if (cont.isActive) cont.resume(Result.success(outFile))
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException,
                            ) {
                                mainHandler.removeCallbacks(poll)
                                Log.e(TAG, "Compatibility H.264 transcode failed", exportException)
                                outFile.delete()
                                if (cont.isActive) {
                                    cont.resume(
                                        Result.failure(
                                            IllegalStateException(
                                                "Compatibility conversion failed: ${exportException.localizedMessage ?: exportException.errorCodeName}"
                                            )
                                        )
                                    )
                                }
                            }
                        })
                        .build()
                    transformerRef = transformer
                    cont.invokeOnCancellation {
                        mainHandler.removeCallbacks(poll)
                        mainHandler.post {
                            try {
                                transformer.cancel()
                            } catch (_: Exception) {
                            }
                            outFile.delete()
                        }
                    }
                    transformer.start(composition, outFile.absolutePath)
                    mainHandler.postDelayed(poll, 180L)
                } catch (e: Exception) {
                    outFile.delete()
                    if (cont.isActive) cont.resume(Result.failure(e))
                }
            }
        }
        result
    }

    private fun formatProfileName(mimeType: String, profile: Int): String = when {
        mimeType.equals(MimeTypes.VIDEO_H264, ignoreCase = true) -> when (profile) {
            MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline -> "Baseline"
            MediaCodecInfo.CodecProfileLevel.AVCProfileConstrainedBaseline -> "Constrained Baseline"
            MediaCodecInfo.CodecProfileLevel.AVCProfileMain -> "Main"
            MediaCodecInfo.CodecProfileLevel.AVCProfileExtended -> "Extended"
            MediaCodecInfo.CodecProfileLevel.AVCProfileHigh -> "High"
            MediaCodecInfo.CodecProfileLevel.AVCProfileConstrainedHigh -> "Constrained High"
            MediaCodecInfo.CodecProfileLevel.AVCProfileHigh10 -> "High 10"
            MediaCodecInfo.CodecProfileLevel.AVCProfileHigh422 -> "High 4:2:2"
            MediaCodecInfo.CodecProfileLevel.AVCProfileHigh444 -> "High 4:4:4"
            else -> "Profile $profile"
        }
        mimeType.equals(MimeTypes.VIDEO_H265, ignoreCase = true) -> when (profile) {
            MediaCodecInfo.CodecProfileLevel.HEVCProfileMain -> "Main"
            MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10 -> "Main 10"
            MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10 -> "Main 10 HDR10"
            else -> "Profile $profile"
        }
        else -> "Profile $profile"
    }
}
