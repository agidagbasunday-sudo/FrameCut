package com.example.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.Toast
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

object MediaUtils {
    private fun isImageUri(context: Context, uri: Uri): Boolean {
        val path = uri.path.orEmpty().lowercase(Locale.US)
        if (path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".jpeg") || path.endsWith(".webp")) {
            return true
        }
        val mime = try {
            context.contentResolver.getType(uri)
        } catch (_: Exception) {
            null
        }
        return mime?.startsWith("image/") == true
    }

    suspend fun loadFrameOrPoster(
        context: Context,
        project: VideoProject,
        timeMs: Long = 0L,
        maxDimension: Int = 512,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val uriStr = project.sourceUri
        if (!uriStr.isNullOrBlank()) {
            try {
                val uri = Uri.parse(uriStr)
                if (isImageUri(context, uri)) {
                    val decodedImg = context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                    if (decodedImg != null) return@withContext scaleDown(decodedImg, maxDimension)
                } else {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        val raw = retriever.getFrameAtTime(
                            timeMs.coerceAtLeast(0L) * 1000L,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                        )
                        if (raw != null) return@withContext scaleDown(raw, maxDimension)
                    } finally {
                        try {
                            retriever.release()
                        } catch (_: Exception) {
                        }
                    }
                }
            } catch (_: Exception) {
                // Fall back to bundled poster drawable below
            }
        }
        try {
            val resId = StudioCatalog.drawableForKey(project.thumbnailKey)
            val decoded = BitmapFactory.decodeResource(context.resources, resId)
            decoded?.let { scaleDown(it, maxDimension) }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun extractVideoDurationMs(context: Context, uri: Uri): Long = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 15000L
            ms.coerceIn(2000L, 36_000_000L)
        } catch (_: Exception) {
            15000L
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun scaleDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        return bitmap.scale(
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            filter = true
        )
    }

    suspend fun captureAndSaveFrame(
        context: Context,
        project: VideoProject,
        playheadMs: Long,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = loadFrameOrPoster(context, project, playheadMs, maxDimension = 1920)
                ?: error("No video frame available to capture.")
            val fileName = "FrameCut_${System.currentTimeMillis()}.png"
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FrameCut")
                    put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create image entry in gallery.")
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: error("Could not write PNG frame.")
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                values.clear()
                values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            fileName
        }
    }

    fun formatTimecode(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val totalSec = clamped / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        val centis = (clamped % 1000L) / 10L
        return String.format(Locale.US, "%02d:%02d.%02d", mins, secs, centis)
    }

    fun formatCompactCount(count: Long): String = when {
        count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
        count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
        else -> count.toString()
    }

    fun launchPlatformShare(
        context: Context,
        platform: PublishPlatform,
        title: String,
        caption: String,
        hashtags: List<String>,
        sourceUri: String?,
    ) {
        val fullText = buildString {
            appendLine(title)
            if (caption.isNotBlank()) appendLine(caption)
            if (hashtags.isNotEmpty()) append(hashtags.joinToString(" "))
        }.trim()

        val parsedUri = sourceUri?.takeIf { it.isNotBlank() }?.let {
            try { Uri.parse(it) } catch (_: Exception) { null }
        }
        val shareableUri = when {
            parsedUri == null -> null
            parsedUri.scheme.equals("content", ignoreCase = true) -> parsedUri
            parsedUri.scheme.equals("file", ignoreCase = true) -> {
                parsedUri.path?.let { path ->
                    val f = java.io.File(path)
                    if (f.exists()) {
                        try {
                            MediaImporter.fileProviderUri(context, f)
                        } catch (_: Exception) {
                            null
                        }
                    } else null
                }
            }
            else -> null
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            if (shareableUri != null) {
                val detectedMime = try {
                    context.contentResolver.getType(shareableUri)
                } catch (_: Exception) {
                    null
                }
                type = detectedMime ?: if (isImageUri(context, shareableUri)) "image/*" else "video/mp4"
                putExtra(Intent.EXTRA_STREAM, shareableUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                type = "text/plain"
            }
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, fullText)
        }

        if (platform.packageName.isNotBlank()) {
            try {
                val targeted = Intent(shareIntent).apply { setPackage(platform.packageName) }
                context.startActivity(targeted)
                return
            } catch (_: ActivityNotFoundException) {
                // Fall through cleanly to system chooser sheet
            } catch (_: SecurityException) {
                // Fall through cleanly to system chooser sheet
            }
        }

        try {
            context.startActivity(
                Intent.createChooser(shareIntent, "Publish to ${platform.label}")
            )
        } catch (_: Exception) {
            Toast.makeText(context, "Prepared caption for ${platform.label}", Toast.LENGTH_SHORT).show()
        }
    }
}
