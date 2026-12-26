package io.github.zennmn.fluentplayer.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import io.github.zennmn.fluentplayer.BuildConfig
import io.github.zennmn.fluentplayer.core.AudioMetadata
import io.github.zennmn.fluentplayer.core.OnlineLyricCandidate
import io.github.zennmn.fluentplayer.core.OnlineLyricSource
import io.github.zennmn.fluentplayer.core.PlaybackQueueState
import io.github.zennmn.fluentplayer.core.PlayerActionButton
import io.github.zennmn.fluentplayer.core.PlayerCustomActions
import io.github.zennmn.fluentplayer.core.ncm.QrCodeMatrix
import io.github.zennmn.fluentplayer.formatFileSize
import io.github.zennmn.fluentplayer.formatTime
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme

@Composable
fun FluentQueueSheet(
    visible: Boolean,
    queue: PlaybackQueueState,
    fetchArtwork: suspend (String) -> Bitmap?,
    onDismiss: () -> Unit,
    onSelectTrack: (String) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onClearQueue: () -> Unit,
    onMoveUp: (String) -> Unit = {},
    onMoveDown: (String) -> Unit = {},
    onMoveToNext: (String) -> Unit = {},
    onMoveItem: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onShuffleUpcoming: () -> Unit = {},
    onClearExceptCurrent: () -> Unit = {},
) {
    val colors = FluentTheme.colors
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var draggingDeltaY by remember { mutableFloatStateOf(0f) }
    val latestOnMoveItem by rememberUpdatedState(onMoveItem)
    val latestQueueSize by rememberUpdatedState(queue.items.size)
    val edgeThresholdPx = with(density) { 56.dp.toPx() }
    val autoScrollStepPx = with(density) { 10.dp.toPx() }

    LaunchedEffect(visible) {
        if (visible && queue.currentIndex in queue.items.indices) {
            listState.scrollToItem((queue.currentIndex - 2).coerceAtLeast(0))
        }
    }

    FluentBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "播放队列",
        subtitle = "共 ${queue.items.size} 首 · 长按拖动排序 · 右滑下一首 / 左滑移除",
        headerAction = if (queue.items.isNotEmpty()) {
            {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (queue.currentIndex in queue.items.indices) {
                        FluentStandardButton(
                            onClick = {
                                scope.launch {
                                    listState.animateScrollToItem((queue.currentIndex - 2).coerceAtLeast(0))
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            FluentText("定位", style = FluentTheme.typography.caption, color = colors.accent)
                        }
                    }
                    if (queue.items.size > 2) {
                        FluentStandardButton(
                            onClick = onShuffleUpcoming,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            FluentText("打乱", style = FluentTheme.typography.caption, color = colors.textPrimary)
                        }
                    }
                    if (queue.items.size > 1 && queue.currentTrack != null) {
                        FluentStandardButton(
                            onClick = onClearExceptCurrent,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            FluentText("仅留当前", style = FluentTheme.typography.caption, color = colors.textSecondary)
                        }
                    }
                    FluentStandardButton(
                        onClick = onClearQueue,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                    ) {
                        FluentText("清空", style = FluentTheme.typography.caption, color = colors.danger)
                    }
                }
            }
        } else null,
    ) {
        if (queue.items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                FluentText(
                    text = "队列为空",
                    style = FluentTheme.typography.body,
                    color = colors.textSecondary,
                )
            }
        } else {
            val currentId = queue.currentTrack?.id
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .pointerInput(listState, latestQueueSize) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { offset ->
                                val hit = listState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                    offset.y.toInt() in info.offset..(info.offset + info.size)
                                }
                                if (hit != null && hit.index in 0 until latestQueueSize) {
                                    draggingIndex = hit.index
                                    draggingDeltaY = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            },
                            onDrag = { change, dragAmount ->
                                val curIdx = draggingIndex ?: return@detectDragGesturesAfterLongPress
                                change.consume()
                                draggingDeltaY += dragAmount.y

                                val visibleInfos = listState.layoutInfo.visibleItemsInfo
                                val currentInfo = visibleInfos.firstOrNull { it.index == curIdx }
                                if (currentInfo != null) {
                                    val draggedCenter = currentInfo.offset + currentInfo.size / 2f + draggingDeltaY
                                    val targetInfo = visibleInfos.firstOrNull { other ->
                                        other.index != curIdx &&
                                            draggedCenter >= other.offset &&
                                            draggedCenter <= other.offset + other.size
                                    }
                                    if (targetInfo != null && targetInfo.index in 0 until latestQueueSize) {
                                        val deltaOffset = (targetInfo.offset - currentInfo.offset).toFloat()
                                        latestOnMoveItem(curIdx, targetInfo.index)
                                        draggingIndex = targetInfo.index
                                        draggingDeltaY -= deltaOffset
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }

                                val viewportEnd = listState.layoutInfo.viewportEndOffset.toFloat()
                                val pointerY = change.position.y
                                when {
                                    pointerY < edgeThresholdPx -> {
                                        scope.launch { listState.scrollBy(-autoScrollStepPx) }
                                    }
                                    pointerY > viewportEnd - edgeThresholdPx -> {
                                        scope.launch { listState.scrollBy(autoScrollStepPx) }
                                    }
                                }
                            },
                            onDragEnd = {
                                draggingIndex = null
                                draggingDeltaY = 0f
                            },
                            onDragCancel = {
                                draggingIndex = null
                                draggingDeltaY = 0f
                            },
                        )
                    },
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(queue.items, key = { _, it -> it.id }) { idxInQueue, track ->
                    val isCurrent = track.id == currentId
                    val isDragging = draggingIndex == idxInQueue
                    FluentSwipeSongRow(
                        itemKey = track.id,
                        canSwipeRight = !isCurrent && queue.items.size > 1,
                        rightLabel = "下一首播放",
                        onSwipeRight = { onMoveToNext(track.id) },
                        canSwipeLeft = true,
                        leftLabel = "移出队列",
                        onSwipeLeft = { onRemoveTrack(track.id) },
                        enabled = draggingIndex == null,
                        modifier = Modifier
                            .zIndex(if (isDragging) 10f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) draggingDeltaY else 0f
                                val s = if (isDragging) 1.02f else 1f
                                scaleX = s
                                scaleY = s
                            },
                    ) {
                        FluentCard(
                            modifier = Modifier.fillMaxWidth(),
                            backgroundColor = when {
                                isDragging -> if (colors.isDark) colors.cardSecondary else Color.White
                                isCurrent -> colors.accentContainer
                                else -> colors.cardFill
                            },
                            borderColor = when {
                                isDragging -> colors.accent
                                isCurrent -> colors.accent.copy(alpha = 0.4f)
                                else -> colors.cardStroke
                            },
                            onClick = { onSelectTrack(track.id) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(22.dp)
                                        .clip(CircleShape)
                                        .background(if (isCurrent) colors.accent else Color.Transparent),
                                )
                                Spacer(Modifier.width(8.dp))
                                var thumb by remember(track.id, track.artworkUrl, track.metadata.artworkBytes) {
                                    val bytes = track.metadata.artworkBytes
                                    val decoded = if (bytes != null && bytes.isNotEmpty()) {
                                        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                                    } else null
                                    mutableStateOf(decoded)
                                }
                                LaunchedEffect(track.artworkUrl) {
                                    val url = track.artworkUrl
                                    if (thumb == null && !url.isNullOrBlank()) {
                                        thumb = fetchArtwork(url)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(colors.accentContainer)
                                        .border(1.dp, colors.controlStroke, RoundedCornerShape(4.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val bmp = thumb
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(38.dp),
                                        )
                                    } else {
                                        FluentIcon(
                                            imageVector = FluentIcons.MusicNote,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    FluentText(
                                        text = track.displayTitle,
                                        style = FluentTheme.typography.bodyStrong,
                                        color = if (isCurrent) colors.accent else colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    FluentText(
                                        text = track.displayArtist,
                                        style = FluentTheme.typography.caption,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (track.metadata.durationMs > 0L) {
                                    FluentText(
                                        text = formatTime(track.metadata.durationMs),
                                        style = FluentTheme.typography.badge,
                                        color = colors.textTertiary,
                                    )
                                    Spacer(Modifier.width(2.dp))
                                }
                                if (!isCurrent && queue.items.size > 1) {
                                    FluentSubtleIconButton(
                                        onClick = { onMoveToNext(track.id) },
                                        imageVector = FluentIcons.SkipNext,
                                        contentDescription = "下一首播放",
                                        tint = colors.accent,
                                        size = 26.dp,
                                        iconSize = 13.dp,
                                    )
                                }
                                if (idxInQueue > 0) {
                                    FluentSubtleIconButton(
                                        onClick = { onMoveUp(track.id) },
                                        imageVector = FluentIcons.ArrowUp,
                                        contentDescription = "上移",
                                        tint = colors.textSecondary,
                                        size = 26.dp,
                                        iconSize = 13.dp,
                                    )
                                }
                                if (idxInQueue in 0 until queue.items.lastIndex) {
                                    FluentSubtleIconButton(
                                        onClick = { onMoveDown(track.id) },
                                        imageVector = FluentIcons.ArrowDown,
                                        contentDescription = "下移",
                                        tint = colors.textSecondary,
                                        size = 26.dp,
                                        iconSize = 13.dp,
                                    )
                                }
                                FluentSubtleIconButton(
                                    onClick = { onRemoveTrack(track.id) },
                                    imageVector = FluentIcons.Close,
                                    contentDescription = "移除",
                                    tint = colors.textTertiary,
                                    size = 26.dp,
                                    iconSize = 13.dp,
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
fun FluentAudioTagsSheet(
    visible: Boolean,
    metadata: AudioMetadata,
    onDismiss: () -> Unit,
    onCopyAll: () -> Unit,
) {
    val colors = FluentTheme.colors
    val rows = remember(metadata) {
        buildList {
            add("标题" to metadata.title.ifBlank { "未知" })
            add("艺术家" to metadata.artist.ifBlank { "未知" })
            add("专辑" to metadata.album.ifBlank { "未知" })
            if (metadata.albumArtist.isNotBlank()) add("专辑艺术家" to metadata.albumArtist)
            if (metadata.year.isNotBlank()) add("年份" to metadata.year)
            if (metadata.genre.isNotBlank()) add("流派" to metadata.genre)
            if (metadata.trackNumber.isNotBlank()) add("音轨号" to metadata.trackNumber)
            if (metadata.durationMs > 0L) add("时长" to formatTime(metadata.durationMs))
            if (metadata.containerFormat.isNotBlank()) add("容器格式" to metadata.containerFormat)
            if (metadata.mimeType.isNotBlank()) add("MIME" to metadata.mimeType)
            if (metadata.bitrateBps > 0L) add("码率" to "${metadata.bitrateBps / 1000L} kbps")
            if (metadata.sampleRateHz > 0) add("采样率" to "${metadata.sampleRateHz} Hz")
            if (metadata.channelCount > 0) add("声道" to "${metadata.channelCount} ch")
            if (metadata.bitDepth > 0) add("位深" to "${metadata.bitDepth} bit")
            if (metadata.fileSizeBytes > 0L) add("文件大小" to formatFileSize(metadata.fileSizeBytes))
            if (metadata.codec.isNotBlank()) add("编码器" to metadata.codec)
            add(
                "内嵌歌词" to when {
                    metadata.embeddedSyncedLines.isNotEmpty() -> "SYLT 逐行 (${metadata.embeddedSyncedLines.size} 行)"
                    !metadata.embeddedLyrics.isNullOrBlank() -> "USLT/内嵌 (${metadata.embeddedLyrics.length} 字)"
                    else -> "无"
                },
            )
            if (metadata.comment.isNotBlank()) add("注释" to metadata.comment)
        }
    }

    FluentBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "音频标签详情",
        subtitle = metadata.title.ifBlank { "当前曲目" },
        headerAction = {
            FluentAccentButton(
                onClick = onCopyAll,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FluentIcon(
                        imageVector = FluentIcons.Copy,
                        contentDescription = null,
                        tint = colors.onAccent,
                        modifier = Modifier.size(12.dp),
                    )
                    FluentText(
                        text = "复制",
                        style = FluentTheme.typography.caption,
                        color = colors.onAccent,
                    )
                }
            }
        },
    ) {
        FluentCard(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(rows.indices.toList()) { idx ->
                    val (label, value) = rows[idx]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FluentText(
                            text = label,
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                            modifier = Modifier.width(86.dp),
                        )
                        FluentText(
                            text = value,
                            style = FluentTheme.typography.body,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (idx < rows.lastIndex) {
                        FluentDivider()
                    }
                }
            }
        }
    }
}

@Composable
fun FluentOnlineLyricsSheet(
    visible: Boolean,
    defaultQuery: String,
    isSearching: Boolean,
    results: List<OnlineLyricCandidate>,
    error: String?,
    onDismiss: () -> Unit,
    onSearch: (OnlineLyricSource, String) -> Unit,
    onApply: (OnlineLyricCandidate) -> Unit,
    onImportLocalLyrics: () -> Unit = {},
    onApplyEmbeddedLyrics: () -> Unit = {},
) {
    val colors = FluentTheme.colors
    val sources = remember {
        listOf(
            OnlineLyricSource.AUTO to "自动",
            OnlineLyricSource.NETEASE to "网易云",
            OnlineLyricSource.AMLL to "AMLL",
            OnlineLyricSource.QQ to "QQ",
            OnlineLyricSource.LRCLIB to "LrcLib",
        )
    }
    var selectedSourceIdx by remember { mutableIntStateOf(0) }
    var query by remember(visible, defaultQuery) { mutableStateOf(defaultQuery) }

    FluentBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "歌词选择",
        subtitle = "在线多源匹配 · 导入本地文件 · 音频内嵌歌词",
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FluentStandardButton(
                    onClick = { onDismiss(); onImportLocalLyrics() },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FluentIcon(
                            imageVector = FluentIcons.FolderOpen,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(14.dp),
                        )
                        FluentText("导入本地歌词", style = FluentTheme.typography.caption, color = colors.textPrimary, maxLines = 1, softWrap = false)
                    }
                }
                FluentStandardButton(
                    onClick = { onDismiss(); onApplyEmbeddedLyrics() },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FluentIcon(
                            imageVector = FluentIcons.Lyrics,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(14.dp),
                        )
                        FluentText("恢复内嵌歌词", style = FluentTheme.typography.caption, color = colors.textPrimary, maxLines = 1, softWrap = false)
                    }
                }
            }
            FluentDivider()
            FluentPivotTabs(
                tabs = sources.map { it.second },
                selectedIndex = selectedSourceIdx,
                onSelect = { selectedSourceIdx = it },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FluentTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "歌名 - 歌手",
                    onSearch = { onSearch(sources[selectedSourceIdx].first, query) },
                    modifier = Modifier.weight(1f),
                )
                FluentAccentButton(
                    onClick = { onSearch(sources[selectedSourceIdx].first, query) },
                    enabled = !isSearching && query.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    FluentText(
                        text = if (isSearching) "搜索中" else "搜索",
                        style = FluentTheme.typography.bodyStrong,
                        color = colors.onAccent,
                    )
                }
            }
            if (!error.isNullOrBlank()) {
                FluentText(
                    text = error,
                    style = FluentTheme.typography.caption,
                    color = colors.danger,
                )
            }
            if (results.isEmpty() && !isSearching && error.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    FluentText(
                        text = "点击搜索获取匹配歌词候选",
                        style = FluentTheme.typography.caption,
                        color = colors.textSecondary,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(results, key = { "${it.source.name}-${it.id}" }) { candidate ->
                        FluentCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onApply(candidate) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    FluentText(
                                        text = candidate.title,
                                        style = FluentTheme.typography.bodyStrong,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    FluentText(
                                        text = buildString {
                                            append(candidate.artist.ifBlank { "未知歌手" })
                                            if (candidate.album.isNotBlank()) {
                                                append(" · ")
                                                append(candidate.album)
                                            }
                                        },
                                        style = FluentTheme.typography.caption,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                FluentBadge(
                                    text = "${candidate.score} 分",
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

@Composable
fun FluentMoreMenuSheet(
    visible: Boolean,
    playbackSpeed: Float,
    pureMode: Boolean,
    incognitoMode: Boolean,
    hidePlayerTabBar: Boolean = false,
    playerControlsStyle: PlayerControlsStyle = PlayerControlsStyle.FLUENT,
    activePlayerTab: Int = 1,
    isCurrentNcmTrack: Boolean = false,
    isCurrentLocalFavorited: Boolean = false,
    favoriteMenuLabel: String? = null,
    onDismiss: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenOnlineLyrics: () -> Unit,
    onImportLyrics: () -> Unit,
    onApplyEmbedded: () -> Unit,
    onTogglePureMode: () -> Unit,
    onToggleIncognitoMode: () -> Unit,
    onTogglePlayerTab: () -> Unit = {},
    onToggleHideTabBar: () -> Unit = {},
    onToggleControlsStyle: () -> Unit = {},
    onToggleLyricsIntegrated: () -> Unit = {},
    lyricsIntegratedEnabled: Boolean = false,
    onOpenLyricTuning: () -> Unit = {},
    onOpenViperDsp: () -> Unit = {},
    viperEnabled: Boolean = false,
    onToggleLocalFavorite: () -> Unit = {},
    onOpenCustomizeButtons: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    sleepTimerLabel: String = "",
    isFmMode: Boolean = false,
    hasArtist: Boolean = false,
    hasAlbum: Boolean = false,
    placedActions: Set<PlayerActionButton> = emptySet(),
    onOpenComments: () -> Unit = {},
    onOpenWiki: () -> Unit = {},
    onRequestDownload: () -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},
    onOpenArtist: () -> Unit = {},
    onOpenAlbum: () -> Unit = {},
    onTrashFm: () -> Unit = {},
) {
    val colors = FluentTheme.colors
    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
    val menuItems = buildList<Triple<String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>> {
        if (isFmMode && isCurrentNcmTrack) {
            add(Triple("私人 FM · 不喜欢并跳过", FluentIcons.Close, { onDismiss(); onTrashFm() }))
        }
        if (PlayerActionButton.AUDIO_TAGS !in placedActions) {
            add(Triple("查看音频标签详情", FluentIcons.Info, { onDismiss(); onOpenTags() }))
        }
        if (PlayerActionButton.ONLINE_LYRICS !in placedActions) {
            add(Triple("歌词选择（在线 / 本地 / 内嵌）", FluentIcons.Lyrics, { onDismiss(); onOpenOnlineLyrics() }))
        }
        if (isCurrentNcmTrack && PlayerActionButton.FAVORITE !in placedActions) {
            add(
                Triple(
                    favoriteMenuLabel ?: if (isCurrentLocalFavorited) "取消收藏" else "加入收藏",
                    if (isCurrentLocalFavorited) FluentIcons.HeartFilled else FluentIcons.Heart,
                    { onDismiss(); onToggleLocalFavorite() },
                ),
            )
        }
        if (isCurrentNcmTrack && PlayerActionButton.COMMENTS !in placedActions) {
            add(Triple("歌曲评论", FluentIcons.Comment, { onDismiss(); onOpenComments() }))
        }
        if (isCurrentNcmTrack && PlayerActionButton.SONG_WIKI !in placedActions) {
            add(Triple("歌曲百科", FluentIcons.Info, { onDismiss(); onOpenWiki() }))
        }
        if (isCurrentNcmTrack && PlayerActionButton.DOWNLOAD !in placedActions) {
            add(Triple("按音质下载歌曲", FluentIcons.ArrowDown, { onDismiss(); onRequestDownload() }))
        }
        if (hasArtist) {
            add(Triple("查看歌手主页", FluentIcons.Library, { onDismiss(); onOpenArtist() }))
        }
        if (hasAlbum) {
            add(Triple("查看专辑详情", FluentIcons.Album, { onDismiss(); onOpenAlbum() }))
        }
        add(
            Triple(
                if (activePlayerTab == 0) "切换至歌词视图" else "切换至专辑封面视图",
                if (activePlayerTab == 0) FluentIcons.Lyrics else FluentIcons.Album,
                { onDismiss(); onTogglePlayerTab() },
            ),
        )
        add(
            Triple(
                if (lyricsIntegratedEnabled) "退出歌词集成排版（样式二）" else "开启歌词集成排版（样式二）",
                FluentIcons.Lyrics,
                { onDismiss(); onToggleLyricsIntegrated() },
            ),
        )
        add(
            Triple(
                if (playerControlsStyle == PlayerControlsStyle.MACOS_IMMERSIVE) {
                    "切换回默认 Fluent 控件"
                } else {
                    "切换至 Apple 沉浸白透控件"
                },
                FluentIcons.Dock,
                { onDismiss(); onToggleControlsStyle() },
            ),
        )
        add(
            Triple(
                if (hidePlayerTabBar) "显示「专辑/歌词」标签栏" else "隐藏「专辑/歌词」标签栏",
                FluentIcons.EyeOff,
                { onDismiss(); onToggleHideTabBar() },
            ),
        )
        if (PlayerActionButton.PURE_MODE !in placedActions) {
            add(
                Triple(
                    if (pureMode) "退出纯净歌词模式" else "进入纯净歌词模式",
                    FluentIcons.Sparkles,
                    { onDismiss(); onTogglePureMode() },
                ),
            )
        }
        if (PlayerActionButton.INCOGNITO !in placedActions) {
            add(
                Triple(
                    if (incognitoMode) "退出无痕模式（清理痕迹）" else "开启无痕模式（私人聆听）",
                    FluentIcons.Info,
                    { onDismiss(); onToggleIncognitoMode() },
                ),
            )
        }
        add(Triple("歌词外观与偏移调节", FluentIcons.TextFont, { onDismiss(); onOpenLyricTuning() }))
        if (PlayerActionButton.VIPER_DSP !in placedActions) {
            add(
                Triple(
                    if (viperEnabled) "ViPER4Android 调音（已启用）" else "ViPER4Android 调音",
                    FluentIcons.Equalizer,
                    { onDismiss(); onOpenViperDsp() },
                ),
            )
        }
        if (PlayerActionButton.SLEEP_TIMER !in placedActions) {
            add(
                Triple(
                    if (sleepTimerLabel.isNotBlank()) "定时关闭（$sleepTimerLabel）" else "定时关闭",
                    FluentIcons.Timer,
                    { onDismiss(); onOpenSleepTimer() },
                ),
            )
        }
        add(Triple("自定义播放页按钮", FluentIcons.Settings, { onDismiss(); onOpenCustomizeButtons() }))
    }

    FluentBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "更多操作",
        subtitle = "已自动隐藏播放页现有快捷入口",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FluentCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    menuItems.forEachIndexed { idx, (title, icon, action) ->
                        MenuActionRow(title = title, icon = icon, onClick = action)
                        if (idx < menuItems.lastIndex) {
                            FluentDivider()
                        }
                    }
                }
            }
            FluentCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FluentIcon(
                            imageVector = FluentIcons.Speed,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        FluentText(
                            text = "播放倍速",
                            style = FluentTheme.typography.bodyStrong,
                            color = colors.textPrimary,
                        )
                    }
                    val idx = speeds.indexOfFirst { kotlin.math.abs(it - playbackSpeed) < 0.05f }.coerceAtLeast(1)
                    FluentPivotTabs(
                        tabs = speeds.map { "${it}x" },
                        selectedIndex = idx,
                        onSelect = { onSetSpeed(speeds[it]) },
                    )
                }
            }
        }
    }
}

@Composable
fun FluentCustomizeButtonsSheet(
    visible: Boolean,
    topRightActions: List<PlayerActionButton>,
    bottomActions: List<PlayerActionButton>,
    titleRightActions: List<PlayerActionButton> = PlayerCustomActions.DefaultTitleRightActions,
    onDismiss: () -> Unit,
    onToggleTopRight: (PlayerActionButton) -> Unit,
    onMoveTopRight: (PlayerActionButton, Int) -> Unit,
    onToggleTitleRight: (PlayerActionButton) -> Unit = {},
    onMoveTitleRight: (PlayerActionButton, Int) -> Unit = { _, _ -> },
    onToggleBottom: (PlayerActionButton) -> Unit,
    onMoveBottom: (PlayerActionButton, Int) -> Unit,
    onResetDefaults: () -> Unit,
) {
    val colors = FluentTheme.colors
    var selectedTab by remember { mutableIntStateOf(0) }

    FluentBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "自定义播放页按钮",
        subtitle = "支持右上角、曲名右侧及底部按钮自定义",
        headerAction = {
            FluentStandardButton(
                onClick = onResetDefaults,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
            ) {
                FluentText(
                    text = "恢复默认",
                    style = FluentTheme.typography.caption,
                    color = colors.textPrimary,
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FluentPivotTabs(
                tabs = listOf("右上角", "曲名右侧", "底部按钮"),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
            )

            val isTopRight = selectedTab == 0
            val isTitleRight = selectedTab == 1
            val activeList = when (selectedTab) {
                0 -> topRightActions
                1 -> titleRightActions
                else -> bottomActions
            }
            val pool = when (selectedTab) {
                0 -> PlayerCustomActions.SelectableTopRightPool
                1 -> PlayerCustomActions.SelectableTitleRightPool
                else -> PlayerCustomActions.SelectableBottomPool
            }
            val limitHint = when (selectedTab) {
                0 -> "可选 0~${PlayerCustomActions.MAX_TOP_RIGHT_CUSTOM} 个快捷按钮（末尾固定保留「更多」）"
                1 -> "可选 0~${PlayerCustomActions.MAX_TITLE_RIGHT_ACTIONS} 个曲名右侧按钮（作用于三种播放页）"
                else -> "可选 ${PlayerCustomActions.MIN_BOTTOM_ACTIONS}~${PlayerCustomActions.MAX_BOTTOM_ACTIONS} 个底部快捷按钮"
            }

            FluentCard(
                modifier = Modifier.fillMaxWidth(),
                backgroundColor = colors.cardSecondary,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FluentText(
                        text = "当前顺序预览",
                        style = FluentTheme.typography.caption,
                        color = colors.textSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        activeList.forEach { btn ->
                            val isLockedMore = btn == PlayerActionButton.MORE
                            FluentBadge(
                                text = if (isLockedMore) "${btn.shortLabel} *" else btn.shortLabel,
                                containerColor = if (isLockedMore) colors.accent else colors.accentContainer,
                                contentColor = if (isLockedMore) colors.onAccent else colors.accent,
                            )
                        }
                    }
                    FluentText(
                        text = limitHint,
                        style = FluentTheme.typography.badge,
                        color = colors.textTertiary,
                    )
                }
            }

            FluentCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (isTopRight) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FluentIcon(
                                imageVector = FluentIcons.MoreHorizontal,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                FluentText(
                                    text = "更多菜单（...）",
                                    style = FluentTheme.typography.bodyStrong,
                                    color = colors.textPrimary,
                                )
                                FluentText(
                                    text = "必选 · 始终固定在右上角最右侧",
                                    style = FluentTheme.typography.badge,
                                    color = colors.textTertiary,
                                )
                            }
                            FluentBadge(
                                text = "必选",
                                containerColor = colors.accentContainer,
                                contentColor = colors.accent,
                            )
                        }
                        FluentDivider()
                    }

                    val selectableActive = if (isTitleRight) activeList else activeList.filter { it != PlayerActionButton.MORE }
                    pool.forEachIndexed { idx, action ->
                        val activeIdx = selectableActive.indexOf(action)
                        val isSelected = activeIdx >= 0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    when {
                                        isTopRight -> onToggleTopRight(action)
                                        isTitleRight -> onToggleTitleRight(action)
                                        else -> onToggleBottom(action)
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FluentIcon(
                                imageVector = playerActionIcon(action),
                                contentDescription = null,
                                tint = if (isSelected) colors.accent else colors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                            FluentText(
                                text = action.label,
                                style = FluentTheme.typography.bodyStrong,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected && selectableActive.size > 1) {
                                FluentStandardButton(
                                    onClick = {
                                        when {
                                            isTopRight -> onMoveTopRight(action, -1)
                                            isTitleRight -> onMoveTitleRight(action, -1)
                                            else -> onMoveBottom(action, -1)
                                        }
                                    },
                                    enabled = activeIdx > 0,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    FluentText(
                                        text = "前移",
                                        style = FluentTheme.typography.badge,
                                        color = if (activeIdx > 0) colors.textPrimary else colors.textTertiary,
                                    )
                                }
                                FluentStandardButton(
                                    onClick = {
                                        when {
                                            isTopRight -> onMoveTopRight(action, 1)
                                            isTitleRight -> onMoveTitleRight(action, 1)
                                            else -> onMoveBottom(action, 1)
                                        }
                                    },
                                    enabled = activeIdx < selectableActive.lastIndex,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    FluentText(
                                        text = "后移",
                                        style = FluentTheme.typography.badge,
                                        color = if (activeIdx < selectableActive.lastIndex) colors.textPrimary else colors.textTertiary,
                                    )
                                }
                            }
                            FluentToggleSwitch(
                                checked = isSelected,
                                onCheckedChange = {
                                    when {
                                        isTopRight -> onToggleTopRight(action)
                                        isTitleRight -> onToggleTitleRight(action)
                                        else -> onToggleBottom(action)
                                    }
                                },
                            )
                        }
                        if (idx < pool.lastIndex) {
                            FluentDivider()
                        }
                    }
                }
            }
        }
    }
}

private fun playerActionIcon(action: PlayerActionButton) = when (action) {
    PlayerActionButton.QUEUE -> FluentIcons.Queue
    PlayerActionButton.ONLINE_LYRICS -> FluentIcons.Search
    PlayerActionButton.AUDIO_TAGS -> FluentIcons.Info
    PlayerActionButton.IMPORT_LYRICS -> FluentIcons.FolderOpen
    PlayerActionButton.PURE_MODE -> FluentIcons.Lyrics
    PlayerActionButton.INCOGNITO -> FluentIcons.Info
    PlayerActionButton.REPEAT_MODE -> FluentIcons.RepeatAll
    PlayerActionButton.SPEED -> FluentIcons.Speed
    PlayerActionButton.EMBEDDED_LYRICS -> FluentIcons.Sparkles
    PlayerActionButton.FAVORITE -> FluentIcons.Heart
    PlayerActionButton.COMMENTS -> FluentIcons.Comment
    PlayerActionButton.SONG_WIKI -> FluentIcons.Info
    PlayerActionButton.DOWNLOAD -> FluentIcons.ArrowDown
    PlayerActionButton.SLEEP_TIMER -> FluentIcons.Timer
    PlayerActionButton.VIPER_DSP -> FluentIcons.Equalizer
    PlayerActionButton.MORE -> FluentIcons.MoreHorizontal
}

@Composable
private fun MenuActionRow(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    val colors = FluentTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.accentContainer),
            contentAlignment = Alignment.Center,
        ) {
            FluentIcon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(15.dp),
            )
        }
        FluentText(
            text = title,
            style = FluentTheme.typography.bodyStrong,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        FluentIcon(
            imageVector = FluentIcons.ChevronRight,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
fun FluentNcmLoginSheet(
    visible: Boolean,
    forVipSlot: Boolean = false,
    qrUrl: String?,
    qrStatusText: String,
    isCheckingCookie: Boolean,
    phoneAuthBusy: Boolean = false,
    phoneAuthError: String? = null,
    smsCooldownSec: Int = 0,
    onClearPhoneError: () -> Unit = {},
    onSendSmsCode: (phone: String, countryCode: String) -> Unit = { _, _ -> },
    onLoginWithSms: (phone: String, countryCode: String, code: String) -> Unit = { _, _, _ -> },
    onLoginWithPassword: (phone: String, countryCode: String, password: String) -> Unit = { _, _, _ -> },
    onDismiss: () -> Unit,
    onStartQr: () -> Unit,
    onCopyQrUrl: (String) -> Unit,
    onLoginWithCookie: (String) -> Unit,
) {
    val colors = FluentTheme.colors
    var selectedTab by remember { mutableIntStateOf(0) } // 0: 手机号, 1: 二维码, 2: Cookie
    var phoneMethodTab by remember { mutableIntStateOf(0) } // 0: 短信验证码, 1: 密码登录
    var countryCode by remember { mutableStateOf("86") }
    var phoneInput by remember { mutableStateOf("") }
    var smsCodeInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var cookieInput by remember { mutableStateOf("") }

    LaunchedEffect(visible, selectedTab, forVipSlot) {
        if (visible && selectedTab == 1) {
            onStartQr()
        }
    }

    FluentBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = if (forVipSlot) "绑定共享 VIP 播放账号" else "登录网易云音乐",
        subtitle = if (forVipSlot) "仅用于获取 VIP 音频流链接，听歌记录与收藏保持隔离" else "支持手机号登录（移植 MeiloX 流程）、二维码与 Cookie",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FluentPivotTabs(
                tabs = listOf("手机号登录", "二维码", "Cookie"),
                selectedIndex = selectedTab,
                onSelect = {
                    selectedTab = it
                    onClearPhoneError()
                },
                modifier = Modifier.fillMaxWidth(),
            )

            when (selectedTab) {
                0 -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FluentPivotTabs(
                            tabs = listOf("短信验证码", "密码登录"),
                            selectedIndex = phoneMethodTab,
                            onSelect = {
                                phoneMethodTab = it
                                onClearPhoneError()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(74.dp)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(FluentTheme.shapes.controlRadius))
                                    .background(colors.controlFill)
                                    .border(1.dp, colors.controlStroke, RoundedCornerShape(FluentTheme.shapes.controlRadius))
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    FluentText("+", style = FluentTheme.typography.bodyStrong, color = colors.textSecondary)
                                    BasicTextField(
                                        value = countryCode,
                                        onValueChange = { raw ->
                                            countryCode = raw.filter(Char::isDigit).take(4)
                                            onClearPhoneError()
                                        },
                                        singleLine = true,
                                        textStyle = FluentTheme.typography.bodyStrong.copy(color = colors.textPrimary),
                                        cursorBrush = SolidColor(colors.accent),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(FluentTheme.shapes.controlRadius))
                                    .background(colors.controlFill)
                                    .border(1.dp, colors.controlStroke, RoundedCornerShape(FluentTheme.shapes.controlRadius))
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (phoneInput.isEmpty()) {
                                    FluentText("输入手机号", style = FluentTheme.typography.body, color = colors.textTertiary)
                                }
                                BasicTextField(
                                    value = phoneInput,
                                    onValueChange = { raw ->
                                        phoneInput = raw.filter(Char::isDigit).take(15)
                                        onClearPhoneError()
                                    },
                                    singleLine = true,
                                    textStyle = FluentTheme.typography.body.copy(color = colors.textPrimary),
                                    cursorBrush = SolidColor(colors.accent),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        if (phoneMethodTab == 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(FluentTheme.shapes.controlRadius))
                                        .background(colors.controlFill)
                                        .border(1.dp, colors.controlStroke, RoundedCornerShape(FluentTheme.shapes.controlRadius))
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (smsCodeInput.isEmpty()) {
                                        FluentText("短信验证码", style = FluentTheme.typography.body, color = colors.textTertiary)
                                    }
                                    BasicTextField(
                                        value = smsCodeInput,
                                        onValueChange = { raw ->
                                            smsCodeInput = raw.filter(Char::isDigit).take(8)
                                            onClearPhoneError()
                                        },
                                        singleLine = true,
                                        textStyle = FluentTheme.typography.body.copy(color = colors.textPrimary),
                                        cursorBrush = SolidColor(colors.accent),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                FluentStandardButton(
                                    onClick = { onSendSmsCode(phoneInput, countryCode.ifBlank { "86" }) },
                                    enabled = !phoneAuthBusy && smsCooldownSec == 0 && phoneInput.length >= 6,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    FluentText(
                                        text = if (smsCooldownSec > 0) "${smsCooldownSec}s 后重发" else "获取验证码",
                                        style = FluentTheme.typography.caption,
                                        color = if (!phoneAuthBusy && smsCooldownSec == 0 && phoneInput.length >= 6) colors.accent else colors.textTertiary,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(FluentTheme.shapes.controlRadius))
                                    .background(colors.controlFill)
                                    .border(1.dp, colors.controlStroke, RoundedCornerShape(FluentTheme.shapes.controlRadius))
                                    .padding(start = 12.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (passwordInput.isEmpty()) {
                                        FluentText("输入网易云密码", style = FluentTheme.typography.body, color = colors.textTertiary)
                                    }
                                    BasicTextField(
                                        value = passwordInput,
                                        onValueChange = {
                                            passwordInput = it
                                            onClearPhoneError()
                                        },
                                        singleLine = true,
                                        textStyle = FluentTheme.typography.body.copy(color = colors.textPrimary),
                                        cursorBrush = SolidColor(colors.accent),
                                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                FluentSubtleIconButton(
                                    onClick = { showPassword = !showPassword },
                                    imageVector = if (showPassword) FluentIcons.EyeOff else FluentIcons.Info,
                                    contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                                    tint = colors.textSecondary,
                                    size = 30.dp,
                                    iconSize = 15.dp,
                                )
                            }
                        }

                        if (!phoneAuthError.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(FluentTheme.shapes.controlRadius))
                                    .background(colors.danger.copy(alpha = 0.12f))
                                    .border(1.dp, colors.danger.copy(alpha = 0.35f), RoundedCornerShape(FluentTheme.shapes.controlRadius))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                FluentText(phoneAuthError, style = FluentTheme.typography.caption, color = colors.danger)
                            }
                        }

                        FluentAccentButton(
                            onClick = {
                                val ct = countryCode.ifBlank { "86" }
                                if (phoneMethodTab == 0) {
                                    onLoginWithSms(phoneInput, ct, smsCodeInput)
                                } else {
                                    onLoginWithPassword(phoneInput, ct, passwordInput)
                                }
                            },
                            enabled = !phoneAuthBusy && phoneInput.length >= 6 &&
                                if (phoneMethodTab == 0) smsCodeInput.length >= 4 else passwordInput.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            FluentText(
                                text = if (phoneAuthBusy) "登录中…" else "登录",
                                style = FluentTheme.typography.bodyStrong,
                                color = colors.onAccent,
                            )
                        }

                        FluentCard(
                            modifier = Modifier.fillMaxWidth(),
                            backgroundColor = colors.cardSecondary,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                FluentText("登录提示", style = FluentTheme.typography.caption, color = colors.textPrimary)
                                FluentText(
                                    text = if (phoneMethodTab == 0) {
                                        "与 MeiloX 一致支持国际区号 + 短信验证码登录；若网易云提示环境验证或发送受限，请切换至「二维码」扫码登录。"
                                    } else {
                                        "密码经本地 MD5 摘要后通过 WEAPI 提交，不保存明文；若触发风控校验请改用「短信验证码」或「二维码」。"
                                    },
                                    style = FluentTheme.typography.badge,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                    }
                }
                1 -> {
                    val matrix = remember(qrUrl) {
                        qrUrl?.takeIf { it.isNotBlank() }?.let { runCatching { QrCodeMatrix.encode(it) }.getOrNull() }
                    }
                    if (matrix != null) {
                        Box(
                            modifier = Modifier
                                .size(216.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                                .padding(14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.size(188.dp)) {
                                val cell = size.width / matrix.size.toFloat()
                                for (y in 0 until matrix.size) {
                                    for (x in 0 until matrix.size) {
                                        if (matrix.get(x, y)) {
                                            drawRect(
                                                color = Color.Black,
                                                topLeft = Offset(x * cell, y * cell),
                                                size = Size(cell + 0.5f, cell + 0.5f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        FluentCard(
                            modifier = Modifier.size(200.dp),
                            contentPadding = PaddingValues(16.dp),
                        ) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                FluentText(
                                    text = qrStatusText.ifBlank { "准备中..." },
                                    style = FluentTheme.typography.caption,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                    }

                    FluentText(
                        text = qrStatusText.ifBlank { "请使用网易云音乐 App 扫码确认" },
                        style = FluentTheme.typography.bodyStrong,
                        color = colors.textPrimary,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FluentStandardButton(onClick = onStartQr) {
                            FluentText(
                                text = "刷新二维码",
                                style = FluentTheme.typography.bodyStrong,
                                color = colors.textPrimary,
                            )
                        }
                        if (!qrUrl.isNullOrBlank()) {
                            FluentAccentButton(onClick = { onCopyQrUrl(qrUrl) }) {
                                FluentText(
                                    text = "复制扫码链接",
                                    style = FluentTheme.typography.bodyStrong,
                                    color = colors.onAccent,
                                )
                            }
                        }
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FluentText(
                            text = "粘贴包含 MUSIC_U 的 Cookie 字符串（或直接粘贴 MUSIC_U 的值）：",
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                        )
                        FluentTextField(
                            value = cookieInput,
                            onValueChange = { cookieInput = it },
                            placeholder = "MUSIC_U=...",
                            leadingIcon = FluentIcons.Info,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        FluentAccentButton(
                            onClick = { onLoginWithCookie(cookieInput) },
                            enabled = !isCheckingCookie && cookieInput.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            FluentText(
                                text = if (isCheckingCookie) "验证中..." else "验证并登录",
                                style = FluentTheme.typography.bodyStrong,
                                color = colors.onAccent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FluentAboutDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
) {
    val colors = FluentTheme.colors
    FluentDialog(
        visible = visible,
        onDismiss = onDismiss,
        title = "关于 FluentLyric",
        content = {
            FluentText(
                text = "版本：${BuildConfig.VERSION_NAME}（官方 Fluent 图标 + ViPER4Android 调音 + GitHub 自动更新 + 开源版）",
                style = FluentTheme.typography.bodyStrong,
                color = colors.textPrimary,
            )
            FluentText(
                text = "• UI 设计：纯 Compose 自绘微软 Fluent 2 材质（Mica / Acrylic、4dp 控件圆角、8dp 卡片高光边线、同心圆滑块、Accent 指示条）",
                style = FluentTheme.typography.caption,
                color = colors.textSecondary,
            )
            FluentText(
                text = "• 歌词引擎：LyricKt 原生 RecyclerView + RenderNode 逐字渲染",
                style = FluentTheme.typography.caption,
                color = colors.textSecondary,
            )
            FluentText(
                text = "• 增强能力：移植自 Folia 的 ID3 GBK 乱码修复、KRC/QRC 解密、LRC 伪逐字时间轴、CJK 语义断行与多源在线歌词匹配",
                style = FluentTheme.typography.caption,
                color = colors.textSecondary,
            )
            FluentText(
                text = "• 音频调音：集成 ViPER4Android 10 段 IIR EQ、ViPER Bass / Clarity、声场与差分环绕、电子管 6N1J、混响、Cure Tech+、AGC 与 FET 软限幅",
                style = FluentTheme.typography.caption,
                color = colors.textSecondary,
            )
            FluentText(
                text = "• 歌词交互：单击切换封面/歌词 · 双击歌词跳转 · 长按歌词复制（含上下控件精确边距裁切）",
                style = FluentTheme.typography.caption,
                color = colors.textSecondary,
            )
            FluentText(
                text = "• 开源协议：AGPL-3.0-only · github.com/${BuildConfig.GITHUB_REPO}（支持 GitHub Releases 应用内自动检查、下载与安装更新）",
                style = FluentTheme.typography.caption,
                color = colors.textSecondary,
            )
        },
        actions = {
            FluentAccentButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            ) {
                FluentText(
                    text = "确定",
                    style = FluentTheme.typography.bodyStrong,
                    color = colors.onAccent,
                )
            }
        },
    )
}
