package io.github.zennmn.fluentplayer.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed as rowItemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.zennmn.fluentplayer.PlayerUiState
import io.github.zennmn.fluentplayer.PlayerViewModel
import io.github.zennmn.fluentplayer.core.HomeFeatureCard
import io.github.zennmn.fluentplayer.core.HomeLayoutConfig
import io.github.zennmn.fluentplayer.core.ncm.NcmPlaylist
import io.github.zennmn.fluentplayer.core.ncm.NcmSong
import io.github.zennmn.fluentplayer.ui.components.FluentBadge
import io.github.zennmn.fluentplayer.ui.components.FluentBottomSheet
import io.github.zennmn.fluentplayer.ui.components.FluentCard
import io.github.zennmn.fluentplayer.ui.components.FluentDivider
import io.github.zennmn.fluentplayer.ui.components.FluentIcon
import io.github.zennmn.fluentplayer.ui.components.FluentStandardButton
import io.github.zennmn.fluentplayer.ui.components.FluentSubtleIconButton
import io.github.zennmn.fluentplayer.ui.components.FluentText
import io.github.zennmn.fluentplayer.ui.components.FluentToggleSwitch
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import java.util.Calendar
import java.util.Locale

/**
 * NetEase Cloud Music Recommend Home Feed matching Reference Image 1 layout:
 * - Time-of-day greeting
 * - Dual Hero cards (每日推荐 / 心动模式)
 * - Horizontal square Recommended Playlists carousel
 * - Gradient Ranking Charts carousel (飙升榜 / 热歌榜 / ACG榜 ...)
 * - 3-row horizontal paged Song Stack carousel
 * - User & Radar Playlists carousel with formatted play counts
 */
@Composable
fun NeteaseRecommendFeed(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    favoriteIds: Set<Long>,
    hPad: Dp,
    topPad: Dp,
    bottomPad: Dp,
    onOpenPlaylist: (NcmPlaylist) -> Unit,
    onPlaySong: (NcmSong) -> Unit,
    onPlaySongList: (List<NcmSong>, Int) -> Unit,
    onStartHeartbeat: () -> Unit,
    onStartPersonalFm: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onToggleFavorite: (NcmSong) -> Unit,
    onOpenLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 0..5 -> "夜深了"
            in 6..9 -> "早上好"
            in 10..11 -> "上午好"
            in 12..17 -> "下午好"
            in 18..22 -> "晚上好"
            else -> "夜深了"
        }
    }

    val dailyCover = state.ncmDailySongs.firstOrNull()?.artworkUrl
        ?: state.ncmPersonalizedPlaylists.firstOrNull()?.coverUrl.orEmpty()
    val heartbeatCover = state.localFavorites.firstOrNull()?.artworkUrl
        ?: state.ncmRecommendedSongs.firstOrNull()?.artworkUrl
        ?: state.ncmPersonalizedPlaylists.getOrNull(1)?.coverUrl.orEmpty()

    val recSongPages = remember(state.ncmRecommendedSongs, state.ncmDailySongs) {
        val src = if (state.ncmRecommendedSongs.isNotEmpty()) state.ncmRecommendedSongs else state.ncmDailySongs
        src.chunked(3)
    }
    val likedPickPages = remember(state.ncmDailySongs, state.localFavorites) {
        val src = buildList {
            addAll(state.ncmDailySongs.drop(3))
            addAll(state.localFavorites)
        }.distinctBy { it.id }
        src.chunked(3)
    }

    val homeConfig = state.homeLayoutConfig
    var showLayoutEditor by remember { mutableStateOf(false) }
    var statsSlideIdx by remember { mutableIntStateOf(0) }
    val fmCover = state.ncmRecommendedSongs.getOrNull(1)?.artworkUrl
        ?: state.ncmPersonalizedPlaylists.getOrNull(2)?.coverUrl.orEmpty()
    val dlCover = state.downloadedSongs.firstOrNull()?.artworkUrl.orEmpty()

    val openCardAction: (HomeFeatureCard) -> Unit = { card ->
        when (card) {
            HomeFeatureCard.DAILY_RECOMMEND -> {
                if (state.ncmAccount == null && state.ncmDailySongs.isEmpty()) {
                    onOpenLogin()
                } else {
                    onOpenPlaylist(
                        NcmPlaylist(
                            id = -1L,
                            name = "每日推荐歌曲",
                            coverUrl = dailyCover,
                            trackCount = state.ncmDailySongs.size,
                            creatorName = "根据你的听歌口味",
                            isDailyRecommend = true,
                        ),
                    )
                }
            }
            HomeFeatureCard.HEARTBEAT -> onStartHeartbeat()
            HomeFeatureCard.PERSONAL_FM -> onStartPersonalFm()
            HomeFeatureCard.DOWNLOADS -> onOpenDownloads()
        }
    }
    val cardCoverFor: (HomeFeatureCard) -> String = { card ->
        when (card) {
            HomeFeatureCard.DAILY_RECOMMEND -> dailyCover
            HomeFeatureCard.HEARTBEAT -> heartbeatCover
            HomeFeatureCard.PERSONAL_FM -> fmCover
            HomeFeatureCard.DOWNLOADS -> dlCover
        }
    }
    val cardGradientFor: (HomeFeatureCard) -> List<Color> = { card ->
        when (card) {
            HomeFeatureCard.DAILY_RECOMMEND -> listOf(Color(0xFF4A6FA5), Color(0xFF283C5E))
            HomeFeatureCard.HEARTBEAT -> listOf(Color(0xFF7D4568), Color(0xFF392031))
            HomeFeatureCard.PERSONAL_FM -> listOf(Color(0xFF2F6A62), Color(0xFF1A3A36))
            HomeFeatureCard.DOWNLOADS -> listOf(Color(0xFF535D78), Color(0xFF2A3142))
        }
    }
    val cardIconFor: (HomeFeatureCard) -> ImageVector = { card ->
        when (card) {
            HomeFeatureCard.DAILY_RECOMMEND -> FluentIcons.Sparkles
            HomeFeatureCard.HEARTBEAT -> FluentIcons.HeartFilled
            HomeFeatureCard.PERSONAL_FM -> FluentIcons.Cloud
            HomeFeatureCard.DOWNLOADS -> FluentIcons.ArrowDown
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPad, bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // 1. 图四 Home Hero Layout: Top Stats Carousel + Middle Wide Feature Card + Bottom 2-Column Cards
        item("hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = hPad),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FluentText(
                        text = greeting,
                        style = FluentTheme.typography.titleLarge,
                        color = colors.textPrimary,
                    )
                    FluentStandardButton(
                        onClick = { showLayoutEditor = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        FluentText("调整布局", style = FluentTheme.typography.badge, color = colors.textSecondary)
                    }
                }

                // Top wide Stats Carousel Card (with left/right circular arrows and dot indicators)
                if (homeConfig.showStatsBanner) {
                    HomeStatsCarouselBanner(
                        state = state,
                        slideIndex = statsSlideIdx,
                        onChangeSlide = { statsSlideIdx = (it + 3) % 3 },
                        onClick = onOpenStats,
                    )
                }

                // Middle wide card (1st configured card, default: 每日推荐)
                val orderedCards = homeConfig.cards.ifEmpty { HomeLayoutConfig.DefaultCards }
                orderedCards.firstOrNull()?.let { primaryCard ->
                    HomeWideFeatureCard(
                        title = primaryCard.label,
                        subtitle = if (primaryCard == HomeFeatureCard.DAILY_RECOMMEND && state.ncmAccount == null && state.ncmDailySongs.isEmpty()) {
                            "登录后解锁每日限定推荐"
                        } else if (primaryCard == HomeFeatureCard.DOWNLOADS) {
                            "已离线缓存 ${state.downloadedSongs.size} 首歌曲"
                        } else primaryCard.subtitle,
                        icon = cardIconFor(primaryCard),
                        coverUrl = cardCoverFor(primaryCard),
                        fallbackColors = cardGradientFor(primaryCard),
                        viewModel = viewModel,
                        onClick = { openCardAction(primaryCard) },
                    )
                }

                // Bottom 2-column feature cards (2nd & 3rd configured cards, default: 红心与心动 + 私人 FM)
                val pairCards = orderedCards.drop(1).take(2)
                if (pairCards.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pairCards.forEach { card ->
                            HomeCompactFeatureCard(
                                title = card.label,
                                subtitle = if (card == HomeFeatureCard.DOWNLOADS) {
                                    "${state.downloadedSongs.size} 首"
                                } else card.subtitle,
                                icon = cardIconFor(card),
                                coverUrl = cardCoverFor(card),
                                fallbackColors = cardGradientFor(card),
                                viewModel = viewModel,
                                onClick = { openCardAction(card) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pairCards.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 2. Recommended Playlists
        if (state.ncmPersonalizedPlaylists.isNotEmpty()) {
            item("rec-playlists") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RecommendSectionTitle("推荐歌单", hPad)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItemsIndexed(
                            items = state.ncmPersonalizedPlaylists.take(12),
                            key = { _, p -> "rec-${p.id}" },
                        ) { _, pl ->
                            RecommendSquarePlaylistCard(
                                playlist = pl,
                                viewModel = viewModel,
                                showPlayCount = false,
                                onClick = { onOpenPlaylist(pl) },
                            )
                        }
                    }
                }
            }
        }

        // 3. Ranking Charts (排行榜)
        if (state.ncmToplists.isNotEmpty()) {
            item("toplists") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RecommendSectionTitle("排行榜", hPad)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItemsIndexed(
                            items = state.ncmToplists.take(10),
                            key = { _, c -> "chart-${c.id}" },
                        ) { idx, chart ->
                            RecommendChartCard(
                                chart = chart,
                                index = idx,
                                onClick = { onOpenPlaylist(chart) },
                            )
                        }
                    }
                }
            }
        }

        // 4. 3-Row Paged Recommended Songs
        if (recSongPages.isNotEmpty()) {
            item("rec-songs") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val anchorTitle = state.ncmRecommendedSongs.firstOrNull()?.name
                    val titleText = if (!anchorTitle.isNullOrBlank()) "精选推荐 · 似「${anchorTitle.take(6)}」" else "精选推荐歌曲"
                    RecommendSectionTitle(titleText, hPad)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItemsIndexed(recSongPages, key = { i, _ -> "rec-page-$i" }) { _, page ->
                            RecommendSongStackColumn(
                                songs = page,
                                favoriteIds = favoriteIds,
                                viewModel = viewModel,
                                onPlaySong = onPlaySong,
                                onToggleFavorite = onToggleFavorite,
                            )
                        }
                    }
                }
            }
        }

        // 5. Radar / Cloud Playlists with play counts
        val radarSource = if (state.ncmUserPlaylists.isNotEmpty()) {
            state.ncmUserPlaylists
        } else {
            state.ncmPersonalizedPlaylists.drop(6)
        }
        if (radarSource.isNotEmpty()) {
            item("radar-playlists") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val title = if (state.ncmAccount != null && state.ncmUserPlaylists.isNotEmpty()) {
                        "${state.ncmAccount.nickname} 的歌单"
                    } else "雷达与精选歌单"
                    RecommendSectionTitle(title, hPad)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItemsIndexed(
                            items = radarSource.take(12),
                            key = { _, p -> "radar-${p.id}" },
                        ) { _, pl ->
                            RecommendSquarePlaylistCard(
                                playlist = pl,
                                viewModel = viewModel,
                                showPlayCount = true,
                                onClick = { onOpenPlaylist(pl) },
                            )
                        }
                    }
                }
            }
        }

        // 6. Personalized Liked Picks
        if (likedPickPages.isNotEmpty()) {
            item("liked-picks") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RecommendSectionTitle("根据你喜欢的歌曲推荐", hPad)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItemsIndexed(likedPickPages, key = { i, _ -> "pick-page-$i" }) { _, page ->
                            RecommendSongStackColumn(
                                songs = page,
                                favoriteIds = favoriteIds,
                                viewModel = viewModel,
                                onPlaySong = { song ->
                                    val all = likedPickPages.flatten()
                                    val idx = all.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                    onPlaySongList(all, idx)
                                },
                                onToggleFavorite = onToggleFavorite,
                            )
                        }
                    }
                }
            }
        }

        if (state.ncmPersonalizedPlaylists.isEmpty() && state.ncmToplists.isEmpty() && state.ncmRecommendedSongs.isEmpty()) {
            item("empty-rec") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad, vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyStateCard(
                        title = if (state.ncmIsLoadingFeed) "正在加载推荐首页..." else "暂无推荐内容",
                        subtitle = "点击刷新或检查网络 / ncm-server 服务配置",
                        actionLabel = "刷新推荐",
                        onAction = { viewModel.refreshNcmSession() },
                    )
                }
            }
        }
    }

    HomeLayoutEditorSheet(
        visible = showLayoutEditor,
        config = homeConfig,
        onDismiss = { showLayoutEditor = false },
        onUpdate = { viewModel.updateHomeLayoutConfig(it) },
    )
    }
}

@Composable
private fun HomeStatsCarouselBanner(
    state: PlayerUiState,
    slideIndex: Int,
    onChangeSlide: (Int) -> Unit,
    onClick: () -> Unit,
) {
    val colors = FluentTheme.colors
    val stats = state.listeningStats
    val topArtist = stats.topArtists.firstOrNull()
    val topSong = stats.topTracks.firstOrNull()
    val totalMin = stats.totalDurationMs / 60_000L
    val slideTitle: String
    val slideValue: String
    val slideSub: String
    when (slideIndex) {
        1 -> {
            slideTitle = "常听歌手"
            slideValue = topArtist?.artist ?: "暂无统计记录"
            slideSub = if (topArtist != null) "累计聆听 ${topArtist.playCount} 次 · ${topArtist.totalDurationMs / 60_000L} 分钟" else "多听几首后自动生成"
        }
        2 -> {
            slideTitle = "最爱单曲"
            slideValue = topSong?.title ?: "暂无统计记录"
            slideSub = if (topSong != null) "${topSong.artist} · 播放 ${topSong.playCount} 次" else "播放歌曲后自动统计"
        }
        else -> {
            slideTitle = "听歌统计"
            slideValue = "累计 $totalMin 分钟 · ${stats.totalPlayCount} 次"
            slideSub = "点击查看完整本地与网易云听歌记录"
        }
    }

    val shape = RoundedCornerShape(14.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(146.dp)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            colors.accent.copy(alpha = if (colors.isDark) 0.56f else 0.78f),
                            if (colors.isDark) Color(0xFF1B2432) else Color(0xFF28466E),
                        ),
                    ),
                )
                .border(1.dp, colors.cardStroke, shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 42.dp, vertical = 18.dp),
        ) {
            Column(
                modifier = Modifier.align(Alignment.CenterStart),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FluentIcon(
                        imageVector = FluentIcons.Sparkles,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.90f),
                        modifier = Modifier.size(15.dp),
                    )
                    FluentText(slideTitle, style = FluentTheme.typography.caption, color = Color.White.copy(alpha = 0.90f))
                }
                FluentText(
                    text = slideValue,
                    style = FluentTheme.typography.titleLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FluentText(
                    text = slideSub,
                    style = FluentTheme.typography.caption,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
                    .clickable { onChangeSlide(slideIndex - 1) },
                contentAlignment = Alignment.Center,
            ) {
                FluentIcon(FluentIcons.ChevronLeft, "上一页", tint = Color.White, modifier = Modifier.size(15.dp))
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
                    .clickable { onChangeSlide(slideIndex + 1) },
                contentAlignment = Alignment.Center,
            ) {
                FluentIcon(FluentIcons.ChevronRight, "下一页", tint = Color.White, modifier = Modifier.size(15.dp))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) { idx ->
                val active = idx == slideIndex
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .size(width = if (active) 14.dp else 5.dp, height = 5.dp)
                        .clip(CircleShape)
                        .background(if (active) colors.accent else colors.textTertiary.copy(alpha = 0.35f))
                        .clickable { onChangeSlide(idx) },
                )
            }
        }
    }
}

@Composable
private fun HomeWideFeatureCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    coverUrl: String,
    fallbackColors: List<Color>,
    viewModel: PlayerViewModel,
    onClick: () -> Unit,
) {
    val colors = FluentTheme.colors
    var bmp by remember(coverUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(coverUrl) {
        if (coverUrl.isNotBlank()) bmp = viewModel.fetchArtworkBitmap(coverUrl)
    }
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(142.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(fallbackColors))
            .border(1.dp, colors.cardStroke, shape)
            .clickable(onClick = onClick),
    ) {
        val loaded = bmp
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.36f), Color.Black.copy(alpha = 0.16f)),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FluentIcon(icon, null, tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(16.dp))
                FluentText(title, style = FluentTheme.typography.title, color = Color.White)
            }
            FluentText(subtitle, style = FluentTheme.typography.caption, color = Color.White.copy(alpha = 0.82f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun HomeCompactFeatureCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    coverUrl: String,
    fallbackColors: List<Color>,
    viewModel: PlayerViewModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    var bmp by remember(coverUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(coverUrl) {
        if (coverUrl.isNotBlank()) bmp = viewModel.fetchArtworkBitmap(coverUrl)
    }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(92.dp)
            .clip(shape)
            .background(Brush.linearGradient(fallbackColors))
            .border(1.dp, colors.cardStroke, shape)
            .clickable(onClick = onClick),
    ) {
        val loaded = bmp
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.16f), Color.Black.copy(alpha = 0.72f)),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                FluentIcon(icon, null, tint = Color.White, modifier = Modifier.size(14.dp))
                FluentText(title, style = FluentTheme.typography.bodyStrong, color = Color.White, maxLines = 1)
            }
            FluentText(subtitle, style = FluentTheme.typography.badge, color = Color.White.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun HomeLayoutEditorSheet(
    visible: Boolean,
    config: HomeLayoutConfig,
    onDismiss: () -> Unit,
    onUpdate: (HomeLayoutConfig) -> Unit,
) {
    val colors = FluentTheme.colors
    FluentBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "调整首页布局",
        subtitle = "第 1 张卡片显示为中间大图，第 2、3 张为底部双列",
        headerAction = {
            FluentStandardButton(
                onClick = { onUpdate(HomeLayoutConfig()) },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
            ) {
                FluentText("重置", style = FluentTheme.typography.caption, color = colors.textPrimary)
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FluentCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUpdate(config.copy(showStatsBanner = !config.showStatsBanner)) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FluentText("顶部听歌统计轮播", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                        FluentText("展示听歌总览、常听歌手与最爱单曲", style = FluentTheme.typography.badge, color = colors.textSecondary)
                    }
                    FluentToggleSwitch(
                        checked = config.showStatsBanner,
                        onCheckedChange = { onUpdate(config.copy(showStatsBanner = it)) },
                    )
                }
            }
            FluentCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HomeFeatureCard.entries.forEachIndexed { idx, card ->
                        val pos = config.cards.indexOf(card)
                        val enabled = pos >= 0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                FluentText(card.label, style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                                FluentText(
                                    text = when (pos) {
                                        0 -> "位置：中间宽幅主卡"
                                        1 -> "位置：左下卡片"
                                        2 -> "位置：右下卡片"
                                        else -> "未显示"
                                    },
                                    style = FluentTheme.typography.badge,
                                    color = if (enabled) colors.accent else colors.textTertiary,
                                )
                            }
                            if (enabled && pos > 0) {
                                FluentSubtleIconButton(
                                    onClick = {
                                        val mutable = config.cards.toMutableList()
                                        val tmp = mutable[pos - 1]
                                        mutable[pos - 1] = mutable[pos]
                                        mutable[pos] = tmp
                                        onUpdate(config.copy(cards = mutable))
                                    },
                                    imageVector = FluentIcons.ArrowUp,
                                    contentDescription = "上移",
                                    tint = colors.textSecondary,
                                    size = 28.dp,
                                    iconSize = 14.dp,
                                )
                            }
                            if (enabled && pos < config.cards.lastIndex) {
                                FluentSubtleIconButton(
                                    onClick = {
                                        val mutable = config.cards.toMutableList()
                                        val tmp = mutable[pos + 1]
                                        mutable[pos + 1] = mutable[pos]
                                        mutable[pos] = tmp
                                        onUpdate(config.copy(cards = mutable))
                                    },
                                    imageVector = FluentIcons.ArrowDown,
                                    contentDescription = "下移",
                                    tint = colors.textSecondary,
                                    size = 28.dp,
                                    iconSize = 14.dp,
                                )
                            }
                            FluentToggleSwitch(
                                checked = enabled,
                                onCheckedChange = { want ->
                                    val mutable = config.cards.toMutableList()
                                    if (want && card !in mutable && mutable.size < 3) {
                                        mutable.add(card)
                                        onUpdate(config.copy(cards = mutable))
                                    } else if (!want && mutable.size > 1) {
                                        mutable.remove(card)
                                        onUpdate(config.copy(cards = mutable))
                                    }
                                },
                            )
                        }
                        if (idx < HomeFeatureCard.entries.lastIndex) {
                            FluentDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendSectionTitle(title: String, hPad: Dp) {
    FluentText(
        text = title,
        style = FluentTheme.typography.title,
        color = FluentTheme.colors.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = hPad),
    )
}

@Composable
private fun RecommendHeroCard(
    badge: String,
    title: String,
    icon: ImageVector,
    coverUrl: String,
    fallbackColors: List<Color>,
    viewModel: PlayerViewModel,
    onClick: () -> Unit,
) {
    val colors = FluentTheme.colors
    var bmp by remember(coverUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(coverUrl) {
        if (coverUrl.isNotBlank()) bmp = viewModel.fetchArtworkBitmap(coverUrl)
    }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .width(196.dp)
            .height(228.dp)
            .clip(shape)
            .background(Brush.verticalGradient(fallbackColors))
            .border(1.dp, colors.cardStroke, shape)
            .clickable(onClick = onClick),
    ) {
        val loaded = bmp
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.20f), Color.Black.copy(alpha = 0.78f)),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                FluentIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.90f),
                    modifier = Modifier.size(14.dp),
                )
                FluentText(
                    text = badge,
                    style = FluentTheme.typography.caption,
                    color = Color.White.copy(alpha = 0.90f),
                )
            }
            FluentText(
                text = title,
                style = FluentTheme.typography.subtitle,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RecommendSquarePlaylistCard(
    playlist: NcmPlaylist,
    viewModel: PlayerViewModel,
    showPlayCount: Boolean,
    onClick: () -> Unit,
) {
    val colors = FluentTheme.colors
    var bmp by remember(playlist.coverUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(playlist.coverUrl) {
        if (playlist.coverUrl.isNotBlank()) bmp = viewModel.fetchArtworkBitmap(playlist.coverUrl)
    }
    Column(
        modifier = Modifier
            .width(126.dp)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val shape = RoundedCornerShape(8.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .background(colors.accentContainer)
                .border(1.dp, colors.cardStroke, shape),
            contentAlignment = Alignment.Center,
        ) {
            val loaded = bmp
            if (loaded != null) {
                Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = playlist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                FluentIcon(
                    imageVector = FluentIcons.MusicNote,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        FluentText(
            text = playlist.name,
            style = FluentTheme.typography.caption,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (showPlayCount && playlist.playCount > 0L) {
            FluentText(
                text = formatPlayCount(playlist.playCount),
                style = FluentTheme.typography.badge,
                color = colors.textTertiary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RecommendChartCard(
    chart: NcmPlaylist,
    index: Int,
    onClick: () -> Unit,
) {
    val palettes = listOf(
        listOf(Color(0xFFFF5F7E), Color(0xFFD93664)),
        listOf(Color(0xFFF78AE0), Color(0xFFB845C7)),
        listOf(Color(0xFFFF8C61), Color(0xFFD94A38)),
        listOf(Color(0xFF4CA9FF), Color(0xFF1F66C2)),
        listOf(Color(0xFF43C6AC), Color(0xFF1B8A72)),
    )
    val grad = palettes[index % palettes.size]
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .width(126.dp)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .background(Brush.linearGradient(grad))
                .padding(10.dp),
            contentAlignment = Alignment.Center,
        ) {
            FluentText(
                text = chart.name.take(5),
                style = FluentTheme.typography.title.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FluentText(
            text = chart.name,
            style = FluentTheme.typography.caption,
            color = FluentTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RecommendSongStackColumn(
    songs: List<NcmSong>,
    favoriteIds: Set<Long>,
    viewModel: PlayerViewModel,
    onPlaySong: (NcmSong) -> Unit,
    onToggleFavorite: (NcmSong) -> Unit,
) {
    val colors = FluentTheme.colors
    Column(
        modifier = Modifier.width(284.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        songs.forEach { song ->
            var bmp by remember(song.artworkUrl) { mutableStateOf<Bitmap?>(null) }
            LaunchedEffect(song.artworkUrl) {
                if (song.artworkUrl.isNotBlank()) bmp = viewModel.fetchArtworkBitmap(song.artworkUrl)
            }
            val isFav = song.id in favoriteIds
            FluentCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onPlaySong(song) },
                contentPadding = PaddingValues(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.accentContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        val loaded = bmp
                        if (loaded != null) {
                            Image(
                                bitmap = loaded.asImageBitmap(),
                                contentDescription = song.name,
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
                    Column(modifier = Modifier.weight(1f)) {
                        FluentText(
                            text = song.name,
                            style = FluentTheme.typography.bodyStrong,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        FluentText(
                            text = song.artists,
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FluentSubtleIconButton(
                        onClick = { onToggleFavorite(song) },
                        imageVector = if (isFav) FluentIcons.HeartFilled else FluentIcons.Heart,
                        contentDescription = if (isFav) "取消收藏" else "收藏",
                        tint = if (isFav) colors.danger else colors.textTertiary,
                        size = 32.dp,
                        iconSize = 16.dp,
                    )
                }
            }
        }
    }
}

private fun formatPlayCount(count: Long): String = when {
    count >= 100_000_000L -> String.format(Locale.US, "%.1f亿", count / 100_000_000.0)
    count >= 10_000L -> String.format(Locale.US, "%.1f万", count / 10_000.0)
    else -> count.toString()
}
