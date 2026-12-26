package io.github.zennmn.fluentplayer.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.unit.dp
import io.github.zennmn.fluentplayer.core.ActiveDownloadTask
import io.github.zennmn.fluentplayer.core.DownloadStatus
import io.github.zennmn.fluentplayer.core.DownloadedSongRecord
import io.github.zennmn.fluentplayer.core.ListeningStatsSnapshot
import io.github.zennmn.fluentplayer.core.ncm.NcmAudioQuality
import io.github.zennmn.fluentplayer.core.ncm.NcmComment
import io.github.zennmn.fluentplayer.core.ncm.NcmCommentsPage
import io.github.zennmn.fluentplayer.core.ncm.NcmSong
import io.github.zennmn.fluentplayer.core.ncm.NcmSongWiki
import io.github.zennmn.fluentplayer.core.ncm.NcmUserPlayRecordItem
import io.github.zennmn.fluentplayer.formatFileSize
import io.github.zennmn.fluentplayer.formatTime
import io.github.zennmn.fluentplayer.ui.screens.NcmArtworkThumbnail
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme

@Composable
fun FluentSongCommentsSheet(
    song: NcmSong?,
    page: NcmCommentsPage?,
    loading: Boolean,
    error: String?,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onOpenUser: (Long) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val colors = FluentTheme.colors
    var tab by remember(song?.id) { mutableIntStateOf(0) }

    FluentBottomSheet(
        visible = song != null,
        onDismiss = onDismiss,
        title = "歌曲评论",
        subtitle = song?.let { "${it.name} · 共 ${page?.total ?: 0} 条" },
    ) {
        if (error != null && page == null) {
            FluentCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FluentText(error, style = FluentTheme.typography.caption, color = colors.danger)
                    FluentAccentButton(onClick = onRetry) {
                        FluentText("重试", style = FluentTheme.typography.caption, color = colors.onAccent)
                    }
                }
            }
            return@FluentBottomSheet
        }

        FluentPivotTabs(
            tabs = listOf(
                "热评 (${page?.hotComments?.size ?: 0})",
                "最新 (${page?.comments?.size ?: 0})",
            ),
            selectedIndex = tab,
            onSelect = { tab = it },
        )
        Spacer(Modifier.height(8.dp))

        val list = if (tab == 0) page?.hotComments.orEmpty() else page?.comments.orEmpty()
        if (loading && list.isEmpty()) {
            FluentCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                FluentText("正在加载网易云评论…", style = FluentTheme.typography.caption, color = colors.textSecondary)
            }
        } else if (list.isEmpty()) {
            FluentCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                FluentText("暂无评论内容", style = FluentTheme.typography.caption, color = colors.textSecondary)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(list, key = { "${tab}_${it.id}" }) { comment ->
                    CommentRowCard(comment = comment, onOpenUser = onOpenUser)
                }
                if (tab == 1 && page?.hasMore == true) {
                    item(key = "comments_more") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            FluentStandardButton(
                                onClick = onLoadMore,
                                enabled = !loading,
                            ) {
                                FluentText(
                                    text = if (loading) "加载中…" else "加载更多评论",
                                    style = FluentTheme.typography.caption,
                                    color = colors.textPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentRowCard(
    comment: NcmComment,
    onOpenUser: (Long) -> Unit = {},
) {
    val colors = FluentTheme.colors
    FluentCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (comment.userId > 0L) Modifier.clickable { onOpenUser(comment.userId) }
                        else Modifier,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NcmArtworkThumbnail(
                    url = comment.userAvatar,
                    size = 30.dp,
                    cornerRadius = 15.dp,
                    lowRes = true,
                )
                Column(modifier = Modifier.weight(1f)) {
                    FluentText(
                        text = comment.userName,
                        style = FluentTheme.typography.bodyStrong,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (comment.timeStr.isNotBlank()) {
                        FluentText(
                            text = comment.timeStr,
                            style = FluentTheme.typography.badge,
                            color = colors.textTertiary,
                        )
                    }
                }
                if (comment.likedCount > 0L) {
                    FluentBadge(
                        text = "♥ ${comment.likedCount}",
                        containerColor = colors.accentContainer,
                        contentColor = colors.accent,
                    )
                }
            }
            FluentText(
                text = comment.content,
                style = FluentTheme.typography.body,
                color = colors.textPrimary,
            )
            if (comment.repliedContent.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.controlFill)
                        .border(1.dp, colors.controlStroke, RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    FluentText(
                        text = "@${comment.repliedUser}：${comment.repliedContent}",
                        style = FluentTheme.typography.caption,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FluentSongWikiSheet(
    song: NcmSong?,
    wiki: NcmSongWiki?,
    loading: Boolean,
    error: String?,
    onOpenArtist: ((Long) -> Unit)?,
    onOpenAlbum: ((Long) -> Unit)?,
    onDismiss: () -> Unit,
) {
    val colors = FluentTheme.colors
    FluentBottomSheet(
        visible = song != null,
        onDismiss = onDismiss,
        title = "歌曲百科",
        subtitle = song?.let { "${it.name} — ${it.artists}" },
    ) {
        if (loading && wiki == null) {
            FluentCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                FluentText("正在加载歌曲百科…", style = FluentTheme.typography.caption, color = colors.textSecondary)
            }
            return@FluentBottomSheet
        }
        if (error != null && wiki == null) {
            FluentCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                FluentText(error, style = FluentTheme.typography.caption, color = colors.danger)
            }
            return@FluentBottomSheet
        }
        val info = wiki ?: return@FluentBottomSheet

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val pills = (info.genres + info.languages + info.tags +
                listOfNotNull(
                    info.bpm.takeIf { it.isNotBlank() }?.let { "BPM $it" },
                    info.publishTime.takeIf { it.isNotBlank() },
                )).distinct()
            if (pills.isNotEmpty()) {
                item(key = "wiki_pills") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        pills.forEach { label ->
                            FluentBadge(
                                text = label,
                                containerColor = colors.accentContainer,
                                contentColor = colors.accent,
                            )
                        }
                    }
                }
            }
            if ((song != null && song.artistId > 0L && onOpenArtist != null) ||
                (song != null && song.albumId > 0L && onOpenAlbum != null)
            ) {
                item(key = "wiki_nav") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (song.artistId > 0L && onOpenArtist != null) {
                            FluentStandardButton(onClick = { onDismiss(); onOpenArtist(song.artistId) }) {
                                FluentText("查看歌手主页", style = FluentTheme.typography.caption, color = colors.textPrimary)
                            }
                        }
                        if (song.albumId > 0L && onOpenAlbum != null) {
                            FluentStandardButton(onClick = { onDismiss(); onOpenAlbum(song.albumId) }) {
                                FluentText("查看专辑详情", style = FluentTheme.typography.caption, color = colors.textPrimary)
                            }
                        }
                    }
                }
            }
            items(info.blocks, key = { it.title }) { block ->
                FluentCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FluentText(block.title, style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                        FluentText(block.content, style = FluentTheme.typography.caption, color = colors.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun FluentListeningStatsSheet(
    visible: Boolean,
    localStats: ListeningStatsSnapshot,
    ncmWeek: List<NcmUserPlayRecordItem>,
    ncmAll: List<NcmUserPlayRecordItem>,
    loadingNcm: Boolean,
    hasNcmAccount: Boolean,
    onPlayNcmSong: (NcmSong) -> Unit,
    onClearLocal: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FluentTheme.colors
    var tab by remember { mutableIntStateOf(0) }
    val tabs = if (hasNcmAccount) listOf("本地统计", "本周排行", "历史排行") else listOf("本地统计")

    FluentBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "听歌统计",
        subtitle = "本地累计 ${formatDurationHours(localStats.totalDurationMs)} · ${localStats.totalPlayCount} 次播放",
        headerAction = {
            if (tab == 0 && localStats.totalPlayCount > 0) {
                FluentStandardButton(
                    onClick = onClearLocal,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    FluentText("清空", style = FluentTheme.typography.caption, color = colors.danger)
                }
            }
        },
    ) {
        if (tabs.size > 1) {
            FluentPivotTabs(
                tabs = tabs,
                selectedIndex = tab.coerceIn(0, tabs.lastIndex),
                onSelect = { tab = it },
            )
            Spacer(Modifier.height(8.dp))
        }

        when (tab) {
            0 -> LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (localStats.dailyStats.isNotEmpty()) {
                    item(key = "stats_daily") {
                        val maxMs = localStats.dailyStats.maxOf { it.durationMs }.coerceAtLeast(1L)
                        FluentCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                FluentText("近 7 天收听趋势", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(78.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    localStats.dailyStats.forEach { day ->
                                        val hRatio = (day.durationMs.toFloat() / maxMs.toFloat()).coerceIn(0.08f, 1f)
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Bottom,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(18.dp)
                                                    .height((50f * hRatio).dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(colors.accent),
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            FluentText(
                                                text = day.dateKey.takeLast(5),
                                                style = FluentTheme.typography.badge,
                                                color = colors.textTertiary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (localStats.topArtists.isNotEmpty()) {
                    item(key = "stats_artists_header") {
                        FluentText("常听歌手", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    }
                    itemsIndexed(localStats.topArtists.take(5), key = { _, a -> "stat_art_${a.artist}" }) { idx, a ->
                        FluentCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FluentBadge(
                                    text = "#${idx + 1}",
                                    containerColor = colors.accentContainer,
                                    contentColor = colors.accent,
                                )
                                FluentText(
                                    text = a.artist,
                                    style = FluentTheme.typography.bodyStrong,
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                FluentText(
                                    text = "${a.playCount} 次 · ${formatDurationHours(a.totalDurationMs)}",
                                    style = FluentTheme.typography.caption,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                    }
                }
                if (localStats.topTracks.isNotEmpty()) {
                    item(key = "stats_tracks_header") {
                        FluentText("单曲收听榜", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    }
                    itemsIndexed(localStats.topTracks.take(15), key = { _, t -> "stat_trk_${t.key}" }) { idx, t ->
                        FluentCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FluentText("${idx + 1}", style = FluentTheme.typography.badge, color = colors.accent)
                                Column(modifier = Modifier.weight(1f)) {
                                    FluentText(t.title, style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    FluentText(t.artist, style = FluentTheme.typography.caption, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                FluentText(
                                    text = "${t.playCount}次 · ${formatDurationHours(t.totalDurationMs)}",
                                    style = FluentTheme.typography.badge,
                                    color = colors.textTertiary,
                                )
                            }
                        }
                    }
                }
                if (localStats.topTracks.isEmpty()) {
                    item(key = "stats_empty") {
                        FluentCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                            FluentText("暂无本地收听数据，播放歌曲后会自动累计。", style = FluentTheme.typography.caption, color = colors.textSecondary)
                        }
                    }
                }
            }
            else -> {
                val records = if (tab == 1) ncmWeek else ncmAll
                if (loadingNcm && records.isEmpty()) {
                    FluentCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        FluentText("正在获取网易云听歌排行…", style = FluentTheme.typography.caption, color = colors.textSecondary)
                    }
                } else if (records.isEmpty()) {
                    FluentCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        FluentText("暂无网易云排行数据（可能受账号隐私设置影响）。", style = FluentTheme.typography.caption, color = colors.textSecondary)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(records, key = { _, r -> "ncm_rec_${tab}_${r.song.id}" }) { idx, rec ->
                            FluentCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onPlayNcmSong(rec.song) },
                                contentPadding = PaddingValues(10.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FluentText("${idx + 1}", style = FluentTheme.typography.badge, color = colors.accent)
                                    NcmArtworkThumbnail(url = rec.song.artworkUrl, size = 40.dp, cornerRadius = 5.dp, lowRes = true)
                                    Column(modifier = Modifier.weight(1f)) {
                                        FluentText(rec.song.name, style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        FluentText(rec.song.artists, style = FluentTheme.typography.caption, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    FluentBadge(
                                        text = if (rec.playCount > 0) "${rec.playCount} 次" else "评分 ${rec.score}",
                                        containerColor = colors.accentContainer,
                                        contentColor = colors.accent,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FluentSleepTimerSheet(
    visible: Boolean,
    remainingMs: Long,
    stopAfterCurrent: Boolean,
    onStartMinutes: (Int) -> Unit,
    onToggleStopAfterCurrent: (Boolean) -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FluentTheme.colors
    var customMinutes by remember { mutableStateOf("25") }
    val active = remainingMs > 0L || stopAfterCurrent

    FluentBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "定时关闭",
        subtitle = when {
            remainingMs > 0L -> "将在 ${formatTime(remainingMs)} 后停止播放"
            stopAfterCurrent -> "将在当前曲目播放完成后停止"
            else -> "未开启定时关闭"
        },
        headerAction = {
            if (active) {
                FluentStandardButton(
                    onClick = onCancelTimer,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    FluentText("取消定时", style = FluentTheme.typography.caption, color = colors.danger)
                }
            }
        },
    ) {
        FluentCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FluentText("快捷时长", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(15, 30, 45, 60, 90, 120).forEach { min ->
                        FluentStandardButton(
                            onClick = { onStartMinutes(min) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            FluentText("$min 分钟", style = FluentTheme.typography.caption, color = colors.textPrimary)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FluentTextField(
                        value = customMinutes,
                        onValueChange = { s -> customMinutes = s.filter { it.isDigit() }.take(3) },
                        placeholder = "自定义分钟 (1-240)",
                        leadingIcon = FluentIcons.Timer,
                        modifier = Modifier.weight(1f),
                    )
                    FluentAccentButton(
                        onClick = {
                            val m = customMinutes.toIntOrNull()
                            if (m != null && m in 1..240) onStartMinutes(m)
                        },
                    ) {
                        FluentText("设定", style = FluentTheme.typography.caption, color = colors.onAccent)
                    }
                }
                FluentDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleStopAfterCurrent(!stopAfterCurrent) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FluentText("播完当前曲目后停止", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                        FluentText("不打断正在听的这首歌", style = FluentTheme.typography.caption, color = colors.textSecondary)
                    }
                    FluentToggleSwitch(checked = stopAfterCurrent, onCheckedChange = onToggleStopAfterCurrent)
                }
            }
        }
    }
}

@Composable
fun FluentDownloadQualityDialog(
    song: NcmSong?,
    defaultQuality: NcmAudioQuality,
    onSelectQuality: (NcmSong, NcmAudioQuality) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FluentTheme.colors
    FluentDialog(
        visible = song != null,
        onDismiss = onDismiss,
        title = "选择下载音质",
        content = {
            if (song != null) {
                FluentText(
                    text = "${song.name} — ${song.artists}",
                    style = FluentTheme.typography.bodyStrong,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                NcmAudioQuality.entries.forEach { q ->
                    FluentCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            onSelectQuality(song, q)
                            onDismiss()
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            FluentText(
                                text = q.label,
                                style = FluentTheme.typography.bodyStrong,
                                color = if (q == defaultQuality) colors.accent else colors.textPrimary,
                            )
                            if (q == defaultQuality) {
                                FluentBadge(text = "默认", containerColor = colors.accentContainer, contentColor = colors.accent)
                            }
                        }
                    }
                }
            }
        },
        actions = {
            FluentStandardButton(onClick = onDismiss) {
                FluentText("取消", style = FluentTheme.typography.caption, color = colors.textPrimary)
            }
        },
    )
}

@Composable
fun FluentDownloadManageSheet(
    visible: Boolean,
    activeDownloads: List<ActiveDownloadTask>,
    completedSongs: List<DownloadedSongRecord>,
    onCancelTask: (Long) -> Unit,
    onPlayCompleted: (DownloadedSongRecord) -> Unit,
    onDeleteCompleted: (Long) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FluentTheme.colors
    val totalBytes = completedSongs.sumOf { it.fileSizeBytes }

    FluentBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "下载管理",
        subtitle = "已下载 ${completedSongs.size} 首 · 共 ${formatFileSize(totalBytes)}",
        headerAction = {
            if (completedSongs.isNotEmpty()) {
                FluentStandardButton(
                    onClick = onClearAll,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    FluentText("清空", style = FluentTheme.typography.caption, color = colors.danger)
                }
            }
        },
    ) {
        if (activeDownloads.isEmpty() && completedSongs.isEmpty()) {
            FluentCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                FluentText("暂无下载任务，可在歌曲更多操作中选择按音质下载。", style = FluentTheme.typography.caption, color = colors.textSecondary)
            }
            return@FluentBottomSheet
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (activeDownloads.isNotEmpty()) {
                item(key = "dl_active_header") {
                    FluentText("进行中 (${activeDownloads.size})", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                }
                items(activeDownloads, key = { "dl_act_${it.song.id}" }) { task ->
                    FluentCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    FluentText(task.song.name, style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val statusText = when (task.status) {
                                        DownloadStatus.QUEUED -> "等待获取链接…"
                                        DownloadStatus.DOWNLOADING -> "${task.quality.label} · ${(task.progress * 100f).toInt()}%"
                                        DownloadStatus.FAILED -> task.errorMessage ?: "下载失败"
                                        DownloadStatus.COMPLETED -> "已完成"
                                    }
                                    FluentText(
                                        text = statusText,
                                        style = FluentTheme.typography.caption,
                                        color = if (task.status == DownloadStatus.FAILED) colors.danger else colors.textSecondary,
                                    )
                                }
                                FluentSubtleIconButton(
                                    onClick = { onCancelTask(task.song.id) },
                                    imageVector = FluentIcons.Close,
                                    contentDescription = "取消",
                                    tint = colors.textTertiary,
                                    size = 30.dp,
                                    iconSize = 14.dp,
                                )
                            }
                            if (task.status == DownloadStatus.DOWNLOADING) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(colors.textPrimary.copy(alpha = 0.12f)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(task.progress.coerceIn(0.02f, 1f))
                                            .height(4.dp)
                                            .background(colors.accent),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (completedSongs.isNotEmpty()) {
                item(key = "dl_done_header") {
                    FluentText("已完成 (${completedSongs.size})", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                }
                items(completedSongs, key = { "dl_done_${it.songId}" }) { rec ->
                    FluentCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onPlayCompleted(rec) },
                        contentPadding = PaddingValues(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NcmArtworkThumbnail(url = rec.artworkUrl, size = 40.dp, cornerRadius = 5.dp, lowRes = true)
                            Column(modifier = Modifier.weight(1f)) {
                                FluentText(rec.name, style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                FluentText(
                                    text = "${rec.artists} · ${rec.qualityLabel} · ${formatFileSize(rec.fileSizeBytes)}",
                                    style = FluentTheme.typography.caption,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            FluentSubtleIconButton(
                                onClick = { onDeleteCompleted(rec.songId) },
                                imageVector = FluentIcons.Delete,
                                contentDescription = "删除",
                                tint = colors.danger,
                                size = 30.dp,
                                iconSize = 15.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatDurationHours(ms: Long): String {
    val totalMin = (ms / 60_000L).coerceAtLeast(0L)
    return if (totalMin >= 60L) {
        "${totalMin / 60L}小时${totalMin % 60L}分"
    } else {
        "$totalMin 分钟"
    }
}
