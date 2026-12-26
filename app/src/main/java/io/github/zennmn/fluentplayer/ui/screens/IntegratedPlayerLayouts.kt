package io.github.zennmn.fluentplayer.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import io.github.zennmn.fluentplayer.PlayerUiState
import io.github.zennmn.fluentplayer.PlayerViewModel
import io.github.zennmn.fluentplayer.core.PlayerActionButton
import io.github.zennmn.fluentplayer.core.RepeatMode
import io.github.zennmn.fluentplayer.formatTime
import io.github.zennmn.fluentplayer.ui.components.CoverSwipeCarousel
import io.github.zennmn.fluentplayer.ui.components.FadingMarqueeText
import io.github.zennmn.fluentplayer.ui.components.FluentBadge
import io.github.zennmn.fluentplayer.ui.components.FluentIcon
import io.github.zennmn.fluentplayer.ui.components.FluentSubtleIconButton
import io.github.zennmn.fluentplayer.ui.components.FluentText
import io.github.zennmn.fluentplayer.ui.components.ImmersiveWhitePalette
import io.github.zennmn.fluentplayer.ui.components.LocalMotionCurvePreset
import io.github.zennmn.fluentplayer.ui.components.LyricsSurface
import io.github.zennmn.fluentplayer.ui.components.PlayerLayoutStyle
import io.github.zennmn.fluentplayer.ui.components.fluentCrossfadeTransition
import io.github.zennmn.fluentplayer.ui.components.profile
import io.github.zennmn.fluentplayer.ui.components.rememberAnimatedSliderFraction
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import io.github.zennmn.lyrickt.LyricTypography

/**
 * Shared portrait player layouts matching Reference Image 2 (Lyrics Integrated) and
 * Reference Image 3 (Minimal Large Cover), with strictly transparent controls and
 * identical bottom transport height across both modes.
 */
@Composable
fun IntegratedPortraitPlayerBody(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    layoutStyle: PlayerLayoutStyle,
    hazeState: HazeState,
    darkBase: Color,
    seedColor: Color,
    effectiveBackdropLuminance: Float = 0.25f,
    whitePalette: ImmersiveWhitePalette,
    accentColor: Color,
    pureMode: Boolean = false,
    chromeAlpha: Float = 1f,
    titleRightActions: List<PlayerActionButton> = emptyList(),
    onAction: (PlayerActionButton) -> Unit = {},
    onSingleTapInPure: () -> Unit = {},
    onUserScrollLyrics: (Boolean) -> Unit = {},
    onSwitchLayout: (PlayerLayoutStyle) -> Unit,
    onDismiss: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenOnlineLyrics: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenQuality: () -> Unit = onOpenTags,
    onOpenMore: () -> Unit,
    onOpenViper: () -> Unit,
    onOpenSleepTimer: () -> Unit = {},
    onOpenArtist: () -> Unit = {},
    onOpenAlbum: () -> Unit = {},
    onImportLyrics: () -> Unit,
    onCopyLyricLine: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val curvePreset = LocalMotionCurvePreset.current
    val motionProfile = curvePreset.profile()
    val density = LocalDensity.current
    val currentTrack = state.queue.currentTrack
    val currentNcmId = currentTrack?.ncmSongId
    val isFav = currentNcmId != null && currentNcmId in state.activeFavoriteSongIds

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

    var topBarHeightPx by remember { mutableIntStateOf(with(density) { 48.dp.roundToPx() }) }
    var bottomDockHeightPx by remember { mutableIntStateOf(with(density) { 184.dp.roundToPx() }) }
    var songInfoHeightPx by remember { mutableIntStateOf(with(density) { 64.dp.roundToPx() }) }
    val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topShadowFeatherDp = 24.dp
    val bottomShadowFeatherDp = 28.dp
    val topBarHeightDp = with(density) { topBarHeightPx.toDp() }
    val bottomDockHeightDp = with(density) { bottomDockHeightPx.toDp() }
    val songInfoHeightDp = with(density) { songInfoHeightPx.toDp() }
    val topShadowHeightDp = maxOf(topBarHeightDp, statusBarTopDp + 48.dp) + topShadowFeatherDp
    val bottomShadowHeightDp = bottomDockHeightDp + songInfoHeightDp + bottomShadowFeatherDp
    val qualityLabel = remember(currentTrack, state.ncmAudioQuality) {
        val fmt = currentTrack?.metadata?.containerFormat.orEmpty()
        when {
            currentTrack?.ncmSongId != null -> "${state.ncmAudioQuality.label}音质"
            fmt.isNotBlank() -> fmt.uppercase()
            else -> "本地音频"
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Layer 1: Upper-middle content area switching cleanly between Image 2 (Lyrics) and Image 3 (Cover)
        // When Pure Mode hides chrome, lyrics extend full-bleed from status bar to bottom screen edge!
        AnimatedContent(
            targetState = layoutStyle,
            transitionSpec = { fluentCrossfadeTransition(preset = curvePreset) },
            modifier = Modifier.fillMaxSize(),
            label = "integratedStyleSwap",
        ) { style ->
            if (style == PlayerLayoutStyle.LYRICS_INTEGRATED) {
                val effectiveTopObsPx = topBarHeightPx * chromeAlpha
                val effectiveBotObsPx = (bottomDockHeightPx + songInfoHeightPx).toFloat() * chromeAlpha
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
                    topInsetPx = effectiveTopObsPx.toInt(),
                    topObstructionPx = effectiveTopObsPx,
                    bottomObstructionPx = effectiveBotObsPx,
                    focusCenterRatio = state.lyricFocusCenterRatio,
                    typography = lyricTypography,
                    fontWeight = state.lyricFontWeight,
                    blurRadiusOffsetPx = state.lyricBlurOffsetPx,
                    lyricOffsetMs = state.lyricOffsetMs,
                    acrylicEnabled = state.acrylicEnabled,
                    acrylicEdgeColor = darkBase,
                    lyricBlendMode = state.lyricBlendMode,
                    blendSeedColor = seedColor,
                    backdropLuminance = effectiveBackdropLuminance,
                    hazeState = hazeState,
                    onSingleTapLyrics = {
                        if (pureMode) onSingleTapInPure()
                        else onSwitchLayout(PlayerLayoutStyle.MINIMAL_COVER)
                    },
                    onUserScrollLyrics = onUserScrollLyrics,
                    onCopyLyricLine = onCopyLyricLine,
                    onSearchOnlineLyrics = onOpenOnlineLyrics,
                    onImportLyrics = onImportLyrics,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                )
            } else {
                // Image 3: Minimal large centered cover aligned strictly to the top & bottom shadow bounds
                val artScale by animateFloatAsState(
                    targetValue = if (state.isPlaying) 1f else 0.94f,
                    animationSpec = tween(durationMillis = motionProfile.enterDurationMs, easing = motionProfile.enterSpatial),
                    label = "minimalCoverScale",
                )
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = 24.dp,
                            end = 24.dp,
                            top = topBarHeightDp + 12.dp,
                            bottom = bottomDockHeightDp + songInfoHeightDp + 12.dp,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    val size = minOf(maxWidth, maxHeight * 0.92f).coerceAtLeast(140.dp)
                    CoverSwipeCarousel(
                        trackKey = currentTrack?.id ?: "",
                        currentBitmap = state.artworkBitmap,
                        prevBitmap = state.prevArtworkBitmap,
                        nextBitmap = state.nextArtworkBitmap,
                        seedColor = seedColor,
                        coverSize = size,
                        cornerRadius = 14.dp,
                        borderColor = Color.White.copy(alpha = 0.22f),
                        artScale = artScale,
                        canSkip = state.queue.items.size > 1,
                        onSwipeNext = { viewModel.skipNext() },
                        onSwipePrevious = { viewModel.skipPrevious() },
                        onTap = {
                            if (pureMode) onSingleTapInPure()
                            else onSwitchLayout(PlayerLayoutStyle.LYRICS_INTEGRATED)
                        },
                        isFavorited = isFav,
                        onDoubleTap = { viewModel.toggleCurrentTrackFavoriteFromCover() },
                        swipeBlurEnabled = state.coverSwipeBlurEnabled,
                    )
                }
            }
        }

        // Layer 2: Unified top & bottom gradient shadows behind controls and metadata (aligned across Styles 2 & 3)
        if (chromeAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(topShadowHeightDp)
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to darkBase.copy(alpha = 0.78f * chromeAlpha),
                                0.58f to darkBase.copy(alpha = 0.42f * chromeAlpha),
                                1.0f to Color.Transparent,
                            ),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(bottomShadowHeightDp)
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.22f to darkBase.copy(alpha = 0.42f * chromeAlpha),
                                0.56f to darkBase.copy(alpha = 0.76f * chromeAlpha),
                                1.0f to darkBase.copy(alpha = 0.92f * chromeAlpha),
                            ),
                        ),
                    ),
            )
        }

        // Layer 3: Song metadata row resting cleanly on top of the bottom shadow
        if (chromeAlpha > 0.01f) {
            if (layoutStyle == PlayerLayoutStyle.LYRICS_INTEGRATED) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = bottomDockHeightDp)
                        .onSizeChanged { songInfoHeightPx = it.height }
                        .graphicsLayer { alpha = chromeAlpha }
                        .padding(horizontal = 22.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable { onSwitchLayout(PlayerLayoutStyle.MINIMAL_COVER) },
                        contentAlignment = Alignment.Center,
                    ) {
                        val bmp = state.artworkBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "封面",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            FluentIcon(
                                imageVector = FluentIcons.MusicNote,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSwitchLayout(PlayerLayoutStyle.MINIMAL_COVER) },
                    ) {
                        FadingMarqueeText(
                            text = currentTrack?.displayTitle ?: "未选择曲目",
                            style = FluentTheme.typography.title,
                            color = Color.White.copy(alpha = whitePalette.primaryAlpha),
                        )
                        FluentText(
                            text = currentTrack?.displayArtist ?: "请导入音频",
                            style = FluentTheme.typography.caption,
                            color = Color.White.copy(alpha = whitePalette.secondaryAlpha),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(enabled = currentTrack != null) { onOpenArtist() },
                        )
                    }
                    TitleRightActionButtons(
                        actions = titleRightActions,
                        state = state,
                        pureMode = pureMode,
                        whitePalette = whitePalette,
                        accentLightColor = accentColor,
                        compact = true,
                        onAction = onAction,
                    )
                }
            } else {
                // Bottom metadata row (duplicate quality badge removed; kept only below progress bar!)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = bottomDockHeightDp)
                        .onSizeChanged { songInfoHeightPx = it.height }
                        .graphicsLayer { alpha = chromeAlpha }
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FadingMarqueeText(
                            text = currentTrack?.displayTitle ?: "未选择曲目",
                            style = FluentTheme.typography.titleLarge,
                            color = Color.White.copy(alpha = whitePalette.primaryAlpha),
                        )
                        FluentText(
                            text = currentTrack?.displayArtist ?: "请导入音频",
                            style = FluentTheme.typography.subtitle,
                            color = Color.White.copy(alpha = whitePalette.secondaryAlpha),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(enabled = currentTrack != null) { onOpenArtist() },
                        )
                    }
                    TitleRightActionButtons(
                        actions = titleRightActions,
                        state = state,
                        pureMode = pureMode,
                        whitePalette = whitePalette,
                        accentLightColor = accentColor,
                        compact = false,
                        onAction = onAction,
                    )
                }
            }
        }

        // Minimal transparent top bar (includes statusBarsPadding so shadow flows seamlessly from y=0)
        if (chromeAlpha > 0.01f) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .onSizeChanged { topBarHeightPx = it.height }
                    .graphicsLayer { alpha = chromeAlpha }
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FluentSubtleIconButton(
                    onClick = onDismiss,
                    imageVector = FluentIcons.ChevronDown,
                    contentDescription = "收起播放器",
                    tint = Color.White.copy(alpha = whitePalette.primaryAlpha * 0.92f),
                    containerColor = Color.Transparent,
                    size = 38.dp,
                    iconSize = 20.dp,
                )
                FluentText(
                    text = if (layoutStyle == PlayerLayoutStyle.LYRICS_INTEGRATED) {
                        currentTrack?.metadata?.album?.ifBlank { currentTrack.displayTitle } ?: "歌词"
                    } else "歌曲",
                    style = FluentTheme.typography.bodyStrong,
                    color = Color.White.copy(alpha = whitePalette.secondaryAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                )
                FluentSubtleIconButton(
                    onClick = {
                        val target = if (layoutStyle == PlayerLayoutStyle.LYRICS_INTEGRATED) {
                            PlayerLayoutStyle.MINIMAL_COVER
                        } else PlayerLayoutStyle.LYRICS_INTEGRATED
                        onSwitchLayout(target)
                    },
                    imageVector = if (layoutStyle == PlayerLayoutStyle.LYRICS_INTEGRATED) FluentIcons.Album else FluentIcons.Lyrics,
                    contentDescription = if (layoutStyle == PlayerLayoutStyle.LYRICS_INTEGRATED) "切换封面" else "切换歌词",
                    tint = Color.White.copy(alpha = whitePalette.primaryAlpha * 0.88f),
                    containerColor = Color.Transparent,
                    size = 38.dp,
                    iconSize = 19.dp,
                )
            }
        }

        // Shared transparent bottom transport dock (EXACT SAME HEIGHT for Image 2 & Image 3!)
        val duration = state.durationMs.coerceAtLeast(1L)
        val repeatIcon = when (state.queue.repeatMode) {
            RepeatMode.ONE -> FluentIcons.RepeatOne
            RepeatMode.SHUFFLE -> FluentIcons.Shuffle
            else -> FluentIcons.RepeatAll
        }
        val repeatActive = state.queue.repeatMode != RepeatMode.LIST

        if (chromeAlpha > 0.01f) Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { bottomDockHeightPx = it.height }
                .graphicsLayer { alpha = chromeAlpha }
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                MinimalWhiteDotSlider(
                    value = state.positionMs.toFloat().coerceIn(0f, duration.toFloat()),
                    valueRange = 0f..duration.toFloat(),
                    tintSeed = seedColor,
                    palette = whitePalette,
                    trackKey = currentTrack?.id,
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
                        color = Color.White.copy(alpha = whitePalette.secondaryAlpha),
                    )
                    FluentText(
                        text = qualityLabel,
                        style = FluentTheme.typography.badge,
                        color = Color.White.copy(alpha = whitePalette.secondaryAlpha * 0.85f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onOpenQuality)
                            .padding(horizontal = 6.dp),
                    )
                    FluentText(
                        text = formatTime(state.durationMs),
                        style = FluentTheme.typography.badge,
                        color = Color.White.copy(alpha = whitePalette.secondaryAlpha),
                    )
                }
            }

            // 5-button transparent transport row (matches Image 2 & 3)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FluentSubtleIconButton(
                    onClick = { viewModel.cycleRepeatMode() },
                    imageVector = repeatIcon,
                    contentDescription = "播放模式",
                    tint = Color.White.copy(alpha = if (repeatActive) 1f else whitePalette.secondaryAlpha),
                    containerColor = Color.Transparent,
                    size = 44.dp,
                    iconSize = 22.dp,
                )
                FluentSubtleIconButton(
                    onClick = { viewModel.skipPrevious() },
                    imageVector = FluentIcons.SkipPrevious,
                    contentDescription = "上一首",
                    tint = Color.White.copy(alpha = whitePalette.primaryAlpha),
                    containerColor = Color.Transparent,
                    size = 48.dp,
                    iconSize = 28.dp,
                )
                FluentSubtleIconButton(
                    onClick = { viewModel.togglePlayPause() },
                    imageVector = if (state.isPlaying) FluentIcons.Pause else FluentIcons.Play,
                    contentDescription = if (state.isPlaying) "暂停" else "播放",
                    tint = Color.White.copy(alpha = whitePalette.primaryAlpha),
                    containerColor = Color.Transparent,
                    size = 58.dp,
                    iconSize = 36.dp,
                )
                FluentSubtleIconButton(
                    onClick = { viewModel.skipNext() },
                    imageVector = FluentIcons.SkipNext,
                    contentDescription = "下一首",
                    tint = Color.White.copy(alpha = whitePalette.primaryAlpha),
                    containerColor = Color.Transparent,
                    size = 48.dp,
                    iconSize = 28.dp,
                )
                FluentSubtleIconButton(
                    onClick = onOpenQueue,
                    imageVector = FluentIcons.Queue,
                    contentDescription = "播放队列",
                    tint = Color.White.copy(alpha = whitePalette.secondaryAlpha),
                    containerColor = Color.Transparent,
                    size = 44.dp,
                    iconSize = 22.dp,
                )
            }

            // 4-icon bottom utility row (transparent, matches Image 2 & 3)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FluentSubtleIconButton(
                    onClick = onOpenViper,
                    imageVector = FluentIcons.Equalizer,
                    contentDescription = "ViPER4Android 调音",
                    tint = if (state.viperConfig.masterEnabled) Color.White else Color.White.copy(alpha = whitePalette.secondaryAlpha),
                    containerColor = Color.Transparent,
                    size = 40.dp,
                    iconSize = 19.dp,
                )
                FluentSubtleIconButton(
                    onClick = onOpenSleepTimer,
                    imageVector = FluentIcons.Timer,
                    contentDescription = "定时关闭",
                    tint = Color.White.copy(alpha = if (state.sleepTimerRemainingMs > 0L || state.sleepTimerStopAfterCurrent) 1f else whitePalette.secondaryAlpha),
                    containerColor = Color.Transparent,
                    size = 40.dp,
                    iconSize = 19.dp,
                )
                FluentSubtleIconButton(
                    onClick = onOpenTags,
                    imageVector = FluentIcons.Info,
                    contentDescription = "音频标签",
                    tint = Color.White.copy(alpha = whitePalette.secondaryAlpha),
                    containerColor = Color.Transparent,
                    size = 40.dp,
                    iconSize = 19.dp,
                )
                FluentSubtleIconButton(
                    onClick = onOpenMore,
                    imageVector = FluentIcons.MoreHorizontal,
                    contentDescription = "更多",
                    tint = Color.White.copy(alpha = whitePalette.secondaryAlpha),
                    containerColor = Color.Transparent,
                    size = 40.dp,
                    iconSize = 20.dp,
                )
            }
        }
    }
}

@Composable
private fun MinimalWhiteDotSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    tintSeed: Color,
    palette: ImmersiveWhitePalette,
    trackKey: Any? = null,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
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
        label = "minimalSliderTint",
    )
    val motionProfile = LocalMotionCurvePreset.current.profile()
    val barHeight by animateDpAsState(
        targetValue = if (dragging) 4.dp else 2.5.dp,
        animationSpec = tween(motionProfile.standardDurationMs, easing = motionProfile.standard),
        label = "minimalSliderHeight",
    )
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinish by rememberUpdatedState(onValueChangeFinished)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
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
                    onDragCancel = { dragging = false },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val totalWidth = maxWidth
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = palette.trackAlpha)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        lerp(animatedTint, Color.White, 0.72f).copy(alpha = palette.primaryAlpha),
                    ),
            )
        }
        val dotSize = if (dragging) 10.dp else 7.dp
        val xOffset = ((totalWidth - dotSize) * fraction).coerceAtLeast(0.dp)
        Box(
            modifier = Modifier
                .padding(start = xOffset)
                .size(dotSize)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = palette.primaryAlpha)),
        )
    }
}
