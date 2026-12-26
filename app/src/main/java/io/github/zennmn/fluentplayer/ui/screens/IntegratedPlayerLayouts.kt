package io.github.zennmn.fluentplayer.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import dev.chrisbanes.haze.HazeState
import io.github.zennmn.fluentplayer.PlayerUiState
import io.github.zennmn.fluentplayer.PlayerViewModel
import io.github.zennmn.fluentplayer.core.PlayerActionButton
import io.github.zennmn.fluentplayer.core.RepeatMode
import io.github.zennmn.fluentplayer.formatTime
import io.github.zennmn.fluentplayer.ui.components.AnimatedPlayPauseIcon
import io.github.zennmn.fluentplayer.ui.components.CoverSwipeCarousel
import io.github.zennmn.fluentplayer.ui.components.FadingMarqueeText
import io.github.zennmn.fluentplayer.ui.components.FluentBadge
import io.github.zennmn.fluentplayer.ui.components.FluentIcon
import io.github.zennmn.fluentplayer.ui.components.FluentSubtleIconButton
import io.github.zennmn.fluentplayer.ui.components.FluentText
import io.github.zennmn.fluentplayer.ui.components.ImmersiveWhitePalette
import io.github.zennmn.fluentplayer.ui.components.LocalMotionCurvePreset
import io.github.zennmn.fluentplayer.ui.components.LyricsSurface
import io.github.zennmn.fluentplayer.ui.components.MeiloXMotionConstants
import io.github.zennmn.fluentplayer.ui.components.MeiloXSkipIconButton
import io.github.zennmn.fluentplayer.ui.components.MorphRect
import io.github.zennmn.fluentplayer.ui.components.PlayerLayoutStyle
import io.github.zennmn.fluentplayer.ui.components.fluentCrossfadeTransition
import io.github.zennmn.fluentplayer.ui.components.fluentPressSpringScale
import io.github.zennmn.fluentplayer.ui.components.lerpMorphRect
import io.github.zennmn.fluentplayer.ui.components.meiloXArtworkVisualFrame
import io.github.zennmn.fluentplayer.ui.components.meiloXCoverPlaybackSpec
import io.github.zennmn.fluentplayer.ui.components.meiloXLyricMorphSpring
import io.github.zennmn.fluentplayer.ui.components.meiloXLyricsAlpha
import io.github.zennmn.fluentplayer.ui.components.meiloXLyricsTranslationY
import io.github.zennmn.fluentplayer.ui.components.meiloXSharedInfoOffset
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
    hideCoverForMorph: Boolean = false,
    onCoverBoundsChanged: ((Rect, Float) -> Unit)? = null,
    onCoverMorphChanged: ((MorphRect) -> Unit)? = null,
    onTitleMorphChanged: ((MorphRect, Float, Float) -> Unit)? = null,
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

    val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var topBarHeightPx by remember { mutableIntStateOf(with(density) { (statusBarTopDp + 50.dp).roundToPx() }) }
    var bottomDockHeightPx by remember { mutableIntStateOf(with(density) { (navBarBottomDp + 184.dp).roundToPx() }) }
    var songInfoHeightPx by remember { mutableIntStateOf(with(density) { 64.dp.roundToPx() }) }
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

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullW = maxWidth
        val fullH = maxHeight
        val fullWPx = with(density) { fullW.toPx() }
        val fullHPx = with(density) { fullH.toPx() }
        val styleMorph by animateFloatAsState(
            targetValue = if (layoutStyle == PlayerLayoutStyle.LYRICS_INTEGRATED) 1f else 0f,
            animationSpec = meiloXLyricMorphSpring(
                preset = curvePreset,
                visibilityThreshold = MeiloXMotionConstants.LyricMorphVisibilityThreshold,
            ),
            label = "integratedStyleMorph",
        )
        val styleMorphClamped = styleMorph.coerceIn(0f, 1f)
        val artScale by animateFloatAsState(
            targetValue = if (state.isPlaying) 1f else 0.88f,
            animationSpec = meiloXCoverPlaybackSpec(isPlaying = state.isPlaying, preset = curvePreset),
            label = "minimalCoverScale",
        )

        // Compute start (centered minimal cover) & end (bottom-left 46dp thumbnail) rects
        val coverAvailW = (fullW - 48.dp).coerceAtLeast(140.dp)
        val coverAvailH = (fullH - topBarHeightDp - bottomDockHeightDp - songInfoHeightDp - 24.dp).coerceAtLeast(140.dp)
        val bigCoverSize = minOf(coverAvailW, coverAvailH * 0.92f).coerceAtLeast(140.dp)
        val bigCoverPx = with(density) { bigCoverSize.toPx() }
        val topPadPx = with(density) { (topBarHeightDp + 12.dp).toPx() }
        val bottomReservePx = with(density) { (bottomDockHeightDp + songInfoHeightDp + 12.dp).toPx() }
        val minimalRect = MorphRect(
            left = (fullWPx - bigCoverPx) * 0.5f,
            top = topPadPx + ((fullHPx - topPadPx - bottomReservePx) - bigCoverPx) * 0.5f,
            width = bigCoverPx,
            height = bigCoverPx,
            cornerDp = 14f,
        )
        val thumbSizePx = with(density) { 46.dp.toPx() }
        val metaTopPx = fullHPx - with(density) { (bottomDockHeightDp + songInfoHeightDp).toPx() }
        val integratedRect = MorphRect(
            left = with(density) { 22.dp.toPx() },
            top = metaTopPx + (with(density) { songInfoHeightDp.toPx() } - thumbSizePx) * 0.5f,
            width = thumbSizePx,
            height = thumbSizePx,
            cornerDp = 8f,
        )
        val currentRect = lerpMorphRect(minimalRect, integratedRect, styleMorph)
        val visualScaleFactor = 1f - (1f - artScale) * (1f - styleMorphClamped)
        val visualCoverRect = meiloXArtworkVisualFrame(currentRect, visualScaleFactor)
        val albumInfoOrigin = Offset(
            x = with(density) { 24.dp.toPx() },
            y = metaTopPx + with(density) { 10.dp.toPx() },
        )
        val lyricsInfoOrigin = Offset(
            x = with(density) { 80.dp.toPx() },
            y = metaTopPx + with(density) { 10.dp.toPx() },
        )
        val infoOffset = meiloXSharedInfoOffset(albumInfoOrigin, lyricsInfoOrigin, styleMorph)
        val startPadDp = with(density) { infoOffset.x.toDp().value }.coerceAtLeast(0f)
        val endPadDp = 24f + (22f - 24f) * styleMorphClamped
        val titleSizeSpFloat = 22f + (16f - 22f) * styleMorphClamped
        val artistSizeSpFloat = 14f + (12f - 14f) * styleMorphClamped
        LaunchedEffect(visualCoverRect, fullWPx, infoOffset, endPadDp, titleSizeSpFloat, artistSizeSpFloat) {
            onCoverMorphChanged?.invoke(visualCoverRect)
            val mLeft = infoOffset.x
            val mRight = with(density) { (endPadDp + 44f).dp.toPx() }
            val mWidth = (fullWPx - mLeft - mRight).coerceAtLeast(100f)
            onTitleMorphChanged?.invoke(
                MorphRect(mLeft, infoOffset.y, mWidth, with(density) { 46.dp.toPx() }, 0f),
                titleSizeSpFloat,
                artistSizeSpFloat,
            )
        }

        // Layer 1: Lyrics surface smoothly glides up & fades in
        if (styleMorphClamped > 0.01f) {
            val effectiveTopObsPx = topBarHeightPx * chromeAlpha
            val effectiveBotObsPx = (bottomDockHeightPx + songInfoHeightPx).toFloat() * chromeAlpha
            val lyricAlpha = meiloXLyricsAlpha(styleMorphClamped)
            val lyricShiftY = meiloXLyricsTranslationY(styleMorph, with(density) { 28.dp.toPx() })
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
                    .padding(horizontal = 6.dp)
                    .graphicsLayer {
                        alpha = lyricAlpha
                        translationY = lyricShiftY
                    },
            )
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

        // Layer 3: Single unified song metadata row (ZERO if/else jump; smoothly shifts right for incoming cover)
        if (chromeAlpha > 0.01f) {
            val startPad = startPadDp.dp
            val endPad = endPadDp.dp
            val titleSizeSp = titleSizeSpFloat.sp
            val artistSizeSp = artistSizeSpFloat.sp
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = bottomDockHeightDp)
                    .onSizeChanged { songInfoHeightPx = it.height }
                    .graphicsLayer { alpha = chromeAlpha }
                    .padding(start = startPad, end = endPad, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = if (hideCoverForMorph) 0f else 1f }
                        .clickable {
                            if (layoutStyle == PlayerLayoutStyle.LYRICS_INTEGRATED) {
                                onSwitchLayout(PlayerLayoutStyle.MINIMAL_COVER)
                            }
                        },
                ) {
                    AnimatedContent(
                        targetState = currentTrack?.id ?: "",
                        transitionSpec = {
                            (fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 3 }) togetherWith
                                (fadeOut(tween(140)) + slideOutVertically(tween(160)) { -it / 3 })
                        },
                        label = "integratedMetaSwap",
                    ) { _ ->
                        Column {
                            FadingMarqueeText(
                                text = currentTrack?.displayTitle ?: "未选择曲目",
                                style = FluentTheme.typography.titleLarge.copy(fontSize = titleSizeSp),
                                color = Color.White.copy(alpha = whitePalette.primaryAlpha),
                            )
                            FluentText(
                                text = currentTrack?.displayArtist ?: "请导入音频",
                                style = FluentTheme.typography.subtitle.copy(fontSize = artistSizeSp),
                                color = Color.White.copy(alpha = whitePalette.secondaryAlpha),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable(enabled = currentTrack != null) { onOpenArtist() },
                            )
                        }
                    }
                }
                TitleRightActionButtons(
                    actions = titleRightActions,
                    state = state,
                    pureMode = pureMode,
                    whitePalette = whitePalette,
                    accentLightColor = accentColor,
                    compact = styleMorphClamped > 0.5f,
                    onAction = onAction,
                )
            }
        }

        // Layer 4: SINGLE shared artwork morphing seamlessly between centered Minimal Cover and bottom-left 46dp slot
        val artworkAlpha = (if (hideCoverForMorph) 0f else 1f) * (1f - styleMorphClamped + styleMorphClamped * chromeAlpha)
        if (layoutStyle == PlayerLayoutStyle.MINIMAL_COVER && styleMorphClamped < 0.04f) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(minimalRect.left.roundToInt(), minimalRect.top.roundToInt()) }
                    .size(bigCoverSize)
                    .onGloballyPositioned { coords ->
                        onCoverBoundsChanged?.invoke(coords.boundsInRoot(), 14f)
                    }
                    .graphicsLayer { alpha = if (hideCoverForMorph) 0f else 1f },
                contentAlignment = Alignment.Center,
            ) {
                CoverSwipeCarousel(
                    trackKey = currentTrack?.id ?: "",
                    currentBitmap = state.artworkBitmap,
                    prevBitmap = state.prevArtworkBitmap,
                    nextBitmap = state.nextArtworkBitmap,
                    seedColor = seedColor,
                    coverSize = bigCoverSize,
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
        } else if (artworkAlpha > 0.01f || hideCoverForMorph) {
            val scaleFactor = 1f - (1f - artScale) * (1f - styleMorphClamped)
            val corner = currentRect.cornerDp.dp
            Box(
                modifier = Modifier
                    .offset { IntOffset(currentRect.left.roundToInt(), currentRect.top.roundToInt()) }
                    .size(
                        width = with(density) { currentRect.width.toDp() },
                        height = with(density) { currentRect.height.toDp() },
                    )
                    .onGloballyPositioned { coords ->
                        onCoverBoundsChanged?.invoke(coords.boundsInRoot(), currentRect.cornerDp)
                    }
                    .graphicsLayer {
                        alpha = artworkAlpha
                        scaleX = scaleFactor
                        scaleY = scaleFactor
                    }
                    .shadow(
                        elevation = (16f * (1f - styleMorphClamped)).dp,
                        shape = RoundedCornerShape(corner),
                        ambientColor = seedColor.copy(alpha = 0.45f),
                        spotColor = seedColor.copy(alpha = 0.45f),
                    )
                    .clip(RoundedCornerShape(corner))
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(
                        width = (1f - 0.35f * styleMorphClamped).dp,
                        color = Color.White.copy(alpha = 0.22f - 0.08f * styleMorphClamped),
                        shape = RoundedCornerShape(corner),
                    )
                    .clickable(enabled = !pureMode || chromeAlpha > 0.1f) {
                        val target = if (layoutStyle == PlayerLayoutStyle.LYRICS_INTEGRATED) {
                            PlayerLayoutStyle.MINIMAL_COVER
                        } else PlayerLayoutStyle.LYRICS_INTEGRATED
                        onSwitchLayout(target)
                    },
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
                        modifier = Modifier.size((42f - 22f * styleMorphClamped).dp),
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
                MeiloXSkipIconButton(
                    onClick = { viewModel.skipPrevious() },
                    imageVector = FluentIcons.SkipPrevious,
                    contentDescription = "上一首",
                    direction = -1,
                    tint = Color.White.copy(alpha = whitePalette.primaryAlpha),
                    containerColor = Color.Transparent,
                    size = 48.dp,
                    iconSize = 28.dp,
                )
                val playInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fluentPressSpringScale(playInteraction, pressedScale = 0.88f)
                        .size(58.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = playInteraction,
                            indication = androidx.compose.foundation.LocalIndication.current,
                            onClick = { viewModel.togglePlayPause() },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedPlayPauseIcon(
                        isPlaying = state.isPlaying,
                        contentDescription = if (state.isPlaying) "暂停" else "播放",
                        tint = Color.White.copy(alpha = whitePalette.primaryAlpha),
                        iconSize = 36.dp,
                    )
                }
                MeiloXSkipIconButton(
                    onClick = { viewModel.skipNext() },
                    imageVector = FluentIcons.SkipNext,
                    contentDescription = "下一首",
                    direction = 1,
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
