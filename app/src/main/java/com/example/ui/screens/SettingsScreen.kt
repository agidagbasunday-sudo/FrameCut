package com.example.ui.screens

import android.content.Context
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoSettings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.StudioSettings
import com.example.data.VideoExportEngine
import com.example.ui.CloudSyncStatus
import com.example.ui.theme.DeepPinkBottom
import com.example.ui.theme.DeepPinkTop
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.PrimaryAccent
import com.example.ui.theme.SecondaryAccent
import com.example.ui.theme.StudioDivider
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceRaised
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.io.File

@Composable
fun SettingsScreen(
    settings: StudioSettings,
    projectCount: Int,
    exportedCount: Int,
    projectsJsonSizeBytes: Long,
    userDisplayName: String,
    userEmail: String,
    isSignedIn: Boolean,
    cloudSyncStatus: CloudSyncStatus,
    isSyncing: Boolean,
    lastBackupError: String?,
    onSignInClick: () -> Unit,
    onBackupAllNow: () -> Unit,
    onSignOut: () -> Unit,
    onUpdateSettings: ((StudioSettings) -> StudioSettings) -> Unit,
    onResetSettings: () -> Unit,
    onDeleteAllProjects: () -> Unit,
    onNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    var cacheBytes by remember { mutableLongStateOf(directorySizeBytes(context.cacheDir)) }
    var mediaBytes by remember {
        mutableLongStateOf(directorySizeBytes(File(context.filesDir, "imported_media")))
    }
    var showClearCacheDialog by remember { mutableStateOf(false) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DeepPinkTop, StudioVoid, DeepPinkBottom))),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "STUDIO PREFERENCES",
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryAccent,
                    )
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                    )
                }
            }

            // Account & Optional Cloud Backup
            item {
                SettingsSectionCard(
                    icon = when {
                        !isSignedIn -> Icons.Rounded.CloudOff
                        cloudSyncStatus == CloudSyncStatus.SYNCED -> Icons.Rounded.CloudDone
                        cloudSyncStatus == CloudSyncStatus.SYNCING -> Icons.Rounded.CloudSync
                        else -> Icons.Rounded.CloudOff
                    },
                    title = if (isSignedIn) "Account & Cloud Backup" else "Cloud Backup (Optional)",
                    subtitle = if (isSignedIn) {
                        "Private Firestore backup tied to your Google account"
                    } else {
                        "All editing tools work without an account — sign in anytime to sync"
                    },
                ) {
                    if (!isSignedIn) {
                        Surface(
                            color = StudioSurfaceRaised,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, StudioDivider, RoundedCornerShape(14.dp)),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(14.dp),
                            ) {
                                Text(
                                    text = "Editing in Local Mode",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Your $projectCount project${if (projectCount == 1) "" else "s"} stay saved on this phone. Sign in or create a free cloud vault with Google in one tap to back up edits safely.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                        Button(
                            onClick = onSignInClick,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_sign_in_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Sign In / Create Account with Google",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(PrimaryAccent.copy(alpha = 0.2f)),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = SecondaryAccent,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = userDisplayName.ifBlank { "Creator" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                )
                                if (userEmail.isNotBlank()) {
                                    Text(
                                        text = userEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                    )
                                }
                                Text(
                                    text = when (cloudSyncStatus) {
                                        CloudSyncStatus.SYNCED -> "Status: Backed up in real time"
                                        CloudSyncStatus.SYNCING -> "Status: Syncing to Firestore…"
                                        CloudSyncStatus.OFFLINE -> "Status: Local only"
                                        CloudSyncStatus.ERROR -> "Status: ${lastBackupError ?: "Sync issue — tap Back Up All"}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (cloudSyncStatus == CloudSyncStatus.ERROR) ErrorCrimson else SecondaryAccent,
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Button(
                                onClick = onBackupAllNow,
                                enabled = !isSyncing,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryAccent),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_backup_all_button"),
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudSync,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Back Up All", color = Color.White, style = MaterialTheme.typography.labelLarge)
                            }

                            OutlinedButton(
                                onClick = { showSignOutDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, StudioDivider),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_sign_out_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sign Out", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // Default Project & Export Specs
            item {
                SettingsSectionCard(
                    icon = Icons.Rounded.VideoSettings,
                    title = "Project Defaults",
                    subtitle = "Applied automatically to every new or imported edit",
                ) {
                    SettingsOptionRow(
                        label = "Aspect Ratio",
                        options = listOf("9:16", "16:9", "1:1", "4:5", "21:9"),
                        selected = settings.defaultAspectRatio,
                        tagPrefix = "settings_ratio",
                        onSelect = { ratio -> onUpdateSettings { it.copy(defaultAspectRatio = ratio) } },
                    )
                    HorizontalDivider(color = StudioDivider.copy(alpha = 0.6f))
                    SettingsOptionRow(
                        label = "Export Resolution",
                        options = listOf("720p", "1080p", "4K"),
                        selected = settings.defaultResolution,
                        tagPrefix = "settings_res",
                        onSelect = { res -> onUpdateSettings { it.copy(defaultResolution = res) } },
                    )
                    HorizontalDivider(color = StudioDivider.copy(alpha = 0.6f))
                    SettingsOptionRow(
                        label = "Frame Rate",
                        options = listOf("24 fps", "30 fps", "60 fps"),
                        selected = "${settings.defaultFps} fps",
                        tagPrefix = "settings_fps",
                        onSelect = { label ->
                            val fps = label.removeSuffix(" fps").toLongOrNull() ?: 60L
                            onUpdateSettings { it.copy(defaultFps = fps) }
                        },
                    )
                    HorizontalDivider(color = StudioDivider.copy(alpha = 0.6f))
                    val transLabels = listOf(
                        "cut" to "Cut",
                        "crossfade" to "Dissolve",
                        "wipe_left" to "Wipe",
                        "zoom_in" to "Zoom",
                    )
                    SettingsOptionRow(
                        label = "Default Transition",
                        options = transLabels.map { it.second },
                        selected = transLabels.firstOrNull { it.first == settings.defaultTransitionId }?.second ?: "Dissolve",
                        tagPrefix = "settings_trans",
                        onSelect = { chosen ->
                            val id = transLabels.firstOrNull { it.second == chosen }?.first ?: "crossfade"
                            onUpdateSettings { it.copy(defaultTransitionId = id) }
                        },
                    )
                }
            }

            // Editing & Playback
            item {
                SettingsSectionCard(
                    icon = Icons.Rounded.Tune,
                    title = "Editing & Playback",
                    subtitle = "Fine-tune real-time studio behavior",
                ) {
                    SettingsToggleRow(
                        title = "Auto-Save Edits",
                        subtitle = "Automatically save timeline edits to device storage",
                        checked = settings.autoSaveEnabled,
                        testTag = "settings_autosave_switch",
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(autoSaveEnabled = enabled) }
                        },
                    )
                    HorizontalDivider(color = StudioDivider.copy(alpha = 0.6f))
                    SettingsToggleRow(
                        title = "Safe Guides by Default",
                        subtitle = "Show composition grid guides on new projects",
                        checked = settings.showGuidesByDefault,
                        testTag = "settings_guides_switch",
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(showGuidesByDefault = enabled) }
                        },
                    )
                    HorizontalDivider(color = StudioDivider.copy(alpha = 0.6f))
                    SettingsToggleRow(
                        title = "Decoder Fallback",
                        subtitle = "Allow software H.264/AVC fallback on unsupported codecs",
                        checked = settings.decoderFallbackEnabled,
                        testTag = "settings_decoder_switch",
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(decoderFallbackEnabled = enabled) }
                        },
                    )
                    HorizontalDivider(color = StudioDivider.copy(alpha = 0.6f))
                    SettingsToggleRow(
                        title = "Haptic Feedback",
                        subtitle = "Subtle tactile confirmation when trimming and splitting",
                        checked = settings.hapticsEnabled,
                        testTag = "settings_haptics_switch",
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(hapticsEnabled = enabled) }
                        },
                    )
                }
            }

            // Storage & Maintenance
            item {
                SettingsSectionCard(
                    icon = Icons.Rounded.Storage,
                    title = "Storage & Data",
                    subtitle = "Live usage inside FrameCut app storage",
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        StorageMetricTile(
                            label = "Projects",
                            value = "$projectCount",
                            detail = "${exportedCount} exported",
                            modifier = Modifier.weight(1f),
                        )
                        StorageMetricTile(
                            label = "Temp Cache",
                            value = VideoExportEngine.formatFileSize(cacheBytes),
                            detail = "Safe to clear",
                            modifier = Modifier.weight(1f),
                        )
                        StorageMetricTile(
                            label = "Media",
                            value = VideoExportEngine.formatFileSize(mediaBytes + projectsJsonSizeBytes),
                            detail = "User files",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = { showClearCacheDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, StudioDivider),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_clear_cache_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CleaningServices,
                                contentDescription = null,
                                tint = SecondaryAccent,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear Cache", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = { showResetDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, StudioDivider),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_reset_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    if (projectCount > 0) {
                        Surface(
                            color = ErrorCrimson.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ErrorCrimson.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showDeleteAllDialog = true }
                                .testTag("settings_delete_all_projects_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 14.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteForever,
                                    contentDescription = null,
                                    tint = ErrorCrimson,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Delete All Projects",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ErrorCrimson,
                                )
                            }
                        }
                    }
                }
            }

            // About FrameCut
            item {
                SettingsSectionCard(
                    icon = Icons.Rounded.Info,
                    title = "About FrameCut",
                    subtitle = "Built for smooth mobile video creation",
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_framecut_icon),
                            contentDescription = "FrameCut logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, StudioDivider, RoundedCornerShape(12.dp)),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "FrameCut Studio",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Built by Sunnypraise",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            Text(
                                text = "Media3 · CameraX · ML Kit Cutout",
                                style = MaterialTheme.typography.labelSmall,
                                color = SecondaryAccent,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            containerColor = StudioSurfaceRaised,
            title = { Text("Clear Temp Cache?", color = TextPrimary, style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "This removes temporary thumbnail and transcode cache files (${VideoExportEngine.formatFileSize(cacheBytes)}). Your projects and original videos stay untouched.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        clearDirectoryContents(context.cacheDir)
                        cacheBytes = directorySizeBytes(context.cacheDir)
                        mediaBytes = directorySizeBytes(File(context.filesDir, "imported_media"))
                        showClearCacheDialog = false
                        onNotice("Temporary cache cleared.")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryAccent),
                ) {
                    Text("Clear", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = StudioSurfaceRaised,
            title = { Text("Reset Preferences?", color = TextPrimary, style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "Restore default resolution (1080p), frame rate (60 fps), aspect ratio (9:16), and editing toggles.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetSettings()
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryAccent),
                ) {
                    Text("Reset", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            containerColor = StudioSurfaceRaised,
            title = { Text("Delete All Projects?", color = TextPrimary, style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "This permanently removes all $projectCount saved studio projects from FrameCut. Original videos in your phone gallery will remain safe.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAllProjects()
                        showDeleteAllDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                ) {
                    Text("Delete All", color = StudioVoid)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = StudioSurfaceRaised,
            title = { Text("Sign Out?", color = TextPrimary, style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "Your cloud-backed projects remain safely stored in Firestore and will sync right back when you sign in again.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryAccent),
                ) {
                    Text("Sign Out", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Surface(
        color = StudioSurface.copy(alpha = 0.94f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioDivider, RoundedCornerShape(18.dp)),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(PrimaryAccent.copy(alpha = 0.18f)),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = SecondaryAccent,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun SettingsOptionRow(
    label: String,
    options: List<String>,
    selected: String,
    tagPrefix: String,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(option) },
                    label = {
                        Text(
                            text = option,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = StudioSurfaceRaised,
                        labelColor = TextSecondary,
                        selectedContainerColor = PrimaryAccent,
                        selectedLabelColor = Color.White,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = StudioDivider,
                        selectedBorderColor = PrimaryAccent,
                    ),
                    modifier = Modifier.testTag("${tagPrefix}_${option.lowercase().replace(" ", "_").replace(":", "_")}"),
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PrimaryAccent,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = StudioSurfaceRaised,
                uncheckedBorderColor = StudioDivider,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun StorageMetricTile(
    label: String,
    value: String,
    detail: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = StudioSurfaceRaised,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.border(1.dp, StudioDivider.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(10.dp),
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
            Text(text = value, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(text = detail, style = MaterialTheme.typography.bodySmall, color = SecondaryAccent, maxLines = 1)
        }
    }
}

private fun directorySizeBytes(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    var total = 0L
    dir.walkTopDown().forEach { file ->
        if (file.isFile) total += file.length()
    }
    return total
}

private fun clearDirectoryContents(dir: File?) {
    if (dir == null || !dir.exists()) return
    dir.listFiles()?.forEach { child ->
        try {
            if (child.isDirectory) child.deleteRecursively() else child.delete()
        } catch (_: Exception) {
        }
    }
}
