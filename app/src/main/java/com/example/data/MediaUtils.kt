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

object MediaUtils {
    suspend fun loadFrameOrPoster(
        context: Context,
        project: VideoProject,
        timeMs: Long = 0L,
        maxDimension: Int = 512,
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val uriStr = project.sourceUri
            if (!uriStr.isNullOrBlank()) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, Uri.parse(uriStr))
                    val raw = retriever.getFrameAtTime(
                        timeMs * 1000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                    )
                    if (raw != null) return@withContext scaleDown(raw, maxDimension)
                } finally {
                    retriever.release()
                }
            }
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

    fun formatTimecode(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val totalSec = clamped / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        val centis = (clamped % 1000L) / 10L
        return String.format("%02d:%02d.%02d", mins, secs, centis)
    }

    fun formatCompactCount(count: Long): String = when {
        count >= 1_000_000L -> String.format("%.1fM", count / 1_000_000.0)
        count >= 1_000L -> String.format("%.1fK", count / 1_000.0)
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

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            if (!sourceUri.isNullOrBlank()) {
                type = "video/*"
                putExtra(Intent.EXTRA_STREAM, Uri.parse(sourceUri))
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
