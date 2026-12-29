package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Videocam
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaUtils
import com.example.data.ProjectStatus
import com.example.data.StudioCatalog
import com.example.data.UiState
import com.example.data.VideoProject
import com.example.ui.components.FrameCutPosterImage
import com.example.ui.components.ResolutionBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.LuminousTeal
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceRaised
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(
    userDisplayName: String,
    projectsState: UiState<List<VideoProject>>,
    isSyncing: Boolean,
    onOpenEditor: (VideoProject) -> Unit,
    onOpenReact: () -> Unit,
    onOpenBgRemover: () -> Unit,
    onLoadStarterPack: () -> Unit,
    onCreateProject: (title: String, sourceUri: String?, thumbnailKey: String, durationMs: Long, aspect: String, thumbnailPath: String?) -> Unit,
    onBackupNow: (VideoProject) -> Unit,
    onDeleteProject: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeFilter by remember { mutableStateOf("All") }
    var showNewDialog by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isImporting = true
                importError = null
                val imported = com.example.data.MediaImporter.importVideo(context, uri)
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
        ) {
            // Top Studio Header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(R.drawable.img_framecut_icon),
                            contentDescription = stringResource(R.string.cd_app_logo),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(10.dp)),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "FRAMECUT STUDIO",
                                style = MaterialTheme.typography.labelSmall,
                                color = LuminousTeal,
                            )
                            Text(
                                text = "Your Studio",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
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
                        label = if (isSyncing) "SAVING" else "FREE STUDIO",
                        color = if (isSyncing) AmberGold else SuccessMint,
                        icon = if (isSyncing) Icons.Rounded.Sync else Icons.Rounded.CheckCircle,
                    )
                }
            }

            // Hero Spotlight Banner
            item {
                val heroProject = projects.firstOrNull()
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = StudioSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.large),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                    ) {
                        if (heroProject != null) {
                            FrameCutPosterImage(
                                project = heroProject,
                                contentDescription = heroProject.title,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            FrameCutPosterImage(
                                project = VideoProject(thumbnailKey = "neon_city"),
                                contentDescription = "FrameCut studio preview",
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0f to StudioVoid.copy(alpha = 0.15f),
                                        0.55f to StudioVoid.copy(alpha = 0.55f),
                                        1f to StudioVoid.copy(alpha = 0.94f),
                                    )
                                )
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(14.dp),
                        ) {
                            StatusPill(
                                label = if (heroProject != null) "LATEST PROJECT" else "4K AI ENGINE",
                                color = ElectricCoral,
                            )
                            ResolutionBadge(
                                resolution = heroProject?.resolution ?: "4K",
                                upscaleEnabled = heroProject?.upscaleEnabled ?: true,
                            )
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp),
                        ) {
                            Text(
                                text = heroProject?.title ?: "Cut, grade & publish in 4K",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (heroProject != null) {
                                    "${MediaUtils.formatTimecode(heroProject.trimmedDurationMs())} · ${StudioCatalog.filterById(heroProject.filterId).label} · ${heroProject.aspectRatio}"
                                } else {
                                    "Import a clip from your gallery or load starter studio scenes."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        if (heroProject != null) onOpenEditor(heroProject)
                                        else showNewDialog = true
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("hero_primary_button"),
                                ) {
                                    Icon(
                                        imageVector = if (heroProject != null) Icons.Rounded.PlayArrow else Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (heroProject != null) "Open Editor" else "New Project")
                                }
                                OutlinedButton(
                                    onClick = onOpenReact,
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = null,
                                        tint = LuminousTeal,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Instant React", color = LuminousTeal)
                                }
                            }
                        }
                    }
                }
            }

            // Quick Actions Row
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    QuickActionTile(
                        icon = Icons.Rounded.UploadFile,
                        title = if (isImporting) "Importing..." else "Import Video",
                        subtitle = if (isImporting) "Saving to studio" else "From gallery",
                        accent = LuminousTeal,
                        onClick = {
                            if (!isImporting) {
                                videoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_video_button"),
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.Add,
                        title = "New Project",
                        subtitle = "Custom ratio",
                        accent = ElectricCoral,
                        onClick = { showNewDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_project_button"),
                    )
                }
                if (isImporting || importError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = StudioSurfaceRaised,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (importError != null) MaterialTheme.colorScheme.error else LuminousTeal,
                                RoundedCornerShape(10.dp),
                            ),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(12.dp),
                        ) {
                            if (isImporting) {
                                CircularProgressIndicator(
                                    color = LuminousTeal,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Copying video into FrameCut studio & generating thumbnail...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LuminousTeal,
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

            // Prominent Background Remover Action Banner
            item {
                QuickActionTile(
                    icon = Icons.Rounded.LayersClear,
                    title = "Background Remover",
                    subtitle = "On-device AI cutout · Green screen · PNG & backdrop swap",
                    accent = AmberGold,
                    onClick = onOpenBgRemover,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_bg_remover_button"),
                )
            }

            // Filter Chips
            item {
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
                            label = { Text(filter, style = MaterialTheme.typography.labelLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCoral.copy(alpha = 0.2f),
                                selectedLabelColor = ElectricCoral,
                            ),
                            modifier = Modifier.testTag("studio_filter_${filter.lowercase().replace(" ", "_")}"),
                        )
                    }
                }
            }

            // Cloud Projects List
            when (projectsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                        ) {
                            CircularProgressIndicator(color = LuminousTeal)
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f), MaterialTheme.shapes.medium),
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
                                    .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.large),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(28.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MovieCreation,
                                        contentDescription = null,
                                        tint = LuminousTeal,
                                        modifier = Modifier.size(44.dp),
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = if (projects.isEmpty()) "Your studio is ready" else "No matching projects",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Import your own footage or load cinematic starter scenes saved right on your device.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                    )
                                    if (projects.isEmpty()) {
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Button(
                                            onClick = onLoadStarterPack,
                                            enabled = !isSyncing,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = LuminousTeal,
                                                contentColor = StudioVoid,
                                            ),
                                            modifier = Modifier.testTag("load_starter_pack_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Load Starter Studio Pack")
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
            onDismiss = { showNewDialog = false },
            onCreate = { title, key, aspect ->
                showNewDialog = false
                onCreateProject(title, null, key, 20000L, aspect, null)
            },
        )
    }
}

@Composable
private fun QuickActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = StudioSurfaceRaised,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.medium)
            .clip(MaterialTheme.shapes.medium)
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
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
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

@Composable
private fun ProjectCloudCard(
    project: VideoProject,
    onOpen: () -> Unit,
    onBackup: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = StudioSurface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioSurfaceBorder, MaterialTheme.shapes.medium)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onOpen)
            .testTag("project_card_${project.id}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(108.dp)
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
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${MediaUtils.formatTimecode(project.trimmedDurationMs())} · ${project.aspectRatio} · ${StudioCatalog.filterById(project.filterId).label}",
                    style = MaterialTheme.typography.labelSmall,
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
                        ProjectStatus.PUBLISHED -> LuminousTeal
                        ProjectStatus.EXPORTED -> AmberGold
                        ProjectStatus.SYNCED -> SuccessMint
                        ProjectStatus.DRAFT -> TextSecondary
                    }
                    StatusPill(label = project.status, color = statusColor)
                    if (!project.transcriptText.isNullOrBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.Subtitles,
                            contentDescription = "Has AI transcript",
                            tint = LuminousTeal,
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
                        tint = LuminousTeal,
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
    onDismiss: () -> Unit,
    onCreate: (title: String, thumbnailKey: String, aspectRatio: String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var aspect by remember { mutableStateOf("9:16") }
    var key by remember { mutableStateOf("neon_city") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceRaised,
        title = {
            Text("New Studio Project", style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Project Title") },
                    placeholder = { Text("Midnight Reel Cut") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_project_title_input"),
                )
                Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("9:16", "16:9", "1:1").forEach { ratio ->
                        FilterChip(
                            selected = aspect == ratio,
                            onClick = { aspect = ratio },
                            label = { Text(ratio) },
                        )
                    }
                }
                Text("Starter Scene", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    listOf(
                        "neon_city" to "Tokyo",
                        "alpine_drone" to "Alpine",
                        "creator_desk" to "Desk",
                        "live_stage" to "Stage",
                    ).forEach { (k, label) ->
                        FilterChip(
                            selected = key == k,
                            onClick = { key = k },
                            label = { Text(label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title.ifBlank { "Untitled Cut" }, key, aspect) },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCoral),
                modifier = Modifier.testTag("confirm_new_project_button"),
            ) {
                Text("Create Project")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
