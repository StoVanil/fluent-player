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
import io.github.zennmn.fluentplayer.PlayerUiState
import io.github.zennmn.fluentplayer.PlayerViewModel
import io.github.zennmn.fluentplayer.core.ncm.NcmPlaylist
import io.github.zennmn.fluentplayer.core.ncm.NcmSong
import io.github.zennmn.fluentplayer.ui.components.FluentCard
import io.github.zennmn.fluentplayer.ui.components.FluentIcon
import io.github.zennmn.fluentplayer.ui.components.FluentStandardButton
import io.github.zennmn.fluentplayer.ui.components.FluentSubtleIconButton
import io.github.zennmn.fluentplayer.ui.components.FluentText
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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topPad, bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // 1. Greeting + Dual Hero Carousel
        item("hero") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FluentText(
                    text = greeting,
                    style = FluentTheme.typography.titleLarge,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = hPad),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = hPad),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item("daily-hero") {
                        RecommendHeroCard(
                            badge = "每日推荐",
                            title = if (state.ncmDailySongs.isNotEmpty()) "今日限定好歌推荐" else "登录后解锁日推",
                            icon = FluentIcons.Sparkles,
                            coverUrl = dailyCover,
                            fallbackColors = listOf(Color(0xFF4A6FA5), Color(0xFF283C5E)),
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
                    item("heartbeat-hero") {
                        RecommendHeroCard(
                            badge = "心动模式",
                            title = "红心歌曲和相似推荐",
                            icon = FluentIcons.HeartFilled,
                            coverUrl = heartbeatCover,
                            fallbackColors = listOf(Color(0xFF5D466E), Color(0xFF2E223A)),
                            viewModel = viewModel,
                            onClick = onStartHeartbeat,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FluentStandardButton(
                        onClick = onStartPersonalFm,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        FluentText("私人 FM", style = FluentTheme.typography.caption, color = colors.accent)
                    }
                    FluentStandardButton(
                        onClick = onOpenStats,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        FluentText("听歌统计", style = FluentTheme.typography.caption, color = colors.textPrimary)
                    }
                    FluentStandardButton(
                        onClick = onOpenDownloads,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        FluentText("下载 (${state.downloadedSongs.size})", style = FluentTheme.typography.caption, color = colors.textPrimary)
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
