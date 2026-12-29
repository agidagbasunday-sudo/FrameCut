package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.data.AiStudioRepository
import com.example.data.LocalStudioStore
import com.example.data.VideoProject
import com.example.ui.FrameCutViewModel
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.BackgroundRemoverScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.ReactScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.ElectricCoral
import com.example.ui.theme.FrameCutTheme
import com.example.ui.theme.LuminousTeal
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Mandatory: Configure App Check with launch intent before any UI, ViewModels, or Firebase AI calls
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            FrameCutTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = StudioVoid,
                ) {
                    FrameCutShell(
                        currentUserId = LocalStudioStore.LOCAL_UID,
                        userDisplayName = "Creator",
                    )
                }
            }
        }
    }
}

private enum class FrameCutTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    STUDIO(R.string.nav_studio, Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_studio"),
    EDITOR(R.string.nav_editor, Icons.Rounded.MovieCreation, Icons.Outlined.MovieCreation, "nav_editor"),
    REACT(R.string.nav_react, Icons.Rounded.Videocam, Icons.Outlined.Videocam, "nav_react"),
    LIVE(R.string.nav_live, Icons.Rounded.Sensors, Icons.Outlined.Sensors, "nav_live"),
    ANALYTICS(R.string.nav_analytics, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_analytics"),
}

@Composable
private fun FrameCutShell(
    currentUserId: String,
    userDisplayName: String,
) {
    val viewModel: FrameCutViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                FrameCutViewModel(
                    localStore = LocalStudioStore(app),
                    aiRepository = AiStudioRepository(),
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName,
                )
            }
        }
    )

    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val analyticsState by viewModel.analyticsState.collectAsStateWithLifecycle()
    val liveMessagesState by viewModel.liveMessagesState.collectAsStateWithLifecycle()
    val selectedProject by viewModel.selectedProject.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val transcriptState by viewModel.transcriptState.collectAsStateWithLifecycle()
    val captionState by viewModel.captionState.collectAsStateWithLifecycle()
    val insightsState by viewModel.insightsState.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(FrameCutTab.STUDIO) }
    var showBgRemover by rememberSaveable { mutableStateOf(false) }
    var bgRemoverTargetProject by remember { mutableStateOf<VideoProject?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearBanner()
    }

    if (!showBgRemover && currentTab != FrameCutTab.STUDIO) {
        BackHandler { currentTab = FrameCutTab.STUDIO }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(StudioVoid)) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = StudioVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = StudioSurfaceHigh,
                        contentColor = TextPrimary,
                        actionColor = LuminousTeal,
                    )
                }
            },
            bottomBar = {
                if (!useRail && !showBgRemover) {
                    NavigationBar(
                        containerColor = StudioSurface,
                        contentColor = TextPrimary,
                    ) {
                        FrameCutTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val label = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCoral,
                                    selectedTextColor = ElectricCoral,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                    indicatorColor = ElectricCoral.copy(alpha = 0.16f),
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && !showBgRemover) {
                    NavigationRail(containerColor = StudioSurface) {
                        FrameCutTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricCoral,
                                    selectedTextColor = ElectricCoral,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                    indicatorColor = ElectricCoral.copy(alpha = 0.16f),
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                if (showBgRemover) {
                    BackgroundRemoverScreen(
                        sourceProject = bgRemoverTargetProject,
                        onBack = { showBgRemover = false },
                        onApplyCutoutToEditor = { cutoutUri, title ->
                            viewModel.applyCutoutToProject(
                                targetProject = bgRemoverTargetProject,
                                cutoutUri = cutoutUri,
                                title = title,
                                onDone = {
                                    showBgRemover = false
                                    currentTab = FrameCutTab.EDITOR
                                },
                            )
                        },
                        onNotice = { viewModel.showNotice(it) },
                    )
                } else {
                    when (currentTab) {
                        FrameCutTab.STUDIO -> StudioScreen(
                            userDisplayName = userDisplayName,
                            projectsState = projectsState,
                            isSyncing = isSyncing,
                            onOpenEditor = { proj ->
                                viewModel.selectProject(proj)
                                currentTab = FrameCutTab.EDITOR
                            },
                            onOpenReact = { currentTab = FrameCutTab.REACT },
                            onOpenBgRemover = {
                                bgRemoverTargetProject = null
                                showBgRemover = true
                            },
                            onLoadStarterPack = { viewModel.loadStarterPack() },
                            onCreateProject = { title, uri, key, duration, aspect, thumbPath ->
                                viewModel.createProjectFromImport(
                                    title = title,
                                    sourceUri = uri,
                                    thumbnailKey = key,
                                    durationMs = duration,
                                    aspectRatio = aspect,
                                    thumbnailPath = thumbPath,
                                    isUserImported = !uri.isNullOrBlank(),
                                    onCreated = { currentTab = FrameCutTab.EDITOR },
                                )
                            },
                            onBackupNow = { proj -> viewModel.saveProjectToCloud(proj) },
                            onDeleteProject = { id -> viewModel.deleteProject(id) },
                        )

                        FrameCutTab.EDITOR -> EditorScreen(
                            project = selectedProject,
                            isSyncing = isSyncing,
                            transcriptState = transcriptState,
                            captionState = captionState,
                            onUpdateDraft = { transform -> viewModel.updateDraft(transform) },
                            onSaveCloud = { status -> viewModel.saveProjectToCloud(markStatus = status) },
                            onRunTranscribe = { notes, frame ->
                                viewModel.runAutoTranscription(notes, frame)
                            },
                            onGenerateCaption = { platform ->
                                viewModel.generatePublishCaption(platform)
                            },
                            onRecordPublished = { platform, title ->
                                viewModel.recordPublishedPost(platform, title)
                            },
                            onOpenBgRemover = { proj ->
                                bgRemoverTargetProject = proj
                                showBgRemover = true
                            },
                            onNotice = { viewModel.showNotice(it) },
                            onCreateDefaultProject = {
                                viewModel.createProjectFromImport(
                                    title = "New 4K Edit",
                                    sourceUri = null,
                                    thumbnailKey = "neon_city",
                                    durationMs = 20000L,
                                    aspectRatio = "9:16",
                                )
                            },
                        )

                        FrameCutTab.REACT -> ReactScreen(
                            activeProject = selectedProject,
                            onSaveReactionToEditor = { title, sourceUri, duration, overlayUri, overlayMask, thumbPath, aspect ->
                                viewModel.createProjectFromImport(
                                    title = title,
                                    sourceUri = sourceUri,
                                    thumbnailKey = "creator_desk",
                                    durationMs = duration,
                                    aspectRatio = aspect,
                                    reactionProject = true,
                                    thumbnailPath = thumbPath,
                                    isUserImported = !sourceUri.isNullOrBlank(),
                                    overlayUri = overlayUri,
                                    overlayMask = overlayMask,
                                    onCreated = { currentTab = FrameCutTab.EDITOR },
                                )
                            },
                            onNotice = { viewModel.showNotice(it) },
                        )

                        FrameCutTab.LIVE -> LiveScreen(
                            userDisplayName = userDisplayName,
                            messagesState = liveMessagesState,
                            onSendMessage = { sender, platform, text ->
                                viewModel.sendLiveChatMessage(sender, platform, text)
                            },
                            onTogglePin = { msgId, pinned ->
                                viewModel.togglePinMessage(msgId, pinned)
                            },
                            onSaveLiveSession = { title, peak, likes, chats ->
                                viewModel.recordLiveSessionAnalytics(title, peak, likes, chats)
                            },
                            onNotice = { viewModel.showNotice(it) },
                        )

                        FrameCutTab.ANALYTICS -> AnalyticsScreen(
                            analyticsState = analyticsState,
                            insightsState = insightsState,
                            onGenerateInsights = { recs -> viewModel.generateAnalyticsInsights(recs) },
                            onUpdateMetrics = { id, v, l, c, s, w ->
                                viewModel.updateAnalytics(id, v, l, c, s, w)
                            },
                            onLoadStarterPack = { viewModel.loadStarterPack() },
                        )
                    }
                }
            }
        }
    }
}
