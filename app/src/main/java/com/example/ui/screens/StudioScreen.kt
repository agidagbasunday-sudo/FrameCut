package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MediaImporter
import com.example.data.MediaUtils
import com.example.data.ProjectStatus
import com.example.data.UiState
import com.example.data.VideoProject
import com.example.ui.components.FrameCutPosterImage
import com.example.ui.components.ResolutionBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberGold
import com.example.ui.theme.DeepPinkBottom
import com.example.ui.theme.DeepPinkTop
import com.example.ui.theme.PrimaryAccent
import com.example.ui.theme.PrimaryAccentDark
import com.example.ui.theme.SecondaryAccent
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

@Composable
fun StudioScreen(
    userDisplayName: String,
    projectsState: UiState<List<VideoProject>>,
    defaultAspectRatio: String,
    defaultResolution: String,
    defaultFps: Long,
    isSyncing: Boolean,
    isSignedIn: Boolean = false,
    onOpenSignIn: () -> Unit = {},
    onOpenEditor: (VideoProject) -> Unit,
    onOpenReact: () -> Unit,
    onOpenBgRemover: () -> Unit,
    onOpenSettings: () -> Unit,
    onCreateProject: (title: String, sourceUri: String?, thumbnailKey: String, durationMs: Long, aspect: String, thumbnailPath: String?) -> Unit,
    onBackupNow: (VideoProject) -> Unit,
    onDeleteProject: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeFilter by remember { mutableStateOf("All") }
    var showNewDialog by remember { mutableStateOf(false) }
    var projectPendingDelete by remember { mutableStateOf<VideoProject?>(null) }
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
            "4K" -> projects.filter { it.resolution == "4K" }
            "Drafts" -> projects.filter { it.safeStatus() == ProjectStatus.DRAFT }
            "Exported" -> projects.filter {
                it.safeStatus() == ProjectStatus.EXPORTED || it.safeStatus() == ProjectStatus.PUBLISHED
            }
            else -> projects
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DeepPinkTop, StudioVoid, DeepPinkBottom)
                )
            ),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
        ) {
            // CLEAN DEEP PINK STUDIO HEADER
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
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(14.dp)),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "FRAMECUT",
                                style = MaterialTheme.typography.labelSmall,
                                color = SecondaryAccent,
                                letterSpacing = 1.4.sp,
                            )
                            Text(
                                text = "EasyCreators",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (isSyncing) "Saving changes..." else if (isSignedIn) "By Sunnypraise · Cloud on" else "By Sunnypraise",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSyncing) AmberGold else if (isSignedIn) SuccessMint else TextTertiary,
                                maxLines = 1,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        IconButton(
                            onClick = if (isSignedIn) onOpenSettings else onOpenSignIn,
                            modifier = Modifier.testTag("home_cloud_button"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (isSignedIn) SuccessMint.copy(alpha = 0.14f) else StudioSurfaceRaised)
                                    .border(1.dp, if (isSignedIn) SuccessMint.copy(alpha = 0.4f) else StudioDivider, CircleShape),
                            ) {
                                Icon(
                                    imageVector = if (isSignedIn) Icons.Rounded.Save else Icons.Rounded.UploadFile,
                                    contentDescription = if (isSignedIn) "Cloud backup active" else "Sign in for cloud backup",
                                    tint = if (isSignedIn) SuccessMint else SecondaryAccent,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }

                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("home_settings_button"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(StudioSurfaceRaised)
                                    .border(1.dp, StudioDivider, CircleShape),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = stringResource(R.string.cd_settings),
                                    tint = TextPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            // PRIMARY HERO ACTION: NEW PROJECT (CapCut-clean, deep pink gradient)
            item {
                Surface(
                    color = PrimaryAccent,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { showNewDialog = true }
                        .testTag("new_project_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(PrimaryAccent, PrimaryAccentDark)
                                )
                            )
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.22f)),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "New Project",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                )
                                Text(
                                    text = "$defaultAspectRatio · $defaultResolution · ${defaultFps}fps",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.88f),
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }

            // 3 CLEAN CORE STUDIO BUTTONS (Import, Record, Cutout)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        HomeActionButton(
                            icon = Icons.Rounded.UploadFile,
                            label = if (isImporting) "Importing" else "Import",
                            accent = SecondaryAccent,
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
                        HomeActionButton(
                            icon = Icons.Rounded.Videocam,
                            label = "Record",
                            accent = PrimaryAccent,
                            onClick = onOpenReact,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_react_button"),
                        )
                        HomeActionButton(
                            icon = Icons.Rounded.LayersClear,
                            label = "Cutout",
                            accent = AmberGold,
                            onClick = onOpenBgRemover,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_bg_remover_button"),
                        )
                    }

                    // Live import status / error bar
                    if (isImporting || importError != null) {
                        Surface(
                            color = StudioSurfaceRaised,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (importError != null) MaterialTheme.colorScheme.error else SecondaryAccent,
                                    RoundedCornerShape(14.dp),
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
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Importing video & generating preview frame...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary,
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
            }

            // RECENT PROJECTS (shown only when user has genuine projects)
            if (projects.size >= 2) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Recent",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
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

            // PROJECTS LIST HEADER & FILTER CHIPS
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Projects",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                        Surface(
                            color = PrimaryAccent.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = "${projects.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SecondaryAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    if (projects.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            listOf("All", "4K", "Drafts", "Exported").forEach { filter ->
                                val selected = activeFilter == filter
                                FilterChip(
                                    selected = selected,
                                    onClick = { activeFilter = filter },
                                    label = {
                                        Text(
                                            text = filter,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = StudioSurface,
                                        labelColor = TextSecondary,
                                        selectedContainerColor = PrimaryAccent,
                                        selectedLabelColor = Color.White,
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = StudioDivider,
                                        selectedBorderColor = PrimaryAccent,
                                    ),
                                    modifier = Modifier.testTag("studio_filter_${filter.lowercase()}"),
                                )
                            }
                        }
                    }
                }
            }

            // PROJECTS CONTENT
            when (projectsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 42.dp),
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
                                    text = "Couldn't Load Projects",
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
                                color = StudioSurface.copy(alpha = 0.9f),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, StudioDivider, RoundedCornerShape(20.dp)),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 34.dp),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(58.dp)
                                            .clip(CircleShape)
                                            .background(PrimaryAccent.copy(alpha = 0.18f)),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MovieCreation,
                                            contentDescription = null,
                                            tint = SecondaryAccent,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = if (projects.isEmpty()) "No projects yet" else "No matching projects",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TextPrimary,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = if (projects.isEmpty()) {
                                            "Import a video from your gallery or tap New Project to start cutting."
                                        } else {
                                            "Try switching the filter chip above to view all saved edits."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        textAlign = TextAlign.Center,
                                    )
                                    if (projects.isEmpty()) {
                                        Spacer(modifier = Modifier.height(18.dp))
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
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.testTag("empty_import_video_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.UploadFile,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Import Video", style = MaterialTheme.typography.labelLarge)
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
                                onDelete = { projectPendingDelete = project },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewDialog) {
        NewProjectDialog(
            initialAspect = defaultAspectRatio,
            onDismiss = { showNewDialog = false },
            onCreate = { title, aspect, durationMs ->
                showNewDialog = false
                onCreateProject(title, null, "", durationMs, aspect, null)
            },
        )
    }

    projectPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { projectPendingDelete = null },
            containerColor = StudioSurfaceRaised,
            title = {
                Text(
                    text = "Delete Project?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                )
            },
            text = {
                Text(
                    text = "Remove \"${target.title}\" from FrameCut? Your original gallery video will not be deleted.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProject(target.id)
                        projectPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Delete", color = StudioVoid)
                }
            },
            dismissButton = {
                TextButton(onClick = { projectPendingDelete = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun HomeActionButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = StudioSurfaceRaised,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .border(1.dp, StudioDivider, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 8.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(21.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RecentProjectCard(
    project: VideoProject,
    onClick: () -> Unit,
) {
    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .width(172.dp)
            .border(1.dp, StudioDivider, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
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
                                0.55f to Color.Transparent,
                                1f to StudioVoid.copy(alpha = 0.9f),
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
                        text = MediaUtils.formatTimecode(project.trimmedDurationMs()).take(5),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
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
                    )
                }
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
        color = StudioSurface.copy(alpha = 0.95f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioDivider, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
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
                    .clip(RoundedCornerShape(12.dp)),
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${MediaUtils.formatTimecode(project.trimmedDurationMs()).take(5)} · ${project.aspectRatio} · ${formatProjectDate(project.createdAt)}",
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
                        ProjectStatus.PUBLISHED -> SecondaryAccent
                        ProjectStatus.EXPORTED -> AmberGold
                        ProjectStatus.SYNCED -> SuccessMint
                        ProjectStatus.DRAFT -> TextTertiary
                    }
                    StatusPill(label = project.status, color = statusColor)
                    if (!project.transcriptText.isNullOrBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.Subtitles,
                            contentDescription = "Has captions",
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
    initialAspect: String,
    onDismiss: () -> Unit,
    onCreate: (title: String, aspectRatio: String, durationMs: Long) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var aspect by remember { mutableStateOf(initialAspect) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceRaised,
        title = {
            Text(
                text = "New Studio Project",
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
                    placeholder = { Text("Summer Reel Cut") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_project_title_input"),
                )
                Text("Aspect Ratio", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    listOf("9:16", "16:9", "1:1", "4:5", "21:9").forEach { ratio ->
                        val selected = aspect == ratio
                        FilterChip(
                            selected = selected,
                            onClick = { aspect = ratio },
                            label = { Text(ratio, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = StudioSurface,
                                labelColor = TextSecondary,
                                selectedContainerColor = PrimaryAccent,
                                selectedLabelColor = Color.White,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = StudioDivider,
                                selectedBorderColor = PrimaryAccent,
                            ),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title.ifBlank { "Untitled Cut" }, aspect, 20000L) },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryAccent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("confirm_new_project_button"),
            ) {
                Text("Create", color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
    )
}
