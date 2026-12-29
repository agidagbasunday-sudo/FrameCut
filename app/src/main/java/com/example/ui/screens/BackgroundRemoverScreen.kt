package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BackdropStyle
import com.example.data.BackgroundRemoverEngine
import com.example.data.BgRemovalConfig
import com.example.data.BgRemovalResult
import com.example.data.BgRemoveMode
import com.example.data.MediaUtils
import com.example.data.VideoProject
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.LuminousTeal
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceRaised
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun BackgroundRemoverScreen(
    sourceProject: VideoProject?,
    onBack: () -> Unit,
    onApplyCutoutToEditor: (cutoutUri: String, title: String) -> Unit,
    onNotice: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var sourceLabel by remember { mutableStateOf(sourceProject?.title ?: "Creator Desk Scene") }
    var result by remember { mutableStateOf<BgRemovalResult?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var showOriginal by remember { mutableStateOf(false) }

    var mode by remember { mutableStateOf(BgRemoveMode.AUTO_AI) }
    var sensitivity by remember { mutableFloatStateOf(0.50f) }
    var feather by remember { mutableFloatStateOf(0.35f) }
    var sampleColor by remember { mutableIntStateOf(android.graphics.Color.rgb(20, 30, 42)) }
    var backdropStyle by remember { mutableStateOf(BackdropStyle.TRANSPARENT) }
    var customBackdropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewSize by remember { mutableStateOf(IntSize.Zero) }

    // Initial frame load from project or bundled starter portrait/desk scene
    LaunchedEffect(sourceProject?.id, sourceProject?.sourceUri) {
        isProcessing = true
        val initial = if (sourceProject != null) {
            MediaUtils.loadFrameOrPoster(context, sourceProject, timeMs = sourceProject.trimStartMs, maxDimension = 960)
        } else {
            BackgroundRemoverEngine.loadBitmapFromRes(context, R.drawable.img_sample_creator_desk)
        }
        sourceBitmap = initial
        sourceLabel = sourceProject?.title ?: "Creator Desk Scene"
        isProcessing = initial == null
    }

    // Re-run background removal automatically whenever source or settings change (debounced)
    LaunchedEffect(sourceBitmap, mode, sensitivity, feather, sampleColor, backdropStyle, customBackdropBitmap) {
        val bmp = sourceBitmap ?: return@LaunchedEffect
        isProcessing = true
        delay(80L)
        val config = BgRemovalConfig(
            mode = mode,
            sensitivity = sensitivity,
            feather = feather,
            sampleColor = sampleColor,
            backdropStyle = backdropStyle,
            customBackdropBitmap = customBackdropBitmap,
        )
        result = BackgroundRemoverEngine.removeBackground(bmp, config)
        isProcessing = false
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val loaded = BackgroundRemoverEngine.loadBitmapFromUri(context, uri)
                if (loaded != null) {
                    sourceBitmap = loaded
                    sourceLabel = "Gallery Photo"
                    showOriginal = false
                    onNotice("Photo loaded. Processing cutout…")
                } else {
                    onNotice("Could not load selected photo.")
                }
            }
        }
    }

    val customBgPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bgBmp = BackgroundRemoverEngine.loadBitmapFromUri(context, uri)
                if (bgBmp != null) {
                    customBackdropBitmap = bgBmp
                    backdropStyle = BackdropStyle.CUSTOM_IMAGE
                    onNotice("Custom backdrop applied.")
                } else {
                    onNotice("Could not load backdrop image.")
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioVoid),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
        ) {
            // Top Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("bg_remover_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_bg_remover_back),
                            tint = TextPrimary,
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.bg_remover_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = sourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .testTag("bg_remover_pick_photo_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = stringResource(R.string.cd_pick_image),
                        tint = LuminousTeal,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Photo", color = LuminousTeal)
                }
            }

            // Scrollable Workspace
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                // Live Checkerboard Preview Stage
                Surface(
                    color = StudioSurface,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.large),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp)
                            .clip(MaterialTheme.shapes.large)
                            .onSizeChanged { previewSize = it }
                            .pointerInput(mode, sourceBitmap, previewSize) {
                                detectTapGestures { offset ->
                                    if (mode == BgRemoveMode.SMART_COLOR && sourceBitmap != null && previewSize.width > 0 && previewSize.height > 0) {
                                        val bmp = sourceBitmap!!
                                        val sampled = sampleBitmapPixelFit(bmp, offset, previewSize)
                                        if (sampled != null) {
                                            sampleColor = sampled
                                            showOriginal = false
                                            onNotice("Color key updated from tap.")
                                        }
                                    }
                                }
                            },
                    ) {
                        // Transparency checkerboard background
                        CheckerboardBackground(modifier = Modifier.fillMaxSize())

                        val shownBitmap = if (showOriginal) {
                            sourceBitmap
                        } else {
                            result?.compositedBitmap ?: sourceBitmap
                        }

                        if (shownBitmap != null) {
                            Image(
                                bitmap = shownBitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.cd_bg_remover_preview),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        // Engine & Coverage Pill (top-left)
                        val engineText = when {
                            showOriginal -> "ORIGINAL"
                            result != null -> "${result!!.engineUsed} · ${result!!.foregroundPercent}% FG"
                            else -> "READY"
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp),
                        ) {
                            StatusPill(
                                label = engineText,
                                color = if (showOriginal) AmberGold else LuminousTeal,
                                icon = if (showOriginal) Icons.Rounded.Image else Icons.Rounded.AutoAwesome,
                            )
                        }

                        // Before / After Toggle Pill (top-right)
                        Surface(
                            color = StudioVoid.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(20.dp))
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { showOriginal = !showOriginal }
                                .testTag("bg_remover_compare_toggle"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Compare,
                                    contentDescription = "Toggle before and after",
                                    tint = if (showOriginal) AmberGold else TextPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (showOriginal) "After" else "Before",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                )
                            }
                        }

                        // Processing indicator badge (bottom-center)
                        if (isProcessing) {
                            Surface(
                                color = StudioVoid.copy(alpha = 0.86f),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = LuminousTeal,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Cutting out subject…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary,
                                    )
                                }
                            }
                        } else if (mode == BgRemoveMode.SMART_COLOR) {
                            Surface(
                                color = StudioVoid.copy(alpha = 0.86f),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(Color(sampleColor))
                                            .border(1.dp, Color.White, CircleShape),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Colorize,
                                        contentDescription = null,
                                        tint = AmberGold,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Tap any background color in preview",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }

                // Sample Scene Switcher
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    listOf(
                        Triple(R.drawable.img_sample_creator_desk, "Desk", "Creator Desk"),
                        Triple(R.drawable.img_sample_neon_city, "Tokyo", "Tokyo Night"),
                        Triple(R.drawable.img_sample_alpine_drone, "Alpine", "Alpine Ridge"),
                        Triple(R.drawable.img_sample_live_stage, "Stage", "Live Stage"),
                    ).forEach { (resId, chipLabel, fullTitle) ->
                        FilterChip(
                            selected = sourceLabel == fullTitle,
                            onClick = {
                                scope.launch {
                                    val bmp = BackgroundRemoverEngine.loadBitmapFromRes(context, resId)
                                    if (bmp != null) {
                                        sourceBitmap = bmp
                                        sourceLabel = fullTitle
                                        showOriginal = false
                                    }
                                }
                            },
                            label = { Text(chipLabel, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LuminousTeal.copy(alpha = 0.2f),
                                selectedLabelColor = LuminousTeal,
                            ),
                        )
                    }
                }

                // Mode & Edge Controls Card
                Surface(
                    color = StudioSurface,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.large),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LayersClear,
                                contentDescription = null,
                                tint = ElectricCoral,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "CUTOUT MODE",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            BgRemoveMode.entries.forEach { m ->
                                val selected = mode == m
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        mode = m
                                        showOriginal = false
                                    },
                                    label = { Text(m.label) },
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    } else null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricCoral.copy(alpha = 0.2f),
                                        selectedLabelColor = ElectricCoral,
                                        selectedLeadingIconColor = ElectricCoral,
                                    ),
                                    modifier = Modifier.testTag("bg_mode_${m.name.lowercase()}"),
                                )
                            }
                        }

                        // Sensitivity Slider
                        Column {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Sensitivity", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                Text(
                                    text = "${(sensitivity * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LuminousTeal,
                                )
                            }
                            Slider(
                                value = sensitivity,
                                onValueChange = { sensitivity = it },
                                valueRange = 0.05f..0.95f,
                                colors = SliderDefaults.colors(
                                    thumbColor = ElectricCoral,
                                    activeTrackColor = ElectricCoral,
                                ),
                                modifier = Modifier.testTag("bg_sensitivity_slider"),
                            )
                        }

                        // Edge Feather Slider
                        Column {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Edge Feather", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                Text(
                                    text = "${(feather * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LuminousTeal,
                                )
                            }
                            Slider(
                                value = feather,
                                onValueChange = { feather = it },
                                valueRange = 0.0f..1.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = LuminousTeal,
                                    activeTrackColor = LuminousTeal,
                                ),
                                modifier = Modifier.testTag("bg_feather_slider"),
                            )
                        }
                    }
                }

                // Backdrop Replacement Card
                Surface(
                    color = StudioSurface,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.large),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Text(
                            text = "REPLACE BACKDROP",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            BackdropStyle.entries.forEach { style ->
                                val selected = backdropStyle == style
                                Surface(
                                    color = if (selected) LuminousTeal.copy(alpha = 0.16f) else StudioSurfaceRaised,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .border(
                                            1.dp,
                                            if (selected) LuminousTeal else StudioSurfaceBorder,
                                            RoundedCornerShape(10.dp),
                                        )
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (style == BackdropStyle.CUSTOM_IMAGE) {
                                                customBgPicker.launch(
                                                    PickVisualMediaRequest(
                                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                                    )
                                                )
                                            } else {
                                                backdropStyle = style
                                            }
                                            showOriginal = false
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("backdrop_${style.name.lowercase()}"),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val swatchColor = style.colorHex?.let { Color(it) }
                                        if (swatchColor != null) {
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(swatchColor)
                                                    .border(1.dp, StudioSurfaceBorder, CircleShape),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        Text(
                                            text = style.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) LuminousTeal else TextPrimary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            // Bottom Action Bar
            Surface(
                color = StudioSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StudioSurfaceBorder),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val outBmp = result?.compositedBitmap ?: return@OutlinedButton
                            if (isSaving) return@OutlinedButton
                            scope.launch {
                                isSaving = true
                                val saved = BackgroundRemoverEngine.savePngToGallery(
                                    context = context,
                                    bitmap = outBmp,
                                    displayName = "framecut_cutout",
                                )
                                isSaving = false
                                saved.onSuccess {
                                    onNotice("Saved PNG cutout to Pictures/FrameCut.")
                                }.onFailure { err ->
                                    onNotice(err.message ?: "Failed to save PNG.")
                                }
                            }
                        },
                        enabled = result != null && !isSaving && !isProcessing,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("bg_save_png_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = SuccessMint,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save PNG", color = SuccessMint)
                    }

                    Button(
                        onClick = {
                            val outBmp = result?.compositedBitmap ?: return@Button
                            if (isSaving) return@Button
                            scope.launch {
                                isSaving = true
                                val savedUri = BackgroundRemoverEngine.saveCutoutToInternal(
                                    context = context,
                                    bitmap = outBmp,
                                    prefix = "cutout",
                                )
                                isSaving = false
                                if (savedUri != null) {
                                    onApplyCutoutToEditor(savedUri, "$sourceLabel Cutout")
                                } else {
                                    onNotice("Could not save cutout file.")
                                }
                            }
                        },
                        enabled = result != null && !isSaving && !isProcessing,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("bg_use_in_editor_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MovieCreation,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Use in Editor")
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckerboardBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val tile = 22f
        val light = Color(0xFF28303E)
        val dark = Color(0xFF191F29)
        var y = 0f
        var row = 0
        while (y < size.height) {
            var x = 0f
            var col = 0
            while (x < size.width) {
                drawRect(
                    color = if ((row + col) % 2 == 0) light else dark,
                    topLeft = Offset(x, y),
                    size = Size(tile, tile),
                )
                x += tile
                col++
            }
            y += tile
            row++
        }
    }
}

private fun sampleBitmapPixelFit(bitmap: Bitmap, tapOffset: Offset, containerSize: IntSize): Int? {
    val cw = containerSize.width.toFloat()
    val ch = containerSize.height.toFloat()
    val bw = bitmap.width.toFloat()
    val bh = bitmap.height.toFloat()
    if (cw <= 0f || ch <= 0f || bw <= 0f || bh <= 0f) return null
    val scale = minOf(cw / bw, ch / bh)
    val drawnW = bw * scale
    val drawnH = bh * scale
    val left = (cw - drawnW) / 2f
    val top = (ch - drawnH) / 2f
    val rx = ((tapOffset.x - left) / scale).toInt()
    val ry = ((tapOffset.y - top) / scale).toInt()
    if (rx !in 0 until bitmap.width || ry !in 0 until bitmap.height) return null
    return bitmap.getPixel(rx, ry)
}
