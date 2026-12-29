package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EditorCatalog
import com.example.data.StickerOverlayItem
import com.example.data.TextOverlayItem
import com.example.data.VideoProject
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.LuminousTeal
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceRaised
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

@Composable
fun TextToolPanel(
    project: VideoProject,
    selectedTextId: String?,
    onSelectText: (String?) -> Unit,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
) {
    val active = project.textOverlays.firstOrNull { it.id == selectedTextId }
        ?: project.textOverlays.firstOrNull()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("TEXT & TITLES", style = MaterialTheme.typography.labelSmall, color = ElectricCoral)
            Button(
                onClick = {
                    val newId = "txt_${UUID.randomUUID().toString().take(6)}"
                    val item = TextOverlayItem(
                        id = newId,
                        text = "New Title",
                        styleId = "bold",
                        colorHex = 0xFFFFFFFFL,
                        bgEnabled = true,
                        yFrac = (0.28 + (project.textOverlays.size % 4) * 0.12).coerceIn(0.2, 0.8),
                    )
                    onUpdate { it.copy(textOverlays = it.textOverlays + item) }
                    onSelectText(newId)
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral, contentColor = TextPrimary),
                modifier = Modifier.testTag("add_text_overlay_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Text")
            }
        }

        if (project.textOverlays.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                project.textOverlays.forEach { item ->
                    FilterChip(
                        selected = active?.id == item.id,
                        onClick = { onSelectText(item.id) },
                        label = { Text(item.text.take(14).ifBlank { "Text" }) },
                    )
                }
            }
        }

        if (active == null) {
            Text(
                text = "Tap Add Text to place draggable titles, hooks, or animated labels directly on your video.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            return@Column
        }

        OutlinedTextField(
            value = active.text,
            onValueChange = { value ->
                onUpdate { p ->
                    p.copy(textOverlays = p.textOverlays.map { if (it.id == active.id) it.copy(text = value) else it })
                }
            },
            label = { Text("Overlay text (drag on preview)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("text_overlay_input"),
        )

        Text("Font Style", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            EditorCatalog.textStyles.forEach { style ->
                FilterChip(
                    selected = active.styleId == style.id,
                    onClick = {
                        onUpdate { p ->
                            p.copy(textOverlays = p.textOverlays.map {
                                if (it.id == active.id) it.copy(styleId = style.id) else it
                            })
                        }
                    },
                    label = { Text(style.label) },
                )
            }
        }

        Text("Color", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EditorCatalog.textColors.forEach { hex ->
                val selected = active.colorHex == hex
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) ElectricCoral else StudioSurfaceBorder,
                            shape = CircleShape,
                        )
                        .clickable {
                            onUpdate { p ->
                                p.copy(textOverlays = p.textOverlays.map {
                                    if (it.id == active.id) it.copy(colorHex = hex) else it
                                })
                            }
                        },
                )
            }
        }

        Text("Animation", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            EditorCatalog.textAnimations.forEach { anim ->
                FilterChip(
                    selected = active.animationId == anim.id,
                    onClick = {
                        onUpdate { p ->
                            p.copy(textOverlays = p.textOverlays.map {
                                if (it.id == active.id) it.copy(animationId = anim.id) else it
                            })
                        }
                    },
                    label = { Text(anim.label) },
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Background Pill", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Switch(
                checked = active.bgEnabled,
                onCheckedChange = { checked ->
                    onUpdate { p ->
                        p.copy(textOverlays = p.textOverlays.map {
                            if (it.id == active.id) it.copy(bgEnabled = checked) else it
                        })
                    }
                },
            )
        }

        ProSliderRow(
            label = "Size Scale",
            value = active.scale.toFloat(),
            valueRange = 0.6f..2.2f,
            valueLabel = String.format(Locale.US, "%.1fx", active.scale),
            onValueChange = { s ->
                onUpdate { p ->
                    p.copy(textOverlays = p.textOverlays.map {
                        if (it.id == active.id) it.copy(scale = s.toDouble()) else it
                    })
                }
            },
        )

        OutlinedButton(
            onClick = {
                onUpdate { p -> p.copy(textOverlays = p.textOverlays.filterNot { it.id == active.id }) }
                onSelectText(null)
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElectricCoral)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Remove Selected Text", color = ElectricCoral)
        }
    }
}

@Composable
fun StickersToolPanel(
    project: VideoProject,
    selectedStickerId: String?,
    onSelectSticker: (String?) -> Unit,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
) {
    var category by remember { mutableStateOf(EditorCatalog.stickerCategories.first()) }
    val filtered = remember(category) { EditorCatalog.stickers.filter { it.category == category } }
    val active = project.stickerOverlays.firstOrNull { it.id == selectedStickerId }
        ?: project.stickerOverlays.firstOrNull()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("STICKERS & BADGES", style = MaterialTheme.typography.labelSmall, color = AmberGold)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            EditorCatalog.stickerCategories.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(cat) },
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            filtered.forEach { preset ->
                Surface(
                    color = StudioSurfaceRaised,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(10.dp))
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            val id = "stk_${UUID.randomUUID().toString().take(6)}"
                            val item = StickerOverlayItem(
                                id = id,
                                glyph = preset.glyph,
                                category = preset.category,
                                xFrac = (0.3 + (project.stickerOverlays.size % 4) * 0.14).coerceIn(0.2, 0.8),
                                yFrac = (0.26 + (project.stickerOverlays.size % 3) * 0.15).coerceIn(0.2, 0.78),
                            )
                            onUpdate { it.copy(stickerOverlays = it.stickerOverlays + item) }
                            onSelectSticker(id)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = preset.glyph,
                            fontSize = if (preset.category == "Badges") 12.sp else 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (preset.category == "Badges") ElectricCoral else TextPrimary,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(preset.label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
        }

        if (active != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                project.stickerOverlays.forEach { s ->
                    FilterChip(
                        selected = active.id == s.id,
                        onClick = { onSelectSticker(s.id) },
                        label = { Text(s.glyph) },
                    )
                }
            }
            ProSliderRow(
                label = "Scale",
                value = active.scale.toFloat(),
                valueRange = 0.5f..2.5f,
                valueLabel = String.format(Locale.US, "%.1fx", active.scale),
                onValueChange = { s ->
                    onUpdate { p ->
                        p.copy(stickerOverlays = p.stickerOverlays.map {
                            if (it.id == active.id) it.copy(scale = s.toDouble()) else it
                        })
                    }
                },
            )
            ProSliderRow(
                label = "Rotation",
                value = active.rotationDeg.toFloat(),
                valueRange = -180f..180f,
                valueLabel = "${active.rotationDeg.toInt()}°",
                onValueChange = { r ->
                    onUpdate { p ->
                        p.copy(stickerOverlays = p.stickerOverlays.map {
                            if (it.id == active.id) it.copy(rotationDeg = r.toDouble()) else it
                        })
                    }
                },
            )
            OutlinedButton(
                onClick = {
                    onUpdate { p -> p.copy(stickerOverlays = p.stickerOverlays.filterNot { it.id == active.id }) }
                    onSelectSticker(null)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElectricCoral)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Delete Sticker", color = ElectricCoral)
            }
        }
    }
}

@Composable
fun OverlayPipToolPanel(
    project: VideoProject,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
    onNotice: (String) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val mime = context.contentResolver.getType(uri).orEmpty()
                val fallbackExt = if (mime.startsWith("video/", ignoreCase = true)) "mp4" else "jpg"
                val res = com.example.data.MediaImporter.importAsset(context, uri, "pip", fallbackExt)
                res.onSuccess { info ->
                    onUpdate { it.copy(overlayUri = info.localUri) }
                    onNotice("Added PiP overlay (${info.displayName}). Drag it on the preview.")
                }.onFailure { err ->
                    onNotice(err.localizedMessage ?: "Could not import overlay media.")
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("PIP / OVERLAY LAYER", style = MaterialTheme.typography.labelSmall, color = LuminousTeal)
        Button(
            onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            },
            colors = ButtonDefaults.buttonColors(containerColor = LuminousTeal, contentColor = StudioVoid),
            modifier = Modifier.fillMaxWidth().testTag("pick_pip_overlay_button"),
        ) {
            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (project.overlayUri.isNullOrBlank()) "Add Picture-in-Picture Media" else "Replace Overlay Media")
        }

        if (!project.overlayUri.isNullOrBlank()) {
            Text("Mask Shape", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorCatalog.overlayMasks.forEach { mask ->
                    FilterChip(
                        selected = project.overlayMask == mask,
                        onClick = { onUpdate { it.copy(overlayMask = mask) } },
                        label = { Text(mask.replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
            ProSliderRow(
                label = "Overlay Size",
                value = project.overlayScale.toFloat(),
                valueRange = 0.25f..0.9f,
                valueLabel = "${(project.overlayScale * 100).toInt()}%",
                onValueChange = { s -> onUpdate { it.copy(overlayScale = s.toDouble()) } },
            )
            ProSliderRow(
                label = "Opacity",
                value = project.overlayOpacity.toFloat(),
                valueRange = 0.1f..1f,
                valueLabel = "${(project.overlayOpacity * 100).toInt()}%",
                onValueChange = { o -> onUpdate { it.copy(overlayOpacity = o.toDouble()) } },
            )
            OutlinedButton(
                onClick = { onUpdate { it.copy(overlayUri = null) } },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElectricCoral)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Remove Overlay", color = ElectricCoral)
            }
        } else {
            Text(
                text = "Uses Android Photo Picker with zero storage permission. Drag the overlay directly on the canvas.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
    }
}

@Composable
fun ProSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(valueLabel, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = LuminousTeal,
                activeTrackColor = LuminousTeal,
            ),
        )
    }
}
