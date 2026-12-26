package io.github.zennmn.fluentplayer.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.ui.text.font.FontFamily
import io.github.zennmn.fluentplayer.CrashSafeModeActivity
import io.github.zennmn.fluentplayer.core.CrashLogStore
import io.github.zennmn.fluentplayer.ui.components.FluentBottomSheet
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.zennmn.fluentplayer.BuildConfig
import io.github.zennmn.fluentplayer.PlayerUiState
import io.github.zennmn.fluentplayer.PlayerViewModel
import io.github.zennmn.fluentplayer.formatFileSize
import io.github.zennmn.fluentplayer.formatTime
import io.github.zennmn.fluentplayer.core.AppStartDestination
import io.github.zennmn.fluentplayer.core.PseudoWordGranularity
import io.github.zennmn.fluentplayer.core.ncm.NcmAudioQuality
import io.github.zennmn.fluentplayer.core.update.ApkUpdateInstaller
import io.github.zennmn.fluentplayer.core.update.GitHubMirrorPreset
import io.github.zennmn.fluentplayer.core.update.UpdateStatus
import io.github.zennmn.fluentplayer.service.AudioOutputPipeline
import io.github.zennmn.fluentplayer.ui.components.BlurPipeline
import io.github.zennmn.fluentplayer.ui.components.CardRevealOrigin
import io.github.zennmn.fluentplayer.ui.components.FLUENT_HERO_COLLAPSE_TRAVEL_DP
import io.github.zennmn.fluentplayer.ui.components.FluentAboutPageContent
import io.github.zennmn.fluentplayer.ui.components.conditionalHazeSource
import io.github.zennmn.fluentplayer.ui.components.FluentAccentButton
import io.github.zennmn.fluentplayer.ui.components.FluentBadge
import io.github.zennmn.fluentplayer.ui.components.FluentCard
import io.github.zennmn.fluentplayer.ui.components.FluentCollapsingHeroHeader
import io.github.zennmn.fluentplayer.ui.components.FluentComboBox
import io.github.zennmn.fluentplayer.ui.components.FluentComboOption
import io.github.zennmn.fluentplayer.ui.components.FluentDivider
import io.github.zennmn.fluentplayer.ui.components.FluentExpanderRow
import io.github.zennmn.fluentplayer.ui.components.FluentIcon
import io.github.zennmn.fluentplayer.ui.components.FluentInfoBar
import io.github.zennmn.fluentplayer.ui.components.FluentPivotTabs
import io.github.zennmn.fluentplayer.ui.components.FluentSectionHeader
import io.github.zennmn.fluentplayer.ui.components.FluentSettingsExpander
import io.github.zennmn.fluentplayer.ui.components.FluentSlider
import io.github.zennmn.fluentplayer.ui.components.FluentStandardButton
import io.github.zennmn.fluentplayer.ui.components.FluentSubtleIconButton
import io.github.zennmn.fluentplayer.ui.components.FluentText
import io.github.zennmn.fluentplayer.ui.components.FluentTextField
import io.github.zennmn.fluentplayer.ui.components.FluentToggleSwitch
import io.github.zennmn.fluentplayer.ui.components.FluentWinUiToggleSwitch
import io.github.zennmn.fluentplayer.ui.components.HeroBannerMode
import io.github.zennmn.fluentplayer.ui.components.LocalMotionCurvePreset
import io.github.zennmn.fluentplayer.ui.components.MotionCurvePreset
import io.github.zennmn.fluentplayer.ui.components.PlayerBackgroundConfig
import io.github.zennmn.fluentplayer.ui.components.PlayerBackgroundMode
import io.github.zennmn.fluentplayer.ui.components.PlayerControlsStyle
import io.github.zennmn.fluentplayer.ui.components.PlayerLayoutStyle
import io.github.zennmn.fluentplayer.ui.components.fluentDrillTransition
import io.github.zennmn.fluentplayer.ui.components.profile
import io.github.zennmn.fluentplayer.ui.components.rememberFluentHeroCollapseState
import io.github.zennmn.fluentplayer.ui.theme.FluentAccentPresets
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import io.github.zennmn.fluentplayer.ui.theme.LocalFluentWindowInfo
import io.github.zennmn.lyrickt.LyricBlendMode
import java.util.Locale

enum class SettingsCategory(
    val id: String,
    val title: String,
    val subtitle: String,
) {
    APPEARANCE("appearance", "外观与排版", "主题、Mica、亚克力、播放页样式与动画曲线"),
    LYRICS("lyrics", "歌词渲染与交互", "字号、行距、对齐、偏移、在线源与逐字引擎"),
    VIPER_DSP("viper", "ViPER4Android 调音", "10段均衡器、低音/清晰度、环绕声与电子管"),
    NETEASE("netease", "网易云与账户", "主账号、共享 VIP、在线音质、服务器与无痕"),
    PLAYBACK("playback", "播放与存储", "保存播放进度、歌词缓存与本地历史"),
    ABOUT("about", "关于与更新", "v${BuildConfig.VERSION_NAME} · GitHub 更新与开源信息"),
}

@Composable
fun SettingsScreen(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    selectedCategory: SettingsCategory?,
    onSelectCategory: (SettingsCategory?) -> Unit,
    bottomInsetPadding: PaddingValues,
    onOpenCustomizeButtons: () -> Unit,
    onOpenNcmLogin: () -> Unit,
    onOpenVipLogin: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},
    onOpenListeningStats: () -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onImportScriptSource: () -> Unit = {},
    onPickHeroImage: () -> Unit = {},
    heroBannerBitmap: android.graphics.Bitmap? = null,
    onOpenDrawer: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    val windowInfo = LocalFluentWindowInfo.current
    val curvePreset = LocalMotionCurvePreset.current
    val hPad = if (windowInfo.isWide) 20.dp else 16.dp
    val bottomPad = bottomInsetPadding.calculateBottomPadding() + 18.dp

    if (windowInfo.twoColumnSettings) {
        // Windows 11 split-pane two-level Settings
        val activeCategory = selectedCategory ?: SettingsCategory.APPEARANCE
        Row(
            modifier = modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                .padding(horizontal = hPad),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .width(292.dp)
                    .fillMaxHeight(),
            ) {
                Spacer(Modifier.height(if (windowInfo.isShortHeight) 8.dp else 14.dp))
                FluentText(
                    text = "设置",
                    style = if (windowInfo.isShortHeight) FluentTheme.typography.titleLarge else FluentTheme.typography.display,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = bottomPad),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(SettingsCategory.entries, key = { it.id }) { cat ->
                        SettingsCategoryRow(
                            category = cat,
                            state = state,
                            selected = cat == activeCategory,
                            onClick = { onSelectCategory(cat) },
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .padding(vertical = 18.dp)
                    .background(colors.divider),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                Spacer(Modifier.height(if (windowInfo.isShortHeight) 12.dp else 20.dp))
                FluentText(
                    text = activeCategory.title,
                    style = FluentTheme.typography.titleLarge,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(4.dp))
                FluentText(
                    text = activeCategory.subtitle,
                    style = FluentTheme.typography.caption,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 820.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = bottomPad),
                ) {
                    SettingsCategoryDetail(
                        category = activeCategory,
                        state = state,
                        viewModel = viewModel,
                        onOpenCustomizeButtons = onOpenCustomizeButtons,
                        onOpenNcmLogin = onOpenNcmLogin,
                        onOpenVipLogin = onOpenVipLogin,
                        onOpenAbout = onOpenAbout,
                        onOpenDownloads = onOpenDownloads,
                        onOpenSleepTimer = onOpenSleepTimer,
                        onOpenListeningStats = onOpenListeningStats,
                        onExportBackup = onExportBackup,
                        onImportBackup = onImportBackup,
                        onImportScriptSource = onImportScriptSource,
                        onPickHeroImage = onPickHeroImage,
                    )
                }
            }
        }
        return
    }

    // Phone portrait: NestedScroll-driven non-overlapping Column (zero jitter, zero 1-row jump, 1:1 finger lock)
    val settingsHazeState = rememberHazeState()
    val heroCollapseState = rememberFluentHeroCollapseState(
        initialCollapsed = state.heroDefaultCollapsed,
        enabled = state.heroTitleBarEnabled,
    )
    LaunchedEffect(selectedCategory, state.heroDefaultCollapsed, state.heroTitleBarEnabled) {
        heroCollapseState.snapTo(if (!state.heroTitleBarEnabled) true else state.heroDefaultCollapsed)
    }
    val activeCollapseProgress = heroCollapseState.progress
    val rootListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val detailScrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(heroCollapseState.nestedScrollConnection),
    ) {
        FluentCollapsingHeroHeader(
            title = selectedCategory?.title ?: "应用设置",
            parentTitle = "设置",
            childTitle = selectedCategory?.title,
            parentIcon = FluentIcons.Settings,
            versionText = "v${BuildConfig.VERSION_NAME}",
            heroEnabled = state.heroTitleBarEnabled,
            bannerMode = state.heroBannerMode,
            bannerBitmap = heroBannerBitmap,
            collapseProgress = activeCollapseProgress,
            showBackButton = selectedCategory != null && onOpenDrawer == null,
            onNavigationClick = {
                if (onOpenDrawer != null) onOpenDrawer()
                else onSelectCategory(null)
            },
            onToggleCollapse = { heroCollapseState.animateTo(!heroCollapseState.isCollapsed) },
            isManuallyCollapsed = heroCollapseState.isCollapsed,
            onBannerDragDelta = { heroCollapseState.consumeBannerDrag(it) },
            onBannerDragStopped = { heroCollapseState.settleBannerDrag(it) },
            hazeState = settingsHazeState,
            acrylicEnabled = false,
            bannerBrandSubtitle = selectedCategory?.subtitle ?: "WinUI 3 / FluentAvalonia 风格 · 全局设置",
            trailingActions = {
                if (selectedCategory != null && onOpenDrawer != null) {
                    FluentSubtleIconButton(
                        onClick = { onSelectCategory(null) },
                        imageVector = FluentIcons.ChevronLeft,
                        contentDescription = "返回分类列表",
                        tint = if (state.heroTitleBarEnabled && activeCollapseProgress < 0.55f) Color.White else colors.textSecondary,
                        containerColor = Color.Transparent,
                        size = 34.dp,
                        iconSize = 17.dp,
                    )
                }
            },
        )

        AnimatedContent(
            targetState = selectedCategory,
            transitionSpec = { fluentDrillTransition(drillingIn = targetState != null, preset = curvePreset) },
            contentKey = { it?.id ?: "root" },
            label = "settingsLevelTransition",
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .conditionalHazeSource(settingsHazeState)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = hPad),
        ) { activeCat ->
            if (activeCat == null) {
                LazyColumn(
                    state = rootListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = bottomPad),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(SettingsCategory.entries, key = { it.id }) { cat ->
                        SettingsCategoryRow(
                            category = cat,
                            state = state,
                            selected = false,
                            onClick = { onSelectCategory(cat) },
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(detailScrollState)
                        .padding(top = 8.dp, bottom = bottomPad),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsCategoryDetail(
                        category = activeCat,
                        state = state,
                        viewModel = viewModel,
                        onOpenCustomizeButtons = onOpenCustomizeButtons,
                        onOpenNcmLogin = onOpenNcmLogin,
                        onOpenVipLogin = onOpenVipLogin,
                        onOpenAbout = onOpenAbout,
                        onOpenDownloads = onOpenDownloads,
                        onOpenSleepTimer = onOpenSleepTimer,
                        onOpenListeningStats = onOpenListeningStats,
                        onExportBackup = onExportBackup,
                        onImportBackup = onImportBackup,
                        onImportScriptSource = onImportScriptSource,
                        onPickHeroImage = onPickHeroImage,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCategoryRow(
    category: SettingsCategory,
    state: PlayerUiState,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = FluentTheme.colors
    val icon: ImageVector = when (category) {
        SettingsCategory.APPEARANCE -> FluentIcons.ColorPalette
        SettingsCategory.LYRICS -> FluentIcons.Lyrics
        SettingsCategory.VIPER_DSP -> FluentIcons.Equalizer
        SettingsCategory.NETEASE -> FluentIcons.Cloud
        SettingsCategory.PLAYBACK -> FluentIcons.Storage
        SettingsCategory.ABOUT -> FluentIcons.Info
    }
    val statusBadge: String? = when (category) {
        SettingsCategory.APPEARANCE -> state.playerLayoutStyle.label
        SettingsCategory.LYRICS -> if (state.lyricOffsetMs != 0L) String.format(Locale.US, "%+.1fs", state.lyricOffsetMs / 1000.0) else null
        SettingsCategory.VIPER_DSP -> if (state.viperConfig.masterEnabled) "已启用" else "直通"
        SettingsCategory.NETEASE -> state.ncmAccount?.nickname?.take(6) ?: if (state.incognitoMode) "无痕" else "游客"
        SettingsCategory.PLAYBACK -> if (state.rememberPlaybackProgress) "续播开" else null
        SettingsCategory.ABOUT -> "v${BuildConfig.VERSION_NAME}"
    }

    FluentCard(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = if (selected) colors.accentContainer else colors.cardFill,
        borderColor = if (selected) colors.accent.copy(alpha = 0.45f) else colors.cardStroke,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) colors.accent else colors.accentContainer),
                contentAlignment = Alignment.Center,
            ) {
                FluentIcon(
                    imageVector = icon,
                    contentDescription = category.title,
                    tint = if (selected) colors.onAccent else colors.accent,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FluentText(
                    text = category.title,
                    style = FluentTheme.typography.bodyStrong,
                    color = colors.textPrimary,
                    maxLines = 1,
                )
                FluentText(
                    text = category.subtitle,
                    style = FluentTheme.typography.badge,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (statusBadge != null) {
                FluentBadge(
                    text = statusBadge,
                    containerColor = if (selected) colors.cardFill else colors.controlFill,
                    contentColor = if (category == SettingsCategory.VIPER_DSP && state.viperConfig.masterEnabled) colors.accent else colors.textSecondary,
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

@Composable
private fun SettingsCategoryDetail(
    category: SettingsCategory,
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    onOpenCustomizeButtons: () -> Unit,
    onOpenNcmLogin: () -> Unit,
    onOpenVipLogin: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenListeningStats: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onImportScriptSource: () -> Unit,
    onPickHeroImage: () -> Unit = {},
) {
    when (category) {
        SettingsCategory.APPEARANCE -> AppearanceSection(
            state = state,
            viewModel = viewModel,
            onOpenCustomizeButtons = onOpenCustomizeButtons,
            onPickHeroImage = onPickHeroImage,
        )
        SettingsCategory.LYRICS -> LyricsCategorySection(state = state, viewModel = viewModel)
        SettingsCategory.VIPER_DSP -> ViperDspContent(
            config = state.viperConfig,
            onUpdateConfig = { viewModel.updateViperConfig(it) },
            onApplyPreset = { viewModel.applyViperPreset(it) },
            onReset = { viewModel.resetViperConfig() },
        )
        SettingsCategory.NETEASE -> NeteaseSection(
            state = state,
            viewModel = viewModel,
            onOpenNcmLogin = onOpenNcmLogin,
            onOpenVipLogin = onOpenVipLogin,
        )
        SettingsCategory.PLAYBACK -> PlaybackStorageSection(
            state = state,
            viewModel = viewModel,
            onOpenDownloads = onOpenDownloads,
            onOpenSleepTimer = onOpenSleepTimer,
            onOpenListeningStats = onOpenListeningStats,
            onExportBackup = onExportBackup,
            onImportBackup = onImportBackup,
            onImportScriptSource = onImportScriptSource,
        )
        SettingsCategory.ABOUT -> AboutSection(
            state = state,
            viewModel = viewModel,
            onOpenAbout = onOpenAbout,
        )
    }
}

@Composable
private fun AppearanceSection(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    onOpenCustomizeButtons: () -> Unit,
    onPickHeroImage: () -> Unit = {},
) {
    val colors = FluentTheme.colors
    val motionProfile = LocalMotionCurvePreset.current.profile()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FluentSectionHeader(title = "全局外壳（WinUI 3 / FluentAvalonia）", icon = FluentIcons.Flash)
        FluentSettingsExpander(
            title = "标题栏与侧边栏",
            description = "全局侧边栏替代底栏，支持图四抬高头图（可选图片）与图五收起样式",
            leadingIcon = FluentIcons.Image,
            initiallyExpanded = true,
        ) {
            FluentExpanderRow {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FluentText("启用抬高标题栏（图四）", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    FluentText("关闭后全局使用图五紧凑收起标题栏", style = FluentTheme.typography.caption, color = colors.textSecondary)
                }
                FluentWinUiToggleSwitch(
                    checked = state.heroTitleBarEnabled,
                    onCheckedChange = { viewModel.setHeroTitleBarEnabled(it) },
                )
            }
            FluentExpanderRow(showTopDivider = true) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FluentText("默认收起标题栏（图五）", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    FluentText("进入页面时默认折叠头图，也可点右上角箭头随时展开", style = FluentTheme.typography.caption, color = colors.textSecondary)
                }
                FluentWinUiToggleSwitch(
                    checked = state.heroDefaultCollapsed,
                    onCheckedChange = { viewModel.setHeroDefaultCollapsed(it) },
                )
            }
            FluentExpanderRow(showTopDivider = true) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FluentText("标题栏头图来源", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    FluentText(state.heroBannerMode.desc, style = FluentTheme.typography.caption, color = colors.textSecondary)
                }
                FluentComboBox(
                    options = listOf(
                        FluentComboOption(HeroBannerMode.DEFAULT_RIBBON, "默认流光", FluentIcons.Sparkles),
                        FluentComboOption(HeroBannerMode.CURRENT_ARTWORK, "歌曲封面", FluentIcons.Album),
                        FluentComboOption(HeroBannerMode.CUSTOM_IMAGE, "自定义图", FluentIcons.Image),
                        FluentComboOption(HeroBannerMode.GRADIENT_ONLY, "仅渐变色", FluentIcons.ColorPalette),
                    ),
                    selectedValue = state.heroBannerMode,
                    onSelect = { viewModel.setHeroBannerMode(it) },
                )
            }
            FluentExpanderRow(showTopDivider = true) {
                FluentText("自定义本地头图", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, modifier = Modifier.weight(1f))
                FluentStandardButton(
                    onClick = onPickHeroImage,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    FluentText("选择图片", style = FluentTheme.typography.caption, color = colors.textPrimary)
                }
                if (state.heroCustomImagePath != null) {
                    FluentStandardButton(
                        onClick = { viewModel.clearHeroBannerCustomImage() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        FluentText("清除", style = FluentTheme.typography.caption, color = colors.danger)
                    }
                }
            }
        }

        AppearanceLiveDemoCard(state = state)

        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FluentText("主题模式", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    FluentPivotTabs(
                        tabs = listOf("跟随系统", "浅色 Mica", "深色 Mica"),
                        selectedIndex = state.colorSchemeModeIndex.coerceIn(0, 2),
                        onSelect = { viewModel.setColorSchemeMode(it) },
                    )
                }
                FluentDivider()
                SwitchSettingRow(
                    title = "Mica 氛围微染色",
                    subtitle = "在背景层叠加低饱和度主题色渐变",
                    checked = state.micaTintEnabled,
                    onCheckedChange = { viewModel.setMicaTintEnabled(it) },
                )
                FluentDivider()
                PlayerBackgroundSettingsBlock(
                    config = state.playerBackgroundConfig,
                    onUpdate = { viewModel.updatePlayerBackgroundConfig(it) },
                    onResetMode = { viewModel.resetPlayerBackgroundConfig(it) },
                )
                FluentDivider()
                SwitchSettingRow(
                    title = "封面切换模糊渐变",
                    subtitle = "左右滑动与切歌时叠加失焦→清晰模糊渐变",
                    checked = state.coverSwipeBlurEnabled,
                    onCheckedChange = { viewModel.setCoverSwipeBlurEnabled(it) },
                )
                FluentDivider()
                SwitchSettingRow(
                    title = "封面自适应主题色",
                    subtitle = "播放时动态切换 Accent 色（开启后自动隐藏预设强调色）",
                    checked = state.useArtworkColor,
                    onCheckedChange = { viewModel.setUseArtworkColor(it) },
                )
                AnimatedVisibility(
                    visible = !state.useArtworkColor,
                    enter = expandVertically(tween(motionProfile.enterDurationMs, easing = motionProfile.enterSpatial)) +
                        fadeIn(tween(motionProfile.enterDurationMs, easing = motionProfile.enterOpacity)),
                    exit = shrinkVertically(tween(motionProfile.exitDurationMs, easing = motionProfile.exit)) +
                        fadeOut(tween(motionProfile.exitDurationMs, easing = motionProfile.exit)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        FluentDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FluentText("预设 Accent 强调色", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                FluentAccentPresets.forEachIndexed { idx, preset ->
                                    val selected = state.accentPresetIndex == idx
                                    val swatch = if (colors.isDark) preset.dark else preset.light
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.clickable { viewModel.setAccentPreset(idx) },
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(swatch)
                                                .border(
                                                    width = if (selected) 2.5.dp else 1.dp,
                                                    color = if (selected) colors.textPrimary else colors.controlStroke,
                                                    shape = CircleShape,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (selected) {
                                                FluentIcon(
                                                    imageVector = FluentIcons.Check,
                                                    contentDescription = preset.name,
                                                    tint = if (colors.isDark) Color(0xFF101214) else Color.White,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                        FluentText(
                                            text = preset.name.take(3),
                                            style = FluentTheme.typography.badge,
                                            color = if (selected) colors.textPrimary else colors.textTertiary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                FluentDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FluentText("模糊管线", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    val pipelines = BlurPipeline.entries
                    FluentPivotTabs(
                        tabs = pipelines.map { it.label },
                        selectedIndex = pipelines.indexOf(state.blurPipeline).coerceAtLeast(0),
                        onSelect = { viewModel.setBlurPipeline(pipelines[it]) },
                    )
                    FluentText(
                        text = state.blurPipeline.desc,
                        style = FluentTheme.typography.badge,
                        color = colors.textSecondary,
                    )
                }
            }
        }

        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SwitchSettingRow(
                    title = "开启歌词集成排版（样式二）",
                    subtitle = "开启后直接采用极简歌词集成排版；点击歌词区可在样式二/三间切换",
                    checked = state.lyricsIntegratedEnabled,
                    onCheckedChange = { viewModel.setLyricsIntegratedEnabled(it) },
                )
                FluentDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FluentText("播放页排版样式", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    val layouts = PlayerLayoutStyle.entries
                    FluentPivotTabs(
                        tabs = layouts.map { it.label },
                        selectedIndex = layouts.indexOf(state.playerLayoutStyle).coerceAtLeast(0),
                        onSelect = { viewModel.setPlayerLayoutStyle(layouts[it]) },
                    )
                }
                FluentDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FluentText("经典模式底部控件样式", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    val styles = PlayerControlsStyle.entries
                    FluentPivotTabs(
                        tabs = styles.map { it.label },
                        selectedIndex = styles.indexOf(state.playerControlsStyle).coerceAtLeast(0),
                        onSelect = { viewModel.setPlayerControlsStyle(styles[it]) },
                    )
                }
                FluentDivider()
                SwitchSettingRow(
                    title = "隐藏播放页「专辑/歌词」标签栏",
                    subtitle = "仅作用于经典双页模式",
                    checked = state.hidePlayerTabBar,
                    onCheckedChange = { viewModel.setHidePlayerTabBar(it) },
                )
                FluentDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenCustomizeButtons)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        FluentText("自定义播放页按钮", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                        FluentText(
                            text = "右上角 ${state.topRightActions.size} 个（含必选更多）· 底部 ${state.bottomActions.size} 个",
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                        )
                    }
                    FluentIcon(
                        imageVector = FluentIcons.ChevronRight,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FluentText("应用动画曲线", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    val curvePresets = MotionCurvePreset.entries
                    FluentPivotTabs(
                        tabs = curvePresets.map { it.label },
                        selectedIndex = curvePresets.indexOf(state.motionCurvePreset).coerceAtLeast(0),
                        onSelect = { viewModel.setMotionCurvePreset(curvePresets[it]) },
                    )
                    FluentText(
                        text = state.motionCurvePreset.description,
                        style = FluentTheme.typography.caption,
                        color = colors.textSecondary,
                    )
                    MotionCurveDemoBox(preset = state.motionCurvePreset)
                }
                FluentDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FluentText("列表卡片浮现动画", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    val origins = CardRevealOrigin.entries
                    FluentPivotTabs(
                        tabs = listOf("自上而下", "左上角", "右上角"),
                        selectedIndex = origins.indexOf(state.cardRevealOrigin).coerceAtLeast(0),
                        onSelect = { viewModel.setCardRevealOrigin(origins[it]) },
                    )
                }
                FluentDivider()
                SwitchSettingRow(
                    title = "歌曲列表双列显示",
                    subtitle = "切换曲库与网易云歌曲为双列网格",
                    checked = state.songListDoubleColumn,
                    onCheckedChange = { viewModel.setSongListDoubleColumn(it) },
                )
                FluentDivider()
                SwitchSettingRow(
                    title = "歌单列表双列显示",
                    subtitle = "切换我的歌单为双列卡片",
                    checked = state.playlistDoubleColumn,
                    onCheckedChange = { viewModel.setPlaylistDoubleColumn(it) },
                )
            }
        }

        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FluentText("启动时打开界面位置", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    FluentText(
                        text = state.appStartDestination.desc,
                        style = FluentTheme.typography.caption,
                        color = colors.textSecondary,
                    )
                }
                val destRows = AppStartDestination.entries.chunked(2)
                destRows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowItems.forEach { dest ->
                            val selected = state.appStartDestination == dest
                            FluentStandardButton(
                                onClick = { viewModel.setAppStartDestination(dest) },
                                backgroundColor = if (selected) colors.accentContainer else colors.controlFill,
                                borderColor = if (selected) colors.accent else colors.controlStroke,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                FluentText(
                                    text = dest.label,
                                    style = FluentTheme.typography.caption,
                                    color = if (selected) colors.accent else colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsCategorySection(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
) {
    val colors = FluentTheme.colors
    val motionProfile = LocalMotionCurvePreset.current.profile()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Appearance & layout sliders
        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FluentText("歌词界面调节参数", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                        FluentText(
                            text = "手势：单击切换封面/歌词 · 双击歌词跳转 · 长按复制歌词",
                            style = FluentTheme.typography.badge,
                            color = colors.textSecondary,
                        )
                    }
                    FluentStandardButton(
                        onClick = { viewModel.resetLyricAppearance() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        FluentText("重置", style = FluentTheme.typography.badge, color = colors.textPrimary)
                    }
                }
                FluentDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LyricTuningSliderRow(
                        label = "主歌词字号偏移",
                        valueText = String.format(Locale.US, "%+.1f sp", state.lyricFontSizeOffsetSp),
                        value = state.lyricFontSizeOffsetSp,
                        range = -6f..12f,
                        onChange = { viewModel.setLyricFontSizeOffsetSp(it) },
                    )
                    LyricTuningSliderRow(
                        label = "歌词行间距偏移",
                        valueText = String.format(Locale.US, "%+.1f dp", state.lyricLineSpacingOffsetDp),
                        value = state.lyricLineSpacingOffsetDp,
                        range = -8f..16f,
                        onChange = { viewModel.setLyricLineSpacingOffsetDp(it) },
                    )
                    LyricTuningSliderRow(
                        label = "焦点行纵向位置",
                        valueText = "${(state.lyricFocusCenterRatio * 100).toInt()}%",
                        value = state.lyricFocusCenterRatio,
                        range = 0.25f..0.60f,
                        onChange = { viewModel.setLyricFocusCenterRatio(it) },
                    )
                    LyricTuningSliderRow(
                        label = "景深模糊强度偏移",
                        valueText = "${state.lyricBlurOffsetPx} px",
                        value = state.lyricBlurOffsetPx.toFloat(),
                        range = -3f..6f,
                        onChange = { viewModel.setLyricBlurOffsetPx(it.toInt()) },
                    )
                    LyricTuningSliderRow(
                        label = "歌词时间轴偏移",
                        valueText = String.format(Locale.US, "%+.2f s", state.lyricOffsetMs / 1000.0),
                        value = state.lyricOffsetMs.toFloat(),
                        range = -3_000f..3_000f,
                        onChange = { viewModel.setLyricOffsetMs((it / 50f).toLong() * 50L) },
                    )
                    FluentText("歌词字重偏移", style = FluentTheme.typography.caption, color = colors.textSecondary)
                    val weights = listOf(-100 to "纤细", 0 to "默认", 100 to "加粗", 200 to "特粗")
                    val wIdx = weights.indexOfFirst { it.first == state.lyricFontWeight }.takeIf { it >= 0 } ?: 1
                    FluentPivotTabs(
                        tabs = weights.map { it.second },
                        selectedIndex = wIdx,
                        onSelect = { viewModel.setLyricFontWeight(weights[it].first) },
                    )
                    Spacer(Modifier.height(2.dp))
                    FluentText("歌词混色（参考 MeiloX）", style = FluentTheme.typography.caption, color = colors.textSecondary)
                    val blendModes = LyricBlendMode.entries
                    FluentPivotTabs(
                        tabs = listOf("关闭", "叠加", "滤色", "封面色"),
                        selectedIndex = blendModes.indexOf(state.lyricBlendMode).coerceAtLeast(0),
                        onSelect = { viewModel.setLyricBlendMode(blendModes[it]) },
                    )
                    FluentText(
                        text = state.lyricBlendMode.desc,
                        style = FluentTheme.typography.badge,
                        color = colors.textSecondary,
                    )
                }
            }
        }

        // LyricKt rendering toggles
        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SwitchSettingRow(
                    title = "显示译文",
                    subtitle = "同时呈现歌词双语翻译行",
                    checked = state.showTranslation,
                    onCheckedChange = { viewModel.setShowTranslation(it) },
                )
                FluentDivider()
                SwitchSettingRow(
                    title = "显示注音 / 罗马音",
                    subtitle = "在原文上方展示假名、拼音或罗马字",
                    checked = state.showPronunciation,
                    onCheckedChange = { viewModel.setShowPronunciation(it) },
                )
                FluentDivider()
                SwitchSettingRow(
                    title = "音译 / 注音作为主行",
                    subtitle = "将逐字读音为主显示，原文作为小字辅助",
                    checked = state.lyricPronunciationAsPrimary,
                    onCheckedChange = { viewModel.setLyricPronunciationAsPrimary(it) },
                )
                FluentDivider()
                SwitchSettingRow(
                    title = "景深模糊",
                    subtitle = "非当前歌词行应用渐进式距离模糊",
                    checked = state.distanceBlur,
                    onCheckedChange = { viewModel.setDistanceBlur(it) },
                )
                FluentDivider()
                SwitchSettingRow(
                    title = "轻量渲染模式",
                    subtitle = "关闭光晕与复杂混合，适合省电与低配机型",
                    checked = state.lightweightMode,
                    onCheckedChange = { viewModel.setLightweightMode(it) },
                )
            }
        }

        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    FluentText("状态栏 / 桌面歌词供数", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    FluentText(
                        text = "向外部状态栏歌词插件广播当前焦点歌词行（全部默认关闭）",
                        style = FluentTheme.typography.caption,
                        color = colors.textSecondary,
                    )
                }
                FluentDivider()
                SwitchSettingRow(
                    title = "Flyme 状态栏歌词",
                    subtitle = "通过通知 ticker 标志输出当前歌词",
                    checked = state.statusBarLyricConfig.flymeEnabled,
                    onCheckedChange = { on -> viewModel.updateStatusBarLyricConfig { it.copy(flymeEnabled = on) } },
                )
                FluentDivider()
                SwitchSettingRow(
                    title = "ColorOS 状态栏歌词",
                    subtitle = "发送 com.oplus.melody 歌词更新广播",
                    checked = state.statusBarLyricConfig.colorOsEnabled,
                    onCheckedChange = { on -> viewModel.updateStatusBarLyricConfig { it.copy(colorOsEnabled = on) } },
                )
                FluentDivider()
                SwitchSettingRow(
                    title = "SuperLyric 协议",
                    subtitle = "发送 com.hchen.superlyric 歌词数据广播",
                    checked = state.statusBarLyricConfig.superLyricEnabled,
                    onCheckedChange = { on -> viewModel.updateStatusBarLyricConfig { it.copy(superLyricEnabled = on) } },
                )
                FluentDivider()
                SwitchSettingRow(
                    title = "Lyricon Provider 协议",
                    subtitle = "发送 io.github.proify.lyricon 歌词更新广播",
                    checked = state.statusBarLyricConfig.lyriconEnabled,
                    onCheckedChange = { on -> viewModel.updateStatusBarLyricConfig { it.copy(lyriconEnabled = on) } },
                )
            }
        }

        // Folia online matching & enhancement
        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SwitchSettingRow(
                    title = "无词自动在线匹配",
                    subtitle = "本地无歌词时按优先级检索，同源选评分最高者",
                    checked = state.autoFetchOnlineLyrics,
                    onCheckedChange = { viewModel.setAutoFetchOnlineLyrics(it) },
                )
                FluentDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FluentText(
                            text = "默认在线歌词源优先级",
                            style = FluentTheme.typography.bodyStrong,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        FluentStandardButton(
                            onClick = { viewModel.resetLyricSourcePriority() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            FluentText("恢复默认", style = FluentTheme.typography.badge, color = colors.textPrimary)
                        }
                    }
                    state.lyricSourcePriority.forEachIndexed { idx, source ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FluentText(
                                text = "${idx + 1}. ${source.label}",
                                style = FluentTheme.typography.caption,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            FluentSubtleIconButton(
                                onClick = { viewModel.moveLyricSourcePriority(source, -1) },
                                enabled = idx > 0,
                                imageVector = FluentIcons.ArrowUp,
                                contentDescription = "上移",
                                tint = if (idx > 0) colors.textPrimary else colors.textTertiary,
                                size = 28.dp,
                                iconSize = 14.dp,
                            )
                            FluentSubtleIconButton(
                                onClick = { viewModel.moveLyricSourcePriority(source, 1) },
                                enabled = idx < state.lyricSourcePriority.lastIndex,
                                imageVector = FluentIcons.ArrowDown,
                                contentDescription = "下移",
                                tint = if (idx < state.lyricSourcePriority.lastIndex) colors.textPrimary else colors.textTertiary,
                                size = 28.dp,
                                iconSize = 14.dp,
                            )
                        }
                    }
                }
                FluentDivider()
                SwitchSettingRow(
                    title = "LRC 伪逐字时间轴",
                    subtitle = "将逐行 LRC 拆分为平滑的逐字/逐词扫光效果",
                    checked = state.enablePseudoWord,
                    onCheckedChange = { viewModel.setEnablePseudoWord(it) },
                )
                AnimatedVisibility(
                    visible = state.enablePseudoWord,
                    enter = expandVertically(tween(motionProfile.enterDurationMs, easing = motionProfile.enterSpatial)) +
                        fadeIn(tween(motionProfile.enterDurationMs, easing = motionProfile.enterOpacity)),
                    exit = shrinkVertically(tween(motionProfile.exitDurationMs, easing = motionProfile.exit)) +
                        fadeOut(tween(motionProfile.exitDurationMs, easing = motionProfile.exit)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FluentText("伪逐字切分粒度", style = FluentTheme.typography.caption, color = colors.textSecondary)
                        val granularities = listOf(
                            PseudoWordGranularity.CJK to "CJK 逐字 + 西文词",
                            PseudoWordGranularity.GRAPHEME to "全部逐字素",
                        )
                        val currentIdx = granularities.indexOfFirst { it.first == state.pseudoWordGranularity }.coerceAtLeast(0)
                        FluentPivotTabs(
                            tabs = granularities.map { it.second },
                            selectedIndex = currentIdx,
                            onSelect = { viewModel.setPseudoWordGranularity(granularities[it].first) },
                        )
                    }
                }
                FluentDivider()
                SwitchSettingRow(
                    title = "CJK 语义断行保护",
                    subtitle = "避免行首标点与中文短语被生硬拆分",
                    checked = state.enableCjkSemanticLayout,
                    onCheckedChange = { viewModel.setEnableCjkSemanticLayout(it) },
                )
            }
        }
    }
}

@Composable
private fun AppearanceLiveDemoCard(state: PlayerUiState) {
    val colors = FluentTheme.colors
    val modeLabel = when (state.colorSchemeModeIndex) {
        1 -> "浅色主题"
        2 -> "深色主题"
        else -> "跟随系统"
    }
    val layoutLabel = when (state.playerLayoutStyle) {
        PlayerLayoutStyle.CLASSIC_FLUENT -> "经典双标签"
        PlayerLayoutStyle.LYRICS_INTEGRATED -> "歌词集成"
        PlayerLayoutStyle.MINIMAL_COVER -> "极简大封面"
    }
    val accentDesc = if (state.useArtworkColor) "封面动态取色" else {
        FluentAccentPresets.getOrNull(state.accentPresetIndex)?.name ?: "默认强调色"
    }
    val wallpaperStart = if (state.miuixFlowBackgroundEnabled) {
        colors.accent.copy(alpha = 0.58f)
    } else colors.accent.copy(alpha = if (colors.isDark) 0.72f else 0.90f)
    val wallpaperEnd = if (state.miuixFlowBackgroundEnabled) {
        Color(0xFF0A1030)
    } else if (colors.isDark) Color(0xFF101C2E) else Color(0xFF0E4FA8)
    val panelBg = if (colors.isDark) Color(0xEB22252A) else Color(0xF2F7F9FC)

    FluentCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FluentText(
                    text = "当前主题：FluentLyric（$modeLabel）",
                    style = FluentTheme.typography.subtitle,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                FluentBadge(
                    text = state.blurPipeline.label,
                    containerColor = colors.accentContainer,
                    contentColor = colors.accent,
                )
            }

            // Windows Fluent Settings -> Themes inspired miniature player preview banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(wallpaperStart, wallpaperEnd),
                        ),
                    )
                    .border(1.dp, colors.controlStroke, RoundedCornerShape(8.dp)),
            ) {
                // Soft ambient diagonal glow
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.24f), Color.Transparent),
                            ),
                        ),
                )
                // Floating miniature Fluent window anchored bottom-left
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(0.68f)
                        .height(104.dp)
                        .clip(RoundedCornerShape(topEnd = 6.dp))
                        .background(panelBg)
                        .border(0.75.dp, colors.cardStroke, RoundedCornerShape(topEnd = 6.dp))
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Left column: miniature nav list with accent indicators
                    Column(
                        modifier = Modifier
                            .width(54.dp)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        repeat(6) { idx ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 7.dp, height = 7.dp)
                                        .clip(RoundedCornerShape(1.5.dp))
                                        .background(if (idx == 0) colors.accent else colors.accent.copy(alpha = 0.55f)),
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(colors.textPrimary.copy(alpha = if (idx == 0) 0.55f else 0.20f)),
                                )
                            }
                        }
                    }
                    // Right area: Accent "Aa" tile + layout-specific live bars
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(colors.accent),
                                contentAlignment = Alignment.Center,
                            ) {
                                FluentText(
                                    text = "Aa",
                                    style = FluentTheme.typography.subtitle.copy(fontSize = 15.sp),
                                    color = colors.onAccent,
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(colors.accent.copy(alpha = 0.72f)),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(colors.accent.copy(alpha = 0.45f)),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(colors.textPrimary.copy(alpha = 0.14f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.58f)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent),
                            )
                        }
                    }
                }
            }

            // 2x2 Fluent summary tiles (matches 图三 clean icon + label + value structure)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ThemeSummaryTile(
                        icon = FluentIcons.Library,
                        title = "背景",
                        value = if (state.micaTintEnabled) "$modeLabel · Mica" else modeLabel,
                        modifier = Modifier.weight(1f),
                    )
                    ThemeSummaryTile(
                        icon = FluentIcons.ColorPalette,
                        title = "颜色",
                        value = accentDesc,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ThemeSummaryTile(
                        icon = FluentIcons.Sparkles,
                        title = "模糊",
                        value = state.blurPipeline.label,
                        modifier = Modifier.weight(1f),
                    )
                    ThemeSummaryTile(
                        icon = FluentIcons.Lyrics,
                        title = "排版",
                        value = "$layoutLabel · ${state.motionCurvePreset.label}",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeSummaryTile(
    icon: ImageVector,
    title: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FluentIcon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            FluentText(title, style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, maxLines = 1)
            FluentText(
                text = value,
                style = FluentTheme.typography.badge,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MotionCurveDemoBox(preset: MotionCurvePreset) {
    val colors = FluentTheme.colors
    val profile = preset.profile()
    val progress = remember { Animatable(0f) }
    var replayKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(preset, replayKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = profile.drawerEnterDurationMs + 180, easing = profile.enterSpatial),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(colors.controlFill)
            .border(1.dp, colors.controlStroke, RoundedCornerShape(6.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FluentText("曲线实时演示（${preset.label}）", style = FluentTheme.typography.badge, color = colors.textSecondary)
            FluentStandardButton(
                onClick = { replayKey++ },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
            ) {
                FluentText("重播", style = FluentTheme.typography.badge, color = colors.accent)
            }
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val travel = maxWidth - 28.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.textPrimary.copy(alpha = 0.12f)),
            )
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        val px = travel.toPx() * progress.value
                        translationX = px
                        val s = 0.85f + 0.15f * progress.value
                        scaleX = s
                        scaleY = s
                    }
                    .size(width = 28.dp, height = 12.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
            )
        }
    }
}

@Composable
private fun PlaybackStorageSection(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    onOpenDownloads: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenListeningStats: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onImportScriptSource: () -> Unit,
) {
    val colors = FluentTheme.colors
    val usage = state.storageUsage
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val motionProfile = LocalMotionCurvePreset.current.profile()
        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FluentText("音频输出管线", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                        FluentBadge(
                            text = state.audioOutputPipeline.label,
                            containerColor = colors.accentContainer,
                            contentColor = colors.accent,
                        )
                    }
                    val audioPipelines = AudioOutputPipeline.entries
                    FluentPivotTabs(
                        tabs = audioPipelines.map { it.label },
                        selectedIndex = audioPipelines.indexOf(state.audioOutputPipeline).coerceAtLeast(0),
                        onSelect = { viewModel.setAudioOutputPipeline(audioPipelines[it]) },
                    )
                    FluentText(
                        text = state.activeAudioPipelineStatus.ifBlank { state.audioOutputPipeline.desc },
                        style = FluentTheme.typography.badge,
                        color = colors.textSecondary,
                    )
                }
                AnimatedVisibility(
                    visible = state.audioOutputPipeline == AudioOutputPipeline.AAUDIO,
                    enter = expandVertically(tween(motionProfile.enterDurationMs, easing = motionProfile.enterSpatial)) +
                        fadeIn(tween(motionProfile.enterDurationMs, easing = motionProfile.enterOpacity)),
                    exit = shrinkVertically(tween(motionProfile.exitDurationMs, easing = motionProfile.exit)) +
                        fadeOut(tween(motionProfile.exitDurationMs, easing = motionProfile.exit)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        FluentDivider()
                        SwitchSettingRow(
                            title = "AAudio 独占模式",
                            subtitle = "请求硬件直通低延迟独占音频流（设备不支持时自动回退共享模式）",
                            checked = state.aaudioExclusiveMode,
                            onCheckedChange = { viewModel.setAaudioExclusiveMode(it) },
                        )
                    }
                }
                FluentDivider()
                SwitchSettingRow(
                    title = "无缝播放（Gapless）",
                    subtitle = "在原生音频管线复用环形缓冲消除切歌静音间隙（默认关闭）",
                    checked = state.gaplessEnabled,
                    onCheckedChange = { viewModel.setGaplessEnabled(it) },
                )
                FluentDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val cfOptions = listOf(0 to "关", 1000 to "1s", 2000 to "2s", 3000 to "3s", 5000 to "5s", 8000 to "8s")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FluentText("交叉淡化时长", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                        FluentText(
                            text = if (state.crossfadeDurationMs <= 0) "已关闭" else "${state.crossfadeDurationMs / 1000}s 等功率",
                            style = FluentTheme.typography.badge,
                            color = colors.accent,
                        )
                    }
                    FluentPivotTabs(
                        tabs = cfOptions.map { it.second },
                        selectedIndex = cfOptions.indexOfFirst { it.first == state.crossfadeDurationMs }.coerceAtLeast(0),
                        onSelect = { viewModel.setCrossfadeDurationMs(cfOptions[it].first) },
                    )
                }
            }
        }

        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SwitchSettingRow(
                    title = "保存上一次的播放进度",
                    subtitle = "退出或切后台时保存队列、倍速与播放位置，下次启动自动恢复",
                    checked = state.rememberPlaybackProgress,
                    onCheckedChange = { viewModel.setRememberPlaybackProgress(it) },
                )
                FluentDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenSleepTimer() }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FluentText("定时关闭", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                        val timerDesc = when {
                            state.sleepTimerRemainingMs > 0L -> "剩余 ${formatTime(state.sleepTimerRemainingMs)}"
                            state.sleepTimerStopAfterCurrent -> "播完当前曲目后停止"
                            else -> "未开启 · 支持倒计时与播完本首停止"
                        }
                        FluentText(timerDesc, style = FluentTheme.typography.caption, color = colors.textSecondary)
                    }
                    FluentIcon(imageVector = FluentIcons.ChevronRight, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(16.dp))
                }
                FluentDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenListeningStats() }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FluentText("听歌统计", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                        FluentText(
                            text = "本地累计 ${state.listeningStats.totalPlayCount} 次播放 · ${state.listeningStats.totalDurationMs / 60_000L} 分钟",
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                        )
                    }
                    FluentIcon(imageVector = FluentIcons.ChevronRight, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(16.dp))
                }
            }
        }

        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FluentText("已下载歌曲（离线播放）", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                        FluentText(
                            text = "${usage.downloadsCount} 首 · ${formatFileSize(usage.downloadsBytes)}",
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                        )
                    }
                    FluentAccentButton(
                        onClick = onOpenDownloads,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        FluentText("管理下载", style = FluentTheme.typography.caption, color = colors.onAccent)
                    }
                }
                FluentDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FluentText("音频与临时缓存", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                        FluentText(
                            text = "当前占用 ${formatFileSize(usage.audioCacheBytes)}",
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                        )
                    }
                    FluentStandardButton(
                        onClick = { viewModel.clearAudioCache() },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        FluentText("清理", style = FluentTheme.typography.caption, color = colors.textPrimary)
                    }
                }
                FluentDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FluentText("封面图片缓存", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                        FluentText(
                            text = "当前占用 ${formatFileSize(usage.imageCacheBytes)}",
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                        )
                    }
                    FluentStandardButton(
                        onClick = { viewModel.clearImageCache() },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        FluentText("清理", style = FluentTheme.typography.caption, color = colors.textPrimary)
                    }
                }
                FluentDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FluentText("在线歌词磁盘缓存", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                        FluentText(
                            text = "已缓存 ${state.onlineLyricCacheCount} 首 · ${formatFileSize(usage.lyricCacheBytes)}",
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                        )
                    }
                    FluentStandardButton(
                        onClick = { viewModel.clearOnlineLyricCache(); viewModel.refreshStorageUsage() },
                        enabled = state.onlineLyricCacheCount > 0,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        FluentText(
                            text = "清空缓存",
                            style = FluentTheme.typography.caption,
                            color = if (state.onlineLyricCacheCount > 0) colors.textPrimary else colors.textTertiary,
                        )
                    }
                }
                FluentDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FluentText("本地最近播放记录", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                        FluentText(
                            text = "共 ${state.localHistory.size} 条本地记录",
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                        )
                    }
                    FluentStandardButton(
                        onClick = { viewModel.clearLocalHistory() },
                        enabled = state.localHistory.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        FluentText(
                            text = "清空历史",
                            style = FluentTheme.typography.caption,
                            color = if (state.localHistory.isNotEmpty()) colors.danger else colors.textTertiary,
                        )
                    }
                }
            }
        }

        FluentCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FluentText("数据迁移备份", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    FluentText(
                        text = "导出或恢复登录态、本地歌单、收听统计、播放队列及已下载歌曲副本（签名切换重装前推荐导出）",
                        style = FluentTheme.typography.caption,
                        color = colors.textSecondary,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FluentAccentButton(
                        onClick = onExportBackup,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        FluentText("导出备份 zip", style = FluentTheme.typography.caption, color = colors.onAccent, maxLines = 1, softWrap = false)
                    }
                    FluentStandardButton(
                        onClick = onImportBackup,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        FluentText("导入备份 zip", style = FluentTheme.typography.caption, color = colors.textPrimary, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        FluentCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        FluentText("脚本音源插件", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                        FluentText(
                            text = "兼容 LX 自定义音源与 MusicFree CommonJS（QuickJS 隔离进程 + SHA-256 校验）",
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                        )
                    }
                    FluentStandardButton(
                        onClick = onImportScriptSource,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        FluentText("导入脚本", style = FluentTheme.typography.caption, color = colors.textPrimary, maxLines = 1, softWrap = false)
                    }
                }
                if (state.scriptSources.isEmpty()) {
                    FluentText(
                        text = "尚未导入任何第三方脚本音源；播放失败或试听片段时会自动按顺序回退。",
                        style = FluentTheme.typography.badge,
                        color = colors.textTertiary,
                    )
                } else {
                    state.scriptSources.forEachIndexed { idx, src ->
                        FluentDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                FluentText(
                                    text = "${src.name} · ${src.format.label}",
                                    style = FluentTheme.typography.caption,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                FluentText(
                                    text = "SHA-256: ${src.sha256.take(12)}… · 域名: ${src.allowedDomains.ifEmpty { listOf("无") }.joinToString(", ")}",
                                    style = FluentTheme.typography.badge,
                                    color = colors.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (idx > 0) {
                                FluentStandardButton(
                                    onClick = { viewModel.moveScriptSourceUp(src.id) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                ) {
                                    FluentText("↑", style = FluentTheme.typography.badge, color = colors.textPrimary)
                                }
                            }
                            FluentToggleSwitch(
                                checked = src.enabled,
                                onCheckedChange = { viewModel.toggleScriptSource(src.id, it) },
                            )
                            FluentStandardButton(
                                onClick = { viewModel.removeScriptSource(src.id) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                FluentText("删", style = FluentTheme.typography.badge, color = colors.danger)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NeteaseSection(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    onOpenNcmLogin: () -> Unit,
    onOpenVipLogin: () -> Unit,
) {
    val colors = FluentTheme.colors
    val motionProfile = LocalMotionCurvePreset.current.profile()
    var serverInput by remember(state.ncmServerUrl) { mutableStateOf(state.ncmServerUrl) }
    var useExternal by remember(state.ncmUseExternalServer) { mutableStateOf(state.ncmUseExternalServer) }

    FluentCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    FluentText(
                        text = state.ncmAccount?.nickname ?: "未登录（游客模式）",
                        style = FluentTheme.typography.bodyStrong,
                        color = colors.textPrimary,
                    )
                    FluentText(
                        text = if (state.ncmAccount != null) "已登录 · 支持每日推荐与我的歌单"
                        else "登录后可同步歌单并获取更高音质",
                        style = FluentTheme.typography.caption,
                        color = colors.textSecondary,
                    )
                }
                if (state.ncmAccount != null) {
                    FluentStandardButton(
                        onClick = { viewModel.logoutNcm() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        FluentText("退出", style = FluentTheme.typography.caption, color = colors.danger)
                    }
                } else {
                    FluentAccentButton(
                        onClick = onOpenNcmLogin,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        FluentText("登录", style = FluentTheme.typography.caption, color = colors.onAccent)
                    }
                }
            }
            FluentDivider()
            SwitchSettingRow(
                title = "无痕模式（私人聆听）",
                subtitle = "网易云走匿名通道、不写缓存与进度、禁止后台预览",
                checked = state.incognitoMode,
                onCheckedChange = { viewModel.setIncognitoMode(it) },
            )
            FluentDivider()
            SwitchSettingRow(
                title = "共享模式（分离记录与 VIP 播放）",
                subtitle = "听歌记录与收藏留在主账号或本地，仅音频流取链使用 VIP 账号",
                checked = state.sharedVipMode,
                onCheckedChange = { viewModel.setSharedVipMode(it) },
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    FluentText(
                        text = state.ncmVipAccount?.let {
                            if (it.isVip) "VIP 音源：${it.nickname} · VIP" else "VIP 音源：${it.nickname}（非 VIP）"
                        } ?: "VIP 音源账号：未绑定",
                        style = FluentTheme.typography.bodyStrong,
                        color = colors.textPrimary,
                    )
                    FluentText(
                        text = if (state.sharedVipMode) {
                            if (state.ncmVipAccount != null) "已启用分流：仅 getSongUrl 使用该账号 Cookie"
                            else "开启后请绑定带 VIP 的网易云账号"
                        } else "关闭时使用主账号获取播放链接",
                        style = FluentTheme.typography.caption,
                        color = colors.textSecondary,
                    )
                }
                if (state.ncmVipAccount != null) {
                    FluentStandardButton(
                        onClick = { viewModel.logoutVipAccount() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        FluentText("解绑", style = FluentTheme.typography.caption, color = colors.danger)
                    }
                } else {
                    FluentAccentButton(
                        onClick = onOpenVipLogin,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        FluentText("绑定 VIP 账号", style = FluentTheme.typography.caption, color = colors.onAccent)
                    }
                }
            }
            FluentDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FluentText("在线播放音质", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                val qualities = NcmAudioQuality.entries
                FluentPivotTabs(
                    tabs = qualities.map { it.label.take(4) },
                    selectedIndex = qualities.indexOf(state.ncmAudioQuality).coerceAtLeast(0),
                    onSelect = { viewModel.setNcmAudioQuality(qualities[it]) },
                )
            }
            FluentDivider()
            SwitchSettingRow(
                title = "使用自建 ncm-server",
                subtitle = "关闭时使用内置 ncm-api-rs 协议直连网易云",
                checked = useExternal,
                onCheckedChange = {
                    useExternal = it
                    if (!it) viewModel.setNcmServerConfig(false, serverInput)
                },
            )
            AnimatedVisibility(
                visible = useExternal,
                enter = expandVertically(tween(motionProfile.enterDurationMs, easing = motionProfile.enterSpatial)) +
                    fadeIn(tween(motionProfile.enterDurationMs, easing = motionProfile.enterOpacity)),
                exit = shrinkVertically(tween(motionProfile.exitDurationMs, easing = motionProfile.exit)) +
                    fadeOut(tween(motionProfile.exitDurationMs, easing = motionProfile.exit)),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FluentTextField(
                            value = serverInput,
                            onValueChange = { serverInput = it },
                            placeholder = "https://ncm.example.com",
                            leadingIcon = FluentIcons.Info,
                            modifier = Modifier.weight(1f),
                        )
                        FluentAccentButton(
                            onClick = { viewModel.setNcmServerConfig(true, serverInput, state.ncmTrustLanServer) },
                            enabled = serverInput.isNotBlank(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            FluentText("保存", style = FluentTheme.typography.caption, color = colors.onAccent)
                        }
                    }
                    SwitchSettingRow(
                        title = "信任局域网自建服务器",
                        subtitle = "默认拦截内网/本机地址；开启后仍强制使用 HTTPS",
                        checked = state.ncmTrustLanServer,
                        onCheckedChange = { viewModel.setNcmTrustLanServer(it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutSection(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    onOpenAbout: () -> Unit,
) {
    val colors = FluentTheme.colors
    val context = LocalContext.current
    val update = state.appUpdate
    val motionProfile = LocalMotionCurvePreset.current.profile()
    var repoInput by remember(update.githubRepo) { mutableStateOf(update.githubRepo) }
    var mirrorInput by remember(update.customMirrorPrefix) { mutableStateOf(update.customMirrorPrefix) }
    var showOpenSourceInfoBar by remember { mutableStateOf(true) }
    var showErrorLogSheet by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (showOpenSourceInfoBar) {
            FluentInfoBar(
                message = "FluentLyric是开源免费的软件（AGPL-3.0-only），仓库地址：https://github.com/${update.githubRepo}。请勿轻信任何付费代装或二次打包版本。",
                onDismiss = { showOpenSourceInfoBar = false },
            )
        }
        FluentAboutPageContent(
            versionName = update.currentVersionName,
            versionCode = update.currentVersionCode,
            onOpenRepo = { ApkUpdateInstaller.openExternalUrl(context, "https://github.com/${update.githubRepo}") },
            onOpenReleases = { ApkUpdateInstaller.openExternalUrl(context, "https://github.com/${update.githubRepo}/releases") },
            onOpenIssues = { ApkUpdateInstaller.openExternalUrl(context, "https://github.com/${update.githubRepo}/issues") },
            onOpenDiagnostics = { showErrorLogSheet = true },
            onOpenSafeMode = { context.startActivity(Intent(context, CrashSafeModeActivity::class.java)) },
        )
        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        FluentText(
                            text = "GitHub 软件更新 · v${update.currentVersionName} (${update.currentVersionCode})",
                            style = FluentTheme.typography.bodyStrong,
                            color = colors.textPrimary,
                        )
                        val statusText = when (update.status) {
                            UpdateStatus.CHECKING -> "正在检查 GitHub Releases…"
                            UpdateStatus.UPDATE_AVAILABLE -> "发现新版本 ${update.latestRelease?.tagName.orEmpty()}"
                            UpdateStatus.UP_TO_DATE -> "当前已是最新版本"
                            UpdateStatus.DOWNLOADING -> "正在下载更新 ${(update.downloadProgress * 100f).toInt()}%"
                            UpdateStatus.READY_TO_INSTALL -> "安装包已下载完成，等待安装"
                            UpdateStatus.ERROR -> update.errorMessage ?: "检查更新失败"
                            UpdateStatus.IDLE -> "更新源：${update.githubRepo}"
                        }
                        FluentText(
                            text = statusText,
                            style = FluentTheme.typography.caption,
                            color = when (update.status) {
                                UpdateStatus.UPDATE_AVAILABLE, UpdateStatus.READY_TO_INSTALL -> colors.accent
                                UpdateStatus.ERROR -> colors.danger
                                else -> colors.textSecondary
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    when (update.status) {
                        UpdateStatus.UPDATE_AVAILABLE -> FluentAccentButton(
                            onClick = { viewModel.openUpdateDialog() },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            FluentText("查看新版本", style = FluentTheme.typography.caption, color = colors.onAccent)
                        }
                        UpdateStatus.DOWNLOADING -> FluentStandardButton(
                            onClick = { viewModel.openUpdateDialog() },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            FluentText("查看进度", style = FluentTheme.typography.caption, color = colors.textPrimary)
                        }
                        UpdateStatus.READY_TO_INSTALL -> FluentAccentButton(
                            onClick = { viewModel.installDownloadedUpdate(context) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            FluentText("立即安装", style = FluentTheme.typography.caption, color = colors.onAccent)
                        }
                        else -> FluentAccentButton(
                            onClick = { viewModel.checkForAppUpdate(manual = true) },
                            enabled = update.status != UpdateStatus.CHECKING,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            FluentText(
                                text = if (update.status == UpdateStatus.CHECKING) "检查中…" else "检查更新",
                                style = FluentTheme.typography.caption,
                                color = colors.onAccent,
                            )
                        }
                    }
                }
                FluentDivider()
                SwitchSettingRow(
                    title = "启动时自动检查更新",
                    subtitle = "冷启动后静默检查 GitHub Releases 最新版本",
                    checked = update.autoCheckOnStartup,
                    onCheckedChange = { viewModel.setUpdateAutoCheck(it) },
                )
                FluentDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FluentText("下载通道", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    val presets = GitHubMirrorPreset.entries
                    FluentPivotTabs(
                        tabs = presets.map { it.label },
                        selectedIndex = presets.indexOf(update.mirrorPreset).coerceAtLeast(0),
                        onSelect = { viewModel.setUpdateMirrorPreset(presets[it]) },
                    )
                    AnimatedVisibility(
                        visible = update.mirrorPreset == GitHubMirrorPreset.CUSTOM,
                        enter = expandVertically(tween(motionProfile.enterDurationMs, easing = motionProfile.enterSpatial)) +
                            fadeIn(tween(motionProfile.enterDurationMs, easing = motionProfile.enterOpacity)),
                        exit = shrinkVertically(tween(motionProfile.exitDurationMs, easing = motionProfile.exit)) +
                            fadeOut(tween(motionProfile.exitDurationMs, easing = motionProfile.exit)),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FluentTextField(
                                value = mirrorInput,
                                onValueChange = { mirrorInput = it },
                                placeholder = "https://ghfast.top/",
                                leadingIcon = FluentIcons.Cloud,
                                modifier = Modifier.weight(1f),
                            )
                            FluentStandardButton(
                                onClick = { viewModel.setUpdateCustomMirror(mirrorInput) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                            ) {
                                FluentText("保存", style = FluentTheme.typography.caption, color = colors.textPrimary)
                            }
                        }
                    }
                }
                FluentDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FluentText("GitHub 更新仓库", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FluentTextField(
                            value = repoInput,
                            onValueChange = { repoInput = it },
                            placeholder = "StoVanil/fluent-player",
                            leadingIcon = FluentIcons.Info,
                            modifier = Modifier.weight(1f),
                        )
                        FluentStandardButton(
                            onClick = { viewModel.setUpdateGitHubRepo(repoInput) },
                            enabled = repoInput.isNotBlank(),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                        ) {
                            FluentText("保存", style = FluentTheme.typography.caption, color = colors.textPrimary)
                        }
                        FluentStandardButton(
                            onClick = { viewModel.resetUpdateGitHubRepo() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                        ) {
                            FluentText("重置", style = FluentTheme.typography.caption, color = colors.textSecondary)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FluentStandardButton(
                            onClick = {
                                ApkUpdateInstaller.openExternalUrl(
                                    context,
                                    "https://github.com/${update.githubRepo}/releases",
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            FluentText("前往 GitHub Releases", style = FluentTheme.typography.caption, color = colors.textPrimary)
                        }
                        FluentStandardButton(
                            onClick = {
                                ApkUpdateInstaller.openExternalUrl(
                                    context,
                                    "https://github.com/${update.githubRepo}",
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            FluentText("打开开源仓库", style = FluentTheme.typography.caption, color = colors.textSecondary)
                        }
                    }
                }
            }
        }

        FluentCard(
            modifier = Modifier.fillMaxWidth(),
            onClick = onOpenAbout,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    FluentText("FluentLyric", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    FluentText(
                        text = "v${BuildConfig.VERSION_NAME} · 官方 Fluent 图标 + ViPER4Android 调音 + GitHub 自动更新 + 开源版",
                        style = FluentTheme.typography.caption,
                        color = colors.textSecondary,
                    )
                }
                FluentIcon(
                    imageVector = FluentIcons.ChevronRight,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        // Persistent error log & Crash Safe Mode entry
        var hasLogs by remember { mutableStateOf(CrashLogStore.hasAnyLogs(context)) }
        FluentCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        FluentText("报错日志与安全模式", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                        FluentText(
                            text = if (hasLogs) "检测到已保存的报错或崩溃记录，可查看并复制" else "全局崩溃捕获已启用（当前无异常记录）",
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                        )
                    }
                    FluentBadge(
                        text = if (hasLogs) "有记录" else "正常",
                        containerColor = if (hasLogs) colors.danger.copy(alpha = 0.14f) else colors.accentContainer,
                        contentColor = if (hasLogs) colors.danger else colors.accent,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FluentAccentButton(
                        onClick = { showErrorLogSheet = true },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        FluentText("查看 / 复制日志", style = FluentTheme.typography.caption, color = colors.onAccent, maxLines = 1, softWrap = false)
                    }
                    FluentStandardButton(
                        onClick = {
                            context.startActivity(Intent(context, CrashSafeModeActivity::class.java))
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        FluentText("进入安全模式", style = FluentTheme.typography.caption, color = colors.textPrimary, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        if (showErrorLogSheet) {
            var logText by remember { mutableStateOf(CrashLogStore.buildFullDiagnosticLog(context)) }
            FluentBottomSheet(
                visible = true,
                onDismiss = { showErrorLogSheet = false },
                title = "报错与崩溃日志",
                subtitle = "支持滚动查看、长按选择或一键复制全部日志",
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.controlFill)
                            .border(1.dp, colors.controlStroke, RoundedCornerShape(6.dp))
                            .padding(10.dp),
                    ) {
                        SelectionContainer {
                            FluentText(
                                text = logText,
                                style = FluentTheme.typography.badge.copy(
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 16.sp,
                                ),
                                color = colors.textPrimary,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .horizontalScroll(rememberScrollState()),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FluentAccentButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("FluentPlayer Diagnostic Log", logText))
                                Toast.makeText(context, "已复制完整报错日志", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                        ) {
                            FluentText("复制日志", style = FluentTheme.typography.caption, color = colors.onAccent, maxLines = 1, softWrap = false)
                        }
                        FluentStandardButton(
                            onClick = {
                                CrashLogStore.clearAllLogs(context)
                                logText = CrashLogStore.buildFullDiagnosticLog(context)
                                hasLogs = CrashLogStore.hasAnyLogs(context)
                                Toast.makeText(context, "已清空日志", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                        ) {
                            FluentText("清空日志", style = FluentTheme.typography.caption, color = colors.danger, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricTuningSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    val colors = FluentTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FluentText(label, style = FluentTheme.typography.caption, color = colors.textSecondary)
            FluentText(valueText, style = FluentTheme.typography.badge, color = colors.accent)
        }
        FluentSlider(
            value = value.coerceIn(range.start, range.endInclusive),
            valueRange = range,
            onValueChange = onChange,
            onValueChangeFinished = {},
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
        )
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = FluentTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FluentText(title, style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
            FluentText(subtitle, style = FluentTheme.typography.caption, color = colors.textSecondary)
        }
        FluentWinUiToggleSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}


@Composable
private fun PlayerBackgroundSettingsBlock(
    config: PlayerBackgroundConfig,
    onUpdate: (PlayerBackgroundConfig) -> Unit,
    onResetMode: (PlayerBackgroundMode) -> Unit,
) {
    val colors = FluentTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FluentText("播放页背景引擎", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
            FluentText(
                "三种背景各自展开专属参数面板，切换模式立即生效",
                style = FluentTheme.typography.caption,
                color = colors.textSecondary,
            )
        }

        // 1. 澎湃流体 (HyperOS Fluid / Miuix OS3)
        FluentSettingsExpander(
            title = "澎湃流体（Miuix OS3）",
            description = PlayerBackgroundMode.HYPER_FLUID.description,
            leadingIcon = FluentIcons.Sparkles,
            initiallyExpanded = config.mode == PlayerBackgroundMode.HYPER_FLUID,
            headerTrailing = {
                val active = config.mode == PlayerBackgroundMode.HYPER_FLUID
                if (active) {
                    FluentBadge("使用中")
                } else {
                    FluentStandardButton(
                        onClick = { onUpdate(config.copy(mode = PlayerBackgroundMode.HYPER_FLUID)) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        FluentText("启用", style = FluentTheme.typography.badge, color = colors.textPrimary)
                    }
                }
            },
        ) {
            FluentExpanderRow(indentWithIcon = false) {
                Column(modifier = Modifier.weight(1f)) {
                    FluentText("动态流体动画", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    FluentText("关闭后静止呈现极光帧以节省电量", style = FluentTheme.typography.caption, color = colors.textSecondary)
                }
                FluentWinUiToggleSwitch(checked = config.fluidDynamic, onCheckedChange = { onUpdate(config.copy(fluidDynamic = it)) })
            }
            FluentExpanderRow(showTopDivider = true, indentWithIcon = false) {
                Column(modifier = Modifier.weight(1f)) {
                    FluentText("跟随封面主题色", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    FluentText("关闭时使用 OS3 原版深色极光配色", style = FluentTheme.typography.caption, color = colors.textSecondary)
                }
                FluentWinUiToggleSwitch(checked = config.fluidFollowCover, onCheckedChange = { onUpdate(config.copy(fluidFollowCover = it)) })
            }
            BgSliderRow("流动速度", "${"%.2f".format(config.fluidSpeed)}x", config.fluidSpeed, 0.25f..2.5f) {
                onUpdate(config.copy(fluidSpeed = it))
            }
            BgSliderRow("色彩饱和度", "${(config.fluidSaturation * 100).toInt()}%", config.fluidSaturation, 0.5f..1.6f) {
                onUpdate(config.copy(fluidSaturation = it))
            }
            BgSliderRow("暗角压暗", "${(config.fluidDarken * 100).toInt()}%", config.fluidDarken, 0.05f..0.72f) {
                onUpdate(config.copy(fluidDarken = it))
            }
            FluentExpanderRow(showTopDivider = true, indentWithIcon = false) {
                Spacer(Modifier.weight(1f))
                FluentStandardButton(
                    onClick = { onResetMode(PlayerBackgroundMode.HYPER_FLUID) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    FluentText("恢复默认", style = FluentTheme.typography.caption, color = colors.textPrimary)
                }
            }
        }

        // 2. 封面模糊 (Cover Blur)
        FluentSettingsExpander(
            title = "封面模糊",
            description = PlayerBackgroundMode.COVER_BLUR.description,
            leadingIcon = FluentIcons.Image,
            initiallyExpanded = config.mode == PlayerBackgroundMode.COVER_BLUR,
            headerTrailing = {
                val active = config.mode == PlayerBackgroundMode.COVER_BLUR
                if (active) {
                    FluentBadge("使用中")
                } else {
                    FluentStandardButton(
                        onClick = { onUpdate(config.copy(mode = PlayerBackgroundMode.COVER_BLUR)) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        FluentText("启用", style = FluentTheme.typography.badge, color = colors.textPrimary)
                    }
                }
            },
        ) {
            BgSliderRow("模糊半径", "${config.blurRadiusDp.toInt()} dp", config.blurRadiusDp, 8f..100f) {
                onUpdate(config.copy(blurRadiusDp = it))
            }
            BgSliderRow("背景压暗", "${(config.blurDarken * 100).toInt()}%", config.blurDarken, 0.08f..0.82f) {
                onUpdate(config.copy(blurDarken = it))
            }
            BgSliderRow("色彩饱和度", "${(config.blurSaturation * 100).toInt()}%", config.blurSaturation, 0.4f..1.8f) {
                onUpdate(config.copy(blurSaturation = it))
            }
            FluentExpanderRow(showTopDivider = true, indentWithIcon = false) {
                Column(modifier = Modifier.weight(1f)) {
                    FluentText("缓慢呼吸缩放", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                    FluentText("播放时背景封面柔和缩放（1.06×–1.15×）", style = FluentTheme.typography.caption, color = colors.textSecondary)
                }
                FluentWinUiToggleSwitch(checked = config.blurBreathing, onCheckedChange = { onUpdate(config.copy(blurBreathing = it)) })
            }
            FluentExpanderRow(showTopDivider = true, indentWithIcon = false) {
                Spacer(Modifier.weight(1f))
                FluentStandardButton(
                    onClick = { onResetMode(PlayerBackgroundMode.COVER_BLUR) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    FluentText("恢复默认", style = FluentTheme.typography.caption, color = colors.textPrimary)
                }
            }
        }

        // 3. Apple 动态网格 (MeiloX inspired)
        FluentSettingsExpander(
            title = "Apple 动态（MeiloX 网格变形）",
            description = PlayerBackgroundMode.APPLE_MESH.description,
            leadingIcon = FluentIcons.Album,
            initiallyExpanded = config.mode == PlayerBackgroundMode.APPLE_MESH,
            headerTrailing = {
                val active = config.mode == PlayerBackgroundMode.APPLE_MESH
                if (active) {
                    FluentBadge("使用中")
                } else {
                    FluentStandardButton(
                        onClick = { onUpdate(config.copy(mode = PlayerBackgroundMode.APPLE_MESH)) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        FluentText("启用", style = FluentTheme.typography.badge, color = colors.textPrimary)
                    }
                }
            },
        ) {
            BgSliderRow("轨道流速", "${"%.2f".format(config.appleFlowSpeed)}x", config.appleFlowSpeed, 0.2f..2.5f) {
                onUpdate(config.copy(appleFlowSpeed = it))
            }
            BgSliderRow("网格细分", "${config.appleMeshSubdivision}", config.appleMeshSubdivision.toFloat(), 2f..12f) {
                onUpdate(config.copy(appleMeshSubdivision = it.toInt().coerceIn(2, 12)))
            }
            BgSliderRow("渲染倍率", "${(config.appleRenderScale * 100).toInt()}%", config.appleRenderScale, 0.25f..1.0f) {
                onUpdate(config.copy(appleRenderScale = it))
            }
            BgSliderRow("低频律动响应", "${(config.appleLowFreqBeat * 100).toInt()}%", config.appleLowFreqBeat, 0f..1.0f) {
                onUpdate(config.copy(appleLowFreqBeat = it))
            }
            BgSliderRow("饱和度增强", "${(config.appleSaturation * 100).toInt()}%", config.appleSaturation, 0.5f..1.8f) {
                onUpdate(config.copy(appleSaturation = it))
            }
            BgSliderRow("暗角压暗", "${(config.appleDarken * 100).toInt()}%", config.appleDarken, 0.05f..0.72f) {
                onUpdate(config.copy(appleDarken = it))
            }
            FluentExpanderRow(showTopDivider = true, indentWithIcon = false) {
                Spacer(Modifier.weight(1f))
                FluentStandardButton(
                    onClick = { onResetMode(PlayerBackgroundMode.APPLE_MESH) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    FluentText("恢复默认", style = FluentTheme.typography.caption, color = colors.textPrimary)
                }
            }
        }
    }
}

@Composable
private fun BgSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    val colors = FluentTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        FluentDivider(color = colors.divider)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                FluentText(label, style = FluentTheme.typography.bodyStrong.copy(fontSize = 13.sp), color = colors.textPrimary)
                FluentText(valueText, style = FluentTheme.typography.badge, color = colors.accent)
            }
            FluentSlider(
                value = value.coerceIn(range.start, range.endInclusive),
                onValueChange = onChange,
                onValueChangeFinished = onChange,
                valueRange = range,
            )
        }
    }
}
