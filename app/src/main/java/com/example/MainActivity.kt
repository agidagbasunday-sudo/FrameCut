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
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.authStateFlow
import com.example.core.configuredFirebaseAuth
import com.example.core.configuredGoogleWebClientId
import com.example.core.configureAppCheck
import com.example.core.signOut
import com.example.data.AiStudioRepository
import com.example.data.FrameCutRepository
import com.example.data.LocalStudioStore
import com.example.data.ProjectStatus
import com.example.data.StudioSettingsStore
import com.example.data.UiState
import com.example.data.VideoProject
import com.example.ui.FrameCutViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BackgroundRemoverScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.ReactScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.FrameCutTheme
import com.example.ui.theme.PrimaryAccent
import com.example.ui.theme.SecondaryAccent
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.flowOf

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Mandatory: Configure App Check with launch intent before any UI, ViewModels, or Firebase calls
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
                    FrameCutAppRoot()
                }
            }
        }
    }
}

@Composable
private fun FrameCutAppRoot() {
    val context = LocalContext.current
    val auth = remember { configuredFirebaseAuth(context) }
    val signInAvailable = auth != null && configuredGoogleWebClientId(context) != null
    val authState = remember(auth) { auth?.authStateFlow() ?: flowOf(null) }
    val currentUser by authState
        .collectAsStateWithLifecycle(initialValue = auth?.currentUser)
    val user = currentUser
    var showAuthOverlay by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(user?.uid) {
        if (user != null) showAuthOverlay = false
    }

    val sessionKey = user?.uid ?: "guest"
    if (showAuthOverlay && user == null) {
        AuthScreen(
            isSignInAvailable = signInAvailable,
            onAuthSuccess = { showAuthOverlay = false },
            onSkip = { showAuthOverlay = false },
        )
    } else {
        key(sessionKey) {
            FrameCutShell(
                currentUserId = user?.uid ?: LocalStudioStore.LOCAL_UID,
                isSignedIn = user != null,
                userDisplayName = user?.displayName?.takeIf { it.isNotBlank() }
                    ?: user?.email?.substringBefore('@')
                    ?: "Local Creator",
                userEmail = user?.email.orEmpty(),
                onOpenSignIn = { showAuthOverlay = true },
            )
        }
    }
}

private enum class FrameCutTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    STUDIO(R.string.nav_studio, Icons.Rounded.Home, Icons.Outlined.Home, "nav_studio"),
    EDITOR(R.string.nav_editor, Icons.Rounded.MovieCreation, Icons.Outlined.MovieCreation, "nav_editor"),
    REACT(R.string.nav_react, Icons.Rounded.Videocam, Icons.Outlined.Videocam, "nav_react"),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings"),
}

@Composable
private fun FrameCutShell(
    currentUserId: String,
    isSignedIn: Boolean,
    userDisplayName: String,
    userEmail: String,
    onOpenSignIn: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val viewModel: FrameCutViewModel = viewModel(
        key = if (isSignedIn) currentUserId else "guest",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val cloudRepo = if (isSignedIn) {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    FrameCutRepository(db)
                } else {
                    null
                }
                FrameCutViewModel(
                    localStore = LocalStudioStore(app),
                    cloudRepository = cloudRepo,
                    settingsStore = StudioSettingsStore(app),
                    aiRepository = AiStudioRepository(),
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName,
                )
            }
        }
    )

    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val selectedProject by viewModel.selectedProject.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
    val lastBackupError by viewModel.lastBackupError.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val transcriptState by viewModel.transcriptState.collectAsStateWithLifecycle()
    val captionState by viewModel.captionState.collectAsStateWithLifecycle()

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
        val hideAppNav = showBgRemover || (currentTab == FrameCutTab.EDITOR && selectedProject != null)

        Scaffold(
            containerColor = StudioVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = StudioSurfaceHigh,
                        contentColor = TextPrimary,
                        actionColor = SecondaryAccent,
                    )
                }
            },
            bottomBar = {
                if (!useRail && !hideAppNav) {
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
                                    selectedIconColor = PrimaryAccent,
                                    selectedTextColor = PrimaryAccent,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                    indicatorColor = PrimaryAccent.copy(alpha = 0.2f),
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
                if (useRail && !hideAppNav) {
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
                                    selectedIconColor = PrimaryAccent,
                                    selectedTextColor = PrimaryAccent,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                    indicatorColor = PrimaryAccent.copy(alpha = 0.2f),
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
                            defaultAspectRatio = settings.defaultAspectRatio,
                            defaultResolution = settings.defaultResolution,
                            defaultFps = settings.defaultFps,
                            isSyncing = isSyncing,
                            isSignedIn = isSignedIn,
                            onOpenSignIn = onOpenSignIn,
                            onOpenEditor = { proj ->
                                viewModel.selectProject(proj)
                                currentTab = FrameCutTab.EDITOR
                            },
                            onOpenReact = { currentTab = FrameCutTab.REACT },
                            onOpenBgRemover = {
                                bgRemoverTargetProject = null
                                showBgRemover = true
                            },
                            onOpenSettings = { currentTab = FrameCutTab.SETTINGS },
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
                                    title = "New Project",
                                    sourceUri = null,
                                    thumbnailKey = "",
                                    durationMs = 20000L,
                                    aspectRatio = settings.defaultAspectRatio,
                                )
                            },
                            onBack = { currentTab = FrameCutTab.STUDIO },
                            decoderFallbackEnabled = settings.decoderFallbackEnabled,
                            hapticsEnabled = settings.hapticsEnabled,
                        )

                        FrameCutTab.REACT -> ReactScreen(
                            activeProject = selectedProject,
                            onSaveReactionToEditor = { title, sourceUri, duration, overlayUri, overlayMask, thumbPath, aspect, overlayScale, overlayX, overlayY ->
                                viewModel.createProjectFromImport(
                                    title = title,
                                    sourceUri = sourceUri,
                                    thumbnailKey = "",
                                    durationMs = duration,
                                    aspectRatio = aspect,
                                    reactionProject = true,
                                    thumbnailPath = thumbPath,
                                    isUserImported = !sourceUri.isNullOrBlank(),
                                    overlayUri = overlayUri,
                                    overlayMask = overlayMask,
                                    overlayScale = overlayScale,
                                    overlayX = overlayX,
                                    overlayY = overlayY,
                                    onCreated = { currentTab = FrameCutTab.EDITOR },
                                )
                            },
                            onNotice = { viewModel.showNotice(it) },
                        )

                        FrameCutTab.SETTINGS -> {
                            val list = (projectsState as? UiState.Success)?.data.orEmpty()
                            val exported = list.count {
                                it.safeStatus() == ProjectStatus.EXPORTED || it.safeStatus() == ProjectStatus.PUBLISHED
                            }
                            SettingsScreen(
                                settings = settings,
                                projectCount = list.size,
                                exportedCount = exported,
                                projectsJsonSizeBytes = viewModel.projectsJsonSizeBytes(),
                                userDisplayName = userDisplayName,
                                userEmail = userEmail,
                                isSignedIn = isSignedIn,
                                cloudSyncStatus = cloudSyncStatus,
                                isSyncing = isSyncing,
                                lastBackupError = lastBackupError,
                                onSignInClick = onOpenSignIn,
                                onBackupAllNow = { viewModel.backupAllProjectsToCloud() },
                                onSignOut = {
                                    signOut(
                                        credentialManager = CredentialManager.create(context),
                                        scope = scope,
                                    )
                                },
                                onUpdateSettings = { transform -> viewModel.updateSettings(transform) },
                                onResetSettings = { viewModel.resetSettings() },
                                onDeleteAllProjects = { viewModel.clearAllProjects() },
                                onNotice = { viewModel.showNotice(it) },
                            )
                        }
                    }
                }
            }
        }
    }
}
