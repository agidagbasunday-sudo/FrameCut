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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideoFile
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import com.example.data.PublishPlatform
import com.example.data.StudioCatalog
import com.example.data.VideoProject
import java.io.File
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
    val context = LocalContext.current
    val videoImageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }

    val localThumbFile = remember(project.thumbnailPath) {
        project.thumbnailPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }
    val hasUserSource = project.isUserImported || !project.sourceUri.isNullOrBlank()
    val drawableRes = StudioCatalog.drawableForKeyOrNull(project.thumbnailKey)
    val previewPainter = if (LocalInspectionMode.current && drawableRes != null) {
        painterResource(drawableRes)
    } else null

    val model: Any? = when {
        localThumbFile != null -> localThumbFile
        !project.sourceUri.isNullOrBlank() -> project.sourceUri
        !hasUserSource && drawableRes != null -> drawableRes
        else -> null
    }

    if (model == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.background(StudioVoid),
        ) {
            Icon(
                imageVector = Icons.Rounded.VideoFile,
                contentDescription = contentDescription,
                tint = LuminousTeal.copy(alpha = 0.55f),
                modifier = Modifier.size(28.dp),
            )
        }
    } else {
        AsyncImage(
            model = model,
            imageLoader = videoImageLoader,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = if (!hasUserSource && drawableRes != null) painterResource(drawableRes) else null,
            colorFilter = colorFilter,
            contentScale = contentScale,
            modifier = modifier.background(StudioVoid),
        )
    }
}

@Composable
fun ResolutionBadge(
    resolution: String,
    upscaleEnabled: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val isUltra = resolution == "4K"
    val isHigh = resolution == "2K" || resolution == "1K"
    val accent = when {
        isUltra -> LuminousTeal
        resolution == "2K" -> AmberGold
        resolution == "1K" -> ElectricCoral
        else -> MaterialTheme.colorScheme.onSurface
    }
    val bg = if (isUltra || isHigh) accent.copy(alpha = 0.16f) else StudioVoid.copy(alpha = 0.65f)
    val border = if (isUltra || isHigh) accent else StudioSurfaceBorder
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = if (isUltra && upscaleEnabled) "4K AI" else resolution,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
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

/**
 * Binds both CameraX Preview and VideoCapture<Recorder> to the lifecycle so Instant React
 * can genuinely record the user's facecam + microphone into a real .mp4 file while the
 * uploaded downloaded video plays alongside in real time.
 */
@Composable
fun ReactCameraRecorderSurface(
    useFrontCamera: Boolean,
    onVideoCaptureReady: (androidx.camera.video.VideoCapture<androidx.camera.video.Recorder>?) -> Unit,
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
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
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
                val recorder = androidx.camera.video.Recorder.Builder()
                    .setExecutor(Dispatchers.IO.asExecutor())
                    .setQualitySelector(
                        androidx.camera.video.QualitySelector.fromOrderedList(
                            listOf(
                                androidx.camera.video.Quality.HD,
                                androidx.camera.video.Quality.SD,
                            ),
                            androidx.camera.video.FallbackStrategy.lowerQualityOrHigherThan(
                                androidx.camera.video.Quality.SD
                            ),
                        )
                    )
                    .build()
                val videoCapture = androidx.camera.video.VideoCapture.withOutput(recorder)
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
                        onVideoCaptureReady(null)
                        onCameraError("No physical camera detected on this device.")
                        return@Runnable
                    }
                }
                provider.unbindAll()
                try {
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, videoCapture)
                    onVideoCaptureReady(videoCapture)
                } catch (vcErr: Exception) {
                    Log.w("ReactCameraRecorder", "VideoCapture bind failed, falling back to preview only", vcErr)
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, selector, preview)
                    onVideoCaptureReady(null)
                }
            } catch (e: Exception) {
                Log.w("ReactCameraRecorder", "Unable to bind CameraX recorder", e)
                if (!disposed) {
                    onVideoCaptureReady(null)
                    onCameraError(e.localizedMessage ?: "Camera unavailable.")
                }
            }
        }
        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            disposed = true
            onVideoCaptureReady(null)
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

/**
 * Binds CameraX Preview + YUV_420_888 ImageAnalysis for real-time RTMP/RTMPS hardware encoding
 * with optional live torch control on the back camera.
 */
@Composable
fun LiveCameraEncoderSurface(
    useFrontCamera: Boolean,
    torchEnabled: Boolean,
    onFrame: (androidx.camera.core.ImageProxy) -> Unit,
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
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val currentOnFrame = androidx.compose.runtime.rememberUpdatedState(onFrame)
    val analysisExecutor = remember {
        java.util.concurrent.Executors.newSingleThreadExecutor()
    }
    val cameraRef = remember {
        androidx.compose.runtime.mutableStateOf<androidx.camera.core.Camera?>(null)
    }

    androidx.compose.runtime.LaunchedEffect(cameraRef.value, torchEnabled, useFrontCamera) {
        val cam = cameraRef.value ?: return@LaunchedEffect
        try {
            if (cam.cameraInfo.hasFlashUnit()) {
                cam.cameraControl.enableTorch(torchEnabled && !useFrontCamera)
            }
        } catch (_: Exception) {
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                analysisExecutor.shutdownNow()
            } catch (_: Exception) {
            }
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
                val analysis = androidx.camera.core.ImageAnalysis.Builder()
                    .setOutputImageFormat(androidx.camera.core.ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                    .setBackpressureStrategy(androidx.camera.core.ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { useCase ->
                        useCase.setAnalyzer(analysisExecutor) { imageProxy ->
                            currentOnFrame.value(imageProxy)
                        }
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
                        cameraRef.value = null
                        onCameraError("No physical camera detected on this device.")
                        return@Runnable
                    }
                }
                provider.unbindAll()
                cameraRef.value = try {
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                } catch (err: Exception) {
                    Log.w("LiveCameraEncoder", "ImageAnalysis bind failed, preview only", err)
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, selector, preview)
                }
            } catch (e: Exception) {
                Log.w("LiveCameraEncoder", "Unable to bind live camera", e)
                if (!disposed) {
                    cameraRef.value = null
                    onCameraError(e.localizedMessage ?: "Camera unavailable.")
                }
            }
        }
        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            disposed = true
            cameraRef.value = null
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

