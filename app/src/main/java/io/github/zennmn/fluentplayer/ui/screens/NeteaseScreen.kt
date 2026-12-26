package io.github.zennmn.fluentplayer.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.rememberHazeState
import io.github.zennmn.fluentplayer.ui.components.conditionalHazeSource
import io.github.zennmn.fluentplayer.PlayerUiState
import io.github.zennmn.fluentplayer.PlayerViewModel
import io.github.zennmn.fluentplayer.core.ArtworkImageLoader
import io.github.zennmn.fluentplayer.core.ncm.LocalAccountStore
import io.github.zennmn.fluentplayer.core.ncm.NcmAlbum
import io.github.zennmn.fluentplayer.core.ncm.NcmArtist
import io.github.zennmn.fluentplayer.core.ncm.NcmPlaylist
import io.github.zennmn.fluentplayer.core.ncm.NcmSearchType
import io.github.zennmn.fluentplayer.core.ncm.NcmSong
import io.github.zennmn.fluentplayer.formatTime
import io.github.zennmn.fluentplayer.ui.components.CardRevealOrigin
import io.github.zennmn.fluentplayer.ui.components.FluentAccentButton
import io.github.zennmn.fluentplayer.BuildConfig
import io.github.zennmn.fluentplayer.ui.components.FluentAcrylicSurface
import io.github.zennmn.fluentplayer.ui.components.FluentBadge
import io.github.zennmn.fluentplayer.ui.components.FluentCard
import io.github.zennmn.fluentplayer.ui.components.FluentCollapsingHeroHeader
import io.github.zennmn.fluentplayer.ui.components.FluentIcon
import io.github.zennmn.fluentplayer.ui.components.FluentPivotTabs
import io.github.zennmn.fluentplayer.ui.components.FluentStandardButton
import io.github.zennmn.fluentplayer.ui.components.FluentSubtleIconButton
import io.github.zennmn.fluentplayer.ui.components.FluentSwipeSongRow
import io.github.zennmn.fluentplayer.ui.components.FluentText
import io.github.zennmn.fluentplayer.ui.components.FluentTextField
import io.github.zennmn.fluentplayer.ui.components.DefaultHeroRibbonQuotes
import io.github.zennmn.fluentplayer.ui.components.FLUENT_HERO_COLLAPSE_TRAVEL_DP
import io.github.zennmn.fluentplayer.ui.components.HeroBannerMode
import io.github.zennmn.fluentplayer.ui.components.HeroListeningStatsOverlay
import io.github.zennmn.fluentplayer.ui.components.LocalMotionCurvePreset
import io.github.zennmn.fluentplayer.ui.components.fluentCardReveal
import io.github.zennmn.fluentplayer.ui.components.fluentCrossfadeTransition
import io.github.zennmn.fluentplayer.ui.components.fluentDrillTransition
import io.github.zennmn.fluentplayer.ui.components.fluentTabSlideTransition
import io.github.zennmn.fluentplayer.ui.components.profile
import io.github.zennmn.fluentplayer.ui.components.rememberFluentHeroCollapseState
import io.github.zennmn.fluentplayer.ui.components.rememberGridScrollVelocity
import io.github.zennmn.fluentplayer.ui.components.rememberListScrollVelocity
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import io.github.zennmn.fluentplayer.ui.theme.LocalFluentWindowInfo

@Composable
fun NeteaseScreen(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    subTab: Int,
    onChangeSubTab: (Int) -> Unit,
    bottomInsetPadding: PaddingValues,
    onOpenLogin: () -> Unit,
    onSongStarted: () -> Unit,
    onOpenStats: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onRequestDownload: (NcmSong) -> Unit = {},
    heroBannerBitmap: Bitmap? = null,
    onOpenDrawer: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    val windowInfo = LocalFluentWindowInfo.current
    val density = LocalDensity.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val recommendListState = rememberLazyListState()
    var playlistLocateSignal by remember { mutableIntStateOf(0) }
    var manuallyCollapsed by rememberSaveable(state.heroDefaultCollapsed) { mutableStateOf(state.heroDefaultCollapsed) }
    var heroStatsSlideIdx by rememberSaveable { mutableIntStateOf(0) }
    val ncmHazeState = rememberHazeState()

    val activeArtistForHeader = state.ncmSelectedArtist
    val activeAlbumForHeader = state.ncmSelectedAlbum
    val inDetailForHeader = activeArtistForHeader != null || activeAlbumForHeader != null || state.ncmSelectedPlaylist != null
    val useMobileHeroHeader = !windowInfo.isWide && onOpenDrawer != null
    val heroCollapseState = rememberFluentHeroCollapseState(
        initialCollapsed = state.heroDefaultCollapsed,
        enabled = useMobileHeroHeader && state.heroTitleBarEnabled && subTab == 0 && !inDetailForHeader,
    )
    LaunchedEffect(useMobileHeroHeader, subTab, inDetailForHeader, state.heroTitleBarEnabled, manuallyCollapsed) {
        if (!useMobileHeroHeader) return@LaunchedEffect
        when {
            !state.heroTitleBarEnabled || inDetailForHeader || subTab == 1 -> heroCollapseState.snapTo(collapsed = true)
            subTab == 0 && !manuallyCollapsed && recommendListState.firstVisibleItemIndex == 0 && recommendListState.firstVisibleItemScrollOffset == 0 -> {
                heroCollapseState.animateTo(collapsed = false)
            }
            subTab == 0 && manuallyCollapsed -> heroCollapseState.animateTo(collapsed = true)
            subTab == 2 -> heroCollapseState.animateTo(collapsed = manuallyCollapsed)
        }
    }
    val activeHeroCollapse = heroCollapseState.progress

    val hPad = if (windowInfo.isWide) 20.dp else 16.dp
    val listBottomPad = bottomInsetPadding.calculateBottomPadding() + 14.dp
    val songCols = when {
        state.songListDoubleColumn -> if (windowInfo.libraryColumns >= 3) windowInfo.libraryColumns else 2
        else -> 1
    }
    val playlistCols = when {
        state.playlistDoubleColumn -> if (windowInfo.isWide) 3 else 2
        else -> 1
    }
    val selectedPlaylist = state.ncmSelectedPlaylist
    val favoriteIds = state.activeFavoriteSongIds

    val renderNcmBody: @Composable (Dp) -> Unit = { headerTopPad ->
        // Scrollable content wrapped in hazeSource for live GPU backdrop blur under top header
        Box(
            modifier = Modifier
                .fillMaxSize()
                .conditionalHazeSource(ncmHazeState),
        ) {
        val curvePreset = LocalMotionCurvePreset.current
        val detailKey = if (selectedPlaylist != null) "playlist" else "main"
        AnimatedContent(
            targetState = detailKey,
            transitionSpec = { fluentDrillTransition(drillingIn = targetState != "main", preset = curvePreset) },
            label = "ncmPlaylistDrill",
        ) { activeKey ->
        if (activeKey == "playlist" && selectedPlaylist != null) {
            val activePlaylist = selectedPlaylist
            if (state.ncmIsLoadingFeed && state.ncmPlaylistTracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = headerTopPad, bottom = listBottomPad, start = hPad, end = hPad),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyStateCard(
                        title = "正在加载歌单曲目...",
                        subtitle = "基于 ncm-api-rs 协议获取详情",
                    )
                }
            } else if (state.ncmPlaylistTracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = headerTopPad, bottom = listBottomPad, start = hPad, end = hPad),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyStateCard(
                        title = "暂无曲目",
                        subtitle = when (activePlaylist.id) {
                            LocalAccountStore.LOCAL_FAVORITES_PLAYLIST_ID -> "在歌曲右侧点击爱心即可加入本地收藏"
                            LocalAccountStore.LOCAL_HISTORY_PLAYLIST_ID -> "播放网易云歌曲后会自动记录在本地"
                            else -> "该歌单当前没有可显示曲目"
                        },
                    )
                }
            } else {
                val leftSwipeLabel = when (activePlaylist.id) {
                    LocalAccountStore.LOCAL_FAVORITES_PLAYLIST_ID -> "取消收藏"
                    LocalAccountStore.LOCAL_HISTORY_PLAYLIST_ID -> "删除记录"
                    else -> "移出"
                }
                NcmSongList(
                    songs = state.ncmPlaylistTracks,
                    favoriteIds = favoriteIds,
                    currentNcmId = state.queue.currentTrack?.ncmSongId,
                    columns = songCols,
                    compactGridCard = songCols >= 2 && !windowInfo.isWide,
                    revealOrigin = state.cardRevealOrigin,
                    contentPadding = PaddingValues(start = hPad, end = hPad, top = headerTopPad, bottom = listBottomPad),
                    viewModel = viewModel,
                    listKey = activePlaylist.id,
                    autoLocateCurrent = true,
                    locateSignal = playlistLocateSignal,
                    onPlay = { song ->
                        viewModel.playNcmSongList(
                            state.ncmPlaylistTracks,
                            state.ncmPlaylistTracks.indexOf(song).coerceAtLeast(0),
                            sourcePlaylistId = activePlaylist.id,
                        )
                        onSongStarted()
                    },
                    onPlayNext = { song -> viewModel.playNcmSongNext(song) },
                    leftSwipeLabel = leftSwipeLabel,
                    onSwipeRemove = { song -> viewModel.removeSongFromCurrentPlaylistView(song) },
                    onToggleFavorite = { song -> viewModel.toggleLocalFavorite(song) },
                    onEnqueue = { song -> viewModel.enqueueNcmSong(song) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            AnimatedContent(
                targetState = subTab,
                transitionSpec = { fluentTabSlideTransition(forward = targetState > initialState, preset = curvePreset) },
                label = "ncmSubTabSlide",
            ) { activeSubTab ->
            when (activeSubTab) {
                0 -> {
                    NeteaseRecommendFeed(
                        state = state,
                        viewModel = viewModel,
                        favoriteIds = favoriteIds,
                        hPad = hPad,
                        topPad = headerTopPad,
                        bottomPad = listBottomPad,
                        onOpenPlaylist = { viewModel.openNcmPlaylist(it) },
                        onPlaySong = { song ->
                            viewModel.playNcmSong(song, autoPlay = true)
                            onSongStarted()
                        },
                        onPlaySongList = { songs, startIdx ->
                            viewModel.playNcmSongList(songs, startIdx)
                            onSongStarted()
                        },
                        onStartHeartbeat = {
                            if (viewModel.startHeartbeatMode()) onSongStarted()
                        },
                        onStartPersonalFm = {
                            viewModel.startPersonalFm { onSongStarted() }
                        },
                        onOpenStats = onOpenStats,
                        onOpenDownloads = onOpenDownloads,
                        onToggleFavorite = { viewModel.toggleLocalFavorite(it) },
                        onOpenLogin = onOpenLogin,
                        listState = recommendListState,
                    )
                }

                1 -> {
                    when (state.ncmSearchType) {
                        NcmSearchType.SONG -> {
                            if (state.ncmSearchResults.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = headerTopPad, bottom = listBottomPad, start = hPad, end = hPad),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    EmptyStateCard(
                                        title = if (state.ncmIsSearching) "正在搜索单曲..." else "搜索网易云单曲",
                                        subtitle = "支持真逐字 YRC 歌词、评论、百科与按音质下载",
                                    )
                                }
                            } else {
                                NcmSongList(
                                    songs = state.ncmSearchResults,
                                    favoriteIds = favoriteIds,
                                    currentNcmId = state.queue.currentTrack?.ncmSongId,
                                    columns = songCols,
                                    compactGridCard = songCols >= 2 && !windowInfo.isWide,
                                    revealOrigin = state.cardRevealOrigin,
                                    contentPadding = PaddingValues(start = hPad, end = hPad, top = headerTopPad, bottom = listBottomPad),
                                    viewModel = viewModel,
                                    onPlay = { song ->
                                        viewModel.playNcmSong(song, autoPlay = true)
                                        onSongStarted()
                                    },
                                    onPlayNext = { song -> viewModel.playNcmSongNext(song) },
                                    leftSwipeLabel = "移除",
                                    onSwipeRemove = { song -> viewModel.removeSongFromCurrentPlaylistView(song) },
                                    onToggleFavorite = { song -> viewModel.toggleLocalFavorite(song) },
                                    onEnqueue = { song -> viewModel.enqueueNcmSong(song) },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        NcmSearchType.ALBUM -> {
                            if (state.ncmAlbumSearchResults.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = headerTopPad, bottom = listBottomPad, start = hPad, end = hPad),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    EmptyStateCard(
                                        title = if (state.ncmIsSearching) "正在搜索专辑..." else "搜索网易云专辑",
                                        subtitle = "点击专辑即可查看曲目详情并播放",
                                    )
                                }
                            } else {
                                val listState = rememberLazyListState()
                                val velocity = rememberListScrollVelocity(listState)
                                val revealedKeys = remember(state.ncmAlbumSearchResults) { mutableSetOf<Any>() }
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(start = hPad, end = hPad, top = headerTopPad, bottom = listBottomPad),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    itemsIndexed(
                                        state.ncmAlbumSearchResults,
                                        key = { _, a -> "salb_${a.id}" },
                                        contentType = { _, _ -> "ncm_album" },
                                    ) { idx, album ->
                                        FluentCard(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fluentCardReveal("salb_${album.id}", idx, 1, state.cardRevealOrigin, revealedKeys = revealedKeys, scrollSpeedDpPerSec = velocity.scrollSpeedDpPerSec),
                                            onClick = { viewModel.openNcmAlbum(album.id) },
                                            contentPadding = PaddingValues(10.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                NcmArtworkThumbnail(url = album.coverUrl, size = 48.dp, cornerRadius = 6.dp, lowRes = velocity.isFastScrolling)
                                                Column(modifier = Modifier.weight(1f)) {
                                                    FluentText(album.name, style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    FluentText("${album.artistName}${if (album.size > 0) " · ${album.size} 首" else ""}", style = FluentTheme.typography.caption, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                                FluentIcon(imageVector = FluentIcons.ChevronRight, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        NcmSearchType.ARTIST -> {
                            if (state.ncmArtistSearchResults.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = headerTopPad, bottom = listBottomPad, start = hPad, end = hPad),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    EmptyStateCard(
                                        title = if (state.ncmIsSearching) "正在搜索歌手..." else "搜索网易云歌手",
                                        subtitle = "点击歌手进入主页浏览热门单曲与专辑",
                                    )
                                }
                            } else {
                                val listState = rememberLazyListState()
                                val velocity = rememberListScrollVelocity(listState)
                                val revealedKeys = remember(state.ncmArtistSearchResults) { mutableSetOf<Any>() }
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(start = hPad, end = hPad, top = headerTopPad, bottom = listBottomPad),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    itemsIndexed(
                                        state.ncmArtistSearchResults,
                                        key = { _, a -> "sart_${a.id}" },
                                        contentType = { _, _ -> "ncm_artist" },
                                    ) { idx, artist ->
                                        FluentCard(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fluentCardReveal("sart_${artist.id}", idx, 1, state.cardRevealOrigin, revealedKeys = revealedKeys, scrollSpeedDpPerSec = velocity.scrollSpeedDpPerSec),
                                            onClick = { viewModel.openNcmArtist(artist.id) },
                                            contentPadding = PaddingValues(10.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                NcmArtworkThumbnail(url = artist.avatarUrl, size = 48.dp, cornerRadius = 24.dp, lowRes = velocity.isFastScrolling)
                                                Column(modifier = Modifier.weight(1f)) {
                                                    FluentText(artist.name, style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    FluentText("单曲 ${artist.musicSize} · 专辑 ${artist.albumSize}", style = FluentTheme.typography.caption, color = colors.textSecondary, maxLines = 1)
                                                }
                                                FluentIcon(imageVector = FluentIcons.ChevronRight, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        NcmSearchType.PLAYLIST -> {
                            if (state.ncmPlaylistSearchResults.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(top = headerTopPad, bottom = listBottomPad, start = hPad, end = hPad),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    EmptyStateCard(
                                        title = if (state.ncmIsSearching) "正在搜索歌单..." else "搜索网易云歌单",
                                        subtitle = "支持完整加载超过 100 首的大歌单",
                                    )
                                }
                            } else {
                                NcmPlaylistCollection(
                                    playlists = state.ncmPlaylistSearchResults,
                                    columns = playlistCols,
                                    revealOrigin = state.cardRevealOrigin,
                                    contentPadding = PaddingValues(start = hPad, end = hPad, top = headerTopPad, bottom = listBottomPad),
                                    viewModel = viewModel,
                                    onClick = { viewModel.openNcmPlaylist(it) },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = headerTopPad, start = hPad, end = hPad),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LocalCollectionCard(
                                title = "本地收藏",
                                subtitle = "${state.localFavorites.size} 首 · 本地存储",
                                icon = FluentIcons.HeartFilled,
                                onClick = { viewModel.openLocalFavoritesPlaylist() },
                                modifier = Modifier
                                    .weight(1f)
                                    .fluentCardReveal("local-fav", 0, 2, state.cardRevealOrigin),
                            )
                            LocalCollectionCard(
                                title = "最近播放",
                                subtitle = "${state.localHistory.size} 首 · 本地记录",
                                icon = FluentIcons.History,
                                onClick = { viewModel.openLocalHistoryPlaylist() },
                                modifier = Modifier
                                    .weight(1f)
                                    .fluentCardReveal("local-history", 1, 2, state.cardRevealOrigin),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FluentStandardButton(
                                onClick = { viewModel.startPersonalFm { onSongStarted() } },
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

                        if (state.ncmAccount == null) {
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                                EmptyStateCard(
                                    title = "本地账户模式",
                                    subtitle = "无需登录即可使用本地收藏与历史记录；如需同步云端歌单可登录主账号，或在设置中开启共享模式绑定 VIP 音源账号",
                                    actionLabel = "登录网易云主账号",
                                    onAction = onOpenLogin,
                                )
                            }
                        } else if (state.ncmUserPlaylists.isEmpty()) {
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                                EmptyStateCard(
                                    title = if (state.ncmIsLoadingFeed) "正在读取云端歌单..." else "暂无云端歌单",
                                    subtitle = "点击刷新重新获取账号歌单",
                                    actionLabel = "刷新",
                                    onAction = { viewModel.refreshNcmSession() },
                                )
                            }
                        } else {
                            NcmPlaylistCollection(
                                playlists = state.ncmUserPlaylists,
                                columns = playlistCols,
                                revealOrigin = state.cardRevealOrigin,
                                contentPadding = PaddingValues(bottom = listBottomPad),
                                viewModel = viewModel,
                                onClick = { viewModel.openNcmPlaylist(it) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            } // end subTab AnimatedContent
        }
        } // end playlist drill AnimatedContent
        } // end hazeSource content wrapper
    }

        // Shared bottom tab / search / playlist header bar (no Logout button — logout lives in Settings)
        val ncmHeaderBottomContent: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
                val headerCurvePreset = LocalMotionCurvePreset.current
                AnimatedContent(
                    targetState = selectedPlaylist,
                    transitionSpec = { fluentCrossfadeTransition(preset = headerCurvePreset) },
                    contentKey = { it != null },
                    label = "ncmHeaderMode",
                ) { headerPlaylist ->
                if (headerPlaylist != null) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FluentStandardButton(
                            onClick = { viewModel.closeNcmPlaylist() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            FluentText(
                                text = "返回",
                                style = FluentTheme.typography.caption,
                                color = colors.textPrimary,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            FluentText(
                                text = headerPlaylist.name,
                                style = FluentTheme.typography.subtitle,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val playlistCountText = when {
                                state.ncmIsLoadingFeed && state.ncmPlaylistTracks.isNotEmpty() -> {
                                    val total = headerPlaylist.trackCount.coerceAtLeast(state.ncmPlaylistTracks.size)
                                    "已加载 ${state.ncmPlaylistTracks.size} / $total 首..."
                                }
                                state.ncmIsLoadingFeed -> "正在加载曲目..."
                                else -> "共 ${state.ncmPlaylistTracks.size} 首"
                            }
                            FluentText(
                                text = playlistCountText,
                                style = FluentTheme.typography.badge,
                                color = colors.textSecondary,
                            )
                        }
                        FluentSubtleIconButton(
                            onClick = { viewModel.setSongListDoubleColumn(!state.songListDoubleColumn) },
                            imageVector = if (state.songListDoubleColumn) FluentIcons.ViewGrid else FluentIcons.ViewList,
                            contentDescription = if (state.songListDoubleColumn) "歌曲单列" else "歌曲双列",
                            tint = if (state.songListDoubleColumn) colors.accent else colors.textSecondary,
                            containerColor = if (state.songListDoubleColumn) colors.accentContainer else colors.controlFill,
                            size = 34.dp,
                            iconSize = 17.dp,
                        )
                        val currentNcmSongId = state.queue.currentTrack?.ncmSongId
                        if (currentNcmSongId != null && state.ncmPlaylistTracks.any { it.id == currentNcmSongId }) {
                            FluentStandardButton(
                                onClick = { playlistLocateSignal++ },
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp),
                            ) {
                                FluentText(
                                    text = "定位",
                                    style = FluentTheme.typography.caption,
                                    color = colors.accent,
                                )
                            }
                        }
                        if (headerPlaylist.id == LocalAccountStore.LOCAL_HISTORY_PLAYLIST_ID && state.ncmPlaylistTracks.isNotEmpty()) {
                            FluentStandardButton(
                                onClick = { viewModel.clearLocalHistory() },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                            ) {
                                FluentText(
                                    text = "清空",
                                    style = FluentTheme.typography.caption,
                                    color = colors.danger,
                                )
                            }
                        }
                        if (state.ncmPlaylistTracks.isNotEmpty()) {
                            FluentAccentButton(
                                onClick = {
                                    viewModel.playNcmSongList(state.ncmPlaylistTracks, 0, sourcePlaylistId = headerPlaylist.id)
                                    onSongStarted()
                                },
                                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 7.dp),
                            ) {
                                FluentText(
                                    text = "播放全部",
                                    style = FluentTheme.typography.caption,
                                    color = colors.onAccent,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FluentPivotTabs(
                            tabs = listOf("推荐", "搜索", "我的歌单"),
                            selectedIndex = subTab.coerceIn(0, 2),
                            onSelect = onChangeSubTab,
                            modifier = Modifier.weight(1f),
                        )
                        if (subTab == 0) {
                            FluentSubtleIconButton(
                                onClick = { viewModel.refreshNcmSession() },
                                imageVector = FluentIcons.Refresh,
                                contentDescription = "刷新推荐",
                                tint = colors.textSecondary,
                                containerColor = colors.controlFill,
                                size = 34.dp,
                                iconSize = 17.dp,
                            )
                        } else {
                            val isSongMode = subTab == 1
                            val activeDouble = if (isSongMode) state.songListDoubleColumn else state.playlistDoubleColumn
                            FluentSubtleIconButton(
                                onClick = {
                                    if (isSongMode) viewModel.setSongListDoubleColumn(!state.songListDoubleColumn)
                                    else viewModel.setPlaylistDoubleColumn(!state.playlistDoubleColumn)
                                },
                                imageVector = if (activeDouble) FluentIcons.ViewGrid else FluentIcons.ViewList,
                                contentDescription = if (activeDouble) "切换单列" else "切换双列",
                                tint = if (activeDouble) colors.accent else colors.textSecondary,
                                containerColor = if (activeDouble) colors.accentContainer else colors.controlFill,
                                size = 34.dp,
                                iconSize = 17.dp,
                            )
                        }
                    }

                    if (!state.ncmError.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        FluentText(
                            text = state.ncmError,
                            style = FluentTheme.typography.caption,
                            color = colors.danger,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (subTab == 1) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FluentTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = "搜索网易云单曲、专辑、歌手或歌单...",
                                onSearch = { viewModel.searchNcm(searchQuery, state.ncmSearchType) },
                                modifier = Modifier.weight(1f),
                            )
                            FluentAccentButton(
                                onClick = { viewModel.searchNcm(searchQuery, state.ncmSearchType) },
                                enabled = !state.ncmIsSearching && searchQuery.isNotBlank(),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                            ) {
                                FluentText(
                                    text = if (state.ncmIsSearching) "搜索中" else "搜索",
                                    style = FluentTheme.typography.bodyStrong,
                                    color = colors.onAccent,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        val searchTypes = NcmSearchType.entries
                        FluentPivotTabs(
                            tabs = searchTypes.map { it.label },
                            selectedIndex = searchTypes.indexOf(state.ncmSearchType).coerceAtLeast(0),
                            onSelect = { idx -> viewModel.setNcmSearchType(searchTypes[idx], searchQuery) },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    }
                }
                } // end ncmHeaderMode AnimatedContent
        }

        if (useMobileHeroHeader) {
            val activeArtist = state.ncmSelectedArtist
            val activeAlbum = state.ncmSelectedAlbum
            val heroTitle = when {
                activeArtist != null -> activeArtist.artist.name
                activeAlbum != null -> activeAlbum.album.name
                selectedPlaylist != null -> selectedPlaylist.name
                else -> "网易云"
            }
            val inDetail = activeArtist != null || activeAlbum != null || selectedPlaylist != null
            val ribbonQuotes = remember(state.queue.currentTrack?.id) {
                DefaultHeroRibbonQuotes.shuffled().take(3)
            }
            val ncmChildTitle = when {
                activeArtist != null -> activeArtist.artist.name
                activeAlbum != null -> activeAlbum.album.name
                selectedPlaylist != null -> selectedPlaylist.name
                subTab == 1 -> "搜索"
                subTab == 2 -> "我的歌单"
                else -> "推荐"
            }
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .nestedScroll(heroCollapseState.nestedScrollConnection),
            ) {
                FluentCollapsingHeroHeader(
                    title = heroTitle,
                    parentTitle = "网易云",
                    childTitle = ncmChildTitle,
                    parentIcon = FluentIcons.MusicNote,
                    ribbonQuotes = ribbonQuotes,
                    versionText = "v${BuildConfig.VERSION_NAME}",
                    heroEnabled = state.heroTitleBarEnabled && subTab != 1 && !inDetail,
                    bannerMode = state.heroBannerMode,
                    bannerBitmap = heroBannerBitmap,
                    collapseProgress = activeHeroCollapse,
                    showBackButton = inDetail,
                    onNavigationClick = {
                        when {
                            activeArtist != null -> viewModel.closeNcmArtist()
                            activeAlbum != null -> viewModel.closeNcmAlbum()
                            selectedPlaylist != null -> viewModel.closeNcmPlaylist()
                            else -> onOpenDrawer()
                        }
                    },
                    onToggleCollapse = {
                        val next = !heroCollapseState.isCollapsed
                        manuallyCollapsed = next
                        heroCollapseState.animateTo(next)
                    },
                    isManuallyCollapsed = heroCollapseState.isCollapsed,
                    onBannerDragDelta = { heroCollapseState.consumeBannerDrag(it) },
                    onBannerDragStopped = { heroCollapseState.settleBannerDrag(it) },
                    hazeState = ncmHazeState,
                    acrylicEnabled = false,
                    bannerBrandSubtitle = "云端发现 · 共享 VIP 音源与在线逐字歌词",
                    heroOverlayContent = if (subTab == 0 && !inDetail && state.homeLayoutConfig.showStatsBanner) {
                        {
                            val stats = state.listeningStats
                            val topArtist = stats.topArtists.firstOrNull()
                            val topSong = stats.topTracks.firstOrNull()
                            val totalMin = stats.totalDurationMs / 60_000L
                            val sTitle: String
                            val sValue: String
                            val sSub: String
                            when (heroStatsSlideIdx) {
                                1 -> {
                                    sTitle = "常听歌手"
                                    sValue = topArtist?.artist ?: "暂无统计记录"
                                    sSub = if (topArtist != null) "累计聆听 ${topArtist.playCount} 次 · ${topArtist.totalDurationMs / 60_000L} 分钟" else "多听几首后自动生成"
                                }
                                2 -> {
                                    sTitle = "最爱单曲"
                                    sValue = topSong?.title ?: "暂无统计记录"
                                    sSub = if (topSong != null) "${topSong.artist} · 播放 ${topSong.playCount} 次" else "播放歌曲后自动统计"
                                }
                                else -> {
                                    sTitle = "听歌统计"
                                    sValue = "累计 $totalMin 分钟 · ${stats.totalPlayCount} 次"
                                    sSub = "点击查看完整本地与网易云听歌记录"
                                }
                            }
                            HeroListeningStatsOverlay(
                                slideTitle = sTitle,
                                slideValue = sValue,
                                slideSubtitle = sSub,
                                slideIndex = heroStatsSlideIdx,
                                onPrev = { heroStatsSlideIdx = (heroStatsSlideIdx + 2) % 3 },
                                onNext = { heroStatsSlideIdx = (heroStatsSlideIdx + 1) % 3 },
                                onClick = onOpenStats,
                            )
                        }
                    } else null,
                    titleBadges = {
                        FluentBadge(
                            text = if (state.ncmUseExternalServer) "ncm-server" else "直连",
                            containerColor = colors.accentContainer,
                            contentColor = colors.accent,
                        )
                        if (state.incognitoMode) {
                            FluentBadge(
                                text = "无痕",
                                containerColor = colors.accent,
                                contentColor = colors.onAccent,
                            )
                        } else if (state.sharedVipMode) {
                            FluentBadge(
                                text = if (state.ncmVipAccount != null) "共享 VIP" else "未绑 VIP",
                                containerColor = colors.accentContainer,
                                contentColor = colors.accent,
                            )
                        }
                    },
                    trailingActions = {
                        if (state.ncmAccount == null) {
                            FluentAccentButton(
                                onClick = onOpenLogin,
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                            ) {
                                FluentText("登录", style = FluentTheme.typography.caption, color = colors.onAccent)
                            }
                        } else {
                            FluentBadge(
                                text = state.ncmAccount.nickname.take(6),
                                containerColor = if (state.heroTitleBarEnabled && activeHeroCollapse < 0.55f) Color.White.copy(alpha = 0.22f) else colors.controlFill,
                                contentColor = if (state.heroTitleBarEnabled && activeHeroCollapse < 0.55f) Color.White else colors.textPrimary,
                                modifier = Modifier.clickable { viewModel.openNcmUser(state.ncmAccount.uid) },
                            )
                        }
                    },
                    bottomBarContent = ncmHeaderBottomContent,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    renderNcmBody(8.dp)
                }
            }
        } else {
            val wideTopPad = with(density) { headerHeightPx.toDp() } + 8.dp
            Box(modifier = modifier.fillMaxSize()) {
                renderNcmBody(wideTopPad)
                FluentAcrylicSurface(
                    acrylicEnabled = state.acrylicEnabled,
                    hazeState = ncmHazeState,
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
                        Spacer(Modifier.height(if (windowInfo.isShortHeight) 8.dp else 12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FluentText(
                                text = "网易云",
                                style = if (windowInfo.isShortHeight) FluentTheme.typography.titleLarge else FluentTheme.typography.display,
                                color = colors.textPrimary,
                            )
                            FluentBadge(
                                text = if (state.ncmUseExternalServer) "ncm-server" else "直连",
                                containerColor = colors.accentContainer,
                                contentColor = colors.accent,
                            )
                            Spacer(Modifier.weight(1f))
                            if (state.ncmAccount != null) {
                                FluentBadge(
                                    text = if (state.ncmAccount.isVip) "${state.ncmAccount.nickname} · VIP" else state.ncmAccount.nickname,
                                    containerColor = colors.controlFillHover.copy(alpha = if (colors.isDark) 0.14f else 0.9f),
                                    contentColor = colors.textPrimary,
                                    borderColor = colors.controlStroke,
                                    modifier = Modifier.clickable { viewModel.openNcmUser(state.ncmAccount.uid) },
                                )
                            } else {
                                FluentAccentButton(
                                    onClick = onOpenLogin,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                ) {
                                    FluentText("登录", style = FluentTheme.typography.bodyStrong, color = colors.onAccent)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        ncmHeaderBottomContent()
                    }
                }
            }
        }
    }

@Composable
private fun NcmPlaylistCollection(
    playlists: List<NcmPlaylist>,
    columns: Int,
    revealOrigin: CardRevealOrigin,
    contentPadding: PaddingValues,
    viewModel: PlayerViewModel,
    onClick: (NcmPlaylist) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (columns >= 2) {
        val gridState = rememberLazyGridState()
        val velocity = rememberGridScrollVelocity(gridState)
        val revealedKeys = remember(columns, revealOrigin) { mutableSetOf<Any>() }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            modifier = modifier.fillMaxWidth(),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            gridItemsIndexed(playlists, key = { _, it -> it.id }, contentType = { _, _ -> "ncm_playlist" }) { index, pl ->
                NcmPlaylistCard(
                    playlist = pl,
                    viewModel = viewModel,
                    compactRow = false,
                    lowResArtwork = velocity.isFastScrolling,
                    onClick = { onClick(pl) },
                    modifier = Modifier
                        .animateItem()
                        .fluentCardReveal(pl.id, index, columns, revealOrigin, revealedKeys = revealedKeys, scrollSpeedDpPerSec = velocity.scrollSpeedDpPerSec),
                )
            }
        }
    } else {
        val listState = rememberLazyListState()
        val velocity = rememberListScrollVelocity(listState)
        val revealedKeys = remember(revealOrigin) { mutableSetOf<Any>() }
        LazyColumn(
            state = listState,
            modifier = modifier.fillMaxWidth(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(playlists, key = { _, it -> it.id }, contentType = { _, _ -> "ncm_playlist" }) { index, pl ->
                NcmPlaylistCard(
                    playlist = pl,
                    viewModel = viewModel,
                    compactRow = true,
                    lowResArtwork = velocity.isFastScrolling,
                    onClick = { onClick(pl) },
                    modifier = Modifier
                        .animateItem()
                        .fluentCardReveal(pl.id, index, 1, revealOrigin, revealedKeys = revealedKeys, scrollSpeedDpPerSec = velocity.scrollSpeedDpPerSec),
                )
            }
        }
    }
}

@Composable
private fun NcmSongList(
    songs: List<NcmSong>,
    favoriteIds: Set<Long>,
    currentNcmId: Long?,
    columns: Int,
    compactGridCard: Boolean,
    revealOrigin: CardRevealOrigin,
    contentPadding: PaddingValues,
    viewModel: PlayerViewModel,
    listKey: Any = Unit,
    autoLocateCurrent: Boolean = false,
    locateSignal: Int = 0,
    onPlay: (NcmSong) -> Unit,
    onPlayNext: (NcmSong) -> Unit = {},
    leftSwipeLabel: String = "移除",
    onSwipeRemove: ((NcmSong) -> Unit)? = null,
    onToggleFavorite: (NcmSong) -> Unit,
    onEnqueue: (NcmSong) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (columns >= 2) {
        val gridState = rememberLazyGridState()
        val velocity = rememberGridScrollVelocity(gridState)
        val revealedKeys = remember(columns, revealOrigin) { mutableSetOf<Any>() }
        var autoLocated by remember(listKey) { mutableStateOf(false) }
        LaunchedEffect(listKey, songs.size, currentNcmId) {
            if (autoLocateCurrent && !autoLocated && currentNcmId != null) {
                val idx = songs.indexOfFirst { it.id == currentNcmId }
                if (idx >= 0) {
                    autoLocated = true
                    gridState.scrollToItem((idx - 2).coerceAtLeast(0))
                }
            }
        }
        LaunchedEffect(locateSignal) {
            if (locateSignal > 0 && currentNcmId != null) {
                val idx = songs.indexOfFirst { it.id == currentNcmId }
                if (idx >= 0) gridState.animateScrollToItem((idx - 2).coerceAtLeast(0))
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            modifier = modifier.fillMaxWidth(),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            gridItemsIndexed(songs, key = { _, it -> it.id }, contentType = { _, _ -> if (compactGridCard) "ncm_song_grid" else "ncm_song_row" }) { index, song ->
                val animMod = Modifier
                    .animateItem()
                    .fluentCardReveal(song.id, index, columns, revealOrigin, revealedKeys = revealedKeys, scrollSpeedDpPerSec = velocity.scrollSpeedDpPerSec)
                if (compactGridCard) {
                    NcmSongGridCard(
                        song = song,
                        isCurrent = song.id == currentNcmId,
                        isFavorite = song.id in favoriteIds,
                        viewModel = viewModel,
                        lowResArtwork = velocity.isFastScrolling,
                        onClick = { onPlay(song) },
                        onToggleFavorite = { onToggleFavorite(song) },
                        onEnqueue = { onEnqueue(song) },
                        modifier = animMod,
                    )
                } else {
                    NcmSongRow(
                        song = song,
                        isCurrent = song.id == currentNcmId,
                        isFavorite = song.id in favoriteIds,
                        viewModel = viewModel,
                        lowResArtwork = velocity.isFastScrolling,
                        onClick = { onPlay(song) },
                        onToggleFavorite = { onToggleFavorite(song) },
                        onEnqueue = { onEnqueue(song) },
                        modifier = animMod,
                    )
                }
            }
        }
    } else {
        val listState = rememberLazyListState()
        val velocity = rememberListScrollVelocity(listState)
        val revealedKeys = remember(revealOrigin) { mutableSetOf<Any>() }
        var autoLocated by remember(listKey) { mutableStateOf(false) }
        LaunchedEffect(listKey, songs.size, currentNcmId) {
            if (autoLocateCurrent && !autoLocated && currentNcmId != null) {
                val idx = songs.indexOfFirst { it.id == currentNcmId }
                if (idx >= 0) {
                    autoLocated = true
                    listState.scrollToItem((idx - 2).coerceAtLeast(0))
                }
            }
        }
        LaunchedEffect(locateSignal) {
            if (locateSignal > 0 && currentNcmId != null) {
                val idx = songs.indexOfFirst { it.id == currentNcmId }
                if (idx >= 0) listState.animateScrollToItem((idx - 2).coerceAtLeast(0))
            }
        }
        LazyColumn(
            state = listState,
            modifier = modifier.fillMaxWidth(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(songs, key = { _, it -> it.id }, contentType = { _, _ -> "ncm_song_row" }) { index, song ->
                FluentSwipeSongRow(
                    itemKey = song.id,
                    canSwipeRight = true,
                    rightLabel = "下一首播放",
                    onSwipeRight = { onPlayNext(song) },
                    canSwipeLeft = onSwipeRemove != null,
                    leftLabel = leftSwipeLabel,
                    onSwipeLeft = onSwipeRemove?.let { cb -> { cb(song) } },
                    modifier = Modifier
                        .animateItem()
                        .fluentCardReveal(song.id, index, 1, revealOrigin, revealedKeys = revealedKeys, scrollSpeedDpPerSec = velocity.scrollSpeedDpPerSec),
                ) {
                    NcmSongRow(
                        song = song,
                        isCurrent = song.id == currentNcmId,
                        isFavorite = song.id in favoriteIds,
                        viewModel = viewModel,
                        lowResArtwork = velocity.isFastScrolling,
                        onClick = { onPlay(song) },
                        onToggleFavorite = { onToggleFavorite(song) },
                        onEnqueue = { onEnqueue(song) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NcmSongGridCard(
    song: NcmSong,
    isCurrent: Boolean,
    isFavorite: Boolean,
    viewModel: PlayerViewModel,
    lowResArtwork: Boolean = false,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEnqueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    val motionProfile = LocalMotionCurvePreset.current.profile()
    val heartScale by animateFloatAsState(
        targetValue = if (isFavorite) 1.15f else 1f,
        animationSpec = tween(durationMillis = motionProfile.standardDurationMs, easing = motionProfile.standard),
        label = "favHeartGridScale",
    )

    FluentCard(
        modifier = modifier.fillMaxWidth(),
        backgroundColor = if (isCurrent) {
            if (colors.isDark) colors.cardSecondary else Color.White
        } else colors.cardFill,
        borderColor = if (isCurrent) colors.accent.copy(alpha = 0.45f) else colors.cardStroke,
        cornerRadius = 10.dp,
        onClick = onClick,
        contentPadding = PaddingValues(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.1f),
            ) {
                NetworkCover(
                    url = song.artworkUrl,
                    viewModel = viewModel,
                    size = 160.dp,
                    lowRes = lowResArtwork,
                    modifier = Modifier.fillMaxSize(),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FluentSubtleIconButton(
                        onClick = onToggleFavorite,
                        imageVector = if (isFavorite) FluentIcons.HeartFilled else FluentIcons.Heart,
                        contentDescription = if (isFavorite) "取消本地收藏" else "加入本地收藏",
                        tint = if (isFavorite) colors.accent else Color.White,
                        containerColor = Color.Black.copy(alpha = 0.44f),
                        size = 26.dp,
                        iconSize = 13.dp,
                        modifier = Modifier.graphicsLayer { scaleX = heartScale; scaleY = heartScale },
                    )
                    FluentSubtleIconButton(
                        onClick = onEnqueue,
                        imageVector = FluentIcons.Queue,
                        contentDescription = "加入队列",
                        tint = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.44f),
                        size = 26.dp,
                        iconSize = 13.dp,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FluentText(
                    text = song.name,
                    style = FluentTheme.typography.bodyStrong,
                    color = if (isCurrent) colors.accent else colors.textPrimary,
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
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (song.isVipOnly) {
                        FluentBadge(
                            text = "VIP",
                            containerColor = colors.accentContainer,
                            contentColor = colors.accent,
                        )
                    }
                    if (song.durationMs > 0L) {
                        FluentText(
                            text = formatTime(song.durationMs),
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
private fun NcmSongRow(
    song: NcmSong,
    isCurrent: Boolean,
    isFavorite: Boolean,
    viewModel: PlayerViewModel,
    lowResArtwork: Boolean = false,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEnqueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    val motionProfile = LocalMotionCurvePreset.current.profile()
    val heartScale by animateFloatAsState(
        targetValue = if (isFavorite) 1.16f else 1f,
        animationSpec = tween(durationMillis = motionProfile.standardDurationMs, easing = motionProfile.standard),
        label = "favHeartRowScale",
    )

    FluentCard(
        modifier = modifier.fillMaxWidth(),
        backgroundColor = if (isCurrent) {
            if (colors.isDark) colors.cardSecondary else Color.White
        } else colors.cardFill,
        borderColor = if (isCurrent) colors.accent.copy(alpha = 0.45f) else colors.cardStroke,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(24.dp)
                    .clip(CircleShape)
                    .background(if (isCurrent) colors.accent else Color.Transparent),
            )
            Spacer(Modifier.width(8.dp))
            NetworkCover(
                url = song.artworkUrl,
                viewModel = viewModel,
                size = 44.dp,
                lowRes = lowResArtwork,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FluentText(
                    text = song.name,
                    style = FluentTheme.typography.subtitle,
                    color = if (isCurrent) colors.accent else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FluentText(
                    text = buildString {
                        append(song.artists)
                        if (song.album.isNotBlank()) {
                            append(" · ")
                            append(song.album)
                        }
                    },
                    style = FluentTheme.typography.caption,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (song.isVipOnly) {
                        FluentBadge(
                            text = "VIP",
                            containerColor = colors.accentContainer,
                            contentColor = colors.accent,
                        )
                    }
                    if (song.durationMs > 0L) {
                        FluentText(
                            text = formatTime(song.durationMs),
                            style = FluentTheme.typography.badge,
                            color = colors.textTertiary,
                        )
                    }
                }
            }
            FluentSubtleIconButton(
                onClick = onToggleFavorite,
                imageVector = if (isFavorite) FluentIcons.HeartFilled else FluentIcons.Heart,
                contentDescription = if (isFavorite) "取消本地收藏" else "加入本地收藏",
                tint = if (isFavorite) colors.accent else colors.textSecondary,
                size = 34.dp,
                iconSize = 17.dp,
                modifier = Modifier.graphicsLayer { scaleX = heartScale; scaleY = heartScale },
            )
            FluentSubtleIconButton(
                onClick = onEnqueue,
                imageVector = FluentIcons.Queue,
                contentDescription = "加入队列",
                tint = colors.textSecondary,
                size = 34.dp,
                iconSize = 17.dp,
            )
        }
    }
}

@Composable
private fun LocalCollectionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    FluentCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.accentContainer),
                contentAlignment = Alignment.Center,
            ) {
                FluentIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FluentText(
                    text = title,
                    style = FluentTheme.typography.bodyStrong,
                    color = colors.textPrimary,
                    maxLines = 1,
                )
                FluentText(
                    text = subtitle,
                    style = FluentTheme.typography.badge,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun NcmPlaylistCard(
    playlist: NcmPlaylist,
    viewModel: PlayerViewModel,
    compactRow: Boolean,
    lowResArtwork: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    val coverSize = if (compactRow) 56.dp else 52.dp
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
            if (playlist.isDailyRecommend) {
                Box(
                    modifier = Modifier
                        .size(coverSize)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    FluentIcon(
                        imageVector = FluentIcons.Sparkles,
                        contentDescription = null,
                        tint = colors.onAccent,
                        modifier = Modifier.size(24.dp),
                    )
                }
            } else {
                NetworkCover(
                    url = playlist.coverUrl,
                    viewModel = viewModel,
                    size = coverSize,
                    lowRes = lowResArtwork,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                FluentText(
                    text = playlist.name,
                    style = FluentTheme.typography.bodyStrong,
                    color = colors.textPrimary,
                    maxLines = if (compactRow) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                FluentText(
                    text = buildString {
                        if (playlist.trackCount > 0) append("${playlist.trackCount} 首")
                        if (playlist.creatorName.isNotBlank()) {
                            if (isNotEmpty()) append(" · ")
                            append(playlist.creatorName)
                        }
                    },
                    style = FluentTheme.typography.badge,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (compactRow) {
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

@Composable
internal fun NcmArtworkThumbnail(
    url: String,
    size: Dp,
    cornerRadius: Dp = 6.dp,
    lowRes: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    val context = LocalContext.current
    var bitmap by remember(url) {
        mutableStateOf(ArtworkImageLoader.getCached(url, lowRes))
    }
    LaunchedEffect(url, lowRes) {
        if (url.isNotBlank()) {
            if (lowRes) {
                if (bitmap == null) {
                    bitmap = ArtworkImageLoader.load(context, url, lowRes = true)
                }
            } else if (!ArtworkImageLoader.hasHighRes(url)) {
                ArtworkImageLoader.load(context, url, lowRes = false)?.let { bitmap = it }
            }
        }
    }
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(colors.accentContainer)
            .border(1.dp, colors.controlStroke, shape),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = bitmap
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
                modifier = Modifier.size((size * 0.36f).coerceIn(14.dp, 34.dp)),
            )
        }
    }
}

@Composable
private fun NetworkCover(
    url: String,
    viewModel: PlayerViewModel,
    size: Dp,
    lowRes: Boolean = false,
    modifier: Modifier = Modifier,
) {
    NcmArtworkThumbnail(url = url, size = size, cornerRadius = 6.dp, lowRes = lowRes, modifier = modifier)
}

@Composable
internal fun EmptyStateCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = FluentTheme.colors
    FluentCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(22.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FluentText(
                text = title,
                style = FluentTheme.typography.title,
                color = colors.textPrimary,
            )
            FluentText(
                text = subtitle,
                style = FluentTheme.typography.caption,
                color = colors.textSecondary,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                FluentAccentButton(onClick = onAction) {
                    FluentText(
                        text = actionLabel,
                        style = FluentTheme.typography.bodyStrong,
                        color = colors.onAccent,
                    )
                }
            }
        }
    }
}
