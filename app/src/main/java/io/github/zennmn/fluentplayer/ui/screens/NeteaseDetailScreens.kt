package io.github.zennmn.fluentplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.zennmn.fluentplayer.core.ncm.NcmAlbum
import io.github.zennmn.fluentplayer.core.ncm.NcmAlbumDetail
import io.github.zennmn.fluentplayer.core.ncm.NcmArtistDetail
import io.github.zennmn.fluentplayer.core.ncm.NcmSong
import io.github.zennmn.fluentplayer.formatTime
import io.github.zennmn.fluentplayer.ui.components.CardRevealOrigin
import io.github.zennmn.fluentplayer.ui.components.FluentAccentButton
import io.github.zennmn.fluentplayer.ui.components.FluentBadge
import io.github.zennmn.fluentplayer.ui.components.FluentCard
import io.github.zennmn.fluentplayer.ui.components.FluentIcon
import io.github.zennmn.fluentplayer.ui.components.FluentPivotTabs
import io.github.zennmn.fluentplayer.ui.components.FluentStandardButton
import io.github.zennmn.fluentplayer.ui.components.FluentSubtleIconButton
import io.github.zennmn.fluentplayer.ui.components.FluentText
import io.github.zennmn.fluentplayer.ui.components.fluentCardReveal
import io.github.zennmn.fluentplayer.ui.components.rememberListScrollVelocity
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ArtistDetailScreen(
    detail: NcmArtistDetail,
    favoriteIds: Set<Long>,
    cardRevealOrigin: CardRevealOrigin,
    topPadding: Dp,
    bottomPadding: Dp,
    horizontalPadding: Dp,
    onBack: () -> Unit,
    onPlaySongs: (List<NcmSong>, Int) -> Unit,
    onPlayNext: (NcmSong) -> Unit,
    onToggleFavorite: (NcmSong) -> Unit,
    onOpenAlbum: (NcmAlbum) -> Unit,
    onOpenComments: (NcmSong) -> Unit,
    onOpenWiki: (NcmSong) -> Unit,
    onRequestDownload: (NcmSong) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    var subTab by remember(detail.artist.id) { mutableIntStateOf(0) }
    var expandBio by remember(detail.artist.id) { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val velocity = rememberListScrollVelocity(listState)
    val revealedKeys = remember(detail.artist.id, subTab) { mutableSetOf<Any>() }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = horizontalPadding,
            end = horizontalPadding,
            top = topPadding,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "artist_header") {
            FluentCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        NcmArtworkThumbnail(
                            url = detail.artist.avatarUrl,
                            size = 64.dp,
                            cornerRadius = 32.dp,
                            lowRes = velocity.isFastScrolling,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            FluentText(
                                text = detail.artist.name,
                                style = FluentTheme.typography.title,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (detail.artist.alias.isNotBlank()) {
                                FluentText(
                                    text = detail.artist.alias,
                                    style = FluentTheme.typography.caption,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            FluentText(
                                text = "单曲 ${detail.artist.musicSize} · 专辑 ${detail.artist.albumSize}",
                                style = FluentTheme.typography.badge,
                                color = colors.textTertiary,
                            )
                        }
                        FluentSubtleIconButton(
                            onClick = onBack,
                            imageVector = FluentIcons.ArrowLeft,
                            contentDescription = "返回",
                            tint = colors.textPrimary,
                            size = 34.dp,
                            iconSize = 18.dp,
                        )
                    }
                    if (detail.artist.briefDesc.isNotBlank()) {
                        FluentText(
                            text = detail.artist.briefDesc,
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                            maxLines = if (expandBio) 12 else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { expandBio = !expandBio },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FluentAccentButton(
                            onClick = { onPlaySongs(detail.hotSongs, 0) },
                            enabled = detail.hotSongs.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            FluentText("播放热门 (${detail.hotSongs.size})", style = FluentTheme.typography.caption, color = colors.onAccent)
                        }
                        FluentStandardButton(
                            onClick = onBack,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            FluentText("返回", style = FluentTheme.typography.caption, color = colors.textPrimary)
                        }
                    }
                }
            }
        }

        item(key = "artist_tabs") {
            FluentPivotTabs(
                tabs = listOf("热门单曲 (${detail.hotSongs.size})", "专辑 (${detail.albums.size})"),
                selectedIndex = subTab,
                onSelect = { subTab = it },
            )
        }

        if (subTab == 0) {
            itemsIndexed(
                items = detail.hotSongs,
                key = { _, s -> "artist_song_${s.id}" },
                contentType = { _, _ -> "ncm_song" },
            ) { idx, song ->
                NcmDetailSongRow(
                    song = song,
                    index = idx,
                    isFavorited = song.id in favoriteIds,
                    lowResArtwork = velocity.isFastScrolling,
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
                        revealedKeys = revealedKeys,
                        scrollSpeedDpPerSec = velocity.scrollSpeedDpPerSec,
                    ),
                )
            }
        } else {
            itemsIndexed(
                items = detail.albums,
                key = { _, a -> "artist_album_${a.id}" },
                contentType = { _, _ -> "ncm_album" },
            ) { idx, album ->
                FluentCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fluentCardReveal(
                            itemKey = "artist_album_${album.id}",
                            index = idx,
                            columns = 1,
                            origin = cardRevealOrigin,
                            revealedKeys = revealedKeys,
                            scrollSpeedDpPerSec = velocity.scrollSpeedDpPerSec,
                        ),
                    onClick = { onOpenAlbum(album) },
                    contentPadding = PaddingValues(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NcmArtworkThumbnail(
                            url = album.coverUrl,
                            size = 52.dp,
                            cornerRadius = 6.dp,
                            lowRes = velocity.isFastScrolling,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            FluentText(
                                text = album.name,
                                style = FluentTheme.typography.bodyStrong,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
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
                        FluentIcon(
                            imageVector = FluentIcons.ChevronRight,
                            contentDescription = null,
                            tint = colors.textTertiary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AlbumDetailScreen(
    detail: NcmAlbumDetail,
    favoriteIds: Set<Long>,
    cardRevealOrigin: CardRevealOrigin,
    topPadding: Dp,
    bottomPadding: Dp,
    horizontalPadding: Dp,
    onBack: () -> Unit,
    onOpenArtist: (Long) -> Unit,
    onPlaySongs: (List<NcmSong>, Int) -> Unit,
    onPlayNext: (NcmSong) -> Unit,
    onToggleFavorite: (NcmSong) -> Unit,
    onOpenComments: (NcmSong) -> Unit,
    onOpenWiki: (NcmSong) -> Unit,
    onRequestDownload: (NcmSong) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    var expandDesc by remember(detail.album.id) { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val velocity = rememberListScrollVelocity(listState)
    val revealedKeys = remember(detail.album.id) { mutableSetOf<Any>() }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = horizontalPadding,
            end = horizontalPadding,
            top = topPadding,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "album_header") {
            FluentCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        NcmArtworkThumbnail(
                            url = detail.album.coverUrl,
                            size = 76.dp,
                            cornerRadius = 8.dp,
                            lowRes = false,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            FluentText(
                                text = detail.album.name,
                                style = FluentTheme.typography.title,
                                color = colors.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            FluentText(
                                text = detail.album.artistName,
                                style = FluentTheme.typography.bodyStrong,
                                color = colors.accent,
                                modifier = Modifier.clickable(enabled = detail.album.artistId > 0L) {
                                    onOpenArtist(detail.album.artistId)
                                },
                            )
                            val meta = listOfNotNull(
                                formatPublishDate(detail.album.publishTimeMs).takeIf { it.isNotBlank() },
                                detail.album.company.takeIf { it.isNotBlank() },
                            ).joinToString(" · ")
                            if (meta.isNotBlank()) {
                                FluentText(
                                    text = meta,
                                    style = FluentTheme.typography.badge,
                                    color = colors.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (detail.album.description.isNotBlank()) {
                        FluentText(
                            text = detail.album.description,
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                            maxLines = if (expandDesc) 12 else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { expandDesc = !expandDesc },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FluentAccentButton(
                            onClick = { onPlaySongs(detail.songs, 0) },
                            enabled = detail.songs.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            FluentText("播放全部 (${detail.songs.size})", style = FluentTheme.typography.caption, color = colors.onAccent)
                        }
                        FluentStandardButton(
                            onClick = onBack,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            FluentText("返回", style = FluentTheme.typography.caption, color = colors.textPrimary)
                        }
                    }
                }
            }
        }

        itemsIndexed(
            items = detail.songs,
            key = { _, s -> "album_song_${s.id}" },
            contentType = { _, _ -> "ncm_song" },
        ) { idx, song ->
            NcmDetailSongRow(
                song = song,
                index = idx,
                isFavorited = song.id in favoriteIds,
                lowResArtwork = velocity.isFastScrolling,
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
                    revealedKeys = revealedKeys,
                    scrollSpeedDpPerSec = velocity.scrollSpeedDpPerSec,
                ),
            )
        }
    }
}

@Composable
internal fun NcmDetailSongRow(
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
    var expandedActions by remember(song.id) { mutableStateOf(false) }

    FluentCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier.width(22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    FluentText(
                        text = "${index + 1}",
                        style = FluentTheme.typography.badge,
                        color = colors.textTertiary,
                    )
                }
                NcmArtworkThumbnail(
                    url = song.artworkUrl,
                    size = 42.dp,
                    cornerRadius = 5.dp,
                    lowRes = lowResArtwork,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FluentText(
                            text = song.name,
                            style = FluentTheme.typography.bodyStrong,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (song.isVipOnly) {
                            FluentBadge(
                                text = "VIP",
                                containerColor = colors.accentContainer,
                                contentColor = colors.accent,
                            )
                        }
                    }
                    FluentText(
                        text = "${song.artists}${if (song.durationMs > 0L) " · ${formatTime(song.durationMs)}" else ""}",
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
                    tint = if (isFavorited) colors.danger else colors.textTertiary,
                    size = 30.dp,
                    iconSize = 15.dp,
                )
                FluentSubtleIconButton(
                    onClick = { expandedActions = !expandedActions },
                    imageVector = FluentIcons.MoreHorizontal,
                    contentDescription = "更多操作",
                    tint = colors.textSecondary,
                    size = 30.dp,
                    iconSize = 15.dp,
                )
            }
            if (expandedActions) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FluentStandardButton(
                        onClick = {
                            expandedActions = false
                            onPlayNext()
                        },
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        FluentText("下一首", style = FluentTheme.typography.badge, color = colors.textPrimary)
                    }
                    FluentStandardButton(
                        onClick = {
                            expandedActions = false
                            onOpenComments()
                        },
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        FluentText("评论", style = FluentTheme.typography.badge, color = colors.textPrimary)
                    }
                    FluentStandardButton(
                        onClick = {
                            expandedActions = false
                            onOpenWiki()
                        },
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        FluentText("百科", style = FluentTheme.typography.badge, color = colors.textPrimary)
                    }
                    FluentStandardButton(
                        onClick = {
                            expandedActions = false
                            onRequestDownload()
                        },
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        FluentText("下载", style = FluentTheme.typography.badge, color = colors.accent)
                    }
                }
            }
        }
    }
}

private fun formatPublishDate(timeMs: Long): String {
    if (timeMs <= 0L) return ""
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timeMs))
    }.getOrDefault("")
}
