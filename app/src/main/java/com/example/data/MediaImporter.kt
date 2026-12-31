package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max

data class ImportedVideoInfo(
    val localUri: String,
    val localPath: String,
    val title: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val rotationDeg: Int,
    val aspectRatio: String,
    val thumbnailPath: String?,
    val originalContentUri: String? = null,
    val videoMime: String? = null,
    val codecSummary: String? = null,
)

data class ImportedAssetInfo(
    val localUri: String,
    val localPath: String,
    val displayName: String,
    val mimeType: String,
)

/**
 * Copies user-selected gallery media into app-private storage so temporary Photo Picker
 * URI permissions can never expire across Activity recreations or app restarts, while
 * preserving the original content:// URI and validating byte integrity & codec support.
 */
object MediaImporter {
    private const val TAG = "MediaImporter"
    private const val MEDIA_DIR = "media"
    private const val THUMBS_DIR = "thumbs"

    fun fileProviderUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun isReadableUri(context: Context, uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return try {
            val uri = VideoCodecCompatibility.parseMediaUri(uriString) ?: return false
            if (uri.scheme.equals("file", ignoreCase = true)) {
                val path = uri.path ?: return false
                File(path).let { it.exists() && it.length() > 0L }
            } else {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun importVideo(context: Context, uri: Uri): Result<ImportedVideoInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val originalUriStr = uri.toString()

                // Attempt persistable read grant when picker supports it (e.g. OpenDocument)
                if (uri.scheme.equals("content", ignoreCase = true)) {
                    runCatching {
                        resolver.takePersistableUriPermission(
                            uri,
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                }

                val expectedBytes = runCatching {
                    resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
                }.getOrDefault(-1L)

                val rawName = queryDisplayName(context, uri) ?: "Video_${System.currentTimeMillis()}"
                val mime = resolver.getType(uri).orEmpty()
                val ext = resolveExtension(rawName, mime, fallback = "mp4")
                val cleanTitle = rawName.substringBeforeLast('.').ifBlank { "Imported Video" }.take(60)

                val mediaDir = File(context.filesDir, MEDIA_DIR).apply { mkdirs() }
                val targetFile = File(mediaDir, "vid_${UUID.randomUUID().toString().take(10)}.$ext")

                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                } ?: error("Unable to open the selected video via ContentResolver.")

                if (!targetFile.exists() || targetFile.length() == 0L) {
                    targetFile.delete()
                    error("Copied video file is empty.")
                }

                // Detect truncated reads vs source descriptor size
                val useUriString = if (expectedBytes > 0L && targetFile.length() < expectedBytes) {
                    Log.w(
                        TAG,
                        "Copied size (${targetFile.length()}) < expected ($expectedBytes); keeping original content:// URI",
                    )
                    targetFile.delete()
                    originalUriStr
                } else {
                    Uri.fromFile(targetFile).toString()
                }

                val retriever = MediaMetadataRetriever()
                var durationMs = 15000L
                var width = 1080
                var height = 1920
                var rotation = 0
                var thumbPath: String? = null

                try {
                    val dataUri = VideoCodecCompatibility.parseMediaUri(useUriString)
                    if (dataUri != null && dataUri.scheme.equals("file", ignoreCase = true) && dataUri.path != null) {
                        retriever.setDataSource(dataUri.path)
                    } else if (dataUri != null) {
                        retriever.setDataSource(context, dataUri)
                    }
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()?.coerceIn(1000L, 36_000_000L) ?: 15000L
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull()?.coerceAtLeast(1) ?: 1080
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull()?.coerceAtLeast(1) ?: 1920
                    rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                        ?.toIntOrNull() ?: 0

                    val frame = retriever.getFrameAtTime(
                        (durationMs * 100L).coerceAtMost(500_000L),
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    ) ?: retriever.getFrameAtTime(0L)
                    if (frame != null) {
                        thumbPath = saveThumbnail(context, frame, "thumb_${targetFile.nameWithoutExtension}")
                        frame.recycle()
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Metadata extraction warning for $useUriString", e)
                } finally {
                    try {
                        retriever.release()
                    } catch (_: Exception) {
                    }
                }

                val inspection = VideoCodecCompatibility.inspectMedia(context, useUriString)
                val dispW = if (rotation == 90 || rotation == 270) height else width
                val dispH = if (rotation == 90 || rotation == 270) width else height
                val ratio = dispW.toFloat() / dispH.toFloat()
                val aspectLabel = when {
                    ratio > 1.95f -> "21:9"
                    ratio > 1.25f -> "16:9"
                    ratio in 0.9f..1.15f -> "1:1"
                    ratio in 0.72f..0.89f -> "4:5"
                    else -> "9:16"
                }

                ImportedVideoInfo(
                    localUri = useUriString,
                    localPath = if (useUriString == originalUriStr) originalUriStr else targetFile.absolutePath,
                    title = cleanTitle,
                    durationMs = if (inspection.durationMs >= 1000L) inspection.durationMs else durationMs,
                    width = dispW,
                    height = dispH,
                    rotationDeg = rotation,
                    aspectRatio = aspectLabel,
                    thumbnailPath = thumbPath,
                    originalContentUri = originalUriStr,
                    videoMime = inspection.videoMime,
                    codecSummary = inspection.compatibilityNote,
                )
            }
        }

    suspend fun importAsset(
        context: Context,
        uri: Uri,
        prefix: String,
        fallbackExt: String,
    ): Result<ImportedAssetInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val rawName = queryDisplayName(context, uri) ?: "${prefix}_${System.currentTimeMillis()}"
            val mime = resolver.getType(uri).orEmpty().ifBlank {
                if (prefix == "aud") "audio/*" else "image/*"
            }
            val ext = resolveExtension(rawName, mime, fallback = fallbackExt)
            val mediaDir = File(context.filesDir, MEDIA_DIR).apply { mkdirs() }
            val targetFile = File(mediaDir, "${prefix}_${UUID.randomUUID().toString().take(10)}.$ext")

            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: error("Unable to open the selected file.")

            if (!targetFile.exists() || targetFile.length() == 0L) {
                targetFile.delete()
                error("Copied file is empty.")
            }

            ImportedAssetInfo(
                localUri = Uri.fromFile(targetFile).toString(),
                localPath = targetFile.absolutePath,
                displayName = rawName.substringBeforeLast('.').ifBlank { prefix }.take(40),
                mimeType = mime,
            )
        }
    }

    suspend fun extractFilmstrip(
        context: Context,
        uriString: String,
        durationMs: Long,
        count: Int = 8,
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        if (uriString.isBlank() || durationMs <= 0L) return@withContext emptyList()
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        try {
            val uri = Uri.parse(uriString)
            if (uri.scheme.equals("file", ignoreCase = true)) {
                val path = uri.path ?: return@withContext emptyList()
                if (!File(path).exists()) return@withContext emptyList()
                retriever.setDataSource(path)
            } else {
                retriever.setDataSource(context, uri)
            }
            val safeCount = count.coerceIn(2, 12)
            for (i in 0 until safeCount) {
                val timeUs = ((i.toLong() * durationMs) / safeCount.toLong()) * 1000L
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (raw != null) {
                    val scaled = scaleDownToHeight(raw, 96)
                    if (scaled !== raw) raw.recycle()
                    frames.add(scaled)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Filmstrip extraction failed", e)
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
        frames
    }

    /**
     * Decodes a fast, downsampled audio waveform peak array using MediaExtractor + MediaCodec.
     */
    suspend fun extractAudioWaveform(
        context: Context,
        uriString: String,
        buckets: Int = 48,
    ): List<Float> = withContext(Dispatchers.IO) {
        if (uriString.isBlank()) return@withContext emptyList()
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            val uri = Uri.parse(uriString)
            if (uri.scheme.equals("file", ignoreCase = true)) {
                val path = uri.path ?: return@withContext emptyList()
                if (!File(path).exists()) return@withContext emptyList()
                extractor.setDataSource(path)
            } else {
                extractor.setDataSource(context, uri, null)
            }

            var audioTrack = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    audioFormat = format
                    break
                }
            }
            if (audioTrack < 0 || audioFormat == null) return@withContext emptyList()

            extractor.selectTrack(audioTrack)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME).orEmpty()
            val durationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)
            } else 1L

            val peaks = FloatArray(buckets)
            val counts = IntArray(buckets)
            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(audioFormat, null, null, 0)
                start()
            }
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var maxSamples = 0
            val sampleLimit = 350 // fast cap so even 10-minute videos decode quickly

            while (!outputDone && maxSamples < sampleLimit) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(4_000L)
                    if (inIndex >= 0) {
                        val buf = codec.getInputBuffer(inIndex)
                        if (buf != null) {
                            val size = extractor.readSampleData(buf, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                                // Skip forward evenly on long videos for instant waveform preview
                                extractor.advance()
                                maxSamples++
                            }
                        }
                    }
                }
                val outIndex = codec.dequeueOutputBuffer(info, 4_000L)
                if (outIndex >= 0) {
                    val outBuf = codec.getOutputBuffer(outIndex)
                    if (outBuf != null && info.size >= 2) {
                        outBuf.order(ByteOrder.LITTLE_ENDIAN)
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shortBuf = outBuf.asShortBuffer()
                        var maxAmp = 0
                        val step = max(1, shortBuf.remaining() / 64)
                        var idx = 0
                        while (idx < shortBuf.remaining()) {
                            val v = abs(shortBuf.get(idx).toInt())
                            if (v > maxAmp) maxAmp = v
                            idx += step
                        }
                        val bucket = ((info.presentationTimeUs.toDouble() / durationUs.toDouble()) * buckets)
                            .toInt().coerceIn(0, buckets - 1)
                        peaks[bucket] = max(peaks[bucket], maxAmp / 32768f)
                        counts[bucket]++
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                } else if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    outputDone = true
                }
            }

            val globalMax = peaks.maxOrNull()?.takeIf { it > 0.01f } ?: 1f
            peaks.mapIndexed { idx, value ->
                if (counts[idx] == 0) 0.08f else (value / globalMax).coerceIn(0.12f, 1f)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Waveform decode skipped", e)
            emptyList()
        } finally {
            try {
                codec?.stop()
                codec?.release()
            } catch (_: Exception) {
            }
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun saveThumbnail(context: Context, bitmap: Bitmap, name: String): String? = try {
        val dir = File(context.filesDir, THUMBS_DIR).apply { mkdirs() }
        val file = File(dir, "$name.jpg")
        val scaled = scaleDownToHeight(bitmap, 480)
        FileOutputStream(file).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
        }
        if (scaled !== bitmap) scaled.recycle()
        file.absolutePath
    } catch (_: Exception) {
        null
    }

    private fun scaleDownToHeight(src: Bitmap, targetH: Int): Bitmap {
        if (src.height <= targetH) return src
        val ratio = targetH.toFloat() / src.height.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        return src.scale(w, targetH, filter = true)
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    } catch (_: Exception) {
        null
    }

    private fun resolveExtension(fileName: String, mime: String, fallback: String): String {
        val fromName = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        if (fromName.length in 2..5 && fromName.all { it.isLetterOrDigit() }) return fromName
        val fromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
        return fromMime?.takeIf { it.isNotBlank() } ?: fallback
    }

    fun loadThumbnailBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        return try {
            val f = File(path)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
        } catch (_: Exception) {
            null
        }
    }
}
