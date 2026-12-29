package com.example.ui.components

import android.util.Log
import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.PublishPlatform
import com.example.data.StudioCatalog
import com.example.data.VideoProject
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.InstagramMagenta
import com.example.ui.theme.LivePulseRed
import com.example.ui.theme.LuminousTeal
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TikTokCyan
import com.example.ui.theme.YouTubeRed

fun buildGradingColorFilter(
    brightness: Float,
    contrast: Float,
    saturation: Float,
): ColorFilter {
    val satMatrix = ColorMatrix().apply { setToSaturation(saturation.coerceIn(0f, 2.2f)) }
    val c = contrast.coerceIn(0.4f, 2.2f)
    val t = (-0.5f * c + 0.5f) * 255f + (brightness * 120f)
    val contrastArray = floatArrayOf(
        c, 0f, 0f, 0f, t,
        0f, c, 0f, 0f, t,
        0f, 0f, c, 0f, t,
        0f, 0f, 0f, 1f, 0f,
    )
    satMatrix.timesAssign(ColorMatrix(contrastArray))
    return ColorFilter.colorMatrix(satMatrix)
}

@Composable
fun FrameCutPosterImage(
    project: VideoProject,
    contentDescription: String,
    modifier: Modifier = Modifier,
    colorFilter: ColorFilter? = null,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val drawableRes = StudioCatalog.drawableForKey(project.thumbnailKey)
    val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null
    val model: Any = project.sourceUri?.takeIf { it.isNotBlank() } ?: drawableRes

    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = painterResource(drawableRes),
        colorFilter = colorFilter,
        contentScale = contentScale,
        modifier = modifier,
    )
}

@Composable
fun ResolutionBadge(
    resolution: String,
    upscaleEnabled: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val is4K = resolution == "4K"
    val bg = if (is4K) LuminousTeal.copy(alpha = 0.18f) else StudioVoid.copy(alpha = 0.65f)
    val border = if (is4K) LuminousTeal else StudioSurfaceBorder
    val fg = if (is4K) LuminousTeal else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = if (is4K && upscaleEnabled) "4K AI" else resolution,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier.border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(999.dp)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

fun platformColor(platform: PublishPlatform): Color = when (platform) {
    PublishPlatform.YOUTUBE -> YouTubeRed
    PublishPlatform.TIKTOK -> TikTokCyan
    PublishPlatform.INSTAGRAM -> InstagramMagenta
    PublishPlatform.LIVE -> LivePulseRed
}

fun platformColorByCode(code: String): Color = when (code.uppercase()) {
    "YOUTUBE", "YT" -> YouTubeRed
    "TIKTOK", "TT" -> TikTokCyan
    "INSTAGRAM", "IG" -> InstagramMagenta
    "HOST" -> AmberGold
    else -> ElectricCoral
}

@Composable
fun CameraPreviewSurface(
    useFrontCamera: Boolean,
    modifier: Modifier = Modifier,
    onCameraError: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember(context) {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner, useFrontCamera) {
        var disposed = false
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var boundProvider: ProcessCameraProvider? = null
        val listener = Runnable {
            if (disposed) return@Runnable
            try {
                val provider = cameraProviderFuture.get()
                if (disposed) return@Runnable
                boundProvider = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val preferred = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                val selector = when {
                    provider.hasCamera(preferred) -> preferred
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> {
                        onCameraError("No physical camera detected on this device.")
                        return@Runnable
                    }
                }
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview)
            } catch (e: Exception) {
                Log.w("CameraPreview", "Unable to bind CameraX preview", e)
                if (!disposed) {
                    onCameraError(e.localizedMessage ?: "Camera unavailable.")
                }
            }
        }
        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            disposed = true
            try {
                boundProvider?.unbindAll()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier.fillMaxSize(),
    )
}
