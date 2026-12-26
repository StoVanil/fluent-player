package io.github.zennmn.fluentplayer.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.rememberHazeState
import eightbitlab.com.blurview.BlurTarget
import io.github.zennmn.fluentplayer.PlayerUiState
import io.github.zennmn.fluentplayer.PlayerViewModel
import io.github.zennmn.fluentplayer.core.PlayerActionButton
import io.github.zennmn.fluentplayer.core.PlayerCustomActions
import io.github.zennmn.fluentplayer.core.RepeatMode
import io.github.zennmn.fluentplayer.formatTime
import io.github.zennmn.fluentplayer.ui.components.AnimatedPlayPauseIcon
import io.github.zennmn.fluentplayer.ui.components.BlurPipeline
import io.github.zennmn.fluentplayer.ui.components.CoverArtworkBloom
import io.github.zennmn.fluentplayer.ui.components.CoverSwipeCarousel
import io.github.zennmn.fluentplayer.ui.components.FadingMarqueeText
import io.github.zennmn.fluentplayer.ui.components.FluentAccentButton
import io.github.zennmn.fluentplayer.ui.components.FluentAcrylicSurface
import io.github.zennmn.fluentplayer.ui.components.FluentBlurSourceBox
import io.github.zennmn.fluentplayer.ui.components.FluentBadge
import io.github.zennmn.fluentplayer.ui.components.FluentDuration
import io.github.zennmn.fluentplayer.ui.components.FluentEasing
import io.github.zennmn.fluentplayer.ui.components.FluentIcon
import io.github.zennmn.fluentplayer.ui.components.FluentPivotTabs
import io.github.zennmn.fluentplayer.ui.components.FluentSlider
import io.github.zennmn.fluentplayer.ui.components.FluentStandardButton
import io.github.zennmn.fluentplayer.ui.components.FluentSubtleIconButton
import io.github.zennmn.fluentplayer.ui.components.FluentText
import io.github.zennmn.fluentplayer.ui.components.ImmersiveWhitePalette
import io.github.zennmn.fluentplayer.ui.components.LocalBlurPipeline
import io.github.zennmn.fluentplayer.ui.components.LocalMotionCurvePreset
import io.github.zennmn.fluentplayer.ui.components.LyricsSurface
import io.github.zennmn.fluentplayer.ui.components.MeiloXMotionConstants
import io.github.zennmn.fluentplayer.ui.components.MeiloXSheetRelease
import io.github.zennmn.fluentplayer.ui.components.MeiloXSkipIconButton
import io.github.zennmn.fluentplayer.ui.components.MiuixFlowBackground
import io.github.zennmn.fluentplayer.ui.components.MorphRect
import io.github.zennmn.fluentplayer.ui.components.PlayerBackdropRenderer
import io.github.zennmn.fluentplayer.ui.components.PlayerControlsStyle
import io.github.zennmn.fluentplayer.ui.components.PlayerLayoutStyle
import io.github.zennmn.fluentplayer.ui.components.computeImmersiveWhitePalette
import io.github.zennmn.fluentplayer.ui.components.fluentCrossfadeTransition
import io.github.zennmn.fluentplayer.ui.components.fluentPressSpringScale
import io.github.zennmn.fluentplayer.ui.components.fluentTabSlideTransition
import io.github.zennmn.fluentplayer.ui.components.lerpMorphRect
import io.github.zennmn.fluentplayer.ui.components.meiloXArtworkVisualFrame
import io.github.zennmn.fluentplayer.ui.components.meiloXClosingDragFrame
import io.github.zennmn.fluentplayer.ui.components.meiloXContainerSyncedRect
import io.github.zennmn.fluentplayer.ui.components.meiloXCoverBloomAlpha
import io.github.zennmn.fluentplayer.ui.components.meiloXCoverPlaybackSpec
import io.github.zennmn.fluentplayer.ui.components.meiloXLyricMorphSpring
import io.github.zennmn.fluentplayer.ui.components.meiloXLyricsAlpha
import io.github.zennmn.fluentplayer.ui.components.meiloXLyricsTranslationY
import io.github.zennmn.fluentplayer.ui.components.meiloXMiniContentAlpha
import io.github.zennmn.fluentplayer.ui.components.meiloXReleaseFrame
import io.github.zennmn.fluentplayer.ui.components.meiloXSharedInfoOffset
import io.github.zennmn.fluentplayer.ui.components.meiloXSheetFrame
import io.github.zennmn.fluentplayer.ui.components.meiloXSheetSpring
import io.github.zennmn.fluentplayer.ui.components.meiloXShellElevationDp
import io.github.zennmn.fluentplayer.ui.components.normalizeRootRectToLocal
import io.github.zennmn.fluentplayer.ui.components.profile
import io.github.zennmn.fluentplayer.ui.components.rememberAnimatedSliderFraction
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import io.github.zennmn.fluentplayer.ui.theme.LocalFluentWindowInfo
import io.github.zennmn.lyrickt.LyricTypography
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Full-screen slide-up Now Playing drawer with:
 * - Touch sink preventing clicks from leaking to underlying library/NetEase screens.
 * - Continuous Animatable offset + velocity-aware pull-down dismiss (no flicker/snap).
 * - Live Haze GPU backdrop blur behind controls & progressive lyrics edge masks.
 * - Apple Music–style luminance-adaptive white playback controls.
 * - Zero-jump 680ms fade-out / 320ms fade-in for pure mode chrome overlays.
 */
private val LocalOpenQualitySheet = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
fun NowPlayingDrawer(
    visible: Boolean,
    activeTab: Int,
    onChangeTab: (Int) -> Unit,
    viewModel: PlayerViewModel,
    state: PlayerUiState,
    pureMode: Boolean,
    onTogglePureMode: () -> Unit,
    onDismiss: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenOnlineLyrics: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenQuality: () -> Unit = onOpenTags,
    onImportLyrics: () -> Unit,
    onOpenMore: () -> Unit,
    onOpenViper: () -> Unit = {},
    onOpenComments: () -> Unit = {},
    onOpenWiki: () -> Unit = {},
    onRequestDownload: () -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},
    onOpenArtist: () -> Unit = {},
    onOpenAlbum: () -> Unit = {},
    miniArtworkRect: Rect? = null,
    miniTitleRect: Rect? = null,
    miniContainerRect: Rect? = null,
    miniContainerCornerDp: Float = 8f,
    miniSurfaceColor: Color = Color(0xFF1F242D),
    miniBorderColor: Color = Color.White.copy(alpha = 0.14f),
    miniArtworkBorderColor: Color = Color.White.copy(alpha = 0.16f),
    miniHazeState: HazeState? = null,
    miniBlurTarget: BlurTarget? = null,
    miniTitleColor: Color = Color.White,
    miniSubtitleColor: Color = Color.White.copy(alpha = 0.72f),
    externalDragOffsetPx: Float = 0f,
    isExternalDragging: Boolean = false,
    externalReleaseVelocityY: Float = 0f,
    externalReleaseNonce: Int = 0,
    onExpandProgressChanged: (Float) -> Unit = {},
) {
    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    val context = LocalContext.current
    val windowInfo = LocalFluentWindowInfo.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val playerHazeState = rememberHazeState()
    var playerBlurTarget by remember { mutableStateOf<BlurTarget?>(null) }
    val lyricTypography = remember(
        state.lyricFontSizeOffsetSp,
        state.lyricLineSpacingOffsetDp,
        state.lyricPronunciationAsPrimary,
    ) {
        LyricTypography(
            textSizeOffsetSp = state.lyricFontSizeOffsetSp,
            lineSpacingOffsetDp = state.lyricLineSpacingOffsetDp,
            pronunciationAsPrimary = state.lyricPronunciationAsPrimary,
        )
    }

    val isAppleImmersive = state.playerControlsStyle == PlayerControlsStyle.MACOS_IMMERSIVE
    val rawAccent = FluentTheme.colors.accent
    val targetPlayerAccent = if (rawAccent.luminance() < 0.36f) lerp(rawAccent, Color.White, 0.38f) else rawAccent
    val targetPlayerAccentLight = lerp(targetPlayerAccent, Color.White, 0.34f)
    val targetOnPlayerAccent = if (targetPlayerAccent.luminance() > 0.46f) Color(0xFF0E131A) else Color.White

    val targetSeed = state.artworkSeedColor ?: rawAccent
    val targetDarkBase = if (isAppleImmersive) lerp(Color(0xFF1A1F29), targetSeed, 0.48f) else lerp(Color(0xFF141820), targetSeed, 0.24f)
    val targetAccentGlow = lerp(targetSeed, targetPlayerAccent, 0.35f)
    val targetEffectiveBackdropLuminance = remember(targetSeed, isAppleImmersive) {
        val raw = targetSeed.luminance()
        if (isAppleImmersive) (raw * 0.85f + 0.12f).coerceIn(0.05f, 0.92f)
        else (raw * 0.45f + 0.08f).coerceIn(0.05f, 0.72f)
    }

    val colorAnimSpec = tween<Color>(durationMillis = 560, easing = FastOutSlowInEasing)
    val playerAccent by animateColorAsState(targetPlayerAccent, colorAnimSpec, label = "playerAccent")
    val playerAccentLight by animateColorAsState(targetPlayerAccentLight, colorAnimSpec, label = "playerAccentLight")
    val onPlayerAccent by animateColorAsState(targetOnPlayerAccent, colorAnimSpec, label = "onPlayerAccent")
    val seed by animateColorAsState(targetSeed, colorAnimSpec, label = "playerSeed")
    val darkBase by animateColorAsState(targetDarkBase, colorAnimSpec, label = "playerDarkBase")
    val accentGlow by animateColorAsState(targetAccentGlow, colorAnimSpec, label = "playerAccentGlow")
    val effectiveBackdropLuminance by animateFloatAsState(
        targetValue = targetEffectiveBackdropLuminance,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "playerBackdropLum",
    )
    val whitePalette = remember(effectiveBackdropLuminance) {
        computeImmersiveWhitePalette(effectiveBackdropLuminance)
    }

    // Pure mode state machine: HIDDEN -> VISIBLE_FULL (3s hold) / PEEK_SCROLL (scroll-only brief peek)
    val curvePreset = LocalMotionCurvePreset.current
    val motionProfile = curvePreset.profile()
    var pureChromeMode by remember { mutableStateOf(PureChromeMode.VISIBLE_FULL) }
    var pureTouchNonce by remember { mutableIntStateOf(0) }
    var pureShownAtMs by remember { mutableStateOf(0L) }
    var lyricsScrollingInPure by remember { mutableStateOf(false) }

    LaunchedEffect(pureMode, visible) {
        if (pureMode && visible) {
            pureChromeMode = PureChromeMode.VISIBLE_FULL
            pureShownAtMs = android.os.SystemClock.uptimeMillis()
            pureTouchNonce++
        } else {
            pureChromeMode = PureChromeMode.VISIBLE_FULL
            lyricsScrollingInPure = false
        }
    }
    LaunchedEffect(pureMode, pureChromeMode, pureTouchNonce, lyricsScrollingInPure, visible) {
        if (!pureMode || !visible) return@LaunchedEffect
        when (pureChromeMode) {
            PureChromeMode.VISIBLE_FULL -> {
                delay(3_000L)
                pureChromeMode = PureChromeMode.HIDDEN
            }
            PureChromeMode.PEEK_SCROLL -> {
                if (!lyricsScrollingInPure) {
                    delay(750L)
                    pureChromeMode = PureChromeMode.HIDDEN
                }
            }
            PureChromeMode.HIDDEN -> Unit
        }
    }
    val bumpPureTimer: () -> Unit = {
        if (pureMode) {
            pureChromeMode = PureChromeMode.VISIBLE_FULL
            pureShownAtMs = android.os.SystemClock.uptimeMillis()
            pureTouchNonce++
        }
    }
    val onSingleTapInPure: () -> Unit = {
        if (pureMode) {
            val elapsed = android.os.SystemClock.uptimeMillis() - pureShownAtMs
            if (pureChromeMode == PureChromeMode.VISIBLE_FULL && elapsed > 320L) {
                pureChromeMode = PureChromeMode.HIDDEN
            } else {
                bumpPureTimer()
            }
        }
    }
    val onUserScrollInPure: (Boolean) -> Unit = { isScrolling ->
        lyricsScrollingInPure = isScrolling
        if (pureMode) {
            if (isScrolling) {
                if (pureChromeMode == PureChromeMode.HIDDEN) {
                    pureChromeMode = PureChromeMode.PEEK_SCROLL
                } else if (pureChromeMode == PureChromeMode.VISIBLE_FULL) {
                    pureTouchNonce++
                }
            }
        }
    }
    val controlsVisibleInPure = pureChromeMode != PureChromeMode.HIDDEN

    val topRightActions = remember(state.topRightActions) {
        PlayerCustomActions.normalizeTopRightActions(state.topRightActions)
    }
    val titleRightActions = remember(state.titleRightActions) {
        PlayerCustomActions.normalizeTitleRightActions(state.titleRightActions)
    }
    val bottomActions = remember(state.bottomActions) {
        PlayerCustomActions.normalizeBottomActions(state.bottomActions)
    }

    val dispatchAction: (PlayerActionButton) -> Unit = { action ->
        bumpPureTimer()
        when (action) {
            PlayerActionButton.QUEUE -> onOpenQueue()
            PlayerActionButton.ONLINE_LYRICS -> onOpenOnlineLyrics()
            PlayerActionButton.AUDIO_TAGS -> onOpenTags()
            PlayerActionButton.IMPORT_LYRICS -> onImportLyrics()
            PlayerActionButton.PURE_MODE -> onTogglePureMode()
            PlayerActionButton.INCOGNITO -> viewModel.setIncognitoMode(!state.incognitoMode)
            PlayerActionButton.REPEAT_MODE -> viewModel.cycleRepeatMode()
            PlayerActionButton.SPEED -> {
                val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
                val idx = speeds.indexOfFirst { kotlin.math.abs(it - state.playbackSpeed) < 0.05f }
                viewModel.setPlaybackSpeed(speeds[(idx + 1) % speeds.size])
            }
            PlayerActionButton.EMBEDDED_LYRICS -> viewModel.applyEmbeddedLyricsFromCurrent()
            PlayerActionButton.FAVORITE -> viewModel.toggleCurrentNcmLocalFavorite()
            PlayerActionButton.COMMENTS -> onOpenComments()
            PlayerActionButton.SONG_WIKI -> onOpenWiki()
            PlayerActionButton.DOWNLOAD -> onRequestDownload()
            PlayerActionButton.SLEEP_TIMER -> onOpenSleepTimer()
            PlayerActionButton.VIPER_DSP -> onOpenViper()
            PlayerActionButton.MORE -> onOpenMore()
        }
    }

    var drawerOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { drawerOriginInRoot = it.positionInRoot() },
    ) {
        val containerW = maxWidth
        val containerH = maxHeight
        val containerWPx = with(density) { containerW.toPx() }.coerceAtLeast(1f)
        val screenHeightPx = with(density) { containerH.toPx() }.coerceAtLeast(1f)
        val hostBounds = remember(containerWPx, screenHeightPx) {
            MorphRect(left = 0f, top = 0f, width = containerWPx, height = screenHeightPx, cornerDp = 0f)
        }
        val fallbackMiniContainer = remember(containerWPx, screenHeightPx, density) {
            val pad = with(density) { 12.dp.toPx() }
            val h = with(density) { 64.dp.toPx() }
            MorphRect(
                left = pad,
                top = screenHeightPx - h - with(density) { 24.dp.toPx() },
                width = (containerWPx - pad * 2f).coerceAtLeast(1f),
                height = h,
                cornerDp = miniContainerCornerDp,
            )
        }
        val expandAnim = remember { Animatable(if (visible) 1f else 0f) }
        val sheetRelease = remember { MeiloXSheetRelease() }
        var isRendered by remember { mutableStateOf(visible) }
        var isClosingDrag by remember { mutableStateOf(false) }
        var closingDragOffsetY by remember { mutableFloatStateOf(0f) }
        var isReleasingFromDrag by remember { mutableStateOf(false) }
        var releaseStartCornerDp by remember { mutableFloatStateOf(0f) }
        var releaseTargetOpen by remember { mutableStateOf(true) }
        var frozenSourceContainer by remember { mutableStateOf<MorphRect?>(null) }
        var frozenSourceArtwork by remember { mutableStateOf<Rect?>(null) }
        var frozenSourceTitle by remember { mutableStateOf<Rect?>(null) }

        val resolveCurrentMiniContainer: () -> MorphRect = {
            miniContainerRect?.let { r ->
                normalizeRootRectToLocal(
                    left = r.left,
                    top = r.top,
                    right = r.right,
                    bottom = r.bottom,
                    containerOriginX = drawerOriginInRoot.x,
                    containerOriginY = drawerOriginInRoot.y,
                    cornerDp = miniContainerCornerDp,
                )
            } ?: fallbackMiniContainer
        }
        val freezeTransitionSources: () -> Unit = {
            frozenSourceContainer = resolveCurrentMiniContainer()
            frozenSourceArtwork = miniArtworkRect
            frozenSourceTitle = miniTitleRect
        }

        LaunchedEffect(isExternalDragging, externalDragOffsetPx, screenHeightPx) {
            if (isExternalDragging) {
                if (!isRendered) {
                    freezeTransitionSources()
                }
                isRendered = true
                isClosingDrag = false
                isReleasingFromDrag = false
                val dragRange = (screenHeightPx * MeiloXMotionConstants.PlayerClosingDragRangeFraction).coerceAtLeast(1f)
                expandAnim.snapTo((-externalDragOffsetPx / dragRange).coerceIn(0f, 1f))
            }
        }

        LaunchedEffect(visible, isExternalDragging, externalReleaseNonce, screenHeightPx, curvePreset) {
            if (isExternalDragging || isClosingDrag || isReleasingFromDrag) return@LaunchedEffect
            if (visible) {
                if (!isRendered || frozenSourceContainer == null) {
                    freezeTransitionSources()
                }
                isRendered = true
                val dragRange = (screenHeightPx * MeiloXMotionConstants.PlayerClosingDragRangeFraction).coerceAtLeast(1f)
                val initialVel = (-externalReleaseVelocityY / dragRange).coerceAtLeast(0f)
                expandAnim.animateTo(
                    targetValue = 1f,
                    initialVelocity = initialVel,
                    animationSpec = meiloXSheetSpring(preset = curvePreset, visibilityThreshold = 0.001f),
                )
                frozenSourceContainer = null
                frozenSourceArtwork = null
                frozenSourceTitle = null
            } else if (isRendered) {
                if (frozenSourceContainer == null) freezeTransitionSources()
                expandAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = meiloXSheetSpring(preset = curvePreset, visibilityThreshold = 0.001f),
                )
                isRendered = false
                frozenSourceContainer = null
                frozenSourceArtwork = null
                frozenSourceTitle = null
                onExpandProgressChanged(0f)
            } else {
                expandAnim.snapTo(0f)
                onExpandProgressChanged(0f)
            }
        }

        if (!isRendered && !visible && !isExternalDragging) return@BoxWithConstraints

        val activeSourceContainer = frozenSourceContainer ?: resolveCurrentMiniContainer()
        val activeSourceArtwork = frozenSourceArtwork ?: miniArtworkRect
        val activeSourceTitle = frozenSourceTitle ?: miniTitleRect

        val sheetFrame = when {
            isClosingDrag -> meiloXClosingDragFrame(hostBounds = hostBounds, dragOffsetY = closingDragOffsetY)
            isReleasingFromDrag -> meiloXReleaseFrame(
                miniBounds = activeSourceContainer,
                hostBounds = hostBounds,
                morph = sheetRelease.morph.value,
                topY = sheetRelease.top.value,
                startCornerDp = releaseStartCornerDp,
            )
            else -> meiloXSheetFrame(
                miniBounds = activeSourceContainer,
                hostBounds = hostBounds,
                progress = expandAnim.value,
            )
        }
        val expandProgress = sheetFrame.progress
        LaunchedEffect(expandProgress) {
            onExpandProgressChanged(expandProgress)
        }

        val dismissThresholdPx = minOf(screenHeightPx * 0.16f, with(density) { 96.dp.toPx() })
        val dismissVelocityPxPerSec = with(density) { 850.dp.toPx() }

        val onPullDrag: (Float) -> Unit = { deltaY ->
            if (!isReleasingFromDrag) {
                if (!isClosingDrag) {
                    freezeTransitionSources()
                    isClosingDrag = true
                }
                closingDragOffsetY = (closingDragOffsetY + deltaY).coerceIn(0f, screenHeightPx)
            }
        }
        val onPullRelease: (Float) -> Unit = { velocityY ->
            if (isClosingDrag) {
                val shouldClose = closingDragOffsetY > dismissThresholdPx || velocityY > dismissVelocityPxPerSec
                val startFrame = meiloXClosingDragFrame(hostBounds = hostBounds, dragOffsetY = closingDragOffsetY)
                releaseStartCornerDp = startFrame.container.cornerDp
                releaseTargetOpen = !shouldClose
                isClosingDrag = false
                isReleasingFromDrag = true
                val targetSource = frozenSourceContainer ?: resolveCurrentMiniContainer()
                scope.launch {
                    sheetRelease.snap(morphValue = 1f, topValue = startFrame.container.top)
                    if (shouldClose) {
                        sheetRelease.animateTo(
                            targetMorph = 0f,
                            targetTop = targetSource.top,
                            initialTopVelocity = velocityY.coerceAtLeast(0f),
                            preset = curvePreset,
                        )
                        expandAnim.snapTo(0f)
                        closingDragOffsetY = 0f
                        isReleasingFromDrag = false
                        isRendered = false
                        frozenSourceContainer = null
                        frozenSourceArtwork = null
                        frozenSourceTitle = null
                        onExpandProgressChanged(0f)
                        onDismiss()
                    } else {
                        sheetRelease.animateTo(
                            targetMorph = 1f,
                            targetTop = 0f,
                            initialTopVelocity = velocityY,
                            preset = curvePreset,
                        )
                        expandAnim.snapTo(1f)
                        closingDragOffsetY = 0f
                        isReleasingFromDrag = false
                        frozenSourceContainer = null
                        frozenSourceArtwork = null
                        frozenSourceTitle = null
                    }
                }
            }
        }

        val currentTrack = state.queue.currentTrack
        val artwork = state.artworkBitmap
        val isSplit = windowInfo.useSplitNowPlaying
        val showChrome = !pureMode || controlsVisibleInPure

        // Continuous zero-jump 680ms fade-out / 320ms fade-in using active motion curve
        val chromeAlpha by animateFloatAsState(
            targetValue = if (showChrome) 1f else 0f,
            animationSpec = tween(
                durationMillis = if (showChrome) FluentDuration.PureFadeIn else FluentDuration.PureFadeOut,
                easing = if (showChrome) motionProfile.enterOpacity else motionProfile.standard,
            ),
            label = "pureChromeAlpha",
        )
        val topShiftPx = with(density) { 8.dp.toPx() }
        val bottomShiftPx = with(density) { 12.dp.toPx() }
        val shellCornerDp = sheetFrame.container.cornerDp.dp
        val shellShape = RoundedCornerShape(shellCornerDp)
        var activeCoverLocalMorph by remember { mutableStateOf<MorphRect?>(null) }
        var activeTitleLocalMorph by remember { mutableStateOf<MorphRect?>(null) }
        var activeTitleSp by remember { mutableFloatStateOf(22f) }
        var activeArtistSp by remember { mutableFloatStateOf(14f) }
        val hideMorphArtwork = activeSourceArtwork != null && !isClosingDrag && sheetFrame.progress < 0.985f
        val updateCoverRect: (Rect, Float) -> Unit = { rect, corner ->
            // Ignore scaled bounds while the container shell is morphing to prevent size poisoning.
            if (rect.width > 1f && rect.height > 1f && sheetFrame.progress >= 0.995f && !isClosingDrag && !isReleasingFromDrag) {
                val local = normalizeRootRectToLocal(
                    left = rect.left,
                    top = rect.top,
                    right = rect.right,
                    bottom = rect.bottom,
                    containerOriginX = drawerOriginInRoot.x,
                    containerOriginY = drawerOriginInRoot.y,
                    cornerDp = corner,
                )
                activeCoverLocalMorph = local
            }
        }
        val updateCoverMorphDirect: (MorphRect) -> Unit = { morph ->
            if (morph.width > 1f && morph.height > 1f) {
                activeCoverLocalMorph = morph
            }
        }
        val updateTitleMorphDirect: (MorphRect, Float, Float) -> Unit = { morph, tSp, aSp ->
            if (morph.width > 1f && morph.height > 1f) {
                activeTitleLocalMorph = morph
                activeTitleSp = tSp
                activeArtistSp = aSp
            }
        }

        CompositionLocalProvider(LocalOpenQualitySheet provides onOpenQuality) {
        Box(modifier = Modifier.fillMaxSize()) {
        // MeiloX Container Transform Shell: stretches MiniPlayer capsule -> full screen (and rigid pull-down)
        Box(
            modifier = Modifier
                .offset { IntOffset(sheetFrame.container.left.roundToInt(), sheetFrame.container.top.roundToInt()) }
                .size(
                    width = with(density) { sheetFrame.container.width.toDp() },
                    height = with(density) { sheetFrame.container.height.toDp() },
                )
                .shadow(
                    elevation = meiloXShellElevationDp(
                        progress = sheetFrame.progress,
                        isClosingDrag = isClosingDrag,
                        closingCornerDp = sheetFrame.container.cornerDp,
                    ).dp,
                    shape = shellShape,
                    ambientColor = Color.Black.copy(alpha = 0.35f),
                    spotColor = Color.Black.copy(alpha = 0.35f),
                )
                .clip(shellShape),
        ) {
            // Shell Layer 1: Exact FluentMiniPlayerBar visual parity (Acrylic + 2.5dp top progress bar + Column layout)
            if (sheetFrame.progress < 0.999f && !isClosingDrag) {
                FluentAcrylicSurface(
                    acrylicEnabled = state.acrylicEnabled,
                    hazeState = miniHazeState,
                    blurTarget = miniBlurTarget,
                    blurRadius = 28.dp,
                    shape = shellShape,
                    borderColor = miniBorderColor.copy(alpha = (1f - sheetFrame.backgroundAlpha).coerceIn(0f, 1f)),
                    borderWidth = 1.dp,
                    ambientColor = state.artworkSeedColor ?: FluentTheme.colors.accent,
                    showTopHighlight = true,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (sheetFrame.miniContentAlpha > 0.01f) {
                        val miniProgress = if (state.durationMs > 0L) {
                            (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = sheetFrame.miniContentAlpha },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.5.dp)
                                    .background(miniTitleColor.copy(alpha = 0.08f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(miniProgress)
                                        .height(2.5.dp)
                                        .background(FluentTheme.colors.accent),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Artwork & title slots left blank so the single flying layer owns them strictly
                                Spacer(Modifier.size(42.dp))
                                Spacer(Modifier.width(10.dp))
                                Spacer(Modifier.weight(1f))
                                Box(
                                    modifier = Modifier.size(34.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FluentIcon(
                                        imageVector = FluentIcons.Queue,
                                        contentDescription = null,
                                        tint = miniSubtitleColor,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                                Spacer(Modifier.width(2.dp))
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(FluentTheme.shapes.controlRadius))
                                        .background(FluentTheme.colors.accent),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FluentIcon(
                                        imageVector = if (state.isPlaying) FluentIcons.Pause else FluentIcons.Play,
                                        contentDescription = null,
                                        tint = FluentTheme.colors.onAccent,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Shell Layer 2: Full-screen player backdrop fading in with easeInCubic(p / 0.99f)
            if (sheetFrame.backgroundAlpha > 0.005f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .requiredSize(containerW, containerH)
                        .graphicsLayer { alpha = sheetFrame.backgroundAlpha },
                ) {
                    FluentBlurSourceBox(
                        hazeState = playerHazeState,
                        onBlurTargetChanged = { playerBlurTarget = it },
                        modifier = Modifier
                            .fillMaxSize()
                            .background(darkBase),
                    ) {
                        PlayerBackdropRenderer(
                            config = state.playerBackgroundConfig,
                            artworkBitmap = artwork,
                            seedColor = seed,
                            darkBase = darkBase,
                            accentGlow = accentGlow,
                            isPlaying = state.isPlaying,
                            isWide = windowInfo.isWide,
                            isAppleImmersive = isAppleImmersive,
                            whitePalette = whitePalette,
                            lightweightMode = state.lightweightMode,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            // TouchSink as first interactive child: consumes any unhandled taps/drags so they
            // NEVER leak to underlying LibraryScreen / NeteaseScreen rows.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                            down.consume()
                            while (true) {
                                val event = awaitPointerEvent(pass = PointerEventPass.Main)
                                event.changes.forEach { it.consume() }
                                if (event.changes.none { it.pressed }) break
                            }
                        }
                    },
            )

            // Shell Layer 3: Full player UI rendered at full host size, width-scaled inside container
            // with asymmetric fade-in `easeInCubic((p - 0.30f) / 0.60f)`
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .requiredSize(containerW, containerH)
                    .graphicsLayer {
                        val s = sheetFrame.fullContentScale
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        alpha = sheetFrame.fullContentAlpha
                    }
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
            ) {
                if (isSplit) {
                    // Wide / Landscape body (either full-bleed pure lyrics or split-screen)
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (pureMode) {
                            LyricsSurface(
                                viewModel = viewModel,
                                hasLyrics = state.preparedLyric != null,
                                lyricVersion = state.lyricVersion,
                                preparedSong = state.preparedLyric,
                                protectedPhrases = state.protectedPhrases,
                                showTranslation = state.showTranslation,
                                showPronunciation = state.showPronunciation,
                                distanceBlur = state.distanceBlur,
                                lightweightMode = state.lightweightMode,
                                topInsetPx = with(density) { 54.dp.roundToPx() },
                                topObstructionPx = with(density) { 54.dp.toPx() } * chromeAlpha,
                                bottomObstructionPx = with(density) { 120.dp.toPx() } * chromeAlpha,
                                focusCenterRatio = state.lyricFocusCenterRatio,
                                typography = lyricTypography,
                                fontWeight = state.lyricFontWeight,
                                blurRadiusOffsetPx = state.lyricBlurOffsetPx,
                                lyricOffsetMs = state.lyricOffsetMs,
                                acrylicEnabled = state.acrylicEnabled,
                                acrylicEdgeColor = darkBase,
                                lyricBlendMode = state.lyricBlendMode,
                                blendSeedColor = seed,
                                backdropLuminance = effectiveBackdropLuminance,
                                hazeState = playerHazeState,
                                onSingleTapLyrics = onSingleTapInPure,
                                onUserScrollLyrics = onUserScrollInPure,
                                onCopyLyricLine = { primary, trans -> viewModel.copyLyricLine(context, primary, trans) },
                                onSearchOnlineLyrics = onOpenOnlineLyrics,
                                onImportLyrics = onImportLyrics,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            val leftWeight = if (windowInfo.isShortHeight) 0.46f else 0.44f
                            val rightWeight = 1f - leftWeight
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .padding(top = if (windowInfo.isShortHeight) 48.dp else 56.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(leftWeight)
                                        .fillMaxHeight()
                                        .pullDownToDismiss(onPullDrag, onPullRelease)
                                        .padding(
                                            horizontal = if (windowInfo.isShortHeight) 16.dp else 24.dp,
                                            vertical = if (windowInfo.isShortHeight) 8.dp else 16.dp,
                                        ),
                                ) {
                                    if (windowInfo.isShortHeight) {
                                        PhoneLandscapeControlsPane(
                                            state = state,
                                            viewModel = viewModel,
                                            pureMode = pureMode,
                                            hazeState = playerHazeState,
                                            tintSeed = seed,
                                            whitePalette = whitePalette,
                                            accentColor = playerAccent,
                                            accentLightColor = playerAccentLight,
                                            onAccentColor = onPlayerAccent,
                                            bottomActions = bottomActions,
                                            onAction = dispatchAction,
                                            onOpenArtist = onOpenArtist,
                                            onOpenAlbum = onOpenAlbum,
                                            hideCoverForMorph = hideMorphArtwork,
                                            onCoverBoundsChanged = updateCoverRect,
                                        )
                                    } else {
                                        TabletControlsPane(
                                            state = state,
                                            viewModel = viewModel,
                                            pureMode = pureMode,
                                            hazeState = playerHazeState,
                                            tintSeed = seed,
                                            whitePalette = whitePalette,
                                            accentColor = playerAccent,
                                            accentLightColor = playerAccentLight,
                                            onAccentColor = onPlayerAccent,
                                            bottomActions = bottomActions,
                                            onAction = dispatchAction,
                                            onOpenArtist = onOpenArtist,
                                            onOpenAlbum = onOpenAlbum,
                                            hideCoverForMorph = hideMorphArtwork,
                                            onCoverBoundsChanged = updateCoverRect,
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .padding(vertical = 12.dp)
                                        .background(Color.White.copy(alpha = 0.12f)),
                                )

                                LyricsSurface(
                                    viewModel = viewModel,
                                    hasLyrics = state.preparedLyric != null,
                                    lyricVersion = state.lyricVersion,
                                    preparedSong = state.preparedLyric,
                                    protectedPhrases = state.protectedPhrases,
                                    showTranslation = state.showTranslation,
                                    showPronunciation = state.showPronunciation,
                                    distanceBlur = state.distanceBlur,
                                    lightweightMode = state.lightweightMode,
                                    topInsetPx = 0,
                                    topObstructionPx = 0f,
                                    bottomObstructionPx = 0f,
                                    focusCenterRatio = state.lyricFocusCenterRatio,
                                    typography = lyricTypography,
                                    fontWeight = state.lyricFontWeight,
                                    blurRadiusOffsetPx = state.lyricBlurOffsetPx,
                                    lyricOffsetMs = state.lyricOffsetMs,
                                    acrylicEnabled = state.acrylicEnabled,
                                    acrylicEdgeColor = darkBase,
                                    lyricBlendMode = state.lyricBlendMode,
                                    blendSeedColor = seed,
                                    backdropLuminance = effectiveBackdropLuminance,
                                    hazeState = playerHazeState,
                                    onCopyLyricLine = { primary, trans -> viewModel.copyLyricLine(context, primary, trans) },
                                    onSearchOnlineLyrics = onOpenOnlineLyrics,
                                    onImportLyrics = onImportLyrics,
                                    modifier = Modifier
                                        .weight(rightWeight)
                                        .fillMaxHeight()
                                        .padding(horizontal = 8.dp),
                                )
                            }
                        }

                        // Floating wide top bar (zero-jump fade)
                        if (chromeAlpha > 0.01f) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .graphicsLayer {
                                        alpha = chromeAlpha
                                        translationY = -topShiftPx * (1f - chromeAlpha)
                                    }
                                    .pullDownToDismiss(onPullDrag, onPullRelease)
                                    .padding(
                                        horizontal = 18.dp,
                                        vertical = if (windowInfo.isShortHeight) 6.dp else 10.dp,
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FluentSubtleIconButton(
                                    onClick = onDismiss,
                                    imageVector = FluentIcons.ChevronDown,
                                    contentDescription = "收起播放器",
                                    tint = Color.White,
                                    containerColor = if (isAppleImmersive) Color.Transparent else Color.White.copy(alpha = 0.10f),
                                    size = 36.dp,
                                    iconSize = 19.dp,
                                )
                                TrackSwipeContainer(
                                    trackKey = currentTrack?.id ?: "",
                                    onSwipeNext = { viewModel.skipNext() },
                                    onSwipePrevious = { viewModel.skipPrevious() },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isAppleImmersive) Color.Transparent else Color.White.copy(alpha = 0.08f))
                                            .then(
                                                if (!isAppleImmersive) Modifier.border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                                                else Modifier,
                                            )
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        FluentText(
                                            text = currentTrack?.displayTitle ?: "未选择曲目",
                                            style = FluentTheme.typography.bodyStrong,
                                            color = Color.White.copy(alpha = whitePalette.primaryAlpha),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        FluentText(
                                            text = "·",
                                            style = FluentTheme.typography.caption,
                                            color = Color.White.copy(alpha = 0.45f),
                                        )
                                        FluentText(
                                            text = state.lyricSourceLabel,
                                            style = FluentTheme.typography.badge,
                                            color = if (isAppleImmersive) Color.White.copy(alpha = whitePalette.secondaryAlpha) else playerAccentLight,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (state.incognitoMode) {
                                            FluentBadge(
                                                text = "无痕",
                                                containerColor = Color.White.copy(alpha = 0.22f),
                                                contentColor = Color.White,
                                            )
                                        }
                                    }
                                }
                                TopRightActionButtons(
                                    actions = topRightActions,
                                    state = state,
                                    pureMode = pureMode,
                                    isAppleImmersive = isAppleImmersive,
                                    whitePalette = whitePalette,
                                    accentColor = playerAccent,
                                    accentLightColor = playerAccentLight,
                                    compact = false,
                                    onAction = dispatchAction,
                                )
                            }
                        }

                        // Floating pure-mode bottom dock (zero-jump fade)
                        if (pureMode && chromeAlpha > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        alpha = chromeAlpha
                                        translationY = bottomShiftPx * (1f - chromeAlpha)
                                        val s = 0.985f + 0.015f * chromeAlpha
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .navigationBarsPadding()
                                    .padding(horizontal = 24.dp, vertical = 12.dp),
                            ) {
                                LyricsDockHost(
                                    state = state,
                                    viewModel = viewModel,
                                    pureMode = true,
                                    hazeState = playerHazeState,
                                    blurTarget = playerBlurTarget,
                                    tintSeed = seed,
                                    whitePalette = whitePalette,
                                    accentColor = playerAccent,
                                    onAccentColor = onPlayerAccent,
                                    bottomActions = bottomActions,
                                    onAction = dispatchAction,
                                )
                            }
                        }
                    }
                } else if (state.playerLayoutStyle != PlayerLayoutStyle.CLASSIC_FLUENT) {
                    // Style 2 (Lyrics Integrated, Ref Image 2) & Style 3 (Minimal Cover, Ref Image 3)
                    IntegratedPortraitPlayerBody(
                        state = state,
                        viewModel = viewModel,
                        layoutStyle = state.playerLayoutStyle,
                        hazeState = playerHazeState,
                        darkBase = darkBase,
                        seedColor = seed,
                        effectiveBackdropLuminance = effectiveBackdropLuminance,
                        whitePalette = whitePalette,
                        accentColor = playerAccent,
                        pureMode = pureMode,
                        chromeAlpha = chromeAlpha,
                        titleRightActions = titleRightActions,
                        onAction = dispatchAction,
                        onSingleTapInPure = onSingleTapInPure,
                        onUserScrollLyrics = onUserScrollInPure,
                        onSwitchLayout = { viewModel.setPlayerLayoutStyle(it) },
                        onDismiss = onDismiss,
                        onOpenQueue = onOpenQueue,
                        onOpenOnlineLyrics = onOpenOnlineLyrics,
                        onOpenTags = onOpenTags,
                        onOpenQuality = onOpenQuality,
                        onOpenMore = onOpenMore,
                        onOpenViper = onOpenViper,
                        onOpenSleepTimer = onOpenSleepTimer,
                        onOpenArtist = onOpenArtist,
                        onOpenAlbum = onOpenAlbum,
                        onImportLyrics = onImportLyrics,
                        onCopyLyricLine = { primary, trans -> viewModel.copyLyricLine(context, primary, trans) },
                        hideCoverForMorph = hideMorphArtwork,
                        onCoverBoundsChanged = updateCoverRect,
                        onCoverMorphChanged = updateCoverMorphDirect,
                        onTitleMorphChanged = updateTitleMorphDirect,
                        modifier = Modifier
                            .fillMaxSize()
                            .pullDownToDismiss(onPullDrag, onPullRelease),
                    )
                } else {
                    // Classic Fluent Portrait layout with real WindowInsets initial metrics (eliminates frame-0 jump)
                    val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    val navBarBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    var topBarHeightPx by remember { mutableIntStateOf(with(density) { (statusBarTopDp + 58.dp).roundToPx() }) }
                    var miniHeaderHeightPx by remember { mutableIntStateOf(with(density) { 62.dp.roundToPx() }) }
                    var bottomControlsHeightPx by remember { mutableIntStateOf(with(density) { (navBarBottomDp + 166.dp).roundToPx() }) }
                    // Subtract empty upper touch padding inside the slider so lyrics reach right to the top of the progress bar control.
                    val progressBarTopInsetPx = with(density) { (if (isAppleImmersive) 8.dp else 9.dp).toPx() }
                    val effectiveTopObsPx = (topBarHeightPx + if (activeTab == 1) miniHeaderHeightPx else 0) * chromeAlpha
                    val effectiveBottomObsPx = (bottomControlsHeightPx - progressBarTopInsetPx).coerceAtLeast(0f) * chromeAlpha
                    val bottomReserveDp = with(density) { bottomControlsHeightPx.toDp() }
                    val topReserveDp = with(density) { topBarHeightPx.toDp() }

                    // MeiloX Apple Music shared-element Classic Portrait layout: Cover & Track Metadata
                    // morph seamlessly between centered Album View and top Lyrics Header Card!
                    val tabMorph by animateFloatAsState(
                        targetValue = if (activeTab == 1) 1f else 0f,
                        animationSpec = meiloXLyricMorphSpring(
                            preset = curvePreset,
                            visibilityThreshold = MeiloXMotionConstants.LyricMorphVisibilityThreshold,
                        ),
                        label = "classicTabMorph",
                    )
                    val tabMorphClamped = tabMorph.coerceIn(0f, 1f)
                    val artScale by animateFloatAsState(
                        targetValue = if (state.isPlaying) 1f else 0.88f,
                        animationSpec = meiloXCoverPlaybackSpec(isPlaying = state.isPlaying, preset = curvePreset),
                        label = "classicSharedArtScale",
                    )

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val fullW = maxWidth
                        val fullH = maxHeight
                        val fullWPx = with(density) { fullW.toPx() }
                        val availH = (fullH - topReserveDp - bottomReserveDp - 16.dp).coerceAtLeast(180.dp)
                        val maxCoverByHeight = (availH * 0.62f).coerceAtLeast(150.dp)
                        val bigCoverSize = minOf(fullW * 0.80f, maxCoverByHeight)
                        val bigCoverPx = with(density) { bigCoverSize.toPx() }
                        val metaBlockEstDp = 78.dp
                        val verticalSlackDp = (availH - bigCoverSize - 22.dp - metaBlockEstDp).coerceAtLeast(0.dp)
                        val albumTopDp = topReserveDp + 8.dp + verticalSlackDp * 0.55f
                        val albumMetaTopDp = albumTopDp + bigCoverSize + 22.dp

                        val albumRect = MorphRect(
                            left = (fullWPx - bigCoverPx) * 0.5f,
                            top = with(density) { albumTopDp.toPx() },
                            width = bigCoverPx,
                            height = bigCoverPx,
                            cornerDp = 12f,
                        )
                        val lyricsThumbPx = with(density) { 42.dp.toPx() }
                        val lyricsRect = MorphRect(
                            left = with(density) { 26.dp.toPx() },
                            top = with(density) { (topReserveDp + 10.dp).toPx() },
                            width = lyricsThumbPx,
                            height = lyricsThumbPx,
                            cornerDp = 6f,
                        )
                        val currentCoverRect = lerpMorphRect(albumRect, lyricsRect, tabMorph)
                        val scaleFactor = 1f - (1f - artScale) * (1f - tabMorphClamped)
                        val visualCoverRect = meiloXArtworkVisualFrame(currentCoverRect, scaleFactor)
                        val albumInfoOrigin = Offset(
                            x = with(density) { 24.dp.toPx() },
                            y = with(density) { albumMetaTopDp.toPx() },
                        )
                        val lyricsInfoOrigin = Offset(
                            x = with(density) { 78.dp.toPx() },
                            y = with(density) { (topReserveDp + 10.dp).toPx() },
                        )
                        val infoOffset = meiloXSharedInfoOffset(albumInfoOrigin, lyricsInfoOrigin, tabMorph)
                        val metaLeftPx = infoOffset.x
                        val metaRightPx = with(density) { (24f + (26f - 24f) * tabMorphClamped).dp.toPx() }
                        val metaTopPx = infoOffset.y
                        val metaWidthPx = (fullWPx - metaLeftPx - metaRightPx).coerceAtLeast(120f)
                        val metaHeightPx = with(density) { (58f - 14f * tabMorphClamped).dp.toPx() }
                        val titleSizeSpFloat = 22f + (15f - 22f) * tabMorphClamped
                        val artistSizeSpFloat = 14f + (12f - 14f) * tabMorphClamped
                        LaunchedEffect(visualCoverRect, metaLeftPx, metaTopPx, metaWidthPx, metaHeightPx, titleSizeSpFloat, artistSizeSpFloat) {
                            updateCoverMorphDirect(visualCoverRect)
                            updateTitleMorphDirect(
                                MorphRect(metaLeftPx, metaTopPx, metaWidthPx, metaHeightPx, 0f),
                                titleSizeSpFloat,
                                artistSizeSpFloat,
                            )
                        }

                        // Layer A: Lyrics surface glides up smoothly and strictly honors measured control bounds
                        if (tabMorphClamped > 0.01f) {
                            val lyricAlpha = meiloXLyricsAlpha(tabMorphClamped)
                            val lyricShiftY = meiloXLyricsTranslationY(tabMorph, with(density) { 28.dp.toPx() })
                            LyricsSurface(
                                viewModel = viewModel,
                                hasLyrics = state.preparedLyric != null,
                                lyricVersion = state.lyricVersion,
                                preparedSong = state.preparedLyric,
                                protectedPhrases = state.protectedPhrases,
                                showTranslation = state.showTranslation,
                                showPronunciation = state.showPronunciation,
                                distanceBlur = state.distanceBlur,
                                lightweightMode = state.lightweightMode,
                                topInsetPx = effectiveTopObsPx.roundToInt(),
                                topObstructionPx = effectiveTopObsPx,
                                bottomObstructionPx = effectiveBottomObsPx,
                                focusCenterRatio = state.lyricFocusCenterRatio,
                                typography = lyricTypography,
                                fontWeight = state.lyricFontWeight,
                                blurRadiusOffsetPx = state.lyricBlurOffsetPx,
                                lyricOffsetMs = state.lyricOffsetMs,
                                acrylicEnabled = state.acrylicEnabled,
                                acrylicEdgeColor = darkBase,
                                lyricBlendMode = state.lyricBlendMode,
                                blendSeedColor = seed,
                                backdropLuminance = effectiveBackdropLuminance,
                                hazeState = playerHazeState,
                                onSingleTapLyrics = {
                                    if (pureMode) {
                                        onSingleTapInPure()
                                    } else {
                                        onChangeTab(0)
                                    }
                                },
                                onUserScrollLyrics = onUserScrollInPure,
                                onCopyLyricLine = { primary, trans -> viewModel.copyLyricLine(context, primary, trans) },
                                onSearchOnlineLyrics = onOpenOnlineLyrics,
                                onImportLyrics = onImportLyrics,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        alpha = lyricAlpha
                                        translationY = lyricShiftY
                                    },
                            )
                        } else {
                            // Drag surface allowing pull-down to dismiss in empty areas of Album View
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pullDownToDismiss(onPullDrag, onPullRelease),
                            )
                        }

                        // Layer B: Lyrics mini header card backdrop (fades in behind shared thumbnail & title)
                        if (tabMorphClamped > 0.01f && chromeAlpha > 0.01f) {
                            TrackSwipeContainer(
                                trackKey = currentTrack?.id ?: "",
                                onSwipeNext = { viewModel.skipNext() },
                                onSwipePrevious = { viewModel.skipPrevious() },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .padding(top = topReserveDp)
                                    .onSizeChanged { miniHeaderHeightPx = it.height }
                                    .graphicsLayer {
                                        alpha = tabMorphClamped * chromeAlpha
                                        translationY = -topShiftPx * (1f - chromeAlpha)
                                    }
                                    .pullDownToDismiss(onPullDrag, onPullRelease)
                                    .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 0.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(58.dp)
                                        .clip(RoundedCornerShape(FluentTheme.shapes.cardRadius))
                                        .background(if (isAppleImmersive) Color.Transparent else Color(0x9E20242C))
                                        .then(
                                            if (!isAppleImmersive) Modifier.border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(FluentTheme.shapes.cardRadius))
                                            else Modifier,
                                        )
                                        .clickable(enabled = activeTab == 1) { onChangeTab(0) },
                                )
                            }
                        }

                        // Layer C: SINGLE shared Track Metadata + Actions morphing from below-cover to inside Lyrics Header
                        val metaAlpha = (if (hideMorphArtwork && miniTitleRect != null) 0f else 1f) * (1f - tabMorphClamped + tabMorphClamped * chromeAlpha)
                        if (metaAlpha > 0.01f) {
                            val metaWidthDp = with(density) { metaWidthPx.toDp() }
                            val titleSizeSp = titleSizeSpFloat.sp
                            val artistSizeSp = artistSizeSpFloat.sp
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(metaLeftPx.roundToInt(), metaTopPx.roundToInt()) }
                                    .width(metaWidthDp)
                                    .graphicsLayer {
                                        alpha = metaAlpha
                                        translationY = -topShiftPx * (1f - chromeAlpha) * tabMorphClamped
                                    }
                                    .then(
                                        if (activeTab == 1 && chromeAlpha > 0.1f) {
                                            Modifier.clickable { onChangeTab(0) }
                                        } else Modifier,
                                    ),
                            ) {
                                TrackMetaBlock(
                                    state = state,
                                    isAppleImmersive = isAppleImmersive,
                                    whitePalette = whitePalette,
                                    accentColor = playerAccent,
                                    accentLightColor = playerAccentLight,
                                    titleRightActions = titleRightActions,
                                    onAction = dispatchAction,
                                    onOpenArtist = onOpenArtist,
                                    onOpenAlbum = onOpenAlbum,
                                    compact = tabMorphClamped > 0.5f,
                                    titleSizeOverride = titleSizeSp,
                                    artistSizeOverride = artistSizeSp,
                                    hideAlbumAndBadges = tabMorphClamped > 0.4f,
                                )
                            }
                        }

                        // Layer D: SINGLE shared artwork morphing seamlessly between centered Cover & top-left 42dp slot
                        val coverAlpha = (if (hideMorphArtwork) 0f else 1f) * (1f - tabMorphClamped + tabMorphClamped * chromeAlpha)
                        if (activeTab == 0 && tabMorphClamped < 0.04f) {
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(albumRect.left.roundToInt(), albumRect.top.roundToInt()) }
                                    .size(bigCoverSize)
                                    .onGloballyPositioned { coords ->
                                        updateCoverRect(coords.boundsInRoot(), 12f)
                                    }
                                    .graphicsLayer { alpha = if (hideMorphArtwork) 0f else 1f },
                                contentAlignment = Alignment.Center,
                            ) {
                                CoverSwipeCarousel(
                                    trackKey = currentTrack?.id ?: "",
                                    currentBitmap = artwork,
                                    prevBitmap = state.prevArtworkBitmap,
                                    nextBitmap = state.nextArtworkBitmap,
                                    seedColor = seed,
                                    coverSize = bigCoverSize,
                                    cornerRadius = 12.dp,
                                    borderColor = Color.White.copy(alpha = 0.22f),
                                    artScale = artScale,
                                    canSkip = state.queue.items.size > 1,
                                    onSwipeNext = { viewModel.skipNext() },
                                    onSwipePrevious = { viewModel.skipPrevious() },
                                    onTap = {
                                        if (pureMode) onSingleTapInPure()
                                        else onChangeTab(1)
                                    },
                                    isFavorited = currentTrack?.ncmSongId?.let { it in state.activeFavoriteSongIds } == true,
                                    onDoubleTap = { viewModel.toggleCurrentTrackFavoriteFromCover() },
                                    swipeBlurEnabled = state.coverSwipeBlurEnabled,
                                )
                            }
                        } else if (coverAlpha > 0.01f || hideMorphArtwork) {
                            val corner = currentCoverRect.cornerDp.dp
                            val scaleFactor = 1f - (1f - artScale) * (1f - tabMorphClamped)
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(currentCoverRect.left.roundToInt(), currentCoverRect.top.roundToInt()) }
                                    .size(
                                        width = with(density) { currentCoverRect.width.toDp() },
                                        height = with(density) { currentCoverRect.height.toDp() },
                                    )
                                    .onGloballyPositioned { coords ->
                                        updateCoverRect(coords.boundsInRoot(), currentCoverRect.cornerDp)
                                    }
                                    .graphicsLayer {
                                        alpha = coverAlpha
                                        scaleX = scaleFactor
                                        scaleY = scaleFactor
                                        translationY = -topShiftPx * (1f - chromeAlpha) * tabMorphClamped
                                    }
                                    .shadow(
                                        elevation = (14f * (1f - tabMorphClamped)).dp,
                                        shape = RoundedCornerShape(corner),
                                        ambientColor = seed.copy(alpha = 0.45f),
                                        spotColor = seed.copy(alpha = 0.45f),
                                    )
                                    .clip(RoundedCornerShape(corner))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(
                                        width = (1f - 0.35f * tabMorphClamped).dp,
                                        color = Color.White.copy(alpha = 0.22f - 0.10f * tabMorphClamped),
                                        shape = RoundedCornerShape(corner),
                                    )
                                    .clickable(enabled = !pureMode || chromeAlpha > 0.1f) {
                                        onChangeTab(if (activeTab == 0) 1 else 0)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (artwork != null) {
                                    Image(
                                        bitmap = artwork.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    FluentIcon(
                                        imageVector = FluentIcons.MusicNote,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size((42f - 23f * tabMorphClamped).dp),
                                    )
                                }
                            }
                        }
                    }

                    // SINGLE shared stationary bottom controls container: guarantees IDENTICAL height on Cover & Lyrics!
                    if (chromeAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .onSizeChanged { bottomControlsHeightPx = it.height }
                                .graphicsLayer {
                                    alpha = chromeAlpha
                                    translationY = bottomShiftPx * (1f - chromeAlpha)
                                    val s = 0.985f + 0.015f * chromeAlpha
                                    scaleX = s
                                    scaleY = s
                                }
                                .navigationBarsPadding()
                                .padding(start = 20.dp, end = 20.dp, top = 0.dp, bottom = 10.dp),
                        ) {
                            AlbumControlsHost(
                                state = state,
                                viewModel = viewModel,
                                pureMode = pureMode,
                                hazeState = playerHazeState,
                                tintSeed = seed,
                                whitePalette = whitePalette,
                                accentColor = playerAccent,
                                accentLightColor = playerAccentLight,
                                onAccentColor = onPlayerAccent,
                                bottomActions = bottomActions,
                                compact = false,
                                onAction = dispatchAction,
                            )
                        }
                    }

                    // Overlaid Portrait Top Bar (measured for exact lyric topObstructionPx!)
                    if (chromeAlpha > 0.01f) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .onSizeChanged { topBarHeightPx = it.height }
                                .graphicsLayer {
                                    alpha = chromeAlpha
                                    translationY = -topShiftPx * (1f - chromeAlpha)
                                }
                                .pullDownToDismiss(onPullDrag, onPullRelease)
                                .statusBarsPadding()
                                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .width(44.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.36f)),
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FluentSubtleIconButton(
                                    onClick = onDismiss,
                                    imageVector = FluentIcons.ChevronDown,
                                    contentDescription = "收起播放器",
                                    tint = Color.White.copy(alpha = whitePalette.primaryAlpha),
                                    containerColor = if (isAppleImmersive) Color.Transparent else Color.White.copy(alpha = 0.10f),
                                    size = 36.dp,
                                    iconSize = 19.dp,
                                )
                                if (!state.hidePlayerTabBar) {
                                    FluentPivotTabs(
                                        tabs = listOf("专辑", "歌词"),
                                        selectedIndex = activeTab,
                                        onSelect = {
                                            bumpPureTimer()
                                            onChangeTab(it)
                                        },
                                        modifier = Modifier.weight(1f),
                                        containerColor = if (isAppleImmersive) Color.Transparent else Color.White.copy(alpha = 0.10f),
                                        selectedTabColor = if (isAppleImmersive) Color.Transparent else Color.White.copy(alpha = 0.22f),
                                        borderColor = if (isAppleImmersive) Color.Transparent else Color.White.copy(alpha = 0.16f),
                                        activeTextColor = Color.White,
                                        inactiveTextColor = Color.White.copy(alpha = 0.62f),
                                        accentColor = if (isAppleImmersive) Color.White else playerAccent,
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                                TopRightActionButtons(
                                    actions = topRightActions,
                                    state = state,
                                    pureMode = pureMode,
                                    isAppleImmersive = isAppleImmersive,
                                    whitePalette = whitePalette,
                                    accentColor = playerAccent,
                                    accentLightColor = playerAccentLight,
                                    compact = topRightActions.size >= 2,
                                    onAction = dispatchAction,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Continuous pixel-exact shared-element Cover + Bloom + Title flying between MiniPlayer & NowPlaying
        val flyingArtworkRect = activeSourceArtwork
        if (hideMorphArtwork && flyingArtworkRect != null) {
            val fallbackSizePx = with(density) { minOf(containerW * 0.68f, containerH * 0.34f).toPx() }
            val fallbackLeft = (containerWPx - fallbackSizePx) * 0.5f
            val fallbackTop = with(density) { 128.dp.toPx() }
            val startCover = normalizeRootRectToLocal(
                left = flyingArtworkRect.left,
                top = flyingArtworkRect.top,
                right = flyingArtworkRect.right,
                bottom = flyingArtworkRect.bottom,
                containerOriginX = drawerOriginInRoot.x,
                containerOriginY = drawerOriginInRoot.y,
                cornerDp = FluentTheme.shapes.controlRadius.value,
            )
            val endCover = activeCoverLocalMorph ?: MorphRect(
                left = fallbackLeft,
                top = fallbackTop,
                width = fallbackSizePx,
                height = fallbackSizePx,
                cornerDp = 12f,
            )
            val flyingCover = meiloXContainerSyncedRect(
                startRect = startCover,
                endRect = endCover,
                startContainerTop = activeSourceContainer.top,
                endContainerTop = hostBounds.top,
                currentContainerTop = sheetFrame.container.top,
                progress = expandProgress,
            )
            val cornerDp = flyingCover.cornerDp.dp
            val flyingCoverW = with(density) { flyingCover.width.toDp() }
            val flyingCoverH = with(density) { flyingCover.height.toDp() }
            val flyingBorderColor = lerp(miniArtworkBorderColor, Color.White.copy(alpha = 0.22f), expandProgress.coerceIn(0f, 1f))
            val targetHasCoverBloom = !isSplit && (
                (state.playerLayoutStyle == PlayerLayoutStyle.CLASSIC_FLUENT && activeTab == 0) ||
                    state.playerLayoutStyle == PlayerLayoutStyle.MINIMAL_COVER
                )
            val bloomAlpha = if (targetHasCoverBloom) meiloXCoverBloomAlpha(expandProgress) else 0f

            // Unclipped outer wrapper so CoverArtworkBloom radiates smoothly outside the cover edges
            Box(
                modifier = Modifier
                    .offset { IntOffset(flyingCover.left.roundToInt(), flyingCover.top.roundToInt()) }
                    .size(width = flyingCoverW, height = flyingCoverH),
                contentAlignment = Alignment.Center,
            ) {
                CoverArtworkBloom(
                    bitmap = artwork,
                    seedColor = seed,
                    coverSize = minOf(flyingCoverW, flyingCoverH),
                    bloomAlpha = bloomAlpha,
                    haloPadding = 84.dp * expandProgress.coerceIn(0f, 1f),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .shadow(
                            elevation = (10f * expandProgress * (1f - bloomAlpha * 0.5f)).dp,
                            shape = RoundedCornerShape(cornerDp),
                            ambientColor = seed.copy(alpha = 0.36f),
                            spotColor = seed.copy(alpha = 0.36f),
                        )
                        .clip(RoundedCornerShape(cornerDp))
                        .then(if (artwork == null) Modifier.background(Color.White.copy(alpha = 0.12f)) else Modifier)
                        .border(1.dp, flyingBorderColor, RoundedCornerShape(cornerDp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (artwork != null) {
                        Image(
                            bitmap = artwork.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        FluentIcon(
                            imageVector = FluentIcons.MusicNote,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(minOf(flyingCoverW, flyingCoverH) * 0.38f),
                        )
                    }
                }
            }

            // Flying Title + Artist synced directly with Cover expansion (exact MiniPlayer subtitle parity at p = 0)
            val targetTitle = activeTitleLocalMorph
            val flyingTitleRect = activeSourceTitle
            if (flyingTitleRect != null && targetTitle != null && currentTrack != null) {
                val startTitle = normalizeRootRectToLocal(
                    left = flyingTitleRect.left,
                    top = flyingTitleRect.top,
                    right = flyingTitleRect.right,
                    bottom = flyingTitleRect.bottom,
                    containerOriginX = drawerOriginInRoot.x,
                    containerOriginY = drawerOriginInRoot.y,
                    cornerDp = 0f,
                )
                val flyingTitle = meiloXContainerSyncedRect(
                    startRect = startTitle,
                    endRect = targetTitle,
                    startContainerTop = activeSourceContainer.top,
                    endContainerTop = hostBounds.top,
                    currentContainerTop = sheetFrame.container.top,
                    progress = expandProgress,
                )
                val tSp = (14f + (activeTitleSp - 14f) * expandProgress).sp
                val aSp = (12f + (activeArtistSp - 12f) * expandProgress).sp
                val tColor = lerp(miniTitleColor, Color.White, expandProgress.coerceIn(0f, 1f))
                val aColor = lerp(miniSubtitleColor, Color.White.copy(alpha = 0.78f), expandProgress.coerceIn(0f, 1f))
                val sourceSuffixAlpha = meiloXMiniContentAlpha(expandProgress)
                Column(
                    modifier = Modifier
                        .offset { IntOffset(flyingTitle.left.roundToInt(), flyingTitle.top.roundToInt()) }
                        .width(with(density) { flyingTitle.width.toDp() }),
                    verticalArrangement = Arrangement.spacedBy((1f + expandProgress).dp),
                ) {
                    FluentText(
                        text = currentTrack.displayTitle,
                        style = FluentTheme.typography.bodyStrong.copy(fontSize = tSp),
                        color = tColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FluentText(
                            text = currentTrack.displayArtist,
                            style = FluentTheme.typography.caption.copy(fontSize = aSp),
                            color = aColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (sourceSuffixAlpha > 0.02f && state.lyricSourceLabel.isNotBlank()) {
                            FluentText(
                                text = " · ${state.lyricSourceLabel}",
                                style = FluentTheme.typography.caption.copy(fontSize = aSp),
                                color = aColor.copy(alpha = aColor.alpha * sourceSuffixAlpha),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        }
        }
    }
}

private fun Modifier.pullDownToDismiss(
    onDragDelta: (Float) -> Unit,
    onRelease: (velocityY: Float) -> Unit,
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        var acceptedDownward = false
        val dragChange = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
            if (over > 0f) {
                acceptedDownward = true
                change.consume()
                tracker.addPosition(change.uptimeMillis, change.position)
                onDragDelta(over)
            }
        }
        if (dragChange != null && acceptedDownward) {
            val finished = verticalDrag(dragChange.id) { change ->
                val dy = change.positionChange().y
                tracker.addPosition(change.uptimeMillis, change.position)
                change.consume()
                onDragDelta(dy)
            }
            if (finished) {
                onRelease(tracker.calculateVelocity().y)
            } else {
                onRelease(0f)
            }
        }
    }
}

@Composable
private fun TopRightActionButtons(
    actions: List<PlayerActionButton>,
    state: PlayerUiState,
    pureMode: Boolean,
    isAppleImmersive: Boolean,
    whitePalette: ImmersiveWhitePalette,
    accentColor: Color,
    accentLightColor: Color,
    compact: Boolean,
    onAction: (PlayerActionButton) -> Unit,
) {
    val btnSize = if (compact) 32.dp else 36.dp
    val iconSize = if (compact) 16.dp else 18.dp
    Row(
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEach { action ->
            val highlighted = (action == PlayerActionButton.PURE_MODE && pureMode) ||
                (action == PlayerActionButton.INCOGNITO && state.incognitoMode) ||
                (action == PlayerActionButton.REPEAT_MODE && state.queue.repeatMode != RepeatMode.LIST)
            val tint = if (isAppleImmersive) {
                Color.White.copy(alpha = if (highlighted) 1f else whitePalette.primaryAlpha)
            } else {
                if (highlighted) accentLightColor else Color.White
            }
            val bg = if (isAppleImmersive) {
                Color.Transparent
            } else {
                if (highlighted) accentColor.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f)
            }
            FluentSubtleIconButton(
                onClick = { onAction(action) },
                imageVector = actionIconFor(action, state),
                contentDescription = action.label,
                tint = tint,
                containerColor = bg,
                size = btnSize,
                iconSize = iconSize,
            )
        }
    }
}

@Composable
private fun TrackSwipeContainer(
    trackKey: String,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val maxOffsetPx = with(density) { 42.dp.toPx() }
    val thresholdPx = with(density) { 64.dp.toPx() }
    var rawDragX by remember(trackKey) { mutableFloatStateOf(0f) }
    val motionProfile = LocalMotionCurvePreset.current.profile()
    val animatedOffsetX by animateFloatAsState(
        targetValue = rawDragX,
        animationSpec = tween(durationMillis = motionProfile.standardDurationMs, easing = motionProfile.standard),
        label = "trackSwipeOffset",
    )
    val latestNext by rememberUpdatedState(onSwipeNext)
    val latestPrev by rememberUpdatedState(onSwipePrevious)

    Box(
        modifier = modifier
            .pointerInput(trackKey) {
                detectHorizontalDragGestures(
                    onDragStart = { rawDragX = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        rawDragX = (rawDragX + dragAmount * 0.7f).coerceIn(-maxOffsetPx, maxOffsetPx)
                    },
                    onDragEnd = {
                        when {
                            rawDragX <= -thresholdPx * 0.55f -> latestNext()
                            rawDragX >= thresholdPx * 0.55f -> latestPrev()
                        }
                        rawDragX = 0f
                    },
                    onDragCancel = { rawDragX = 0f },
                )
            }
            .graphicsLayer {
                translationX = animatedOffsetX
            },
    ) {
        content()
    }
}

@Composable
private fun LyricsDockHost(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    pureMode: Boolean,
    hazeState: HazeState,
    blurTarget: BlurTarget? = null,
    tintSeed: Color,
    whitePalette: ImmersiveWhitePalette,
    accentColor: Color,
    onAccentColor: Color,
    bottomActions: List<PlayerActionButton>,
    onAction: (PlayerActionButton) -> Unit,
) {
    val curvePreset = LocalMotionCurvePreset.current
    AnimatedContent(
        targetState = state.playerControlsStyle,
        transitionSpec = { fluentCrossfadeTransition(preset = curvePreset) },
        label = "lyricsControlsStyle",
    ) { style ->
        if (style == PlayerControlsStyle.MACOS_IMMERSIVE) {
            AppleImmersiveWhiteControls(
                state = state,
                viewModel = viewModel,
                pureMode = pureMode,
                hazeState = hazeState,
                tintSeed = tintSeed,
                palette = whitePalette,
                bottomActions = bottomActions,
                compact = true,
                showSourceLabel = true,
                onAction = onAction,
            )
        } else {
            LyricsDockControls(
                state = state,
                viewModel = viewModel,
                pureMode = pureMode,
                hazeState = hazeState,
                accentColor = accentColor,
                onAccentColor = onAccentColor,
                leftAction = bottomActions.getOrNull(0) ?: PlayerActionButton.QUEUE,
                rightAction = bottomActions.getOrNull(1) ?: PlayerActionButton.PURE_MODE,
                blurTarget = blurTarget,
                onAction = onAction,
            )
        }
    }
}

@Composable
private fun LyricsDockControls(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    pureMode: Boolean,
    hazeState: HazeState,
    accentColor: Color,
    onAccentColor: Color,
    leftAction: PlayerActionButton,
    rightAction: PlayerActionButton,
    blurTarget: BlurTarget? = null,
    onAction: (PlayerActionButton) -> Unit,
) {
    val onOpenQuality = LocalOpenQualitySheet.current
    val duration = state.durationMs.coerceAtLeast(1L)
    val leftHighlighted = (leftAction == PlayerActionButton.PURE_MODE && pureMode) ||
        (leftAction == PlayerActionButton.INCOGNITO && state.incognitoMode) ||
        (leftAction == PlayerActionButton.REPEAT_MODE && state.queue.repeatMode != RepeatMode.LIST)
    val rightHighlighted = (rightAction == PlayerActionButton.PURE_MODE && pureMode) ||
        (rightAction == PlayerActionButton.INCOGNITO && state.incognitoMode) ||
        (rightAction == PlayerActionButton.REPEAT_MODE && state.queue.repeatMode != RepeatMode.LIST)

    FluentAcrylicSurface(
        acrylicEnabled = state.acrylicEnabled,
        hazeState = hazeState,
        blurTarget = blurTarget,
        blurRadius = 28.dp,
        shape = RoundedCornerShape(FluentTheme.shapes.cardRadius),
        tintColor = Color(0xB8202020),
        borderColor = Color.White.copy(alpha = 0.12f),
        ambientColor = accentColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            FluentSlider(
                value = state.positionMs.toFloat().coerceIn(0f, duration.toFloat()),
                onValueChange = { viewModel.previewSeek(it.toLong()) },
                onValueChangeFinished = { viewModel.seekTo(it.toLong()) },
                valueRange = 0f..duration.toFloat(),
                trackColor = Color.White.copy(alpha = 0.24f),
                activeTrackColor = accentColor,
                thumbOuterColor = Color(0xFF28303D),
                thumbStrokeColor = Color.White.copy(alpha = 0.28f),
                animateRewind = true,
                trackKey = state.queue.currentTrack?.id,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FluentText(
                    text = formatTime(state.positionMs),
                    style = FluentTheme.typography.badge,
                    color = Color.White.copy(alpha = 0.72f),
                )
                FluentText(
                    text = resolvePlayerQualityLabel(state),
                    style = FluentTheme.typography.badge,
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onOpenQuality)
                        .padding(horizontal = 8.dp),
                )
                FluentText(
                    text = formatTime(state.durationMs),
                    style = FluentTheme.typography.badge,
                    color = Color.White.copy(alpha = 0.72f),
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FluentSubtleIconButton(
                    onClick = { onAction(leftAction) },
                    imageVector = actionIconFor(leftAction, state),
                    contentDescription = leftAction.label,
                    tint = if (leftHighlighted) accentColor else Color.White.copy(alpha = 0.85f),
                    size = 38.dp,
                    iconSize = 19.dp,
                )
                MeiloXSkipIconButton(
                    onClick = { viewModel.skipPrevious() },
                    imageVector = FluentIcons.SkipPrevious,
                    contentDescription = "上一首",
                    direction = -1,
                    tint = Color.White,
                    size = 42.dp,
                    iconSize = 22.dp,
                )
                FluentAccentButton(
                    onClick = { viewModel.togglePlayPause() },
                    accentColor = accentColor,
                    contentColor = onAccentColor,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(46.dp),
                ) {
                    AnimatedPlayPauseIcon(
                        isPlaying = state.isPlaying,
                        contentDescription = if (state.isPlaying) "暂停" else "播放",
                        tint = onAccentColor,
                        iconSize = 22.dp,
                    )
                }
                MeiloXSkipIconButton(
                    onClick = { viewModel.skipNext() },
                    imageVector = FluentIcons.SkipNext,
                    contentDescription = "下一首",
                    direction = 1,
                    tint = Color.White,
                    size = 42.dp,
                    iconSize = 22.dp,
                )
                FluentSubtleIconButton(
                    onClick = { onAction(rightAction) },
                    imageVector = actionIconFor(rightAction, state),
                    contentDescription = rightAction.label,
                    tint = if (rightHighlighted) accentColor else Color.White.copy(alpha = 0.85f),
                    size = 38.dp,
                    iconSize = 19.dp,
                )
            }
        }
    }
}

/**
 * Apple Music–inspired pure-white playback controls whose opacity adapts dynamically
 * to the perceived luminance of the artwork backdrop (`ImmersiveWhitePalette`).
 */
@Composable
private fun AppleImmersiveWhiteControls(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    pureMode: Boolean,
    hazeState: HazeState,
    blurTarget: BlurTarget? = null,
    tintSeed: Color,
    palette: ImmersiveWhitePalette,
    bottomActions: List<PlayerActionButton>,
    compact: Boolean,
    showSourceLabel: Boolean = false,
    onAction: (PlayerActionButton) -> Unit,
) {
    val onOpenQuality = LocalOpenQualitySheet.current
    val duration = state.durationMs.coerceAtLeast(1L)
    val playBtnSize = if (compact) 52.dp else 64.dp
    val skipBtnSize = if (compact) 42.dp else 48.dp

    val glassStyle = remember(palette.pillAlpha) {
        HazeStyle(
            backgroundColor = Color.Transparent,
            tints = listOf(HazeTint(Color.White.copy(alpha = palette.pillAlpha))),
            blurRadius = 22.dp,
            noiseFactor = 0.10f,
        )
    }
    val gradientStartColor = lerp(tintSeed, Color.White, 0.38f)
    val playFillBrush = Brush.verticalGradient(
        colors = listOf(
            gradientStartColor.copy(alpha = (palette.pillAlpha * 0.72f).coerceIn(0.10f, 0.36f)),
            Color.White.copy(alpha = (palette.pillAlpha + 0.18f).coerceAtMost(0.56f)),
        ),
    )
    val chipFillBrush = Brush.verticalGradient(
        colors = listOf(
            gradientStartColor.copy(alpha = (palette.pillAlpha * 0.56f).coerceIn(0.08f, 0.28f)),
            Color.White.copy(alpha = (palette.pillAlpha + 0.10f).coerceAtMost(0.42f)),
        ),
    )
    val chipActiveFillBrush = Brush.verticalGradient(
        colors = listOf(
            gradientStartColor.copy(alpha = (palette.pillAlpha + 0.08f).coerceAtMost(0.42f)),
            Color.White.copy(alpha = (palette.pillAlpha + 0.22f).coerceAtMost(0.58f)),
        ),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 0.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
    ) {
        // Apple Music expanding capsule scrubber (color gradients cleanly to luminous white)
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AppleImmersiveSlider(
                value = state.positionMs.toFloat().coerceIn(0f, duration.toFloat()),
                valueRange = 0f..duration.toFloat(),
                tintSeed = tintSeed,
                palette = palette,
                trackKey = state.queue.currentTrack?.id,
                onValueChange = { viewModel.previewSeek(it.toLong()) },
                onValueChangeFinished = { viewModel.seekTo(it.toLong()) },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FluentText(
                    text = formatTime(state.positionMs),
                    style = FluentTheme.typography.badge,
                    color = Color.White.copy(alpha = palette.secondaryAlpha),
                )
                FluentText(
                    text = resolvePlayerQualityLabel(state),
                    style = FluentTheme.typography.badge,
                    color = Color.White.copy(alpha = palette.secondaryAlpha * 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onOpenQuality)
                        .padding(horizontal = 8.dp),
                )
                FluentText(
                    text = formatTime(state.durationMs),
                    style = FluentTheme.typography.badge,
                    color = Color.White.copy(alpha = palette.secondaryAlpha),
                )
            }
        }

        // Pure white Apple Music transport controls row with luminance-driven gradient-to-white glass
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val repeatActive = state.queue.repeatMode != RepeatMode.LIST
            val repeatIcon = when (state.queue.repeatMode) {
                RepeatMode.ONE -> FluentIcons.RepeatOne
                RepeatMode.SHUFFLE -> FluentIcons.Shuffle
                else -> FluentIcons.RepeatAll
            }
            AppleWhiteGlassCircleButton(
                icon = repeatIcon,
                contentDescription = "播放模式",
                size = if (compact) 36.dp else 40.dp,
                iconSize = if (compact) 18.dp else 20.dp,
                highlighted = repeatActive,
                palette = palette,
                fillBrush = if (repeatActive) chipActiveFillBrush else chipFillBrush,
                hazeState = if (state.acrylicEnabled) hazeState else null,
                glassStyle = glassStyle,
                onClick = { viewModel.cycleRepeatMode() },
            )
            MeiloXSkipIconButton(
                onClick = { viewModel.skipPrevious() },
                imageVector = FluentIcons.SkipPrevious,
                contentDescription = "上一首",
                direction = -1,
                tint = Color.White.copy(alpha = palette.primaryAlpha),
                size = skipBtnSize,
                iconSize = if (compact) 28.dp else 32.dp,
            )
            // Luminous transparent Play / Pause button (no background fill, no border)
            val applePlayInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fluentPressSpringScale(applePlayInteraction, pressedScale = 0.88f)
                    .size(playBtnSize)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = applePlayInteraction,
                        indication = androidx.compose.foundation.LocalIndication.current,
                        onClick = { viewModel.togglePlayPause() },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedPlayPauseIcon(
                    isPlaying = state.isPlaying,
                    contentDescription = if (state.isPlaying) "暂停" else "播放",
                    tint = Color.White.copy(alpha = palette.primaryAlpha),
                    iconSize = if (compact) 30.dp else 36.dp,
                )
            }
            MeiloXSkipIconButton(
                onClick = { viewModel.skipNext() },
                imageVector = FluentIcons.SkipNext,
                contentDescription = "下一首",
                direction = 1,
                tint = Color.White.copy(alpha = palette.primaryAlpha),
                size = skipBtnSize,
                iconSize = if (compact) 28.dp else 32.dp,
            )
            Box(
                modifier = Modifier
                    .height(if (compact) 34.dp else 38.dp)
                    .clip(CircleShape)
                    .clickable {
                        val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
                        val idx = speeds.indexOfFirst { kotlin.math.abs(it - state.playbackSpeed) < 0.05f }
                        viewModel.setPlaybackSpeed(speeds[(idx + 1) % speeds.size])
                    }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                FluentText(
                    text = "${state.playbackSpeed}x",
                    style = FluentTheme.typography.badge,
                    color = Color.White.copy(alpha = palette.primaryAlpha),
                )
            }
        }

        // Transparent bottom quick-action items (highlighted with bright white + dot indicator)
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(bottom = if (compact) 0.dp else 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            bottomActions.forEach { action ->
                val highlighted = (action == PlayerActionButton.PURE_MODE && pureMode) ||
                    (action == PlayerActionButton.INCOGNITO && state.incognitoMode) ||
                    (action == PlayerActionButton.REPEAT_MODE && state.queue.repeatMode != RepeatMode.LIST)
                val label = if (action == PlayerActionButton.SPEED) "${state.playbackSpeed}x" else action.shortLabel
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onAction(action) }
                        .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    FluentIcon(
                        imageVector = actionIconFor(action, state),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = if (highlighted) 1f else palette.secondaryAlpha),
                        modifier = Modifier.size(13.dp),
                    )
                    FluentText(
                        text = label,
                        style = FluentTheme.typography.badge,
                        color = Color.White.copy(alpha = if (highlighted) 1f else palette.secondaryAlpha),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppleWhiteGlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    iconSize: Dp,
    highlighted: Boolean,
    palette: ImmersiveWhitePalette,
    fillBrush: Brush,
    hazeState: HazeState?,
    glassStyle: HazeStyle,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        FluentIcon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = if (highlighted) 1f else palette.secondaryAlpha),
            modifier = Modifier.size(iconSize),
        )
        if (highlighted) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

@Composable
private fun AppleImmersiveSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    tintSeed: Color,
    palette: ImmersiveWhitePalette,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    trackKey: Any? = null,
    modifier: Modifier = Modifier,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1f)
    val fraction = rememberAnimatedSliderFraction(
        value = value,
        valueRange = valueRange,
        isDragging = dragging,
        dragFraction = dragFraction,
        trackKey = trackKey,
        enabled = true,
    )
    val animatedTint by animateColorAsState(
        targetValue = tintSeed,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "appleSliderTint",
    )
    val motionProfile = LocalMotionCurvePreset.current.profile()
    val trackHeight by animateDpAsState(
        targetValue = if (dragging) 8.dp else 5.dp,
        animationSpec = tween(durationMillis = motionProfile.standardDurationMs, easing = motionProfile.standard),
        label = "appleSliderHeight",
    )
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinish by rememberUpdatedState(onValueChangeFinished)

    val trackBrush = Brush.horizontalGradient(
        colors = listOf(
            Color.White.copy(alpha = (palette.trackAlpha * 0.65f).coerceIn(0.08f, 0.35f)),
            Color.White.copy(alpha = (palette.trackAlpha * 1.18f).coerceIn(0.16f, 0.48f)),
        ),
    )
    val fillBrush = Brush.horizontalGradient(
        colors = listOf(
            lerp(animatedTint, Color.White, 0.35f).copy(alpha = (palette.gradientStartAlpha + 0.35f).coerceIn(0.45f, 0.90f)),
            Color.White.copy(alpha = palette.gradientEndAlpha.coerceIn(0.75f, 1f)),
        ),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val target = valueRange.start + f * span
                    latestOnChange(target)
                    latestOnFinish(target)
                }
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        latestOnChange(valueRange.start + dragFraction * span)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        latestOnChange(valueRange.start + dragFraction * span)
                    },
                    onDragEnd = {
                        val target = valueRange.start + dragFraction * span
                        dragging = false
                        latestOnFinish(target)
                    },
                    onDragCancel = {
                        dragging = false
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(CircleShape)
                .background(trackBrush),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(fillBrush),
            )
        }
    }
}

@Composable
private fun TabletControlsPane(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    pureMode: Boolean,
    hazeState: HazeState,
    blurTarget: BlurTarget? = null,
    tintSeed: Color,
    whitePalette: ImmersiveWhitePalette,
    accentColor: Color,
    accentLightColor: Color,
    onAccentColor: Color,
    bottomActions: List<PlayerActionButton>,
    onAction: (PlayerActionButton) -> Unit,
    onOpenArtist: () -> Unit = {},
    onOpenAlbum: () -> Unit = {},
    hideCoverForMorph: Boolean = false,
    onCoverBoundsChanged: ((Rect, Float) -> Unit)? = null,
) {
    val curvePreset = LocalMotionCurvePreset.current
    val motionProfile = curvePreset.profile()
    val isAppleImmersive = state.playerControlsStyle == PlayerControlsStyle.MACOS_IMMERSIVE
    val artScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1f else 0.88f,
        animationSpec = motionProfile.bounceSpring(visibilityThreshold = 0.002f),
        label = "tabletArtScale",
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val coverSize = minOf(maxWidth * 0.74f, maxHeight * 0.46f).coerceIn(140.dp, 320.dp)
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.55f))
            TrackSwipeContainer(
                trackKey = state.queue.currentTrack?.id ?: "",
                onSwipeNext = { viewModel.skipNext() },
                onSwipePrevious = { viewModel.skipPrevious() },
            ) {
                Box(
                    modifier = Modifier
                        .size(coverSize)
                        .onGloballyPositioned { coords ->
                            onCoverBoundsChanged?.invoke(coords.boundsInRoot(), 12f)
                        }
                        .graphicsLayer {
                            alpha = if (hideCoverForMorph) 0f else 1f
                            scaleX = artScale
                            scaleY = artScale
                        }
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = state.artworkBitmap,
                        transitionSpec = { fluentCrossfadeTransition(preset = curvePreset) },
                        label = "tabletArtworkSwap",
                    ) { bmp ->
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "专辑封面（左右滑切歌）",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                FluentIcon(
                                    imageVector = FluentIcons.Album,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.68f),
                                    modifier = Modifier.size(72.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            TrackMetaBlock(
                state = state,
                isAppleImmersive = isAppleImmersive,
                whitePalette = whitePalette,
                accentColor = accentColor,
                accentLightColor = accentLightColor,
                titleRightActions = emptyList(),
                onAction = onAction,
                onOpenArtist = onOpenArtist,
                onOpenAlbum = onOpenAlbum,
                compact = false,
            )
            Spacer(Modifier.weight(0.45f))
            AlbumControlsHost(
                state = state,
                viewModel = viewModel,
                pureMode = pureMode,
                hazeState = hazeState,
                tintSeed = tintSeed,
                whitePalette = whitePalette,
                accentColor = accentColor,
                accentLightColor = accentLightColor,
                onAccentColor = onAccentColor,
                bottomActions = bottomActions,
                compact = false,
                onAction = onAction,
            )
        }
    }
}

@Composable
private fun PhoneLandscapeControlsPane(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    pureMode: Boolean,
    hazeState: HazeState,
    blurTarget: BlurTarget? = null,
    tintSeed: Color,
    whitePalette: ImmersiveWhitePalette,
    accentColor: Color,
    accentLightColor: Color,
    onAccentColor: Color,
    bottomActions: List<PlayerActionButton>,
    onAction: (PlayerActionButton) -> Unit,
    onOpenArtist: () -> Unit = {},
    onOpenAlbum: () -> Unit = {},
    hideCoverForMorph: Boolean = false,
    onCoverBoundsChanged: ((Rect, Float) -> Unit)? = null,
) {
    val curvePreset = LocalMotionCurvePreset.current
    val motionProfile = curvePreset.profile()
    val isAppleImmersive = state.playerControlsStyle == PlayerControlsStyle.MACOS_IMMERSIVE
    val artScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1f else 0.88f,
        animationSpec = motionProfile.bounceSpring(visibilityThreshold = 0.002f),
        label = "landscapeArtScale",
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Spacer(Modifier.weight(0.25f))
        TrackSwipeContainer(
            trackKey = state.queue.currentTrack?.id ?: "",
            onSwipeNext = { viewModel.skipNext() },
            onSwipePrevious = { viewModel.skipPrevious() },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .onGloballyPositioned { coords ->
                            onCoverBoundsChanged?.invoke(coords.boundsInRoot(), 10f)
                        }
                        .graphicsLayer {
                            alpha = if (hideCoverForMorph) 0f else 1f
                            scaleX = artScale
                            scaleY = artScale
                        }
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = state.artworkBitmap,
                        transitionSpec = { fluentCrossfadeTransition(preset = curvePreset) },
                        label = "landscapeArtworkSwap",
                    ) { bmp ->
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "专辑封面（左右滑切歌）",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                FluentIcon(
                                    imageVector = FluentIcons.Album,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.68f),
                                    modifier = Modifier.size(40.dp),
                                )
                            }
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    TrackMetaBlock(
                        state = state,
                        isAppleImmersive = isAppleImmersive,
                        whitePalette = whitePalette,
                        accentColor = accentColor,
                        accentLightColor = accentLightColor,
                        titleRightActions = emptyList(),
                        onAction = onAction,
                        onOpenArtist = onOpenArtist,
                        onOpenAlbum = onOpenAlbum,
                        compact = true,
                    )
                }
            }
        }
        Spacer(Modifier.weight(0.25f))
        AlbumControlsHost(
            state = state,
            viewModel = viewModel,
            pureMode = pureMode,
            hazeState = hazeState,
            tintSeed = tintSeed,
            whitePalette = whitePalette,
            accentColor = accentColor,
            accentLightColor = accentLightColor,
            onAccentColor = onAccentColor,
            bottomActions = bottomActions,
            compact = true,
            onAction = onAction,
        )
    }
}

@Composable
private fun AlbumViewBody(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    pureMode: Boolean,
    topReserveDp: Dp,
    bottomReserveDp: Dp,
    accentColor: Color,
    accentLightColor: Color,
    titleRightActions: List<PlayerActionButton>,
    onAction: (PlayerActionButton) -> Unit,
    onOpenArtist: () -> Unit = {},
    onOpenAlbum: () -> Unit = {},
    onPullDrag: (Float) -> Unit,
    onPullRelease: (Float) -> Unit,
    onArtworkTap: () -> Unit,
) {
    val curvePreset = LocalMotionCurvePreset.current
    val motionProfile = curvePreset.profile()
    val isAppleImmersive = state.playerControlsStyle == PlayerControlsStyle.MACOS_IMMERSIVE
    val seed = state.artworkSeedColor ?: accentColor
    val whitePalette = remember(seed) {
        computeImmersiveWhitePalette((seed.luminance() * 0.45f + 0.08f).coerceIn(0.05f, 0.72f))
    }
    val artScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1f else 0.88f,
        animationSpec = motionProfile.bounceSpring(visibilityThreshold = 0.002f),
        label = "fluentArtScale",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pullDownToDismiss(onPullDrag, onPullRelease),
    ) {
        val maxCoverByHeight = ((maxHeight - topReserveDp - bottomReserveDp) * 0.62f).coerceAtLeast(150.dp)
        val coverSize = minOf(maxWidth * 0.80f, maxCoverByHeight)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 24.dp, end = 24.dp, top = topReserveDp + 8.dp, bottom = bottomReserveDp + 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.55f))

            CoverSwipeCarousel(
                trackKey = state.queue.currentTrack?.id ?: "",
                currentBitmap = state.artworkBitmap,
                prevBitmap = state.prevArtworkBitmap,
                nextBitmap = state.nextArtworkBitmap,
                seedColor = seed,
                coverSize = coverSize,
                cornerRadius = 12.dp,
                borderColor = Color.White.copy(alpha = 0.22f),
                artScale = artScale,
                canSkip = state.queue.items.size > 1,
                onSwipeNext = { viewModel.skipNext() },
                onSwipePrevious = { viewModel.skipPrevious() },
                onTap = onArtworkTap,
                isFavorited = state.queue.currentTrack?.ncmSongId?.let { it in state.activeFavoriteSongIds } == true,
                onDoubleTap = { viewModel.toggleCurrentTrackFavoriteFromCover() },
                swipeBlurEnabled = state.coverSwipeBlurEnabled,
            )

            Spacer(Modifier.height(22.dp))
            TrackMetaBlock(
                state = state,
                isAppleImmersive = isAppleImmersive,
                whitePalette = whitePalette,
                accentColor = accentColor,
                accentLightColor = accentLightColor,
                titleRightActions = titleRightActions,
                onAction = onAction,
                onOpenArtist = onOpenArtist,
                onOpenAlbum = onOpenAlbum,
                compact = false,
            )
            Spacer(Modifier.weight(0.45f))
        }
    }
}

@Composable
private fun AlbumControlsHost(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    pureMode: Boolean,
    hazeState: HazeState,
    blurTarget: BlurTarget? = null,
    tintSeed: Color,
    whitePalette: ImmersiveWhitePalette,
    accentColor: Color,
    accentLightColor: Color,
    onAccentColor: Color,
    bottomActions: List<PlayerActionButton>,
    compact: Boolean,
    onAction: (PlayerActionButton) -> Unit,
) {
    val curvePreset = LocalMotionCurvePreset.current
    AnimatedContent(
        targetState = state.playerControlsStyle,
        transitionSpec = { fluentCrossfadeTransition(preset = curvePreset) },
        label = "albumControlsStyle",
    ) { style ->
        if (style == PlayerControlsStyle.MACOS_IMMERSIVE) {
            AppleImmersiveWhiteControls(
                state = state,
                viewModel = viewModel,
                pureMode = pureMode,
                hazeState = hazeState,
                tintSeed = tintSeed,
                palette = whitePalette,
                bottomActions = bottomActions,
                compact = compact,
                onAction = onAction,
            )
        } else {
            TransportAndQuickActions(
                state = state,
                viewModel = viewModel,
                pureMode = pureMode,
                accentColor = accentColor,
                accentLightColor = accentLightColor,
                onAccentColor = onAccentColor,
                bottomActions = bottomActions,
                compact = compact,
                onAction = onAction,
            )
        }
    }
}

@Composable
private fun TrackMetaBlock(
    state: PlayerUiState,
    isAppleImmersive: Boolean,
    whitePalette: ImmersiveWhitePalette,
    accentColor: Color,
    accentLightColor: Color,
    titleRightActions: List<PlayerActionButton>,
    onAction: (PlayerActionButton) -> Unit,
    onOpenArtist: () -> Unit = {},
    onOpenAlbum: () -> Unit = {},
    compact: Boolean,
    titleSizeOverride: TextUnit = TextUnit.Unspecified,
    artistSizeOverride: TextUnit = TextUnit.Unspecified,
    hideAlbumAndBadges: Boolean = false,
) {
    val currentTrack = state.queue.currentTrack
    val titleStyle = (if (compact) FluentTheme.typography.title else FluentTheme.typography.titleLarge).let {
        if (titleSizeOverride != TextUnit.Unspecified) it.copy(fontSize = titleSizeOverride) else it
    }
    val artistStyle = (if (compact) FluentTheme.typography.caption else FluentTheme.typography.subtitle).let {
        if (artistSizeOverride != TextUnit.Unspecified) it.copy(fontSize = artistSizeOverride) else it
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AnimatedContent(
                targetState = currentTrack?.id ?: "",
                transitionSpec = {
                    (fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 3 }) togetherWith
                        (fadeOut(tween(140)) + slideOutVertically(tween(160)) { -it / 3 })
                },
                modifier = Modifier.weight(1f),
                label = "trackMetaSwap",
            ) { _ ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 3.dp),
                ) {
                    FadingMarqueeText(
                        text = currentTrack?.displayTitle ?: "未选择曲目",
                        style = titleStyle,
                        color = Color.White,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FluentText(
                            text = currentTrack?.displayArtist ?: "请从曲库导入音频",
                            style = artistStyle,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(enabled = currentTrack != null) { onOpenArtist() },
                        )
                        if (!hideAlbumAndBadges && currentTrack != null && currentTrack.metadata.album.isNotBlank()) {
                            FluentText(
                                text = " — ",
                                style = artistStyle,
                                color = Color.White.copy(alpha = 0.50f),
                            )
                            FluentText(
                                text = currentTrack.metadata.album,
                                style = artistStyle,
                                color = Color.White.copy(alpha = 0.68f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable { onOpenAlbum() },
                            )
                        }
                    }
                }
            }
            if (titleRightActions.isNotEmpty()) {
                TitleRightActionButtons(
                    actions = titleRightActions,
                    state = state,
                    pureMode = false,
                    whitePalette = whitePalette,
                    accentLightColor = accentLightColor,
                    compact = compact,
                    onAction = onAction,
                )
            }
        }
        if (!hideAlbumAndBadges && (state.incognitoMode || state.ncmFmModeActive)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (state.ncmFmModeActive) {
                    FluentBadge(
                        text = "私人 FM · 跳过",
                        containerColor = accentColor.copy(alpha = 0.28f),
                        contentColor = accentLightColor,
                    )
                }
                if (state.incognitoMode) {
                    FluentBadge(
                        text = "无痕",
                        containerColor = accentColor.copy(alpha = 0.28f),
                        contentColor = accentLightColor,
                    )
                }
            }
        }
    }
}

private fun resolvePlayerQualityLabel(state: PlayerUiState): String {
    val track = state.queue.currentTrack ?: return ""
    val fmt = track.metadata.containerFormat.trim()
    return when {
        fmt.startsWith("离线") -> fmt
        track.ncmSongId != null -> "${state.ncmAudioQuality.label}音质"
        fmt.isNotBlank() -> {
            val sr = track.metadata.sampleRateHz
            if (sr > 0) "${fmt.uppercase().take(8)} · ${sr / 1000.0} kHz".replace(".0 ", " ")
            else fmt.uppercase().take(8)
        }
        else -> "本地音频"
    }
}

private enum class PureChromeMode {
    HIDDEN,
    VISIBLE_FULL,
    PEEK_SCROLL,
}

@Composable
internal fun TitleRightActionButtons(
    actions: List<PlayerActionButton>,
    state: PlayerUiState,
    pureMode: Boolean,
    whitePalette: ImmersiveWhitePalette,
    accentLightColor: Color,
    compact: Boolean,
    onAction: (PlayerActionButton) -> Unit,
) {
    val currentNcmId = state.queue.currentTrack?.ncmSongId
    val isFav = currentNcmId != null && currentNcmId in state.activeFavoriteSongIds
    val btnSize = if (compact) 34.dp else 38.dp
    val iconSize = if (compact) 18.dp else 20.dp
    val haptic = LocalHapticFeedback.current
    val heartBounce = remember { Animatable(1f) }
    var lastFavState by remember(currentNcmId) { mutableStateOf(isFav) }
    LaunchedEffect(isFav, currentNcmId) {
        if (isFav != lastFavState) {
            if (isFav) {
                haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
                heartBounce.snapTo(1f)
                heartBounce.animateTo(
                    targetValue = MeiloXMotionConstants.FavoritePeakScale,
                    animationSpec = tween(durationMillis = MeiloXMotionConstants.FavoriteGrowMs),
                )
                heartBounce.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = MeiloXMotionConstants.FavoriteSettleDamping,
                        stiffness = MeiloXMotionConstants.FavoriteSettleStiffness,
                        visibilityThreshold = 0.005f,
                    ),
                )
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.ToggleOff)
            }
        }
        lastFavState = isFav
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        actions.forEach { action ->
            if (action == PlayerActionButton.FAVORITE && currentNcmId == null) return@forEach
            val tint = when {
                action == PlayerActionButton.FAVORITE && isFav -> Color(0xFFFF6B81)
                action == PlayerActionButton.PURE_MODE && pureMode -> accentLightColor
                action == PlayerActionButton.SLEEP_TIMER && (state.sleepTimerRemainingMs > 0L || state.sleepTimerStopAfterCurrent) -> accentLightColor
                action == PlayerActionButton.VIPER_DSP && state.viperConfig.masterEnabled -> accentLightColor
                else -> Color.White.copy(alpha = whitePalette.primaryAlpha * 0.90f)
            }
            val iconMod = if (action == PlayerActionButton.FAVORITE) {
                Modifier.graphicsLayer {
                    scaleX = heartBounce.value
                    scaleY = heartBounce.value
                }
            } else Modifier
            FluentSubtleIconButton(
                onClick = { onAction(action) },
                imageVector = actionIconFor(action, state),
                contentDescription = action.label,
                tint = tint,
                containerColor = Color.Transparent,
                size = btnSize,
                iconSize = iconSize,
                modifier = iconMod,
            )
        }
    }
}

@Composable
private fun TransportAndQuickActions(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    pureMode: Boolean,
    accentColor: Color,
    accentLightColor: Color,
    onAccentColor: Color,
    bottomActions: List<PlayerActionButton>,
    compact: Boolean,
    onAction: (PlayerActionButton) -> Unit,
) {
    val onOpenQuality = LocalOpenQualitySheet.current
    val duration = state.durationMs.coerceAtLeast(1L)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            FluentSlider(
                value = state.positionMs.toFloat().coerceIn(0f, duration.toFloat()),
                onValueChange = { viewModel.previewSeek(it.toLong()) },
                onValueChangeFinished = { viewModel.seekTo(it.toLong()) },
                valueRange = 0f..duration.toFloat(),
                trackColor = Color.White.copy(alpha = 0.24f),
                activeTrackColor = accentColor,
                thumbOuterColor = Color(0xFF28303D),
                thumbStrokeColor = Color.White.copy(alpha = 0.30f),
                animateRewind = true,
                trackKey = state.queue.currentTrack?.id,
                modifier = if (compact) Modifier.height(26.dp) else Modifier,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FluentText(
                    text = formatTime(state.positionMs),
                    style = if (compact) FluentTheme.typography.badge else FluentTheme.typography.caption,
                    color = Color.White.copy(alpha = 0.72f),
                )
                FluentText(
                    text = resolvePlayerQualityLabel(state),
                    style = FluentTheme.typography.badge,
                    color = Color.White.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onOpenQuality)
                        .padding(horizontal = 8.dp),
                )
                FluentText(
                    text = formatTime(state.durationMs),
                    style = if (compact) FluentTheme.typography.badge else FluentTheme.typography.caption,
                    color = Color.White.copy(alpha = 0.72f),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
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
                tint = if (repeatActive) accentColor else Color.White.copy(alpha = 0.76f),
                size = if (compact) 36.dp else 44.dp,
                iconSize = if (compact) 18.dp else 20.dp,
            )
            MeiloXSkipIconButton(
                onClick = { viewModel.skipPrevious() },
                imageVector = FluentIcons.SkipPrevious,
                contentDescription = "上一首",
                direction = -1,
                tint = Color.White,
                containerColor = Color.White.copy(alpha = 0.10f),
                size = if (compact) 40.dp else 48.dp,
                iconSize = if (compact) 20.dp else 24.dp,
                shape = RoundedCornerShape(FluentTheme.shapes.controlRadius),
            )
            FluentAccentButton(
                onClick = { viewModel.togglePlayPause() },
                accentColor = accentColor,
                contentColor = onAccentColor,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(if (compact) 48.dp else 62.dp),
            ) {
                AnimatedPlayPauseIcon(
                    isPlaying = state.isPlaying,
                    contentDescription = if (state.isPlaying) "暂停" else "播放",
                    tint = onAccentColor,
                    iconSize = if (compact) 22.dp else 28.dp,
                )
            }
            MeiloXSkipIconButton(
                onClick = { viewModel.skipNext() },
                imageVector = FluentIcons.SkipNext,
                contentDescription = "下一首",
                direction = 1,
                tint = Color.White,
                containerColor = Color.White.copy(alpha = 0.10f),
                size = if (compact) 40.dp else 48.dp,
                iconSize = if (compact) 20.dp else 24.dp,
                shape = RoundedCornerShape(FluentTheme.shapes.controlRadius),
            )
            FluentStandardButton(
                onClick = {
                    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
                    val idx = speeds.indexOfFirst { kotlin.math.abs(it - state.playbackSpeed) < 0.05f }
                    viewModel.setPlaybackSpeed(speeds[(idx + 1) % speeds.size])
                },
                backgroundColor = Color.White.copy(alpha = 0.10f),
                borderColor = Color.White.copy(alpha = 0.20f),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = if (compact) 4.dp else 6.dp),
            ) {
                FluentText(
                    text = "${state.playbackSpeed}x",
                    style = FluentTheme.typography.badge,
                    color = Color.White,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = if (compact) 2.dp else 8.dp),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        ) {
            bottomActions.forEach { action ->
                val highlighted = (action == PlayerActionButton.PURE_MODE && pureMode) ||
                    (action == PlayerActionButton.INCOGNITO && state.incognitoMode) ||
                    (action == PlayerActionButton.REPEAT_MODE && state.queue.repeatMode != RepeatMode.LIST)
                val label = if (action == PlayerActionButton.SPEED) "${state.playbackSpeed}x" else action.shortLabel
                QuickActionChip(
                    label = label,
                    icon = actionIconFor(action, state),
                    highlighted = highlighted,
                    accentColor = accentColor,
                    accentLightColor = accentLightColor,
                    compact = compact,
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(action) },
                )
            }
        }
    }
}

private fun actionIconFor(action: PlayerActionButton, state: PlayerUiState): ImageVector = when (action) {
    PlayerActionButton.QUEUE -> FluentIcons.Queue
    PlayerActionButton.ONLINE_LYRICS -> FluentIcons.Search
    PlayerActionButton.AUDIO_TAGS -> FluentIcons.Info
    PlayerActionButton.IMPORT_LYRICS -> FluentIcons.FolderOpen
    PlayerActionButton.PURE_MODE -> FluentIcons.Lyrics
    PlayerActionButton.INCOGNITO -> FluentIcons.Info
    PlayerActionButton.REPEAT_MODE -> when (state.queue.repeatMode) {
        RepeatMode.ONE -> FluentIcons.RepeatOne
        RepeatMode.SHUFFLE -> FluentIcons.Shuffle
        else -> FluentIcons.RepeatAll
    }
    PlayerActionButton.SPEED -> FluentIcons.Speed
    PlayerActionButton.EMBEDDED_LYRICS -> FluentIcons.Sparkles
    PlayerActionButton.FAVORITE -> {
        val id = state.queue.currentTrack?.ncmSongId
        if (id != null && id in state.activeFavoriteSongIds) FluentIcons.HeartFilled else FluentIcons.Heart
    }
    PlayerActionButton.COMMENTS -> FluentIcons.Comment
    PlayerActionButton.SONG_WIKI -> FluentIcons.Info
    PlayerActionButton.DOWNLOAD -> FluentIcons.ArrowDown
    PlayerActionButton.SLEEP_TIMER -> FluentIcons.Timer
    PlayerActionButton.VIPER_DSP -> FluentIcons.Equalizer
    PlayerActionButton.MORE -> FluentIcons.MoreHorizontal
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    highlighted: Boolean,
    accentColor: Color,
    accentLightColor: Color,
    compact: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    FluentStandardButton(
        onClick = onClick,
        modifier = modifier,
        backgroundColor = if (highlighted) accentColor.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.09f),
        borderColor = if (highlighted) accentColor.copy(alpha = 0.56f) else Color.White.copy(alpha = 0.16f),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = if (compact) 6.dp else 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            FluentIcon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) accentLightColor else Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(12.dp),
            )
            FluentText(
                text = label,
                style = FluentTheme.typography.badge,
                color = if (highlighted) accentLightColor else Color.White.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
