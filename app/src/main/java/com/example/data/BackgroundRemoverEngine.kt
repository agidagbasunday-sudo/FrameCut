package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.graphics.scale
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.SegmentationMask
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class BgRemoveMode(val label: String) {
    AUTO_AI("Auto AI"),
    SMART_COLOR("Smart Key"),
    CHROMA_GREEN("Green Screen"),
    CHROMA_BLUE("Blue Screen"),
}

enum class BackdropStyle(val label: String, val colorHex: Int? = null) {
    TRANSPARENT("Transparent", null),
    STUDIO_BLUR("Studio Blur", null),
    OBSIDIAN("Obsidian", 0xFF0A0D12.toInt()),
    WHITE("Clean White", 0xFFFFFFFF.toInt()),
    CORAL("Coral Glow", 0xFFFF5C35.toInt()),
    TEAL("Neon Teal", 0xFF00E5C4.toInt()),
    CUSTOM_IMAGE("Custom BG", null),
}

data class BgRemovalConfig(
    val mode: BgRemoveMode = BgRemoveMode.AUTO_AI,
    val sensitivity: Float = 0.52f,      // 0..1 threshold
    val feather: Float = 0.35f,          // 0..1 edge softness
    val sampleColor: Int = Color.rgb(18, 28, 38),
    val backdropStyle: BackdropStyle = BackdropStyle.TRANSPARENT,
    val customBackdropBitmap: Bitmap? = null,
)

data class BgRemovalResult(
    val cutoutBitmap: Bitmap,
    val compositedBitmap: Bitmap,
    val foregroundPercent: Int,
    val engineUsed: String,
)

object BackgroundRemoverEngine {
    private const val MAX_PROCESS_DIM = 960

    suspend fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@withContext null
            val rotated = applyExifRotation(context, uri, raw)
            scaleToMax(rotated, MAX_PROCESS_DIM)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun loadBitmapFromRes(context: Context, resId: Int): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val raw = BitmapFactory.decodeResource(context.resources, resId) ?: return@withContext null
            scaleToMax(raw, MAX_PROCESS_DIM)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun removeBackground(
        source: Bitmap,
        config: BgRemovalConfig,
    ): BgRemovalResult = withContext(Dispatchers.Default) {
        val working = scaleToMax(source, MAX_PROCESS_DIM).copy(Bitmap.Config.ARGB_8888, false)
        val w = working.width
        val h = working.height
        val srcPixels = IntArray(w * h)
        working.getPixels(srcPixels, 0, w, 0, 0, w, h)

        val alphaMask = FloatArray(w * h)
        var engineLabel = "ML Kit AI"

        when (config.mode) {
            BgRemoveMode.AUTO_AI -> {
                val mlMask = runMlKitSelfieMask(working)
                val fgRatio = mlMask?.let { computeForegroundRatio(it, 0.45f) } ?: 0f
                if (mlMask != null && fgRatio in 0.04f..0.94f) {
                    applySoftThreshold(mlMask, alphaMask, config.sensitivity, config.feather)
                    engineLabel = "ML Kit AI Person Cutout"
                } else {
                    // Edge-connected smart subject key for non-human products, cars, scenery, or graphics
                    val autoBgColor = estimateBorderDominantColor(srcPixels, w, h)
                    buildEdgeConnectedColorMask(
                        srcPixels,
                        w,
                        h,
                        targetColor = autoBgColor,
                        tolerance = 0.12f + config.sensitivity * 0.42f,
                        feather = config.feather,
                        outAlpha = alphaMask,
                    )
                    engineLabel = "Smart Subject Edge Key"
                }
            }

            BgRemoveMode.SMART_COLOR -> {
                buildSmartColorMask(
                    srcPixels,
                    w,
                    h,
                    targetColor = config.sampleColor,
                    tolerance = 0.08f + config.sensitivity * 0.50f,
                    feather = config.feather,
                    outAlpha = alphaMask,
                )
                engineLabel = "Smart Color Key"
            }

            BgRemoveMode.CHROMA_GREEN -> {
                buildChromaKeyMask(
                    srcPixels,
                    w,
                    h,
                    greenMode = true,
                    strength = config.sensitivity,
                    feather = config.feather,
                    outAlpha = alphaMask,
                )
                engineLabel = "Chroma Green Screen"
            }

            BgRemoveMode.CHROMA_BLUE -> {
                buildChromaKeyMask(
                    srcPixels,
                    w,
                    h,
                    greenMode = false,
                    strength = config.sensitivity,
                    feather = config.feather,
                    outAlpha = alphaMask,
                )
                engineLabel = "Chroma Blue Screen"
            }
        }

        // Smooth edge alpha slightly for clean anti-aliased hair/shoulder edges
        val smoothed = if (config.feather > 0.08f) {
            boxBlurAlpha(alphaMask, w, h, radius = if (config.feather > 0.55f) 2 else 1)
        } else {
            alphaMask
        }

        val outPixels = IntArray(w * h)
        var fgCount = 0
        for (i in 0 until w * h) {
            val a = smoothed[i].coerceIn(0f, 1f)
            val aInt = (a * 255f).toInt()
            if (aInt > 90) fgCount++
            val p = srcPixels[i]
            var r = Color.red(p)
            var g = Color.green(p)
            var b = Color.blue(p)
            // Subtle spill suppression on chroma edges
            if (config.mode == BgRemoveMode.CHROMA_GREEN && a < 0.92f) {
                val maxRb = max(r, b)
                if (g > maxRb) g = (g + maxRb) / 2
            } else if (config.mode == BgRemoveMode.CHROMA_BLUE && a < 0.92f) {
                val maxRg = max(r, g)
                if (b > maxRg) b = (b + maxRg) / 2
            }
            outPixels[i] = Color.argb(aInt, r, g, b)
        }

        val cutout = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        cutout.setPixels(outPixels, 0, w, 0, 0, w, h)

        val composited = compositeBackdrop(working, cutout, config)
        val fgPct = ((fgCount.toFloat() / (w * h).toFloat()) * 100f).toInt().coerceIn(0, 100)

        BgRemovalResult(
            cutoutBitmap = cutout,
            compositedBitmap = composited,
            foregroundPercent = fgPct,
            engineUsed = engineLabel,
        )
    }

    private suspend fun runMlKitSelfieMask(bitmap: Bitmap): FloatArray? {
        return try {
            val options = SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .enableRawSizeMask()
                .build()
            val segmenter = Segmentation.getClient(options)
            val result = try {
                val image = InputImage.fromBitmap(bitmap, 0)
                suspendCancellableCoroutine<SegmentationMask?> { cont ->
                    segmenter.process(image)
                        .addOnSuccessListener { mask ->
                            if (cont.isActive) cont.resume(mask)
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(null)
                        }
                        .addOnCanceledListener {
                            if (cont.isActive) cont.resume(null)
                        }
                }
            } finally {
                segmenter.close()
            } ?: return null
            val maskW = result.width
            val maskH = result.height
            val buffer = result.buffer
            buffer.rewind()
            val expected = maskW * maskH
            if (maskW <= 0 || maskH <= 0 || buffer.remaining() < expected * 4) return null
            val rawMask = FloatArray(expected)
            for (i in rawMask.indices) {
                rawMask[i] = buffer.float.coerceIn(0f, 1f)
            }
            // Bilinearly upscale mask to full working bitmap dimensions
            upscaleMaskBilinear(rawMask, maskW, maskH, bitmap.width, bitmap.height)
        } catch (_: Exception) {
            null
        }
    }

    private fun upscaleMaskBilinear(
        src: FloatArray,
        sw: Int,
        sh: Int,
        dw: Int,
        dh: Int,
    ): FloatArray {
        if (sw == dw && sh == dh) return src
        val dst = FloatArray(dw * dh)
        val xRatio = (sw - 1).toFloat() / max(dw - 1, 1)
        val yRatio = (sh - 1).toFloat() / max(dh - 1, 1)
        for (y in 0 until dh) {
            val sy = y * yRatio
            val y0 = sy.toInt().coerceIn(0, sh - 1)
            val y1 = min(y0 + 1, sh - 1)
            val dy = sy - y0
            for (x in 0 until dw) {
                val sx = x * xRatio
                val x0 = sx.toInt().coerceIn(0, sw - 1)
                val x1 = min(x0 + 1, sw - 1)
                val dx = sx - x0
                val top = src[y0 * sw + x0] * (1f - dx) + src[y0 * sw + x1] * dx
                val bot = src[y1 * sw + x0] * (1f - dx) + src[y1 * sw + x1] * dx
                dst[y * dw + x] = top * (1f - dy) + bot * dy
            }
        }
        return dst
    }

    private fun applySoftThreshold(
        src: FloatArray,
        out: FloatArray,
        sensitivity: Float,
        feather: Float,
    ) {
        val threshold = (0.28f + sensitivity * 0.48f).coerceIn(0.15f, 0.85f)
        val band = (0.04f + feather * 0.24f)
        val low = (threshold - band).coerceIn(0f, 0.95f)
        val high = (threshold + band).coerceIn(low + 0.02f, 1f)
        val invSpan = 1f / (high - low)
        for (i in src.indices) {
            val t = ((src[i] - low) * invSpan).coerceIn(0f, 1f)
            // Smoothstep curve for crisp yet natural alpha edges
            out[i] = t * t * (3f - 2f * t)
        }
    }

    private fun computeForegroundRatio(mask: FloatArray, threshold: Float): Float {
        var count = 0
        for (v in mask) if (v >= threshold) count++
        return count.toFloat() / mask.size.coerceAtLeast(1)
    }

    private fun estimateBorderDominantColor(pixels: IntArray, w: Int, h: Int): Int {
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L
        val stepX = max(1, w / 36)
        val stepY = max(1, h / 36)
        // Sample top and upper side edges (most representative of background)
        for (x in 0 until w step stepX) {
            val pTop = pixels[x]
            rSum += Color.red(pTop)
            gSum += Color.green(pTop)
            bSum += Color.blue(pTop)
            count++
        }
        for (y in 0 until (h * 2 / 3) step stepY) {
            val pL = pixels[y * w]
            val pR = pixels[y * w + (w - 1)]
            rSum += Color.red(pL) + Color.red(pR)
            gSum += Color.green(pL) + Color.green(pR)
            bSum += Color.blue(pL) + Color.blue(pR)
            count += 2
        }
        if (count == 0L) return Color.BLACK
        return Color.rgb((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt())
    }

    private fun buildSmartColorMask(
        pixels: IntArray,
        w: Int,
        h: Int,
        targetColor: Int,
        tolerance: Float,
        feather: Float,
        outAlpha: FloatArray,
    ) {
        val tr = Color.red(targetColor)
        val tg = Color.green(targetColor)
        val tb = Color.blue(targetColor)
        val maxDist = 441.67f // sqrt(255^2 * 3)
        val low = tolerance * 0.72f
        val high = tolerance + (feather * 0.20f)
        val invSpan = 1f / max(high - low, 0.02f)

        for (i in 0 until w * h) {
            val p = pixels[i]
            val dr = (Color.red(p) - tr).toFloat()
            val dg = (Color.green(p) - tg).toFloat()
            val db = (Color.blue(p) - tb).toFloat()
            val dist = sqrt(dr * dr + dg * dg + db * db) / maxDist
            val t = ((dist - low) * invSpan).coerceIn(0f, 1f)
            outAlpha[i] = t * t * (3f - 2f * t)
        }
    }

    private fun buildEdgeConnectedColorMask(
        pixels: IntArray,
        w: Int,
        h: Int,
        targetColor: Int,
        tolerance: Float,
        feather: Float,
        outAlpha: FloatArray,
    ) {
        val total = w * h
        val tr = Color.red(targetColor)
        val tg = Color.green(targetColor)
        val tb = Color.blue(targetColor)
        val maxDist = 441.67f
        val hardThresh = tolerance + feather * 0.08f

        // Compute normalized color distance map first
        val dists = FloatArray(total)
        for (i in 0 until total) {
            val p = pixels[i]
            val dr = (Color.red(p) - tr).toFloat()
            val dg = (Color.green(p) - tg).toFloat()
            val db = (Color.blue(p) - tb).toFloat()
            dists[i] = sqrt(dr * dr + dg * dg + db * db) / maxDist
        }

        // Flood-fill background connected to outer frame edges
        val isBg = BooleanArray(total)
        val queue = IntArray(total)
        var head = 0
        var tail = 0

        fun tryEnqueue(idx: Int) {
            if (!isBg[idx] && dists[idx] <= hardThresh) {
                isBg[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until w) {
            tryEnqueue(x)
            tryEnqueue((h - 1) * w + x)
        }
        for (y in 0 until h) {
            tryEnqueue(y * w)
            tryEnqueue(y * w + (w - 1))
        }

        while (head < tail) {
            val cur = queue[head++]
            val x = cur % w
            val y = cur / w
            if (x > 0) tryEnqueue(cur - 1)
            if (x < w - 1) tryEnqueue(cur + 1)
            if (y > 0) tryEnqueue(cur - w)
            if (y < h - 1) tryEnqueue(cur + w)
        }

        // Soft edge transition along foreground pixels touching background
        val low = tolerance * 0.65f
        val high = tolerance + feather * 0.22f
        val invSpan = 1f / max(high - low, 0.02f)

        for (i in 0 until total) {
            if (isBg[i]) {
                outAlpha[i] = 0f
            } else {
                val x = i % w
                val y = i / w
                val touchesBg = (x > 0 && isBg[i - 1]) ||
                    (x < w - 1 && isBg[i + 1]) ||
                    (y > 0 && isBg[i - w]) ||
                    (y < h - 1 && isBg[i + w])
                outAlpha[i] = if (touchesBg) {
                    val t = ((dists[i] - low) * invSpan).coerceIn(0.12f, 1f)
                    t * t * (3f - 2f * t)
                } else {
                    1f
                }
            }
        }
    }

    private fun buildChromaKeyMask(
        pixels: IntArray,
        w: Int,
        h: Int,
        greenMode: Boolean,
        strength: Float,
        feather: Float,
        outAlpha: FloatArray,
    ) {
        val thresh = 18f + (1f - strength) * 75f
        val softness = 20f + feather * 55f
        for (i in 0 until w * h) {
            val p = pixels[i]
            val r = Color.red(p).toFloat()
            val g = Color.green(p).toFloat()
            val b = Color.blue(p).toFloat()
            val dominance = if (greenMode) {
                g - max(r, b)
            } else {
                b - max(r, g)
            }
            val a = ((thresh + softness - dominance) / softness).coerceIn(0f, 1f)
            outAlpha[i] = a * a * (3f - 2f * a)
        }
    }

    private fun boxBlurAlpha(src: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
        val tmp = FloatArray(w * h)
        val dst = FloatArray(w * h)
        val diam = radius * 2 + 1
        // Horizontal pass
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var sum = 0f
                for (k in -radius..radius) {
                    val cx = (x + k).coerceIn(0, w - 1)
                    sum += src[row + cx]
                }
                tmp[row + x] = sum / diam
            }
        }
        // Vertical pass
        for (y in 0 until h) {
            for (x in 0 until w) {
                var sum = 0f
                for (k in -radius..radius) {
                    val cy = (y + k).coerceIn(0, h - 1)
                    sum += tmp[cy * w + x]
                }
                dst[y * w + x] = sum / diam
            }
        }
        return dst
    }

    private fun compositeBackdrop(
        original: Bitmap,
        cutout: Bitmap,
        config: BgRemovalConfig,
    ): Bitmap {
        if (config.backdropStyle == BackdropStyle.TRANSPARENT) return cutout
        val w = cutout.width
        val h = cutout.height
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        when (config.backdropStyle) {
            BackdropStyle.STUDIO_BLUR -> {
                val tiny = original.scale(max(w / 14, 16), max(h / 14, 16), filter = true)
                val softBg = tiny.scale(w, h, filter = true)
                canvas.drawBitmap(softBg, 0f, 0f, paint)
                // Gentle dark vignette so subject pops
                canvas.drawColor(Color.argb(55, 10, 13, 18))
            }

            BackdropStyle.CUSTOM_IMAGE -> {
                val bg = config.customBackdropBitmap
                if (bg != null) {
                    val srcRect = centerCropSrcRect(bg.width, bg.height, w, h)
                    canvas.drawBitmap(bg, srcRect, Rect(0, 0, w, h), paint)
                } else {
                    canvas.drawColor(0xFF0A0D12.toInt())
                }
            }

            else -> {
                canvas.drawColor(config.backdropStyle.colorHex ?: 0xFF0A0D12.toInt())
            }
        }

        canvas.drawBitmap(cutout, 0f, 0f, paint)
        return result
    }

    private fun centerCropSrcRect(sw: Int, sh: Int, dw: Int, dh: Int): Rect {
        val srcRatio = sw.toFloat() / sh
        val dstRatio = dw.toFloat() / dh
        return if (srcRatio > dstRatio) {
            val cropW = (sh * dstRatio).toInt()
            val left = (sw - cropW) / 2
            Rect(left, 0, left + cropW, sh)
        } else {
            val cropH = (sw / dstRatio).toInt()
            val top = (sh - cropH) / 2
            Rect(0, top, sw, top + cropH)
        }
    }

    suspend fun saveCutoutToInternal(context: Context, bitmap: Bitmap, prefix: String = "bg_cut"): String? =
        withContext(Dispatchers.IO) {
            try {
                val dir = File(context.filesDir, "cutouts").apply { mkdirs() }
                val file = File(dir, "${prefix}_${System.currentTimeMillis()}.png")
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                Uri.fromFile(file).toString()
            } catch (_: Exception) {
                null
            }
        }

    suspend fun savePngToGallery(context: Context, bitmap: Bitmap, displayName: String): Result<Uri> =
        withContext(Dispatchers.IO) {
            try {
                val fileName = "${displayName.replace(Regex("[^a-zA-Z0-9_-]"), "_")}_${System.currentTimeMillis()}.png"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/FrameCut")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Unable to create gallery entry."))
                resolver.openOutputStream(uri)?.use { stream ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                        "PNG compression failed."
                    }
                } ?: return@withContext Result.failure(IllegalStateException("Unable to open gallery stream."))

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                Result.success(uri)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun applyExifRotation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        return try {
            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                android.media.ExifInterface(stream).getAttributeInt(
                    android.media.ExifInterface.TAG_ORIENTATION,
                    android.media.ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: return bitmap
            val degrees = when (orientation) {
                android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees == 0f) bitmap
            else {
                val matrix = Matrix().apply { postRotate(degrees) }
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            }
        } catch (_: Exception) {
            bitmap
        }
    }

    private fun scaleToMax(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / max(w, h).toFloat()
        return bitmap.scale(
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            filter = true,
        )
    }
}
