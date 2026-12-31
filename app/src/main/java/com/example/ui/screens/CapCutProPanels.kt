package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ContentCut
import com.example.data.MediaUtils
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.EditorCatalog
import com.example.data.KeyframePoint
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
fun EffectsToolPanel(
    project: VideoProject,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
    onNotice: (String) -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val bgPhotoPicker = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = com.example.data.MediaImporter.importAsset(context, uri, "ckbg", "jpg")
                res.onSuccess { info ->
                    onUpdate {
                        it.copy(
                            chromaKeyEnabled = true,
                            chromaKeyBgUri = info.localUri,
                        )
                    }
                    onNotice("Chroma Key background set: ${info.displayName}")
                }.onFailure { err ->
                    onNotice(err.localizedMessage ?: "Unable to import background photo.")
                }
            }
        }
    }

    var selectedCategory by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf("All")
    }
    val visibleEffects = androidx.compose.runtime.remember(selectedCategory) {
        if (selectedCategory == "All") EditorCatalog.effects
        else EditorCatalog.effects.filter { it.id == "none" || it.category == selectedCategory }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Chroma Key (Green Screen) Studio Card
        Surface(
            color = if (project.chromaKeyEnabled) Color(0xFF0A241A) else StudioSurfaceRaised,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.5.dp,
                    if (project.chromaKeyEnabled) Color(0xFF00D26A) else StudioSurfaceBorder,
                    RoundedCornerShape(12.dp),
                ),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CHROMA KEY (GREEN SCREEN)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF00E676),
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (project.chromaKeyEnabled) "Live GPU keying active" else "Remove green, blue, or solid backgrounds",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Switch(
                        checked = project.chromaKeyEnabled,
                        onCheckedChange = { enabled ->
                            onUpdate { it.copy(chromaKeyEnabled = enabled) }
                            if (enabled) onNotice("Chroma Key ON — pick screen color & tune sliders.")
                        },
                        modifier = Modifier.testTag("chroma_key_toggle"),
                    )
                }

                if (project.chromaKeyEnabled) {
                    // Key Color Swatches
                    Text("Screen Color to Remove", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        EditorCatalog.chromaKeyColors.forEach { preset ->
                            val selected = project.chromaKeyColorHex == preset.colorHex
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(36.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(Color(preset.colorHex))
                                        .border(
                                            if (selected) 2.5.dp else 1.dp,
                                            if (selected) ElectricCoral else Color.White.copy(alpha = 0.45f),
                                            androidx.compose.foundation.shape.CircleShape,
                                        )
                                        .clickable {
                                            onUpdate { it.copy(chromaKeyColorHex = preset.colorHex) }
                                        }
                                        .testTag("chroma_color_${preset.id}"),
                                )
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) TextPrimary else TextSecondary,
                                )
                            }
                        }
                    }

                    // Precision Keying Sliders
                    ProSliderRow(
                        label = "Key Intensity",
                        value = project.chromaKeyIntensity.toFloat(),
                        valueRange = 0.02f..0.65f,
                        valueLabel = "${((project.chromaKeyIntensity / 0.65) * 100).toInt()}%",
                        onValueChange = { v -> onUpdate { it.copy(chromaKeyIntensity = v.toDouble()) } },
                    )
                    ProSliderRow(
                        label = "Edge Smooth",
                        value = project.chromaKeySmoothness.toFloat(),
                        valueRange = 0.01f..0.40f,
                        valueLabel = "${((project.chromaKeySmoothness / 0.40) * 100).toInt()}%",
                        onValueChange = { v -> onUpdate { it.copy(chromaKeySmoothness = v.toDouble()) } },
                    )
                    ProSliderRow(
                        label = "Spill Cleanup",
                        value = project.chromaKeySpill.toFloat(),
                        valueRange = 0f..1f,
                        valueLabel = "${(project.chromaKeySpill * 100).toInt()}%",
                        onValueChange = { v -> onUpdate { it.copy(chromaKeySpill = v.toDouble()) } },
                    )

                    // Replacement Background Presets + Custom Photo
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Replacement Background", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        OutlinedButton(
                            onClick = {
                                bgPhotoPicker.launch(
                                    androidx.activity.result.PickVisualMediaRequest(
                                        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            modifier = Modifier.testTag("chroma_pick_bg_button"),
                        ) {
                            Text(if (project.chromaKeyBgUri.isNullOrBlank()) "Pick Photo" else "Change Photo")
                        }
                    }

                    if (!project.chromaKeyBgUri.isNullOrBlank()) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                "Custom background photo active",
                                style = MaterialTheme.typography.labelSmall,
                                color = LuminousTeal,
                            )
                            OutlinedButton(
                                onClick = { onUpdate { it.copy(chromaKeyBgUri = null) } },
                                modifier = Modifier.testTag("chroma_clear_bg_button"),
                            ) {
                                Text("Use Preset")
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        EditorCatalog.chromaKeyBackgrounds.forEach { bg ->
                            val selected = project.chromaKeyBgUri.isNullOrBlank() && project.chromaKeyBgId == bg.id
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Brush.verticalGradient(listOf(Color(bg.topHex), Color(bg.bottomHex))))
                                        .border(
                                            if (selected) 2.dp else 1.dp,
                                            if (selected) LuminousTeal else StudioSurfaceBorder,
                                            RoundedCornerShape(8.dp),
                                        )
                                        .clickable {
                                            onUpdate { it.copy(chromaKeyBgId = bg.id, chromaKeyBgUri = null) }
                                        }
                                        .testTag("chroma_bg_${bg.id}"),
                                )
                                Text(
                                    text = bg.label.take(8),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) LuminousTeal else TextSecondary,
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            onUpdate {
                                it.copy(
                                    chromaKeyColorHex = 0xFF00B140L,
                                    chromaKeyIntensity = 0.28,
                                    chromaKeySmoothness = 0.14,
                                    chromaKeySpill = 0.55,
                                    chromaKeyBgId = "studio_dark",
                                    chromaKeyBgUri = null,
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("chroma_reset_button"),
                    ) {
                        Text("Reset Chroma Key Defaults")
                    }
                }
            }
        }

        // Standard Real-Time VFX Grid
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                "REAL-TIME VFX (${EditorCatalog.effects.size - 1})",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricCoral,
            )
            if (project.effectId != "none") {
                OutlinedButton(
                    onClick = { onUpdate { it.copy(effectId = "none") } },
                    modifier = Modifier.testTag("clear_effect_button"),
                ) {
                    Text("Clear FX")
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            EditorCatalog.effectCategories.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) },
                    modifier = Modifier.testTag("fx_cat_${cat.lowercase()}"),
                )
            }
        }
        visibleEffects.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { fx ->
                    val selected = project.effectId == fx.id
                    Surface(
                        color = if (selected) ElectricCoral.copy(alpha = 0.16f) else StudioSurfaceRaised,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .border(
                                1.dp,
                                if (selected) ElectricCoral else StudioSurfaceBorder,
                                RoundedCornerShape(10.dp),
                            )
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onUpdate { it.copy(effectId = fx.id) } }
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                            .testTag("fx_tile_${fx.id}"),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = fx.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) ElectricCoral else LuminousTeal,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = fx.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) TextPrimary else TextSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
                repeat(3 - row.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        if (project.effectId != "none") {
            ProSliderRow(
                label = "Effect Intensity",
                value = project.effectIntensity.toFloat(),
                valueRange = 0.1f..1f,
                valueLabel = "${(project.effectIntensity * 100).toInt()}%",
                onValueChange = { v -> onUpdate { it.copy(effectIntensity = v.toDouble()) } },
            )
        }
    }
}

@Composable
fun VolumeToolPanel(
    project: VideoProject,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
    onNotice: (String) -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("CLIP VOLUME & DYNAMICS", style = MaterialTheme.typography.labelSmall, color = LuminousTeal)

        ProSliderRow(
            label = "Clip Volume (up to 200% Boost)",
            value = project.audioVolume.toFloat(),
            valueRange = 0f..2f,
            valueLabel = "${(project.audioVolume * 100).toInt()}%",
        ) { v ->
            onUpdate { it.copy(audioVolume = v.toDouble(), muteOriginalAudio = false) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1.0 to "100%", 1.5 to "150%", 2.0 to "200%").forEach { (vol, label) ->
                FilterChip(
                    selected = kotlin.math.abs(project.audioVolume - vol) < 0.08,
                    onClick = {
                        onUpdate { it.copy(audioVolume = vol, muteOriginalAudio = false) }
                        onNotice("Volume set to $label")
                    },
                    label = { Text(label) },
                    modifier = Modifier.testTag("volume_boost_${(vol * 100).toInt()}"),
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Voice Enhancer", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                Text("Boost vocal clarity & cut low rumble", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            Switch(
                checked = project.voiceEnhancerEnabled,
                onCheckedChange = { on ->
                    onUpdate { it.copy(voiceEnhancerEnabled = on) }
                    onNotice(if (on) "Voice Enhancer ON" else "Voice Enhancer OFF")
                },
                modifier = Modifier.testTag("volume_voice_enhancer_switch"),
            )
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Mute Original Audio", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                Text("Silence clip mic track completely", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            Switch(
                checked = project.muteOriginalAudio,
                onCheckedChange = { m ->
                    onUpdate { it.copy(muteOriginalAudio = m) }
                    if (m) onNotice("Clip original audio muted.")
                    else onNotice("Clip audio restored.")
                },
                modifier = Modifier.testTag("mute_audio_switch"),
            )
        }

        ProSliderRow(
            label = "Audio Fade In",
            value = project.audioFadeInSec.toFloat(),
            valueRange = 0f..5f,
            valueLabel = String.format(Locale.US, "%.1fs", project.audioFadeInSec),
        ) { v ->
            onUpdate { it.copy(audioFadeInSec = v.toDouble()) }
        }

        ProSliderRow(
            label = "Audio Fade Out",
            value = project.audioFadeOutSec.toFloat(),
            valueRange = 0f..5f,
            valueLabel = String.format(Locale.US, "%.1fs", project.audioFadeOutSec),
        ) { v ->
            onUpdate { it.copy(audioFadeOutSec = v.toDouble()) }
        }

        // Background Noise Reduction Studio Card
        Surface(
            color = if (project.noiseReductionEnabled) Color(0xFF0C2229) else StudioSurfaceRaised,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.5.dp,
                    if (project.noiseReductionEnabled) LuminousTeal else StudioSurfaceBorder,
                    RoundedCornerShape(12.dp),
                ),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val floorDb = -(project.noiseReductionStrength * 28.0).toInt()
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NOISE REDUCTION",
                            style = MaterialTheme.typography.labelSmall,
                            color = LuminousTeal,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (project.noiseReductionEnabled) {
                                "Active · ${floorDb} dB background floor"
                            } else {
                                "Removes hiss, fan hum, wind & room noise"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Switch(
                        checked = project.noiseReductionEnabled,
                        onCheckedChange = { enabled ->
                            onUpdate { it.copy(noiseReductionEnabled = enabled) }
                            if (enabled) onNotice("Noise Reduction ON — real-time cleanup active.")
                        },
                        modifier = Modifier.testTag("volume_noise_reduction_toggle"),
                    )
                }

                if (project.noiseReductionEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Light" to 0.30, "Studio" to 0.60, "Heavy" to 0.90).forEach { (label, level) ->
                            val selected = kotlin.math.abs(project.noiseReductionStrength - level) < 0.08
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdate { it.copy(noiseReductionStrength = level) } },
                                label = { Text(label) },
                                modifier = Modifier.testTag("volume_nr_preset_${label.lowercase()}"),
                            )
                        }
                    }

                    ProSliderRow(
                        label = "Suppression",
                        value = project.noiseReductionStrength.toFloat(),
                        valueRange = 0.05f..1f,
                        valueLabel = "${(project.noiseReductionStrength * 100).toInt()}%",
                        onValueChange = { v -> onUpdate { it.copy(noiseReductionStrength = v.toDouble()) } },
                    )

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Low-Cut Rumble Filter (85 Hz)", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            Text("Cuts wind gusts, desk thumps & AC hum", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Switch(
                            checked = project.noiseHighPassEnabled,
                            onCheckedChange = { hp -> onUpdate { it.copy(noiseHighPassEnabled = hp) } },
                            modifier = Modifier.testTag("volume_noise_highpass_toggle"),
                        )
                    }
                }
            }
        }

        // 5-Band Parametric Audio Equalizer Studio Card
        val safeBands = remember(project.eqBandsDb) {
            List(5) { idx -> project.eqBandsDb.getOrElse(idx) { 0.0 }.toFloat().coerceIn(-12f, 12f) }
        }
        val isEqActive = safeBands.any { kotlin.math.abs(it) >= 0.1f }

        Surface(
            color = StudioSurfaceRaised,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.5.dp,
                    if (isEqActive) AmberGold else StudioSurfaceBorder,
                    RoundedCornerShape(12.dp),
                ),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "5-BAND EQUALIZER (EQ)",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (isEqActive) "Live biquad EQ · ${EditorCatalog.eqPresetById(project.eqPresetId).label}"
                            else "Flat studio response (±12 dB)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onUpdate {
                                it.copy(
                                    eqPresetId = "flat",
                                    eqBandsDb = listOf(0.0, 0.0, 0.0, 0.0, 0.0),
                                )
                            }
                        },
                        modifier = Modifier.testTag("volume_eq_reset_button"),
                    ) {
                        Text("Flat")
                    }
                }

                // Preset Chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    EditorCatalog.eqPresets.forEach { preset ->
                        FilterChip(
                            selected = project.eqPresetId == preset.id,
                            onClick = {
                                onUpdate {
                                    it.copy(
                                        eqPresetId = preset.id,
                                        eqBandsDb = preset.bandsDb.map { it.toDouble() },
                                    )
                                }
                                onNotice("EQ preset: ${preset.label}")
                            },
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("volume_eq_preset_${preset.id}"),
                        )
                    }
                }

                // 5 Frequency Band Sliders (60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz)
                val bandLabels = listOf("60 Hz (Sub)", "230 Hz (Bass)", "910 Hz (Mids)", "3.6 kHz (Presence)", "14 kHz (Air)")
                safeBands.forEachIndexed { idx, gainDb ->
                    ProSliderRow(
                        label = bandLabels.getOrElse(idx) { "Band $idx" },
                        value = gainDb,
                        valueRange = -12f..12f,
                        valueLabel = String.format(Locale.US, "%+.1f dB", gainDb),
                        onValueChange = { newVal ->
                            val updated = safeBands.toMutableList()
                            updated[idx] = newVal
                            onUpdate {
                                it.copy(
                                    eqPresetId = "custom",
                                    eqBandsDb = updated.map { b -> b.toDouble() },
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun MediaToolPanel(
    project: VideoProject,
    playheadMs: Long,
    onAddClip: () -> Unit,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
    onSplit: () -> Unit,
    onDuplicate: () -> Unit,
    onDeleteClip: () -> Unit,
    onFreezeFrame: () -> Unit,
    onResetTrim: () -> Unit,
    onReplaceClip: () -> Unit = {},
    onSwitchLeft: () -> Unit = {},
    onSwitchRight: () -> Unit = {},
    onCaptureFrame: () -> Unit = {},
    onNotice: (String) -> Unit,
) {
    val clips = project.resolvedClips()
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("TIMELINE MEDIA & CLIPS", style = MaterialTheme.typography.labelSmall, color = LuminousTeal)

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Button(
                onClick = onAddClip,
                colors = ButtonDefaults.buttonColors(containerColor = LuminousTeal, contentColor = StudioVoid),
                modifier = Modifier
                    .weight(1f)
                    .testTag("media_add_clip_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Clip")
            }

            OutlinedButton(
                onClick = onReplaceClip,
                modifier = Modifier.testTag("media_replace_clip_button"),
            ) {
                Text("Replace")
            }

            OutlinedButton(
                onClick = onResetTrim,
                modifier = Modifier.testTag("media_reset_trim_button"),
            ) {
                Text("Full")
            }
        }

        // Clip count & actions
        Text(
            text = "Active Clips (${clips.size.coerceAtLeast(1)})",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            Button(
                onClick = onSplit,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                modifier = Modifier.testTag("media_split_button"),
            ) {
                Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Split ${MediaUtils.formatTimecode(playheadMs).take(5)}")
            }

            OutlinedButton(
                onClick = onDuplicate,
                modifier = Modifier.testTag("media_duplicate_button"),
            ) {
                Text("Duplicate")
            }

            OutlinedButton(
                onClick = onFreezeFrame,
                modifier = Modifier.testTag("media_freeze_button"),
            ) {
                Text("Freeze")
            }

            OutlinedButton(
                onClick = onCaptureFrame,
                modifier = Modifier.testTag("media_capture_button"),
            ) {
                Text("Capture")
            }

            if (clips.size > 1) {
                OutlinedButton(
                    onClick = onSwitchLeft,
                    modifier = Modifier.testTag("media_switch_left_button"),
                ) {
                    Text("⇄ Left")
                }
                OutlinedButton(
                    onClick = onSwitchRight,
                    modifier = Modifier.testTag("media_switch_right_button"),
                ) {
                    Text("Right ⇄")
                }
                OutlinedButton(
                    onClick = onDeleteClip,
                    modifier = Modifier.testTag("media_delete_clip_button"),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = ElectricCoral, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Delete", color = ElectricCoral)
                }
            }
        }
    }
}

@Composable
fun CropToolPanel(
    project: VideoProject,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
) {
    CanvasTransformToolPanel(project = project, onUpdate = onUpdate)
}


@Composable
fun AdjustProToolPanel(
    project: VideoProject,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("COLOR ADJUST PRO", style = MaterialTheme.typography.labelSmall, color = LuminousTeal)
            OutlinedButton(
                onClick = {
                    onUpdate {
                        it.copy(
                            brightness = 0.0, contrast = 1.0, saturation = 1.0,
                            warmth = 0.0, tint = 0.0, vignette = 0.0,
                            sharpen = 0.0, opacity = 1.0,
                        )
                    }
                },
            ) {
                Text("Reset All")
            }
        }
        ProSliderRow("Exposure", project.brightness.toFloat(), -0.45f..0.45f,
            String.format(Locale.US, "%+.2f", project.brightness)) { v ->
            onUpdate { it.copy(brightness = v.toDouble()) }
        }
        ProSliderRow("Contrast", project.contrast.toFloat(), 0.5f..1.8f,
            String.format(Locale.US, "%.2f", project.contrast)) { v ->
            onUpdate { it.copy(contrast = v.toDouble()) }
        }
        ProSliderRow("Saturation", project.saturation.toFloat(), 0f..2f,
            String.format(Locale.US, "%.2f", project.saturation)) { v ->
            onUpdate { it.copy(saturation = v.toDouble()) }
        }
        ProSliderRow("Warmth", project.warmth.toFloat(), -1f..1f,
            String.format(Locale.US, "%+.2f", project.warmth)) { v ->
            onUpdate { it.copy(warmth = v.toDouble()) }
        }
        ProSliderRow("Tint", project.tint.toFloat(), -1f..1f,
            String.format(Locale.US, "%+.2f", project.tint)) { v ->
            onUpdate { it.copy(tint = v.toDouble()) }
        }
        ProSliderRow("Vignette", project.vignette.toFloat(), 0f..1f,
            "${(project.vignette * 100).toInt()}%") { v ->
            onUpdate { it.copy(vignette = v.toDouble()) }
        }
        ProSliderRow("Sharpen", project.sharpen.toFloat(), 0f..1f,
            "${(project.sharpen * 100).toInt()}%") { v ->
            onUpdate { it.copy(sharpen = v.toDouble()) }
        }
        ProSliderRow("Clip Opacity", project.opacity.toFloat(), 0.1f..1f,
            "${(project.opacity * 100).toInt()}%") { v ->
            onUpdate { it.copy(opacity = v.toDouble()) }
        }
    }
}

@Composable
fun AudioToolPanel(
    project: VideoProject,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
    onNotice: (String) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = com.example.data.MediaImporter.importAsset(context, uri, "aud", "mp3")
                res.onSuccess { info ->
                    onUpdate {
                        it.copy(
                            audioTrackUri = info.localUri,
                            audioTrackLabel = info.displayName,
                        )
                    }
                    onNotice("Imported audio: ${info.displayName}")
                }.onFailure { err ->
                    onNotice(err.localizedMessage ?: "Could not import audio file.")
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("AUDIO, MUSIC & VOICE FX", style = MaterialTheme.typography.labelSmall, color = LuminousTeal)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                colors = ButtonDefaults.buttonColors(containerColor = LuminousTeal, contentColor = StudioVoid),
                modifier = Modifier.weight(1f).testTag("import_audio_button"),
            ) {
                Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(project.audioTrackLabel?.let { "Track: $it" } ?: "Import Audio File", maxLines = 1)
            }
            if (!project.audioTrackUri.isNullOrBlank()) {
                OutlinedButton(
                    onClick = {
                        onUpdate { it.copy(audioTrackUri = null, audioTrackLabel = null) }
                        onNotice("Removed imported audio track.")
                    },
                    modifier = Modifier.testTag("remove_audio_button"),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Remove audio", tint = ElectricCoral, modifier = Modifier.size(18.dp))
                }
            }
        }

        Text("Studio Sound Presets", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            EditorCatalog.audioTracks.forEach { tr ->
                FilterChip(
                    selected = project.audioTrackLabel == tr.label,
                    onClick = {
                        scope.launch {
                            onNotice("Generating loop: ${tr.label}...")
                            val wavUri = com.example.data.AudioSynthGenerator.getOrCreateTrackUri(context, tr)
                            onUpdate {
                                it.copy(
                                    audioTrackUri = wavUri,
                                    audioTrackLabel = tr.label,
                                    beatMarkersEnabled = true,
                                )
                            }
                            onNotice("Playing live loop: ${tr.label} (${tr.bpm} BPM)")
                        }
                    },
                    label = { Text("${tr.label} · ${tr.bpm}") },
                )
            }
        }

        ProSliderRow("Volume", project.audioVolume.toFloat(), 0f..2f,
            "${(project.audioVolume * 100).toInt()}%") { v ->
            onUpdate { it.copy(audioVolume = v.toDouble()) }
        }
        ProSliderRow("Fade In (s)", project.audioFadeInSec.toFloat(), 0f..5f,
            String.format(Locale.US, "%.1fs", project.audioFadeInSec)) { v ->
            onUpdate { it.copy(audioFadeInSec = v.toDouble()) }
        }
        ProSliderRow("Fade Out (s)", project.audioFadeOutSec.toFloat(), 0f..5f,
            String.format(Locale.US, "%.1fs", project.audioFadeOutSec)) { v ->
            onUpdate { it.copy(audioFadeOutSec = v.toDouble()) }
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Mute Original Clip Audio", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Switch(
                checked = project.muteOriginalAudio,
                onCheckedChange = { m -> onUpdate { it.copy(muteOriginalAudio = m) } },
            )
        }
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Timeline Beat Markers", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Switch(
                checked = project.beatMarkersEnabled,
                onCheckedChange = { b -> onUpdate { it.copy(beatMarkersEnabled = b) } },
            )
        }

        Text("Voice Effects", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            EditorCatalog.voiceEffects.forEach { fx ->
                FilterChip(
                    selected = project.voiceEffectId == fx.id,
                    onClick = {
                        onUpdate { it.copy(voiceEffectId = fx.id) }
                        onNotice(
                            if (fx.id == "original") "Voice FX cleared (Natural)."
                            else "Voice FX active: ${fx.label}"
                        )
                    },
                    label = { Text(fx.label) },
                )
            }
        }

        // Background Noise Reduction Studio Card
        Surface(
            color = if (project.noiseReductionEnabled) Color(0xFF0C2229) else StudioSurfaceRaised,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.5.dp,
                    if (project.noiseReductionEnabled) LuminousTeal else StudioSurfaceBorder,
                    RoundedCornerShape(12.dp),
                ),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val floorDb = -(project.noiseReductionStrength * 28.0).toInt()
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NOISE REDUCTION",
                            style = MaterialTheme.typography.labelSmall,
                            color = LuminousTeal,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (project.noiseReductionEnabled) {
                                "Active · ${floorDb} dB background floor"
                            } else {
                                "Removes hiss, fan hum, wind & room noise"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Switch(
                        checked = project.noiseReductionEnabled,
                        onCheckedChange = { enabled ->
                            onUpdate { it.copy(noiseReductionEnabled = enabled) }
                            if (enabled) onNotice("Noise Reduction ON — real-time cleanup active.")
                        },
                        modifier = Modifier.testTag("noise_reduction_toggle"),
                    )
                }

                if (project.noiseReductionEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Light" to 0.30, "Studio" to 0.60, "Heavy" to 0.90).forEach { (label, level) ->
                            val selected = kotlin.math.abs(project.noiseReductionStrength - level) < 0.08
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdate { it.copy(noiseReductionStrength = level) } },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nr_preset_${label.lowercase()}"),
                            )
                        }
                    }

                    ProSliderRow(
                        label = "Suppression",
                        value = project.noiseReductionStrength.toFloat(),
                        valueRange = 0.05f..1f,
                        valueLabel = "${(project.noiseReductionStrength * 100).toInt()}%",
                        onValueChange = { v -> onUpdate { it.copy(noiseReductionStrength = v.toDouble()) } },
                    )

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Low-Cut Rumble Filter (85 Hz)", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            Text("Cuts wind gusts, desk thumps & AC hum", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Switch(
                            checked = project.noiseHighPassEnabled,
                            onCheckedChange = { hp -> onUpdate { it.copy(noiseHighPassEnabled = hp) } },
                            modifier = Modifier.testTag("noise_highpass_toggle"),
                        )
                    }
                }
            }
        }

        // 5-Band Parametric Audio Equalizer Studio Card
        val safeBands = remember(project.eqBandsDb) {
            List(5) { idx -> project.eqBandsDb.getOrElse(idx) { 0.0 }.toFloat().coerceIn(-12f, 12f) }
        }
        val isEqActive = safeBands.any { kotlin.math.abs(it) >= 0.1f }

        Surface(
            color = StudioSurfaceRaised,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.5.dp,
                    if (isEqActive) AmberGold else StudioSurfaceBorder,
                    RoundedCornerShape(12.dp),
                ),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "5-BAND EQUALIZER (EQ)",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (isEqActive) "Live biquad EQ · ${EditorCatalog.eqPresetById(project.eqPresetId).label}"
                            else "Flat studio response (±12 dB)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onUpdate {
                                it.copy(
                                    eqPresetId = "flat",
                                    eqBandsDb = listOf(0.0, 0.0, 0.0, 0.0, 0.0),
                                )
                            }
                        },
                        modifier = Modifier.testTag("eq_reset_button"),
                    ) {
                        Text("Flat")
                    }
                }

                // Preset Chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    EditorCatalog.eqPresets.forEach { preset ->
                        FilterChip(
                            selected = project.eqPresetId == preset.id,
                            onClick = {
                                onUpdate {
                                    it.copy(
                                        eqPresetId = preset.id,
                                        eqBandsDb = preset.bandsDb.map { v -> v.toDouble() },
                                    )
                                }
                            },
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("eq_preset_${preset.id}"),
                        )
                    }
                }

                // Live Frequency Response Curve Graph
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0A0F18))
                        .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    val midY = size.height / 2f
                    // 0 dB center line and ±6 dB guide lines
                    drawLine(Color.White.copy(alpha = 0.16f), Offset(0f, midY), Offset(size.width, midY), 1.5f)
                    drawLine(Color.White.copy(alpha = 0.07f), Offset(0f, size.height * 0.25f), Offset(size.width, size.height * 0.25f), 1f)
                    drawLine(Color.White.copy(alpha = 0.07f), Offset(0f, size.height * 0.75f), Offset(size.width, size.height * 0.75f), 1f)

                    val pts = safeBands.mapIndexed { idx, db ->
                        val x = (idx.toFloat() / (safeBands.size - 1)) * size.width
                        val norm = (db / 12f).coerceIn(-1f, 1f)
                        val y = midY - norm * (size.height * 0.44f)
                        Offset(x, y)
                    }
                    if (pts.size >= 2) {
                        val curvePath = Path().apply {
                            moveTo(pts.first().x, pts.first().y)
                            for (i in 0 until pts.lastIndex) {
                                val p0 = pts[i]
                                val p1 = pts[i + 1]
                                val cx = (p0.x + p1.x) / 2f
                                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                            }
                        }
                        val fillPath = Path().apply {
                            addPath(curvePath)
                            lineTo(size.width, midY)
                            lineTo(0f, midY)
                            close()
                        }
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                listOf(LuminousTeal.copy(alpha = 0.28f), Color.Transparent)
                            ),
                        )
                        drawPath(path = curvePath, color = LuminousTeal, style = Stroke(width = 4f))
                        pts.forEachIndexed { idx, p ->
                            val dotColor = if (kotlin.math.abs(safeBands[idx]) >= 0.2f) AmberGold else LuminousTeal
                            drawCircle(color = dotColor, radius = 6.5f, center = p)
                            drawCircle(color = Color(0xFF0A0F18), radius = 3f, center = p)
                        }
                    }
                }

                // 5 Precision Band Faders
                EditorCatalog.eqBandLabels.forEachIndexed { idx, freqLabel ->
                    val db = safeBands[idx]
                    val dbStr = String.format(Locale.US, "%+.0f dB", db)
                    ProSliderRow(
                        label = freqLabel,
                        value = db,
                        valueRange = -12f..12f,
                        valueLabel = if (kotlin.math.abs(db) < 0.2f) "0 dB" else dbStr,
                        onValueChange = { v ->
                            onUpdate { p ->
                                val next = List(5) { i ->
                                    if (i == idx) v.toDouble().coerceIn(-12.0, 12.0)
                                    else p.eqBandsDb.getOrElse(i) { 0.0 }
                                }
                                p.copy(eqPresetId = "custom", eqBandsDb = next)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun CanvasTransformToolPanel(
    project: VideoProject,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("CANVAS & TRANSFORM", style = MaterialTheme.typography.labelSmall, color = AmberGold)
        Text("Aspect Ratio", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            EditorCatalog.aspectRatios.forEach { ratio ->
                FilterChip(
                    selected = project.aspectRatio == ratio,
                    onClick = { onUpdate { it.copy(aspectRatio = ratio) } },
                    label = { Text(ratio) },
                )
            }
        }

        Text("Canvas Background", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            EditorCatalog.canvasBgs.forEach { bg ->
                val selected = project.canvasBgId == bg.id
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.linearGradient(listOf(Color(bg.startHex), Color(bg.endHex)))
                            )
                            .border(
                                if (selected) 2.dp else 1.dp,
                                if (selected) ElectricCoral else StudioSurfaceBorder,
                                RoundedCornerShape(8.dp),
                            )
                            .clickable { onUpdate { it.copy(canvasBgId = bg.id) } },
                    )
                    Text(bg.label.take(8), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }

        ProSliderRow("Zoom / Scale", project.zoomScale.toFloat(), 0.5f..2.5f,
            String.format(Locale.US, "%.2fx", project.zoomScale)) { v ->
            onUpdate { it.copy(zoomScale = v.toDouble()) }
        }
        ProSliderRow("Tilt / Rotation", project.rotationDeg.toFloat(), -180f..180f,
            "${project.rotationDeg.toInt()}°") { v ->
            onUpdate { it.copy(rotationDeg = v.toDouble()) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { onUpdate { it.copy(rotationDeg = (it.rotationDeg + 90.0) % 360.0) } },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.Rotate90DegreesCw, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("90°")
            }
            OutlinedButton(
                onClick = { onUpdate { it.copy(flipHorizontal = !it.flipHorizontal) } },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Flip H")
            }
            OutlinedButton(
                onClick = { onUpdate { it.copy(flipVertical = !it.flipVertical) } },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Flip V")
            }
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Show Aspect-Safe Grid Guides", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Switch(
                checked = project.showGuides,
                onCheckedChange = { g -> onUpdate { it.copy(showGuides = g) } },
            )
        }
    }
}

@Composable
fun SpeedCurveToolPanel(
    project: VideoProject,
    playFrac: Float,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
    onFreezeFrame: () -> Unit,
) {
    val activeCurve = EditorCatalog.speedCurveById(project.speedCurveId)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("SPEED CURVE & PLAYBACK", style = MaterialTheme.typography.labelSmall, color = ElectricCoral)

        ProSliderRow("Base Speed", project.playbackSpeed.toFloat(), 0.2f..4.0f,
            String.format(Locale.US, "%.1fx", project.playbackSpeed)) { v ->
            onUpdate { it.copy(playbackSpeed = v.toDouble()) }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            listOf(0.5, 1.0, 1.5, 2.0, 4.0).forEach { spd ->
                FilterChip(
                    selected = kotlin.math.abs(project.playbackSpeed - spd) < 0.05,
                    onClick = { onUpdate { it.copy(playbackSpeed = spd) } },
                    label = { Text("${spd}x") },
                )
            }
        }

        Text("Curve Ramp Presets", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            EditorCatalog.speedCurves.forEach { curve ->
                FilterChip(
                    selected = project.speedCurveId == curve.id,
                    onClick = { onUpdate { it.copy(speedCurveId = curve.id) } },
                    label = { Text(curve.label) },
                )
            }
        }

        // Visual Speed Curve graph
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(StudioSurfaceRaised)
                .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(8.dp))
                .padding(8.dp),
        ) {
            val pts = activeCurve.points
            if (pts.size >= 2) {
                val path = Path()
                pts.forEachIndexed { idx, value ->
                    val x = (idx.toFloat() / (pts.size - 1)) * size.width
                    val y = size.height - ((value / 3.2f).coerceIn(0.05f, 0.95f) * size.height)
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color = LuminousTeal, style = Stroke(width = 4f))
                val curSpeed = EditorCatalog.sampleSpeedCurve(activeCurve.id, playFrac)
                val cx = playFrac.coerceIn(0f, 1f) * size.width
                val cy = size.height - ((curSpeed / 3.2f).coerceIn(0.05f, 0.95f) * size.height)
                drawCircle(color = ElectricCoral, radius = 7f, center = Offset(cx, cy))
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { onUpdate { it.copy(isReversed = !it.isReversed) } },
                modifier = Modifier.weight(1f),
            ) {
                Text(if (project.isReversed) "Reverse: ON" else "Reverse: OFF",
                    color = if (project.isReversed) ElectricCoral else TextPrimary)
            }
            OutlinedButton(
                onClick = onFreezeFrame,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.AcUnit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Freeze (${project.freezeFrameCount})")
            }
        }
    }
}

@Composable
fun KeyframeToolPanel(
    project: VideoProject,
    playFrac: Float,
    onJumpToFrac: (Float) -> Unit,
    onUpdate: ((VideoProject) -> VideoProject) -> Unit,
) {
    val nearest = project.keyframes.minByOrNull { kotlin.math.abs(it.timeFrac - playFrac) }
        ?.takeIf { kotlin.math.abs(it.timeFrac - playFrac) < 0.08 }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("KEYFRAME ANIMATION", style = MaterialTheme.typography.labelSmall, color = AmberGold)
            Button(
                onClick = {
                    val existing = nearest
                    if (existing == null) {
                        val kf = KeyframePoint(
                            id = "kf_${UUID.randomUUID().toString().take(6)}",
                            timeFrac = playFrac.toDouble().coerceIn(0.0, 1.0),
                            scale = project.zoomScale,
                            rotationDeg = project.rotationDeg,
                            opacity = project.opacity,
                        )
                        onUpdate { it.copy(keyframes = (it.keyframes + kf).sortedBy { k -> k.timeFrac }) }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = StudioVoid),
                modifier = Modifier.testTag("add_keyframe_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (nearest == null) "Add ◆" else "Selected ◆")
            }
        }

        if (project.keyframes.isEmpty()) {
            Text(
                text = "Scrub the timeline and add diamond keyframes to smoothly animate zoom, rotation, opacity, and pan.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            return@Column
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            project.keyframes.forEachIndexed { idx, kf ->
                FilterChip(
                    selected = nearest?.id == kf.id,
                    onClick = { onJumpToFrac(kf.timeFrac.toFloat()) },
                    label = { Text("◆ ${idx + 1} (${(kf.timeFrac * 100).toInt()}%)") },
                )
            }
        }

        if (nearest != null) {
            ProSliderRow("KF Scale", nearest.scale.toFloat(), 0.5f..2.4f,
                String.format(Locale.US, "%.2fx", nearest.scale)) { v ->
                onUpdate { p ->
                    p.copy(keyframes = p.keyframes.map { if (it.id == nearest.id) it.copy(scale = v.toDouble()) else it })
                }
            }
            ProSliderRow("KF Rotation", nearest.rotationDeg.toFloat(), -180f..180f,
                "${nearest.rotationDeg.toInt()}°") { v ->
                onUpdate { p ->
                    p.copy(keyframes = p.keyframes.map { if (it.id == nearest.id) it.copy(rotationDeg = v.toDouble()) else it })
                }
            }
            ProSliderRow("KF Opacity", nearest.opacity.toFloat(), 0.1f..1f,
                "${(nearest.opacity * 100).toInt()}%") { v ->
                onUpdate { p ->
                    p.copy(keyframes = p.keyframes.map { if (it.id == nearest.id) it.copy(opacity = v.toDouble()) else it })
                }
            }
            ProSliderRow("KF Pan X", nearest.offsetX.toFloat(), -120f..120f, "${nearest.offsetX.toInt()}px") { v ->
                onUpdate { p ->
                    p.copy(keyframes = p.keyframes.map { if (it.id == nearest.id) it.copy(offsetX = v.toDouble()) else it })
                }
            }
            ProSliderRow("KF Pan Y", nearest.offsetY.toFloat(), -120f..120f, "${nearest.offsetY.toInt()}px") { v ->
                onUpdate { p ->
                    p.copy(keyframes = p.keyframes.map { if (it.id == nearest.id) it.copy(offsetY = v.toDouble()) else it })
                }
            }
            OutlinedButton(
                onClick = { onUpdate { p -> p.copy(keyframes = p.keyframes.filterNot { it.id == nearest.id }) } },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElectricCoral)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Delete Keyframe", color = ElectricCoral)
            }
        }
    }
}
