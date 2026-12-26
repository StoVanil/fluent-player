package io.github.zennmn.fluentplayer

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import kotlinx.coroutines.android.awaitFrame
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import eightbitlab.com.blurview.BlurTarget
import io.github.zennmn.fluentplayer.core.AudioMetadata
import io.github.zennmn.fluentplayer.core.CrashLogStore
import io.github.zennmn.fluentplayer.core.PlayerActionButton
import io.github.zennmn.fluentplayer.core.RepeatMode
import io.github.zennmn.fluentplayer.core.ncm.NcmSong
import io.github.zennmn.fluentplayer.core.update.ApkUpdateInstaller
import io.github.zennmn.fluentplayer.service.PlaybackService
import io.github.zennmn.fluentplayer.ui.components.AnimatedPlayPauseIcon
import io.github.zennmn.fluentplayer.ui.components.FluentAboutDialog
import io.github.zennmn.fluentplayer.ui.components.FluentDownloadManageSheet
import io.github.zennmn.fluentplayer.ui.components.FluentDownloadQualityDialog
import io.github.zennmn.fluentplayer.ui.components.FluentListeningStatsSheet
import io.github.zennmn.fluentplayer.ui.components.FluentSleepTimerSheet
import io.github.zennmn.fluentplayer.ui.components.FluentSongCommentsSheet
import io.github.zennmn.fluentplayer.ui.components.FluentSongWikiSheet
import io.github.zennmn.fluentplayer.ui.components.FluentFirstLaunchMigrationDialog
import io.github.zennmn.fluentplayer.ui.components.FluentSignatureMismatchDialog
import io.github.zennmn.fluentplayer.ui.components.FluentUpdateDialog
import io.github.zennmn.fluentplayer.ui.components.FluentAccentButton
import io.github.zennmn.fluentplayer.ui.components.FluentAcrylicSurface
import io.github.zennmn.fluentplayer.ui.components.FluentBlurSourceBox
import io.github.zennmn.fluentplayer.ui.components.LocalBlurPipeline
import io.github.zennmn.fluentplayer.ui.components.LocalMotionCurvePreset
import io.github.zennmn.fluentplayer.ui.components.PlayerControlsStyle
import io.github.zennmn.fluentplayer.ui.components.PlayerLayoutStyle
import io.github.zennmn.fluentplayer.ui.components.fluentDrillTransition
import io.github.zennmn.fluentplayer.ui.components.fluentTabSlideTransition
import io.github.zennmn.fluentplayer.ui.components.profile
import io.github.zennmn.fluentplayer.ui.components.FluentAudioQualitySheet
import io.github.zennmn.fluentplayer.ui.components.FluentAudioTagsSheet
import io.github.zennmn.fluentplayer.ui.components.FluentCustomizeButtonsSheet
import io.github.zennmn.fluentplayer.ui.components.FluentDivider
import io.github.zennmn.fluentplayer.ui.components.FluentIcon
import io.github.zennmn.fluentplayer.ui.components.FluentLyricTuningSheet
import io.github.zennmn.fluentplayer.ui.components.FluentMicaBackground
import io.github.zennmn.fluentplayer.ui.components.FluentMoreMenuSheet
import io.github.zennmn.fluentplayer.ui.components.DrawerNavEntry
import io.github.zennmn.fluentplayer.ui.components.DrawerSubItem
import io.github.zennmn.fluentplayer.ui.components.FluentNavItem
import io.github.zennmn.fluentplayer.ui.components.FluentNavigationBar
import io.github.zennmn.fluentplayer.ui.components.FluentNavigationPane
import io.github.zennmn.fluentplayer.ui.components.FluentOverlayNavigationDrawer
import io.github.zennmn.fluentplayer.ui.components.HeroBannerMode
import io.github.zennmn.fluentplayer.ui.components.FluentNcmLoginSheet
import io.github.zennmn.fluentplayer.ui.components.FluentOnlineLyricsSheet
import io.github.zennmn.fluentplayer.ui.components.FluentQueueSheet
import io.github.zennmn.fluentplayer.ui.components.FluentSlider
import io.github.zennmn.fluentplayer.ui.components.FluentStandardButton
import io.github.zennmn.fluentplayer.ui.components.FluentSubtleIconButton
import io.github.zennmn.fluentplayer.ui.components.FluentText
import io.github.zennmn.fluentplayer.ui.components.FluentViperDspSheet
import io.github.zennmn.fluentplayer.ui.screens.AlbumDetailScreen
import io.github.zennmn.fluentplayer.ui.screens.ArtistDetailScreen
import io.github.zennmn.fluentplayer.ui.screens.LibraryScreen
import io.github.zennmn.fluentplayer.ui.screens.NeteaseScreen
import io.github.zennmn.fluentplayer.ui.screens.NowPlayingDrawer
import io.github.zennmn.fluentplayer.ui.screens.SettingsCategory
import io.github.zennmn.fluentplayer.ui.screens.SettingsScreen
import io.github.zennmn.fluentplayer.ui.screens.UserDetailScreen
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import io.github.zennmn.fluentplayer.ui.theme.FluentLayoutClass
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import io.github.zennmn.fluentplayer.ui.theme.LocalFluentWindowInfo
import io.github.zennmn.fluentplayer.ui.theme.resolveFluentWindowInfo

class MainActivity : ComponentActivity() {
    private var pendingIncomingIntent by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (CrashLogStore.hasPendingCrash(this)) {
            startActivity(
                Intent(this, CrashSafeModeActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                },
            )
            finish()
            return
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        pendingIncomingIntent = intent
        setContent {
            FluentPlayerApp(
                incomingIntent = pendingIncomingIntent,
                onConsumeIncomingIntent = { pendingIncomingIntent = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingIncomingIntent = intent
    }
}

@Composable
private fun FluentPlayerApp(
    viewModel: PlayerViewModel = viewModel(),
    incomingIntent: Intent? = null,
    onConsumeIncomingIntent: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        viewModel.clearToast()
    }

    LaunchedEffect(state.incognitoMode) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        if (state.incognitoMode) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    val openAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importAudioUris(uris)
    }

    val openLyricsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.loadExternalLyrics(uri)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) viewModel.exportMigrationBackupToUri(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importMigrationBackupFromUri(uri)
    }

    val importScriptLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importScriptSourceFromUri(uri)
    }

    val pickHeroImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.setHeroBannerCustomImage(uri)
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.scanDeviceLocalLibrary()
        } else {
            Toast.makeText(context, "未授予读取音频权限，可改用「导入」按钮选择文件", Toast.LENGTH_SHORT).show()
        }
    }

    val requestScanLocalLibrary: () -> Unit = {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED) {
            viewModel.scanDeviceLocalLibrary()
        } else {
            audioPermLauncher.launch(perm)
        }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* optional permission for media notification on Android 13+ */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Bind MediaController to PlaybackService so Android media notifications & lock screen controls activate
    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controllerFuture = MediaController.Builder(context, token).buildAsync()
        onDispose {
            MediaController.releaseFuture(controllerFuture)
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var libraryViewMode by rememberSaveable { mutableIntStateOf(0) }
    var ncmSubTab by rememberSaveable { mutableIntStateOf(0) }
    var isDrawerOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(incomingIntent) {
        val intent = incomingIntent ?: return@LaunchedEffect
        val data = intent.data
        if (intent.action == Intent.ACTION_VIEW && data != null) {
            val mime = intent.type.orEmpty().lowercase()
            val scheme = data.scheme.orEmpty().lowercase()
            if (mime.startsWith("audio/") || scheme == "content" || scheme == "file") {
                viewModel.handleIncomingAudioUri(data)
            } else {
                viewModel.handleDeepLink(data.toString()) { selectedTab = 1 }
            }
        }
        onConsumeIncomingIntent()
    }
    var settingsCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    val settingsCategory = settingsCategoryId?.let { id -> SettingsCategory.entries.firstOrNull { it.id == id } }
    val setSettingsCategory: (SettingsCategory?) -> Unit = { cat -> settingsCategoryId = cat?.id }
    var isPlayerExpanded by rememberSaveable { mutableStateOf(false) }
    var startDestApplied by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!startDestApplied) {
            startDestApplied = true
            val (initTab, initSub, initExpand) = io.github.zennmn.fluentplayer.core.resolveInitialNavigation(
                dest = state.appStartDestination,
                lastTab = state.lastVisitedTab,
                lastNcmSubTab = state.lastVisitedNcmSubTab,
                hasActiveTrack = state.queue.currentTrack != null,
            )
            selectedTab = initTab
            ncmSubTab = initSub
            if (initExpand) isPlayerExpanded = true
        }
    }
    LaunchedEffect(selectedTab, ncmSubTab) {
        if (startDestApplied) {
            viewModel.recordNavigationPosition(selectedTab, ncmSubTab)
        }
    }
    var activePlayerTab by rememberSaveable { mutableIntStateOf(0) } // 0 = 专辑, 1 = 歌词
    var pureMode by rememberSaveable { mutableStateOf(false) }
    var paneExpandedPref by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var showTagsSheet by remember { mutableStateOf(false) }
    var tagsTrackId by remember { mutableStateOf<String?>(null) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showOnlineLyricsSheet by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showCustomizeButtonsSheet by remember { mutableStateOf(false) }
    var showNcmLoginSheet by remember { mutableStateOf(false) }
    var ncmLoginForVipSlot by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showLyricTuningSheet by remember { mutableStateOf(false) }
    var showViperSheet by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var miniArtworkRect by remember { mutableStateOf<Rect?>(null) }
    var miniTitleRect by remember { mutableStateOf<Rect?>(null) }
    var miniContainerRect by remember { mutableStateOf<Rect?>(null) }
    var miniContainerCornerDp by remember { mutableFloatStateOf(8f) }
    var miniDragOffsetPx by remember { mutableFloatStateOf(0f) }
    var isMiniDragging by remember { mutableStateOf(false) }
    var miniReleaseVelocityY by remember { mutableFloatStateOf(0f) }
    var miniReleaseNonce by remember { mutableIntStateOf(0) }
    var playerExpandProgress by remember { mutableFloatStateOf(0f) }
    var openedDetailBehindPlayer by remember { mutableStateOf(false) }
    var showListeningStatsSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showDownloadManageSheet by remember { mutableStateOf(false) }
    var downloadTargetSong by remember { mutableStateOf<NcmSong?>(null) }

    // Save last playback progress on stop and reconcile background track switches on resume
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.persistPlaybackProgressNow()
                Lifecycle.Event.ON_RESUME -> viewModel.reconcileWithHostIfNeeded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Hierarchical Back navigation: always step up one level before exiting app
    val hasParentLevel = !isPlayerExpanded && !showQueueSheet && !showTagsSheet &&
        !showOnlineLyricsSheet && !showMoreSheet && !showCustomizeButtonsSheet &&
        !showNcmLoginSheet && !showAboutDialog && !showLyricTuningSheet && !showViperSheet && !showQualitySheet &&
        !showListeningStatsSheet && !showSleepTimerSheet && !showDownloadManageSheet &&
        downloadTargetSong == null && state.commentsTargetSong == null && state.wikiTargetSong == null &&
        !state.appUpdate.showUpdateDialog && (
            state.ncmSelectedUser != null || state.ncmSelectedArtist != null || state.ncmSelectedAlbum != null ||
                (selectedTab == 1 && state.ncmSelectedPlaylist != null) ||
                (selectedTab == 2 && settingsCategory != null) ||
                (selectedTab == 1 && ncmSubTab != 0) ||
                selectedTab != 0
            )
    if (hasParentLevel) {
        BackHandler {
            when {
                state.ncmSelectedUser != null -> viewModel.closeNcmUser()
                state.ncmSelectedArtist != null -> viewModel.closeNcmArtist()
                state.ncmSelectedAlbum != null -> viewModel.closeNcmAlbum()
                selectedTab == 1 && state.ncmSelectedPlaylist != null -> viewModel.closeNcmPlaylist()
                selectedTab == 2 && settingsCategory != null -> setSettingsCategory(null)
                selectedTab == 1 && ncmSubTab != 0 -> ncmSubTab = 0
                selectedTab != 0 -> selectedTab = 0
            }
        }
    }

    FluentTheme(
        colorSchemeModeIndex = state.colorSchemeModeIndex,
        accentPresetIndex = state.accentPresetIndex,
        artworkSeedColor = state.artworkSeedColor,
        useArtworkColor = state.useArtworkColor,
        micaTintEnabled = state.micaTintEnabled,
        forceLightSystemBarIcons = isPlayerExpanded,
    ) {
        val currentTrack = state.queue.currentTrack
        val activeTagsMeta: AudioMetadata = remember(tagsTrackId, state.queue.items, state.queue.currentIndex) {
            val target = tagsTrackId?.let { id -> state.queue.items.firstOrNull { it.id == id } } ?: currentTrack
            target?.metadata ?: AudioMetadata()
        }
        val defaultSearchQuery = remember(currentTrack?.id, currentTrack?.displayTitle, currentTrack?.displayArtist) {
            val t = currentTrack?.metadata?.title.orEmpty()
            val a = currentTrack?.metadata?.artist.orEmpty()
            when {
                t.isNotBlank() && a.isNotBlank() -> "$t - $a"
                t.isNotBlank() -> t
                else -> ""
            }
        }
        val navLibraryLabel = context.getString(R.string.nav_library)
        val navNeteaseLabel = context.getString(R.string.nav_netease)
        val navSettingsLabel = context.getString(R.string.nav_settings)
        val navItems = remember(navLibraryLabel, navNeteaseLabel, navSettingsLabel) {
            listOf(
                FluentNavItem(navLibraryLabel, FluentIcons.Library),
                FluentNavItem(navNeteaseLabel, FluentIcons.MusicNote),
                FluentNavItem(navSettingsLabel, FluentIcons.Settings),
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val windowInfo = resolveFluentWindowInfo(maxWidth.value, maxHeight.value)
            FluentMicaBackground {
                CompositionLocalProvider(
                    LocalFluentWindowInfo provides windowInfo,
                    LocalMotionCurvePreset provides state.motionCurvePreset,
                    LocalBlurPipeline provides state.blurPipeline,
                ) {
                    val isTabletLayout = windowInfo.useDesktopTransportBar
                    val isPhoneLandscape = windowInfo.layoutClass == FluentLayoutClass.PHONE_LANDSCAPE
                    val mainHazeState = rememberHazeState()
                    var mainBlurTarget by remember { mutableStateOf<BlurTarget?>(null) }
                    val paneExpanded = if (isTabletLayout) {
                        paneExpandedPref ?: windowInfo.expandSideNavByDefault
                    } else {
                        false
                    }

                    when {
                        // Tablet portrait & landscape: left NavigationPane + right content + full-width Win11 desktop transport bar
                        isTabletLayout -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                ) {
                                    FluentNavigationPane(
                                        items = navItems,
                                        selectedIndex = selectedTab,
                                        onSelect = { selectedTab = it },
                                        expanded = paneExpanded,
                                        allowToggle = true,
                                        onToggleExpanded = { paneExpandedPref = !paneExpanded },
                                        nowPlayingTitle = currentTrack?.let { "正在播放" },
                                        onOpenNowPlaying = currentTrack?.let { { isPlayerExpanded = true } },
                                    )
                                    FluentBlurSourceBox(
                                        hazeState = mainHazeState,
                                        onBlurTargetChanged = { mainBlurTarget = it },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxSize(),
                                    ) {
                                        MainTabContent(
                                            selectedTab = selectedTab,
                                            ncmSubTab = ncmSubTab,
                                            onChangeNcmSubTab = { ncmSubTab = it },
                                            settingsCategory = settingsCategory,
                                            onSelectSettingsCategory = setSettingsCategory,
                                            state = state,
                                            viewModel = viewModel,
                                            bottomInsetPadding = PaddingValues(0.dp),
                                            onImportAudio = { openAudioLauncher.launch(arrayOf("audio/*")) },
                                            onSelectTrack = { id ->
                                                viewModel.selectLocalTrack(id, autoPlay = true)
                                                isPlayerExpanded = true
                                            },
                                            onOpenTrackTags = { id ->
                                                tagsTrackId = id
                                                showTagsSheet = true
                                            },
                                            onOpenCustomizeButtons = { showCustomizeButtonsSheet = true },
                                            onOpenNcmLogin = {
                                                ncmLoginForVipSlot = false
                                                showNcmLoginSheet = true
                                            },
                                            onOpenVipLogin = {
                                                ncmLoginForVipSlot = true
                                                showNcmLoginSheet = true
                                            },
                                            onExpandPlayer = { isPlayerExpanded = true },
                                            onOpenAbout = { showAboutDialog = true },
                                            onOpenStats = {
                                                viewModel.refreshListeningStats(fetchNetease = true)
                                                showListeningStatsSheet = true
                                            },
                                            onOpenDownloads = { showDownloadManageSheet = true },
                                            onOpenSleepTimer = { showSleepTimerSheet = true },
    onRequestDownload = { song -> downloadTargetSong = song },
                                            onExportBackup = { exportBackupLauncher.launch("FluentLyric-backup.zip") },
                                            onImportBackup = { importBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                                            onScanLocalLibrary = requestScanLocalLibrary,
                                            onImportScriptSource = { importScriptLauncher.launch(arrayOf("application/javascript", "text/javascript", "text/plain", "*/*")) },
                                            onPickHeroImage = { pickHeroImageLauncher.launch(arrayOf("image/*")) },
                                            heroBannerBitmap = when (state.heroBannerMode) {
                                                HeroBannerMode.CUSTOM_IMAGE -> state.heroCustomBitmap
                                                HeroBannerMode.CURRENT_ARTWORK -> state.artworkBitmap
                                                else -> null
                                            },
                                            libraryViewMode = libraryViewMode,
                                        )
                                    }
                                }
                                if (currentTrack != null) {
                                    FluentDesktopTransportBar(
                                        state = state,
                                        viewModel = viewModel,
                                        hazeState = mainHazeState,
                                        blurTarget = mainBlurTarget,
                                        hideArtwork = isPlayerExpanded || playerExpandProgress > 0.001f,
                                        onContainerBoundsChanged = { rect, corner ->
                                            if (!isPlayerExpanded && playerExpandProgress <= 0.001f) {
                                                miniContainerRect = rect
                                                miniContainerCornerDp = corner
                                            }
                                        },
                                        onArtworkBoundsChanged = {
                                            if (!isPlayerExpanded && playerExpandProgress <= 0.001f) miniArtworkRect = it
                                        },
                                        onTitleBoundsChanged = {
                                            if (!isPlayerExpanded && playerExpandProgress <= 0.001f) miniTitleRect = it
                                        },
                                        onExpand = { isPlayerExpanded = true },
                                        onOpenQueue = { showQueueSheet = true },
                                        onOpenOnlineLyrics = { showOnlineLyricsSheet = true },
                                        onOpenTags = {
                                            tagsTrackId = currentTrack.id
                                            showTagsSheet = true
                                        },
                                    )
                                }
                            }
                        }

                        // Phone landscape: compact left rail + content + sleek single-row mini bar
                        isPhoneLandscape -> {
                            Row(modifier = Modifier.fillMaxSize()) {
                                FluentNavigationPane(
                                    items = navItems,
                                    selectedIndex = selectedTab,
                                    onSelect = { selectedTab = it },
                                    expanded = false,
                                    allowToggle = false,
                                    onToggleExpanded = {},
                                    nowPlayingTitle = currentTrack?.let { "播放" },
                                    onOpenNowPlaying = currentTrack?.let { { isPlayerExpanded = true } },
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize(),
                                ) {
                                    FluentBlurSourceBox(
                                        hazeState = mainHazeState,
                                        onBlurTargetChanged = { mainBlurTarget = it },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                    ) {
                                        MainTabContent(
                                            selectedTab = selectedTab,
                                            ncmSubTab = ncmSubTab,
                                            onChangeNcmSubTab = { ncmSubTab = it },
                                            settingsCategory = settingsCategory,
                                            onSelectSettingsCategory = setSettingsCategory,
                                            state = state,
                                            viewModel = viewModel,
                                            bottomInsetPadding = PaddingValues(0.dp),
                                            onImportAudio = { openAudioLauncher.launch(arrayOf("audio/*")) },
                                            onSelectTrack = { id ->
                                                viewModel.selectLocalTrack(id, autoPlay = true)
                                                isPlayerExpanded = true
                                            },
                                            onOpenTrackTags = { id ->
                                                tagsTrackId = id
                                                showTagsSheet = true
                                            },
                                            onOpenCustomizeButtons = { showCustomizeButtonsSheet = true },
                                            onOpenNcmLogin = {
                                                ncmLoginForVipSlot = false
                                                showNcmLoginSheet = true
                                            },
                                            onOpenVipLogin = {
                                                ncmLoginForVipSlot = true
                                                showNcmLoginSheet = true
                                            },
                                            onExpandPlayer = { isPlayerExpanded = true },
                                            onOpenAbout = { showAboutDialog = true },
                                            onOpenStats = {
                                                viewModel.refreshListeningStats(fetchNetease = true)
                                                showListeningStatsSheet = true
                                            },
                                            onOpenDownloads = { showDownloadManageSheet = true },
                                            onOpenSleepTimer = { showSleepTimerSheet = true },
    onRequestDownload = { song -> downloadTargetSong = song },
                                            onExportBackup = { exportBackupLauncher.launch("FluentLyric-backup.zip") },
                                            onImportBackup = { importBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                                            onScanLocalLibrary = requestScanLocalLibrary,
                                            onImportScriptSource = { importScriptLauncher.launch(arrayOf("application/javascript", "text/javascript", "text/plain", "*/*")) },
                                            onPickHeroImage = { pickHeroImageLauncher.launch(arrayOf("image/*")) },
                                            heroBannerBitmap = when (state.heroBannerMode) {
                                                HeroBannerMode.CUSTOM_IMAGE -> state.heroCustomBitmap
                                                HeroBannerMode.CURRENT_ARTWORK -> state.artworkBitmap
                                                else -> null
                                            },
                                            libraryViewMode = libraryViewMode,
                                        )
                                    }
                                    if (currentTrack != null) {
                                        FluentCompactLandscapeBar(
                                            state = state,
                                            hazeState = mainHazeState,
                                            blurTarget = mainBlurTarget,
                                            hideArtwork = isPlayerExpanded || playerExpandProgress > 0.001f,
                                            onContainerBoundsChanged = { rect, corner ->
                                                if (!isPlayerExpanded && playerExpandProgress <= 0.001f) {
                                                    miniContainerRect = rect
                                                    miniContainerCornerDp = corner
                                                }
                                            },
                                            onArtworkBoundsChanged = {
                                                if (!isPlayerExpanded && playerExpandProgress <= 0.001f) miniArtworkRect = it
                                            },
                                            onTitleBoundsChanged = {
                                                if (!isPlayerExpanded && playerExpandProgress <= 0.001f) miniTitleRect = it
                                            },
                                            onExpand = { isPlayerExpanded = true },
                                            onTogglePlayPause = { viewModel.togglePlayPause() },
                                            onSkipNext = { viewModel.skipNext() },
                                            onSkipPrevious = { viewModel.skipPrevious() },
                                            onOpenQueue = { showQueueSheet = true },
                                        )
                                    }
                                }
                            }
                        }

                        // Phone portrait: global WinUI 3 Overlay sidebar (no bottom bar) + floating Acrylic mini player
                        else -> {
                            val resolvedHeroBitmap = when (state.heroBannerMode) {
                                HeroBannerMode.CUSTOM_IMAGE -> state.heroCustomBitmap
                                HeroBannerMode.CURRENT_ARTWORK -> state.artworkBitmap
                                else -> null
                            }
                            Box(modifier = Modifier.fillMaxSize()) {
                                val contentBottomPad = PaddingValues(
                                    bottom = if (currentTrack != null) 96.dp else 20.dp,
                                )
                                FluentBlurSourceBox(
                                    hazeState = mainHazeState,
                                    onBlurTargetChanged = { mainBlurTarget = it },
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    MainTabContent(
                                        selectedTab = selectedTab,
                                        ncmSubTab = ncmSubTab,
                                        onChangeNcmSubTab = { ncmSubTab = it },
                                        settingsCategory = settingsCategory,
                                        onSelectSettingsCategory = setSettingsCategory,
                                        state = state,
                                        viewModel = viewModel,
                                        bottomInsetPadding = contentBottomPad,
                                        onImportAudio = { openAudioLauncher.launch(arrayOf("audio/*")) },
                                        onSelectTrack = { id ->
                                            viewModel.selectLocalTrack(id, autoPlay = true)
                                            isPlayerExpanded = true
                                        },
                                        onOpenTrackTags = { id ->
                                            tagsTrackId = id
                                            showTagsSheet = true
                                        },
                                        onOpenCustomizeButtons = { showCustomizeButtonsSheet = true },
                                        onOpenNcmLogin = {
                                            ncmLoginForVipSlot = false
                                            showNcmLoginSheet = true
                                        },
                                        onOpenVipLogin = {
                                            ncmLoginForVipSlot = true
                                            showNcmLoginSheet = true
                                        },
                                        onExpandPlayer = { isPlayerExpanded = true },
                                        onOpenAbout = { showAboutDialog = true },
                                        onOpenStats = {
                                            viewModel.refreshListeningStats(fetchNetease = true)
                                            showListeningStatsSheet = true
                                        },
                                        onOpenDownloads = { showDownloadManageSheet = true },
                                        onOpenSleepTimer = { showSleepTimerSheet = true },
                                        onRequestDownload = { song -> downloadTargetSong = song },
                                        onExportBackup = { exportBackupLauncher.launch("FluentLyric-backup.zip") },
                                        onImportBackup = { importBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                                        onScanLocalLibrary = requestScanLocalLibrary,
                                        onImportScriptSource = { importScriptLauncher.launch(arrayOf("application/javascript", "text/javascript", "text/plain", "*/*")) },
                                        onPickHeroImage = { pickHeroImageLauncher.launch(arrayOf("image/*")) },
                                        heroBannerBitmap = resolvedHeroBitmap,
                                        libraryViewMode = libraryViewMode,
                                        onOpenDrawer = { isDrawerOpen = true },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                // Left-edge drag zone to open the global WinUI 3 sidebar drawer
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .width(20.dp)
                                        .fillMaxSize()
                                        .pointerInput(Unit) {
                                            var totalDrag = 0f
                                            detectHorizontalDragGestures(
                                                onDragStart = { totalDrag = 0f },
                                                onHorizontalDrag = { _, dragAmount ->
                                                    totalDrag += dragAmount
                                                    if (totalDrag > 42f) {
                                                        isDrawerOpen = true
                                                        totalDrag = 0f
                                                    }
                                                },
                                            )
                                        },
                                )

                                if (currentTrack != null) {
                                    val density = LocalDensity.current
                                    val openThresholdPx = with(density) { 110.dp.toPx() }
                                    val openVelThresholdPx = with(density) { 750.dp.toPx() }
                                    val miniHiddenByShell = isPlayerExpanded || playerExpandProgress > 0.001f || isMiniDragging
                                    FluentMiniPlayerBar(
                                        state = state,
                                        hazeState = mainHazeState,
                                        blurTarget = mainBlurTarget,
                                        hideArtwork = miniHiddenByShell,
                                        containerAlpha = if (miniHiddenByShell) 0f else 1f,
                                        isShellActive = miniHiddenByShell,
                                        onExpand = { isPlayerExpanded = true },
                                        onTogglePlayPause = { viewModel.togglePlayPause() },
                                        onSkipNext = { viewModel.skipNext() },
                                        onSkipPrevious = { viewModel.skipPrevious() },
                                        onOpenQueue = { showQueueSheet = true },
                                        onContainerBoundsChanged = { rect, corner ->
                                            if (!miniHiddenByShell) {
                                                miniContainerRect = rect
                                                miniContainerCornerDp = corner
                                            }
                                        },
                                        onArtworkBoundsChanged = {
                                            if (!miniHiddenByShell) miniArtworkRect = it
                                        },
                                        onTitleBoundsChanged = {
                                            if (!miniHiddenByShell) miniTitleRect = it
                                        },
                                        onVerticalSwipeDrag = { dy ->
                                            isMiniDragging = true
                                            miniDragOffsetPx = (miniDragOffsetPx + dy).coerceAtMost(0f)
                                        },
                                        onVerticalSwipeRelease = { vy ->
                                            val shouldOpen = miniDragOffsetPx < -openThresholdPx || vy < -openVelThresholdPx
                                            miniReleaseVelocityY = vy
                                            miniReleaseNonce++
                                            isMiniDragging = false
                                            if (shouldOpen) {
                                                isPlayerExpanded = true
                                            }
                                            miniDragOffsetPx = 0f
                                        },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .navigationBarsPadding()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                    )
                                }

                                val primaryDrawerEntries = listOf(
                                    DrawerNavEntry(
                                        id = "library",
                                        label = navLibraryLabel,
                                        icon = FluentIcons.Library,
                                        selected = selectedTab == 0,
                                        initiallyExpanded = selectedTab == 0,
                                        subItems = listOf(
                                            DrawerSubItem("lib_all", "全部曲目", selectedTab == 0 && libraryViewMode == 0) {
                                                selectedTab = 0
                                                libraryViewMode = 0
                                            },
                                            DrawerSubItem("lib_folders", "文件夹", selectedTab == 0 && libraryViewMode == 1) {
                                                selectedTab = 0
                                                libraryViewMode = 1
                                            },
                                        ),
                                        onClick = { selectedTab = 0 },
                                    ),
                                    DrawerNavEntry(
                                        id = "netease",
                                        label = navNeteaseLabel,
                                        icon = FluentIcons.MusicNote,
                                        selected = selectedTab == 1,
                                        initiallyExpanded = selectedTab == 1,
                                        subItems = listOf(
                                            DrawerSubItem("ncm_rec", "推荐", selectedTab == 1 && ncmSubTab == 0) {
                                                selectedTab = 1
                                                ncmSubTab = 0
                                            },
                                            DrawerSubItem("ncm_search", "搜索", selectedTab == 1 && ncmSubTab == 1) {
                                                selectedTab = 1
                                                ncmSubTab = 1
                                            },
                                            DrawerSubItem("ncm_pl", "我的歌单", selectedTab == 1 && ncmSubTab == 2) {
                                                selectedTab = 1
                                                ncmSubTab = 2
                                            },
                                        ),
                                        onClick = { selectedTab = 1 },
                                    ),
                                    DrawerNavEntry(
                                        id = "settings",
                                        label = navSettingsLabel,
                                        icon = FluentIcons.Settings,
                                        selected = selectedTab == 2 && settingsCategory != SettingsCategory.ABOUT,
                                        initiallyExpanded = selectedTab == 2 && settingsCategory != SettingsCategory.ABOUT,
                                        subItems = SettingsCategory.entries
                                            .filter { it != SettingsCategory.ABOUT }
                                            .map { cat ->
                                                DrawerSubItem("set_${cat.id}", cat.title, selectedTab == 2 && settingsCategory == cat) {
                                                    selectedTab = 2
                                                    setSettingsCategory(cat)
                                                }
                                            },
                                        onClick = { selectedTab = 2 },
                                    ),
                                )
                                val quickDrawerEntries = listOf(
                                    DrawerNavEntry("queue", "播放队列", FluentIcons.Queue, false, onClick = { showQueueSheet = true }),
                                    DrawerNavEntry("stats", "听歌统计", FluentIcons.TopList, false, onClick = {
                                        viewModel.refreshListeningStats(fetchNetease = true)
                                        showListeningStatsSheet = true
                                    }),
                                    DrawerNavEntry("downloads", "下载管理", FluentIcons.Storage, false, onClick = { showDownloadManageSheet = true }),
                                    DrawerNavEntry("sleep", "定时关闭", FluentIcons.Timer, false, onClick = { showSleepTimerSheet = true }),
                                )
                                val aboutDrawerEntry = DrawerNavEntry(
                                    id = "about",
                                    label = "关于 FluentLyric",
                                    icon = FluentIcons.Info,
                                    selected = selectedTab == 2 && settingsCategory == SettingsCategory.ABOUT,
                                    onClick = {
                                        selectedTab = 2
                                        setSettingsCategory(SettingsCategory.ABOUT)
                                    },
                                )
                                FluentOverlayNavigationDrawer(
                                    visible = isDrawerOpen,
                                    appName = "FluentLyric",
                                    versionText = "v${BuildConfig.VERSION_NAME}",
                                    primaryEntries = primaryDrawerEntries,
                                    quickEntries = quickDrawerEntries,
                                    aboutEntry = aboutDrawerEntry,
                                    onDismiss = { isDrawerOpen = false },
                                )
                            }
                        }
                    }

                    val currentNcmSong = remember(currentTrack?.id, currentTrack?.metadata, currentTrack?.artworkUrl) {
                        currentTrack?.ncmSongId?.let { songId ->
                            NcmSong(
                                id = songId,
                                name = currentTrack.displayTitle,
                                artists = currentTrack.displayArtist,
                                album = currentTrack.metadata.album,
                                artworkUrl = currentTrack.artworkUrl.orEmpty(),
                                durationMs = currentTrack.metadata.durationMs,
                                artistId = currentTrack.ncmArtistId,
                                albumId = currentTrack.ncmAlbumId,
                            )
                        }
                    }

                    // Full-screen Artist / Album / User Hero Detail Pages:
                    // When opened while NowPlaying is visible, mount IMMEDIATELY behind it and smoothly collapse NowPlaying!
                    val selArtist = state.ncmSelectedArtist
                    val selAlbum = state.ncmSelectedAlbum
                    val selUser = state.ncmSelectedUser
                    val activeEntityDetail: ActiveEntityDetail? = when {
                        selArtist != null -> ActiveEntityDetail.Artist(selArtist)
                        selAlbum != null -> ActiveEntityDetail.Album(selAlbum)
                        selUser != null -> ActiveEntityDetail.User(selUser)
                        else -> null
                    }
                    val activeDetailKey = when (activeEntityDetail) {
                        is ActiveEntityDetail.Artist -> "artist_${activeEntityDetail.data.artist.id}"
                        is ActiveEntityDetail.Album -> "album_${activeEntityDetail.data.album.id}"
                        is ActiveEntityDetail.User -> "user_${activeEntityDetail.data.uid}"
                        null -> null
                    }
                    LaunchedEffect(activeDetailKey) {
                        if (activeDetailKey != null && isPlayerExpanded) {
                            openedDetailBehindPlayer = true
                            awaitFrame()
                            isPlayerExpanded = false
                        } else if (activeDetailKey == null) {
                            openedDetailBehindPlayer = false
                        }
                    }
                    val detailMotionProfile = state.motionCurvePreset.profile()
                    AnimatedContent(
                        targetState = activeEntityDetail,
                        transitionSpec = {
                            if (openedDetailBehindPlayer && targetState != null) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else if (targetState != null) {
                                (
                                    slideInHorizontally(
                                        animationSpec = detailMotionProfile.spatialSpring(),
                                        initialOffsetX = { it },
                                    ) + fadeIn(tween(detailMotionProfile.enterDurationMs))
                                    ) togetherWith fadeOut(tween(120))
                            } else {
                                fadeIn(tween(120)) togetherWith (
                                    slideOutHorizontally(
                                        animationSpec = tween(detailMotionProfile.exitDurationMs, easing = detailMotionProfile.exit),
                                        targetOffsetX = { it },
                                    ) + fadeOut(tween(detailMotionProfile.exitDurationMs))
                                    )
                            }
                        },
                        contentKey = { detail ->
                            when (detail) {
                                is ActiveEntityDetail.Artist -> "artist_${detail.data.artist.id}"
                                is ActiveEntityDetail.Album -> "album_${detail.data.album.id}"
                                is ActiveEntityDetail.User -> "user_${detail.data.uid}"
                                null -> "none"
                            }
                        },
                        label = "entityDetailDrill",
                    ) { detail ->
                        when (detail) {
                            is ActiveEntityDetail.Artist -> {
                                val activeDetailArtist = detail.data
                                ArtistDetailScreen(
                                    detail = activeDetailArtist,
                                    favoriteIds = state.activeFavoriteSongIds,
                                    cardRevealOrigin = state.cardRevealOrigin,
                                    colorSchemeModeIndex = state.colorSchemeModeIndex,
                                    onBack = { viewModel.closeNcmArtist() },
                                    onToggleFollow = { viewModel.toggleFollowArtist(activeDetailArtist.artist.id) },
                                    onPlaySongs = { songs, idx ->
                                        viewModel.playNcmSongList(songs, idx)
                                        isPlayerExpanded = true
                                    },
                                    onPlayNext = { viewModel.playNcmSongNext(it) },
                                    onToggleFavorite = { viewModel.toggleLocalFavorite(it) },
                                    onOpenAlbum = { viewModel.openNcmAlbum(it.id) },
                                    onOpenComments = { viewModel.openSongComments(it) },
                                    onOpenWiki = { viewModel.openSongWiki(it) },
                                    onRequestDownload = { downloadTargetSong = it },
                                )
                            }
                            is ActiveEntityDetail.Album -> {
                                val activeDetailAlbum = detail.data
                                AlbumDetailScreen(
                                    detail = activeDetailAlbum,
                                    favoriteIds = state.activeFavoriteSongIds,
                                    cardRevealOrigin = state.cardRevealOrigin,
                                    colorSchemeModeIndex = state.colorSchemeModeIndex,
                                    onBack = { viewModel.closeNcmAlbum() },
                                    onToggleSubscribe = { viewModel.toggleSubscribeAlbum(activeDetailAlbum.album.id) },
                                    onOpenArtist = { viewModel.openNcmArtist(it) },
                                    onOpenAlbum = { viewModel.openNcmAlbum(it.id) },
                                    onPlaySongs = { songs, idx ->
                                        viewModel.playNcmSongList(songs, idx)
                                        isPlayerExpanded = true
                                    },
                                    onPlayNext = { viewModel.playNcmSongNext(it) },
                                    onToggleFavorite = { viewModel.toggleLocalFavorite(it) },
                                    onOpenComments = { viewModel.openSongComments(it) },
                                    onOpenWiki = { viewModel.openSongWiki(it) },
                                    onRequestDownload = { downloadTargetSong = it },
                                )
                            }
                            is ActiveEntityDetail.User -> {
                                val activeDetailUser = detail.data
                                UserDetailScreen(
                                    detail = activeDetailUser,
                                    favoriteIds = state.activeFavoriteSongIds,
                                    cardRevealOrigin = state.cardRevealOrigin,
                                    colorSchemeModeIndex = state.colorSchemeModeIndex,
                                    onBack = { viewModel.closeNcmUser() },
                                    onToggleFollow = { viewModel.toggleFollowUser(activeDetailUser.uid) },
                                    onOpenPlaylist = { pl ->
                                        viewModel.closeNcmUser()
                                        selectedTab = 1
                                        viewModel.openNcmPlaylist(pl)
                                    },
                                    onPlaySongs = { songs, idx ->
                                        viewModel.playNcmSongList(songs, idx)
                                        isPlayerExpanded = true
                                    },
                                    onPlayNext = { viewModel.playNcmSongNext(it) },
                                    onToggleFavorite = { viewModel.toggleLocalFavorite(it) },
                                    onOpenComments = { viewModel.openSongComments(it) },
                                    onOpenWiki = { viewModel.openSongWiki(it) },
                                    onRequestDownload = { downloadTargetSong = it },
                                )
                            }
                            null -> Unit
                        }
                    }

                    // Full-screen Now Playing Drawer (split view on wide screens)
                    NowPlayingDrawer(
                        visible = isPlayerExpanded,
                        activeTab = activePlayerTab,
                        onChangeTab = { activePlayerTab = it },
                        viewModel = viewModel,
                        state = state,
                        pureMode = pureMode,
                        onTogglePureMode = { pureMode = !pureMode },
                        onDismiss = { isPlayerExpanded = false },
                        onOpenQueue = { showQueueSheet = true },
                        onOpenOnlineLyrics = { showOnlineLyricsSheet = true },
                        onOpenTags = {
                            tagsTrackId = currentTrack?.id
                            showTagsSheet = true
                        },
                        onOpenQuality = { showQualitySheet = true },
                        onImportLyrics = { openLyricsLauncher.launch(arrayOf("*/*")) },
                        onOpenMore = { showMoreSheet = true },
                        onOpenViper = { showViperSheet = true },
                        onOpenComments = { currentNcmSong?.let { viewModel.openSongComments(it) } },
                        onOpenWiki = { currentNcmSong?.let { viewModel.openSongWiki(it) } },
                        onRequestDownload = { currentNcmSong?.let { downloadTargetSong = it } },
                        onOpenSleepTimer = { showSleepTimerSheet = true },
                        onOpenArtist = {
                            currentTrack?.let { tr ->
                                viewModel.openArtistFromTrack(tr) {
                                    selectedTab = 1
                                }
                            }
                        },
                        onOpenAlbum = {
                            currentTrack?.let { tr ->
                                viewModel.openAlbumFromTrack(tr) {
                                    selectedTab = 1
                                }
                            }
                        },
                        miniArtworkRect = miniArtworkRect,
                        miniTitleRect = miniTitleRect,
                        miniContainerRect = miniContainerRect,
                        miniContainerCornerDp = miniContainerCornerDp,
                        miniSurfaceColor = FluentTheme.colors.cardFill,
                        miniBorderColor = FluentTheme.colors.cardStroke,
                        miniArtworkBorderColor = FluentTheme.colors.controlStroke,
                        miniHazeState = mainHazeState,
                        miniBlurTarget = mainBlurTarget,
                        miniTitleColor = FluentTheme.colors.textPrimary,
                        miniSubtitleColor = FluentTheme.colors.textSecondary,
                        externalDragOffsetPx = miniDragOffsetPx,
                        isExternalDragging = isMiniDragging,
                        externalReleaseVelocityY = miniReleaseVelocityY,
                        externalReleaseNonce = miniReleaseNonce,
                        onExpandProgressChanged = { playerExpandProgress = it },
                    )

                    // Pure Compose Overlays
                    FluentQueueSheet(
                        visible = showQueueSheet,
                        queue = state.queue,
                        fetchArtwork = { url -> viewModel.fetchArtworkBitmap(url) },
                        onDismiss = { showQueueSheet = false },
                        onSelectTrack = { id ->
                            viewModel.selectTrack(id, autoPlay = true)
                            showQueueSheet = false
                        },
                        onRemoveTrack = { id -> viewModel.removeTrack(id) },
                        onClearQueue = {
                            viewModel.clearQueue()
                            showQueueSheet = false
                            isPlayerExpanded = false
                        },
                        onMoveUp = { id -> viewModel.moveQueueItemUp(id) },
                        onMoveDown = { id -> viewModel.moveQueueItemDown(id) },
                        onMoveToNext = { id -> viewModel.moveQueueItemToNext(id) },
                        onMoveItem = { from, to -> viewModel.moveQueueItem(from, to) },
                        onShuffleUpcoming = { viewModel.shuffleQueueUpcoming() },
                        onClearExceptCurrent = { viewModel.clearQueueExceptCurrent() },
                    )

                    FluentAudioTagsSheet(
                        visible = showTagsSheet,
                        metadata = activeTagsMeta,
                        onDismiss = { showTagsSheet = false },
                        onCopyAll = { viewModel.copyAllTags(context) },
                    )

                    FluentOnlineLyricsSheet(
                        visible = showOnlineLyricsSheet,
                        defaultQuery = defaultSearchQuery,
                        isSearching = state.isSearchingOnlineLyrics,
                        results = state.onlineSearchResults,
                        error = state.onlineSearchError,
                        onDismiss = { showOnlineLyricsSheet = false },
                        onSearch = { source, query -> viewModel.searchOnlineLyrics(source, query) },
                        onApply = { candidate ->
                            viewModel.applyOnlineCandidate(candidate)
                            showOnlineLyricsSheet = false
                        },
                        onImportLocalLyrics = { openLyricsLauncher.launch(arrayOf("*/*")) },
                        onApplyEmbeddedLyrics = { viewModel.applyEmbeddedLyricsFromCurrent() },
                    )

                    val currentNcmId = currentTrack?.ncmSongId
                    val isCurrentLocalFav = currentNcmId != null && currentNcmId in state.activeFavoriteSongIds
                    val favMenuLabel = when {
                        state.incognitoMode -> if (isCurrentLocalFav) "移除无痕暂存收藏" else "无痕暂存收藏（不入账号）"
                        state.ncmAccount != null -> if (isCurrentLocalFav) "取消网易云账号收藏" else "收藏到网易云账号"
                        else -> if (isCurrentLocalFav) "取消本地收藏" else "加入本地收藏"
                    }
                    val placedPlayerActions = remember(
                        state.topRightActions,
                        state.titleRightActions,
                        state.bottomActions,
                        state.playerLayoutStyle,
                    ) {
                        buildSet {
                            addAll(state.topRightActions)
                            addAll(state.titleRightActions)
                            addAll(state.bottomActions)
                            if (state.playerLayoutStyle != PlayerLayoutStyle.CLASSIC_FLUENT) {
                                add(PlayerActionButton.QUEUE)
                                add(PlayerActionButton.VIPER_DSP)
                                add(PlayerActionButton.SLEEP_TIMER)
                                add(PlayerActionButton.AUDIO_TAGS)
                            }
                        }
                    }
                    FluentMoreMenuSheet(
                        visible = showMoreSheet,
                        playbackSpeed = state.playbackSpeed,
                        pureMode = pureMode,
                        incognitoMode = state.incognitoMode,
                        hidePlayerTabBar = state.hidePlayerTabBar,
                        playerControlsStyle = state.playerControlsStyle,
                        activePlayerTab = activePlayerTab,
                        isCurrentNcmTrack = currentNcmId != null,
                        isCurrentLocalFavorited = isCurrentLocalFav,
                        favoriteMenuLabel = favMenuLabel,
                        placedActions = placedPlayerActions,
                        onDismiss = { showMoreSheet = false },
                        onOpenTags = {
                            tagsTrackId = currentTrack?.id
                            showTagsSheet = true
                        },
                        onOpenOnlineLyrics = { showOnlineLyricsSheet = true },
                        onImportLyrics = { openLyricsLauncher.launch(arrayOf("*/*")) },
                        onApplyEmbedded = { viewModel.applyEmbeddedLyricsFromCurrent() },
                        onTogglePureMode = { pureMode = !pureMode },
                        onToggleIncognitoMode = { viewModel.setIncognitoMode(!state.incognitoMode) },
                        onTogglePlayerTab = { activePlayerTab = if (activePlayerTab == 0) 1 else 0 },
                        onToggleHideTabBar = { viewModel.setHidePlayerTabBar(!state.hidePlayerTabBar) },
                        onToggleControlsStyle = {
                            val next = if (state.playerControlsStyle == PlayerControlsStyle.MACOS_IMMERSIVE) {
                                PlayerControlsStyle.FLUENT
                            } else PlayerControlsStyle.MACOS_IMMERSIVE
                            viewModel.setPlayerControlsStyle(next)
                        },
                        onToggleLyricsIntegrated = {
                            viewModel.setLyricsIntegratedEnabled(!state.lyricsIntegratedEnabled)
                        },
                        lyricsIntegratedEnabled = state.lyricsIntegratedEnabled,
                        onOpenLyricTuning = { showLyricTuningSheet = true },
                        onOpenViperDsp = { showViperSheet = true },
                        viperEnabled = state.viperConfig.masterEnabled,
                        onToggleLocalFavorite = { viewModel.toggleCurrentNcmLocalFavorite() },
                        onOpenCustomizeButtons = { showCustomizeButtonsSheet = true },
                        onSetSpeed = { viewModel.setPlaybackSpeed(it) },
                        sleepTimerLabel = when {
                            state.sleepTimerRemainingMs > 0L -> formatTime(state.sleepTimerRemainingMs)
                            state.sleepTimerStopAfterCurrent -> "本首播完"
                            else -> ""
                        },
                        isFmMode = state.ncmFmModeActive,
                        hasArtist = currentTrack != null && currentTrack.displayArtist.isNotBlank() && currentTrack.displayArtist != "未知艺术家",
                        hasAlbum = currentTrack != null && currentTrack.metadata.album.isNotBlank(),
                        onOpenComments = { currentNcmSong?.let { viewModel.openSongComments(it) } },
                        onOpenWiki = { currentNcmSong?.let { viewModel.openSongWiki(it) } },
                        onRequestDownload = { currentNcmSong?.let { downloadTargetSong = it } },
                        onOpenSleepTimer = { showSleepTimerSheet = true },
                        onOpenArtist = {
                            currentTrack?.let { tr ->
                                viewModel.openArtistFromTrack(tr) {
                                    selectedTab = 1
                                }
                            }
                        },
                        onOpenAlbum = {
                            currentTrack?.let { tr ->
                                viewModel.openAlbumFromTrack(tr) {
                                    selectedTab = 1
                                }
                            }
                        },
                        onTrashFm = { viewModel.trashCurrentFmSong() },
                    )

                    FluentCustomizeButtonsSheet(
                        visible = showCustomizeButtonsSheet,
                        topRightActions = state.topRightActions,
                        titleRightActions = state.titleRightActions,
                        bottomActions = state.bottomActions,
                        onDismiss = { showCustomizeButtonsSheet = false },
                        onToggleTopRight = { viewModel.toggleTopRightAction(it) },
                        onMoveTopRight = { action, delta -> viewModel.moveTopRightAction(action, delta) },
                        onToggleTitleRight = { viewModel.toggleTitleRightAction(it) },
                        onMoveTitleRight = { action, delta -> viewModel.moveTitleRightAction(action, delta) },
                        onToggleBottom = { viewModel.toggleBottomAction(it) },
                        onMoveBottom = { action, delta -> viewModel.moveBottomAction(action, delta) },
                        onResetDefaults = { viewModel.resetCustomActions() },
                    )

                    FluentNcmLoginSheet(
                        visible = showNcmLoginSheet,
                        forVipSlot = ncmLoginForVipSlot,
                        qrUrl = state.ncmQrUrl,
                        qrStatusText = state.ncmQrStatusText,
                        isCheckingCookie = state.ncmIsCheckingLogin,
                        phoneAuthBusy = state.ncmPhoneAuthBusy,
                        phoneAuthError = state.ncmPhoneAuthError,
                        smsCooldownSec = state.ncmSmsCooldownSec,
                        onClearPhoneError = { viewModel.clearNcmPhoneAuthError() },
                        onSendSmsCode = { phone, ct -> viewModel.sendNcmSmsCode(phone, ct) },
                        onLoginWithSms = { phone, ct, code ->
                            viewModel.loginNcmWithSms(phone, ct, code, forVipSlot = ncmLoginForVipSlot) {
                                showNcmLoginSheet = false
                            }
                        },
                        onLoginWithPassword = { phone, ct, pwd ->
                            viewModel.loginNcmWithPassword(phone, ct, pwd, forVipSlot = ncmLoginForVipSlot) {
                                showNcmLoginSheet = false
                            }
                        },
                        onDismiss = {
                            showNcmLoginSheet = false
                            viewModel.stopNcmQrLogin()
                            viewModel.clearNcmPhoneAuthError()
                        },
                        onStartQr = { viewModel.startNcmQrLogin(forVipSlot = ncmLoginForVipSlot) },
                        onCopyQrUrl = { url -> viewModel.copyText(context, "网易云扫码链接", url) },
                        onLoginWithCookie = { cookie ->
                            viewModel.loginNcmWithCookie(cookie, forVipSlot = ncmLoginForVipSlot) {
                                showNcmLoginSheet = false
                            }
                        },
                    )

                    FluentAboutDialog(
                        visible = showAboutDialog,
                        onDismiss = { showAboutDialog = false },
                    )

                    FluentUpdateDialog(
                        state = state.appUpdate,
                        onDismiss = { viewModel.dismissUpdateDialog() },
                        onDownload = { viewModel.downloadLatestUpdate() },
                        onCancelDownload = { viewModel.cancelUpdateDownload() },
                        onInstall = { viewModel.installDownloadedUpdate(context) },
                        onSkipVersion = { tag -> viewModel.skipUpdateVersion(tag) },
                        onOpenInBrowser = { url -> ApkUpdateInstaller.openExternalUrl(context, url) },
                    )

                    FluentSignatureMismatchDialog(
                        visible = state.appUpdate.showSignatureMismatchDialog,
                        onDismiss = { viewModel.dismissSignatureMismatchDialog() },
                        onExportBackup = {
                            exportBackupLauncher.launch("FluentLyric-backup.zip")
                        },
                        onShareBackup = {
                            viewModel.shareMigrationBackup(context)
                        },
                    )

                    FluentFirstLaunchMigrationDialog(
                        visible = state.showFirstLaunchMigrationPrompt && !state.appUpdate.showUpdateDialog && !state.appUpdate.showSignatureMismatchDialog,
                        onImportBackup = {
                            importBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                        },
                        onSkip = { viewModel.dismissFirstLaunchMigrationPrompt() },
                    )

                    FluentLyricTuningSheet(
                        visible = showLyricTuningSheet,
                        state = state,
                        viewModel = viewModel,
                        onDismiss = { showLyricTuningSheet = false },
                    )

                    FluentViperDspSheet(
                        visible = showViperSheet,
                        state = state,
                        viewModel = viewModel,
                        onDismiss = { showViperSheet = false },
                    )

                    FluentAudioQualitySheet(
                        visible = showQualitySheet,
                        state = state,
                        onSelectQuality = { q -> viewModel.setNcmAudioQuality(q) },
                        onOpenViper = { showViperSheet = true },
                        onDismiss = { showQualitySheet = false },
                    )

                    FluentSongCommentsSheet(
                        song = state.commentsTargetSong,
                        page = state.commentsPage,
                        loading = state.commentsLoading,
                        error = state.commentsError,
                        onLoadMore = { state.commentsTargetSong?.let { viewModel.openSongComments(it, append = true) } },
                        onRetry = { state.commentsTargetSong?.let { viewModel.openSongComments(it, append = false) } },
                        onOpenUser = { uid ->
                            viewModel.closeSongComments()
                            viewModel.openNcmUser(uid)
                        },
                        onDismiss = { viewModel.closeSongComments() },
                    )

                    FluentSongWikiSheet(
                        song = state.wikiTargetSong,
                        wiki = state.songWiki,
                        loading = state.wikiLoading,
                        error = state.wikiError,
                        onOpenArtist = { aid ->
                            isPlayerExpanded = false
                            selectedTab = 1
                            viewModel.openNcmArtist(aid)
                        },
                        onOpenAlbum = { albId ->
                            isPlayerExpanded = false
                            selectedTab = 1
                            viewModel.openNcmAlbum(albId)
                        },
                        onDismiss = { viewModel.closeSongWiki() },
                    )

                    FluentListeningStatsSheet(
                        visible = showListeningStatsSheet,
                        localStats = state.listeningStats,
                        ncmWeek = state.ncmWeekRecord,
                        ncmAll = state.ncmAllRecord,
                        loadingNcm = state.statsLoadingNcm,
                        hasNcmAccount = state.ncmAccount != null,
                        onPlayNcmSong = { song ->
                            viewModel.playNcmSong(song, autoPlay = true)
                            showListeningStatsSheet = false
                            isPlayerExpanded = true
                        },
                        onClearLocal = { viewModel.clearLocalListeningStats() },
                        onDismiss = { showListeningStatsSheet = false },
                    )

                    FluentSleepTimerSheet(
                        visible = showSleepTimerSheet,
                        remainingMs = state.sleepTimerRemainingMs,
                        stopAfterCurrent = state.sleepTimerStopAfterCurrent,
                        onStartMinutes = { min -> viewModel.startSleepTimer(min) },
                        onToggleStopAfterCurrent = { viewModel.setSleepTimerStopAfterCurrent(it) },
                        onCancelTimer = { viewModel.cancelSleepTimer() },
                        onDismiss = { showSleepTimerSheet = false },
                    )

                    FluentDownloadQualityDialog(
                        song = downloadTargetSong,
                        defaultQuality = state.ncmAudioQuality,
                        onSelectQuality = { song, q -> viewModel.downloadNcmSong(song, q) },
                        onDismiss = { downloadTargetSong = null },
                    )

                    FluentDownloadManageSheet(
                        visible = showDownloadManageSheet,
                        activeDownloads = state.activeDownloads,
                        completedSongs = state.downloadedSongs,
                        onCancelTask = { viewModel.cancelSongDownload(it) },
                        onPlayCompleted = { rec ->
                            viewModel.playDownloadedRecord(rec)
                            showDownloadManageSheet = false
                            isPlayerExpanded = true
                        },
                        onDeleteCompleted = { viewModel.deleteDownloadedSong(it) },
                        onClearAll = { viewModel.clearAllDownloads() },
                        onDismiss = { showDownloadManageSheet = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun MainTabContent(
    selectedTab: Int,
    ncmSubTab: Int,
    onChangeNcmSubTab: (Int) -> Unit,
    settingsCategory: SettingsCategory?,
    onSelectSettingsCategory: (SettingsCategory?) -> Unit,
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    bottomInsetPadding: PaddingValues,
    onImportAudio: () -> Unit,
    onSelectTrack: (String) -> Unit,
    onOpenTrackTags: (String) -> Unit,
    onOpenCustomizeButtons: () -> Unit,
    onOpenNcmLogin: () -> Unit,
    onOpenVipLogin: () -> Unit,
    onExpandPlayer: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenStats: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},
    onRequestDownload: (NcmSong) -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onScanLocalLibrary: () -> Unit = {},
    onImportScriptSource: () -> Unit = {},
    onPickHeroImage: () -> Unit = {},
    heroBannerBitmap: android.graphics.Bitmap? = null,
    libraryViewMode: Int = 0,
    onOpenDrawer: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val curvePreset = LocalMotionCurvePreset.current
    AnimatedContent(
        targetState = selectedTab,
        transitionSpec = { fluentTabSlideTransition(forward = targetState > initialState, preset = curvePreset) },
        modifier = modifier,
        label = "mainTabContent",
    ) { tab ->
        when (tab) {
            0 -> LibraryScreen(
                tracks = state.localLibrary,
                currentTrackId = state.queue.currentTrack?.id,
                incognitoMode = state.incognitoMode,
                acrylicEnabled = state.acrylicEnabled,
                doubleColumn = state.songListDoubleColumn,
                cardRevealOrigin = state.cardRevealOrigin,
                bottomInsetPadding = bottomInsetPadding,
                onToggleDoubleColumn = { viewModel.setSongListDoubleColumn(!state.songListDoubleColumn) },
                onImportAudio = onImportAudio,
                onScanLocalLibrary = onScanLocalLibrary,
                onLoadDemo = { viewModel.loadDemoTrack(autoPlay = false) },
                onSelectTrack = onSelectTrack,
                onOpenTrackTags = onOpenTrackTags,
                onRemoveTrack = { id -> viewModel.removeLocalTrack(id) },
                onPlayNext = { track -> viewModel.playLocalTrackNext(track) },
                heroTitleBarEnabled = state.heroTitleBarEnabled,
                heroBannerMode = state.heroBannerMode,
                heroBannerBitmap = heroBannerBitmap,
                heroDefaultCollapsed = state.heroDefaultCollapsed,
                externalViewMode = libraryViewMode,
                onOpenDrawer = onOpenDrawer,
            )
            1 -> NeteaseScreen(
                state = state,
                viewModel = viewModel,
                subTab = ncmSubTab,
                onChangeSubTab = onChangeNcmSubTab,
                bottomInsetPadding = bottomInsetPadding,
                onOpenLogin = onOpenNcmLogin,
                onSongStarted = onExpandPlayer,
                onOpenStats = onOpenStats,
                onOpenDownloads = onOpenDownloads,
                onRequestDownload = onRequestDownload,
                heroBannerBitmap = heroBannerBitmap,
                onOpenDrawer = onOpenDrawer,
            )
            else -> SettingsScreen(
                state = state,
                viewModel = viewModel,
                selectedCategory = settingsCategory,
                onSelectCategory = onSelectSettingsCategory,
                bottomInsetPadding = bottomInsetPadding,
                onOpenCustomizeButtons = onOpenCustomizeButtons,
                onOpenNcmLogin = onOpenNcmLogin,
                onOpenVipLogin = onOpenVipLogin,
                onOpenAbout = onOpenAbout,
                onOpenDownloads = onOpenDownloads,
                onOpenSleepTimer = onOpenSleepTimer,
                onOpenListeningStats = onOpenStats,
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
                onImportScriptSource = onImportScriptSource,
                onPickHeroImage = onPickHeroImage,
                heroBannerBitmap = heroBannerBitmap,
                onOpenDrawer = onOpenDrawer,
            )
        }
    }
}

/**
 * Windows 11 Media Player desktop-style docked bottom transport bar for tablets.
 */
@Composable
private fun FluentDesktopTransportBar(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    hazeState: HazeState?,
    blurTarget: BlurTarget? = null,
    hideArtwork: Boolean = false,
    onContainerBoundsChanged: ((Rect, Float) -> Unit)? = null,
    onArtworkBoundsChanged: ((Rect) -> Unit)? = null,
    onTitleBoundsChanged: ((Rect) -> Unit)? = null,
    onExpand: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenOnlineLyrics: () -> Unit,
    onOpenTags: () -> Unit,
) {
    val colors = FluentTheme.colors
    val track = state.queue.currentTrack ?: return
    val duration = state.durationMs.coerceAtLeast(1L)

    FluentAcrylicSurface(
        acrylicEnabled = state.acrylicEnabled,
        hazeState = hazeState,
        blurTarget = blurTarget,
        blurRadius = 26.dp,
        showTopHighlight = true,
        showBottomDivider = false,
        ambientColor = state.artworkSeedColor ?: colors.accent,
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                if (!hideArtwork) onContainerBoundsChanged?.invoke(coords.boundsInRoot(), 0f)
            },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            FluentDivider(color = colors.divider)
            Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .height(78.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Left: Artwork + metadata (tap to open full-screen split view, swipe horizontally to skip tracks)
            var desktopSwipeAccum by remember(track.id) { mutableFloatStateOf(0f) }
            Row(
                modifier = Modifier
                    .weight(0.30f)
                    .clip(RoundedCornerShape(6.dp))
                    .pointerInput(track.id) {
                        detectHorizontalDragGestures(
                            onDragStart = { desktopSwipeAccum = 0f },
                            onHorizontalDrag = { _, dragAmount -> desktopSwipeAccum += dragAmount },
                            onDragEnd = {
                                when {
                                    desktopSwipeAccum < -64f -> viewModel.skipNext()
                                    desktopSwipeAccum > 64f -> viewModel.skipPrevious()
                                }
                                desktopSwipeAccum = 0f
                            },
                            onDragCancel = { desktopSwipeAccum = 0f },
                        )
                    }
                    .clickable(onClick = onExpand)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .onGloballyPositioned { coords ->
                            onArtworkBoundsChanged?.invoke(coords.boundsInRoot())
                        }
                        .graphicsLayer { alpha = if (hideArtwork) 0f else 1f }
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.accentContainer)
                        .border(1.dp, colors.controlStroke, RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = state.artworkBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        FluentIcon(
                            imageVector = FluentIcons.MusicNote,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .onGloballyPositioned { coords ->
                            if (!hideArtwork) onTitleBoundsChanged?.invoke(coords.boundsInRoot())
                        }
                        .graphicsLayer { alpha = if (hideArtwork) 0f else 1f },
                ) {
                    FluentText(
                        text = track.displayTitle,
                        style = FluentTheme.typography.subtitle,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    FluentText(
                        text = "${track.displayArtist} · ${state.lyricSourceLabel}",
                        style = FluentTheme.typography.caption,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Center: Controls + concentric slider with inline timestamps
            Column(
                modifier = Modifier.weight(0.42f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val repeatIcon = when (state.queue.repeatMode) {
                        RepeatMode.ONE -> FluentIcons.RepeatOne
                        RepeatMode.SHUFFLE -> FluentIcons.Shuffle
                        else -> FluentIcons.RepeatAll
                    }
                    val repeatActive = state.queue.repeatMode != RepeatMode.LIST
                    FluentSubtleIconButton(
                        onClick = { viewModel.cycleRepeatMode() },
                        imageVector = repeatIcon,
                        contentDescription = "播放模式",
                        tint = if (repeatActive) colors.accent else colors.textSecondary,
                        size = 32.dp,
                        iconSize = 17.dp,
                    )
                    FluentSubtleIconButton(
                        onClick = { viewModel.skipPrevious() },
                        imageVector = FluentIcons.SkipPrevious,
                        contentDescription = "上一首",
                        tint = colors.textPrimary,
                        size = 34.dp,
                        iconSize = 19.dp,
                    )
                    FluentAccentButton(
                        onClick = { viewModel.togglePlayPause() },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(38.dp),
                    ) {
                        AnimatedPlayPauseIcon(
                            isPlaying = state.isPlaying,
                            contentDescription = if (state.isPlaying) "暂停" else "播放",
                            tint = colors.onAccent,
                            iconSize = 18.dp,
                        )
                    }
                    FluentSubtleIconButton(
                        onClick = { viewModel.skipNext() },
                        imageVector = FluentIcons.SkipNext,
                        contentDescription = "下一首",
                        tint = colors.textPrimary,
                        size = 34.dp,
                        iconSize = 19.dp,
                    )
                    FluentStandardButton(
                        onClick = {
                            val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
                            val idx = speeds.indexOfFirst { kotlin.math.abs(it - state.playbackSpeed) < 0.05f }
                            viewModel.setPlaybackSpeed(speeds[(idx + 1) % speeds.size])
                        },
                        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 3.dp),
                    ) {
                        FluentText(
                            text = "${state.playbackSpeed}x",
                            style = FluentTheme.typography.badge,
                            color = colors.textPrimary,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FluentText(
                        text = formatTime(state.positionMs),
                        style = FluentTheme.typography.badge,
                        color = colors.textSecondary,
                    )
                    FluentSlider(
                        value = state.positionMs.toFloat().coerceIn(0f, duration.toFloat()),
                        onValueChange = { viewModel.previewSeek(it.toLong()) },
                        onValueChangeFinished = { viewModel.seekTo(it.toLong()) },
                        valueRange = 0f..duration.toFloat(),
                        animateRewind = true,
                        trackKey = track.id,
                        modifier = Modifier
                            .weight(1f)
                            .height(24.dp),
                    )
                    FluentText(
                        text = formatTime(state.durationMs),
                        style = FluentTheme.typography.badge,
                        color = colors.textSecondary,
                    )
                }
            }

            // Right: Utility actions
            Row(
                modifier = Modifier.weight(0.28f),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FluentSubtleIconButton(
                    onClick = onOpenQueue,
                    imageVector = FluentIcons.Queue,
                    contentDescription = "播放队列",
                    tint = colors.textSecondary,
                    size = 36.dp,
                    iconSize = 18.dp,
                )
                FluentSubtleIconButton(
                    onClick = onOpenOnlineLyrics,
                    imageVector = FluentIcons.Search,
                    contentDescription = "在线歌词",
                    tint = colors.textSecondary,
                    size = 36.dp,
                    iconSize = 17.dp,
                )
                FluentSubtleIconButton(
                    onClick = onOpenTags,
                    imageVector = FluentIcons.Info,
                    contentDescription = "音频标签",
                    tint = colors.textSecondary,
                    size = 36.dp,
                    iconSize = 17.dp,
                )
                FluentSubtleIconButton(
                    onClick = onExpand,
                    imageVector = FluentIcons.Lyrics,
                    contentDescription = "展开歌词播放页",
                    tint = colors.accent,
                    size = 36.dp,
                    iconSize = 18.dp,
                )
            }
        }
    }
    }
}

/**
 * Compact docked single-row transport bar for phone landscape height.
 */
@Composable
private fun FluentCompactLandscapeBar(
    state: PlayerUiState,
    hazeState: HazeState?,
    blurTarget: BlurTarget? = null,
    hideArtwork: Boolean = false,
    onContainerBoundsChanged: ((Rect, Float) -> Unit)? = null,
    onArtworkBoundsChanged: ((Rect) -> Unit)? = null,
    onTitleBoundsChanged: ((Rect) -> Unit)? = null,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onOpenQueue: () -> Unit,
) {
    val colors = FluentTheme.colors
    val track = state.queue.currentTrack ?: return
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    var swipeAccum by remember { mutableFloatStateOf(0f) }

    FluentAcrylicSurface(
        acrylicEnabled = state.acrylicEnabled,
        hazeState = hazeState,
        blurTarget = blurTarget,
        blurRadius = 24.dp,
        showTopHighlight = true,
        ambientColor = state.artworkSeedColor ?: colors.accent,
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                if (!hideArtwork) onContainerBoundsChanged?.invoke(coords.boundsInRoot(), 0f)
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(track.id) {
                    detectHorizontalDragGestures(
                        onDragStart = { swipeAccum = 0f },
                        onHorizontalDrag = { _, dragAmount -> swipeAccum += dragAmount },
                        onDragEnd = {
                            when {
                                swipeAccum < -70f -> onSkipNext()
                                swipeAccum > 70f -> onSkipPrevious()
                            }
                            swipeAccum = 0f
                        },
                        onDragCancel = { swipeAccum = 0f },
                    )
                },
        ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(colors.textPrimary.copy(alpha = 0.08f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(2.5.dp)
                    .background(colors.accent),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                .height(54.dp)
                .clickable(onClick = onExpand)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .onGloballyPositioned { coords ->
                        onArtworkBoundsChanged?.invoke(coords.boundsInRoot())
                    }
                    .graphicsLayer { alpha = if (hideArtwork) 0f else 1f }
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.accentContainer)
                    .border(1.dp, colors.controlStroke, RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = state.artworkBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    FluentIcon(
                        imageVector = FluentIcons.MusicNote,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .onGloballyPositioned { coords ->
                        if (!hideArtwork) onTitleBoundsChanged?.invoke(coords.boundsInRoot())
                    }
                    .graphicsLayer { alpha = if (hideArtwork) 0f else 1f },
            ) {
                FluentText(
                    text = track.displayTitle,
                    style = FluentTheme.typography.bodyStrong,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FluentText(
                    text = "${track.displayArtist} · ${formatTime(state.positionMs)} / ${formatTime(state.durationMs)}",
                    style = FluentTheme.typography.badge,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FluentSubtleIconButton(
                onClick = onSkipPrevious,
                imageVector = FluentIcons.SkipPrevious,
                contentDescription = "上一首",
                tint = colors.textPrimary,
                size = 34.dp,
                iconSize = 18.dp,
            )
            val playBtnInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(FluentTheme.shapes.controlRadius))
                    .background(colors.accent, RoundedCornerShape(FluentTheme.shapes.controlRadius))
                    .clickable(
                        interactionSource = playBtnInteraction,
                        indication = LocalIndication.current,
                        onClick = onTogglePlayPause,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedPlayPauseIcon(
                    isPlaying = state.isPlaying,
                    contentDescription = if (state.isPlaying) "暂停" else "播放",
                    tint = colors.onAccent,
                    iconSize = 17.dp,
                )
            }
            FluentSubtleIconButton(
                onClick = onSkipNext,
                imageVector = FluentIcons.SkipNext,
                contentDescription = "下一首",
                tint = colors.textPrimary,
                size = 34.dp,
                iconSize = 18.dp,
            )
            FluentSubtleIconButton(
                onClick = onOpenQueue,
                imageVector = FluentIcons.Queue,
                contentDescription = "播放队列",
                tint = colors.textSecondary,
                size = 34.dp,
                iconSize = 17.dp,
            )
            FluentSubtleIconButton(
                onClick = onExpand,
                imageVector = FluentIcons.Lyrics,
                contentDescription = "展开双栏播放页",
                tint = colors.accent,
                size = 34.dp,
                iconSize = 17.dp,
            )
        }
        }
    }
}

/**
 * Floating native Acrylic Mini Player capsule for phone portrait with:
 * - Single directional-locked gesture recognizer (horizontal swipe skips tracks, upward drag expands player).
 * - Seamless shared-element cover handoff (hides thumbnail while flying cover is active).
 */
@Composable
private fun FluentMiniPlayerBar(
    state: PlayerUiState,
    hazeState: HazeState?,
    blurTarget: BlurTarget? = null,
    hideArtwork: Boolean = false,
    containerAlpha: Float = 1f,
    isShellActive: Boolean = false,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onOpenQueue: () -> Unit,
    onContainerBoundsChanged: ((Rect, Float) -> Unit)? = null,
    onArtworkBoundsChanged: ((Rect) -> Unit)? = null,
    onTitleBoundsChanged: ((Rect) -> Unit)? = null,
    onVerticalSwipeDrag: ((Float) -> Unit)? = null,
    onVerticalSwipeRelease: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val motionProfile = LocalMotionCurvePreset.current.profile()
    val track = state.queue.currentTrack ?: return
    val cornerDp = FluentTheme.shapes.cardRadius
    val shape = RoundedCornerShape(cornerDp)
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val horizontalOffsetX = remember(track.id) { Animatable(0f) }
    val swipeSkipThresholdPx = with(density) { 64.dp.toPx() }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = motionProfile.bounceSpring(visibilityThreshold = 0.002f),
        label = "miniPlayerPressScale",
    )

    FluentAcrylicSurface(
        acrylicEnabled = state.acrylicEnabled,
        hazeState = hazeState,
        blurTarget = blurTarget,
        blurRadius = 28.dp,
        shape = shape,
        borderColor = colors.cardStroke,
        borderWidth = 1.dp,
        ambientColor = state.artworkSeedColor ?: colors.accent,
        showTopHighlight = true,
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                if (!isShellActive && !isPressed && containerAlpha > 0.99f) {
                    onContainerBoundsChanged?.invoke(coords.boundsInRoot(), cornerDp.value)
                }
            }
            .graphicsLayer {
                alpha = containerAlpha.coerceIn(0f, 1f)
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .pointerInput(track.id, onVerticalSwipeDrag != null && onVerticalSwipeRelease != null) {
                val tracker = VelocityTracker()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    tracker.resetTracking()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var lockedMode = 0 // 0 = undecided, 1 = horizontal, 2 = vertical up
                    var totalH = 0f
                    val dragChange = awaitTouchSlopOrCancellation(down.id) { change, over ->
                        if (abs(over.x) > abs(over.y)) {
                            lockedMode = 1
                            change.consume()
                            totalH = over.x
                            scope.launch { horizontalOffsetX.snapTo((over.x * 0.45f).coerceIn(-68f, 68f)) }
                        } else if (over.y < 0f && onVerticalSwipeDrag != null && onVerticalSwipeRelease != null) {
                            lockedMode = 2
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            onVerticalSwipeDrag(over.y)
                        }
                    }
                    if (dragChange != null && lockedMode != 0) {
                        val completed = drag(dragChange.id) { change ->
                            val delta = change.positionChange()
                            if (lockedMode == 1) {
                                change.consume()
                                totalH += delta.x
                                scope.launch { horizontalOffsetX.snapTo((totalH * 0.45f).coerceIn(-68f, 68f)) }
                            } else if (lockedMode == 2) {
                                change.consume()
                                tracker.addPosition(change.uptimeMillis, change.position)
                                onVerticalSwipeDrag?.invoke(delta.y)
                            }
                        }
                        if (lockedMode == 1) {
                            if (completed) {
                                when {
                                    totalH < -swipeSkipThresholdPx -> onSkipNext()
                                    totalH > swipeSkipThresholdPx -> onSkipPrevious()
                                }
                            }
                            scope.launch {
                                horizontalOffsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = motionProfile.bounceSpring(visibilityThreshold = 0.5f),
                                )
                            }
                        } else if (lockedMode == 2) {
                            val vy = if (completed) tracker.calculateVelocity().y else 0f
                            onVerticalSwipeRelease?.invoke(vy)
                        }
                    }
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onExpand,
            ),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = horizontalOffsetX.value },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(colors.textPrimary.copy(alpha = 0.08f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.5.dp)
                        .background(colors.accent),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .onGloballyPositioned { coords ->
                            if (!isShellActive && !hideArtwork && !isPressed && containerAlpha > 0.99f) {
                                onArtworkBoundsChanged?.invoke(coords.boundsInRoot())
                            }
                        }
                        .graphicsLayer { alpha = if (hideArtwork) 0f else 1f }
                        .clip(RoundedCornerShape(FluentTheme.shapes.controlRadius))
                        .background(colors.accentContainer)
                        .border(1.dp, colors.controlStroke, RoundedCornerShape(FluentTheme.shapes.controlRadius)),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = state.artworkBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        FluentIcon(
                            imageVector = FluentIcons.MusicNote,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .onGloballyPositioned { coords ->
                            if (!isShellActive && !hideArtwork && !isPressed && containerAlpha > 0.99f) {
                                onTitleBoundsChanged?.invoke(coords.boundsInRoot())
                            }
                        }
                        .graphicsLayer { alpha = if (hideArtwork) 0f else 1f },
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    FluentText(
                        text = track.displayTitle,
                        style = FluentTheme.typography.bodyStrong,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    FluentText(
                        text = "${track.displayArtist} · ${state.lyricSourceLabel}",
                        style = FluentTheme.typography.caption,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FluentSubtleIconButton(
                    onClick = onOpenQueue,
                    imageVector = FluentIcons.Queue,
                    contentDescription = "播放队列",
                    tint = colors.textSecondary,
                    size = 34.dp,
                    iconSize = 17.dp,
                )
                Spacer(Modifier.width(2.dp))
                val miniPlayInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(FluentTheme.shapes.controlRadius))
                        .background(colors.accent, RoundedCornerShape(FluentTheme.shapes.controlRadius))
                        .clickable(
                            interactionSource = miniPlayInteraction,
                            indication = LocalIndication.current,
                            onClick = onTogglePlayPause,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedPlayPauseIcon(
                        isPlaying = state.isPlaying,
                        contentDescription = if (state.isPlaying) "暂停" else "播放",
                        tint = colors.onAccent,
                        iconSize = 17.dp,
                    )
                }
            }
        }
        }
    }
}

private sealed interface ActiveEntityDetail {
    data class Artist(val data: io.github.zennmn.fluentplayer.core.ncm.NcmArtistDetail) : ActiveEntityDetail
    data class Album(val data: io.github.zennmn.fluentplayer.core.ncm.NcmAlbumDetail) : ActiveEntityDetail
    data class User(val data: io.github.zennmn.fluentplayer.core.ncm.NcmUserDetail) : ActiveEntityDetail
}
