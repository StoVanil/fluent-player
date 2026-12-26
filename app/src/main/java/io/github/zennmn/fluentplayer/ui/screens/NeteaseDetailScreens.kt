package io.github.zennmn.fluentplayer.ui.screens

import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import io.github.zennmn.fluentplayer.core.ArtworkImageLoader
import io.github.zennmn.fluentplayer.core.ncm.NcmAlbum
import io.github.zennmn.fluentplayer.core.ncm.NcmAlbumDetail
import io.github.zennmn.fluentplayer.core.ncm.NcmArtistDetail
import io.github.zennmn.fluentplayer.core.ncm.NcmPlaylist
import io.github.zennmn.fluentplayer.core.ncm.NcmSong
import io.github.zennmn.fluentplayer.core.ncm.NcmUserDetail
import io.github.zennmn.fluentplayer.formatTime
import io.github.zennmn.fluentplayer.ui.components.CardRevealOrigin
import io.github.zennmn.fluentplayer.ui.components.FluentAccentButton
import io.github.zennmn.fluentplayer.ui.components.FluentBadge
import io.github.zennmn.fluentplayer.ui.components.FluentCard
import io.github.zennmn.fluentplayer.ui.components.FluentExpanderRow
import io.github.zennmn.fluentplayer.ui.components.FluentIcon
import io.github.zennmn.fluentplayer.ui.components.FluentMicaBackground
import io.github.zennmn.fluentplayer.ui.components.FluentPivotTabs
import io.github.zennmn.fluentplayer.ui.components.FluentSettingsExpander
import io.github.zennmn.fluentplayer.ui.components.FluentStandardButton
import io.github.zennmn.fluentplayer.ui.components.FluentSubtleIconButton
import io.github.zennmn.fluentplayer.ui.components.FluentText
import io.github.zennmn.fluentplayer.ui.components.LocalMotionCurvePreset
import io.github.zennmn.fluentplayer.ui.components.computeXProfileHeaderMetrics
import io.github.zennmn.fluentplayer.ui.components.fluentCardReveal
import io.github.zennmn.fluentplayer.ui.components.profile
import io.github.zennmn.fluentplayer.ui.components.rememberListScrollVelocity
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class EntityShape { CIRCLE, ROUNDED_RECT }

/**
 * Full-screen About-page Hero scaffold shared by Artist, Album, and User pages.
 * - Extracts dynamic accent/theme color from the entity artwork.
 * - Tapping the hero/avatar smoothly morphs between Full-Bleed Hero background mode
 *   and NowPlaying-style Centered Showcase Card mode (circle for Artist/User, rect for Album).
 * - Scrolling up collapses the hero cleanly into a compact breadcrumb bar.
 * - Shows a Latest/Featured song card right below the Hero, followed by tabs + right-side
 *   Follow/Subscribe and Play All actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NcmEntityFullScreenScaffold(
    parentLabel: String,
    childLabel: String,
    title: String,
    subtitle: String,
    heroImageUrl: String,
    avatarUrl: String,
    entityShape: EntityShape,
    featuredSongLabel: String,
    featuredSong: NcmSong?,
    tabs: List<String>,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    isFollowed: Boolean,
    followLabel: String,
    followedLabel: String,
    onToggleFollow: () -> Unit,
    onPlayAll: () -> Unit,
    playAllEnabled: Boolean,
    onPlayFeaturedSong: (NcmSong) -> Unit,
    onBack: () -> Unit,
    colorSchemeModeIndex: Int = 0,
    previewBitmap: Bitmap? = null,
    initialShowcaseMode: Boolean = false,
    stickySubtitle: String = "",
    onRefresh: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    tabContent: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val inPreview = LocalInspectionMode.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var heroBitmap by remember(heroImageUrl, previewBitmap) { mutableStateOf(previewBitmap) }
    var avatarBitmap by remember(avatarUrl, previewBitmap) { mutableStateOf(previewBitmap) }
    var seedColor by remember(heroImageUrl, avatarUrl, previewBitmap) {
        mutableStateOf<Color?>(previewBitmap?.let { runCatching { extractArtworkSeedColor(it) }.getOrNull() })
    }

    LaunchedEffect(heroImageUrl, avatarUrl) {
        if (inPreview) return@LaunchedEffect
        val hBmp = heroImageUrl.takeIf { it.isNotBlank() }?.let {
            ArtworkImageLoader.load(context, it, lowRes = false)
        }
        val aBmp = if (avatarUrl == heroImageUrl) hBmp else avatarUrl.takeIf { it.isNotBlank() }?.let {
            ArtworkImageLoader.load(context, it, lowRes = false)
        }
        heroBitmap = hBmp ?: aBmp
        avatarBitmap = aBmp ?: hBmp
        val seedSource = hBmp ?: aBmp
        if (seedSource != null) {
            seedColor = withContext(Dispatchers.Default) {
                runCatching { extractArtworkSeedColor(seedSource) }.getOrNull()
            }
        }
    }

    var showcaseMode by remember(title, initialShowcaseMode) { mutableStateOf(initialShowcaseMode) }
    val listState = rememberLazyListState()
    val pullOffset = remember { Animatable(0f) }
    var isPullRefreshing by remember { mutableStateOf(false) }

    val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val baseBannerHeightDp = statusBarTopDp + 150.dp
    val stickyBarHeightDp = statusBarTopDp + 56.dp
    val avatarSizeDp = 82.dp
    val avatarOverlapDp = 34.dp
    val baseBannerHeightPx = with(density) { baseBannerHeightDp.toPx() }
    val stickyBarHeightPx = with(density) { stickyBarHeightDp.toPx() }
    val maxPullPx = with(density) { 160.dp.toPx() }
    val refreshThresholdPx = with(density) { 68.dp.toPx() }
    val postStickyBlurRangePx = with(density) { 120.dp.toPx() }
    val stickyTitleSlidePx = with(density) { 26.dp.toPx() }

    var headerItemHeightPx by remember { mutableFloatStateOf(baseBannerHeightPx + with(density) { 140.dp.toPx() }) }
    var mainTitleTopInItem0Px by remember {
        mutableFloatStateOf(baseBannerHeightPx + with(density) { 62.dp.toPx() })
    }
    var mainTitleHeightPx by remember { mutableFloatStateOf(with(density) { 32.dp.toPx() }) }

    val nestedScrollConnection = remember(listState, maxPullPx, refreshThresholdPx, onRefresh) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (pullOffset.value > 0f && available.y < 0f) {
                    val consumedY = maxOf(available.y, -pullOffset.value)
                    val next = (pullOffset.value + consumedY).coerceIn(0f, maxPullPx)
                    scope.launch { pullOffset.snapTo(next) }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (
                    source == NestedScrollSource.UserInput &&
                    available.y > 0f &&
                    listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0
                ) {
                    val resistance = 1f - (pullOffset.value / (maxPullPx * 1.45f)).coerceIn(0f, 0.72f)
                    val next = (pullOffset.value + available.y * 0.58f * resistance).coerceIn(0f, maxPullPx)
                    scope.launch { pullOffset.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullOffset.value > 0f) {
                    val shouldRefresh = pullOffset.value >= refreshThresholdPx
                    if (shouldRefresh) {
                        isPullRefreshing = true
                        onRefresh?.invoke()
                        delay(420L)
                        isPullRefreshing = false
                    }
                    pullOffset.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                    )
                    return Velocity(0f, available.y)
                }
                return Velocity.Zero
            }
        }
    }

    val scrollOffsetPx = if (listState.firstVisibleItemIndex > 0) {
        headerItemHeightPx + 1000f
    } else {
        listState.firstVisibleItemScrollOffset.toFloat()
    }
    val bannerCollapseRangePx = (baseBannerHeightPx - stickyBarHeightPx).coerceAtLeast(1f)
    val titleHandoffStartPx = (mainTitleTopInItem0Px - stickyBarHeightPx).coerceAtLeast(bannerCollapseRangePx * 0.85f)
    val titleHandoffEndPx = titleHandoffStartPx + mainTitleHeightPx.coerceAtLeast(with(density) { 28.dp.toPx() })
    val metrics = computeXProfileHeaderMetrics(
        scrollOffsetPx = scrollOffsetPx,
        pullOffsetPx = pullOffset.value,
        baseBannerHeightPx = baseBannerHeightPx,
        stickyBarHeightPx = stickyBarHeightPx,
        maxPullPx = maxPullPx,
        refreshThresholdPx = refreshThresholdPx,
        postStickyBlurRangePx = postStickyBlurRangePx,
        titleHandoffStartPx = titleHandoffStartPx,
        titleHandoffEndPx = titleHandoffEndPx,
        stickyTitleSlidePx = stickyTitleSlidePx,
    )

    val infiniteTransition = rememberInfiniteTransition(label = "xProfilePullSpin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(720, easing = LinearEasing), RepeatMode.Restart),
        label = "xProfilePullSpinAngle",
    )

    FluentTheme(
        colorSchemeModeIndex = colorSchemeModeIndex,
        artworkSeedColor = seedColor,
        useArtworkColor = seedColor != null,
        micaTintEnabled = true,
    ) {
        val colors = FluentTheme.colors
        val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val resolvedAccent = seedColor ?: colors.accent
        val heroBitmapDisplay = heroBitmap ?: avatarBitmap
        val showcaseBitmapDisplay = avatarBitmap ?: heroBitmap
        val avShape = if (entityShape == EntityShape.CIRCLE) CircleShape else RoundedCornerShape(16.dp)

        FluentMicaBackground(
            modifier = modifier
                .fillMaxSize()
                .nestedScroll(nestedScrollConnection),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Layer 1 / 2b: Banner (stretches on pull-down, locks sticky at bar height, flips Z-index ABOVE avatar at sticky edge)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(with(density) { metrics.bannerHeightPx.toDp() })
                        .zIndex(if (metrics.isBannerOnTop) 2f else 0.5f)
                        .graphicsLayer { translationY = metrics.bannerOffsetYPx }
                        .clipToBounds(),
                ) {
                    val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && metrics.bannerBlurDp > 0.35f) {
                        Modifier.blur(metrics.bannerBlurDp.dp, BlurredEdgeTreatment.Rectangle)
                    } else Modifier

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = metrics.bannerScale
                                scaleY = metrics.bannerScale
                                transformOrigin = TransformOrigin(0.5f, 0f)
                            }
                            .then(blurMod)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        lerp(Color(0xFF1A2232), resolvedAccent, 0.62f),
                                        lerp(Color(0xFF0E1420), resolvedAccent, 0.28f),
                                    ),
                                ),
                            ),
                    ) {
                        if (heroBitmapDisplay != null) {
                            Image(
                                bitmap = heroBitmapDisplay.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    // Dynamic dark scrim guaranteeing foreground legibility on pull-down & post-sticky scroll
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Color.Black.copy(
                                    alpha = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                                        (metrics.bannerScrimAlpha + (metrics.bannerBlurDp / 20f) * 0.22f).coerceIn(0f, 0.85f)
                                    } else {
                                        metrics.bannerScrimAlpha
                                    },
                                ),
                            ),
                    )
                }

                // Layer 2a: Scrollable profile body (zIndex = 1f -> above banner before sticky, behind banner after sticky!)
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(1f),
                    contentPadding = PaddingValues(bottom = navBottomPad + 28.dp),
                ) {
                    item(key = "entity_x_profile_header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coords ->
                                    headerItemHeightPx = coords.size.height.toFloat()
                                },
                        ) {
                            // Clear window revealing the stretched/scrolling Banner behind
                            Spacer(
                                Modifier.height(
                                    (baseBannerHeightDp - avatarOverlapDp) +
                                        with(density) { pullOffset.value.toDp() },
                                ),
                            )

                            // Avatar + Right-side action buttons row (X iOS layout)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                // Solid Mica backing starting just below the overlap midline so body text stays crisp
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(avatarSizeDp - avatarOverlapDp)
                                        .background(colors.micaBase),
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    // Overlapping circular/rounded-rect avatar anchored at bottom-left, shrinking 1.0 -> 0.65
                                    Box(
                                        modifier = Modifier
                                            .size(avatarSizeDp)
                                            .graphicsLayer {
                                                scaleX = metrics.avatarScale
                                                scaleY = metrics.avatarScale
                                                transformOrigin = TransformOrigin(0f, 1f)
                                            }
                                            .shadow(8.dp, avShape)
                                            .clip(avShape)
                                            .background(colors.accentContainer)
                                            .border(4.dp, colors.micaBase, avShape)
                                            .clickable { showcaseMode = true },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (showcaseBitmapDisplay != null) {
                                            Image(
                                                bitmap = showcaseBitmapDisplay.asImageBitmap(),
                                                contentDescription = "点击查看封面大图",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            FluentIcon(
                                                imageVector = if (entityShape == EntityShape.CIRCLE) FluentIcons.MusicNote else FluentIcons.Album,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(34.dp),
                                            )
                                        }
                                    }

                                    Spacer(Modifier.weight(1f))

                                    Row(
                                        modifier = Modifier.padding(bottom = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        FluentStandardButton(
                                            onClick = onToggleFollow,
                                            backgroundColor = if (isFollowed) colors.accentContainer else colors.controlFill,
                                            borderColor = if (isFollowed) colors.accent.copy(alpha = 0.5f) else colors.controlStroke,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                FluentIcon(
                                                    imageVector = if (isFollowed) FluentIcons.HeartFilled else FluentIcons.Heart,
                                                    contentDescription = null,
                                                    tint = if (isFollowed) colors.accent else colors.textPrimary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                FluentText(
                                                    text = if (isFollowed) followedLabel else followLabel,
                                                    style = FluentTheme.typography.caption,
                                                    color = if (isFollowed) colors.accent else colors.textPrimary,
                                                )
                                            }
                                        }
                                        FluentAccentButton(
                                            onClick = onPlayAll,
                                            enabled = playAllEnabled,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                FluentIcon(
                                                    imageVector = FluentIcons.Play,
                                                    contentDescription = null,
                                                    tint = colors.onAccent,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                                FluentText("播放全部", style = FluentTheme.typography.caption, color = colors.onAccent)
                                            }
                                        }
                                    }
                                }
                            }

                            // Main profile title & subtitle block (solid mica backing, measured for exact handoff)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.micaBase)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                FluentText(
                                    text = title,
                                    style = FluentTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 24.sp),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.onGloballyPositioned { coords ->
                                        mainTitleTopInItem0Px = coords.positionInParent().y +
                                            with(density) { (baseBannerHeightDp - avatarOverlapDp + avatarSizeDp + 10.dp).toPx() }
                                        mainTitleHeightPx = coords.size.height.toFloat()
                                    },
                                )
                                if (subtitle.isNotBlank()) {
                                    FluentText(
                                        text = subtitle,
                                        style = FluentTheme.typography.caption,
                                        color = colors.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    // Latest / Featured Song Card directly below profile info
                    if (featuredSong != null) {
                        item(key = "featured_song") {
                            FluentCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                onClick = { onPlayFeaturedSong(featuredSong) },
                                contentPadding = PaddingValues(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    NcmArtworkThumbnail(
                                        url = featuredSong.artworkUrl,
                                        size = 52.dp,
                                        cornerRadius = 8.dp,
                                        lowRes = false,
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        FluentBadge(featuredSongLabel)
                                        FluentText(
                                            text = featuredSong.name,
                                            style = FluentTheme.typography.bodyStrong,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        FluentText(
                                            text = listOfNotNull(
                                                featuredSong.artists.takeIf { it.isNotBlank() },
                                                featuredSong.album.takeIf { it.isNotBlank() },
                                            ).joinToString(" · "),
                                            style = FluentTheme.typography.caption,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(colors.accent),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        FluentIcon(
                                            imageVector = FluentIcons.Play,
                                            contentDescription = "播放",
                                            tint = colors.onAccent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Tabs row
                    item(key = "tabs_and_actions") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            FluentPivotTabs(
                                tabs = tabs,
                                selectedIndex = selectedTab,
                                onSelect = onSelectTab,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    tabContent()
                }

                // Layer 3: ALWAYS-ON-TOP fixed floating top bar (zIndex = 3f)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .zIndex(3f)
                        .statusBarsPadding()
                        .height(56.dp)
                        .padding(horizontal = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Fixed circular dark translucent Back button
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.44f), CircleShape)
                                .clickable(onClick = onBack),
                            contentAlignment = Alignment.Center,
                        ) {
                            FluentIcon(
                                imageVector = FluentIcons.ArrowLeft,
                                contentDescription = "返回",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        // Sticky compact title (slides up from bottom edge in lockstep with body title disappearing)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clipToBounds(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (metrics.titleHandoffProgress > 0.01f) {
                                Column(
                                    modifier = Modifier.graphicsLayer {
                                        alpha = metrics.titleHandoffProgress
                                        translationY = metrics.stickyTitleTranslationYPx
                                    },
                                ) {
                                    FluentText(
                                        text = title,
                                        style = FluentTheme.typography.bodyStrong.copy(fontSize = 15.5.sp, fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val subLine = stickySubtitle.ifBlank { subtitle }
                                    if (subLine.isNotBlank()) {
                                        FluentText(
                                            text = subLine,
                                            style = FluentTheme.typography.badge.copy(fontSize = 11.sp),
                                            color = Color.White.copy(alpha = 0.80f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        // Fixed circular dark translucent Right action button
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.44f), CircleShape)
                                .clickable(enabled = playAllEnabled, onClick = onPlayAll),
                            contentAlignment = Alignment.Center,
                        ) {
                            FluentIcon(
                                imageVector = FluentIcons.Play,
                                contentDescription = "播放全部",
                                tint = Color.White.copy(alpha = if (playAllEnabled) 1f else 0.45f),
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }

                    // Pull-down centered circular loading indicator pill
                    val spinnerAlpha = if (isPullRefreshing) 1f else metrics.pullIndicatorAlpha
                    if (spinnerAlpha > 0.02f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(34.dp)
                                .graphicsLayer { alpha = spinnerAlpha }
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.56f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            val drawAngle = if (isPullRefreshing || metrics.pullIndicatorSpinning) spinAngle else spinnerAlpha * 240f
                            Canvas(modifier = Modifier.size(18.dp)) {
                                drawArc(
                                    color = Color.White.copy(alpha = 0.28f),
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                                    size = Size(size.width, size.height),
                                )
                                drawArc(
                                    color = Color.White,
                                    startAngle = drawAngle,
                                    sweepAngle = 110f,
                                    useCenter = false,
                                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                                    size = Size(size.width, size.height),
                                )
                            }
                        }
                    }
                }

                // Optional centered card preview lightbox when tapping the avatar
                AnimatedVisibility(
                    visible = showcaseMode,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier.zIndex(4f),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.78f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { showcaseMode = false },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(230.dp)
                                    .shadow(24.dp, avShape)
                                    .clip(avShape)
                                    .background(colors.accentContainer)
                                    .border(2.dp, Color.White.copy(alpha = 0.4f), avShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (showcaseBitmapDisplay != null) {
                                    Image(
                                        bitmap = showcaseBitmapDisplay.asImageBitmap(),
                                        contentDescription = title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    FluentIcon(
                                        imageVector = if (entityShape == EntityShape.CIRCLE) FluentIcons.MusicNote else FluentIcons.Album,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(64.dp),
                                    )
                                }
                            }
                            FluentText(
                                text = title,
                                style = FluentTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                                color = Color.White,
                            )
                            FluentBadge(
                                text = "点击任意处关闭",
                                containerColor = Color.White.copy(alpha = 0.16f),
                                contentColor = Color.White.copy(alpha = 0.90f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ArtistDetailScreen(
    detail: NcmArtistDetail,
    favoriteIds: Set<Long>,
    cardRevealOrigin: CardRevealOrigin,
    onBack: () -> Unit,
    onToggleFollow: () -> Unit,
    onPlaySongs: (List<NcmSong>, Int) -> Unit,
    onPlayNext: (NcmSong) -> Unit,
    onToggleFavorite: (NcmSong) -> Unit,
    onOpenAlbum: (NcmAlbum) -> Unit,
    onOpenComments: (NcmSong) -> Unit,
    onOpenWiki: (NcmSong) -> Unit,
    onRequestDownload: (NcmSong) -> Unit,
    colorSchemeModeIndex: Int = 0,
    previewBitmap: Bitmap? = null,
    initialShowcaseMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember(detail.artist.id) { mutableIntStateOf(1) } // Default to 音乐
    val latestSong = detail.hotSongs.firstOrNull()
    val colors = FluentTheme.colors

    NcmEntityFullScreenScaffold(
        parentLabel = "网易云",
        childLabel = "歌手",
        title = detail.artist.name,
        subtitle = listOfNotNull(
            detail.artist.alias.takeIf { it.isNotBlank() },
            "单曲 ${detail.artist.musicSize} · 专辑 ${detail.artist.albumSize}",
        ).joinToString(" · "),
        heroImageUrl = detail.artist.avatarUrl,
        avatarUrl = detail.artist.avatarUrl,
        entityShape = EntityShape.CIRCLE,
        featuredSongLabel = "热门代表作",
        featuredSong = latestSong,
        tabs = listOf("信息", "音乐", "专辑"),
        selectedTab = selectedTab,
        onSelectTab = { selectedTab = it },
        isFollowed = detail.isFollowed,
        followLabel = "关注",
        followedLabel = "已关注",
        onToggleFollow = onToggleFollow,
        onPlayAll = { onPlaySongs(detail.hotSongs, 0) },
        playAllEnabled = detail.hotSongs.isNotEmpty(),
        onPlayFeaturedSong = { s ->
            val idx = detail.hotSongs.indexOfFirst { it.id == s.id }.coerceAtLeast(0)
            onPlaySongs(detail.hotSongs, idx)
        },
        onBack = onBack,
        colorSchemeModeIndex = colorSchemeModeIndex,
        previewBitmap = previewBitmap,
        initialShowcaseMode = initialShowcaseMode,
        stickySubtitle = "${detail.artist.musicSize} 首单曲 · ${detail.artist.albumSize} 张专辑",
        modifier = modifier,
    ) {
        when (selectedTab) {
            0 -> item(key = "artist_bio") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FluentSettingsExpander(title = "歌手简介", leadingIcon = FluentIcons.Info, initiallyExpanded = true) {
                        FluentExpanderRow(indentWithIcon = false) {
                            FluentText(
                                text = detail.artist.briefDesc.ifBlank { "暂无歌手简介。" },
                                style = FluentTheme.typography.body.copy(lineHeight = 20.sp),
                                color = colors.textSecondary,
                            )
                        }
                    }
                    FluentSettingsExpander(title = "作品统计", leadingIcon = FluentIcons.Library, initiallyExpanded = true) {
                        FluentExpanderRow(indentWithIcon = false) {
                            FluentText("单曲数量", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, modifier = Modifier.weight(1f))
                            FluentText("${detail.artist.musicSize}", style = FluentTheme.typography.caption, color = colors.textSecondary)
                        }
                        FluentExpanderRow(showTopDivider = true, indentWithIcon = false) {
                            FluentText("专辑数量", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, modifier = Modifier.weight(1f))
                            FluentText("${detail.artist.albumSize}", style = FluentTheme.typography.caption, color = colors.textSecondary)
                        }
                    }
                }
            }
            1 -> itemsIndexed(
                items = detail.hotSongs,
                key = { _, s -> "artist_song_${s.id}" },
            ) { idx, song ->
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    NcmDetailSongRow(
                        song = song,
                        index = idx,
                        isFavorited = song.id in favoriteIds,
                        lowResArtwork = false,
                        onClick = { onPlaySongs(detail.hotSongs, idx) },
                        onPlayNext = { onPlayNext(song) },
                        onToggleFavorite = { onToggleFavorite(song) },
                        onOpenComments = { onOpenComments(song) },
                        onOpenWiki = { onOpenWiki(song) },
                        onRequestDownload = { onRequestDownload(song) },
                        modifier = Modifier.fluentCardReveal(
                            itemKey = "artist_song_${song.id}",
                            index = idx,
                            columns = 1,
                            origin = cardRevealOrigin,
                        ),
                    )
                }
            }
            else -> itemsIndexed(
                items = detail.albums,
                key = { _, a -> "artist_album_${a.id}" },
            ) { _, album ->
                AlbumListCardRow(
                    album = album,
                    onClick = { onOpenAlbum(album) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
fun AlbumDetailScreen(
    detail: NcmAlbumDetail,
    favoriteIds: Set<Long>,
    cardRevealOrigin: CardRevealOrigin,
    onBack: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onOpenArtist: (Long) -> Unit,
    onOpenAlbum: (NcmAlbum) -> Unit,
    onPlaySongs: (List<NcmSong>, Int) -> Unit,
    onPlayNext: (NcmSong) -> Unit,
    onToggleFavorite: (NcmSong) -> Unit,
    onOpenComments: (NcmSong) -> Unit,
    onOpenWiki: (NcmSong) -> Unit,
    onRequestDownload: (NcmSong) -> Unit,
    colorSchemeModeIndex: Int = 0,
    previewBitmap: Bitmap? = null,
    initialShowcaseMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember(detail.album.id) { mutableIntStateOf(1) }
    val colors = FluentTheme.colors
    val dateStr = formatPublishDate(detail.album.publishTimeMs)

    NcmEntityFullScreenScaffold(
        parentLabel = "网易云",
        childLabel = "专辑",
        title = detail.album.name,
        subtitle = listOfNotNull(
            detail.album.artistName.takeIf { it.isNotBlank() },
            dateStr.takeIf { it.isNotBlank() },
            "${detail.songs.size} 首",
        ).joinToString(" · "),
        heroImageUrl = detail.album.coverUrl,
        avatarUrl = detail.album.coverUrl,
        entityShape = EntityShape.ROUNDED_RECT,
        featuredSongLabel = "主打曲目",
        featuredSong = detail.songs.firstOrNull(),
        tabs = listOf("信息", "音乐", "专辑"),
        selectedTab = selectedTab,
        onSelectTab = { selectedTab = it },
        isFollowed = detail.isSubscribed,
        followLabel = "收藏",
        followedLabel = "已收藏",
        onToggleFollow = onToggleSubscribe,
        onPlayAll = { onPlaySongs(detail.songs, 0) },
        playAllEnabled = detail.songs.isNotEmpty(),
        onPlayFeaturedSong = { s ->
            val idx = detail.songs.indexOfFirst { it.id == s.id }.coerceAtLeast(0)
            onPlaySongs(detail.songs, idx)
        },
        onBack = onBack,
        colorSchemeModeIndex = colorSchemeModeIndex,
        previewBitmap = previewBitmap,
        initialShowcaseMode = initialShowcaseMode,
        stickySubtitle = "${detail.songs.size} 首曲目",
        modifier = modifier,
    ) {
        when (selectedTab) {
            0 -> item(key = "album_info") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FluentSettingsExpander(title = "专辑简介", leadingIcon = FluentIcons.Info, initiallyExpanded = true) {
                        FluentExpanderRow(indentWithIcon = false) {
                            FluentText(
                                text = detail.album.description.ifBlank { "暂无专辑简介。" },
                                style = FluentTheme.typography.body.copy(lineHeight = 20.sp),
                                color = colors.textSecondary,
                            )
                        }
                    }
                    FluentSettingsExpander(title = "发行信息", leadingIcon = FluentIcons.Album, initiallyExpanded = true) {
                        FluentExpanderRow(
                            indentWithIcon = false,
                            onClick = if (detail.album.artistId > 0L) ({ onOpenArtist(detail.album.artistId) }) else null,
                        ) {
                            FluentText("艺人", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, modifier = Modifier.weight(1f))
                            FluentText(detail.album.artistName, style = FluentTheme.typography.caption, color = colors.accent)
                        }
                        if (dateStr.isNotBlank()) {
                            FluentExpanderRow(showTopDivider = true, indentWithIcon = false) {
                                FluentText("发行日期", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, modifier = Modifier.weight(1f))
                                FluentText(dateStr, style = FluentTheme.typography.caption, color = colors.textSecondary)
                            }
                        }
                        if (detail.album.company.isNotBlank()) {
                            FluentExpanderRow(showTopDivider = true, indentWithIcon = false) {
                                FluentText("发行公司", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, modifier = Modifier.weight(1f))
                                FluentText(detail.album.company, style = FluentTheme.typography.caption, color = colors.textSecondary)
                            }
                        }
                    }
                }
            }
            1 -> itemsIndexed(
                items = detail.songs,
                key = { _, s -> "album_song_${s.id}" },
            ) { idx, song ->
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    NcmDetailSongRow(
                        song = song,
                        index = idx,
                        isFavorited = song.id in favoriteIds,
                        lowResArtwork = false,
                        onClick = { onPlaySongs(detail.songs, idx) },
                        onPlayNext = { onPlayNext(song) },
                        onToggleFavorite = { onToggleFavorite(song) },
                        onOpenComments = { onOpenComments(song) },
                        onOpenWiki = { onOpenWiki(song) },
                        onRequestDownload = { onRequestDownload(song) },
                        modifier = Modifier.fluentCardReveal(
                            itemKey = "album_song_${song.id}",
                            index = idx,
                            columns = 1,
                            origin = cardRevealOrigin,
                        ),
                    )
                }
            }
            else -> itemsIndexed(
                items = detail.artistAlbums,
                key = { _, a -> "more_album_${a.id}" },
            ) { _, album ->
                AlbumListCardRow(
                    album = album,
                    onClick = { onOpenAlbum(album) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
fun UserDetailScreen(
    detail: NcmUserDetail,
    favoriteIds: Set<Long>,
    cardRevealOrigin: CardRevealOrigin,
    onBack: () -> Unit,
    onToggleFollow: () -> Unit,
    onOpenPlaylist: (NcmPlaylist) -> Unit,
    onPlaySongs: (List<NcmSong>, Int) -> Unit,
    onPlayNext: (NcmSong) -> Unit,
    onToggleFavorite: (NcmSong) -> Unit,
    onOpenComments: (NcmSong) -> Unit,
    onOpenWiki: (NcmSong) -> Unit,
    onRequestDownload: (NcmSong) -> Unit,
    colorSchemeModeIndex: Int = 0,
    previewBitmap: Bitmap? = null,
    initialShowcaseMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember(detail.uid) { mutableIntStateOf(1) }
    val colors = FluentTheme.colors

    NcmEntityFullScreenScaffold(
        parentLabel = "网易云",
        childLabel = "用户",
        title = detail.nickname,
        subtitle = listOfNotNull(
            if (detail.level > 0) "Lv.${detail.level}" else null,
            "粉丝 ${detail.followeds}",
            "关注 ${detail.follows}",
            if (detail.listenSongs > 0) "累计听歌 ${detail.listenSongs}" else null,
        ).joinToString(" · "),
        heroImageUrl = detail.backgroundUrl.ifBlank { detail.avatarUrl },
        avatarUrl = detail.avatarUrl,
        entityShape = EntityShape.CIRCLE,
        featuredSongLabel = "最近常听",
        featuredSong = detail.topSongs.firstOrNull(),
        tabs = listOf("信息", "音乐", "歌单"),
        selectedTab = selectedTab,
        onSelectTab = { selectedTab = it },
        isFollowed = detail.isFollowed,
        followLabel = "关注",
        followedLabel = "已关注",
        onToggleFollow = onToggleFollow,
        onPlayAll = { onPlaySongs(detail.topSongs, 0) },
        playAllEnabled = detail.topSongs.isNotEmpty(),
        onPlayFeaturedSong = { s ->
            val idx = detail.topSongs.indexOfFirst { it.id == s.id }.coerceAtLeast(0)
            onPlaySongs(detail.topSongs, idx)
        },
        onBack = onBack,
        colorSchemeModeIndex = colorSchemeModeIndex,
        previewBitmap = previewBitmap,
        initialShowcaseMode = initialShowcaseMode,
        stickySubtitle = "${detail.playlists.size} 个歌单",
        modifier = modifier,
    ) {
        when (selectedTab) {
            0 -> item(key = "user_info") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FluentSettingsExpander(title = "个性签名", leadingIcon = FluentIcons.Info, initiallyExpanded = true) {
                        FluentExpanderRow(indentWithIcon = false) {
                            FluentText(
                                text = detail.signature.ifBlank { "这个人很懒，什么也没有写。" },
                                style = FluentTheme.typography.body.copy(lineHeight = 20.sp),
                                color = colors.textSecondary,
                            )
                        }
                    }
                    FluentSettingsExpander(title = "听歌档案", leadingIcon = FluentIcons.TopList, initiallyExpanded = true) {
                        FluentExpanderRow(indentWithIcon = false) {
                            FluentText("网易云 UID", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, modifier = Modifier.weight(1f))
                            FluentText("${detail.uid}", style = FluentTheme.typography.caption, color = colors.textSecondary)
                        }
                        FluentExpanderRow(showTopDivider = true, indentWithIcon = false) {
                            FluentText("公开歌单", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, modifier = Modifier.weight(1f))
                            FluentText("${detail.playlists.size} 个", style = FluentTheme.typography.caption, color = colors.textSecondary)
                        }
                    }
                }
            }
            1 -> itemsIndexed(
                items = detail.topSongs,
                key = { _, s -> "user_song_${s.id}" },
            ) { idx, song ->
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    NcmDetailSongRow(
                        song = song,
                        index = idx,
                        isFavorited = song.id in favoriteIds,
                        lowResArtwork = false,
                        onClick = { onPlaySongs(detail.topSongs, idx) },
                        onPlayNext = { onPlayNext(song) },
                        onToggleFavorite = { onToggleFavorite(song) },
                        onOpenComments = { onOpenComments(song) },
                        onOpenWiki = { onOpenWiki(song) },
                        onRequestDownload = { onRequestDownload(song) },
                        modifier = Modifier.fluentCardReveal(
                            itemKey = "user_song_${song.id}",
                            index = idx,
                            columns = 1,
                            origin = cardRevealOrigin,
                        ),
                    )
                }
            }
            else -> itemsIndexed(
                items = detail.playlists,
                key = { _, pl -> "user_pl_${pl.id}" },
            ) { _, pl ->
                FluentCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    onClick = { onOpenPlaylist(pl) },
                    contentPadding = PaddingValues(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NcmArtworkThumbnail(url = pl.coverUrl, size = 52.dp, cornerRadius = 8.dp, lowRes = false)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            FluentText(pl.name, style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            FluentText("${pl.trackCount} 首 · ${pl.creatorName}", style = FluentTheme.typography.caption, color = colors.textSecondary, maxLines = 1)
                        }
                        FluentIcon(FluentIcons.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumListCardRow(
    album: NcmAlbum,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    FluentCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        contentPadding = PaddingValues(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NcmArtworkThumbnail(url = album.coverUrl, size = 52.dp, cornerRadius = 6.dp, lowRes = false)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FluentText(album.name, style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val dateStr = formatPublishDate(album.publishTimeMs)
                FluentText(
                    text = listOfNotNull(
                        dateStr.takeIf { it.isNotBlank() },
                        if (album.size > 0) "${album.size} 首" else null,
                    ).joinToString(" · ").ifBlank { album.artistName },
                    style = FluentTheme.typography.caption,
                    color = colors.textSecondary,
                )
            }
            FluentIcon(FluentIcons.ChevronRight, null, tint = colors.textTertiary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun NcmDetailSongRow(
    song: NcmSong,
    index: Int,
    isFavorited: Boolean,
    lowResArtwork: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenComments: () -> Unit,
    onOpenWiki: () -> Unit,
    onRequestDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    FluentCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FluentText(
                text = "${index + 1}",
                style = FluentTheme.typography.caption,
                color = colors.textTertiary,
                modifier = Modifier.width(24.dp),
            )
            NcmArtworkThumbnail(url = song.artworkUrl, size = 40.dp, cornerRadius = 6.dp, lowRes = lowResArtwork)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FluentText(song.name, style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                FluentText(
                    text = listOfNotNull(song.artists.takeIf { it.isNotBlank() }, if (song.durationMs > 0) formatTime(song.durationMs) else null).joinToString(" · "),
                    style = FluentTheme.typography.caption,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FluentSubtleIconButton(
                onClick = onToggleFavorite,
                imageVector = if (isFavorited) FluentIcons.HeartFilled else FluentIcons.Heart,
                contentDescription = "收藏",
                tint = if (isFavorited) Color(0xFFFF4D6D) else colors.textSecondary,
                size = 32.dp,
                iconSize = 16.dp,
            )
            FluentSubtleIconButton(
                onClick = onPlayNext,
                imageVector = FluentIcons.Queue,
                contentDescription = "下一首播放",
                tint = colors.textSecondary,
                size = 32.dp,
                iconSize = 15.dp,
            )
            FluentSubtleIconButton(
                onClick = onOpenComments,
                imageVector = FluentIcons.Comment,
                contentDescription = "评论",
                tint = colors.textSecondary,
                size = 32.dp,
                iconSize = 15.dp,
            )
        }
    }
}

private fun formatPublishDate(timeMs: Long): String {
    if (timeMs <= 0L) return ""
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(timeMs))
    }.getOrDefault("")
}

private fun extractArtworkSeedColor(bitmap: Bitmap): Color {
    val scaled = Bitmap.createScaledBitmap(bitmap, 16, 16, true)
    var r = 0L
    var g = 0L
    var b = 0L
    var count = 0L
    for (y in 0 until scaled.height) {
        for (x in 0 until scaled.width) {
            val px = scaled.getPixel(x, y)
            if (android.graphics.Color.alpha(px) > 120) {
                r += android.graphics.Color.red(px)
                g += android.graphics.Color.green(px)
                b += android.graphics.Color.blue(px)
                count++
            }
        }
    }
    if (scaled !== bitmap && !scaled.isRecycled) scaled.recycle()
    return if (count > 0L) {
        Color((r / count).toInt(), (g / count).toInt(), (b / count).toInt())
    } else {
        Color(0xFF0078D4)
    }
}
