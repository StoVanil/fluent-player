package io.github.zennmn.fluentplayer.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    modifier: Modifier = Modifier,
    tabContent: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val inPreview = LocalInspectionMode.current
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
    val collapseProgress by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 240f).coerceIn(0f, 1f)
        }
    }

    FluentTheme(
        colorSchemeModeIndex = colorSchemeModeIndex,
        artworkSeedColor = seedColor,
        useArtworkColor = seedColor != null,
        micaTintEnabled = true,
    ) {
        val colors = FluentTheme.colors
        val motionProfile = LocalMotionCurvePreset.current.profile()
        val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val resolvedAccent = seedColor ?: colors.accent

        FluentMicaBackground(modifier = modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = navBottomPad + 28.dp),
            ) {
                item(key = "entity_hero") {
                    AnimatedContent(
                        targetState = showcaseMode,
                        transitionSpec = {
                            fadeIn(motionProfile.spatialSpring()) togetherWith fadeOut()
                        },
                        label = "entityHeroMode",
                    ) { isShowcase ->
                        if (isShowcase) {
                            // Centered NowPlaying-style Showcase Card mode
                            val cardRadius by animateDpAsState(
                                targetValue = if (entityShape == EntityShape.CIRCLE) 110.dp else 18.dp,
                                animationSpec = motionProfile.spatialSpring(),
                                label = "showcaseRadius",
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                lerp(colors.micaBase, resolvedAccent, if (colors.isDark) 0.42f else 0.24f),
                                                colors.micaBase,
                                            ),
                                        ),
                                    )
                                    .statusBarsPadding()
                                    .clickable { showcaseMode = false }
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FluentSubtleIconButton(
                                        onClick = onBack,
                                        imageVector = FluentIcons.ArrowLeft,
                                        contentDescription = "返回",
                                        tint = colors.textPrimary,
                                        containerColor = colors.controlFill,
                                        size = 36.dp,
                                        iconSize = 18.dp,
                                    )
                                    FluentText(
                                        text = "$parentLabel > $childLabel",
                                        style = FluentTheme.typography.bodyStrong,
                                        color = colors.textSecondary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    FluentBadge(
                                        text = "点击恢复铺满头图",
                                        containerColor = colors.controlFill,
                                        contentColor = colors.textSecondary,
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 56.dp, bottom = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(210.dp)
                                            .shadow(
                                                elevation = 20.dp,
                                                shape = RoundedCornerShape(cardRadius),
                                                ambientColor = resolvedAccent.copy(alpha = 0.45f),
                                                spotColor = resolvedAccent.copy(alpha = 0.45f),
                                            )
                                            .clip(RoundedCornerShape(cardRadius))
                                            .background(colors.accentContainer)
                                            .border(2.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(cardRadius)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (avatarBitmap != null) {
                                            Image(
                                                bitmap = avatarBitmap!!.asImageBitmap(),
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
                                        style = FluentTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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
                        } else {
                            // Full-Bleed About-page Hero mode (tapping image/avatar morphs into showcase card!)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(276.dp)
                                    .clickable { showcaseMode = true },
                            ) {
                                // Alpha-faded full-bleed artwork blending seamlessly into Mica background
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    lerp(Color(0xFF1A2232), resolvedAccent, 0.55f),
                                                    lerp(Color(0xFF0E1420), resolvedAccent, 0.25f),
                                                ),
                                            ),
                                        ),
                                ) {
                                    if (heroBitmap != null) {
                                        Image(
                                            bitmap = heroBitmap!!.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    colorStops = arrayOf(
                                                        0.0f to Color.Black.copy(alpha = 0.28f),
                                                        0.55f to Color.Black.copy(alpha = 0.20f),
                                                        1.0f to colors.micaBase.copy(alpha = 0.98f),
                                                    ),
                                                ),
                                            ),
                                    )
                                }

                                // Top breadcrumb bar
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FluentSubtleIconButton(
                                        onClick = onBack,
                                        imageVector = FluentIcons.ArrowLeft,
                                        contentDescription = "返回",
                                        tint = Color.White,
                                        containerColor = Color.Black.copy(alpha = 0.30f),
                                        size = 36.dp,
                                        iconSize = 18.dp,
                                    )
                                    FluentText(
                                        text = "$parentLabel > $childLabel",
                                        style = FluentTheme.typography.bodyStrong,
                                        color = Color.White.copy(alpha = 0.92f),
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                // Bottom avatar + title overlapping smoothly onto Mica fade
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    val avShape = if (entityShape == EntityShape.CIRCLE) CircleShape else RoundedCornerShape(12.dp)
                                    Box(
                                        modifier = Modifier
                                            .size(72.dp)
                                            .shadow(10.dp, avShape)
                                            .clip(avShape)
                                            .background(colors.accentContainer)
                                            .border(2.dp, Color.White.copy(alpha = 0.65f), avShape)
                                            .clickable { showcaseMode = true },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (avatarBitmap != null) {
                                            Image(
                                                bitmap = avatarBitmap!!.asImageBitmap(),
                                                contentDescription = "点击切换封面展示",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            FluentIcon(
                                                imageVector = if (entityShape == EntityShape.CIRCLE) FluentIcons.MusicNote else FluentIcons.Album,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(30.dp),
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        FluentText(
                                            text = title,
                                            style = FluentTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 24.sp),
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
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
                        }
                    }
                }

                // Latest / Featured Song Card directly below Hero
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

                // Tabs + Right-side Follow & Play All actions
                item(key = "tabs_and_actions") {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FluentPivotTabs(
                            tabs = tabs,
                            selectedIndex = selectedTab,
                            onSelect = onSelectTab,
                            modifier = Modifier.weight(1f).fillMaxWidth(0.56f),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FluentStandardButton(
                                onClick = onToggleFollow,
                                backgroundColor = if (isFollowed) colors.accentContainer else colors.controlFill,
                                borderColor = if (isFollowed) colors.accent.copy(alpha = 0.5f) else colors.controlStroke,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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

                tabContent()
            }

            // Collapsed floating breadcrumb bar when scrolled past hero
            val topAlpha by animateFloatAsState(
                targetValue = if (collapseProgress > 0.72f && !showcaseMode) 1f else 0f,
                label = "collapsedEntityHeaderAlpha",
            )
            if (topAlpha > 0.02f) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .graphicsLayer { alpha = topAlpha }
                        .background(colors.flyoutSurface.copy(alpha = 0.94f))
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FluentSubtleIconButton(
                        onClick = onBack,
                        imageVector = FluentIcons.ArrowLeft,
                        contentDescription = "返回",
                        tint = colors.textPrimary,
                        size = 34.dp,
                        iconSize = 18.dp,
                    )
                    FluentText(
                        text = "$parentLabel > $title",
                        style = FluentTheme.typography.bodyStrong,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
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
