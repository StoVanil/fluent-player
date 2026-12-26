package io.github.zennmn.fluentplayer

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import io.github.zennmn.fluentplayer.core.AppStartDestination
import io.github.zennmn.fluentplayer.core.DefaultLyricSourcePriority
import io.github.zennmn.fluentplayer.core.deserializeLyricSourcePriority
import io.github.zennmn.fluentplayer.core.normalizeLyricSourcePriority
import io.github.zennmn.fluentplayer.core.runCatchingCancellable
import io.github.zennmn.fluentplayer.core.serializeLyricSourcePriority
import io.github.zennmn.fluentplayer.service.AudioOutputPipeline
import io.github.zennmn.fluentplayer.service.PlaybackSessionHost
import io.github.zennmn.fluentplayer.service.StatusBarLyricBridge
import io.github.zennmn.fluentplayer.service.StatusBarLyricConfig
import io.github.zennmn.fluentplayer.ui.components.BlurPipeline
import io.github.zennmn.fluentplayer.ui.components.CardRevealOrigin
import io.github.zennmn.fluentplayer.ui.components.HeroBannerMode
import io.github.zennmn.fluentplayer.core.HomeFeatureCard
import io.github.zennmn.fluentplayer.core.HomeLayoutConfig
import io.github.zennmn.fluentplayer.ui.components.MotionCurvePreset
import io.github.zennmn.fluentplayer.ui.components.PlayerBackgroundConfig
import io.github.zennmn.fluentplayer.ui.components.PlayerBackgroundMode
import io.github.zennmn.fluentplayer.ui.components.PlayerControlsStyle
import io.github.zennmn.fluentplayer.ui.components.PlayerLayoutStyle
import io.github.zennmn.fluentplayer.ui.components.parsePlayerBackgroundMode
import io.github.zennmn.fluentplayer.core.ActiveDownloadTask
import io.github.zennmn.fluentplayer.core.ArtworkImageLoader
import io.github.zennmn.fluentplayer.core.DownloadManagerStore
import io.github.zennmn.fluentplayer.core.DownloadStatus
import io.github.zennmn.fluentplayer.core.DownloadedSongRecord
import io.github.zennmn.fluentplayer.core.ListeningStatsSnapshot
import io.github.zennmn.fluentplayer.core.ListeningStatsStore
import io.github.zennmn.fluentplayer.core.PlaybackStateStore
import io.github.zennmn.fluentplayer.core.StorageUsageSummary
import io.github.zennmn.fluentplayer.core.dsp.ViperDspConfig
import io.github.zennmn.fluentplayer.core.dsp.ViperDspPreset
import io.github.zennmn.fluentplayer.core.dsp.ViperDspStore
import io.github.zennmn.fluentplayer.core.ncm.NcmAlbum
import io.github.zennmn.fluentplayer.core.ncm.NcmAlbumDetail
import io.github.zennmn.fluentplayer.core.ncm.NcmArtist
import io.github.zennmn.fluentplayer.core.ncm.NcmArtistDetail
import io.github.zennmn.fluentplayer.core.ncm.NcmCommentsPage
import io.github.zennmn.fluentplayer.core.ncm.NcmSearchType
import io.github.zennmn.fluentplayer.core.ncm.NcmSongWiki
import io.github.zennmn.fluentplayer.core.ncm.NcmUserDetail
import io.github.zennmn.fluentplayer.core.ncm.NcmUserPlayRecordItem
import io.github.zennmn.fluentplayer.core.update.ApkUpdateInstaller
import io.github.zennmn.fluentplayer.core.update.AppUpdateState
import io.github.zennmn.fluentplayer.core.update.GitHubMirrorPreset
import io.github.zennmn.fluentplayer.core.update.GitHubUpdateManager
import io.github.zennmn.fluentplayer.core.update.InstallLaunchResult
import io.github.zennmn.fluentplayer.core.update.UpdateStatus
import io.github.zennmn.fluentplayer.core.ncm.FavoriteStorageTarget
import io.github.zennmn.fluentplayer.core.ncm.LocalAccountStore
import io.github.zennmn.fluentplayer.core.ncm.NcmAccount
import io.github.zennmn.fluentplayer.core.ncm.resolveFavoriteStorageTarget
import io.github.zennmn.fluentplayer.core.ncm.NcmAudioQuality
import io.github.zennmn.fluentplayer.core.ncm.NcmClient
import io.github.zennmn.fluentplayer.core.ncm.NcmPlaylist
import io.github.zennmn.fluentplayer.core.ncm.NcmSong
import io.github.zennmn.fluentplayer.core.ncm.NcmYrcParser
import io.github.zennmn.lyrickt.LyricBlendMode
import io.github.zennmn.lyrickt.LyricSong
import io.github.zennmn.lyrickt.NativeLyricsView
import java.net.HttpURLConnection
import java.net.URL
import io.github.zennmn.fluentplayer.core.AudioMetadata
import io.github.zennmn.fluentplayer.core.AudioTagReader
import io.github.zennmn.fluentplayer.core.CachedOnlineLyric
import io.github.zennmn.fluentplayer.core.CjkSemanticLayout
import io.github.zennmn.fluentplayer.core.CrashLogStore
import io.github.zennmn.fluentplayer.core.DataMigrationBackupManager
import io.github.zennmn.fluentplayer.core.LocalMediaScanner
import io.github.zennmn.fluentplayer.core.LyricDocumentLoader
import io.github.zennmn.fluentplayer.core.NeteaseDeepLink
import io.github.zennmn.fluentplayer.core.parseNeteaseDeepLink
import io.github.zennmn.fluentplayer.core.source.MusicSourceRegistry
import io.github.zennmn.fluentplayer.core.source.NeteaseSource
import io.github.zennmn.fluentplayer.core.source.SandboxedScriptRunner
import io.github.zennmn.fluentplayer.core.source.ScriptMusicSource
import io.github.zennmn.fluentplayer.core.source.ScriptSourceFormat
import io.github.zennmn.fluentplayer.core.source.ScriptSourceRecord
import io.github.zennmn.fluentplayer.core.source.ScriptSourceSecurity
import io.github.zennmn.fluentplayer.core.source.ScriptSourceStore
import io.github.zennmn.fluentplayer.core.source.SourceTrack
import io.github.zennmn.fluentplayer.core.LyricFileDecoder
import io.github.zennmn.fluentplayer.core.LyricMatchTarget
import io.github.zennmn.fluentplayer.core.LyricsFormat
import io.github.zennmn.fluentplayer.core.OnlineLyricCandidate
import io.github.zennmn.fluentplayer.core.OnlineLyricRepository
import io.github.zennmn.fluentplayer.core.OnlineLyricSource
import io.github.zennmn.fluentplayer.core.PlaybackQueueState
import io.github.zennmn.fluentplayer.core.PlayerActionButton
import io.github.zennmn.fluentplayer.core.PlayerCustomActions
import io.github.zennmn.fluentplayer.core.PseudoWordGranularity
import io.github.zennmn.fluentplayer.core.PseudoWordOptions
import io.github.zennmn.fluentplayer.core.PseudoWordTiming
import io.github.zennmn.fluentplayer.core.RepeatMode
import io.github.zennmn.fluentplayer.core.SyncedLyricEntry
import io.github.zennmn.fluentplayer.core.TrackItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID

data class PlayerUiState(
    val localLibrary: List<TrackItem> = emptyList(),
    val queue: PlaybackQueueState = PlaybackQueueState(),
    val isPlaying: Boolean = false,
    val incognitoMode: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val preparedLyric: NativeLyricsView.PreparedSong? = null,
    val protectedPhrases: Set<String> = emptySet(),
    val lyricVersion: Int = 0,
    val lyricSourceLabel: String = "暂无歌词",
    val artworkBitmap: Bitmap? = null,
    val prevArtworkBitmap: Bitmap? = null,
    val nextArtworkBitmap: Bitmap? = null,
    val artworkSeedColor: Color? = null,
    val colorSchemeModeIndex: Int = 0,
    val useArtworkColor: Boolean = true,
    val accentPresetIndex: Int = 0,
    val micaTintEnabled: Boolean = true,
    val acrylicEnabled: Boolean = true,
    val coverSwipeBlurEnabled: Boolean = true,
    val miuixFlowBackgroundEnabled: Boolean = true,
    val miuixFlowFollowCover: Boolean = true,
    val playerBackgroundConfig: PlayerBackgroundConfig = PlayerBackgroundConfig(),
    val heroTitleBarEnabled: Boolean = true,
    val heroBannerMode: HeroBannerMode = HeroBannerMode.DEFAULT_RIBBON,
    val heroCustomImagePath: String? = null,
    val heroCustomBitmap: Bitmap? = null,
    val heroDefaultCollapsed: Boolean = false,
    val blurPipeline: BlurPipeline = BlurPipeline.RENDER_EFFECT,
    val audioOutputPipeline: AudioOutputPipeline = AudioOutputPipeline.AUDIO_TRACK,
    val aaudioExclusiveMode: Boolean = false,
    val gaplessEnabled: Boolean = false,
    val crossfadeDurationMs: Int = 0,
    val activeAudioPipelineStatus: String = "AudioTrack · 标准输出",
    val homeLayoutConfig: HomeLayoutConfig = HomeLayoutConfig(),
    val appStartDestination: AppStartDestination = AppStartDestination.LIBRARY,
    val lastVisitedTab: Int = 0,
    val lastVisitedNcmSubTab: Int = 0,
    val hidePlayerTabBar: Boolean = false,
    val playerControlsStyle: PlayerControlsStyle = PlayerControlsStyle.FLUENT,
    val playerLayoutStyle: PlayerLayoutStyle = PlayerLayoutStyle.CLASSIC_FLUENT,
    val motionCurvePreset: MotionCurvePreset = MotionCurvePreset.FLUENT_2,
    val rememberPlaybackProgress: Boolean = true,
    val viperConfig: ViperDspConfig = ViperDspConfig(),
    val songListDoubleColumn: Boolean = false,
    val playlistDoubleColumn: Boolean = true,
    val cardRevealOrigin: CardRevealOrigin = CardRevealOrigin.TOP_DOWN,
    val lyricSourcePriority: List<OnlineLyricSource> = DefaultLyricSourcePriority,
    val squircleEnabled: Boolean = true,
    val showTranslation: Boolean = true,
    val showPronunciation: Boolean = true,
    val distanceBlur: Boolean = true,
    val lightweightMode: Boolean = false,
    // Lyric tuning parameters
    val lyricFontSizeOffsetSp: Float = 0f,
    val lyricLineSpacingOffsetDp: Float = 0f,
    val lyricFocusCenterRatio: Float = 0.44f,
    val lyricFontWeight: Int = 0,
    val lyricBlurOffsetPx: Int = 0,
    val lyricOffsetMs: Long = 0L,
    val lyricPronunciationAsPrimary: Boolean = false,
    val lyricBlendMode: LyricBlendMode = LyricBlendMode.MEILOX_PLUS,
    // Folia ported lyric settings
    val autoFetchOnlineLyrics: Boolean = true,
    val enablePseudoWord: Boolean = true,
    val pseudoWordGranularity: PseudoWordGranularity = PseudoWordGranularity.CJK,
    val enableCjkSemanticLayout: Boolean = true,
    // Online lyrics search state
    val onlineLyricCacheCount: Int = 0,
    val isSearchingOnlineLyrics: Boolean = false,
    val onlineSearchResults: List<OnlineLyricCandidate> = emptyList(),
    val onlineSearchError: String? = null,
    // Custom player action buttons
    val topRightActions: List<PlayerActionButton> = PlayerCustomActions.DefaultTopRightActions,
    val titleRightActions: List<PlayerActionButton> = PlayerCustomActions.DefaultTitleRightActions,
    val bottomActions: List<PlayerActionButton> = PlayerCustomActions.DefaultBottomActions,
    // Netease Cloud Music (ncm-api-rs) state
    val ncmAccount: NcmAccount? = null,
    val sharedVipMode: Boolean = false,
    val ncmVipAccount: NcmAccount? = null,
    val ncmLoginForVipSlot: Boolean = false,
    val localFavorites: List<NcmSong> = emptyList(),
    val localHistory: List<NcmSong> = emptyList(),
    val accountLikedSongIds: Set<Long> = emptySet(),
    val incognitoLikedSongIds: Set<Long> = emptySet(),
    val ncmUseExternalServer: Boolean = false,
    val ncmServerUrl: String = "",
    val ncmTrustLanServer: Boolean = false,
    val showFirstLaunchMigrationPrompt: Boolean = false,
    val scriptSources: List<ScriptSourceRecord> = emptyList(),
    val statusBarLyricConfig: StatusBarLyricConfig = StatusBarLyricConfig(),
    val ncmAudioQuality: NcmAudioQuality = NcmAudioQuality.EXHIGH,
    val ncmSearchResults: List<NcmSong> = emptyList(),
    val ncmSearchType: NcmSearchType = NcmSearchType.SONG,
    val ncmAlbumSearchResults: List<NcmAlbum> = emptyList(),
    val ncmArtistSearchResults: List<NcmArtist> = emptyList(),
    val ncmPlaylistSearchResults: List<NcmPlaylist> = emptyList(),
    val ncmIsSearching: Boolean = false,
    val ncmSelectedArtist: NcmArtistDetail? = null,
    val ncmSelectedAlbum: NcmAlbumDetail? = null,
    val ncmSelectedUser: NcmUserDetail? = null,
    val followedArtistIds: Set<Long> = emptySet(),
    val subscribedAlbumIds: Set<Long> = emptySet(),
    val followedUserIds: Set<Long> = emptySet(),
    val ncmIsLoadingDetail: Boolean = false,
    val ncmFmModeActive: Boolean = false,
    val commentsTargetSong: NcmSong? = null,
    val commentsPage: NcmCommentsPage? = null,
    val commentsLoading: Boolean = false,
    val commentsError: String? = null,
    val wikiTargetSong: NcmSong? = null,
    val songWiki: NcmSongWiki? = null,
    val wikiLoading: Boolean = false,
    val wikiError: String? = null,
    val listeningStats: ListeningStatsSnapshot = ListeningStatsSnapshot(),
    val ncmWeekRecord: List<NcmUserPlayRecordItem> = emptyList(),
    val ncmAllRecord: List<NcmUserPlayRecordItem> = emptyList(),
    val statsLoadingNcm: Boolean = false,
    val downloadedSongs: List<DownloadedSongRecord> = emptyList(),
    val activeDownloads: List<ActiveDownloadTask> = emptyList(),
    val storageUsage: StorageUsageSummary = StorageUsageSummary(),
    val sleepTimerRemainingMs: Long = 0L,
    val sleepTimerStopAfterCurrent: Boolean = false,
    val ncmPersonalizedPlaylists: List<NcmPlaylist> = emptyList(),
    val ncmToplists: List<NcmPlaylist> = emptyList(),
    val ncmRecommendedSongs: List<NcmSong> = emptyList(),
    val ncmDailySongs: List<NcmSong> = emptyList(),
    val ncmUserPlaylists: List<NcmPlaylist> = emptyList(),
    val ncmSelectedPlaylist: NcmPlaylist? = null,
    val ncmPlaylistTracks: List<NcmSong> = emptyList(),
    val ncmIsLoadingFeed: Boolean = false,
    val ncmQrKey: String? = null,
    val ncmQrUrl: String? = null,
    val ncmQrStatusText: String = "",
    val ncmIsCheckingLogin: Boolean = false,
    val ncmPhoneAuthBusy: Boolean = false,
    val ncmPhoneAuthError: String? = null,
    val ncmSmsCooldownSec: Int = 0,
    val ncmError: String? = null,
    val appUpdate: AppUpdateState = AppUpdateState(),
    val toastMessage: String? = null,
) {
    val activeFavoriteSongIds: Set<Long>
        get() = when {
            incognitoMode -> incognitoLikedSongIds
            ncmAccount != null -> accountLikedSongIds
            else -> localFavorites.mapTo(HashSet()) { it.id }
        }

    val lyricsIntegratedEnabled: Boolean
        get() = playerLayoutStyle == PlayerLayoutStyle.LYRICS_INTEGRATED
}

private data class RawLyricSourceData(
    val sourcePrefix: String,
    val primaryText: String,
    val translationText: String = "",
    val romanizationText: String = "",
    val syltEntries: List<SyncedLyricEntry> = emptyList(),
    val fallbackDurationMs: Long = 0L,
)

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val ncmClient = NcmClient(application)
    private val scriptSourceStore = ScriptSourceStore(application)
    private val sandboxedScriptRunner = SandboxedScriptRunner(application)
    val sourceRegistry = MusicSourceRegistry(
        initialSources = listOf(NeteaseSource(ncmClient)),
    )
    private val localAccountStore = LocalAccountStore(application)
    private val playbackStateStore = PlaybackStateStore(application)
    private val viperDspStore = ViperDspStore(application)
    private val listeningStatsStore = ListeningStatsStore(application)
    private val downloadStore = DownloadManagerStore(application)
    private val lyricRepo = OnlineLyricRepository(application, ncmClient)
    private val prefs = application.getSharedPreferences("fluent_player_prefs", Context.MODE_PRIVATE)
    private val artworkCache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    private val _uiState = MutableStateFlow(
        PlayerUiState(
            onlineLyricCacheCount = lyricRepo.cacheCount(),
            acrylicEnabled = prefs.getBoolean("acrylic_enabled", true),
            coverSwipeBlurEnabled = prefs.getBoolean("cover_swipe_blur_enabled", true),
            miuixFlowBackgroundEnabled = prefs.getBoolean("miuix_flow_bg_enabled", true),
            miuixFlowFollowCover = prefs.getBoolean("miuix_flow_follow_cover", true),
            playerBackgroundConfig = PlayerBackgroundConfig(
                mode = parsePlayerBackgroundMode(
                    prefs.getString(
                        "player_bg_mode",
                        if (prefs.getBoolean("miuix_flow_bg_enabled", true)) PlayerBackgroundMode.HYPER_FLUID.id
                        else PlayerBackgroundMode.COVER_BLUR.id,
                    ),
                ),
                fluidDynamic = prefs.getBoolean("bg_fluid_dynamic", true),
                fluidFollowCover = prefs.getBoolean("bg_fluid_follow_cover", prefs.getBoolean("miuix_flow_follow_cover", true)),
                fluidSpeed = prefs.getFloat("bg_fluid_speed", 1.0f).coerceIn(0.25f, 2.5f),
                fluidSaturation = prefs.getFloat("bg_fluid_saturation", 1.0f).coerceIn(0.5f, 1.6f),
                fluidDarken = prefs.getFloat("bg_fluid_darken", 0.24f).coerceIn(0.05f, 0.72f),
                blurRadiusDp = prefs.getFloat("bg_blur_radius_dp", 56f).coerceIn(8f, 100f),
                blurDarken = prefs.getFloat("bg_blur_darken", 0.42f).coerceIn(0.08f, 0.82f),
                blurSaturation = prefs.getFloat("bg_blur_saturation", 1.15f).coerceIn(0.4f, 1.8f),
                blurBreathing = prefs.getBoolean("bg_blur_breathing", true),
                appleFlowSpeed = prefs.getFloat("bg_apple_speed", 1.0f).coerceIn(0.2f, 2.5f),
                appleMeshSubdivision = prefs.getInt("bg_apple_subdivision", 6).coerceIn(2, 12),
                appleRenderScale = prefs.getFloat("bg_apple_render_scale", 0.55f).coerceIn(0.25f, 1.0f),
                appleLowFreqBeat = prefs.getFloat("bg_apple_beat", 0.35f).coerceIn(0f, 1.0f),
                appleSaturation = prefs.getFloat("bg_apple_saturation", 1.18f).coerceIn(0.5f, 1.8f),
                appleDarken = prefs.getFloat("bg_apple_darken", 0.22f).coerceIn(0.05f, 0.72f),
            ),
            followedArtistIds = prefs.getStringSet("followed_artist_ids", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet(),
            subscribedAlbumIds = prefs.getStringSet("subscribed_album_ids", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet(),
            followedUserIds = prefs.getStringSet("followed_user_ids", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet(),
            heroTitleBarEnabled = prefs.getBoolean("hero_title_bar_enabled", true),
            heroBannerMode = HeroBannerMode.entries.firstOrNull {
                it.name == prefs.getString("hero_banner_mode", HeroBannerMode.DEFAULT_RIBBON.name)
            } ?: HeroBannerMode.DEFAULT_RIBBON,
            heroCustomImagePath = prefs.getString("hero_custom_image_path", null)?.takeIf { it.isNotBlank() },
            heroCustomBitmap = prefs.getString("hero_custom_image_path", null)
                ?.takeIf { it.isNotBlank() && java.io.File(it).exists() }
                ?.let { path -> runCatching { BitmapFactory.decodeFile(path) }.getOrNull() },
            heroDefaultCollapsed = prefs.getBoolean("hero_default_collapsed", false),
            blurPipeline = BlurPipeline.fromId(prefs.getString("blur_pipeline", BlurPipeline.RENDER_EFFECT.id)),
            audioOutputPipeline = AudioOutputPipeline.fromId(prefs.getString("audio_output_pipeline", AudioOutputPipeline.AUDIO_TRACK.id)),
            aaudioExclusiveMode = prefs.getBoolean("aaudio_exclusive_mode", false),
            gaplessEnabled = prefs.getBoolean("gapless_enabled", false),
            crossfadeDurationMs = prefs.getInt("crossfade_duration_ms", 0).coerceIn(0, 8000),
            homeLayoutConfig = HomeLayoutConfig.deserialize(prefs.getString("home_layout_config", null)),
            appStartDestination = AppStartDestination.fromId(prefs.getString("app_start_destination", null)),
            lastVisitedTab = prefs.getInt("last_visited_tab", 0).coerceIn(0, 2),
            lastVisitedNcmSubTab = prefs.getInt("last_visited_ncm_subtab", 0).coerceIn(0, 2),
            hidePlayerTabBar = prefs.getBoolean("hide_player_tab_bar", false),
            playerControlsStyle = PlayerControlsStyle.entries.firstOrNull {
                it.id == prefs.getString("player_controls_style", PlayerControlsStyle.FLUENT.id)
            } ?: PlayerControlsStyle.FLUENT,
            playerLayoutStyle = PlayerLayoutStyle.entries.firstOrNull {
                it.id == prefs.getString("player_layout_style", PlayerLayoutStyle.CLASSIC_FLUENT.id)
            } ?: PlayerLayoutStyle.CLASSIC_FLUENT,
            motionCurvePreset = MotionCurvePreset.entries.firstOrNull {
                it.id == prefs.getString("motion_curve_preset", MotionCurvePreset.FLUENT_2.id)
            } ?: MotionCurvePreset.FLUENT_2,
            rememberPlaybackProgress = prefs.getBoolean("remember_playback_progress", true),
            viperConfig = viperDspStore.load(),
            lyricFontSizeOffsetSp = prefs.getFloat("lyric_font_size_offset_sp", 0f).coerceIn(-6f, 12f),
            lyricLineSpacingOffsetDp = prefs.getFloat("lyric_line_spacing_offset_dp", 0f).coerceIn(-8f, 16f),
            lyricFocusCenterRatio = prefs.getFloat("lyric_focus_center_ratio", 0.44f).coerceIn(0.25f, 0.60f),
            lyricFontWeight = prefs.getInt("lyric_font_weight", 0),
            lyricBlurOffsetPx = prefs.getInt("lyric_blur_offset_px", 0).coerceIn(-3, 6),
            lyricOffsetMs = prefs.getLong("lyric_offset_ms", 0L).coerceIn(-3_000L, 3_000L),
            lyricPronunciationAsPrimary = prefs.getBoolean("lyric_pronunciation_as_primary", false),
            lyricBlendMode = LyricBlendMode.fromId(prefs.getString("lyric_blend_mode", LyricBlendMode.MEILOX_PLUS.id)),
            songListDoubleColumn = prefs.getBoolean("song_list_double_col", false),
            playlistDoubleColumn = prefs.getBoolean("playlist_double_col", true),
            cardRevealOrigin = CardRevealOrigin.entries.firstOrNull {
                it.id == prefs.getString("card_reveal_origin", CardRevealOrigin.TOP_DOWN.id)
            } ?: CardRevealOrigin.TOP_DOWN,
            lyricSourcePriority = deserializeLyricSourcePriority(prefs.getString("lyric_source_priority", null)),
            topRightActions = PlayerCustomActions.normalizeTopRightActions(
                PlayerCustomActions.deserializeActions(prefs.getString("top_right_actions", null)),
            ),
            titleRightActions = if (prefs.contains("title_right_actions")) {
                PlayerCustomActions.normalizeTitleRightActions(
                    PlayerCustomActions.deserializeActions(prefs.getString("title_right_actions", null)),
                )
            } else {
                PlayerCustomActions.DefaultTitleRightActions
            },
            bottomActions = PlayerCustomActions.normalizeBottomActions(
                PlayerCustomActions.deserializeActions(prefs.getString("bottom_actions", null)),
            ),
            listeningStats = listeningStatsStore.loadSnapshot(),
            downloadedSongs = downloadStore.loadCompleted(),
            storageUsage = downloadStore.computeStorageUsage(lyricRepo.cacheDirectory(), lyricRepo.cacheCount()),
            sharedVipMode = ncmClient.sharedVipMode,
            localFavorites = localAccountStore.loadFavorites(),
            localHistory = localAccountStore.loadHistory(),
            ncmUseExternalServer = ncmClient.useExternalServer,
            ncmServerUrl = ncmClient.serverBaseUrl,
            ncmTrustLanServer = ncmClient.trustLanServer,
            showFirstLaunchMigrationPrompt = DataMigrationBackupManager.shouldShowFirstLaunchPrompt(application, ncmClient),
            scriptSources = scriptSourceStore.loadAll(),
            statusBarLyricConfig = StatusBarLyricConfig(
                flymeEnabled = prefs.getBoolean("status_lyric_flyme", false),
                colorOsEnabled = prefs.getBoolean("status_lyric_coloros", false),
                superLyricEnabled = prefs.getBoolean("status_lyric_superlyric", false),
                lyriconEnabled = prefs.getBoolean("status_lyric_lyricon", false),
            ),
            ncmAudioQuality = NcmAudioQuality.entries.firstOrNull {
                it.level == prefs.getString("ncm_quality", NcmAudioQuality.EXHIGH.level)
            } ?: NcmAudioQuality.EXHIGH,
            appUpdate = AppUpdateState(
                autoCheckOnStartup = prefs.getBoolean("update_auto_check", false),
                githubRepo = prefs.getString("update_github_repo", BuildConfig.GITHUB_REPO)
                    ?.let { raw ->
                        val norm = GitHubUpdateManager.normalizeGitHubRepo(raw)
                        if (norm.equals("StoVanil/fluent-player", ignoreCase = true)) {
                            prefs.edit().putString("update_github_repo", BuildConfig.GITHUB_REPO).apply()
                            BuildConfig.GITHUB_REPO
                        } else norm
                    }
                    ?: BuildConfig.GITHUB_REPO,
                mirrorPreset = GitHubMirrorPreset.entries.firstOrNull {
                    it.id == prefs.getString("update_mirror_preset", GitHubMirrorPreset.DIRECT.id)
                } ?: GitHubMirrorPreset.DIRECT,
                customMirrorPrefix = prefs.getString("update_custom_mirror", "").orEmpty(),
                skippedVersionTag = prefs.getString("update_skipped_tag", "").orEmpty(),
            ),
        ),
    )
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    var player: ExoPlayer = run {
        PlaybackSessionHost.setInitialAudioPipeline(
            AudioOutputPipeline.fromId(prefs.getString("audio_output_pipeline", AudioOutputPipeline.AUDIO_TRACK.id)),
            prefs.getBoolean("aaudio_exclusive_mode", false),
        )
        PlaybackSessionHost.getOrCreatePlayer(application)
    }
        private set

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            lyricsView?.syncPlayback(player.currentPosition.coerceAtLeast(0L), isPlaying)
            val tr = _uiState.value.queue.currentTrack
            if (tr != null) {
                PlaybackSessionHost.refreshWidgetsIfAttached(
                    title = tr.displayTitle,
                    artist = tr.displayArtist,
                    isPlaying = isPlaying,
                    artworkBytes = PlaybackSessionHost.getCachedArtworkForMedia(tr.id),
                )
            }
            if (!isPlaying) {
                StatusBarLyricBridge.clearAll(getApplication())
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_READY -> {
                    val dur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
                    if (dur > 0L) {
                        _uiState.update { state ->
                            val current = state.queue.currentTrack
                            val updatedQueue = if (current != null && current.metadata.durationMs <= 0L) {
                                state.queue.updateMetadata(current.id, current.metadata.copy(durationMs = dur))
                            } else state.queue
                            state.copy(durationMs = dur, queue = updatedQueue)
                        }
                    }
                    confirmPendingSeekIfAny()
                    val restorePos = pendingRestorePositionMs
                    if (restorePos != null && restorePos > 0L) {
                        pendingRestorePositionMs = null
                        val clamped = if (dur > 0L) restorePos.coerceAtMost((dur - 1_000L).coerceAtLeast(0L)) else restorePos
                        player.seekTo(clamped)
                        _uiState.update { it.copy(positionMs = clamped) }
                        lyricsView?.syncPlayback(clamped, player.isPlaying, discontinuity = true)
                    }
                    scheduleNextTrackPrefetch(dur = dur)
                }
                Player.STATE_ENDED -> {
                    // Handled centrally by PlaybackSessionHost.onTrackEnded so it runs even when Activity is destroyed.
                }
                else -> Unit
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                val target = pendingSeekTargetMs
                if (target != null) {
                    pendingSeekTargetMs = null
                    lyricsView?.confirmSeek(newPosition.positionMs, player.isPlaying, requestedPositionMs = target)
                } else {
                    lyricsView?.syncPlayback(newPosition.positionMs, player.isPlaying, discontinuity = true)
                }
            } else if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
                lyricsView?.syncPlayback(newPosition.positionMs, player.isPlaying, discontinuity = true)
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            enrichCurrentTrackFromExoTracks(tracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            val current = _uiState.value.queue.currentTrack
            val songId = current?.ncmSongId
            if (current != null && songId != null && (currentTrackUsedPrefetchedUrl || currentTrackUrlRetryCount == 0)) {
                PlaybackSessionHost.urlPrefetchCache.invalidate(songId)
                currentTrackUsedPrefetchedUrl = false
                currentTrackUrlRetryCount++
                playCurrentTrack(autoPlay = true, fromAutoAdvance = true)
                return
            }
            _uiState.update { it.copy(isPlaying = false) }
            CrashLogStore.recordError("ExoPlayer", "onPlayerError: ${error.errorCodeName} track=${current?.displayTitle.orEmpty()}", error)
            lyricsView?.syncPlayback(player.currentPosition.coerceAtLeast(0L), false)
            showToast("播放失败：${error.errorCodeName}")
        }
    }

    private var lyricsView: NativeLyricsView? = null
    private var lyricJob: Job? = null
    private var metadataJob: Job? = null
    private var importJob: Job? = null
    private var searchJob: Job? = null
    private var tickerJob: Job? = null
    private var ncmStreamJob: Job? = null
    private var ncmSearchJob: Job? = null
    private var ncmFeedJob: Job? = null
    private var ncmQrPollJob: Job? = null
    private var ncmSmsCooldownJob: Job? = null
    private var prefetchJob: Job? = null
    private var prefetchTargetSongId: Long? = null
    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var adjacentArtJob: Job? = null
    private var ncmDetailJob: Job? = null
    private var commentsJob: Job? = null
    private var wikiJob: Job? = null
    private val downloadJobs = LinkedHashMap<Long, Job>()
    private var lastStatsPersistMs = 0L
    private var lastTickerWallMs = 0L

    private var isDraggingSeek = false
    private var pendingSeekTargetMs: Long? = null
    private var pendingRestorePositionMs: Long? = null
    private var lastProgressPersistMs = 0L
    private var loadedTrackId: String? = null
    private var activeQueuePlaylistId: Long? = null
    private var currentRawLyric: RawLyricSourceData? = null
    private var currentTrackUsedPrefetchedUrl = false
    private var currentTrackUrlRetryCount = 0

    init {
        lyricRepo.priorityOrder = _uiState.value.lyricSourcePriority
        rebuildSourceRegistry()
        PlaybackSessionHost.updateViperConfig(_uiState.value.viperConfig)
        PlaybackSessionHost.updateSeamlessConfig(_uiState.value.gaplessEnabled, _uiState.value.crossfadeDurationMs)
        PlaybackSessionHost.onTrackEnded = { handleTrackEnded() }
        PlaybackSessionHost.onSkipNext = { skipNext() }
        PlaybackSessionHost.onSkipPrevious = { skipPrevious() }
        PlaybackSessionHost.hasQueueNavigation = { _uiState.value.queue.items.size > 1 }
        PlaybackSessionHost.onAudioPipelineStatusChanged = { status ->
            _uiState.update { it.copy(activeAudioPipelineStatus = status) }
        }
        PlaybackSessionHost.onExternalQueueChanged = { hostQueue, activeId ->
            if (loadedTrackId != activeId) {
                loadedTrackId = activeId
                _uiState.update {
                    it.copy(
                        queue = hostQueue,
                        preparedLyric = null,
                        protectedPhrases = emptySet(),
                        lyricVersion = it.lyricVersion + 1,
                        lyricSourceLabel = "正在加载歌词...",
                    )
                }
                lyricsView?.setSong(null)
                hostQueue.currentTrack?.let { tr ->
                    if (tr.ncmSongId != null) updateActiveNcmArtworkAndLyrics(tr)
                    else refreshTrackMetadataAndLyrics(tr)
                }
                preloadAdjacentArtworks()
            }
        }
        PlaybackSessionHost.onSleepTimerChanged = { remMs, stopAfter ->
            _uiState.update {
                it.copy(
                    sleepTimerRemainingMs = remMs,
                    sleepTimerStopAfterCurrent = stopAfter,
                )
            }
        }
        PlaybackSessionHost.onSleepTimerTriggered = { msg ->
            _uiState.update {
                it.copy(
                    sleepTimerRemainingMs = 0L,
                    sleepTimerStopAfterCurrent = false,
                    isPlaying = false,
                )
            }
            lyricsView?.syncPlayback(player.currentPosition.coerceAtLeast(0L), false)
            showToast(msg)
        }
        _uiState.update {
            it.copy(
                activeAudioPipelineStatus = PlaybackSessionHost.activeAudioPipelineStatus,
                sleepTimerRemainingMs = PlaybackSessionHost.currentSleepTimerRemainingMs(),
                sleepTimerStopAfterCurrent = PlaybackSessionHost.sleepTimerStopAfterCurrent,
            )
        }
        player.addListener(playerListener)

        startTicker()
        if (PlaybackSessionHost.hasActiveQueueSnapshot()) {
            val restoredQueue = PlaybackSessionHost.syncedQueue
            val restoredSpeed = PlaybackSessionHost.syncedPlaybackSpeed
            loadedTrackId = PlaybackSessionHost.syncedLoadedTrackId
            val dur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET }
                ?: restoredQueue.currentTrack?.metadata?.durationMs
                ?: 0L
            _uiState.update {
                it.copy(
                    queue = restoredQueue,
                    playbackSpeed = restoredSpeed,
                    isPlaying = player.isPlaying,
                    positionMs = player.currentPosition.coerceAtLeast(0L),
                    durationMs = dur,
                )
            }
            restoredQueue.currentTrack?.let { active ->
                if (active.ncmSongId != null) updateActiveNcmArtworkAndLyrics(active)
                else refreshTrackMetadataAndLyrics(active)
            }
            syncHostSnapshot()
        } else {
            val saved = if (_uiState.value.rememberPlaybackProgress) playbackStateStore.load() else null
            if (saved != null) {
                val restoredQueue = saved.toQueueState()
                pendingRestorePositionMs = saved.positionMs.takeIf { it > 1_000L }
                _uiState.update {
                    it.copy(
                        queue = restoredQueue,
                        positionMs = saved.positionMs,
                        durationMs = saved.durationMs,
                        playbackSpeed = saved.playbackSpeed,
                        isPlaying = false,
                    )
                }
                playCurrentTrack(autoPlay = false)
            } else {
                loadDemoTrack(autoPlay = false)
            }
        }
        refreshNcmSession()
        if (_uiState.value.appUpdate.autoCheckOnStartup) {
            viewModelScope.launch {
                delay(2_500L)
                checkForAppUpdate(manual = false)
            }
        }
    }

    private fun currentAccountScopeTag(): String {
        val st = _uiState.value
        return when {
            st.incognitoMode -> "incognito"
            st.sharedVipMode && st.ncmVipAccount != null -> "vip:${st.ncmVipAccount.uid}"
            st.ncmAccount != null -> "primary:${st.ncmAccount.uid}"
            else -> "anon"
        }
    }

    private fun syncHostSnapshot() {
        val st = _uiState.value
        PlaybackSessionHost.syncPlaybackSnapshot(
            queue = st.queue,
            playbackSpeed = st.playbackSpeed,
            ncmQuality = st.ncmAudioQuality,
            loadedTrackId = loadedTrackId,
            accountScopeTag = currentAccountScopeTag(),
        )
        PlaybackSessionHost.syncedLocalLibrary = st.localLibrary
        PlaybackSessionHost.syncedFavoriteTracks = st.localFavorites.map { song ->
            TrackItem(
                id = "ncm:${song.id}",
                uriString = "",
                ncmSongId = song.id,
                artworkUrl = song.artworkUrl,
                metadata = AudioMetadata(
                    title = song.name,
                    artist = song.artists,
                    album = song.album,
                    durationMs = song.durationMs,
                ),
            )
        }
    }

    private fun handleTrackEnded() {
        if (PlaybackSessionHost.sleepTimerStopAfterCurrent || _uiState.value.sleepTimerStopAfterCurrent) {
            PlaybackSessionHost.cancelSleepTimer(getApplication())
            _uiState.update {
                it.copy(
                    sleepTimerStopAfterCurrent = false,
                    sleepTimerRemainingMs = 0L,
                    isPlaying = false,
                )
            }
            player.playWhenReady = false
            player.pause()
            lyricsView?.syncPlayback(player.currentPosition.coerceAtLeast(0L), false)
            showToast("定时关闭：本曲已播完，已停止播放")
            return
        }
        val q = _uiState.value.queue
        val nextIdx = q.peekNextIndex(autoAdvance = true)
        if (_uiState.value.ncmFmModeActive && q.items.size - q.currentIndex <= 2) {
            fetchMoreFmTracks()
        }
        if (nextIdx >= 0 && q.items.size > 1) {
            val advanced = q.advanceToNext(autoAdvance = true)
            _uiState.update { it.copy(queue = advanced) }
            playCurrentTrack(autoPlay = true, fromAutoAdvance = true, switchDirection = TrackSwitchDirection.NEXT)
        } else if (nextIdx == 0 && q.repeatMode == RepeatMode.ONE) {
            player.seekTo(0L)
            player.playWhenReady = true
            player.play()
            lyricsView?.syncPlayback(0L, true, discontinuity = true)
        } else {
            _uiState.update { it.copy(isPlaying = false, positionMs = it.durationMs) }
            lyricsView?.syncPlayback(player.duration.coerceAtLeast(0L), false)
        }
    }

    private fun scheduleNextTrackPrefetch(dur: Long) {
        // Proactively prefetch the next 2 NCM tracks shortly after STATE_READY
        // so screen-off transitions hit the cache without waiting for the last 30s.
        prefetchJob?.cancel()
        prefetchJob = PlaybackSessionHost.serviceScope.launch {
            delay(1_500L)
            PlaybackSessionHost.prefetchUpcomingNcmUrls(getApplication(), maxAhead = 2)
        }
    }

    fun reconcileWithHostIfNeeded() {
        val hostTrackId = PlaybackSessionHost.syncedLoadedTrackId ?: return
        val hostQueue = PlaybackSessionHost.syncedQueue
        _uiState.update {
            it.copy(
                sleepTimerRemainingMs = PlaybackSessionHost.currentSleepTimerRemainingMs(),
                sleepTimerStopAfterCurrent = PlaybackSessionHost.sleepTimerStopAfterCurrent,
            )
        }
        if (hostTrackId != loadedTrackId && hostQueue.items.isNotEmpty()) {
            loadedTrackId = hostTrackId
            _uiState.update {
                it.copy(
                    queue = hostQueue,
                    isPlaying = player.isPlaying,
                    positionMs = player.currentPosition.coerceAtLeast(0L),
                    durationMs = player.duration.takeIf { d -> d > 0L && d != C.TIME_UNSET }
                        ?: hostQueue.currentTrack?.metadata?.durationMs ?: 0L,
                    preparedLyric = null,
                    protectedPhrases = emptySet(),
                    lyricVersion = it.lyricVersion + 1,
                    lyricSourceLabel = "正在加载歌词...",
                )
            }
            lyricsView?.setSong(null)
            hostQueue.currentTrack?.let { tr ->
                if (tr.ncmSongId != null) updateActiveNcmArtworkAndLyrics(tr)
                else refreshTrackMetadataAndLyrics(tr)
            }
            preloadAdjacentArtworks()
        }
    }

    fun setAppStartDestination(destination: AppStartDestination) {
        prefs.edit().putString("app_start_destination", destination.id).apply()
        _uiState.update { it.copy(appStartDestination = destination) }
        showToast("启动界面已设为：${destination.label}")
    }

    fun recordNavigationPosition(tab: Int, ncmSubTab: Int) {
        val safeTab = tab.coerceIn(0, 2)
        val safeSub = ncmSubTab.coerceIn(0, 2)
        if (_uiState.value.lastVisitedTab == safeTab && _uiState.value.lastVisitedNcmSubTab == safeSub) return
        prefs.edit()
            .putInt("last_visited_tab", safeTab)
            .putInt("last_visited_ncm_subtab", safeSub)
            .apply()
        _uiState.update { it.copy(lastVisitedTab = safeTab, lastVisitedNcmSubTab = safeSub) }
    }

    private fun prefetchNextTrackIfNeeded() {
        val st = _uiState.value
        val q = st.queue
        if (q.items.size <= 1 || q.repeatMode == RepeatMode.ONE) return
        val nextIdx = q.peekNextIndex(autoAdvance = true)
        val nextTrack = q.items.getOrNull(nextIdx) ?: return
        val nextSongId = nextTrack.ncmSongId ?: return
        val quality = st.ncmAudioQuality
        val scopeTag = currentAccountScopeTag()
        if (PlaybackSessionHost.urlPrefetchCache.getValid(nextSongId, quality, scopeTag) != null) return
        if (prefetchTargetSongId == nextSongId && prefetchJob?.isActive == true) return
        prefetchTargetSongId = nextSongId
        prefetchJob?.cancel()
        prefetchJob = PlaybackSessionHost.serviceScope.launch {
            try {
                val res = runCatchingCancellable { ncmClient.getSongUrl(nextSongId, quality) }.getOrNull()
                if (res != null && res.url.isNotBlank()) {
                    PlaybackSessionHost.urlPrefetchCache.put(nextSongId, quality, scopeTag, res)
                }
            } finally {
                if (prefetchTargetSongId == nextSongId) {
                    prefetchTargetSongId = null
                }
            }
        }
    }

    fun bindLyricsView(view: NativeLyricsView) {
        if (lyricsView === view) return
        lyricsView = view
        view.playbackPositionReader = {
            if (player.isPlaying) player.currentPosition else null
        }
        view.onSeek = { targetMs -> seekTo(targetMs) }
        view.onLyricLongPress = { targetMs ->
            showToast("当前句起点：${formatTime(targetMs)}")
            true
        }
        val st = _uiState.value
        view.showAnnotations(st.showTranslation, st.showPronunciation)
        view.setDistanceBlur(st.distanceBlur, st.lyricBlurOffsetPx)
        view.setFontWeight(st.lyricFontWeight)
        view.lyricOffsetMs = st.lyricOffsetMs
        view.setLightweightMode(st.lightweightMode)
        view.setProtectedPhrases(st.protectedPhrases)
        if (st.preparedLyric != null) {
            view.setPreparedSong(st.preparedLyric, player.currentPosition.coerceAtLeast(0L), player.isPlaying)
        }
    }

    fun unbindLyricsView(view: NativeLyricsView) {
        if (lyricsView === view) {
            view.playbackPositionReader = null
            view.onSeek = null
            view.onLyricLongPress = null
            lyricsView = null
        }
    }

    fun loadDemoTrack(autoPlay: Boolean = false) {
        val ctx = getApplication<Application>()
        val demoUri = "asset:///demo_song.wav"
        val demoTrack = TrackItem(
            id = "demo-track",
            uriString = demoUri,
            isDemo = true,
            metadata = AudioMetadata(
                fileName = "demo_song.wav",
                containerFormat = "WAV",
                title = ctx.getString(R.string.demo_title),
                artist = ctx.getString(R.string.demo_artist),
                album = ctx.getString(R.string.demo_album),
                durationMs = 28_000L,
            ),
        )
        _uiState.update { state ->
            val exists = state.localLibrary.any { it.uriString == demoTrack.uriString }
            val nextLib = if (exists) state.localLibrary else state.localLibrary + demoTrack
            state.copy(
                localLibrary = nextLib,
                queue = state.queue.addTracks(listOf(demoTrack), selectFirstAdded = true),
            )
        }
        playCurrentTrack(autoPlay = autoPlay)
    }

    fun importAudioUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val ctx = getApplication<Application>()
        importJob?.cancel()
        importJob = viewModelScope.launch {
            val wasOnlyDemo = _uiState.value.localLibrary.size == 1 && _uiState.value.localLibrary.first().isDemo
            val placeholders = uris.map { uri ->
                val rawName = uri.lastPathSegment.orEmpty().substringAfterLast('/')
                TrackItem(
                    id = UUID.randomUUID().toString(),
                    uriString = uri.toString(),
                    metadata = AudioMetadata(
                        fileName = rawName,
                        title = rawName.substringBeforeLast('.').ifBlank { "正在读取..." },
                    ),
                )
            }
            _uiState.update { state ->
                val existingUris = state.localLibrary.mapTo(HashSet()) { it.uriString }
                val uniqueNew = placeholders.filter { existingUris.add(it.uriString) }
                state.copy(
                    localLibrary = state.localLibrary + uniqueNew,
                    queue = state.queue.addTracks(placeholders, selectFirstAdded = wasOnlyDemo),
                )
            }

            val newTracks = withContext(Dispatchers.IO) {
                placeholders.map { item ->
                    runCatching {
                        val meta = AudioTagReader.readFromUri(ctx, Uri.parse(item.uriString))
                        item.id to meta
                    }.getOrNull()
                }.filterNotNull()
            }

            _uiState.update { state ->
                var q = state.queue
                var lib = state.localLibrary
                for ((id, meta) in newTracks) {
                    q = q.updateMetadata(id, meta)
                    lib = lib.map { if (it.id == id) it.copy(metadata = meta) else it }
                }
                state.copy(queue = q, localLibrary = lib)
            }

            if (wasOnlyDemo) {
                playCurrentTrack(autoPlay = true)
            } else {
                val activeId = _uiState.value.queue.currentTrack?.id
                if (activeId != null && newTracks.any { it.first == activeId }) {
                    updateActiveArtworkAndLyrics(_uiState.value.queue.currentTrack!!)
                }
            }
            showToast("已导入 ${newTracks.size} 首音频")
        }
    }

    fun selectLocalTrack(trackId: String, autoPlay: Boolean = true) {
        val lib = _uiState.value.localLibrary
        val idx = lib.indexOfFirst { it.id == trackId }
        if (idx < 0) return
        activeQueuePlaylistId = null
        _uiState.update { state ->
            state.copy(
                queue = PlaybackQueueState(items = lib, currentIndex = idx, repeatMode = state.queue.repeatMode),
                ncmFmModeActive = false,
                onlineSearchResults = emptyList(),
                onlineSearchError = null,
            )
        }
        playCurrentTrack(autoPlay = autoPlay)
    }

    fun removeLocalTrack(trackId: String) {
        _uiState.update { state ->
            state.copy(localLibrary = state.localLibrary.filterNot { it.id == trackId })
        }
        if (_uiState.value.queue.items.any { it.id == trackId }) {
            removeTrack(trackId)
        }
    }

    fun selectTrack(trackId: String, autoPlay: Boolean = true) {
        val nextQueue = _uiState.value.queue.selectTrack(trackId)
        val isLocal = nextQueue.currentTrack?.ncmSongId == null
        _uiState.update {
            it.copy(
                queue = nextQueue,
                ncmFmModeActive = if (isLocal) false else it.ncmFmModeActive,
                onlineSearchResults = emptyList(),
                onlineSearchError = null,
            )
        }
        playCurrentTrack(autoPlay = autoPlay)
    }

    fun removeTrack(trackId: String) {
        val prevTrackId = _uiState.value.queue.currentTrack?.id
        val nextQueue = _uiState.value.queue.removeTrack(trackId)
        _uiState.update { it.copy(queue = nextQueue) }
        if (nextQueue.currentTrack == null) {
            player.stop()
            player.clearMediaItems()
            loadedTrackId = null
            currentRawLyric = null
            lyricsView?.setSong(null)
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    positionMs = 0L,
                    durationMs = 0L,
                    preparedLyric = null,
                    protectedPhrases = emptySet(),
                    lyricVersion = it.lyricVersion + 1,
                    lyricSourceLabel = "队列为空",
                    artworkBitmap = null,
                    artworkSeedColor = null,
                )
            }
        } else if (prevTrackId == trackId) {
            playCurrentTrack(autoPlay = _uiState.value.isPlaying)
        }
    }

    fun togglePlayPause() {
        val current = _uiState.value.queue.currentTrack ?: return
        if (loadedTrackId != current.id ||
            (current.ncmSongId != null && (
                player.mediaItemCount == 0 ||
                    player.playbackState == Player.STATE_IDLE ||
                    player.currentMediaItem?.mediaId != current.id
                ))
        ) {
            playCurrentTrack(autoPlay = true)
            return
        }
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0L)
            player.play()
            lyricsView?.syncPlayback(0L, true, discontinuity = true)
        } else if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
    }

    fun skipNext() {
        val advanced = _uiState.value.queue.advanceToNext(autoAdvance = false)
        if (advanced.currentIndex >= 0) {
            _uiState.update { it.copy(queue = advanced) }
            playCurrentTrack(autoPlay = true, switchDirection = TrackSwitchDirection.NEXT)
        }
    }

    fun skipPrevious() {
        if (player.currentPosition > 3_000L) {
            seekTo(0L)
            return
        }
        val retreated = _uiState.value.queue.retreatToPrevious()
        if (retreated.currentIndex >= 0) {
            _uiState.update { it.copy(queue = retreated) }
            playCurrentTrack(autoPlay = true, switchDirection = TrackSwitchDirection.PREVIOUS)
        }
    }

    fun cycleRepeatMode() {
        _uiState.update { it.copy(queue = it.queue.cycleRepeatMode()) }
        syncHostSnapshot()
        showToast("播放模式：${_uiState.value.queue.repeatMode.label}")
    }

    fun setPlaybackSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        _uiState.update { it.copy(playbackSpeed = speed) }
        syncHostSnapshot()
    }

    fun previewSeek(targetMs: Long) {
        isDraggingSeek = true
        _uiState.update { it.copy(positionMs = targetMs.coerceAtLeast(0L)) }
        lyricsView?.previewSeek(targetMs.coerceAtLeast(0L))
    }

    fun seekTo(targetMs: Long) {
        isDraggingSeek = false
        val safeTarget = targetMs.coerceAtLeast(0L)
        val dur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: Long.MAX_VALUE
        val clamped = safeTarget.coerceAtMost(dur)
        pendingSeekTargetMs = clamped
        player.seekTo(clamped)
        _uiState.update { it.copy(positionMs = clamped) }
        lyricsView?.confirmSeek(clamped, player.isPlaying, requestedPositionMs = clamped)
    }

    fun loadExternalLyrics(uri: Uri) {
        val ctx = getApplication<Application>()
        lyricJob?.cancel()
        lyricJob = viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openInputStream(uri)?.use { stream ->
                        val bytes = stream.readBytes()
                        if (bytes.size > 4 * 1024 * 1024) {
                            throw IllegalArgumentException("歌词文件超过 4 MB")
                        }
                        // Folia port: handles UTF-8/UTF-16 BOM, GB18030, and Kugou krc1 decryption
                        LyricFileDecoder.decodeLyricBytes(bytes)
                    } ?: throw IllegalStateException("无法打开歌词文件")
                }
            }
            res.onSuccess { text ->
                applyRawLyric(
                    RawLyricSourceData(
                        sourcePrefix = "外部歌词",
                        primaryText = text,
                        fallbackDurationMs = _uiState.value.durationMs,
                    ),
                )
                showToast("已加载外部歌词")
            }.onFailure { e ->
                CrashLogStore.recordError("Lyrics", "loadExternalLyrics failed: $uri", e)
                showToast("歌词加载失败：${e.message}")
            }
        }
    }

    fun applyEmbeddedLyricsFromCurrent() {
        val meta = _uiState.value.queue.currentTrack?.metadata ?: return
        when {
            !meta.embeddedLyrics.isNullOrBlank() -> {
                applyRawLyric(
                    RawLyricSourceData(
                        sourcePrefix = meta.embeddedLyricsSource ?: "内嵌歌词",
                        primaryText = meta.embeddedLyrics,
                        fallbackDurationMs = meta.durationMs,
                    ),
                )
                showToast("已应用内嵌歌词")
            }
            meta.embeddedSyncedLines.isNotEmpty() -> {
                applyRawLyric(
                    RawLyricSourceData(
                        sourcePrefix = meta.embeddedLyricsSource ?: "ID3v2 SYLT",
                        primaryText = "",
                        syltEntries = meta.embeddedSyncedLines,
                        fallbackDurationMs = meta.durationMs,
                    ),
                )
                showToast("已应用内嵌同步歌词")
            }
        }
    }

    fun searchOnlineLyrics(source: OnlineLyricSource, query: String) {
        val meta = _uiState.value.queue.currentTrack?.metadata
        val target = LyricMatchTarget(
            title = meta?.title.orEmpty(),
            artist = meta?.artist.orEmpty(),
            album = meta?.album.orEmpty(),
            durationMs = _uiState.value.durationMs.takeIf { it > 0L } ?: meta?.durationMs ?: 0L,
        )
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(isSearchingOnlineLyrics = true, onlineSearchError = null)
            }
            val res = runCatchingCancellable { lyricRepo.searchCandidates(source, query, target) }
            res.onSuccess { list ->
                _uiState.update {
                    it.copy(
                        isSearchingOnlineLyrics = false,
                        onlineSearchResults = list,
                        onlineSearchError = null,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSearchingOnlineLyrics = false,
                        onlineSearchResults = emptyList(),
                        onlineSearchError = "搜索失败：${err.message ?: "请检查网络"}",
                    )
                }
            }
        }
    }

    fun applyOnlineCandidate(candidate: OnlineLyricCandidate) {
        val trackMeta = _uiState.value.queue.currentTrack?.metadata
        lyricJob?.cancel()
        lyricJob = viewModelScope.launch {
            val fetched = lyricRepo.fetchCandidateLyrics(candidate)
            if (fetched == null) {
                showToast("未能获取到该候选项歌词")
                return@launch
            }
            if (trackMeta != null) {
                withContext(Dispatchers.IO) { lyricRepo.saveCache(trackMeta, fetched) }
                _uiState.update { it.copy(onlineLyricCacheCount = lyricRepo.cacheCount()) }
            }
            applyCachedOnlineLyric(fetched, trackMeta?.durationMs ?: _uiState.value.durationMs)
            showToast("已应用：${fetched.sourceLabel}")
        }
    }

    fun clearOnlineLyricCache() {
        viewModelScope.launch {
            val count = withContext(Dispatchers.IO) { lyricRepo.clearCache() }
            _uiState.update { it.copy(onlineLyricCacheCount = lyricRepo.cacheCount()) }
            showToast("已清理 $count 条歌词缓存")
        }
    }

    fun setColorSchemeMode(index: Int) {
        _uiState.update { it.copy(colorSchemeModeIndex = index) }
    }

    fun setUseArtworkColor(enabled: Boolean) {
        _uiState.update { it.copy(useArtworkColor = enabled) }
    }

    fun setAccentPreset(index: Int) {
        _uiState.update { it.copy(accentPresetIndex = index.coerceIn(0, 4)) }
    }

    fun setMicaTintEnabled(enabled: Boolean) {
        _uiState.update { it.copy(micaTintEnabled = enabled) }
    }

    fun setAcrylicEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("acrylic_enabled", enabled).apply()
        _uiState.update { it.copy(acrylicEnabled = enabled) }
    }

    fun setCoverSwipeBlurEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("cover_swipe_blur_enabled", enabled).apply()
        _uiState.update { it.copy(coverSwipeBlurEnabled = enabled) }
    }

    fun setMiuixFlowBackgroundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("miuix_flow_bg_enabled", enabled).apply()
        val nextMode = if (enabled) PlayerBackgroundMode.HYPER_FLUID else PlayerBackgroundMode.COVER_BLUR
        updatePlayerBackgroundConfig(_uiState.value.playerBackgroundConfig.copy(mode = nextMode))
        _uiState.update { it.copy(miuixFlowBackgroundEnabled = enabled) }
    }

    fun setMiuixFlowFollowCover(enabled: Boolean) {
        prefs.edit().putBoolean("miuix_flow_follow_cover", enabled).apply()
        updatePlayerBackgroundConfig(_uiState.value.playerBackgroundConfig.copy(fluidFollowCover = enabled))
        _uiState.update { it.copy(miuixFlowFollowCover = enabled) }
    }

    fun updatePlayerBackgroundConfig(config: PlayerBackgroundConfig) {
        prefs.edit()
            .putString("player_bg_mode", config.mode.id)
            .putBoolean("miuix_flow_bg_enabled", config.mode == PlayerBackgroundMode.HYPER_FLUID)
            .putBoolean("miuix_flow_follow_cover", config.fluidFollowCover)
            .putBoolean("bg_fluid_dynamic", config.fluidDynamic)
            .putBoolean("bg_fluid_follow_cover", config.fluidFollowCover)
            .putFloat("bg_fluid_speed", config.fluidSpeed)
            .putFloat("bg_fluid_saturation", config.fluidSaturation)
            .putFloat("bg_fluid_darken", config.fluidDarken)
            .putFloat("bg_blur_radius_dp", config.blurRadiusDp)
            .putFloat("bg_blur_darken", config.blurDarken)
            .putFloat("bg_blur_saturation", config.blurSaturation)
            .putBoolean("bg_blur_breathing", config.blurBreathing)
            .putFloat("bg_apple_speed", config.appleFlowSpeed)
            .putInt("bg_apple_subdivision", config.appleMeshSubdivision)
            .putFloat("bg_apple_render_scale", config.appleRenderScale)
            .putFloat("bg_apple_beat", config.appleLowFreqBeat)
            .putFloat("bg_apple_saturation", config.appleSaturation)
            .putFloat("bg_apple_darken", config.appleDarken)
            .apply()
        _uiState.update {
            it.copy(
                playerBackgroundConfig = config,
                miuixFlowBackgroundEnabled = config.mode == PlayerBackgroundMode.HYPER_FLUID,
                miuixFlowFollowCover = config.fluidFollowCover,
            )
        }
    }

    fun resetPlayerBackgroundConfig(mode: PlayerBackgroundMode) {
        val cur = _uiState.value.playerBackgroundConfig
        val def = PlayerBackgroundConfig()
        val next = when (mode) {
            PlayerBackgroundMode.HYPER_FLUID -> cur.copy(
                fluidDynamic = def.fluidDynamic,
                fluidFollowCover = def.fluidFollowCover,
                fluidSpeed = def.fluidSpeed,
                fluidSaturation = def.fluidSaturation,
                fluidDarken = def.fluidDarken,
            )
            PlayerBackgroundMode.COVER_BLUR -> cur.copy(
                blurRadiusDp = def.blurRadiusDp,
                blurDarken = def.blurDarken,
                blurSaturation = def.blurSaturation,
                blurBreathing = def.blurBreathing,
            )
            PlayerBackgroundMode.APPLE_MESH -> cur.copy(
                appleFlowSpeed = def.appleFlowSpeed,
                appleMeshSubdivision = def.appleMeshSubdivision,
                appleRenderScale = def.appleRenderScale,
                appleLowFreqBeat = def.appleLowFreqBeat,
                appleSaturation = def.appleSaturation,
                appleDarken = def.appleDarken,
            )
        }
        updatePlayerBackgroundConfig(next)
        showToast("已重置「${mode.label}」背景参数")
    }

    fun setHeroTitleBarEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("hero_title_bar_enabled", enabled).apply()
        _uiState.update { it.copy(heroTitleBarEnabled = enabled) }
    }

    fun setHeroBannerMode(mode: HeroBannerMode) {
        prefs.edit().putString("hero_banner_mode", mode.name).apply()
        _uiState.update { it.copy(heroBannerMode = mode) }
    }

    fun setHeroDefaultCollapsed(collapsed: Boolean) {
        prefs.edit().putBoolean("hero_default_collapsed", collapsed).apply()
        _uiState.update { it.copy(heroDefaultCollapsed = collapsed) }
    }

    fun setHeroBannerCustomImage(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val outFile = java.io.File(app.filesDir, "hero_banner_custom.jpg")
            val decoded = runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                app.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / sample > 1280 || bounds.outHeight / sample > 720) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                app.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            }.getOrNull()

            if (decoded != null) {
                runCatching {
                    outFile.outputStream().use { fos ->
                        decoded.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                    }
                }
                prefs.edit()
                    .putString("hero_custom_image_path", outFile.absolutePath)
                    .putString("hero_banner_mode", HeroBannerMode.CUSTOM_IMAGE.name)
                    .apply()
                _uiState.update {
                    it.copy(
                        heroCustomImagePath = outFile.absolutePath,
                        heroCustomBitmap = decoded,
                        heroBannerMode = HeroBannerMode.CUSTOM_IMAGE,
                        toastMessage = "已更新全局标题栏头图",
                    )
                }
            } else {
                _uiState.update { it.copy(toastMessage = "无法读取所选图片") }
            }
        }
    }

    fun clearHeroBannerCustomImage() {
        val path = _uiState.value.heroCustomImagePath
        if (!path.isNullOrBlank()) {
            runCatching { java.io.File(path).delete() }
        }
        val nextMode = if (_uiState.value.heroBannerMode == HeroBannerMode.CUSTOM_IMAGE) {
            HeroBannerMode.DEFAULT_RIBBON
        } else _uiState.value.heroBannerMode
        prefs.edit()
            .remove("hero_custom_image_path")
            .putString("hero_banner_mode", nextMode.name)
            .apply()
        _uiState.update {
            it.copy(
                heroCustomImagePath = null,
                heroCustomBitmap = null,
                heroBannerMode = nextMode,
                toastMessage = "已清除自定义头图",
            )
        }
    }

    fun setHidePlayerTabBar(hidden: Boolean) {
        prefs.edit().putBoolean("hide_player_tab_bar", hidden).apply()
        _uiState.update { it.copy(hidePlayerTabBar = hidden) }
    }

    fun setPlayerControlsStyle(style: PlayerControlsStyle) {
        prefs.edit().putString("player_controls_style", style.id).apply()
        _uiState.update { it.copy(playerControlsStyle = style) }
    }

    fun setPlayerLayoutStyle(style: PlayerLayoutStyle) {
        prefs.edit().putString("player_layout_style", style.id).apply()
        _uiState.update { it.copy(playerLayoutStyle = style) }
    }

    fun setLyricsIntegratedEnabled(enabled: Boolean) {
        val next = if (enabled) PlayerLayoutStyle.LYRICS_INTEGRATED else PlayerLayoutStyle.CLASSIC_FLUENT
        setPlayerLayoutStyle(next)
    }

    fun setRememberPlaybackProgress(enabled: Boolean) {
        prefs.edit().putBoolean("remember_playback_progress", enabled).apply()
        _uiState.update { it.copy(rememberPlaybackProgress = enabled) }
        if (!enabled) {
            playbackStateStore.clear()
        } else {
            persistPlaybackProgressNow()
        }
    }

    fun persistPlaybackProgressNow() {
        val st = _uiState.value
        if (!st.rememberPlaybackProgress || st.incognitoMode) return
        if (st.queue.items.isEmpty() || st.queue.currentTrack == null) return
        val pos = player.currentPosition.takeIf { it > 0L } ?: st.positionMs
        val dur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: st.durationMs
        playbackStateStore.save(
            queue = st.queue,
            positionMs = pos,
            durationMs = dur,
            playbackSpeed = st.playbackSpeed,
        )
        lastProgressPersistMs = System.currentTimeMillis()
    }

    fun updateViperConfig(transform: (ViperDspConfig) -> ViperDspConfig) {
        val next = transform(_uiState.value.viperConfig).normalized()
        PlaybackSessionHost.updateViperConfig(next)
        viperDspStore.save(next)
        _uiState.update { it.copy(viperConfig = next) }
    }

    fun applyViperPreset(preset: ViperDspPreset) {
        val next = preset.config.copy(masterEnabled = true, presetName = preset.name).normalized()
        PlaybackSessionHost.updateViperConfig(next)
        viperDspStore.save(next)
        _uiState.update { it.copy(viperConfig = next) }
        showToast("已应用 ViPER4Android 预设：${preset.name}")
    }

    fun resetViperConfig() {
        val next = ViperDspConfig(masterEnabled = _uiState.value.viperConfig.masterEnabled, presetName = "平坦")
        PlaybackSessionHost.updateViperConfig(next)
        viperDspStore.save(next)
        _uiState.update { it.copy(viperConfig = next) }
        showToast("已重置 ViPER4Android 参数为平坦")
    }

    fun setLyricFontSizeOffsetSp(offsetSp: Float) {
        val v = offsetSp.coerceIn(-6f, 12f)
        prefs.edit().putFloat("lyric_font_size_offset_sp", v).apply()
        _uiState.update { it.copy(lyricFontSizeOffsetSp = v) }
    }

    fun setLyricLineSpacingOffsetDp(offsetDp: Float) {
        val v = offsetDp.coerceIn(-8f, 16f)
        prefs.edit().putFloat("lyric_line_spacing_offset_dp", v).apply()
        _uiState.update { it.copy(lyricLineSpacingOffsetDp = v) }
    }

    fun setLyricFocusCenterRatio(ratio: Float) {
        val v = ratio.coerceIn(0.25f, 0.60f)
        prefs.edit().putFloat("lyric_focus_center_ratio", v).apply()
        _uiState.update { it.copy(lyricFocusCenterRatio = v) }
    }

    fun setLyricFontWeight(weight: Int) {
        val v = weight.coerceIn(-200, 300)
        prefs.edit().putInt("lyric_font_weight", v).apply()
        _uiState.update { it.copy(lyricFontWeight = v) }
    }

    fun setLyricBlurOffsetPx(offsetPx: Int) {
        val v = offsetPx.coerceIn(-3, 6)
        prefs.edit().putInt("lyric_blur_offset_px", v).apply()
        _uiState.update { it.copy(lyricBlurOffsetPx = v) }
    }

    fun setLyricOffsetMs(offsetMs: Long) {
        val v = offsetMs.coerceIn(-3_000L, 3_000L)
        prefs.edit().putLong("lyric_offset_ms", v).apply()
        _uiState.update { it.copy(lyricOffsetMs = v) }
    }

    fun setLyricPronunciationAsPrimary(enabled: Boolean) {
        prefs.edit().putBoolean("lyric_pronunciation_as_primary", enabled).apply()
        _uiState.update { it.copy(lyricPronunciationAsPrimary = enabled) }
    }

    fun setLyricBlendMode(mode: LyricBlendMode) {
        prefs.edit().putString("lyric_blend_mode", mode.id).apply()
        _uiState.update { it.copy(lyricBlendMode = mode) }
    }

    fun resetLyricAppearance() {
        prefs.edit()
            .remove("lyric_font_size_offset_sp")
            .remove("lyric_line_spacing_offset_dp")
            .remove("lyric_focus_center_ratio")
            .remove("lyric_font_weight")
            .remove("lyric_blur_offset_px")
            .remove("lyric_offset_ms")
            .remove("lyric_pronunciation_as_primary")
            .remove("lyric_blend_mode")
            .apply()
        _uiState.update {
            it.copy(
                lyricFontSizeOffsetSp = 0f,
                lyricLineSpacingOffsetDp = 0f,
                lyricFocusCenterRatio = 0.44f,
                lyricFontWeight = 0,
                lyricBlurOffsetPx = 0,
                lyricOffsetMs = 0L,
                lyricPronunciationAsPrimary = false,
                lyricBlendMode = LyricBlendMode.MEILOX_PLUS,
            )
        }
        showToast("已恢复默认歌词排版参数")
    }

    fun copyLyricLine(context: Context, primaryText: String, translationText: String) {
        val text = if (translationText.isNotBlank()) "$primaryText\n$translationText" else primaryText
        if (text.isBlank()) return
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Lyric", text))
        showToast("已复制歌词：$primaryText")
    }

    fun startHeartbeatMode(): Boolean {
        val st = _uiState.value
        val pool = buildList {
            if (st.ncmDailySongs.isNotEmpty()) addAll(st.ncmDailySongs)
            if (st.localFavorites.isNotEmpty()) addAll(st.localFavorites)
            if (st.ncmRecommendedSongs.isNotEmpty()) addAll(st.ncmRecommendedSongs)
        }.distinctBy { it.id }.shuffled()
        if (pool.isEmpty()) {
            showToast("暂无心动曲目，请先刷新推荐或收藏歌曲")
            return false
        }
        playNcmSongList(pool, startIndex = 0)
        showToast("已开启心动模式 · ${pool.size} 首随机混播")
        return true
    }

    fun setMotionCurvePreset(preset: MotionCurvePreset) {
        prefs.edit().putString("motion_curve_preset", preset.id).apply()
        _uiState.update { it.copy(motionCurvePreset = preset) }
    }

    fun setSongListDoubleColumn(enabled: Boolean) {
        prefs.edit().putBoolean("song_list_double_col", enabled).apply()
        _uiState.update { it.copy(songListDoubleColumn = enabled) }
    }

    fun setPlaylistDoubleColumn(enabled: Boolean) {
        prefs.edit().putBoolean("playlist_double_col", enabled).apply()
        _uiState.update { it.copy(playlistDoubleColumn = enabled) }
    }

    fun setCardRevealOrigin(origin: CardRevealOrigin) {
        prefs.edit().putString("card_reveal_origin", origin.id).apply()
        _uiState.update { it.copy(cardRevealOrigin = origin) }
    }

    fun moveLyricSourcePriority(source: OnlineLyricSource, delta: Int) {
        val list = normalizeLyricSourcePriority(_uiState.value.lyricSourcePriority).toMutableList()
        val idx = list.indexOf(source)
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return
        list.removeAt(idx)
        list.add(target, source)
        lyricRepo.priorityOrder = list
        prefs.edit().putString("lyric_source_priority", serializeLyricSourcePriority(list)).apply()
        _uiState.update { it.copy(lyricSourcePriority = list) }
        refetchCurrentTrackLyricsForPriority()
    }

    fun resetLyricSourcePriority() {
        val defaults = DefaultLyricSourcePriority
        lyricRepo.priorityOrder = defaults
        prefs.edit().putString("lyric_source_priority", serializeLyricSourcePriority(defaults)).apply()
        _uiState.update { it.copy(lyricSourcePriority = defaults) }
        showToast("已恢复默认歌词源优先级")
        refetchCurrentTrackLyricsForPriority()
    }

    private fun refetchCurrentTrackLyricsForPriority() {
        val cur = _uiState.value.queue.currentTrack ?: return
        if (currentRawLyric?.sourcePrefix == "外部歌词") return
        lyricJob?.cancel()
        if (cur.ncmSongId != null) {
            updateActiveNcmArtworkAndLyrics(cur)
        } else {
            refreshTrackMetadataAndLyrics(cur)
        }
    }

    fun setIncognitoMode(enabled: Boolean) {
        PlaybackSessionHost.urlPrefetchCache.clear()
        ncmClient.incognitoMode = enabled
        lyricRepo.incognitoMode = enabled
        if (enabled) {
            _uiState.update { it.copy(incognitoMode = true, incognitoLikedSongIds = emptySet()) }
            showToast("已开启无痕模式：匿名通道、不写缓存、防后台预览")
        } else {
            artworkCache.evictAll()
            _uiState.update {
                it.copy(
                    incognitoMode = false,
                    incognitoLikedSongIds = emptySet(),
                    ncmSearchResults = emptyList(),
                    onlineSearchResults = emptyList(),
                    onlineSearchError = null,
                )
            }
            val currentAccount = _uiState.value.ncmAccount
            if (currentAccount != null) {
                viewModelScope.launch {
                    val liked = runCatchingCancellable { ncmClient.getLikeList(currentAccount.uid) }
                        .getOrDefault(_uiState.value.accountLikedSongIds)
                    _uiState.update { it.copy(accountLikedSongIds = liked) }
                }
            }
            showToast("已退出无痕模式并清理本次临时痕迹")
        }
    }

    fun toggleTopRightAction(action: PlayerActionButton) {
        if (action == PlayerActionButton.MORE) {
            showToast("「更多」按钮为必选项，不可移除")
            return
        }
        val currentCustom = _uiState.value.topRightActions.filter { it != PlayerActionButton.MORE }
        val next = if (action in currentCustom) {
            PlayerCustomActions.normalizeTopRightActions(currentCustom - action)
        } else {
            if (currentCustom.size >= PlayerCustomActions.MAX_TOP_RIGHT_CUSTOM) {
                showToast("右上角最多添加 ${PlayerCustomActions.MAX_TOP_RIGHT_CUSTOM} 个快捷按钮")
                return
            }
            PlayerCustomActions.normalizeTopRightActions(currentCustom + action)
        }
        prefs.edit().putString("top_right_actions", PlayerCustomActions.serializeActions(next)).apply()
        _uiState.update { it.copy(topRightActions = next) }
    }

    fun moveTopRightAction(action: PlayerActionButton, delta: Int) {
        if (action == PlayerActionButton.MORE) return
        val list = _uiState.value.topRightActions.filter { it != PlayerActionButton.MORE }.toMutableList()
        val idx = list.indexOf(action)
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return
        list.removeAt(idx)
        list.add(target, action)
        val next = PlayerCustomActions.normalizeTopRightActions(list)
        prefs.edit().putString("top_right_actions", PlayerCustomActions.serializeActions(next)).apply()
        _uiState.update { it.copy(topRightActions = next) }
    }

    fun toggleBottomAction(action: PlayerActionButton) {
        if (action == PlayerActionButton.MORE) return
        val current = _uiState.value.bottomActions.filter { it != PlayerActionButton.MORE }
        val next = if (action in current) {
            if (current.size <= PlayerCustomActions.MIN_BOTTOM_ACTIONS) {
                showToast("底部至少保留 ${PlayerCustomActions.MIN_BOTTOM_ACTIONS} 个按钮")
                return
            }
            PlayerCustomActions.normalizeBottomActions(current - action)
        } else {
            if (current.size >= PlayerCustomActions.MAX_BOTTOM_ACTIONS) {
                showToast("底部最多添加 ${PlayerCustomActions.MAX_BOTTOM_ACTIONS} 个按钮")
                return
            }
            PlayerCustomActions.normalizeBottomActions(current + action)
        }
        prefs.edit().putString("bottom_actions", PlayerCustomActions.serializeActions(next)).apply()
        _uiState.update { it.copy(bottomActions = next) }
    }

    fun moveBottomAction(action: PlayerActionButton, delta: Int) {
        val list = _uiState.value.bottomActions.filter { it != PlayerActionButton.MORE }.toMutableList()
        val idx = list.indexOf(action)
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return
        list.removeAt(idx)
        list.add(target, action)
        val next = PlayerCustomActions.normalizeBottomActions(list)
        prefs.edit().putString("bottom_actions", PlayerCustomActions.serializeActions(next)).apply()
        _uiState.update { it.copy(bottomActions = next) }
    }

    fun resetCustomActions() {
        val top = PlayerCustomActions.DefaultTopRightActions
        val titleRight = PlayerCustomActions.DefaultTitleRightActions
        val bottom = PlayerCustomActions.DefaultBottomActions
        prefs.edit()
            .putString("top_right_actions", PlayerCustomActions.serializeActions(top))
            .putString("title_right_actions", PlayerCustomActions.serializeActions(titleRight))
            .putString("bottom_actions", PlayerCustomActions.serializeActions(bottom))
            .apply()
        _uiState.update { it.copy(topRightActions = top, titleRightActions = titleRight, bottomActions = bottom) }
        showToast("已恢复默认按钮布局")
    }

    fun toggleTitleRightAction(action: PlayerActionButton) {
        val current = _uiState.value.titleRightActions
        val next = if (action in current) {
            current.filterNot { it == action }
        } else {
            if (current.size >= PlayerCustomActions.MAX_TITLE_RIGHT_ACTIONS) {
                showToast("曲名右侧最多显示 ${PlayerCustomActions.MAX_TITLE_RIGHT_ACTIONS} 个按钮")
                return
            }
            current + action
        }
        val normalized = PlayerCustomActions.normalizeTitleRightActions(next)
        prefs.edit().putString("title_right_actions", PlayerCustomActions.serializeActions(normalized)).apply()
        _uiState.update { it.copy(titleRightActions = normalized) }
    }

    fun moveTitleRightAction(action: PlayerActionButton, delta: Int) {
        val list = _uiState.value.titleRightActions.toMutableList()
        val idx = list.indexOf(action)
        val target = idx + delta
        if (idx < 0 || target !in list.indices) return
        list.removeAt(idx)
        list.add(target, action)
        val normalized = PlayerCustomActions.normalizeTitleRightActions(list)
        prefs.edit().putString("title_right_actions", PlayerCustomActions.serializeActions(normalized)).apply()
        _uiState.update { it.copy(titleRightActions = normalized) }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        _uiState.update { it.copy(queue = it.queue.moveTrack(fromIndex, toIndex)) }
        preloadAdjacentArtworks()
        syncHostSnapshot()
    }

    fun moveQueueItemUp(trackId: String) {
        val q = _uiState.value.queue
        val idx = q.items.indexOfFirst { it.id == trackId }
        if (idx > 0) moveQueueItem(idx, idx - 1)
    }

    fun moveQueueItemDown(trackId: String) {
        val q = _uiState.value.queue
        val idx = q.items.indexOfFirst { it.id == trackId }
        if (idx >= 0 && idx < q.items.lastIndex) moveQueueItem(idx, idx + 1)
    }

    fun moveQueueItemToNext(trackId: String) {
        _uiState.update { it.copy(queue = it.queue.moveTrackToNext(trackId)) }
        preloadAdjacentArtworks()
        syncHostSnapshot()
        showToast("已移至下一首播放")
    }

    fun playNcmSongNext(song: NcmSong) {
        val item = song.toTrackItem()
        val wasEmpty = _uiState.value.queue.items.isEmpty()
        _uiState.update { it.copy(queue = it.queue.insertNext(item)) }
        if (wasEmpty) playCurrentTrack(autoPlay = true)
        else preloadAdjacentArtworks()
        syncHostSnapshot()
        showToast("已加入下一首：${song.name}")
    }

    fun playLocalTrackNext(track: TrackItem) {
        val wasEmpty = _uiState.value.queue.items.isEmpty()
        _uiState.update { it.copy(queue = it.queue.insertNext(track)) }
        if (wasEmpty) playCurrentTrack(autoPlay = true)
        else preloadAdjacentArtworks()
        syncHostSnapshot()
        showToast("已加入下一首：${track.displayTitle}")
    }

    fun shuffleQueueUpcoming() {
        _uiState.update { it.copy(queue = it.queue.shuffleUpcoming()) }
        preloadAdjacentArtworks()
        syncHostSnapshot()
        showToast("已打乱后续播放队列")
    }

    fun clearQueueExceptCurrent() {
        _uiState.update { it.copy(queue = it.queue.clearExceptCurrent()) }
        preloadAdjacentArtworks()
        syncHostSnapshot()
        showToast("已清空其他曲目")
    }

    fun clearQueue() {
        activeQueuePlaylistId = null
        player.stop()
        player.clearMediaItems()
        loadedTrackId = null
        currentRawLyric = null
        lyricJob?.cancel()
        metadataJob?.cancel()
        lyricsView?.setSong(null)
        _uiState.update {
            it.copy(
                queue = PlaybackQueueState(),
                ncmFmModeActive = false,
                isPlaying = false,
                positionMs = 0L,
                durationMs = 0L,
                preparedLyric = null,
                protectedPhrases = emptySet(),
                lyricVersion = it.lyricVersion + 1,
                lyricSourceLabel = "暂无歌词",
                artworkBitmap = null,
                artworkSeedColor = null,
            )
        }
        showToast("已清空播放队列")
    }

    fun setSquircleEnabled(enabled: Boolean) {
        _uiState.update { it.copy(squircleEnabled = enabled) }
    }

    fun setShowTranslation(enabled: Boolean) {
        _uiState.update { it.copy(showTranslation = enabled) }
        lyricsView?.showAnnotations(enabled, _uiState.value.showPronunciation)
    }

    fun setShowPronunciation(enabled: Boolean) {
        _uiState.update { it.copy(showPronunciation = enabled) }
        lyricsView?.showAnnotations(_uiState.value.showTranslation, enabled)
    }

    fun setDistanceBlur(enabled: Boolean) {
        _uiState.update { it.copy(distanceBlur = enabled) }
        lyricsView?.setDistanceBlur(enabled, 0)
    }

    fun setLightweightMode(enabled: Boolean) {
        _uiState.update { it.copy(lightweightMode = enabled) }
        lyricsView?.setLightweightMode(enabled)
    }

    fun setAutoFetchOnlineLyrics(enabled: Boolean) {
        _uiState.update { it.copy(autoFetchOnlineLyrics = enabled) }
    }

    fun setEnablePseudoWord(enabled: Boolean) {
        _uiState.update { it.copy(enablePseudoWord = enabled) }
        currentRawLyric?.let { applyRawLyric(it) }
    }

    fun setPseudoWordGranularity(granularity: PseudoWordGranularity) {
        _uiState.update { it.copy(pseudoWordGranularity = granularity) }
        currentRawLyric?.let { applyRawLyric(it) }
    }

    fun setEnableCjkSemanticLayout(enabled: Boolean) {
        _uiState.update { it.copy(enableCjkSemanticLayout = enabled) }
        currentRawLyric?.let { applyRawLyric(it) }
    }

    fun copyAllTags(context: Context) {
        val meta = _uiState.value.queue.currentTrack?.metadata ?: return
        val report = buildString {
            appendLine("=== ${meta.title.ifBlank { meta.fileName }} ===")
            appendLine("艺术家: ${meta.artist.ifBlank { "-" }}")
            appendLine("专辑: ${meta.album.ifBlank { "-" }}")
            appendLine("容器格式: ${meta.containerFormat}")
            appendLine("编码: ${meta.codec.ifBlank { meta.mimeType.ifBlank { "-" } }}")
            appendLine("时长: ${if (meta.durationMs > 0) formatTime(meta.durationMs) else "-"}")
            appendLine("采样率: ${if (meta.sampleRateHz > 0) "${meta.sampleRateHz} Hz" else "-"}")
            appendLine("位深: ${if (meta.bitDepth > 0) "${meta.bitDepth} bit" else "-"}")
            appendLine("码率: ${if (meta.bitrateBps > 0) "${meta.bitrateBps / 1000} kbps" else "-"}")
            if (meta.rawTags.isNotEmpty()) {
                appendLine()
                appendLine("=== Raw Tags ===")
                for ((k, values) in meta.rawTags) appendLine("$k: ${values.joinToString(" / ")}")
            }
        }
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Audio Tags", report))
        showToast("已复制全部标签")
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    private enum class TrackSwitchDirection { NONE, NEXT, PREVIOUS }

    private fun lookupCachedArtworkSync(track: TrackItem): Bitmap? {
        val url = track.artworkUrl?.takeIf { it.isNotBlank() } ?: return null
        return artworkCache.get(url) ?: ArtworkImageLoader.getCached(url, lowRes = false)
    }

    private fun playIndex(
        index: Int,
        autoPlay: Boolean,
        fromAutoAdvance: Boolean = false,
        switchDirection: TrackSwitchDirection = TrackSwitchDirection.NONE,
    ) {
        _uiState.update { it.copy(queue = it.queue.copy(currentIndex = index)) }
        playCurrentTrack(
            autoPlay = autoPlay,
            fromAutoAdvance = fromAutoAdvance,
            switchDirection = switchDirection,
        )
    }

    private fun playCurrentTrack(
        autoPlay: Boolean,
        fromAutoAdvance: Boolean = false,
        switchDirection: TrackSwitchDirection = TrackSwitchDirection.NONE,
    ) {
        val track = _uiState.value.queue.currentTrack ?: return
        val switchingTrack = loadedTrackId != track.id
        loadedTrackId = track.id
        pendingSeekTargetMs = null
        currentRawLyric = null
        currentTrackUsedPrefetchedUrl = false
        currentTrackUrlRetryCount = 0
        ncmStreamJob?.cancel()
        metadataJob?.cancel()
        lyricJob?.cancel()
        if (switchingTrack) {
            lyricsView?.setSong(null)
            _uiState.update { old ->
                val promotedCurrent = when (switchDirection) {
                    TrackSwitchDirection.NEXT -> old.nextArtworkBitmap ?: lookupCachedArtworkSync(track)
                    TrackSwitchDirection.PREVIOUS -> old.prevArtworkBitmap ?: lookupCachedArtworkSync(track)
                    TrackSwitchDirection.NONE -> lookupCachedArtworkSync(track)
                }
                val promotedPrev = when (switchDirection) {
                    TrackSwitchDirection.NEXT -> old.artworkBitmap
                    TrackSwitchDirection.PREVIOUS -> null
                    TrackSwitchDirection.NONE -> old.prevArtworkBitmap
                }
                val promotedNext = when (switchDirection) {
                    TrackSwitchDirection.NEXT -> null
                    TrackSwitchDirection.PREVIOUS -> old.artworkBitmap
                    TrackSwitchDirection.NONE -> old.nextArtworkBitmap
                }
                val promotedSeed = promotedCurrent?.let { runCatching { extractSeedColor(it) }.getOrNull() }
                    ?: if (track.ncmSongId == null) null else old.artworkSeedColor
                old.copy(
                    artworkBitmap = promotedCurrent,
                    prevArtworkBitmap = promotedPrev,
                    nextArtworkBitmap = promotedNext,
                    artworkSeedColor = promotedSeed,
                    preparedLyric = null,
                    protectedPhrases = emptySet(),
                    lyricVersion = old.lyricVersion + 1,
                    lyricSourceLabel = "正在加载歌词...",
                )
            }
        }
        syncHostSnapshot()
        preloadAdjacentArtworks()

        if (!_uiState.value.incognitoMode) {
            listeningStatsStore.recordTrackPlayStart(track)
            _uiState.update { it.copy(listeningStats = listeningStatsStore.loadSnapshot()) }
        }

        if (track.ncmSongId != null) {
            val localOfflineFile = downloadStore.findLocalFile(track.ncmSongId)
            if (localOfflineFile != null) {
                val itemMetaBuilder = MediaMetadata.Builder()
                    .setTitle(track.displayTitle)
                    .setArtist(track.displayArtist)
                    .setAlbumTitle(track.metadata.album.ifBlank { null })
                    .setDisplayTitle(track.displayTitle)
                    .setSubtitle(track.displayArtist)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                val mediaItem = MediaItem.Builder()
                    .setUri(Uri.fromFile(localOfflineFile))
                    .setMediaId(track.id)
                    .setMediaMetadata(itemMetaBuilder.build())
                    .build()
                player.setMediaItem(mediaItem)
                player.prepare()
                player.setPlaybackSpeed(_uiState.value.playbackSpeed)
                player.playWhenReady = autoPlay
                if (autoPlay) player.play()
                val rec = _uiState.value.downloadedSongs.firstOrNull { it.songId == track.ncmSongId }
                val enrichedMeta = track.metadata.copy(
                    containerFormat = "离线 ${rec?.qualityLabel ?: "AUDIO"}",
                    fileSizeBytes = localOfflineFile.length(),
                )
                _uiState.update { st ->
                    st.copy(
                        queue = st.queue.updateMetadata(track.id, enrichedMeta),
                        positionMs = 0L,
                        durationMs = track.metadata.durationMs,
                        isPlaying = autoPlay,
                    )
                }
                updateActiveNcmArtworkAndLyrics(track)
                return
            }
            val prefetchedArtBytes = track.artworkUrl?.takeIf { it.isNotBlank() }?.let { url ->
                artworkCache.get(url)?.let { bmp ->
                    PlaybackSessionHost.compressArtworkForNotification(bmp)
                }
            }
            val songId = track.ncmSongId
            val quality = _uiState.value.ncmAudioQuality
            val scopeTag = currentAccountScopeTag()
            if (!_uiState.value.incognitoMode) {
                val historySong = track.toNcmSong()
                localAccountStore.recordPlay(historySong)
                val updatedHistory = localAccountStore.loadHistory()
                _uiState.update { st ->
                    val syncedTracks = if (st.ncmSelectedPlaylist?.id == LocalAccountStore.LOCAL_HISTORY_PLAYLIST_ID) {
                        updatedHistory
                    } else st.ncmPlaylistTracks
                    st.copy(localHistory = updatedHistory, ncmPlaylistTracks = syncedTracks)
                }
            }

            // Fast synchronous path on prefetch hit: keeps foreground service & audio focus unbroken.
            val prefetchedUrl = PlaybackSessionHost.urlPrefetchCache.getValid(songId, quality, scopeTag)
            if (prefetchedUrl != null && prefetchedUrl.url.isNotBlank()) {
                currentTrackUsedPrefetchedUrl = true
                if (prefetchedArtBytes != null && prefetchedArtBytes.isNotEmpty()) {
                    PlaybackSessionHost.cacheArtworkForMedia(track.id, prefetchedArtBytes)
                }
                val itemMetaBuilder = MediaMetadata.Builder()
                    .setTitle(track.displayTitle)
                    .setArtist(track.displayArtist)
                    .setAlbumTitle(track.metadata.album.ifBlank { null })
                    .setDisplayTitle(track.displayTitle)
                    .setSubtitle(track.displayArtist)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                if (prefetchedArtBytes != null && prefetchedArtBytes.isNotEmpty()) {
                    itemMetaBuilder.setArtworkData(prefetchedArtBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                }
                track.artworkUrl?.takeIf { it.isNotBlank() }?.let { url ->
                    runCatching { Uri.parse(url) }.getOrNull()?.let { itemMetaBuilder.setArtworkUri(it) }
                }
                val mediaItem = MediaItem.Builder()
                    .setUri(prefetchedUrl.url)
                    .setMediaId(track.id)
                    .setMediaMetadata(itemMetaBuilder.build())
                    .build()
                player.setMediaItem(mediaItem)
                player.prepare()
                player.setPlaybackSpeed(_uiState.value.playbackSpeed)
                player.playWhenReady = autoPlay
                if (autoPlay) player.play()
                val enrichedMeta = track.metadata.copy(
                    containerFormat = prefetchedUrl.type.ifBlank { "MP3" },
                    bitrateBps = if (prefetchedUrl.bitrateBps > 0L) prefetchedUrl.bitrateBps else track.metadata.bitrateBps,
                )
                _uiState.update { st ->
                    st.copy(
                        positionMs = 0L,
                        durationMs = track.metadata.durationMs,
                        isPlaying = autoPlay,
                        queue = st.queue.updateMetadata(track.id, enrichedMeta),
                    )
                }
                syncHostSnapshot()
                if (prefetchedUrl.isTrial) {
                    showToast("当前仅可试听片段（登录后可解锁完整版）")
                }
                updateActiveNcmArtworkAndLyrics(track)
                return
            }

            // Never pause when auto-advancing from STATE_ENDED so MediaSessionService stays foreground.
            if (!fromAutoAdvance && player.playbackState != Player.STATE_ENDED) {
                player.pause()
            }
            PlaybackSessionHost.updatePendingTrackMetadata(
                mediaId = track.id,
                title = track.displayTitle,
                artist = track.displayArtist,
                album = track.metadata.album,
                artworkBytes = prefetchedArtBytes,
                artworkUri = track.artworkUrl,
            )
            _uiState.update {
                it.copy(
                    positionMs = 0L,
                    durationMs = track.metadata.durationMs,
                    isPlaying = autoPlay,
                    lyricSourceLabel = "正在加载网易云音频...",
                )
            }
            val appCtx = getApplication<Application>()
            PlaybackSessionHost.isTransitioning = true
            PlaybackSessionHost.acquireTransitionWakeLock(appCtx)
            ncmStreamJob = PlaybackSessionHost.serviceScope.launch {
                try {
                    var songUrl: io.github.zennmn.fluentplayer.core.ncm.NcmSongUrl? = null
                    var lastError: Throwable? = null
                    val backoffs = longArrayOf(0L, 600L, 1_500L)
                    for (waitMs in backoffs) {
                        if (!isActive || loadedTrackId != track.id) return@launch
                        if (waitMs > 0L) delay(waitMs)
                        val attempt = runCatchingCancellable { ncmClient.getSongUrl(songId, quality) }
                        if (attempt.isSuccess) {
                            val candidate = attempt.getOrNull()
                            if (candidate != null && candidate.url.isNotBlank()) {
                                songUrl = candidate
                                break
                            }
                        } else {
                            lastError = attempt.exceptionOrNull()
                        }
                    }
                    if (!isActive || loadedTrackId != track.id) return@launch
                    if (songUrl == null || songUrl.url.isBlank()) {
                        // Automatic fallback to enabled script music sources in user priority order
                        val enabledScriptIds = _uiState.value.scriptSources.filter { it.enabled }.map { it.id }
                        if (enabledScriptIds.isNotEmpty()) {
                            val fallbackRes = sourceRegistry.resolvePlaybackWithFallback(
                                track = SourceTrack(
                                    sourceId = NeteaseSource.SOURCE_ID,
                                    remoteId = songId.toString(),
                                    title = track.displayTitle,
                                    artist = track.displayArtist,
                                    album = track.metadata.album,
                                    durationMs = track.metadata.durationMs,
                                    rawSongId = songId,
                                ),
                                qualityLevel = quality.level,
                                expectedDurationMs = track.metadata.durationMs,
                                preferredOrderIds = enabledScriptIds,
                            )
                            fallbackRes.getOrNull()?.let { stream ->
                                songUrl = io.github.zennmn.fluentplayer.core.ncm.NcmSongUrl(
                                    url = stream.url,
                                    type = stream.mimeExt,
                                    isTrial = false,
                                )
                            }
                        }
                    }
                    if (songUrl == null || songUrl.url.isBlank()) {
                        val reason = lastError?.message ?: "未返回播放链接"
                        CrashLogStore.recordError(
                            "NcmStream",
                            "播放取链失败 track=${track.displayTitle} (id=$songId): $reason",
                            lastError,
                        )
                        if (player.currentMediaItem?.mediaId != track.id) {
                            player.pause()
                        }
                        _uiState.update { it.copy(isPlaying = false, lyricSourceLabel = reason) }
                        showToast("网易云播放失败：$reason")
                        return@launch
                    }
                    PlaybackSessionHost.urlPrefetchCache.put(songId, quality, scopeTag, songUrl)
                    val cachedArtBytes = PlaybackSessionHost.getCachedArtworkForMedia(track.id)
                        ?: track.artworkUrl?.takeIf { it.isNotBlank() }?.let { url ->
                            artworkCache.get(url)?.let { bmp ->
                                PlaybackSessionHost.compressArtworkForNotification(bmp)?.also { bytes ->
                                    PlaybackSessionHost.cacheArtworkForMedia(track.id, bytes)
                                }
                            }
                        }
                    val itemMetaBuilder = MediaMetadata.Builder()
                        .setTitle(track.displayTitle)
                        .setArtist(track.displayArtist)
                        .setAlbumTitle(track.metadata.album.ifBlank { null })
                        .setDisplayTitle(track.displayTitle)
                        .setSubtitle(track.displayArtist)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    if (cachedArtBytes != null && cachedArtBytes.isNotEmpty()) {
                        itemMetaBuilder.setArtworkData(cachedArtBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                    }
                    track.artworkUrl?.takeIf { it.isNotBlank() }?.let { url ->
                        runCatching { Uri.parse(url) }.getOrNull()?.let { itemMetaBuilder.setArtworkUri(it) }
                    }
                    val mediaItem = MediaItem.Builder()
                        .setUri(songUrl.url)
                        .setMediaId(track.id)
                        .setMediaMetadata(itemMetaBuilder.build())
                        .build()
                    player.setMediaItem(mediaItem)
                    player.prepare()
                    player.setPlaybackSpeed(_uiState.value.playbackSpeed)
                    player.playWhenReady = autoPlay
                    if (autoPlay) player.play()
                    val enrichedMeta = track.metadata.copy(
                        containerFormat = songUrl.type.ifBlank { "MP3" },
                        bitrateBps = if (songUrl.bitrateBps > 0L) songUrl.bitrateBps else track.metadata.bitrateBps,
                    )
                    _uiState.update { st ->
                        st.copy(queue = st.queue.updateMetadata(track.id, enrichedMeta))
                    }
                    syncHostSnapshot()
                    if (songUrl.isTrial) {
                        showToast("当前仅可试听片段（登录后可解锁完整版）")
                    }
                } finally {
                    if (loadedTrackId == track.id) {
                        PlaybackSessionHost.isTransitioning = false
                    }
                    PlaybackSessionHost.releaseTransitionWakeLock()
                }
            }
            updateActiveNcmArtworkAndLyrics(track)
            return
        }

        val localArtBytes = PlaybackSessionHost.getCachedArtworkForMedia(track.id)
            ?: track.metadata.artworkBytes?.takeIf { it.isNotEmpty() }
        val localMetaBuilder = MediaMetadata.Builder()
            .setTitle(track.displayTitle)
            .setArtist(track.displayArtist)
            .setAlbumTitle(track.metadata.album.ifBlank { null })
            .setDisplayTitle(track.displayTitle)
            .setSubtitle(track.displayArtist)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
        if (localArtBytes != null && localArtBytes.isNotEmpty()) {
            PlaybackSessionHost.cacheArtworkForMedia(track.id, localArtBytes)
            localMetaBuilder.setArtworkData(localArtBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        }
        val localItem = MediaItem.Builder()
            .setUri(track.uriString)
            .setMediaId(track.id)
            .setMediaMetadata(localMetaBuilder.build())
            .build()
        player.setMediaItem(localItem)
        player.prepare()
        player.setPlaybackSpeed(_uiState.value.playbackSpeed)
        player.playWhenReady = autoPlay
        if (autoPlay) player.play()
        _uiState.update {
            it.copy(
                positionMs = 0L,
                durationMs = track.metadata.durationMs,
                isPlaying = autoPlay,
            )
        }
        syncHostSnapshot()
        refreshTrackMetadataAndLyrics(track)
    }

    private fun updateActiveNcmArtworkAndLyrics(track: TrackItem) {
        val songId = track.ncmSongId ?: return
        lyricJob = viewModelScope.launch {
            val url = track.artworkUrl
            val (bmp, seed) = if (!url.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    val fetched = fetchArtworkBitmap(url)
                    val color = fetched?.let { extractSeedColor(it) }
                    fetched to color
                }
            } else null to null
            if (loadedTrackId != track.id) return@launch
            _uiState.update { old ->
                val resolvedBmp = bmp ?: old.artworkBitmap
                val resolvedSeed = seed ?: if (resolvedBmp === old.artworkBitmap) old.artworkSeedColor else null
                old.copy(artworkBitmap = resolvedBmp, artworkSeedColor = resolvedSeed)
            }
            if (bmp != null) {
                val compressed = withContext(Dispatchers.Default) {
                    PlaybackSessionHost.compressArtworkForNotification(bmp)
                }
                if (loadedTrackId == track.id) {
                    PlaybackSessionHost.updateCurrentMediaMetadata(
                        mediaId = track.id,
                        title = track.displayTitle,
                        artist = track.displayArtist,
                        album = track.metadata.album,
                        artworkBytes = compressed,
                        artworkUri = url,
                    )
                }
            }

            val priority = normalizeLyricSourcePriority(_uiState.value.lyricSourcePriority)
            val targetMeta = track.metadata.copy(
                title = track.displayTitle,
                artist = track.displayArtist,
                durationMs = track.metadata.durationMs,
            )
            val matchTarget = LyricMatchTarget(
                title = track.displayTitle,
                artist = track.displayArtist,
                album = track.metadata.album,
                durationMs = track.metadata.durationMs,
            )
            val query = "${track.displayTitle} ${track.displayArtist}".trim()

            for (src in priority) {
                if (loadedTrackId != track.id) return@launch
                if (src == OnlineLyricSource.NETEASE) {
                    val bundle = runCatchingCancellable { ncmClient.getLyricNew(songId) }.getOrNull()
                    if (loadedTrackId != track.id) return@launch
                    if (bundle != null && bundle.yrcText.isNotBlank()) {
                        val parsed = withContext(Dispatchers.Default) {
                            NcmYrcParser.parseToLyricSong(
                                yrcText = bundle.yrcText,
                                translationLrc = bundle.translationText,
                                romanizationLrc = bundle.romanizationText,
                                fallbackLrc = bundle.lrcText,
                            )
                        }
                        if (parsed != null) {
                            val layoutEnabled = _uiState.value.enableCjkSemanticLayout
                            val phrases = if (layoutEnabled) CjkSemanticLayout.extractProtectedPhrases(parsed) else emptySet()
                            val prepared = withContext(Dispatchers.Default) { NativeLyricsView.prepareSong(parsed) }
                            if (loadedTrackId != track.id) return@launch
                            currentRawLyric = RawLyricSourceData(
                                sourcePrefix = "网易云 YRC",
                                primaryText = bundle.lrcText,
                                translationText = bundle.translationText,
                                romanizationText = bundle.romanizationText,
                                fallbackDurationMs = track.metadata.durationMs,
                            )
                            _uiState.update {
                                it.copy(
                                    preparedLyric = prepared,
                                    protectedPhrases = phrases,
                                    lyricVersion = it.lyricVersion + 1,
                                    lyricSourceLabel = "网易云 YRC 逐字",
                                )
                            }
                            return@launch
                        }
                    }
                    if (bundle != null && bundle.lrcText.isNotBlank()) {
                        applyRawLyric(
                            RawLyricSourceData(
                                sourcePrefix = "网易云 LRC",
                                primaryText = bundle.lrcText,
                                translationText = bundle.translationText,
                                romanizationText = bundle.romanizationText,
                                fallbackDurationMs = track.metadata.durationMs,
                            ),
                        )
                        return@launch
                    }
                } else if (query.isNotBlank()) {
                    val candidates = runCatchingCancellable {
                        lyricRepo.searchCandidates(src, query, matchTarget)
                    }.getOrNull().orEmpty()
                    val best = candidates.filter { it.score >= 55 }.sortedByDescending { it.score }.firstOrNull()
                    if (best != null) {
                        val cached = runCatchingCancellable { lyricRepo.fetchCandidateLyrics(best) }.getOrNull()
                        if (loadedTrackId != track.id) return@launch
                        if (cached != null && cached.primaryText.isNotBlank()) {
                            applyRawLyric(
                                RawLyricSourceData(
                                    sourcePrefix = cached.sourceLabel.ifBlank { src.label },
                                    primaryText = cached.primaryText,
                                    translationText = cached.translationText,
                                    romanizationText = cached.romanizationText,
                                    fallbackDurationMs = targetMeta.durationMs,
                                ),
                            )
                            return@launch
                        }
                    }
                }
            }
            _uiState.update {
                it.copy(
                    preparedLyric = null,
                    protectedPhrases = emptySet(),
                    lyricVersion = it.lyricVersion + 1,
                    lyricSourceLabel = "暂无歌词",
                )
            }
        }
    }

    suspend fun fetchArtworkBitmap(url: String): Bitmap? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        artworkCache.get(url)?.let { return@withContext it }
        runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
                instanceFollowRedirects = true
            }
            try {
                if (conn.responseCode !in 200..299) return@withContext null
                val bytes = conn.inputStream.use { it.readBytes() }
                if (bytes.isEmpty()) return@withContext null
                val expectedLen = conn.contentLengthLong
                if (expectedLen > 0L && bytes.size < expectedLen) return@withContext null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { bmp ->
                    artworkCache.put(url, bmp)
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    // ---- Netease Cloud Music (ncm-api-rs) Actions ----

    fun refreshNcmSession() {
        ncmFeedJob?.cancel()
        ncmFeedJob = viewModelScope.launch {
            _uiState.update { it.copy(ncmIsLoadingFeed = true, ncmError = null) }
            val account = if (ncmClient.hasLoginCookie()) {
                runCatchingCancellable { ncmClient.getLoginStatus() }.getOrNull()
            } else {
                ncmClient.ensureAnonymousIfNeeded()
                null
            }
            val vipAccount = if (ncmClient.hasVipCookie()) {
                runCatchingCancellable { ncmClient.getLoginStatusForCookie(ncmClient.getVipCookieForStatusCheck()) }.getOrNull()
            } else null
            val personalized = runCatchingCancellable { ncmClient.getPersonalizedPlaylists(18) }.getOrDefault(emptyList())
            val toplists = runCatchingCancellable { ncmClient.getToplists() }.getOrDefault(emptyList())
            val recSongs = runCatchingCancellable { ncmClient.getPersonalizedNewSongs(18) }.getOrDefault(emptyList())
            val daily = if (account != null) {
                runCatchingCancellable { ncmClient.getDailyRecommendSongs() }.getOrDefault(emptyList())
            } else emptyList()
            val userPlaylists = if (account != null) {
                runCatchingCancellable { ncmClient.getUserPlaylists(account.uid) }.getOrDefault(emptyList())
            } else emptyList()
            val likedIds = if (account != null && !_uiState.value.incognitoMode) {
                runCatchingCancellable { ncmClient.getLikeList(account.uid) }.getOrDefault(emptySet())
            } else emptySet()
            _uiState.update {
                it.copy(
                    ncmAccount = account,
                    ncmVipAccount = vipAccount,
                    ncmPersonalizedPlaylists = personalized,
                    ncmToplists = toplists,
                    ncmRecommendedSongs = recSongs,
                    ncmDailySongs = daily,
                    ncmUserPlaylists = userPlaylists,
                    accountLikedSongIds = likedIds,
                    ncmIsLoadingFeed = false,
                )
            }
        }
    }

    fun setNcmSearchType(type: NcmSearchType, query: String = "") {
        _uiState.update { it.copy(ncmSearchType = type) }
        if (query.isNotBlank()) {
            searchNcm(query, type)
        }
    }

    fun searchNcm(query: String, type: NcmSearchType = _uiState.value.ncmSearchType) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        ncmSearchJob?.cancel()
        ncmSearchJob = viewModelScope.launch {
            _uiState.update { it.copy(ncmIsSearching = true, ncmError = null, ncmSearchType = type) }
            when (type) {
                NcmSearchType.SONG -> {
                    val result = runCatchingCancellable { ncmClient.cloudSearch(clean, limit = 30) }
                    result.onSuccess { list ->
                        _uiState.update { it.copy(ncmSearchResults = list, ncmIsSearching = false) }
                    }.onFailure { err ->
                        CrashLogStore.recordError("NcmSearch", "搜索单曲失败: $clean", err)
                        _uiState.update {
                            it.copy(
                                ncmIsSearching = false,
                                ncmError = "搜索失败：${err.message ?: "请检查网络或服务地址"}",
                            )
                        }
                    }
                }
                NcmSearchType.ALBUM -> {
                    val result = ncmClient.searchAlbums(clean, limit = 30)
                    result.onSuccess { list ->
                        _uiState.update { it.copy(ncmAlbumSearchResults = list, ncmIsSearching = false) }
                    }.onFailure { err ->
                        CrashLogStore.recordError("NcmSearch", "搜索专辑失败: $clean", err)
                        _uiState.update {
                            it.copy(ncmIsSearching = false, ncmError = "搜索专辑失败：${err.message ?: "请检查网络"}")
                        }
                    }
                }
                NcmSearchType.ARTIST -> {
                    val result = ncmClient.searchArtists(clean, limit = 30)
                    result.onSuccess { list ->
                        _uiState.update { it.copy(ncmArtistSearchResults = list, ncmIsSearching = false) }
                    }.onFailure { err ->
                        CrashLogStore.recordError("NcmSearch", "搜索歌手失败: $clean", err)
                        _uiState.update {
                            it.copy(ncmIsSearching = false, ncmError = "搜索歌手失败：${err.message ?: "请检查网络"}")
                        }
                    }
                }
                NcmSearchType.PLAYLIST -> {
                    val result = ncmClient.searchPlaylists(clean, limit = 30)
                    result.onSuccess { list ->
                        _uiState.update { it.copy(ncmPlaylistSearchResults = list, ncmIsSearching = false) }
                    }.onFailure { err ->
                        CrashLogStore.recordError("NcmSearch", "搜索歌单失败: $clean", err)
                        _uiState.update {
                            it.copy(ncmIsSearching = false, ncmError = "搜索歌单失败：${err.message ?: "请检查网络"}")
                        }
                    }
                }
            }
        }
    }

    fun openNcmArtist(artistId: Long) {
        if (artistId <= 0L) {
            showToast("当前曲目缺少歌手 ID")
            return
        }
        ncmDetailJob?.cancel()
        ncmDetailJob = viewModelScope.launch {
            _uiState.update { it.copy(ncmIsLoadingDetail = true, ncmSelectedAlbum = null, ncmSelectedUser = null, ncmSelectedPlaylist = null) }
            val result = ncmClient.getArtistDetail(artistId)
            result.onSuccess { detail ->
                _uiState.update { st ->
                    val mergedFollowed = if (detail.isFollowed) st.followedArtistIds + artistId else st.followedArtistIds
                    st.copy(
                        ncmSelectedArtist = detail.copy(isFollowed = artistId in mergedFollowed),
                        followedArtistIds = mergedFollowed,
                        ncmIsLoadingDetail = false,
                    )
                }
            }.onFailure { err ->
                CrashLogStore.recordError("NcmArtist", "加载歌手主页失败 id=$artistId", err)
                _uiState.update { it.copy(ncmIsLoadingDetail = false) }
                showToast("加载歌手主页失败：${err.message ?: "网络异常"}")
            }
        }
    }

    fun closeNcmArtist() {
        _uiState.update { it.copy(ncmSelectedArtist = null) }
    }

    fun openNcmAlbum(albumId: Long) {
        if (albumId <= 0L) {
            showToast("当前曲目缺少专辑 ID")
            return
        }
        ncmDetailJob?.cancel()
        ncmDetailJob = viewModelScope.launch {
            _uiState.update { it.copy(ncmIsLoadingDetail = true, ncmSelectedArtist = null, ncmSelectedUser = null, ncmSelectedPlaylist = null) }
            val result = ncmClient.getAlbumDetail(albumId)
            result.onSuccess { detail ->
                _uiState.update { st ->
                    val mergedSub = if (detail.isSubscribed) st.subscribedAlbumIds + albumId else st.subscribedAlbumIds
                    st.copy(
                        ncmSelectedAlbum = detail.copy(isSubscribed = albumId in mergedSub),
                        subscribedAlbumIds = mergedSub,
                        ncmIsLoadingDetail = false,
                    )
                }
            }.onFailure { err ->
                CrashLogStore.recordError("NcmAlbum", "加载专辑详情失败 id=$albumId", err)
                _uiState.update { it.copy(ncmIsLoadingDetail = false) }
                showToast("加载专辑详情失败：${err.message ?: "网络异常"}")
            }
        }
    }

    fun closeNcmAlbum() {
        _uiState.update { it.copy(ncmSelectedAlbum = null) }
    }

    fun openNcmUser(uid: Long) {
        if (uid <= 0L) {
            showToast("当前条目缺少用户 ID")
            return
        }
        ncmDetailJob?.cancel()
        ncmDetailJob = viewModelScope.launch {
            _uiState.update { it.copy(ncmIsLoadingDetail = true, ncmSelectedArtist = null, ncmSelectedAlbum = null, ncmSelectedPlaylist = null) }
            val result = ncmClient.getUserDetail(uid)
            result.onSuccess { detail ->
                _uiState.update { st ->
                    val mergedFollowed = if (detail.isFollowed) st.followedUserIds + uid else st.followedUserIds
                    st.copy(
                        ncmSelectedUser = detail.copy(isFollowed = uid in mergedFollowed),
                        followedUserIds = mergedFollowed,
                        ncmIsLoadingDetail = false,
                    )
                }
            }.onFailure { err ->
                CrashLogStore.recordError("NcmUser", "加载用户主页失败 uid=$uid", err)
                _uiState.update { it.copy(ncmIsLoadingDetail = false) }
                showToast("加载用户主页失败：${err.message ?: "网络异常"}")
            }
        }
    }

    fun closeNcmUser() {
        _uiState.update { it.copy(ncmSelectedUser = null) }
    }

    fun toggleFollowArtist(artistId: Long) {
        val next = artistId !in _uiState.value.followedArtistIds
        val updated = if (next) _uiState.value.followedArtistIds + artistId else _uiState.value.followedArtistIds - artistId
        prefs.edit().putStringSet("followed_artist_ids", updated.map { it.toString() }.toSet()).apply()
        _uiState.update { st ->
            st.copy(
                followedArtistIds = updated,
                ncmSelectedArtist = st.ncmSelectedArtist?.takeIf { it.artist.id == artistId }?.copy(isFollowed = next) ?: st.ncmSelectedArtist,
            )
        }
        if (!_uiState.value.incognitoMode && _uiState.value.ncmAccount != null) {
            viewModelScope.launch {
                val res = ncmClient.subscribeArtist(artistId, next)
                if (res.isFailure) {
                    showToast("网易云同步失败，已保存在本地：${res.exceptionOrNull()?.message.orEmpty()}")
                } else {
                    showToast(if (next) "已关注歌手" else "已取消关注歌手")
                }
            }
        } else {
            showToast(if (next) "已在本地关注歌手" else "已取消本地关注")
        }
    }

    fun toggleSubscribeAlbum(albumId: Long) {
        val next = albumId !in _uiState.value.subscribedAlbumIds
        val updated = if (next) _uiState.value.subscribedAlbumIds + albumId else _uiState.value.subscribedAlbumIds - albumId
        prefs.edit().putStringSet("subscribed_album_ids", updated.map { it.toString() }.toSet()).apply()
        _uiState.update { st ->
            st.copy(
                subscribedAlbumIds = updated,
                ncmSelectedAlbum = st.ncmSelectedAlbum?.takeIf { it.album.id == albumId }?.copy(isSubscribed = next) ?: st.ncmSelectedAlbum,
            )
        }
        if (!_uiState.value.incognitoMode && _uiState.value.ncmAccount != null) {
            viewModelScope.launch {
                val res = ncmClient.subscribeAlbum(albumId, next)
                if (res.isFailure) {
                    showToast("网易云同步失败，已保存在本地：${res.exceptionOrNull()?.message.orEmpty()}")
                } else {
                    showToast(if (next) "已收藏专辑" else "已取消收藏专辑")
                }
            }
        } else {
            showToast(if (next) "已在本地收藏专辑" else "已取消本地收藏")
        }
    }

    fun toggleFollowUser(uid: Long) {
        val next = uid !in _uiState.value.followedUserIds
        val updated = if (next) _uiState.value.followedUserIds + uid else _uiState.value.followedUserIds - uid
        prefs.edit().putStringSet("followed_user_ids", updated.map { it.toString() }.toSet()).apply()
        _uiState.update { st ->
            st.copy(
                followedUserIds = updated,
                ncmSelectedUser = st.ncmSelectedUser?.takeIf { it.uid == uid }?.copy(isFollowed = next) ?: st.ncmSelectedUser,
            )
        }
        if (!_uiState.value.incognitoMode && _uiState.value.ncmAccount != null) {
            viewModelScope.launch {
                val res = ncmClient.followUser(uid, next)
                if (res.isFailure) {
                    showToast("网易云同步失败，已保存在本地：${res.exceptionOrNull()?.message.orEmpty()}")
                } else {
                    showToast(if (next) "已关注用户" else "已取消关注用户")
                }
            }
        } else {
            showToast(if (next) "已在本地关注用户" else "已取消本地关注")
        }
    }

    fun openSongComments(song: NcmSong, append: Boolean = false) {
        commentsJob?.cancel()
        val offset = if (append) (_uiState.value.commentsPage?.comments?.size ?: 0) else 0
        commentsJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    commentsTargetSong = song,
                    commentsLoading = true,
                    commentsError = null,
                    commentsPage = if (append) it.commentsPage else null,
                )
            }
            val result = ncmClient.getSongComments(song.id, limit = 25, offset = offset)
            result.onSuccess { page ->
                _uiState.update { st ->
                    val merged = if (append && st.commentsPage != null) {
                        st.commentsPage.copy(
                            total = page.total.coerceAtLeast(st.commentsPage.total),
                            comments = st.commentsPage.comments + page.comments,
                            hasMore = page.hasMore,
                        )
                    } else page
                    st.copy(commentsPage = merged, commentsLoading = false)
                }
            }.onFailure { err ->
                CrashLogStore.recordError("NcmComments", "获取评论失败 songId=${song.id}", err)
                _uiState.update {
                    it.copy(commentsLoading = false, commentsError = err.message ?: "获取评论失败")
                }
            }
        }
    }

    fun closeSongComments() {
        commentsJob?.cancel()
        _uiState.update { it.copy(commentsTargetSong = null, commentsPage = null, commentsError = null, commentsLoading = false) }
    }

    fun openSongWiki(song: NcmSong) {
        wikiJob?.cancel()
        wikiJob = viewModelScope.launch {
            _uiState.update {
                it.copy(wikiTargetSong = song, wikiLoading = true, wikiError = null, songWiki = null)
            }
            val result = ncmClient.getSongWiki(song)
            result.onSuccess { wiki ->
                _uiState.update { it.copy(songWiki = wiki, wikiLoading = false) }
            }.onFailure { err ->
                _uiState.update { it.copy(wikiLoading = false, wikiError = err.message ?: "获取百科失败") }
            }
        }
    }

    fun closeSongWiki() {
        wikiJob?.cancel()
        _uiState.update { it.copy(wikiTargetSong = null, songWiki = null, wikiError = null, wikiLoading = false) }
    }

    fun startPersonalFm(onStarted: () -> Unit = {}) {
        viewModelScope.launch {
            showToast("正在开启私人 FM…")
            val result = ncmClient.getPersonalFm()
            result.onSuccess { songs ->
                if (songs.isEmpty()) {
                    showToast("私人 FM 暂无推荐，请先登录或稍后再试")
                    return@onSuccess
                }
                val items = songs.map { it.toTrackItem() }
                activeQueuePlaylistId = null
                _uiState.update {
                    it.copy(
                        queue = PlaybackQueueState(items = items, currentIndex = 0, repeatMode = RepeatMode.LIST),
                        ncmFmModeActive = true,
                    )
                }
                playCurrentTrack(autoPlay = true)
                onStarted()
            }.onFailure { err ->
                CrashLogStore.recordError("NcmFm", "获取私人 FM 失败", err)
                showToast("获取私人 FM 失败：${err.message ?: "请检查网络"}")
            }
        }
    }

    private fun fetchMoreFmTracks() {
        viewModelScope.launch {
            val result = ncmClient.getPersonalFm()
            result.onSuccess { more ->
                if (more.isNotEmpty()) {
                    _uiState.update { st ->
                        st.copy(queue = st.queue.addTracks(more.map { it.toTrackItem() }, selectFirstAdded = false))
                    }
                    preloadAdjacentArtworks()
                }
            }
        }
    }

    fun trashCurrentFmSong() {
        val current = _uiState.value.queue.currentTrack ?: return
        val songId = current.ncmSongId ?: return
        viewModelScope.launch {
            ncmClient.trashFmSong(songId)
            showToast("已跳过并不再推荐：${current.displayTitle}")
            skipNext()
        }
    }

    fun refreshListeningStats(fetchNetease: Boolean = true) {
        _uiState.update { it.copy(listeningStats = listeningStatsStore.loadSnapshot()) }
        val uid = _uiState.value.ncmAccount?.uid ?: return
        if (!fetchNetease || _uiState.value.incognitoMode) return
        viewModelScope.launch {
            _uiState.update { it.copy(statsLoadingNcm = true) }
            val week = ncmClient.getUserPlayRecord(uid, type = 1).getOrDefault(emptyList())
            val all = ncmClient.getUserPlayRecord(uid, type = 0).getOrDefault(emptyList())
            _uiState.update { it.copy(ncmWeekRecord = week, ncmAllRecord = all, statsLoadingNcm = false) }
        }
    }

    fun clearLocalListeningStats() {
        listeningStatsStore.clearStats()
        _uiState.update { it.copy(listeningStats = ListeningStatsSnapshot()) }
        showToast("已清空本地听歌统计")
    }

    fun downloadNcmSong(song: NcmSong, quality: NcmAudioQuality) {
        if (downloadJobs.containsKey(song.id)) {
            showToast("该歌曲正在下载中")
            return
        }
        val job = viewModelScope.launch {
            _uiState.update { st ->
                val task = ActiveDownloadTask(song = song, quality = quality, status = DownloadStatus.QUEUED)
                st.copy(activeDownloads = st.activeDownloads.filterNot { it.song.id == song.id } + task)
            }
            val urlInfo = runCatchingCancellable { ncmClient.getSongUrl(song.id, quality) }.getOrNull()
            if (urlInfo == null || urlInfo.url.isBlank()) {
                _uiState.update { st ->
                    st.copy(
                        activeDownloads = st.activeDownloads.map {
                            if (it.song.id == song.id) it.copy(status = DownloadStatus.FAILED, errorMessage = "无法获取音频链接") else it
                        },
                    )
                }
                downloadJobs.remove(song.id)
                showToast("下载失败：无法获取音频链接")
                return@launch
            }
            _uiState.update { st ->
                st.copy(
                    activeDownloads = st.activeDownloads.map {
                        if (it.song.id == song.id) it.copy(status = DownloadStatus.DOWNLOADING) else it
                    },
                )
            }
            val result = downloadStore.downloadSong(
                song = song,
                quality = quality,
                resolvedUrl = urlInfo.url,
                extHint = urlInfo.type.ifBlank { "mp3" },
            ) { dl, total ->
                val p = if (total > 0L) (dl.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                _uiState.update { st ->
                    st.copy(
                        activeDownloads = st.activeDownloads.map {
                            if (it.song.id == song.id) it.copy(progress = p, downloadedBytes = dl, totalBytes = total) else it
                        },
                    )
                }
            }
            downloadJobs.remove(song.id)
            result.onSuccess {
                _uiState.update { st ->
                    st.copy(
                        activeDownloads = st.activeDownloads.filterNot { it.song.id == song.id },
                        downloadedSongs = downloadStore.loadCompleted(),
                    )
                }
                refreshStorageUsage()
                showToast("已下载：${song.name}（${quality.label}）")
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) throw err
                CrashLogStore.recordError("Download", "下载失败 songId=${song.id} (${song.name})", err)
                _uiState.update { st ->
                    st.copy(
                        activeDownloads = st.activeDownloads.map {
                            if (it.song.id == song.id) it.copy(status = DownloadStatus.FAILED, errorMessage = err.message) else it
                        },
                    )
                }
                showToast(err.message ?: "下载失败")
            }
        }
        downloadJobs[song.id] = job
    }

    fun cancelSongDownload(songId: Long) {
        downloadJobs.remove(songId)?.cancel()
        _uiState.update { st ->
            st.copy(activeDownloads = st.activeDownloads.filterNot { it.song.id == songId })
        }
    }

    fun deleteDownloadedSong(songId: Long) {
        downloadStore.deleteDownload(songId)
        _uiState.update { it.copy(downloadedSongs = downloadStore.loadCompleted()) }
        refreshStorageUsage()
        showToast("已删除下载文件")
    }

    fun clearAllDownloads() {
        downloadStore.clearAllDownloads()
        _uiState.update { it.copy(downloadedSongs = emptyList()) }
        refreshStorageUsage()
        showToast("已清空全部下载")
    }

    fun refreshStorageUsage() {
        val count = lyricRepo.cacheCount()
        _uiState.update {
            it.copy(
                onlineLyricCacheCount = count,
                storageUsage = downloadStore.computeStorageUsage(lyricRepo.cacheDirectory(), count),
            )
        }
    }

    fun clearAudioCache() {
        downloadStore.clearAudioAndTempCache()
        refreshStorageUsage()
        showToast("已清理音频与临时缓存")
    }

    fun clearImageCache() {
        downloadStore.clearImageDiskCache()
        artworkCache.evictAll()
        refreshStorageUsage()
        showToast("已清理封面图片缓存")
    }

    fun startSleepTimer(minutes: Int) {
        val safeMin = minutes.coerceIn(1, 240)
        PlaybackSessionHost.startSleepTimer(getApplication(), safeMin)
        showToast("定时关闭已设定：$safeMin 分钟后停止")
    }

    fun setSleepTimerStopAfterCurrent(enabled: Boolean) {
        PlaybackSessionHost.setSleepTimerStopAfterCurrent(getApplication(), enabled)
        showToast(if (enabled) "将在当前曲目播完后停止" else "已关闭播完本首停止")
    }

    fun cancelSleepTimer() {
        PlaybackSessionHost.cancelSleepTimer(getApplication())
        showToast("已取消定时关闭")
    }

    fun playDownloadedRecord(record: DownloadedSongRecord) {
        val song = NcmSong(
            id = record.songId,
            name = record.name,
            artists = record.artists,
            album = record.album,
            artworkUrl = record.artworkUrl,
            durationMs = record.durationMs,
        )
        playNcmSong(song, autoPlay = true)
    }

    private fun preloadAdjacentArtworks() {
        val q = _uiState.value.queue
        val snapshotTrackId = loadedTrackId
        if (q.items.size <= 1) {
            _uiState.update { it.copy(prevArtworkBitmap = null, nextArtworkBitmap = null) }
            return
        }
        val prevTrack = q.items.getOrNull(q.peekPreviousIndex())
        val nextTrack = q.items.getOrNull(q.peekNextIndex(autoAdvance = false))
        adjacentArtJob?.cancel()
        adjacentArtJob = viewModelScope.launch(Dispatchers.IO) {
            val prevBmp = loadTrackPreviewBitmap(prevTrack)
            val nextBmp = loadTrackPreviewBitmap(nextTrack)
            if (loadedTrackId != snapshotTrackId) return@launch
            _uiState.update { old ->
                if (loadedTrackId != snapshotTrackId) old
                else old.copy(
                    prevArtworkBitmap = prevBmp ?: old.prevArtworkBitmap,
                    nextArtworkBitmap = nextBmp ?: old.nextArtworkBitmap,
                )
            }
        }
    }

    private suspend fun loadTrackPreviewBitmap(track: TrackItem?): Bitmap? {
        if (track == null) return null
        val url = track.artworkUrl
        if (!url.isNullOrBlank()) {
            artworkCache.get(url)?.let { return it }
            ArtworkImageLoader.load(getApplication(), url, lowRes = false)?.let { return it }
        }
        if (track.ncmSongId == null && track.uriString.isNotBlank()) {
            return runCatching {
                val uri = Uri.parse(track.uriString)
                val meta = if (track.isDemo) {
                    AudioTagReader.readFromAsset(
                        getApplication(),
                        "demo_song.wav",
                        track.displayTitle,
                        track.displayArtist,
                        track.metadata.album,
                    )
                } else {
                    AudioTagReader.readFromUri(getApplication(), uri)
                }
                val bytes = meta.artworkBytes
                if (bytes != null && bytes.isNotEmpty()) {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                } else null
            }.getOrNull()
        }
        return null
    }

    fun openNcmPlaylist(playlist: NcmPlaylist) {
        if (playlist.isDailyRecommend) {
            _uiState.update {
                it.copy(
                    ncmSelectedPlaylist = playlist,
                    ncmPlaylistTracks = it.ncmDailySongs,
                    ncmIsLoadingFeed = false,
                )
            }
            return
        }
        ncmFeedJob?.cancel()
        ncmFeedJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    ncmSelectedPlaylist = playlist,
                    ncmPlaylistTracks = emptyList(),
                    ncmIsLoadingFeed = true,
                    ncmError = null,
                )
            }
            val result = runCatchingCancellable {
                ncmClient.getPlaylistTracks(
                    playlistId = playlist.id,
                    limit = Int.MAX_VALUE,
                ) { partial, total ->
                    withContext(Dispatchers.Main.immediate) {
                        _uiState.update { st ->
                            val updatedSt = if (st.ncmSelectedPlaylist?.id != playlist.id) st
                            else st.copy(
                                ncmPlaylistTracks = partial,
                                ncmSelectedPlaylist = st.ncmSelectedPlaylist.copy(
                                    trackCount = maxOf(st.ncmSelectedPlaylist.trackCount, total),
                                ),
                            )
                            if (activeQueuePlaylistId == playlist.id) {
                                updatedSt.copy(queue = appendMissingTracksPreservingCurrent(updatedSt.queue, partial))
                            } else updatedSt
                        }
                        if (activeQueuePlaylistId == playlist.id) syncHostSnapshot()
                    }
                }
            }
            result.onSuccess { tracks ->
                _uiState.update { st ->
                    val updatedSt = if (st.ncmSelectedPlaylist?.id != playlist.id) st
                    else st.copy(
                        ncmPlaylistTracks = tracks,
                        ncmSelectedPlaylist = st.ncmSelectedPlaylist.copy(trackCount = tracks.size),
                        ncmIsLoadingFeed = false,
                    )
                    if (activeQueuePlaylistId == playlist.id) {
                        updatedSt.copy(queue = appendMissingTracksPreservingCurrent(updatedSt.queue, tracks))
                    } else updatedSt
                }
                if (activeQueuePlaylistId == playlist.id) syncHostSnapshot()
            }.onFailure { err ->
                CrashLogStore.recordError("NcmPlaylist", "加载歌单失败 id=${playlist.id}", err)
                _uiState.update {
                    it.copy(
                        ncmIsLoadingFeed = false,
                        ncmError = "加载歌单失败：${err.message ?: "网络异常"}",
                    )
                }
            }
        }
    }

    private fun appendMissingTracksPreservingCurrent(
        queue: PlaybackQueueState,
        songs: List<NcmSong>,
    ): PlaybackQueueState {
        if (songs.isEmpty() || queue.items.isEmpty()) return queue
        val existingIds = queue.items.mapNotNullTo(HashSet()) { it.ncmSongId }
        val extras = songs.filter { it.id !in existingIds }.map { it.toTrackItem() }
        if (extras.isEmpty()) return queue
        return queue.copy(items = queue.items + extras)
    }

    fun closeNcmPlaylist() {
        _uiState.update { it.copy(ncmSelectedPlaylist = null, ncmPlaylistTracks = emptyList()) }
    }

    fun openLocalFavoritesPlaylist() {
        val favs = localAccountStore.loadFavorites()
        _uiState.update {
            it.copy(
                localFavorites = favs,
                ncmSelectedPlaylist = NcmPlaylist(
                    id = LocalAccountStore.LOCAL_FAVORITES_PLAYLIST_ID,
                    name = "本地收藏",
                    trackCount = favs.size,
                    creatorName = "仅存储在本地设备",
                ),
                ncmPlaylistTracks = favs,
                ncmIsLoadingFeed = false,
                ncmError = null,
            )
        }
    }

    fun openLocalHistoryPlaylist() {
        val history = localAccountStore.loadHistory()
        _uiState.update {
            it.copy(
                localHistory = history,
                ncmSelectedPlaylist = NcmPlaylist(
                    id = LocalAccountStore.LOCAL_HISTORY_PLAYLIST_ID,
                    name = "最近播放",
                    trackCount = history.size,
                    creatorName = "仅存储在本地设备",
                ),
                ncmPlaylistTracks = history,
                ncmIsLoadingFeed = false,
                ncmError = null,
            )
        }
    }

    fun toggleLocalFavorite(song: NcmSong) {
        val snapshot = _uiState.value
        when (
            resolveFavoriteStorageTarget(
                incognitoMode = snapshot.incognitoMode,
                hasPrimaryAccount = snapshot.ncmAccount != null,
            )
        ) {
            FavoriteStorageTarget.INCOGNITO_MEMORY -> {
                val exists = song.id in snapshot.incognitoLikedSongIds
                val next = if (exists) snapshot.incognitoLikedSongIds - song.id else snapshot.incognitoLikedSongIds + song.id
                _uiState.update { it.copy(incognitoLikedSongIds = next) }
                showToast(
                    if (!exists) "无痕模式：仅本次会话暂存，不会同步到账号"
                    else "已移除本次会话暂存收藏",
                )
            }
            FavoriteStorageTarget.ACCOUNT_CLOUD -> {
                val prev = snapshot.accountLikedSongIds
                val targetLiked = song.id !in prev
                val optimistic = if (targetLiked) prev + song.id else prev - song.id
                _uiState.update { it.copy(accountLikedSongIds = optimistic) }
                viewModelScope.launch {
                    val ok = runCatchingCancellable { ncmClient.likeSong(song.id, targetLiked) }.getOrDefault(false)
                    if (ok) {
                        showToast(
                            if (targetLiked) "已收藏到网易云账号：${song.name}"
                            else "已取消账号收藏：${song.name}",
                        )
                    } else {
                        _uiState.update { it.copy(accountLikedSongIds = prev) }
                        showToast("网易云账号收藏同步失败，请稍后重试")
                    }
                }
            }
            FavoriteStorageTarget.LOCAL_STORE -> {
                val added = localAccountStore.toggleFavorite(song)
                val updated = localAccountStore.loadFavorites()
                _uiState.update { st ->
                    val syncedTracks = if (st.ncmSelectedPlaylist?.id == LocalAccountStore.LOCAL_FAVORITES_PLAYLIST_ID) {
                        updated
                    } else st.ncmPlaylistTracks
                    st.copy(localFavorites = updated, ncmPlaylistTracks = syncedTracks)
                }
                showToast(if (added) "已加入本地收藏：${song.name}" else "已取消本地收藏：${song.name}")
            }
        }
    }

    fun toggleCurrentNcmLocalFavorite() {
        val track = _uiState.value.queue.currentTrack ?: return
        if (track.ncmSongId == null) return
        toggleLocalFavorite(track.toNcmSong())
    }

    fun toggleCurrentTrackFavoriteFromCover() {
        val track = _uiState.value.queue.currentTrack ?: return
        if (track.ncmSongId != null) {
            toggleCurrentNcmLocalFavorite()
        } else {
            showToast("仅在线曲目支持收藏")
        }
    }

    fun clearLocalHistory() {
        localAccountStore.clearHistory()
        _uiState.update { st ->
            val syncedTracks = if (st.ncmSelectedPlaylist?.id == LocalAccountStore.LOCAL_HISTORY_PLAYLIST_ID) {
                emptyList()
            } else st.ncmPlaylistTracks
            st.copy(localHistory = emptyList(), ncmPlaylistTracks = syncedTracks)
        }
        showToast("已清空本地最近播放记录")
    }

    fun removeLocalHistorySong(songId: Long) {
        val updated = localAccountStore.removeHistorySong(songId)
        _uiState.update { st ->
            val syncedTracks = if (st.ncmSelectedPlaylist?.id == LocalAccountStore.LOCAL_HISTORY_PLAYLIST_ID) {
                updated
            } else st.ncmPlaylistTracks
            st.copy(localHistory = updated, ncmPlaylistTracks = syncedTracks)
        }
        showToast("已从最近播放中删除")
    }

    fun removeSongFromCurrentPlaylistView(song: NcmSong) {
        val activePlaylistId = _uiState.value.ncmSelectedPlaylist?.id
        when (activePlaylistId) {
            LocalAccountStore.LOCAL_FAVORITES_PLAYLIST_ID -> toggleLocalFavorite(song)
            LocalAccountStore.LOCAL_HISTORY_PLAYLIST_ID -> removeLocalHistorySong(song.id)
            else -> {
                val trackId = "ncm-${song.id}"
                val inQueue = _uiState.value.queue.items.any { it.id == trackId }
                if (inQueue) {
                    removeTrack(trackId)
                }
                _uiState.update { st ->
                    val nextTracks = if (st.ncmSelectedPlaylist != null) {
                        st.ncmPlaylistTracks.filterNot { it.id == song.id }
                    } else st.ncmPlaylistTracks
                    st.copy(
                        ncmPlaylistTracks = nextTracks,
                        ncmSearchResults = st.ncmSearchResults.filterNot { it.id == song.id },
                    )
                }
                showToast(if (inQueue) "已移出播放队列与列表" else "已从当前列表移除")
            }
        }
    }

    fun setSharedVipMode(enabled: Boolean) {
        PlaybackSessionHost.urlPrefetchCache.clear()
        ncmClient.setSharedVipMode(enabled)
        _uiState.update { it.copy(sharedVipMode = enabled) }
        syncHostSnapshot()
        showToast(
            if (enabled) "已开启共享模式：仅播放取链使用 VIP 账号，记录留在本地/当前账号"
            else "已关闭共享模式：恢复使用主账号请求音源",
        )
    }

    fun logoutVipAccount() {
        PlaybackSessionHost.urlPrefetchCache.clear()
        stopNcmQrLogin()
        ncmClient.clearVipSession()
        _uiState.update { it.copy(ncmVipAccount = null) }
        syncHostSnapshot()
        showToast("已解绑共享 VIP 播放账号")
    }

    fun playNcmSong(song: NcmSong, autoPlay: Boolean = true) {
        activeQueuePlaylistId = null
        val item = song.toTrackItem()
        _uiState.update {
            it.copy(
                queue = it.queue.addTracks(listOf(item), selectFirstAdded = true),
                ncmFmModeActive = false,
            )
        }
        playCurrentTrack(autoPlay = autoPlay)
    }

    fun enqueueNcmSong(song: NcmSong) {
        val item = song.toTrackItem()
        _uiState.update { it.copy(queue = it.queue.addTracks(listOf(item), selectFirstAdded = false)) }
        showToast("已加入队列：${song.name}")
    }

    fun playNcmSongList(songs: List<NcmSong>, startIndex: Int = 0, sourcePlaylistId: Long? = null) {
        if (songs.isEmpty()) return
        activeQueuePlaylistId = sourcePlaylistId
        val items = songs.map { it.toTrackItem() }
        val safeIdx = startIndex.coerceIn(0, items.lastIndex)
        _uiState.update {
            it.copy(
                queue = PlaybackQueueState(items = items, currentIndex = safeIdx, repeatMode = it.queue.repeatMode),
                ncmFmModeActive = false,
            )
        }
        playCurrentTrack(autoPlay = true)
    }

    fun setBlurPipeline(pipeline: BlurPipeline) {
        val enabled = pipeline != BlurPipeline.OFF
        prefs.edit()
            .putString("blur_pipeline", pipeline.id)
            .putBoolean("acrylic_enabled", enabled)
            .apply()
        _uiState.update { it.copy(blurPipeline = pipeline, acrylicEnabled = enabled) }
    }

    fun setAudioOutputPipeline(pipeline: AudioOutputPipeline) {
        val exclusive = _uiState.value.aaudioExclusiveMode
        prefs.edit().putString("audio_output_pipeline", pipeline.id).apply()
        _uiState.update { it.copy(audioOutputPipeline = pipeline) }
        swapAudioPipeline(pipeline, exclusive)
    }

    fun setAaudioExclusiveMode(enabled: Boolean) {
        val pipeline = _uiState.value.audioOutputPipeline
        prefs.edit().putBoolean("aaudio_exclusive_mode", enabled).apply()
        _uiState.update { it.copy(aaudioExclusiveMode = enabled) }
        if (pipeline == AudioOutputPipeline.AAUDIO) {
            swapAudioPipeline(pipeline, enabled)
        }
    }

    fun updateStatusBarLyricConfig(transform: (StatusBarLyricConfig) -> StatusBarLyricConfig) {
        val next = transform(_uiState.value.statusBarLyricConfig)
        prefs.edit()
            .putBoolean("status_lyric_flyme", next.flymeEnabled)
            .putBoolean("status_lyric_coloros", next.colorOsEnabled)
            .putBoolean("status_lyric_superlyric", next.superLyricEnabled)
            .putBoolean("status_lyric_lyricon", next.lyriconEnabled)
            .apply()
        _uiState.update { it.copy(statusBarLyricConfig = next) }
        if (!next.anyEnabled()) {
            StatusBarLyricBridge.clearAll(getApplication())
        }
    }

    fun onActiveLyricLineChanged(text: String, translation: String?) {
        val st = _uiState.value
        if (!st.statusBarLyricConfig.anyEnabled()) return
        StatusBarLyricBridge.dispatchLyric(
            context = getApplication(),
            config = st.statusBarLyricConfig,
            lyric = text,
            translation = translation,
            positionMs = st.positionMs,
            durationMs = st.durationMs,
            isPlaying = st.isPlaying,
        )
    }

    fun setGaplessEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("gapless_enabled", enabled).apply()
        _uiState.update { it.copy(gaplessEnabled = enabled) }
        PlaybackSessionHost.updateSeamlessConfig(enabled, _uiState.value.crossfadeDurationMs)
    }

    fun setCrossfadeDurationMs(durationMs: Int) {
        val clamped = durationMs.coerceIn(0, 8000)
        prefs.edit().putInt("crossfade_duration_ms", clamped).apply()
        _uiState.update { it.copy(crossfadeDurationMs = clamped) }
        PlaybackSessionHost.updateSeamlessConfig(_uiState.value.gaplessEnabled, clamped)
    }

    private fun swapAudioPipeline(pipeline: AudioOutputPipeline, exclusiveMode: Boolean) {
        val oldPlayer = player
        oldPlayer.removeListener(playerListener)
        val nextPlayer = PlaybackSessionHost.reconfigureAudioPipeline(getApplication(), pipeline, exclusiveMode)
        player = nextPlayer
        nextPlayer.addListener(playerListener)
        _uiState.update {
            it.copy(
                activeAudioPipelineStatus = PlaybackSessionHost.activeAudioPipelineStatus,
                isPlaying = nextPlayer.isPlaying,
            )
        }
        showToast("已切换音频管线：${pipeline.label}")
    }

    fun updateHomeLayoutConfig(config: HomeLayoutConfig) {
        val normalized = HomeLayoutConfig.normalize(config)
        prefs.edit().putString("home_layout_config", HomeLayoutConfig.serialize(normalized)).apply()
        _uiState.update { it.copy(homeLayoutConfig = normalized) }
    }

    fun openArtistFromTrack(track: TrackItem, onOpened: () -> Unit = {}) {
        val directId = track.ncmArtistId
        if (directId > 0L) {
            openNcmArtist(directId)
            onOpened()
            return
        }
        val primaryArtist = track.displayArtist.split("/", "、", ",", "&").firstOrNull()?.trim().orEmpty()
        if (primaryArtist.isBlank() || primaryArtist == "未知艺术家") {
            showToast("当前曲目无有效歌手信息")
            return
        }
        viewModelScope.launch {
            showToast("正在查找歌手：$primaryArtist")
            val found = ncmClient.searchArtists(primaryArtist, limit = 5).getOrNull()?.firstOrNull()
            if (found != null) {
                openNcmArtist(found.id)
                onOpened()
            } else {
                showToast("未找到歌手「$primaryArtist」主页")
            }
        }
    }

    fun openAlbumFromTrack(track: TrackItem, onOpened: () -> Unit = {}) {
        val directId = track.ncmAlbumId
        if (directId > 0L) {
            openNcmAlbum(directId)
            onOpened()
            return
        }
        val albumName = track.metadata.album.trim()
        if (albumName.isBlank()) {
            showToast("当前曲目无专辑信息")
            return
        }
        viewModelScope.launch {
            showToast("正在查找专辑：$albumName")
            val found = ncmClient.searchAlbums(albumName, limit = 5).getOrNull()?.firstOrNull()
            if (found != null) {
                openNcmAlbum(found.id)
                onOpened()
            } else {
                showToast("未找到专辑「$albumName」详情")
            }
        }
    }

    fun clearNcmPhoneAuthError() {
        _uiState.update { it.copy(ncmPhoneAuthError = null) }
    }

    fun sendNcmSmsCode(phone: String, countryCode: String = "86") {
        if (_uiState.value.ncmPhoneAuthBusy || _uiState.value.ncmSmsCooldownSec > 0) return
        viewModelScope.launch {
            _uiState.update { it.copy(ncmPhoneAuthBusy = true, ncmPhoneAuthError = null) }
            val result = ncmClient.sendMobileSmsCode(phone, countryCode)
            result.onSuccess {
                _uiState.update { it.copy(ncmPhoneAuthBusy = false, ncmSmsCooldownSec = 60) }
                showToast("短信验证码已发送")
                startSmsCooldown()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        ncmPhoneAuthBusy = false,
                        ncmPhoneAuthError = err.message ?: "发送验证码失败，请稍后重试",
                    )
                }
            }
        }
    }

    private fun startSmsCooldown() {
        ncmSmsCooldownJob?.cancel()
        ncmSmsCooldownJob = viewModelScope.launch {
            while (_uiState.value.ncmSmsCooldownSec > 0) {
                delay(1_000L)
                _uiState.update { it.copy(ncmSmsCooldownSec = (it.ncmSmsCooldownSec - 1).coerceAtLeast(0)) }
            }
        }
    }

    fun loginNcmWithSms(
        phone: String,
        countryCode: String = "86",
        code: String,
        forVipSlot: Boolean = false,
        onSuccess: () -> Unit = {},
    ) {
        if (_uiState.value.ncmPhoneAuthBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(ncmPhoneAuthBusy = true, ncmPhoneAuthError = null) }
            val result = ncmClient.loginWithMobileSms(phone, countryCode, code, saveToVip = forVipSlot)
            result.onSuccess { account ->
                _uiState.update {
                    if (forVipSlot) it.copy(ncmVipAccount = account, ncmPhoneAuthBusy = false, ncmPhoneAuthError = null)
                    else it.copy(ncmAccount = account, ncmPhoneAuthBusy = false, ncmPhoneAuthError = null)
                }
                showToast("登录成功：${account.nickname}")
                refreshNcmSession()
                onSuccess()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        ncmPhoneAuthBusy = false,
                        ncmPhoneAuthError = err.message ?: "验证码登录失败，请检查或改用二维码登录",
                    )
                }
            }
        }
    }

    fun loginNcmWithPassword(
        phone: String,
        countryCode: String = "86",
        password: String,
        forVipSlot: Boolean = false,
        onSuccess: () -> Unit = {},
    ) {
        if (_uiState.value.ncmPhoneAuthBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(ncmPhoneAuthBusy = true, ncmPhoneAuthError = null) }
            val result = ncmClient.loginWithMobilePassword(phone, countryCode, password, saveToVip = forVipSlot)
            result.onSuccess { account ->
                _uiState.update {
                    if (forVipSlot) it.copy(ncmVipAccount = account, ncmPhoneAuthBusy = false, ncmPhoneAuthError = null)
                    else it.copy(ncmAccount = account, ncmPhoneAuthBusy = false, ncmPhoneAuthError = null)
                }
                showToast("登录成功：${account.nickname}")
                refreshNcmSession()
                onSuccess()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        ncmPhoneAuthBusy = false,
                        ncmPhoneAuthError = err.message ?: "密码登录失败，若触发风控请改用验证码或二维码登录",
                    )
                }
            }
        }
    }

    private fun NcmSong.toTrackItem(): TrackItem = TrackItem(
        id = "ncm-$id",
        uriString = "ncm://$id",
        isDemo = false,
        ncmSongId = id,
        artworkUrl = artworkUrl.ifBlank { null },
        ncmArtistId = artistId,
        ncmAlbumId = albumId,
        metadata = AudioMetadata(
            fileName = "$name.mp3",
            containerFormat = "NCM",
            title = name,
            artist = artists,
            album = album,
            durationMs = durationMs,
        ),
    )

    private fun TrackItem.toNcmSong(): NcmSong = NcmSong(
        id = ncmSongId ?: 0L,
        name = metadata.title.ifBlank { displayTitle },
        artists = metadata.artist.ifBlank { displayArtist },
        album = metadata.album,
        artworkUrl = artworkUrl.orEmpty(),
        durationMs = metadata.durationMs,
        artistId = ncmArtistId,
        albumId = ncmAlbumId,
    )

    fun startNcmQrLogin(forVipSlot: Boolean = false) {
        stopNcmQrLogin()
        _uiState.update { it.copy(ncmLoginForVipSlot = forVipSlot) }
        ncmQrPollJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    ncmQrKey = null,
                    ncmQrUrl = null,
                    ncmQrStatusText = if (forVipSlot) "正在生成 VIP 播放账号二维码..." else "正在生成登录二维码...",
                )
            }
            val created = runCatchingCancellable { ncmClient.createQrLogin() }
            created.onFailure { err ->
                _uiState.update { it.copy(ncmQrStatusText = "生成失败：${err.message ?: "请检查网络"}") }
                return@launch
            }
            val (key, url) = created.getOrThrow()
            _uiState.update {
                it.copy(
                    ncmQrKey = key,
                    ncmQrUrl = url,
                    ncmQrStatusText = if (forVipSlot) "请用 VIP 账号扫码（仅用于音源播放）" else "请使用网易云音乐 App 扫码登录",
                )
            }
            while (isActive) {
                delay(2_200L)
                val status = runCatchingCancellable { ncmClient.checkQrLogin(key, saveToVip = forVipSlot) }.getOrNull() ?: continue
                _uiState.update { it.copy(ncmQrStatusText = status.message) }
                if (status.code == 800) {
                    break
                }
                if (status.code == 803) {
                    showToast(if (forVipSlot) "已绑定共享 VIP 播放账号" else "网易云登录成功")
                    refreshNcmSession()
                    break
                }
            }
        }
    }

    fun stopNcmQrLogin() {
        ncmQrPollJob?.cancel()
        ncmQrPollJob = null
    }

    fun loginNcmWithCookie(rawCookie: String, forVipSlot: Boolean = false, onSuccess: () -> Unit = {}) {
        if (rawCookie.isBlank()) {
            showToast("请先粘贴 MUSIC_U 或完整 Cookie")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(ncmIsCheckingLogin = true, ncmError = null) }
            val account = runCatchingCancellable {
                if (forVipSlot) ncmClient.loginVipWithCookie(rawCookie)
                else ncmClient.loginWithCookie(rawCookie)
            }.getOrNull()
            _uiState.update { it.copy(ncmIsCheckingLogin = false) }
            if (account != null) {
                showToast(
                    if (forVipSlot) "已绑定 VIP 播放账号：${account.nickname}"
                    else "登录成功：${account.nickname}",
                )
                refreshNcmSession()
                onSuccess()
            } else {
                showToast("Cookie 无效或已过期")
            }
        }
    }

    fun logoutNcm() {
        PlaybackSessionHost.urlPrefetchCache.clear()
        stopNcmQrLogin()
        ncmClient.clearSession()
        _uiState.update {
            it.copy(
                ncmAccount = null,
                accountLikedSongIds = emptySet(),
                ncmDailySongs = emptyList(),
                ncmUserPlaylists = emptyList(),
                ncmSelectedPlaylist = null,
                ncmPlaylistTracks = emptyList(),
            )
        }
        syncHostSnapshot()
        showToast("已退出网易云账号")
        refreshNcmSession()
        if (_uiState.value.appUpdate.autoCheckOnStartup) {
            viewModelScope.launch {
                delay(2_500L)
                checkForAppUpdate(manual = false)
            }
        }
    }

    fun setNcmAudioQuality(quality: NcmAudioQuality) {
        PlaybackSessionHost.urlPrefetchCache.clear()
        prefs.edit().putString("ncm_quality", quality.level).apply()
        _uiState.update { it.copy(ncmAudioQuality = quality) }
        syncHostSnapshot()

        val currentTrack = _uiState.value.queue.currentTrack
        val songId = currentTrack?.ncmSongId
        if (songId == null || downloadStore.findLocalFile(songId) != null) {
            showToast("网易云音质已设为：${quality.label}")
            return
        }
        val savedPosMs = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.isPlaying
        showToast("正在切换音质至：${quality.label}...")
        ncmStreamJob?.cancel()
        ncmStreamJob = viewModelScope.launch {
            val res = runCatchingCancellable { ncmClient.getSongUrl(songId, quality) }.getOrNull()
            if (loadedTrackId != currentTrack.id) return@launch
            if (res == null || res.url.isBlank()) {
                showToast("切换音质失败，保持当前播放")
                return@launch
            }
            val metaBuilder = MediaMetadata.Builder()
                .setTitle(currentTrack.displayTitle)
                .setArtist(currentTrack.displayArtist)
                .setAlbumTitle(currentTrack.metadata.album.ifBlank { null })
                .setDisplayTitle(currentTrack.displayTitle)
                .setSubtitle(currentTrack.displayArtist)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            PlaybackSessionHost.getCachedArtworkForMedia(currentTrack.id)?.takeIf { it.isNotEmpty() }?.let { bytes ->
                metaBuilder.setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            }
            currentTrack.artworkUrl?.takeIf { it.isNotBlank() }?.let { url ->
                runCatching { Uri.parse(url) }.getOrNull()?.let { metaBuilder.setArtworkUri(it) }
            }
            val mediaItem = MediaItem.Builder()
                .setUri(res.url)
                .setMediaId(currentTrack.id)
                .setMediaMetadata(metaBuilder.build())
                .build()
            player.setMediaItem(mediaItem, savedPosMs)
            player.prepare()
            player.setPlaybackSpeed(_uiState.value.playbackSpeed)
            player.playWhenReady = wasPlaying
            if (wasPlaying) player.play()
            val enrichedMeta = currentTrack.metadata.copy(
                containerFormat = res.type.ifBlank { quality.level.uppercase() },
                bitrateBps = if (res.bitrateBps > 0L) res.bitrateBps else currentTrack.metadata.bitrateBps,
            )
            _uiState.update { st ->
                st.copy(
                    queue = st.queue.updateMetadata(currentTrack.id, enrichedMeta),
                    positionMs = savedPosMs,
                )
            }
            val kbpsText = if (res.bitrateBps > 0L) " · ${res.bitrateBps / 1000L}kbps" else ""
            showToast("已切换至 ${quality.label}$kbpsText")
        }
    }

    private fun rebuildSourceRegistry() {
        val scripts = _uiState.value.scriptSources
            .filter { it.enabled }
            .sortedBy { it.priority }
            .map { ScriptMusicSource(it, sandboxedScriptRunner) }
        sourceRegistry.setSources(listOf(NeteaseSource(ncmClient)) + scripts)
    }

    fun importScriptSourceFromUri(uri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val code = ctx.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: throw IllegalStateException("无法读取脚本文件")
                    require(code.isNotBlank()) { "脚本内容为空" }
                    val fileName = uri.lastPathSegment.orEmpty().substringAfterLast('/').ifBlank { "custom_source.js" }
                    val format = ScriptSourceSecurity.detectFormat(code)
                    val domains = ScriptSourceSecurity.extractDeclaredDomains(code)
                    ScriptSourceRecord(
                        id = "script_${UUID.randomUUID().toString().take(8)}",
                        name = fileName.substringBeforeLast('.').ifBlank { "脚本音源" },
                        format = format,
                        code = code,
                        sha256 = ScriptSourceSecurity.computeSha256(code),
                        allowedDomains = domains,
                        enabled = true,
                        priority = _uiState.value.scriptSources.size,
                    )
                }
            }
            res.onSuccess { record ->
                val next = _uiState.value.scriptSources + record
                scriptSourceStore.saveAll(next)
                _uiState.update { it.copy(scriptSources = next) }
                rebuildSourceRegistry()
                showToast("已导入脚本音源：${record.name}（${record.format.label}）")
            }.onFailure { err ->
                showToast("导入脚本失败：${err.message ?: "文件无效"}")
            }
        }
    }

    fun toggleScriptSource(id: String, enabled: Boolean) {
        val next = _uiState.value.scriptSources.map { if (it.id == id) it.copy(enabled = enabled) else it }
        scriptSourceStore.saveAll(next)
        _uiState.update { it.copy(scriptSources = next) }
        rebuildSourceRegistry()
    }

    fun moveScriptSourceUp(id: String) {
        val list = _uiState.value.scriptSources.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx <= 0) return
        val item = list.removeAt(idx)
        list.add(idx - 1, item)
        val reindexed = list.mapIndexed { i, r -> r.copy(priority = i) }
        scriptSourceStore.saveAll(reindexed)
        _uiState.update { it.copy(scriptSources = reindexed) }
        rebuildSourceRegistry()
    }

    fun removeScriptSource(id: String) {
        val next = _uiState.value.scriptSources.filterNot { it.id == id }.mapIndexed { i, r -> r.copy(priority = i) }
        scriptSourceStore.saveAll(next)
        _uiState.update { it.copy(scriptSources = next) }
        rebuildSourceRegistry()
        showToast("已移除脚本音源")
    }

    fun scanDeviceLocalLibrary() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val scanned = withContext(Dispatchers.IO) {
                LocalMediaScanner.scanMediaStoreAudio(ctx)
            }
            _uiState.update { state ->
                val synced = LocalMediaScanner.syncScannedLibrary(state.localLibrary, scanned)
                state.copy(localLibrary = synced)
            }
            showToast("已扫描到 ${scanned.size} 首本地音乐")
        }
    }

    fun handleIncomingAudioUri(uri: Uri) {
        importAudioUris(listOf(uri))
    }

    fun handleDeepLink(rawUrl: String?, onNavigateToNetease: () -> Unit = {}) {
        val parsed = parseNeteaseDeepLink(rawUrl) ?: return
        onNavigateToNetease()
        when (parsed) {
            is NeteaseDeepLink.Song -> {
                viewModelScope.launch {
                    val song = withContext(Dispatchers.IO) {
                        runCatching {
                            ncmClient.cloudSearch(parsed.id.toString(), limit = 5)
                                .firstOrNull { it.id == parsed.id }
                        }.getOrNull()
                    }
                    if (song != null) {
                        playNcmSong(song)
                    } else {
                        showToast("已识别网易云单曲 #${parsed.id}")
                    }
                }
            }
            is NeteaseDeepLink.Playlist -> {
                openNcmPlaylist(
                    NcmPlaylist(
                        id = parsed.id,
                        name = "歌单 #${parsed.id}",
                        coverUrl = "",
                        trackCount = 0,
                        creatorName = "",
                    ),
                )
            }
            is NeteaseDeepLink.Album -> openNcmAlbum(parsed.id)
            is NeteaseDeepLink.Artist -> openNcmArtist(parsed.id)
        }
    }

    fun setNcmServerConfig(
        useExternal: Boolean,
        serverUrl: String,
        trustLan: Boolean = _uiState.value.ncmTrustLanServer,
    ) {
        val result = ncmClient.updateServerConfig(useExternal, serverUrl, trustLan)
        if (result.isFailure) {
            val msg = result.exceptionOrNull()?.message ?: "自建服务器地址无效"
            showToast(msg)
            return
        }
        _uiState.update {
            it.copy(
                ncmUseExternalServer = ncmClient.useExternalServer,
                ncmServerUrl = ncmClient.serverBaseUrl,
                ncmTrustLanServer = ncmClient.trustLanServer,
            )
        }
        showToast(
            if (ncmClient.useExternalServer) "已切换至自建 ncm-server"
            else "已切换至内置 ncm-api-rs 直连模式",
        )
        refreshNcmSession()
    }

    fun setNcmTrustLanServer(trustLan: Boolean) {
        ncmClient.updateServerConfig(
            useExternal = false,
            baseUrl = ncmClient.serverBaseUrl,
            trustLan = trustLan,
        )
        _uiState.update {
            it.copy(
                ncmTrustLanServer = trustLan,
                ncmUseExternalServer = if (trustLan) it.ncmUseExternalServer else false,
            )
        }
        showToast(
            if (trustLan) "已允许局域网 HTTPS 自建服务器"
            else "已关闭局域网自建服务器信任",
        )
    }

    fun dismissFirstLaunchMigrationPrompt() {
        DataMigrationBackupManager.markFirstLaunchPromptHandled(getApplication())
        _uiState.update { it.copy(showFirstLaunchMigrationPrompt = false) }
    }

    fun exportMigrationBackupToUri(destUri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val zipRes = DataMigrationBackupManager.exportBackupZip(ctx, ncmClient)
            zipRes.onSuccess { zipFile ->
                val copyRes = DataMigrationBackupManager.copyFileToUri(ctx, zipFile, destUri)
                copyRes.onSuccess {
                    showToast("迁移备份已导出（含登录态、歌单、统计、队列与已下载歌曲副本）")
                }.onFailure { err ->
                    CrashLogStore.recordError("Migration", "写入备份文件失败", err)
                    showToast("导出失败：${err.message ?: "无法写入目标文件"}")
                }
            }.onFailure { err ->
                CrashLogStore.recordError("Migration", "打包迁移备份失败", err)
                showToast("导出失败：${err.message ?: "打包异常"}")
            }
        }
    }

    fun shareMigrationBackup(context: Context) {
        viewModelScope.launch {
            val zipRes = DataMigrationBackupManager.exportBackupZip(context, ncmClient)
            zipRes.onSuccess { zipFile ->
                runCatching {
                    val uri = androidx.core.content.FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        zipFile,
                    )
                    val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "application/zip"
                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(android.content.Intent.createChooser(sendIntent, "导出 FluentLyric 迁移备份"))
                }.onFailure { err ->
                    CrashLogStore.recordError("Migration", "分享迁移备份失败", err)
                    showToast("无法拉起分享：${err.message ?: "请改用保存备份文件"}")
                }
            }.onFailure { err ->
                CrashLogStore.recordError("Migration", "生成迁移备份失败", err)
                showToast("导出失败：${err.message ?: "打包异常"}")
            }
        }
    }

    fun importMigrationBackupFromUri(sourceUri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val res = DataMigrationBackupManager.importBackupFromUri(ctx, sourceUri, ncmClient)
            res.onSuccess { summary ->
                _uiState.update {
                    it.copy(
                        showFirstLaunchMigrationPrompt = false,
                        localFavorites = localAccountStore.loadFavorites(),
                        localHistory = localAccountStore.loadHistory(),
                        listeningStats = listeningStatsStore.loadSnapshot(),
                        downloadedSongs = downloadStore.loadCompleted(),
                        sharedVipMode = ncmClient.sharedVipMode,
                        ncmUseExternalServer = ncmClient.useExternalServer,
                        ncmServerUrl = ncmClient.serverBaseUrl,
                        ncmTrustLanServer = ncmClient.trustLanServer,
                        storageUsage = downloadStore.computeStorageUsage(lyricRepo.cacheDirectory(), lyricRepo.cacheCount()),
                    )
                }
                if (summary.restoredQueue) {
                    playbackStateStore.load()?.let { saved ->
                        val restoredQueue = saved.toQueueState()
                        pendingRestorePositionMs = saved.positionMs.takeIf { it > 1_000L }
                        _uiState.update {
                            it.copy(
                                queue = restoredQueue,
                                positionMs = saved.positionMs,
                                durationMs = saved.durationMs,
                                playbackSpeed = saved.playbackSpeed,
                            )
                        }
                    }
                }
                refreshNcmSession()
                showToast("已恢复迁移备份（含 ${summary.copiedAudioFiles} 首本地下载歌曲）")
            }.onFailure { err ->
                CrashLogStore.recordError("Migration", "导入迁移备份失败", err)
                showToast("导入失败：${err.message ?: "备份文件无效"}")
            }
        }
    }

    fun copyText(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        showToast("已复制 $label")
    }

    private fun refreshTrackMetadataAndLyrics(track: TrackItem) {
        val ctx = getApplication<Application>()
        metadataJob?.cancel()
        lyricJob?.cancel()
        metadataJob = viewModelScope.launch {
            val meta = withContext(Dispatchers.IO) {
                if (track.isDemo) {
                    AudioTagReader.readFromAsset(
                        context = ctx,
                        assetName = "demo_song.wav",
                        title = ctx.getString(R.string.demo_title),
                        artist = ctx.getString(R.string.demo_artist),
                        album = ctx.getString(R.string.demo_album),
                    )
                } else {
                    runCatching { AudioTagReader.readFromUri(ctx, Uri.parse(track.uriString)) }
                        .getOrDefault(track.metadata)
                }
            }
            val updatedTrack = track.copy(metadata = meta)
            _uiState.update { state ->
                state.copy(
                    queue = state.queue.updateMetadata(track.id, meta),
                    durationMs = if (meta.durationMs > 0L) meta.durationMs else state.durationMs,
                )
            }
            updateActiveArtworkAndLyrics(updatedTrack)
        }
    }

    private fun updateActiveArtworkAndLyrics(track: TrackItem) {
        val ctx = getApplication<Application>()
        val meta = track.metadata
        lyricJob?.cancel()
        lyricJob = viewModelScope.launch {
            val (bmp, seed) = withContext(Dispatchers.Default) {
                val decoded = meta.artworkBytes?.let { bytes ->
                    runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
                }
                val color = decoded?.let { extractSeedColor(it) }
                decoded to color
            }
            _uiState.update { it.copy(artworkBitmap = bmp, artworkSeedColor = seed) }
            if (loadedTrackId == track.id) {
                val notifBytes = withContext(Dispatchers.Default) {
                    PlaybackSessionHost.compressArtworkForNotification(bmp)
                }
                if (loadedTrackId == track.id) {
                    PlaybackSessionHost.updateCurrentMediaMetadata(
                        mediaId = track.id,
                        title = track.displayTitle,
                        artist = track.displayArtist,
                        album = meta.album,
                        artworkBytes = notifBytes,
                        artworkUri = null,
                    )
                }
            }

            when {
                track.isDemo -> {
                    val ttml = withContext(Dispatchers.IO) {
                        ctx.assets.open("demo_lyrics.ttml").bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
                    }
                    applyRawLyric(RawLyricSourceData("演示曲目", ttml, fallbackDurationMs = meta.durationMs))
                }
                !meta.embeddedLyrics.isNullOrBlank() -> {
                    applyRawLyric(
                        RawLyricSourceData(
                            sourcePrefix = meta.embeddedLyricsSource ?: "内嵌歌词",
                            primaryText = meta.embeddedLyrics,
                            fallbackDurationMs = meta.durationMs,
                        ),
                    )
                }
                meta.embeddedSyncedLines.isNotEmpty() -> {
                    applyRawLyric(
                        RawLyricSourceData(
                            sourcePrefix = meta.embeddedLyricsSource ?: "ID3v2 SYLT",
                            primaryText = "",
                            syltEntries = meta.embeddedSyncedLines,
                            fallbackDurationMs = meta.durationMs,
                        ),
                    )
                }
                else -> {
                    val sidecarFile = withContext(Dispatchers.IO) {
                        LocalMediaScanner.findSidecarLyricFile(track.localFilePath)
                    }
                    if (sidecarFile != null) {
                        val decoded = withContext(Dispatchers.IO) {
                            runCatching { LyricFileDecoder.decodeLyricBytes(sidecarFile.readBytes()) }.getOrNull()
                        }
                        if (!decoded.isNullOrBlank()) {
                            val label = "同目录 ${sidecarFile.extension.uppercase()}"
                            applyRawLyric(RawLyricSourceData(label, decoded, fallbackDurationMs = meta.durationMs))
                            return@launch
                        }
                    }
                    val cached = if (_uiState.value.incognitoMode) null else withContext(Dispatchers.IO) { lyricRepo.readCache(meta) }
                    if (cached != null) {
                        applyCachedOnlineLyric(cached, meta.durationMs)
                        return@launch
                    }
                    currentRawLyric = null
                    lyricsView?.setSong(null)
                    _uiState.update {
                        it.copy(
                            preparedLyric = null,
                            protectedPhrases = emptySet(),
                            lyricVersion = it.lyricVersion + 1,
                            lyricSourceLabel = if (it.autoFetchOnlineLyrics) "正在匹配在线歌词..." else "暂无歌词",
                        )
                    }
                    if (_uiState.value.autoFetchOnlineLyrics) {
                        val matched = lyricRepo.autoMatchBest(meta)
                        if (loadedTrackId != track.id) return@launch
                        if (matched != null) {
                            _uiState.update { it.copy(onlineLyricCacheCount = lyricRepo.cacheCount()) }
                            applyCachedOnlineLyric(matched, meta.durationMs)
                        } else {
                            _uiState.update { it.copy(lyricSourceLabel = "未找到匹配歌词") }
                        }
                    }
                }
            }
        }
    }

    private fun applyCachedOnlineLyric(
        cached: CachedOnlineLyric,
        fallbackDurationMs: Long,
        expectedTrackId: String? = loadedTrackId,
    ) {
        if (cached.primaryText.contains(Regex("""\[\d+,\d+]\(\d+,\d+,"""))) {
            lyricJob?.cancel()
            lyricJob = viewModelScope.launch {
                val parsed = withContext(Dispatchers.Default) {
                    NcmYrcParser.parseToLyricSong(
                        yrcText = cached.primaryText,
                        translationLrc = cached.translationText,
                        romanizationLrc = cached.romanizationText,
                    )
                }
                if (expectedTrackId != null && loadedTrackId != expectedTrackId) return@launch
                if (parsed != null) {
                    val phrases = if (_uiState.value.enableCjkSemanticLayout) {
                        CjkSemanticLayout.extractProtectedPhrases(parsed)
                    } else emptySet()
                    val prepared = withContext(Dispatchers.Default) { NativeLyricsView.prepareSong(parsed) }
                    if (expectedTrackId != null && loadedTrackId != expectedTrackId) return@launch
                    currentRawLyric = RawLyricSourceData(
                        sourcePrefix = cached.sourceLabel,
                        primaryText = cached.primaryText,
                        translationText = cached.translationText,
                        romanizationText = cached.romanizationText,
                        fallbackDurationMs = fallbackDurationMs,
                    )
                    _uiState.update {
                        it.copy(
                            preparedLyric = prepared,
                            protectedPhrases = phrases,
                            lyricVersion = it.lyricVersion + 1,
                            lyricSourceLabel = cached.sourceLabel,
                        )
                    }
                    return@launch
                }
                applyRawLyric(
                    RawLyricSourceData(
                        sourcePrefix = cached.sourceLabel,
                        primaryText = cached.primaryText,
                        translationText = cached.translationText,
                        romanizationText = cached.romanizationText,
                        fallbackDurationMs = fallbackDurationMs,
                    ),
                    expectedTrackId = expectedTrackId,
                )
            }
            return
        }
        applyRawLyric(
            RawLyricSourceData(
                sourcePrefix = cached.sourceLabel,
                primaryText = cached.primaryText,
                translationText = cached.translationText,
                romanizationText = cached.romanizationText,
                fallbackDurationMs = fallbackDurationMs,
            ),
            expectedTrackId = expectedTrackId,
        )
    }

    private fun applyRawLyric(
        raw: RawLyricSourceData,
        expectedTrackId: String? = loadedTrackId,
    ) {
        currentRawLyric = raw
        val snapshot = _uiState.value
        lyricJob?.cancel()
        lyricJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                val (parsedSong, parsedFormat) = if (raw.syltEntries.isNotEmpty()) {
                    LyricDocumentLoader.fromSylt(raw.syltEntries, raw.fallbackDurationMs)
                } else {
                    LyricDocumentLoader.parse(
                        rawText = raw.primaryText,
                        preferredLanguage = "zh-Hans",
                        fallbackDurationMs = raw.fallbackDurationMs,
                        translationText = raw.translationText,
                        romanizationText = raw.romanizationText,
                    )
                }
                if (parsedSong.lines.isEmpty()) return@withContext null

                // Step A: Folia pseudo-word timing for line-level lyrics
                var processedSong = parsedSong
                var displayFormat = parsedFormat
                if (snapshot.enablePseudoWord && processedSong.timing == "Line") {
                    processedSong = PseudoWordTiming.applyPseudoWordTiming(
                        processedSong,
                        PseudoWordOptions(granularity = snapshot.pseudoWordGranularity),
                    )
                    displayFormat = LyricsFormat.LRC_PSEUDO_WORD
                }

                // Step B: Folia sticky punctuation / English contraction grouping & CJK phrase protection
                val protected = if (snapshot.enableCjkSemanticLayout) {
                    processedSong = CjkSemanticLayout.applyStickyPunctuation(processedSong)
                    CjkSemanticLayout.extractProtectedPhrases(processedSong)
                } else {
                    emptySet()
                }

                val prepared = NativeLyricsView.prepareSong(processedSong)
                Triple(prepared, protected, "${raw.sourcePrefix} · ${displayFormat.displayName}")
            }

            if (expectedTrackId != null && loadedTrackId != expectedTrackId) return@launch

            if (result == null) {
                lyricsView?.setSong(null)
                _uiState.update {
                    it.copy(
                        preparedLyric = null,
                        protectedPhrases = emptySet(),
                        lyricVersion = it.lyricVersion + 1,
                        lyricSourceLabel = "${raw.sourcePrefix} · 无有效歌词行",
                    )
                }
                return@launch
            }

            val (prepared, phrases, label) = result
            lyricsView?.setProtectedPhrases(phrases)
            lyricsView?.setPreparedSong(prepared, player.currentPosition.coerceAtLeast(0L), player.isPlaying)
            _uiState.update {
                it.copy(
                    preparedLyric = prepared,
                    protectedPhrases = phrases,
                    lyricVersion = it.lyricVersion + 1,
                    lyricSourceLabel = label,
                )
            }
        }
    }

    private fun enrichCurrentTrackFromExoTracks(tracks: Tracks) {
        val current = _uiState.value.queue.currentTrack ?: return
        for (group in tracks.groups) {
            if (group.type == C.TRACK_TYPE_AUDIO && group.length > 0) {
                val fmt = group.getTrackFormat(0)
                val old = current.metadata
                val updated = old.copy(
                    sampleRateHz = if (old.sampleRateHz > 0) old.sampleRateHz else fmt.sampleRate.takeIf { it > 0 } ?: 0,
                    channelCount = if (old.channelCount > 0) old.channelCount else fmt.channelCount.takeIf { it > 0 } ?: 0,
                    bitrateBps = if (old.bitrateBps > 0L) old.bitrateBps else fmt.bitrate.takeIf { it > 0 }?.toLong() ?: 0L,
                    codec = old.codec.ifBlank { fmt.sampleMimeType.orEmpty() },
                )
                _uiState.update { it.copy(queue = it.queue.updateMetadata(current.id, updated)) }
                break
            }
        }
    }

    private fun confirmPendingSeekIfAny() {
        val target = pendingSeekTargetMs ?: return
        pendingSeekTargetMs = null
        lyricsView?.confirmSeek(player.currentPosition.coerceAtLeast(0L), player.isPlaying, requestedPositionMs = target)
    }

    private fun startTicker() {
        tickerJob?.cancel()
        lastTickerWallMs = System.currentTimeMillis()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                val elapsedWall = (now - lastTickerWallMs).coerceIn(0L, 1_500L)
                lastTickerWallMs = now

                // Sleep timer remaining is now driven monotonically by PlaybackSessionHost (AlarmManager + elapsedRealtime)

                // Listening stats accumulation
                val activeTrack = _uiState.value.queue.currentTrack
                if (player.isPlaying && activeTrack != null && !_uiState.value.incognitoMode && elapsedWall > 0L) {
                    listeningStatsStore.recordListenTick(activeTrack, elapsedWall)
                    if (now - lastStatsPersistMs >= 8_000L) {
                        lastStatsPersistMs = now
                        listeningStatsStore.persist()
                        _uiState.update { it.copy(listeningStats = listeningStatsStore.loadSnapshot()) }
                    }
                }

                if (!isDraggingSeek) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: _uiState.value.durationMs
                    if (pos != _uiState.value.positionMs || dur != _uiState.value.durationMs) {
                        _uiState.update { it.copy(positionMs = pos, durationMs = dur) }
                    }
                    if (player.isPlaying && dur > 0L && (dur - pos) in 1L..35_000L) {
                        prefetchNextTrackIfNeeded()
                    }
                    if (player.isPlaying && now - lastProgressPersistMs >= 5_000L) {
                        persistPlaybackProgressNow()
                    }
                }
                delay(120L)
            }
        }
    }

    private fun extractSeedColor(bitmap: Bitmap): Color {
        val scaled = Bitmap.createScaledBitmap(bitmap, 16, 16, true)
        var r = 0L
        var g = 0L
        var b = 0L
        var count = 0
        for (y in 0 until scaled.height) {
            for (x in 0 until scaled.width) {
                val c = scaled.getPixel(x, y)
                r += AndroidColor.red(c)
                g += AndroidColor.green(c)
                b += AndroidColor.blue(c)
                count++
            }
        }
        if (scaled !== bitmap) scaled.recycle()
        if (count == 0) return Color(0xFF9E2B6E)
        val hsv = FloatArray(3)
        AndroidColor.RGBToHSV((r / count).toInt(), (g / count).toInt(), (b / count).toInt(), hsv)
        hsv[1] = hsv[1].coerceIn(0.38f, 0.85f)
        hsv[2] = hsv[2].coerceIn(0.45f, 0.85f)
        return Color(AndroidColor.HSVToColor(hsv))
    }

    fun checkForAppUpdate(manual: Boolean) {
        val current = _uiState.value.appUpdate
        if (current.status == UpdateStatus.CHECKING || current.status == UpdateStatus.DOWNLOADING) {
            if (manual) showToast("正在检查或下载更新，请稍候")
            return
        }
        updateCheckJob?.cancel()
        updateCheckJob = viewModelScope.launch {
            _uiState.update { st ->
                st.copy(
                    appUpdate = st.appUpdate.copy(
                        status = UpdateStatus.CHECKING,
                        errorMessage = null,
                    ),
                )
            }
            val result = GitHubUpdateManager.fetchLatestRelease(current.githubRepo)
            result.onSuccess { release ->
                val hasNew = GitHubUpdateManager.compareSemVer(
                    remoteVersion = release.versionName,
                    localVersion = BuildConfig.VERSION_NAME,
                ) > 0
                val now = System.currentTimeMillis()
                _uiState.update { st ->
                    val shouldOpen = hasNew && (manual || release.tagName != st.appUpdate.skippedVersionTag)
                    st.copy(
                        appUpdate = st.appUpdate.copy(
                            status = if (hasNew) UpdateStatus.UPDATE_AVAILABLE else UpdateStatus.UP_TO_DATE,
                            latestRelease = release,
                            downloadedApkPath = null,
                            downloadProgress = 0f,
                            downloadedBytes = 0L,
                            totalBytes = release.apkSizeBytes,
                            errorMessage = null,
                            lastCheckedAtMs = now,
                            showUpdateDialog = shouldOpen || st.appUpdate.showUpdateDialog,
                        ),
                    )
                }
                if (manual && !hasNew) {
                    showToast("当前已是最新版本 v${BuildConfig.VERSION_NAME}")
                }
            }.onFailure { err ->
                val msg = err.message ?: "检查更新失败"
                CrashLogStore.recordError("Update", "检查 GitHub 更新失败: $msg", err)
                _uiState.update { st ->
                    st.copy(
                        appUpdate = st.appUpdate.copy(
                            status = if (manual) UpdateStatus.ERROR else UpdateStatus.IDLE,
                            errorMessage = if (manual) msg else null,
                            lastCheckedAtMs = System.currentTimeMillis(),
                        ),
                    )
                }
                if (manual) showToast(msg)
            }
        }
    }

    fun downloadLatestUpdate() {
        val current = _uiState.value.appUpdate
        val release = current.latestRelease ?: return
        val rawUrl = release.apkDownloadUrl ?: run {
            showToast("该版本未附带 APK 安装包，请打开浏览器查看")
            return
        }
        val finalUrl = try {
            GitHubUpdateManager.buildDownloadUrl(
                rawUrl = rawUrl,
                mirrorPreset = current.mirrorPreset,
                customPrefix = current.customMirrorPrefix,
            )
        } catch (e: IllegalArgumentException) {
            val msg = e.message ?: "镜像地址无效，必须使用 https:// 前缀"
            _uiState.update { st ->
                st.copy(
                    appUpdate = st.appUpdate.copy(
                        status = UpdateStatus.ERROR,
                        errorMessage = msg,
                        showUpdateDialog = true,
                    ),
                )
            }
            showToast(msg)
            return
        }
        val fileName = release.apkName ?: "FluentLyric-${release.tagName}.apk"
        val expectedSha = GitHubUpdateManager.extractExpectedSha256(release.body, release.apkName)
        val extraHosts = if (current.mirrorPreset == GitHubMirrorPreset.CUSTOM) {
            setOfNotNull(GitHubUpdateManager.extractHost(current.customMirrorPrefix))
        } else emptySet()

        updateDownloadJob?.cancel()
        updateDownloadJob = viewModelScope.launch {
            _uiState.update { st ->
                st.copy(
                    appUpdate = st.appUpdate.copy(
                        status = UpdateStatus.DOWNLOADING,
                        downloadProgress = 0f,
                        downloadedBytes = 0L,
                        totalBytes = release.apkSizeBytes,
                        errorMessage = null,
                        showUpdateDialog = true,
                    ),
                )
            }
            val result = GitHubUpdateManager.downloadApk(
                context = getApplication(),
                downloadUrl = finalUrl,
                fileName = fileName,
                expectedSize = release.apkSizeBytes,
                expectedSha256 = expectedSha,
                extraAllowedHosts = extraHosts,
            ) { downloaded, total ->
                val progress = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                _uiState.update { st ->
                    st.copy(
                        appUpdate = st.appUpdate.copy(
                            downloadedBytes = downloaded,
                            totalBytes = total,
                            downloadProgress = progress,
                        ),
                    )
                }
            }
            result.onSuccess { file ->
                _uiState.update { st ->
                    st.copy(
                        appUpdate = st.appUpdate.copy(
                            status = UpdateStatus.READY_TO_INSTALL,
                            downloadedApkPath = file.absolutePath,
                            downloadProgress = 1f,
                            errorMessage = null,
                            showUpdateDialog = true,
                        ),
                    )
                }
                showToast("安装包下载完成，点击立即安装")
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) {
                    _uiState.update { st ->
                        st.copy(
                            appUpdate = st.appUpdate.copy(
                                status = UpdateStatus.UPDATE_AVAILABLE,
                                downloadProgress = 0f,
                                downloadedBytes = 0L,
                                errorMessage = null,
                            ),
                        )
                    }
                    throw err
                }
                val msg = err.message ?: "下载更新失败"
                CrashLogStore.recordError("Update", "下载更新包失败: $msg", err)
                _uiState.update { st ->
                    st.copy(
                        appUpdate = st.appUpdate.copy(
                            status = UpdateStatus.ERROR,
                            errorMessage = msg,
                            showUpdateDialog = true,
                        ),
                    )
                }
                showToast(msg)
            }
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _uiState.update { st ->
            st.copy(
                appUpdate = st.appUpdate.copy(
                    status = if (st.appUpdate.latestRelease != null) UpdateStatus.UPDATE_AVAILABLE else UpdateStatus.IDLE,
                    downloadProgress = 0f,
                    downloadedBytes = 0L,
                    errorMessage = null,
                ),
            )
        }
        showToast("已取消下载")
    }

    fun installDownloadedUpdate(context: Context) {
        val path = _uiState.value.appUpdate.downloadedApkPath ?: run {
            showToast("未找到已下载的安装包")
            return
        }
        when (ApkUpdateInstaller.launchApkInstall(context, path)) {
            InstallLaunchResult.LAUNCHED -> Unit
            InstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION ->
                showToast("请开启“允许安装未知应用”后返回再次点击安装")
            InstallLaunchResult.SIGNATURE_MISMATCH -> {
                _uiState.update { st ->
                    st.copy(
                        appUpdate = st.appUpdate.copy(
                            showUpdateDialog = false,
                            showSignatureMismatchDialog = true,
                        ),
                    )
                }
            }
            InstallLaunchResult.FILE_MISSING -> {
                _uiState.update { st ->
                    st.copy(
                        appUpdate = st.appUpdate.copy(
                            status = UpdateStatus.UPDATE_AVAILABLE,
                            downloadedApkPath = null,
                        ),
                    )
                }
                showToast("安装包已失效，请重新下载")
            }
            InstallLaunchResult.FAILED -> showToast("无法拉起系统安装器，请尝试浏览器下载")
        }
    }

    fun dismissSignatureMismatchDialog() {
        _uiState.update { st ->
            st.copy(appUpdate = st.appUpdate.copy(showSignatureMismatchDialog = false))
        }
    }

    fun openUpdateDialog() {
        _uiState.update { st ->
            st.copy(appUpdate = st.appUpdate.copy(showUpdateDialog = true))
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { st ->
            st.copy(appUpdate = st.appUpdate.copy(showUpdateDialog = false))
        }
    }

    fun skipUpdateVersion(tag: String) {
        prefs.edit().putString("update_skipped_tag", tag).apply()
        _uiState.update { st ->
            st.copy(
                appUpdate = st.appUpdate.copy(
                    skippedVersionTag = tag,
                    showUpdateDialog = false,
                ),
            )
        }
        showToast("已忽略 $tag 的自动提示")
    }

    fun setUpdateAutoCheck(enabled: Boolean) {
        prefs.edit().putBoolean("update_auto_check", enabled).apply()
        _uiState.update { st ->
            st.copy(appUpdate = st.appUpdate.copy(autoCheckOnStartup = enabled))
        }
    }

    fun setUpdateGitHubRepo(rawInput: String) {
        val normalized = GitHubUpdateManager.normalizeGitHubRepo(rawInput)
        if (normalized == null) {
            showToast("仓库格式无效，请输入 owner/repo 或 GitHub 仓库链接")
            return
        }
        prefs.edit().putString("update_github_repo", normalized).apply()
        _uiState.update { st ->
            st.copy(
                appUpdate = st.appUpdate.copy(
                    githubRepo = normalized,
                    status = UpdateStatus.IDLE,
                    errorMessage = null,
                ),
            )
        }
        showToast("更新源已设置为 $normalized")
    }

    fun resetUpdateGitHubRepo() {
        prefs.edit().putString("update_github_repo", BuildConfig.GITHUB_REPO).apply()
        _uiState.update { st ->
            st.copy(
                appUpdate = st.appUpdate.copy(
                    githubRepo = BuildConfig.GITHUB_REPO,
                    status = UpdateStatus.IDLE,
                    errorMessage = null,
                ),
            )
        }
        showToast("已恢复默认更新源 ${BuildConfig.GITHUB_REPO}")
    }

    fun setUpdateMirrorPreset(preset: GitHubMirrorPreset) {
        prefs.edit().putString("update_mirror_preset", preset.id).apply()
        _uiState.update { st ->
            st.copy(appUpdate = st.appUpdate.copy(mirrorPreset = preset))
        }
    }

    fun setUpdateCustomMirror(prefix: String) {
        val cleaned = prefix.trim()
        prefs.edit().putString("update_custom_mirror", cleaned).apply()
        _uiState.update { st ->
            st.copy(appUpdate = st.appUpdate.copy(customMirrorPrefix = cleaned))
        }
        showToast(if (cleaned.isEmpty()) "已清空自定义加速前缀" else "已保存自定义加速前缀")
    }

    override fun onCleared() {
        tickerJob?.cancel()
        metadataJob?.cancel()
        lyricJob?.cancel()
        importJob?.cancel()
        searchJob?.cancel()
        if (!PlaybackSessionHost.isTransitioning) {
            ncmStreamJob?.cancel()
        }
        ncmSearchJob?.cancel()
        ncmFeedJob?.cancel()
        ncmQrPollJob?.cancel()
        ncmSmsCooldownJob?.cancel()
        PlaybackSessionHost.onAudioPipelineStatusChanged = null
        updateCheckJob?.cancel()
        updateDownloadJob?.cancel()
        adjacentArtJob?.cancel()
        ncmDetailJob?.cancel()
        commentsJob?.cancel()
        wikiJob?.cancel()
        downloadJobs.values.forEach { it.cancel() }
        downloadJobs.clear()
        listeningStatsStore.persist()
        lyricsView?.playbackPositionReader = null
        lyricsView?.onSeek = null
        lyricsView?.onLyricLongPress = null
        lyricsView = null
        player.removeListener(playerListener)
        syncHostSnapshot()
        persistPlaybackProgressNow()
        PlaybackSessionHost.onTrackEnded = null
        PlaybackSessionHost.onSkipNext = null
        PlaybackSessionHost.onSkipPrevious = null
        PlaybackSessionHost.onExternalQueueChanged = null
        PlaybackSessionHost.onSleepTimerChanged = null
        PlaybackSessionHost.onSleepTimerTriggered = null
        PlaybackSessionHost.hasQueueNavigation = { PlaybackSessionHost.syncedQueue.items.size > 1 }
        super.onCleared()
    }
}

fun formatTime(ms: Long): String {
    val totalSec = ms.coerceAtLeast(0L) / 1000L
    return String.format(Locale.US, "%02d:%02d", totalSec / 60L, totalSec % 60L)
}

fun formatFileSize(bytes: Long): String = when {
    bytes <= 0L -> "-"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
}
