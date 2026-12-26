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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed as rowItemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.sp
import io.github.zennmn.fluentplayer.PlayerUiState
import io.github.zennmn.fluentplayer.PlayerViewModel
import io.github.zennmn.fluentplayer.core.ncm.NcmPlaylist
import io.github.zennmn.fluentplayer.core.ncm.NcmSong
import io.github.zennmn.fluentplayer.ui.components.FluentDivider
import io.github.zennmn.fluentplayer.ui.components.FluentIcon
import io.github.zennmn.fluentplayer.ui.components.FluentSubtleIconButton
import io.github.zennmn.fluentplayer.ui.components.FluentText
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * NetEase Cloud Music Recommend Feed matching the uploaded reference layout:
 * 1. Time greeting + large horizontal portrait cards (Daily Recommend / 私人雷达 / 私人 FM)
 * 2. 雷达歌单 (3-line square cards: title + subtitle + play count)
 * 3. 推荐歌单 (2-line square cards: title + play count)
 * 4. 排行榜 (vivid glossy square cards + label below)
 * 5. 听过的 <歌手> 为你定制 (3-row borderless horizontal paged song columns + `...`)
 * 6. 歌单 (user/local playlists)
 * 7. 根据你喜欢的歌曲推荐 (3-row borderless song columns with gold star marker)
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
    listState: LazyListState = rememberLazyListState(),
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
    val todayLabel = remember {
        SimpleDateFormat("MM-dd", Locale.US).format(Date())
    }

    val dailyCover = state.ncmDailySongs.firstOrNull()?.artworkUrl
        ?: state.ncmPersonalizedPlaylists.firstOrNull()?.coverUrl.orEmpty()
    val radarCover = state.localFavorites.firstOrNull()?.artworkUrl
        ?: state.ncmRecommendedSongs.firstOrNull()?.artworkUrl
        ?: state.ncmPersonalizedPlaylists.getOrNull(1)?.coverUrl.orEmpty()
    val fmCover = state.ncmRecommendedSongs.getOrNull(1)?.artworkUrl
        ?: state.ncmPersonalizedPlaylists.getOrNull(2)?.coverUrl.orEmpty()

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

    val radarPlaylists = remember(state.ncmPersonalizedPlaylists) {
        state.ncmPersonalizedPlaylists.take(6)
    }
    val recPlaylists = remember(state.ncmPersonalizedPlaylists) {
        val tail = state.ncmPersonalizedPlaylists.drop(6)
        if (tail.isNotEmpty()) tail.take(10) else state.ncmPersonalizedPlaylists.take(10)
    }
    val userPlaylists = remember(state.ncmUserPlaylists, state.ncmPersonalizedPlaylists) {
        if (state.ncmUserPlaylists.isNotEmpty()) state.ncmUserPlaylists.take(10)
        else state.ncmPersonalizedPlaylists.take(6)
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPad, bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        // 1. Greeting + Tall Horizontal Portrait Hero Cards
        item("hero-row") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                RecommendSectionTitle(
                    title = greeting,
                    hPad = hPad,
                    large = true,
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = hPad),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item("card-daily") {
                        RecommendPortraitHeroCard(
                            badge = todayLabel,
                            title = if (state.ncmAccount == null && state.ncmDailySongs.isEmpty()) {
                                "登录后解锁每日推荐"
                            } else "符合你口味的新鲜好歌",
                            icon = FluentIcons.Sparkles,
                            coverUrl = dailyCover,
                            fallbackColors = listOf(Color(0xFF3E618C), Color(0xFF1C2D42)),
                            viewModel = viewModel,
                            onClick = {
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
                            },
                        )
                    }
                    item("card-radar") {
                        RecommendPortraitHeroCard(
                            badge = "私人雷达",
                            title = "你爱的歌值得反复聆听",
                            icon = FluentIcons.HeartFilled,
                            coverUrl = radarCover,
                            fallbackColors = listOf(Color(0xFF834A6C), Color(0xFF3D2234)),
                            viewModel = viewModel,
                            onClick = onStartHeartbeat,
                        )
                    }
                    item("card-fm") {
                        RecommendPortraitHeroCard(
                            badge = "私人 FM",
                            title = "无限随心漫游电台",
                            icon = FluentIcons.Cloud,
                            coverUrl = fmCover,
                            fallbackColors = listOf(Color(0xFF2D6A62), Color(0xFF163833)),
                            viewModel = viewModel,
                            onClick = onStartPersonalFm,
                        )
                    }
                }
            }
        }

        // 2. 雷达歌单
        if (radarPlaylists.isNotEmpty()) {
            item("radar-playlists") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RecommendSectionTitle("雷达歌单", hPad)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItemsIndexed(radarPlaylists, key = { _, p -> "radar-${p.id}" }) { _, pl ->
                            RecommendSquarePlaylistCard(
                                playlist = pl,
                                viewModel = viewModel,
                                subtitle = pl.creatorName.takeIf { it.isNotBlank() } ?: "每日动态更新",
                                showPlayCount = true,
                                onClick = { onOpenPlaylist(pl) },
                            )
                        }
                    }
                }
            }
        }

        // 3. 推荐歌单
        if (recPlaylists.isNotEmpty()) {
            item("rec-playlists") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RecommendSectionTitle("推荐歌单", hPad)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItemsIndexed(recPlaylists, key = { _, p -> "rec-${p.id}" }) { _, pl ->
                            RecommendSquarePlaylistCard(
                                playlist = pl,
                                viewModel = viewModel,
                                subtitle = null,
                                showPlayCount = true,
                                onClick = { onOpenPlaylist(pl) },
                            )
                        }
                    }
                }
            }
        }

        // 4. 排行榜
        if (state.ncmToplists.isNotEmpty()) {
            item("toplists") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RecommendSectionTitle("排行榜", hPad)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItemsIndexed(state.ncmToplists.take(10), key = { _, c -> "chart-${c.id}" }) { idx, chart ->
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

        // 5. 听过的 <歌手> 为你定制 (3-row borderless horizontal paged song columns)
        if (recSongPages.isNotEmpty()) {
            item("rec-songs") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val anchorArtist = state.listeningStats.topArtists.firstOrNull()?.artist
                        ?: state.ncmRecommendedSongs.firstOrNull()?.artists
                    val titleText = if (!anchorArtist.isNullOrBlank()) "听过的 $anchorArtist 为你定制" else "为你定制推荐歌曲"
                    RecommendSectionTitle(titleText, hPad)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        rowItemsIndexed(recSongPages, key = { i, _ -> "rec-page-$i" }) { _, page ->
                            RecommendFlatSongColumn(
                                songs = page,
                                favoriteIds = favoriteIds,
                                viewModel = viewModel,
                                showStarMarker = false,
                                onPlaySong = onPlaySong,
                                onMoreClick = onToggleFavorite,
                            )
                        }
                    }
                }
            }
        }

        // 6. 歌单
        if (userPlaylists.isNotEmpty()) {
            item("user-playlists") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RecommendSectionTitle("歌单", hPad)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItemsIndexed(userPlaylists, key = { _, p -> "upl-${p.id}" }) { _, pl ->
                            RecommendSquarePlaylistCard(
                                playlist = pl,
                                viewModel = viewModel,
                                subtitle = null,
                                showPlayCount = false,
                                onClick = { onOpenPlaylist(pl) },
                            )
                        }
                    }
                }
            }
        }

        // 7. 根据你喜欢的歌曲推荐 (3-row flat song columns with leading gold star)
        if (likedPickPages.isNotEmpty()) {
            item("liked-picks") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RecommendSectionTitle("根据你喜爱的歌曲推荐", hPad)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = hPad),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        rowItemsIndexed(likedPickPages, key = { i, _ -> "pick-page-$i" }) { _, page ->
                            RecommendFlatSongColumn(
                                songs = page,
                                favoriteIds = favoriteIds,
                                viewModel = viewModel,
                                showStarMarker = true,
                                onPlaySong = { song ->
                                    val all = likedPickPages.flatten()
                                    val idx = all.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                    onPlaySongList(all, idx)
                                },
                                onMoreClick = onToggleFavorite,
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
}

@Composable
private fun RecommendSectionTitle(
    title: String,
    hPad: Dp,
    large: Boolean = false,
) {
    FluentText(
        text = title,
        style = if (large) {
            FluentTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold)
        } else {
            FluentTheme.typography.title.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold)
        },
        color = FluentTheme.colors.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = hPad),
    )
}

@Composable
private fun RecommendPortraitHeroCard(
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
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .width(214.dp)
            .height(256.dp)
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
        // White label footer card (Comment #5)
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.94f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                FluentIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color(0xFF525252),
                    modifier = Modifier.size(13.dp),
                )
                FluentText(
                    text = badge,
                    style = FluentTheme.typography.caption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                    color = Color(0xFF525252),
                )
            }
            FluentText(
                text = title,
                style = FluentTheme.typography.subtitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                color = Color(0xFF1A1A1A),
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
    subtitle: String?,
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
            .width(132.dp)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(5.dp),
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
            style = FluentTheme.typography.caption.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
            color = colors.textPrimary,
            maxLines = if (subtitle != null) 1 else 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            FluentText(
                text = subtitle,
                style = FluentTheme.typography.badge.copy(fontSize = 11.sp),
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showPlayCount && playlist.playCount > 0L) {
            FluentText(
                text = formatPlayCount(playlist.playCount),
                style = FluentTheme.typography.badge.copy(fontSize = 10.5.sp),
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
        listOf(Color(0xFF4CD964), Color(0xFF1F9D55)),
        listOf(Color(0xFFFF8AC6), Color(0xFFE04FB3)),
        listOf(Color(0xFF4CA9FF), Color(0xFF28489C)),
        listOf(Color(0xFFFF6E61), Color(0xFFD93664)),
        listOf(Color(0xFF43C6AC), Color(0xFF1B8A72)),
    )
    val grad = palettes[index % palettes.size]
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .width(132.dp)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .background(Brush.linearGradient(grad))
                .border(1.dp, FluentTheme.colors.cardStroke, shape),
            contentAlignment = Alignment.Center,
        ) {
            // Soft glossy sheen matching Figure 1 chart tiles
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                        ),
                    ),
            )
            FluentText(
                text = chart.name.take(5),
                style = FluentTheme.typography.title.copy(fontWeight = FontWeight.Bold, fontSize = 19.sp),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FluentText(
            text = chart.name,
            style = FluentTheme.typography.caption.copy(fontSize = 12.5.sp),
            color = FluentTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RecommendFlatSongColumn(
    songs: List<NcmSong>,
    favoriteIds: Set<Long>,
    viewModel: PlayerViewModel,
    showStarMarker: Boolean,
    onPlaySong: (NcmSong) -> Unit,
    onMoreClick: (NcmSong) -> Unit,
) {
    val colors = FluentTheme.colors
    Column(modifier = Modifier.width(296.dp)) {
        songs.forEachIndexed { idx, song ->
            var bmp by remember(song.artworkUrl) { mutableStateOf<Bitmap?>(null) }
            LaunchedEffect(song.artworkUrl) {
                if (song.artworkUrl.isNotBlank()) bmp = viewModel.fetchArtworkBitmap(song.artworkUrl)
            }
            val isFav = song.id in favoriteIds
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPlaySong(song) }
                        .padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showStarMarker) {
                        FluentText(
                            text = if (isFav || idx == 0) "★" else " ",
                            style = FluentTheme.typography.badge.copy(fontSize = 11.sp),
                            color = Color(0xFFEAB308),
                            modifier = Modifier.width(14.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.accentContainer)
                            .border(1.dp, colors.cardStroke, RoundedCornerShape(6.dp)),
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
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        FluentText(
                            text = song.name,
                            style = FluentTheme.typography.bodyStrong.copy(fontSize = 13.5.sp),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        FluentText(
                            text = song.artists,
                            style = FluentTheme.typography.caption.copy(fontSize = 11.5.sp),
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FluentSubtleIconButton(
                        onClick = { onMoreClick(song) },
                        imageVector = FluentIcons.MoreHorizontal,
                        contentDescription = if (isFav) "取消收藏" else "更多操作",
                        tint = colors.textSecondary,
                        size = 30.dp,
                        iconSize = 16.dp,
                    )
                }
                if (idx < songs.lastIndex) {
                    FluentDivider(
                        color = colors.divider,
                        modifier = Modifier.padding(start = if (showStarMarker) 70.dp else 56.dp),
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
