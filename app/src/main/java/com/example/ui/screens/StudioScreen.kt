package com.example.ui.screens

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MediaImporter
import com.example.data.MediaUtils
import com.example.data.ProjectStatus
import com.example.data.StudioCatalog
import com.example.data.UiState
import com.example.data.VideoProject
import com.example.ui.components.FrameCutPosterImage
import com.example.ui.components.ResolutionBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberGold
import com.example.ui.theme.PrimaryAccent
import com.example.ui.theme.PrimaryAccentDark
import com.example.ui.theme.SecondaryAccent
import com.example.ui.theme.SecondaryAccentDark
import com.example.ui.theme.StudioDivider
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceRaised
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

// Data model for professional video templates
data class VideoTemplateSpec(
    val id: String,
    val title: String,
    val description: String,
    val aspectRatio: String,
    val resolution: String,
    val fps: Long,
    val durationMs: Long,
    val defaultFilterId: String,
    val icon: ImageVector,
    val accentColor: Color,
)

val FrameCutTemplates = listOf(
    VideoTemplateSpec(
        id = "reel_916",
        title = "9:16 Social Reel",
        description = "Optimized for TikTok, Shorts & Reels",
        aspectRatio = "9:16",
        resolution = "1080p",
        fps = 60L,
        durationMs = 15000L,
        defaultFilterId = "cine_teal",
        icon = Icons.Rounded.AspectRatio,
        accentColor = SecondaryAccent,
    ),
    VideoTemplateSpec(
        id = "cinema_169",
        title = "16:9 Cinema 4K",
        description = "Widescreen high-bitrate narrative format",
        aspectRatio = "16:9",
        resolution = "4K",
        fps = 60L,
        durationMs = 30000L,
        defaultFilterId = "film_noir",
        icon = Icons.Rounded.HighQuality,
        accentColor = PrimaryAccent,
    ),
    VideoTemplateSpec(
        id = "square_11",
        title = "1:1 Square Feed",
        description = "Balanced square for Instagram feeds",
        aspectRatio = "1:1",
        resolution = "1080p",
        fps = 30L,
        durationMs = 20000L,
        defaultFilterId = "warm_golden",
        icon = Icons.Rounded.ViewCarousel,
        accentColor = AmberGold,
    ),
    VideoTemplateSpec(
        id = "portrait_45",
        title = "4:5 Portrait Pro",
        description = "Vertical portrait with maximum screen fill",
        aspectRatio = "4:5",
        resolution = "1080p",
        fps = 60L,
        durationMs = 25000L,
        defaultFilterId = "cyber_punch",
        icon = Icons.Rounded.MovieCreation,
        accentColor = SecondaryAccent,
    ),
    VideoTemplateSpec(
        id = "ultrawide_219",
        title = "21:9 Ultrawide Film",
        description = "Anamorphic theatrical aspect ratio",
        aspectRatio = "21:9",
        resolution = "4K",
        fps = 60L,
        durationMs = 45000L,
        defaultFilterId = "vintage_film",
        icon = Icons.Rounded.HighQuality,
        accentColor = PrimaryAccent,
    ),
)

fun formatProjectDate(timestamp: Timestamp?): String {
    if (timestamp == null) return "Recent"
    val diff = System.currentTimeMillis() - timestamp.toDate().time
    val minutes = diff / (60 * 1000)
    val hours = diff / (60 * 60 * 1000)
    val days = diff / (24 * 60 * 60 * 1000)
    return when {
        diff < 60_000L -> "Just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> "${hours}h ago"
        days < 7 -> "${days}d ago"
        else -> {
            val sdf = SimpleDateFormat("MMM d, yyyy", Locale.US)
            sdf.format(timestamp.toDate())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(
    userDisplayName: String,
    projectsState: UiState<List<VideoProject>>,
    isSyncing: Boolean,
    onOpenEditor: (VideoProject) -> Unit,
    onOpenReact: () -> Unit,
    onOpenBgRemover: () -> Unit,
    onCreateProject: (title: String, sourceUri: String?, thumbnailKey: String, durationMs: Long, aspect: String, thumbnailPath: String?) -> Unit,
    onBackupNow: (VideoProject) -> Unit,
    onDeleteProject: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeFilter by remember { mutableStateOf("All") }
    var showNewDialog by remember { mutableStateOf(false) }
    var selectedTemplateForDialog by remember { mutableStateOf<VideoTemplateSpec?>(null) }
    var isImporting by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isImporting = true
                importError = null
                val imported = MediaImporter.importVideo(context, uri)
                isImporting = false
                imported.onSuccess { info ->
                    onCreateProject(
                        info.title,
                        info.localUri,
                        "",
                        info.durationMs,
                        info.aspectRatio,
                        info.thumbnailPath,
                    )
                }.onFailure { err ->
                    importError = err.localizedMessage ?: "Could not import the selected video."
                }
            }
        }
    }

    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val filteredProjects = remember(projects, activeFilter) {
        when (activeFilter) {
            "4K Upscaled" -> projects.filter { it.resolution == "4K" }
            "Drafts" -> projects.filter { it.safeStatus() == ProjectStatus.DRAFT }
            "Published" -> projects.filter { it.safeStatus() == ProjectStatus.PUBLISHED }
            else -> projects
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioVoid),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
        ) {
            // TOP STUDIO HEADER (FrameCut Branding + Sunnypraise credit)
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_framecut_icon),
                            contentDescription = stringResource(R.string.cd_app_logo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(12.dp)),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "FRAMECUT STUDIO",
                                style = MaterialTheme.typography.labelSmall,
                                color = SecondaryAccent,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.sp,
                            )
                            Text(
                                text = "Your Studio",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "build by Sunnypraise",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    StatusPill(
                        label = if (isSyncing) "SAVING" else "PRO STUDIO",
                        color = if (isSyncing) AmberGold else PrimaryAccent,
                        icon = if (isSyncing) Icons.Rounded.Sync else Icons.Rounded.CheckCircle,
                    )
                }
            }

            // PROMINENT ACTIONS (New Project + Import Video)
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    // Prominent New Project Action Button
                    Surface(
                        color = PrimaryAccent,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                selectedTemplateForDialog = null
                                showNewDialog = true
                            }
                            .testTag("new_project_button"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            PrimaryAccent,
                                            PrimaryAccentDark,
                                        )
                                    )
                                )
                                .padding(16.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.2f)),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "New Project",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Custom aspect ratio",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f),
                            )
                        }
                    }

                    // Prominent Import Video Action Button
                    Surface(
                        color = StudioSurfaceRaised,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, SecondaryAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                if (!isImporting) {
                                    videoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                            }
                            .testTag("import_video_button"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            StudioSurfaceRaised,
                                            StudioSurface,
                                        )
                                    )
                                )
                                .padding(16.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(SecondaryAccent.copy(alpha = 0.16f)),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.UploadFile,
                                    contentDescription = null,
                                    tint = SecondaryAccent,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = if (isImporting) "Importing..." else "Import Video",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (isImporting) "Processing clip..." else "From phone gallery",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }

                // Import progress/error feedback
                if (isImporting || importError != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = StudioSurfaceRaised,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (importError != null) MaterialTheme.colorScheme.error else SecondaryAccent,
                                RoundedCornerShape(12.dp),
                            ),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp),
                        ) {
                            if (isImporting) {
                                CircularProgressIndicator(
                                    color = SecondaryAccent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Importing original media into FrameCut studio & extracting first frame...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SecondaryAccent,
                                )
                            } else {
                                Text(
                                    text = importError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }

            // RECENT PROJECTS SECTION (Genuine User Projects Only)
            if (projects.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = PrimaryAccent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Recent Projects",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = "Jump right back in",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            items(projects.take(6), key = { "recent_${it.id}" }) { project ->
                                RecentProjectCard(
                                    project = project,
                                    onClick = { onOpenEditor(project) },
                                )
                            }
                        }
                    }
                }
            }

            // VIDEO TEMPLATES SECTION
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ViewCarousel,
                                contentDescription = null,
                                tint = SecondaryAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Video Templates",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = "1-tap presets",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(FrameCutTemplates, key = { it.id }) { template ->
                            VideoTemplateCard(
                                template = template,
                                onSelect = {
                                    selectedTemplateForDialog = template
                                    showNewDialog = true
                                },
                            )
                        }
                    }
                }
            }

            // STUDIO CREATIVE TOOLS (Instant React & Background Remover)
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    QuickActionTile(
                        icon = Icons.Rounded.Videocam,
                        title = "Instant React",
                        subtitle = "Fast CameraX PIP recorder",
                        accent = SecondaryAccent,
                        onClick = onOpenReact,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_react_button"),
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.LayersClear,
                        title = "Background Remover",
                        subtitle = "Chroma key & AI cutout",
                        accent = AmberGold,
                        onClick = onOpenBgRemover,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_bg_remover_button"),
                    )
                }
            }

            // MY PROJECTS SECTION HEADER & FILTER CHIPS
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "My Projects",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Surface(
                                color = StudioSurfaceRaised,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    text = "${projects.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PrimaryAccent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        listOf("All", "4K Upscaled", "Drafts", "Published").forEach { filter ->
                            FilterChip(
                                selected = activeFilter == filter,
                                onClick = { activeFilter = filter },
                                label = {
                                    Text(
                                        filter,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (activeFilter == filter) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = StudioSurface,
                                    labelColor = TextSecondary,
                                    selectedContainerColor = PrimaryAccent.copy(alpha = 0.2f),
                                    selectedLabelColor = PrimaryAccent,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = activeFilter == filter,
                                    borderColor = StudioDivider,
                                    selectedBorderColor = PrimaryAccent,
                                ),
                                modifier = Modifier.testTag("studio_filter_${filter.lowercase().replace(" ", "_")}"),
                            )
                        }
                    }
                }
            }

            // MY PROJECTS LIST (Genuine User Projects)
            when (projectsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                        ) {
                            CircularProgressIndicator(color = PrimaryAccent)
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f), MaterialTheme.shapes.medium),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Cloud Sync Issue",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = projectsState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    if (filteredProjects.isEmpty()) {
                        item {
                            Surface(
                                color = StudioSurface,
                                shape = MaterialTheme.shapes.large,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, StudioDivider, MaterialTheme.shapes.large),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(32.dp),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(StudioSurfaceRaised),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MovieCreation,
                                            contentDescription = null,
                                            tint = PrimaryAccent,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = if (projects.isEmpty()) "Your studio is ready" else "No matching projects",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Import your own video from the phone gallery or start a blank timeline project.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                    )
                                    if (projects.isEmpty()) {
                                        Spacer(modifier = Modifier.height(18.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Button(
                                                onClick = {
                                                    videoPicker.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                                    )
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = PrimaryAccent,
                                                    contentColor = Color.White,
                                                ),
                                                shape = RoundedCornerShape(12.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.UploadFile,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Import Video")
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    selectedTemplateForDialog = null
                                                    showNewDialog = true
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                border = ButtonDefaults.outlinedButtonBorder.copy(
                                                    brush = Brush.linearGradient(listOf(StudioDivider, StudioDivider))
                                                ),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = null,
                                                    tint = SecondaryAccent,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("New Project", color = TextPrimary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredProjects, key = { it.id }) { project ->
                            ProjectCloudCard(
                                project = project,
                                onOpen = { onOpenEditor(project) },
                                onBackup = { onBackupNow(project) },
                                onDelete = { onDeleteProject(project.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewDialog) {
        NewProjectDialog(
            initialTemplate = selectedTemplateForDialog,
            onDismiss = {
                showNewDialog = false
                selectedTemplateForDialog = null
            },
            onCreate = { title, key, aspect, durationMs ->
                showNewDialog = false
                selectedTemplateForDialog = null
                onCreateProject(title, null, key, durationMs, aspect, null)
            },
        )
    }
}

// HORIZONTAL RECENT PROJECT CARD
@Composable
private fun RecentProjectCard(
    project: VideoProject,
    onClick: () -> Unit,
) {
    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .width(170.dp)
            .border(1.dp, StudioDivider, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("recent_project_${project.id}"),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f),
            ) {
                FrameCutPosterImage(
                    project = project,
                    contentDescription = project.title,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.6f to Color.Transparent,
                                1f to StudioVoid.copy(alpha = 0.85f),
                            )
                        )
                )
                ResolutionBadge(
                    resolution = project.resolution,
                    upscaleEnabled = project.upscaleEnabled,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                )
                Surface(
                    color = StudioVoid.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp),
                ) {
                    Text(
                        text = MediaUtils.formatTimecode(project.trimmedDurationMs()),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = formatProjectDate(project.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                    )
                    Text(
                        text = project.aspectRatio,
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryAccent,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

// VIDEO TEMPLATE CARD
@Composable
private fun VideoTemplateCard(
    template: VideoTemplateSpec,
    onSelect: () -> Unit,
) {
    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .width(180.dp)
            .border(1.dp, StudioDivider, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onSelect)
            .testTag("template_${template.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(template.accentColor.copy(alpha = 0.16f)),
                ) {
                    Icon(
                        imageVector = template.icon,
                        contentDescription = null,
                        tint = template.accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Surface(
                    color = StudioSurfaceRaised,
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        text = template.aspectRatio,
                        style = MaterialTheme.typography.labelSmall,
                        color = template.accentColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = template.title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = template.description,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${template.resolution} · ${template.fps}fps",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = StudioSurfaceRaised,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .border(1.dp, StudioDivider, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
    }
}

// MY PROJECTS CLOUD CARD
@Composable
private fun ProjectCloudCard(
    project: VideoProject,
    onOpen: () -> Unit,
    onBackup: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioDivider, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
            .testTag("project_card_${project.id}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(112.dp)
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(10.dp)),
            ) {
                FrameCutPosterImage(
                    project = project,
                    contentDescription = stringResource(R.string.cd_project_thumbnail),
                    modifier = Modifier.fillMaxSize(),
                )
                ResolutionBadge(
                    resolution = project.resolution,
                    upscaleEnabled = project.upscaleEnabled,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp),
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${MediaUtils.formatTimecode(project.trimmedDurationMs())} · ${project.aspectRatio} · ${formatProjectDate(project.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val statusColor = when (project.safeStatus()) {
                        ProjectStatus.PUBLISHED -> SecondaryAccent
                        ProjectStatus.EXPORTED -> AmberGold
                        ProjectStatus.SYNCED -> SuccessMint
                        ProjectStatus.DRAFT -> TextTertiary
                    }
                    StatusPill(label = project.status, color = statusColor)
                    if (!project.transcriptText.isNullOrBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.Subtitles,
                            contentDescription = "Has AI transcript",
                            tint = SecondaryAccent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onBackup,
                    modifier = Modifier.testTag("backup_project_${project.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = stringResource(R.string.cd_cloud_sync),
                        tint = SecondaryAccent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_project_${project.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_project),
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun NewProjectDialog(
    initialTemplate: VideoTemplateSpec? = null,
    onDismiss: () -> Unit,
    onCreate: (title: String, thumbnailKey: String, aspectRatio: String, durationMs: Long) -> Unit,
) {
    var title by remember { mutableStateOf(initialTemplate?.title?.let { "My $it" } ?: "") }
    var aspect by remember { mutableStateOf(initialTemplate?.aspectRatio ?: "9:16") }
    var key by remember { mutableStateOf("") }
    var durationMs by remember { mutableStateOf(initialTemplate?.durationMs ?: 20000L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceRaised,
        title = {
            Text(
                if (initialTemplate != null) "Create from Template" else "New Studio Project",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Project Title") },
                    placeholder = { Text("Midnight Cinematic Cut") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_project_title_input"),
                )
                Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    listOf("9:16", "16:9", "1:1", "4:5", "21:9").forEach { ratio ->
                        FilterChip(
                            selected = aspect == ratio,
                            onClick = { aspect = ratio },
                            label = { Text(ratio) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title.ifBlank { "Untitled Cut" }, key, aspect, durationMs) },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryAccent),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("confirm_new_project_button"),
            ) {
                Text("Create Project")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        },
    )
}
