package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FilterPreset
import com.example.data.StudioCatalog
import com.example.data.VideoProject
import com.example.ui.theme.PrimaryAccent
import com.example.ui.theme.SecondaryAccent
import com.example.ui.theme.StudioDivider
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceRaised
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Compact dedicated video filter selection bar docked directly above the timeline.
 * Provides instant one-tap filtering across Cinematic, Vintage, and Vibrant LUT presets
 * with live-filtered real video frame previews (zero fake sample photos).
 */
@Composable
fun TimelineFilterBar(
    project: VideoProject,
    previewFrame: Bitmap?,
    onSelectFilter: (FilterPreset) -> Unit,
    onOpenAdjust: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeCategory by remember { mutableStateOf("All") }
    val visiblePresets = remember(activeCategory) {
        StudioCatalog.filtersForCategory(activeCategory)
    }
    val previewBitmap = remember(previewFrame) { previewFrame?.asImageBitmap() }
    val activeFilter = StudioCatalog.filterById(project.filterId)

    Surface(
        color = StudioSurface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = StudioDivider.copy(alpha = 0.7f), thickness = 1.dp)

            // Compact Category Selector Row: Cinematic / Vintage / Vibrant / All + Adjust trigger
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FilterVintage,
                    contentDescription = null,
                    tint = SecondaryAccent,
                    modifier = Modifier.size(14.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                ) {
                    StudioCatalog.filterCategories.forEach { category ->
                        val selected = activeCategory == category
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) PrimaryAccent.copy(alpha = 0.22f)
                                    else StudioSurfaceRaised,
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (selected) PrimaryAccent else StudioDivider,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clickable { activeCategory = category }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("timeline_filter_cat_${category.lowercase()}"),
                        ) {
                            Text(
                                text = category,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) PrimaryAccent else TextSecondary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Active filter quick reset or Adjust shortcut
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioSurfaceRaised)
                        .border(1.dp, StudioDivider, RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenAdjust)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag("timeline_filter_adjust_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Open fine-tune color adjustments",
                        tint = SecondaryAccent,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = if (activeFilter.id == "original") "Tune" else activeFilter.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (activeFilter.id == "original") TextSecondary else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Horizontal Scrollable Filter Preset Swatch Strip
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 10.dp, end = 10.dp, bottom = 8.dp),
            ) {
                visiblePresets.forEach { preset ->
                    val selected = project.filterId == preset.id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(62.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { onSelectFilter(preset) }
                            .testTag("timeline_filter_preset_${preset.id}"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 60.dp, height = 40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) PrimaryAccent else StudioDivider,
                                    shape = RoundedCornerShape(8.dp),
                                ),
                        ) {
                            val liveFilter = remember(preset.brightness, preset.contrast, preset.saturation) {
                                buildGradingColorFilter(
                                    brightness = preset.brightness,
                                    contrast = preset.contrast,
                                    saturation = preset.saturation,
                                )
                            }
                            if (previewBitmap != null) {
                                Image(
                                    bitmap = previewBitmap,
                                    contentDescription = "${preset.label} filter preview",
                                    contentScale = ContentScale.Crop,
                                    colorFilter = liveFilter,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                // Clean color-tone preview gradient when no clip is imported (zero fake photos)
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(fallbackFilterBrush(preset)),
                                )
                            }
                            if (preset.tintHex != 0L) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(preset.tintHex)),
                                )
                            }
                            if (selected) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(3.dp)
                                        .size(16.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(PrimaryAccent),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(11.dp),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (selected) PrimaryAccent else TextSecondary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            HorizontalDivider(color = StudioDivider.copy(alpha = 0.55f), thickness = 1.dp)
        }
    }
}

private fun fallbackFilterBrush(preset: FilterPreset): Brush = when (preset.category) {
    "Cinematic" -> Brush.linearGradient(
        listOf(Color(0xFF142A33), Color(0xFF234B57), Color(0xFF423047)),
    )
    "Vintage" -> Brush.linearGradient(
        listOf(Color(0xFF4E3829), Color(0xFF7B5B40), Color(0xFF35241D)),
    )
    "Vibrant" -> Brush.linearGradient(
        listOf(Color(0xFF7E1548), Color(0xFFE1306C), Color(0xFFFF9A3C)),
    )
    else -> Brush.linearGradient(
        listOf(StudioVoid, StudioSurfaceRaised),
    )
}
