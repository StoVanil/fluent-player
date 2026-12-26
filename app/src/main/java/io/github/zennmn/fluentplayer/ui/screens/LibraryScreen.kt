package io.github.zennmn.fluentplayer.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.rememberHazeState
import io.github.zennmn.fluentplayer.ui.components.conditionalHazeSource
import io.github.zennmn.fluentplayer.core.LocalMediaScanner
import io.github.zennmn.fluentplayer.core.TrackItem
import io.github.zennmn.fluentplayer.formatTime
import io.github.zennmn.fluentplayer.ui.components.CardRevealOrigin
import io.github.zennmn.fluentplayer.ui.components.FluentAccentButton
import io.github.zennmn.fluentplayer.ui.components.FluentAcrylicSurface
import io.github.zennmn.fluentplayer.ui.components.FluentBadge
import io.github.zennmn.fluentplayer.ui.components.FluentCard
import io.github.zennmn.fluentplayer.ui.components.FluentCollapsingHeroHeader
import io.github.zennmn.fluentplayer.ui.components.FluentIcon
import io.github.zennmn.fluentplayer.ui.components.FluentStandardButton
import io.github.zennmn.fluentplayer.ui.components.FluentSubtleIconButton
import io.github.zennmn.fluentplayer.ui.components.FluentSwipeSongRow
import io.github.zennmn.fluentplayer.ui.components.FluentText
import io.github.zennmn.fluentplayer.ui.components.FluentTextField
import io.github.zennmn.fluentplayer.ui.components.HeroBannerMode
import io.github.zennmn.fluentplayer.BuildConfig
import io.github.zennmn.fluentplayer.ui.components.LocalMotionCurvePreset
import io.github.zennmn.fluentplayer.ui.components.fluentCardReveal
import io.github.zennmn.fluentplayer.ui.components.fluentCrossfadeTransition
import io.github.zennmn.fluentplayer.ui.components.rememberGridScrollVelocity
import io.github.zennmn.fluentplayer.ui.components.rememberListScrollVelocity
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import io.github.zennmn.fluentplayer.ui.theme.LocalFluentWindowInfo

@Composable
fun LibraryScreen(
    tracks: List<TrackItem>,
    currentTrackId: String?,
    incognitoMode: Boolean,
    acrylicEnabled: Boolean,
    doubleColumn: Boolean,
    cardRevealOrigin: CardRevealOrigin,
    bottomInsetPadding: PaddingValues,
    onToggleDoubleColumn: () -> Unit,
    onImportAudio: () -> Unit,
    onScanLocalLibrary: () -> Unit = {},
    onLoadDemo: () -> Unit,
    onSelectTrack: (String) -> Unit,
    onOpenTrackTags: (String) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onPlayNext: (TrackItem) -> Unit = {},
    heroTitleBarEnabled: Boolean = true,
    heroBannerMode: HeroBannerMode = HeroBannerMode.DEFAULT_RIBBON,
    heroBannerBitmap: android.graphics.Bitmap? = null,
    heroDefaultCollapsed: Boolean = false,
    externalViewMode: Int? = null,
    onOpenDrawer: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    val windowInfo = LocalFluentWindowInfo.current
    val density = LocalDensity.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var viewMode by rememberSaveable { mutableIntStateOf(externalViewMode ?: 0) } // 0 = 全部, 1 = 文件夹
    androidx.compose.runtime.LaunchedEffect(externalViewMode) {
        if (externalViewMode != null) viewMode = externalViewMode
    }
    var selectedFolderPath by rememberSaveable { mutableStateOf<String?>(null) }
    var headerHeightPx by remember { mutableIntStateOf(0) }
    var manuallyCollapsed by rememberSaveable(heroDefaultCollapsed) { mutableStateOf(heroDefaultCollapsed) }
    val listHazeState = rememberHazeState()

    val folders = remember(tracks) { LocalMediaScanner.groupTracksByFolder(tracks) }
    val activeTracks = remember(tracks, viewMode, selectedFolderPath, folders) {
        if (viewMode == 1 && selectedFolderPath != null) {
            folders.firstOrNull { it.path == selectedFolderPath }?.tracks.orEmpty()
        } else {
            tracks
        }
    }
    val filteredItems = remember(activeTracks, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) activeTracks
        else activeTracks.filter { track ->
            track.displayTitle.lowercase().contains(q) ||
                track.displayArtist.lowercase().contains(q) ||
                track.metadata.album.lowercase().contains(q)
        }
    }

    val effectiveColumns = when {
        doubleColumn -> if (windowInfo.libraryColumns >= 3) windowInfo.libraryColumns else 2
        else -> 1
    }
    val useCompactGridCard = effectiveColumns >= 2 && !windowInfo.isWide
    val hPad = if (windowInfo.isWide) 20.dp else 16.dp
    val listBottomPad = bottomInsetPadding.calculateBottomPadding() + 14.dp
    val useCompactMobileHeader = !windowInfo.isWide && onOpenDrawer != null

    val renderLibraryBody: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { headerTopPad ->
        // Scrollable content underneath header
        if (viewMode == 1 && selectedFolderPath == null && folders.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .conditionalHazeSource(listHazeState),
                contentPadding = PaddingValues(
                    start = hPad,
                    end = hPad,
                    top = headerTopPad,
                    bottom = listBottomPad,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(folders, key = { _, f -> f.path }) { _, folder ->
                    FluentCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { selectedFolderPath = folder.path },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.accentContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                FluentIcon(
                                    imageVector = FluentIcons.FolderOpen,
                                    contentDescription = "文件夹",
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                FluentText(
                                    text = folder.name,
                                    style = FluentTheme.typography.bodyStrong,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                FluentText(
                                    text = "${folder.tracks.size} 首 · ${folder.path}",
                                    style = FluentTheme.typography.badge,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            FluentIcon(
                                imageVector = FluentIcons.ChevronRight,
                                contentDescription = null,
                                tint = colors.textTertiary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
        } else if (filteredItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = headerTopPad, bottom = listBottomPad, start = hPad, end = hPad),
                contentAlignment = Alignment.Center,
            ) {
                FluentCard(
                    modifier = Modifier.fillMaxWidth(if (windowInfo.isWide) 0.72f else 1f),
                    contentPadding = PaddingValues(if (windowInfo.isShortHeight) 16.dp else 24.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (windowInfo.isShortHeight) 6.dp else 10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (windowInfo.isShortHeight) 42.dp else 52.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.accentContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            FluentIcon(
                                imageVector = FluentIcons.MusicNote,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(if (windowInfo.isShortHeight) 22.dp else 26.dp),
                            )
                        }
                        FluentText(
                            text = if (tracks.isEmpty()) "曲库还是空的" else "未找到匹配曲目",
                            style = FluentTheme.typography.title,
                            color = colors.textPrimary,
                        )
                        FluentText(
                            text = if (tracks.isEmpty()) {
                                "支持本地 FLAC / MP3 / M4A / WAV 与自动乱码修复"
                            } else {
                                "试试调整搜索关键词"
                            },
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                        )
                        if (tracks.isEmpty()) {
                            Spacer(Modifier.height(2.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FluentAccentButton(onClick = onImportAudio) {
                                    FluentText(
                                        text = "导入本地音频",
                                        style = FluentTheme.typography.bodyStrong,
                                        color = colors.onAccent,
                                    )
                                }
                                FluentStandardButton(onClick = onLoadDemo) {
                                    FluentText(
                                        text = "加载示例曲",
                                        style = FluentTheme.typography.bodyStrong,
                                        color = colors.textPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val curvePreset = LocalMotionCurvePreset.current
            AnimatedContent(
                targetState = effectiveColumns,
                transitionSpec = { fluentCrossfadeTransition(preset = curvePreset) },
                modifier = Modifier.fillMaxSize(),
                label = "libraryColumnsMode",
            ) { cols ->
                if (cols >= 2) {
                    val gridState = rememberLazyGridState()
                    val velocity = rememberGridScrollVelocity(gridState)
                    val revealedKeys = remember(cols, cardRevealOrigin) { mutableSetOf<Any>() }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        state = gridState,
                        modifier = Modifier
                            .fillMaxSize()
                            .conditionalHazeSource(listHazeState),
                        contentPadding = PaddingValues(
                            start = hPad,
                            end = hPad,
                            top = headerTopPad,
                            bottom = listBottomPad,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        gridItemsIndexed(
                            items = filteredItems,
                            key = { _, item -> item.id },
                            contentType = { _, _ -> if (useCompactGridCard) "track_grid" else "track_row" },
                        ) { index, track ->
                            val animMod = Modifier
                                .animateItem()
                                .fluentCardReveal(
                                    itemKey = track.id,
                                    index = index,
                                    columns = cols,
                                    origin = cardRevealOrigin,
                                    revealedKeys = revealedKeys,
                                    scrollSpeedDpPerSec = velocity.scrollSpeedDpPerSec,
                                )
                            if (useCompactGridCard) {
                                FluentTrackGridCard(
                                    track = track,
                                    isCurrent = track.id == currentTrackId,
                                    onClick = { onSelectTrack(track.id) },
                                    onOpenTags = { onOpenTrackTags(track.id) },
                                    onRemove = { onRemoveTrack(track.id) },
                                    modifier = animMod,
                                )
                            } else {
                                FluentTrackRow(
                                    track = track,
                                    isCurrent = track.id == currentTrackId,
                                    onClick = { onSelectTrack(track.id) },
                                    onOpenTags = { onOpenTrackTags(track.id) },
                                    onRemove = { onRemoveTrack(track.id) },
                                    modifier = animMod,
                                )
                            }
                        }
                    }
                } else {
                    val listState = rememberLazyListState()
                    val velocity = rememberListScrollVelocity(listState)
                    val revealedKeys = remember(cardRevealOrigin) { mutableSetOf<Any>() }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .conditionalHazeSource(listHazeState),
                        contentPadding = PaddingValues(
                            start = hPad,
                            end = hPad,
                            top = headerTopPad,
                            bottom = listBottomPad,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(
                            items = filteredItems,
                            key = { _, item -> item.id },
                            contentType = { _, _ -> "track_row" },
                        ) { index, track ->
                            FluentSwipeSongRow(
                                itemKey = track.id,
                                canSwipeRight = track.id != currentTrackId,
                                rightLabel = "下一首播放",
                                onSwipeRight = { onPlayNext(track) },
                                canSwipeLeft = true,
                                leftLabel = "移除",
                                onSwipeLeft = { onRemoveTrack(track.id) },
                                modifier = Modifier
                                    .animateItem()
                                    .fluentCardReveal(
                                        itemKey = track.id,
                                        index = index,
                                        columns = 1,
                                        origin = cardRevealOrigin,
                                        revealedKeys = revealedKeys,
                                        scrollSpeedDpPerSec = velocity.scrollSpeedDpPerSec,
                                    ),
                            ) {
                                FluentTrackRow(
                                    track = track,
                                    isCurrent = track.id == currentTrackId,
                                    onClick = { onSelectTrack(track.id) },
                                    onOpenTags = { onOpenTrackTags(track.id) },
                                    onRemove = { onRemoveTrack(track.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

        // Library page uses compact WinUI 3 top bar in a non-overlapping Column (zero bleed-through, zero jump)
        if (useCompactMobileHeader) {
            Column(modifier = modifier.fillMaxSize()) {
                FluentCollapsingHeroHeader(
                    title = if (viewMode == 1 && selectedFolderPath != null) {
                        folders.firstOrNull { it.path == selectedFolderPath }?.name ?: "文件夹"
                    } else if (viewMode == 1) "文件夹" else "曲库",
                    parentTitle = "曲库",
                    childTitle = if (viewMode == 1 && selectedFolderPath != null) {
                        folders.firstOrNull { it.path == selectedFolderPath }?.name ?: "文件夹"
                    } else if (viewMode == 1) "文件夹" else "全部曲目",
                    parentIcon = FluentIcons.Library,
                    versionText = "v${BuildConfig.VERSION_NAME}",
                    heroEnabled = false,
                    bannerMode = heroBannerMode,
                    bannerBitmap = null,
                    collapseProgress = 1f,
                    showBackButton = viewMode == 1 && selectedFolderPath != null,
                    onNavigationClick = {
                        if (viewMode == 1 && selectedFolderPath != null) selectedFolderPath = null
                        else onOpenDrawer()
                    },
                    onToggleCollapse = null,
                    isManuallyCollapsed = true,
                    hazeState = listHazeState,
                    acrylicEnabled = false,
                    bannerBrandSubtitle = "本地高解析音频 · 自动乱码修复与歌词匹配",
                    titleBadges = {
                        FluentBadge(
                            text = "${tracks.size} 首",
                            containerColor = colors.accentContainer,
                            contentColor = colors.accent,
                        )
                        if (incognitoMode) {
                            FluentBadge(
                                text = "无痕",
                                containerColor = colors.accent,
                                contentColor = colors.onAccent,
                            )
                        }
                    },
                    trailingActions = {
                        FluentSubtleIconButton(
                            onClick = onToggleDoubleColumn,
                            imageVector = if (doubleColumn) FluentIcons.ViewGrid else FluentIcons.ViewList,
                            contentDescription = if (doubleColumn) "切换单列" else "切换双列",
                            tint = if (doubleColumn) colors.accent else colors.textSecondary,
                            containerColor = Color.Transparent,
                            size = 34.dp,
                            iconSize = 17.dp,
                        )
                    },
                    bottomBarContent = {
                        FluentTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "搜索曲名、歌手或专辑...",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FluentStandardButton(
                                onClick = { viewMode = 0; selectedFolderPath = null },
                                backgroundColor = if (viewMode == 0) colors.accentContainer else colors.controlFill,
                                borderColor = if (viewMode == 0) colors.accent else colors.controlStroke,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                FluentText("全部", style = FluentTheme.typography.caption, color = if (viewMode == 0) colors.accent else colors.textPrimary)
                            }
                            FluentStandardButton(
                                onClick = { viewMode = 1; selectedFolderPath = null },
                                backgroundColor = if (viewMode == 1) colors.accentContainer else colors.controlFill,
                                borderColor = if (viewMode == 1) colors.accent else colors.controlStroke,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                FluentText("文件夹", style = FluentTheme.typography.caption, color = if (viewMode == 1) colors.accent else colors.textPrimary)
                            }
                            Spacer(Modifier.weight(1f))
                            FluentStandardButton(
                                onClick = onScanLocalLibrary,
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp),
                            ) {
                                FluentText("扫描", style = FluentTheme.typography.caption, color = colors.textPrimary)
                            }
                            FluentStandardButton(
                                onClick = onLoadDemo,
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp),
                            ) {
                                FluentText("示例", style = FluentTheme.typography.caption, color = colors.textPrimary)
                            }
                            FluentAccentButton(
                                onClick = onImportAudio,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                FluentText("导入", style = FluentTheme.typography.caption, color = colors.onAccent)
                            }
                        }
                    },
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    renderLibraryBody(8.dp)
                }
            }
        } else {
        val headerTopPad = with(density) { headerHeightPx.toDp() } + 8.dp
        Box(modifier = modifier.fillMaxSize()) {
        renderLibraryBody(headerTopPad)
        // Floating native Acrylic top header (wide/tablet & fallback)
        FluentAcrylicSurface(
            acrylicEnabled = acrylicEnabled,
            hazeState = listHazeState,
            blurRadius = 26.dp,
            showTopHighlight = false,
            showBottomDivider = true,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onSizeChanged { headerHeightPx = it.height },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                    .padding(horizontal = hPad),
            ) {
                if (windowInfo.isWide) {
                    Spacer(Modifier.height(if (windowInfo.isShortHeight) 8.dp else 12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FluentText(
                                text = "曲库",
                                style = if (windowInfo.isShortHeight) FluentTheme.typography.titleLarge else FluentTheme.typography.display,
                                color = colors.textPrimary,
                            )
                            FluentBadge(
                                text = "${tracks.size} 首",
                                containerColor = colors.accentContainer,
                                contentColor = colors.accent,
                            )
                            if (incognitoMode) {
                                FluentBadge(
                                    text = "无痕",
                                    containerColor = colors.accent,
                                    contentColor = colors.onAccent,
                                )
                            }
                        }
                        FluentTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "搜索曲名、歌手或专辑...",
                            modifier = Modifier.weight(1f),
                        )
                        FluentSubtleIconButton(
                            onClick = onToggleDoubleColumn,
                            imageVector = if (doubleColumn) FluentIcons.ViewGrid else FluentIcons.ViewList,
                            contentDescription = if (doubleColumn) "切换单列" else "切换双列",
                            tint = if (doubleColumn) colors.accent else colors.textSecondary,
                            containerColor = if (doubleColumn) colors.accentContainer else colors.controlFill,
                            size = 36.dp,
                            iconSize = 18.dp,
                        )
                        FluentStandardButton(
                            onClick = onLoadDemo,
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                FluentIcon(
                                    imageVector = FluentIcons.Sparkles,
                                    contentDescription = null,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(14.dp),
                                )
                                FluentText(
                                    text = "示例",
                                    style = FluentTheme.typography.bodyStrong,
                                    color = colors.textPrimary,
                                )
                            }
                        }
                        FluentAccentButton(
                            onClick = onImportAudio,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                FluentIcon(
                                    imageVector = FluentIcons.FolderOpen,
                                    contentDescription = null,
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(14.dp),
                                )
                                FluentText(
                                    text = "导入",
                                    style = FluentTheme.typography.bodyStrong,
                                    color = colors.onAccent,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                } else {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            FluentText(
                                text = "曲库",
                                style = FluentTheme.typography.display,
                                color = colors.textPrimary,
                            )
                            FluentBadge(
                                text = "${tracks.size} 首",
                                containerColor = colors.accentContainer,
                                contentColor = colors.accent,
                            )
                            if (incognitoMode) {
                                FluentBadge(
                                    text = "无痕",
                                    containerColor = colors.accent,
                                    contentColor = colors.onAccent,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            FluentSubtleIconButton(
                                onClick = onToggleDoubleColumn,
                                imageVector = if (doubleColumn) FluentIcons.ViewGrid else FluentIcons.ViewList,
                                contentDescription = if (doubleColumn) "切换单列" else "切换双列",
                                tint = if (doubleColumn) colors.accent else colors.textSecondary,
                                containerColor = if (doubleColumn) colors.accentContainer else colors.controlFill,
                                size = 34.dp,
                                iconSize = 17.dp,
                            )
                            FluentStandardButton(
                                onClick = onLoadDemo,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                            ) {
                                FluentText(
                                    text = "示例",
                                    style = FluentTheme.typography.bodyStrong,
                                    color = colors.textPrimary,
                                )
                            }
                            FluentAccentButton(
                                onClick = onImportAudio,
                                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 7.dp),
                            ) {
                                FluentText(
                                    text = "导入",
                                    style = FluentTheme.typography.bodyStrong,
                                    color = colors.onAccent,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FluentTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "搜索曲名、歌手或专辑...",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FluentStandardButton(
                            onClick = { viewMode = 0; selectedFolderPath = null },
                            backgroundColor = if (viewMode == 0) colors.accentContainer else colors.controlFill,
                            borderColor = if (viewMode == 0) colors.accent else colors.controlStroke,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            FluentText("全部", style = FluentTheme.typography.caption, color = if (viewMode == 0) colors.accent else colors.textPrimary)
                        }
                        FluentStandardButton(
                            onClick = { viewMode = 1; selectedFolderPath = null },
                            backgroundColor = if (viewMode == 1) colors.accentContainer else colors.controlFill,
                            borderColor = if (viewMode == 1) colors.accent else colors.controlStroke,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            FluentText("文件夹", style = FluentTheme.typography.caption, color = if (viewMode == 1) colors.accent else colors.textPrimary)
                        }
                        Spacer(Modifier.weight(1f))
                        FluentStandardButton(
                            onClick = onScanLocalLibrary,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            FluentText("扫描曲库", style = FluentTheme.typography.caption, color = colors.textPrimary)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        }
    }
}

@Composable
private fun FluentTrackGridCard(
    track: TrackItem,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onOpenTags: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    val rowBg = if (isCurrent) {
        if (colors.isDark) colors.cardSecondary else Color.White
    } else colors.cardFill
    val rowBorder = if (isCurrent) colors.accent.copy(alpha = 0.45f) else colors.cardStroke
    val formatLabel = remember(track.metadata.containerFormat, track.metadata.mimeType) {
        resolveFormatBadge(track)
    }

    FluentCard(
        modifier = modifier.fillMaxWidth(),
        backgroundColor = rowBg,
        borderColor = rowBorder,
        cornerRadius = 10.dp,
        onClick = onClick,
        contentPadding = PaddingValues(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.accentContainer)
                    .border(1.dp, colors.controlStroke, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = remember(track.id, track.metadata.artworkBytes) {
                    val bytes = track.metadata.artworkBytes
                    if (bytes != null && bytes.isNotEmpty()) {
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    } else null
                }
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    FluentIcon(
                        imageVector = FluentIcons.MusicNote,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FluentSubtleIconButton(
                        onClick = onOpenTags,
                        imageVector = FluentIcons.Info,
                        contentDescription = "音频标签",
                        tint = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.44f),
                        size = 26.dp,
                        iconSize = 13.dp,
                    )
                    FluentSubtleIconButton(
                        onClick = onRemove,
                        imageVector = FluentIcons.Delete,
                        contentDescription = "移除曲目",
                        tint = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.44f),
                        size = 26.dp,
                        iconSize = 13.dp,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FluentBadge(
                        text = formatLabel,
                        containerColor = if (isCurrent) colors.accentContainer else colors.controlFillHover.copy(
                            alpha = if (colors.isDark) 0.14f else 0.9f,
                        ),
                        contentColor = if (isCurrent) colors.accent else colors.textSecondary,
                    )
                    if (track.metadata.durationMs > 0L) {
                        FluentText(
                            text = formatTime(track.metadata.durationMs),
                            style = FluentTheme.typography.badge,
                            color = colors.textTertiary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FluentTrackRow(
    track: TrackItem,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onOpenTags: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    val rowBg = if (isCurrent) {
        if (colors.isDark) colors.cardSecondary else Color.White
    } else colors.cardFill
    val rowBorder = if (isCurrent) colors.accent.copy(alpha = 0.45f) else colors.cardStroke
    val formatLabel = remember(track.metadata.containerFormat, track.metadata.mimeType) {
        resolveFormatBadge(track)
    }
    val hasLegacyRepair = track.metadata.rawTags.keys.any {
        it.contains("repair", ignoreCase = true) || it.contains("GBK", ignoreCase = true)
    }
    val thumbShape = RoundedCornerShape(4.dp)

    FluentCard(
        modifier = modifier.fillMaxWidth(),
        backgroundColor = rowBg,
        borderColor = rowBorder,
        cornerRadius = 8.dp,
        onClick = onClick,
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(26.dp)
                    .clip(CircleShape)
                    .background(if (isCurrent) colors.accent else Color.Transparent),
            )
            Spacer(Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(thumbShape)
                    .background(colors.accentContainer)
                    .border(1.dp, colors.controlStroke, thumbShape),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = remember(track.id, track.metadata.artworkBytes) {
                    val bytes = track.metadata.artworkBytes
                    if (bytes != null && bytes.isNotEmpty()) {
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    } else null
                }
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    FluentIcon(
                        imageVector = FluentIcons.MusicNote,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                FluentText(
                    text = track.displayTitle,
                    style = FluentTheme.typography.subtitle,
                    color = if (isCurrent) colors.accent else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = buildString {
                    append(track.displayArtist)
                    if (track.metadata.album.isNotBlank()) {
                        append(" · ")
                        append(track.metadata.album)
                    }
                }
                FluentText(
                    text = sub,
                    style = FluentTheme.typography.caption,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FluentBadge(
                        text = formatLabel,
                        containerColor = if (isCurrent) colors.accentContainer else colors.controlFillHover.copy(
                            alpha = if (colors.isDark) 0.14f else 0.9f,
                        ),
                        contentColor = if (isCurrent) colors.accent else colors.textSecondary,
                        borderColor = colors.controlStroke,
                    )
                    if (track.metadata.durationMs > 0L) {
                        FluentText(
                            text = formatTime(track.metadata.durationMs),
                            style = FluentTheme.typography.badge,
                            color = colors.textTertiary,
                        )
                    }
                    if (hasLegacyRepair) {
                        FluentBadge(
                            text = "已修复乱码",
                            containerColor = colors.accentContainer,
                            contentColor = colors.accent,
                        )
                    }
                }
            }

            Spacer(Modifier.width(4.dp))
            FluentSubtleIconButton(
                onClick = onOpenTags,
                imageVector = FluentIcons.Info,
                contentDescription = "音频标签",
                tint = colors.textSecondary,
                size = 34.dp,
                iconSize = 17.dp,
            )
            FluentSubtleIconButton(
                onClick = onRemove,
                imageVector = FluentIcons.Delete,
                contentDescription = "移除曲目",
                tint = colors.textTertiary,
                size = 32.dp,
                iconSize = 16.dp,
            )
        }
    }
}

private fun resolveFormatBadge(track: TrackItem): String = when {
    track.metadata.containerFormat.isNotBlank() -> track.metadata.containerFormat.uppercase().take(6)
    track.metadata.mimeType.contains("flac", true) -> "FLAC"
    track.metadata.mimeType.contains("wav", true) -> "WAV"
    track.metadata.mimeType.contains("mpeg", true) || track.metadata.mimeType.contains("mp3", true) -> "MP3"
    track.metadata.mimeType.contains("mp4", true) || track.metadata.mimeType.contains("m4a", true) -> "M4A"
    else -> "AUDIO"
}
