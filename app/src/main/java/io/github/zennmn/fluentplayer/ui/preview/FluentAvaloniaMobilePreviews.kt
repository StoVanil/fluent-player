package io.github.zennmn.fluentplayer.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.zennmn.fluentplayer.ui.components.BlurPipeline
import io.github.zennmn.fluentplayer.ui.components.DrawerNavEntry
import io.github.zennmn.fluentplayer.ui.components.DrawerSubItem
import io.github.zennmn.fluentplayer.ui.components.FluentAboutPageContent
import io.github.zennmn.fluentplayer.ui.components.FluentAccentButton
import io.github.zennmn.fluentplayer.ui.components.FluentBadge
import io.github.zennmn.fluentplayer.ui.components.FluentCard
import io.github.zennmn.fluentplayer.ui.components.FluentCollapsingHeroHeader
import io.github.zennmn.fluentplayer.ui.components.FluentComboBox
import io.github.zennmn.fluentplayer.ui.components.FluentComboFlyoutMenu
import io.github.zennmn.fluentplayer.ui.components.FluentComboOption
import io.github.zennmn.fluentplayer.ui.components.FluentDrawerPaneContent
import io.github.zennmn.fluentplayer.ui.components.FluentExpanderRow
import io.github.zennmn.fluentplayer.ui.components.FluentIcon
import io.github.zennmn.fluentplayer.ui.components.FluentInfoBar
import io.github.zennmn.fluentplayer.ui.components.FluentMicaBackground
import io.github.zennmn.fluentplayer.ui.components.FluentPivotTabs
import io.github.zennmn.fluentplayer.ui.components.FluentSectionHeader
import io.github.zennmn.fluentplayer.ui.components.FluentSettingsCard
import io.github.zennmn.fluentplayer.ui.components.FluentSettingsExpander
import io.github.zennmn.fluentplayer.ui.components.FluentStandardButton
import io.github.zennmn.fluentplayer.ui.components.FluentSubtleIconButton
import io.github.zennmn.fluentplayer.ui.components.FluentText
import io.github.zennmn.fluentplayer.ui.components.FluentTextField
import io.github.zennmn.fluentplayer.ui.components.FluentWinUiToggleSwitch
import io.github.zennmn.fluentplayer.ui.components.FluentDivider
import io.github.zennmn.fluentplayer.ui.components.HeroBannerMode
import io.github.zennmn.fluentplayer.ui.components.HeroListeningStatsOverlay
import io.github.zennmn.fluentplayer.ui.components.LocalBlurPipeline
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme

@Composable
private fun PreviewShell(
    dark: Boolean = false,
    content: @Composable () -> Unit,
) {
    FluentTheme(
        colorSchemeModeIndex = if (dark) 2 else 1,
        accentPresetIndex = 0,
        useArtworkColor = false,
        micaTintEnabled = true,
    ) {
        CompositionLocalProvider(LocalBlurPipeline provides BlurPipeline.OFF) {
            FluentMicaBackground {
                content()
            }
        }
    }
}

/**
 * Figure 1: Basic settings with amber InfoBar, `⚡ 行为` header, WinUI 3 SettingsCard/Expander,
 * explicit `开`/`关` switches, and an expanded ComboBox flyout menu.
 */
@Preview(name = "1 · 设置与下拉菜单 (图一)", widthDp = 392, heightDp = 852, showBackground = true)
@Composable
fun Preview1_SettingsBasicAndComboBox() {
    PreviewShell(dark = false) {
        val colors = FluentTheme.colors
        val heroMenuOptions = listOf(
            FluentComboOption(HeroBannerMode.DEFAULT_RIBBON, "默认流光", FluentIcons.Sparkles),
            FluentComboOption(HeroBannerMode.CURRENT_ARTWORK, "歌曲封面", FluentIcons.Album),
            FluentComboOption(HeroBannerMode.CUSTOM_IMAGE, "自定义图片", FluentIcons.Image),
            FluentComboOption(HeroBannerMode.GRADIENT_ONLY, "仅渐变色", FluentIcons.ColorPalette),
        )
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                FluentCollapsingHeroHeader(
                    title = "基本",
                    parentTitle = "设置",
                    childTitle = "基本",
                    parentIcon = FluentIcons.Settings,
                    versionText = "v2.0.0",
                    heroEnabled = false,
                    bannerMode = HeroBannerMode.DEFAULT_RIBBON,
                    bannerBitmap = null,
                    collapseProgress = 1f,
                    onNavigationClick = {},
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FluentInfoBar(
                        message = "FluentLyric是开源免费的软件，仓库地址在 https://github.com/StoVanil/fluent-player。请勿轻信任何付费代装版本。",
                        onDismiss = {},
                    )
                    FluentSectionHeader(title = "行为", icon = FluentIcons.Flash)

                    FluentSettingsCard(
                        title = "启动时自动检查更新",
                        description = "冷启动后静默检查 GitHub Releases",
                        leadingIcon = FluentIcons.Refresh,
                        trailing = {
                            FluentWinUiToggleSwitch(checked = false, onCheckedChange = {})
                        },
                    )
                    FluentSettingsCard(
                        title = "启用抬高标题栏（图四）",
                        description = "关闭后全局使用图五紧凑收起标题栏",
                        leadingIcon = FluentIcons.Image,
                        trailing = {
                            FluentWinUiToggleSwitch(checked = true, onCheckedChange = {})
                        },
                    )
                    FluentSettingsExpander(
                        title = "标题栏与启动行为",
                        description = "选择头图来源与默认启动页面",
                        leadingIcon = FluentIcons.Link,
                        initiallyExpanded = true,
                    ) {
                        FluentExpanderRow {
                            FluentText(
                                text = "默认启动页面",
                                style = FluentTheme.typography.bodyStrong,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            FluentStandardButton(
                                onClick = {},
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                FluentText("曲库", style = FluentTheme.typography.caption, color = colors.textPrimary)
                            }
                        }
                        FluentExpanderRow(showTopDivider = true) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                FluentText("头图显示来源", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
                                FluentText("支持默认流光或本地图片", style = FluentTheme.typography.caption, color = colors.textSecondary)
                            }
                            FluentComboBox(
                                options = heroMenuOptions,
                                selectedValue = HeroBannerMode.DEFAULT_RIBBON,
                                onSelect = {},
                            )
                        }
                    }
                    FluentSettingsCard(
                        title = "安全模式",
                        description = "异常崩溃时自动回退关闭模糊与高风险输出",
                        leadingIcon = FluentIcons.Info,
                        trailing = {
                            FluentWinUiToggleSwitch(checked = false, onCheckedChange = {})
                        },
                    )
                }
            }
            // Floating WinUI 3 ComboBox flyout menu matching Figure 1 overlay position
            FluentComboFlyoutMenu(
                options = heroMenuOptions,
                selectedValue = HeroBannerMode.DEFAULT_RIBBON,
                onSelect = {},
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 562.dp, end = 24.dp),
            )
        }
    }
}

/**
 * Figure 2: Global Overlay Sidebar replacing bottom navigation bar on mobile.
 */
@Preview(name = "2 · 全局侧边栏 (图二)", widthDp = 392, heightDp = 852, showBackground = true)
@Composable
fun Preview2_GlobalOverlaySidebar() {
    PreviewShell(dark = false) {
        val colors = FluentTheme.colors
        Box(modifier = Modifier.fillMaxSize()) {
            // Underlying page dimmed behind overlay sidebar
            Column(modifier = Modifier.fillMaxSize()) {
                FluentCollapsingHeroHeader(
                    title = "基本",
                    parentTitle = "设置",
                    childTitle = "基本",
                    parentIcon = FluentIcons.Settings,
                    versionText = "v2.0.0",
                    heroEnabled = false,
                    bannerMode = HeroBannerMode.DEFAULT_RIBBON,
                    bannerBitmap = null,
                    collapseProgress = 1f,
                    onNavigationClick = {},
                )
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FluentInfoBar(message = "FluentLyric是开源免费的软件，仓库地址在 https://github.com/StoVanil/fluent-player。", onDismiss = {})
                    FluentSettingsCard(
                        title = "启用抬高标题栏",
                        description = "关闭后使用收起样式",
                        leadingIcon = FluentIcons.Image,
                        trailing = { FluentWinUiToggleSwitch(checked = true, onCheckedChange = {}) },
                    )
                    FluentSettingsCard(
                        title = "保存播放进度",
                        description = "下次打开自动恢复曲目与位置",
                        leadingIcon = FluentIcons.History,
                        trailing = { FluentWinUiToggleSwitch(checked = true, onCheckedChange = {}) },
                    )
                }
            }

            // Dim scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.scrim.copy(alpha = 0.36f)),
            )

            // Open WinUI 3 Overlay Drawer
            FluentDrawerPaneContent(
                appName = "FluentLyric",
                versionText = "v2.0.0",
                primaryEntries = listOf(
                    DrawerNavEntry(
                        id = "lib",
                        label = "曲库",
                        icon = FluentIcons.Library,
                        selected = false,
                        subItems = listOf(
                            DrawerSubItem("all", "全部曲目", false) {},
                            DrawerSubItem("dir", "文件夹", false) {},
                        ),
                        onClick = {},
                    ),
                    DrawerNavEntry(
                        id = "ncm",
                        label = "网易云",
                        icon = FluentIcons.MusicNote,
                        selected = false,
                        subItems = listOf(
                            DrawerSubItem("rec", "推荐", false) {},
                            DrawerSubItem("search", "搜索", false) {},
                            DrawerSubItem("pl", "我的歌单", false) {},
                        ),
                        onClick = {},
                    ),
                    DrawerNavEntry(
                        id = "set",
                        label = "设置",
                        icon = FluentIcons.Settings,
                        selected = true,
                        initiallyExpanded = true,
                        subItems = listOf(
                            DrawerSubItem("app", "外观与排版", true) {},
                            DrawerSubItem("lyr", "歌词渲染与交互", false) {},
                            DrawerSubItem("vip", "ViPER4Android 调音", false) {},
                            DrawerSubItem("acc", "网易云与账户", false) {},
                            DrawerSubItem("sto", "播放与存储", false) {},
                        ),
                        onClick = {},
                    ),
                ),
                quickEntries = listOf(
                    DrawerNavEntry("queue", "播放队列", FluentIcons.Queue, false) {},
                    DrawerNavEntry("stats", "听歌统计", FluentIcons.TopList, false) {},
                    DrawerNavEntry("dl", "下载管理", FluentIcons.Storage, false) {},
                    DrawerNavEntry("sleep", "定时关闭", FluentIcons.Timer, false) {},
                ),
                aboutEntry = DrawerNavEntry("about", "关于 FluentLyric", FluentIcons.Info, false) {},
                onClose = {},
                modifier = Modifier
                    .width(292.dp)
                    .fillMaxHeight(),
            )
        }
    }
}

/**
 * Figure 4: Elevated hero title bar expanded with ribbon artwork blended into page surface.
 */
@Preview(name = "3 · 抬高标题栏展开态 (图四)", widthDp = 392, heightDp = 852, showBackground = true)
@Composable
fun Preview3_HeroBannerExpanded() {
    PreviewShell(dark = false) {
        Column(modifier = Modifier.fillMaxSize()) {
            FluentCollapsingHeroHeader(
                title = "关于 FluentLyric",
                parentTitle = "设置",
                childTitle = "关于",
                parentIcon = FluentIcons.Settings,
                versionText = "v2.0.0",
                heroEnabled = true,
                bannerMode = HeroBannerMode.DEFAULT_RIBBON,
                bannerBitmap = null,
                collapseProgress = 0f,
                onNavigationClick = {},
                onToggleCollapse = {},
                bannerBrandSubtitle = "一款基于 Fluent 2 / WinUI 3 与 LyricKt 的开源播放器",
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                FluentAboutPageContent(
                    versionName = "2.0.0",
                    versionCode = 20,
                    onOpenRepo = {},
                    onOpenReleases = {},
                    onOpenIssues = {},
                    onOpenDiagnostics = {},
                    onOpenSafeMode = {},
                )
            }
        }
    }
}

/**
 * Figures 3 & 5: Collapsed compact header style (Light & Dark side by side).
 */
@Preview(name = "4a · 收起标题栏-浅色 (图三/五)", widthDp = 392, heightDp = 852, showBackground = true)
@Preview(name = "4b · 收起标题栏-深色 (图三/五)", widthDp = 392, heightDp = 852, showBackground = true, uiMode = 0x20)
@Composable
fun Preview4_HeroBannerCollapsed() {
    val isDark = android.content.res.Configuration.UI_MODE_NIGHT_YES ==
        (androidx.compose.ui.platform.LocalConfiguration.current.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK)
    PreviewShell(dark = isDark) {
        Column(modifier = Modifier.fillMaxSize()) {
            FluentCollapsingHeroHeader(
                title = "关于 FluentLyric",
                parentTitle = "设置",
                childTitle = "关于",
                parentIcon = FluentIcons.Settings,
                versionText = "v2.0.0",
                heroEnabled = true,
                bannerMode = HeroBannerMode.DEFAULT_RIBBON,
                bannerBitmap = null,
                collapseProgress = 1f,
                isManuallyCollapsed = true,
                onNavigationClick = {},
                onToggleCollapse = {},
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                FluentAboutPageContent(
                    versionName = "2.0.0",
                    versionCode = 20,
                    onOpenRepo = {},
                    onOpenReleases = {},
                    onOpenIssues = {},
                    onOpenDiagnostics = {},
                    onOpenSafeMode = {},
                )
            }
        }
    }
}

/**
 * Global application proof: Library (Light, Hero Expanded, NO bottom bar, floating mini player)
 * & NetEase (Dark, Hero Collapsed, NO bottom bar, floating mini player).
 */
@Preview(name = "5a · 全局曲库-浅色无底栏", widthDp = 392, heightDp = 852, showBackground = true)
@Preview(name = "5b · 全局网易云-深色收起无底栏", widthDp = 392, heightDp = 852, showBackground = true, uiMode = 0x20)
@Composable
fun Preview5_GlobalLibraryAndNetease() {
    val isDark = android.content.res.Configuration.UI_MODE_NIGHT_YES ==
        (androidx.compose.ui.platform.LocalConfiguration.current.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK)
    PreviewShell(dark = isDark) {
        val colors = FluentTheme.colors
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                FluentCollapsingHeroHeader(
                    title = if (isDark) "网易云" else "曲库",
                    parentTitle = if (isDark) "网易云" else "曲库",
                    childTitle = if (isDark) "推荐" else "全部曲目",
                    parentIcon = if (isDark) FluentIcons.MusicNote else FluentIcons.Library,
                    versionText = "v2.0.0",
                    heroEnabled = false,
                    bannerMode = HeroBannerMode.DEFAULT_RIBBON,
                    bannerBitmap = null,
                    collapseProgress = 1f,
                    isManuallyCollapsed = true,
                    onNavigationClick = {},
                    onToggleCollapse = if (isDark) ({}) else null,
                    bannerBrandSubtitle = "本地高解析音频 · 自动乱码修复与歌词匹配",
                    titleBadges = {
                        FluentBadge(
                            text = if (isDark) "直连" else "128 首",
                            containerColor = colors.accentContainer,
                            contentColor = colors.accent,
                        )
                    },
                    bottomBarContent = {
                        if (isDark) {
                            FluentPivotTabs(tabs = listOf("推荐", "搜索", "我的歌单"), selectedIndex = 0, onSelect = {})
                        } else {
                            FluentTextField(value = "", onValueChange = {}, placeholder = "搜索曲名、歌手或专辑...")
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FluentStandardButton(
                                    onClick = {},
                                    backgroundColor = colors.accentContainer,
                                    borderColor = colors.accent,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    FluentText("全部", style = FluentTheme.typography.caption, color = colors.accent)
                                }
                                FluentStandardButton(onClick = {}, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)) {
                                    FluentText("文件夹", style = FluentTheme.typography.caption, color = colors.textPrimary)
                                }
                                Spacer(Modifier.weight(1f))
                                FluentStandardButton(onClick = {}, contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp)) {
                                    FluentText("扫描", style = FluentTheme.typography.caption, color = colors.textPrimary)
                                }
                                FluentAccentButton(onClick = {}, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)) {
                                    FluentText("导入", style = FluentTheme.typography.caption, color = colors.onAccent)
                                }
                            }
                        }
                    },
                )

                val sampleTracks = listOf(
                    Triple("晨光扫光演示曲", "LyricKt Demo Synth", "FLAC · 48kHz"),
                    Triple("夜航星", "不才", "Hi-Res · 96kHz"),
                    Triple("余白を抱えてる", "thom", "MP3 · 320k"),
                    Triple("Flash Funk", "Marshmello", "FLAC · 44.1kHz"),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .padding(bottom = 82.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    sampleTracks.forEachIndexed { idx, (t, a, badge) ->
                        FluentCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = if (idx == 0) colors.accent.copy(alpha = 0.5f) else colors.cardStroke,
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.accentContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FluentIcon(
                                        imageVector = FluentIcons.MusicNote,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    FluentText(t, style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    FluentText(a, style = FluentTheme.typography.caption, color = colors.textSecondary, maxLines = 1)
                                }
                                FluentBadge(text = badge, containerColor = colors.controlFill, contentColor = colors.textSecondary)
                            }
                        }
                    }
                }
            }

            // Floating mini player capsule (no bottom navigation bar!)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.flyoutSurface)
                    .border(1.dp, colors.flyoutBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.accentContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    FluentIcon(FluentIcons.Album, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    FluentText("晨光扫光演示曲", style = FluentTheme.typography.bodyStrong.copy(fontSize = 13.sp), color = colors.textPrimary, maxLines = 1)
                    FluentText("LyricKt Demo Synth · 逐字 TTML", style = FluentTheme.typography.badge, color = colors.textSecondary, maxLines = 1)
                }
                FluentSubtleIconButton(onClick = {}, imageVector = FluentIcons.Pause, contentDescription = "暂停", tint = colors.textPrimary, size = 34.dp, iconSize = 17.dp)
                FluentSubtleIconButton(onClick = {}, imageVector = FluentIcons.SkipNext, contentDescription = "下一首", tint = colors.textPrimary, size = 34.dp, iconSize = 17.dp)
            }
        }
    }
}

/**
 * Full NetEase Recommend Feed matching uploaded Figure 1 layout:
 * - Listening statistics embedded directly in the elevated hero header (comment #1)
 * - Standalone stats card removed from feed body (comment #2)
 * - Seamless DstIn fade header (comment #3)
 * - 晚上好 portrait hero row -> 雷达歌单 -> 推荐歌单 -> 排行榜 -> 听过的 xxx 为你定制 -> 歌单 -> 根据你喜爱的歌曲推荐
 */
@Preview(name = "6a · 推荐流-浅色 (头图听歌统计)", widthDp = 392, heightDp = 1580, showBackground = true)
@Preview(name = "6b · 推荐流-深色 (收起头图)", widthDp = 392, heightDp = 1580, showBackground = true, uiMode = 0x20)
@Composable
fun Preview6_NeteaseRecommendFeed() {
    val isDark = android.content.res.Configuration.UI_MODE_NIGHT_YES ==
        (androidx.compose.ui.platform.LocalConfiguration.current.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK)
    PreviewShell(dark = isDark) {
        val colors = FluentTheme.colors
        val cardShape = RoundedCornerShape(8.dp)
        val portraitShape = RoundedCornerShape(10.dp)
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                FluentCollapsingHeroHeader(
                    title = "网易云",
                    parentTitle = "网易云",
                    childTitle = "推荐",
                    parentIcon = FluentIcons.MusicNote,
                    versionText = "v2.0.0",
                    heroEnabled = true,
                    bannerMode = HeroBannerMode.DEFAULT_RIBBON,
                    bannerBitmap = null,
                    collapseProgress = if (isDark) 1f else 0f,
                    isManuallyCollapsed = isDark,
                    onNavigationClick = {},
                    onToggleCollapse = {},
                    heroOverlayContent = {
                        HeroListeningStatsOverlay(
                            slideTitle = "听歌统计",
                            slideValue = "累计 428 分钟 · 96 次",
                            slideSubtitle = "点击查看完整本地与网易云听歌记录",
                            slideIndex = 0,
                            onPrev = {},
                            onNext = {},
                            onClick = {},
                        )
                    },
                    titleBadges = {
                        FluentBadge(
                            text = "直连",
                            containerColor = colors.accentContainer,
                            contentColor = colors.accent,
                        )
                        FluentBadge(
                            text = "共享 VIP",
                            containerColor = colors.accentContainer,
                            contentColor = colors.accent,
                        )
                    },
                    bottomBarContent = {
                        FluentPivotTabs(
                            tabs = listOf("推荐", "搜索", "我的歌单"),
                            selectedIndex = 0,
                            onSelect = {},
                        )
                    },
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 14.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    // 1. 晚上好 + Portrait Hero Row
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        FluentText(
                            text = "晚上好",
                            style = FluentTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            listOf(
                                Triple("12-26", "符合你口味的新鲜好歌", listOf(Color(0xFF3E618C), Color(0xFF1C2D42))),
                                Triple("私人雷达", "你爱的歌值得反复聆听", listOf(Color(0xFF834A6C), Color(0xFF3D2234))),
                                Triple("私人 FM", "无限随心漫游电台", listOf(Color(0xFF2D6A62), Color(0xFF163833))),
                            ).forEachIndexed { idx, (badge, desc, grad) ->
                                Box(
                                    modifier = Modifier
                                        .width(214.dp)
                                        .height(250.dp)
                                        .clip(portraitShape)
                                        .background(Brush.verticalGradient(grad))
                                        .border(1.dp, colors.cardStroke, portraitShape),
                                ) {
                                    // White label card footer (Comment #5)
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .fillMaxWidth()
                                            .background(Color.White.copy(alpha = 0.94f))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            FluentIcon(
                                                imageVector = when (idx) {
                                                    0 -> FluentIcons.Sparkles
                                                    1 -> FluentIcons.HeartFilled
                                                    else -> FluentIcons.Cloud
                                                },
                                                contentDescription = null,
                                                tint = Color(0xFF525252),
                                                modifier = Modifier.size(13.dp),
                                            )
                                            FluentText(badge, style = FluentTheme.typography.caption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium), color = Color(0xFF525252))
                                        }
                                        FluentText(desc, style = FluentTheme.typography.subtitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold), color = Color(0xFF1A1A1A), maxLines = 2)
                                    }
                                }
                            }
                        }
                    }

                    // 2. 雷达歌单
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FluentText("雷达歌单", style = FluentTheme.typography.title.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold), color = colors.textPrimary, modifier = Modifier.padding(horizontal = 16.dp))
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            listOf(
                                Triple("私人雷达", "今天《詩をひとつまみ》...", "257.0亿"),
                                Triple("日系私人雷达", "日系私人雷达 | 最懂你...", "9444万"),
                                Triple("华语私人雷达", "I Wanna Go...", "27.6亿"),
                            ).forEachIndexed { idx, (name, sub, plays) ->
                                val bgGrad = listOf(
                                    listOf(Color(0xFF6B3E52), Color(0xFF2D1B25)),
                                    listOf(Color(0xFFD8E4F2), Color(0xFF9EB4CC)),
                                    listOf(Color(0xFF334E68), Color(0xFF102A43)),
                                )[idx]
                                Column(modifier = Modifier.width(132.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(132.dp)
                                            .clip(cardShape)
                                            .background(Brush.linearGradient(bgGrad))
                                            .border(1.dp, colors.cardStroke, cardShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        FluentIcon(FluentIcons.MusicNote, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(28.dp))
                                    }
                                    FluentText(name, style = FluentTheme.typography.caption.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium), color = colors.textPrimary, maxLines = 1)
                                    FluentText(sub, style = FluentTheme.typography.badge.copy(fontSize = 11.sp), color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    FluentText(plays, style = FluentTheme.typography.badge.copy(fontSize = 10.5.sp), color = colors.textTertiary, maxLines = 1)
                                }
                            }
                        }
                    }

                    // 3. 推荐歌单
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FluentText("推荐歌单", style = FluentTheme.typography.title.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold), color = colors.textPrimary, modifier = Modifier.padding(horizontal = 16.dp))
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            listOf(
                                Triple("由本人发布歌词，翻译的歌", "1.9万", listOf(Color(0xFF9C7295), Color(0xFF4F3853))),
                                Triple("各位实况主播背景音乐【BGM】", "18.6万", listOf(Color(0xFF4A6B4A), Color(0xFF213621))),
                                Triple("纯音乐沉浸精选", "6.3万", listOf(Color(0xFF4C515A), Color(0xFF1F242B))),
                            ).forEach { (name, plays, grad) ->
                                Column(modifier = Modifier.width(132.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(132.dp)
                                            .clip(cardShape)
                                            .background(Brush.linearGradient(grad))
                                            .border(1.dp, colors.cardStroke, cardShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        FluentIcon(FluentIcons.Album, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(28.dp))
                                    }
                                    FluentText(name, style = FluentTheme.typography.caption.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium), color = colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    FluentText(plays, style = FluentTheme.typography.badge.copy(fontSize = 10.5.sp), color = colors.textTertiary, maxLines = 1)
                                }
                            }
                        }
                    }

                    // 4. 排行榜
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FluentText("排行榜", style = FluentTheme.typography.title.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold), color = colors.textPrimary, modifier = Modifier.padding(horizontal = 16.dp))
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            listOf(
                                "电音榜" to listOf(Color(0xFF4CD964), Color(0xFF1F9D55)),
                                "ACG榜" to listOf(Color(0xFFFF8AC6), Color(0xFFE04FB3)),
                                "日本公信榜" to listOf(Color(0xFF4CA9FF), Color(0xFF28489C)),
                            ).forEach { (chart, grad) ->
                                Column(modifier = Modifier.width(132.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(132.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Brush.linearGradient(grad))
                                            .border(1.dp, colors.cardStroke, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.28f), Color.Transparent))),
                                        )
                                        FluentText(chart, style = FluentTheme.typography.title.copy(fontWeight = FontWeight.Bold, fontSize = 19.sp), color = Color.White, maxLines = 1)
                                    }
                                    FluentText(chart, style = FluentTheme.typography.caption.copy(fontSize = 12.5.sp), color = colors.textPrimary, maxLines = 1)
                                }
                            }
                        }
                    }

                    // 5. 听过的 Youngso Kim 为你定制 (3-row borderless with indented dividers + ...)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp)) {
                        FluentText("听过的 Youngso Kim 为你定制", style = FluentTheme.typography.title.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold), color = colors.textPrimary)
                        listOf(
                            "Passion" to "Youngso Kim",
                            "Like A Star" to "Youngso Kim",
                            "1993" to "Tony Anderson",
                        ).forEachIndexed { idx, (song, artist) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.accentContainer)
                                        .border(1.dp, colors.cardStroke, RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FluentIcon(FluentIcons.MusicNote, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    FluentText(song, style = FluentTheme.typography.bodyStrong.copy(fontSize = 13.5.sp), color = colors.textPrimary, maxLines = 1)
                                    FluentText(artist, style = FluentTheme.typography.caption.copy(fontSize = 11.5.sp), color = colors.textSecondary, maxLines = 1)
                                }
                                FluentIcon(FluentIcons.MoreHorizontal, null, tint = colors.textSecondary, modifier = Modifier.size(17.dp))
                            }
                            if (idx < 2) {
                                FluentDivider(color = colors.divider, modifier = Modifier.padding(start = 56.dp))
                            }
                        }
                    }

                    // 6. 歌单
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FluentText("歌单", style = FluentTheme.typography.title.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold), color = colors.textPrimary, modifier = Modifier.padding(horizontal = 16.dp))
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            listOf(
                                "我喜欢的音乐" to listOf(Color(0xFF475569), Color(0xFF1E293B)),
                                "ヨルシカ、Kobaryo 精选" to listOf(Color(0xFF334155), Color(0xFF0F172A)),
                                "深夜自习歌单" to listOf(Color(0xFF2C5E50), Color(0xFF123029)),
                            ).forEach { (name, grad) ->
                                Column(modifier = Modifier.width(132.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(132.dp)
                                            .clip(cardShape)
                                            .background(Brush.linearGradient(grad))
                                            .border(1.dp, colors.cardStroke, cardShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        FluentIcon(FluentIcons.HeartFilled, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(26.dp))
                                    }
                                    FluentText(name, style = FluentTheme.typography.caption.copy(fontSize = 12.5.sp), color = colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    // 7. 根据你喜爱的歌曲推荐 (leading gold star)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp)) {
                        FluentText("根据你喜爱的歌曲推荐", style = FluentTheme.typography.title.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold), color = colors.textPrimary)
                        listOf(
                            "悪魔の子" to "ヒグチアイ",
                            "幽霊東京 - STUDY WITH MIKU" to "STUDY WITH MIKU",
                            "my love" to "Deister Orchestra",
                        ).forEachIndexed { idx, (song, artist) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FluentText(
                                    text = if (idx == 0) "★" else " ",
                                    style = FluentTheme.typography.badge.copy(fontSize = 11.sp),
                                    color = Color(0xFFEAB308),
                                    modifier = Modifier.width(14.dp),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.accentContainer)
                                        .border(1.dp, colors.cardStroke, RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FluentIcon(FluentIcons.MusicNote, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    FluentText(song, style = FluentTheme.typography.bodyStrong.copy(fontSize = 13.5.sp), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    FluentText(artist, style = FluentTheme.typography.caption.copy(fontSize = 11.5.sp), color = colors.textSecondary, maxLines = 1)
                                }
                                FluentIcon(FluentIcons.MoreHorizontal, null, tint = colors.textSecondary, modifier = Modifier.size(17.dp))
                            }
                            if (idx < 2) {
                                FluentDivider(color = colors.divider, modifier = Modifier.padding(start = 70.dp))
                            }
                        }
                    }
                }
            }

            // Floating mini player capsule (no bottom navigation bar!)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.flyoutSurface)
                    .border(1.dp, colors.flyoutBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.accentContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    FluentIcon(FluentIcons.Album, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    FluentText("悪魔の子", style = FluentTheme.typography.bodyStrong.copy(fontSize = 13.sp), color = colors.textPrimary, maxLines = 1)
                    FluentText("ヒグチアイ · 网易云 YRC 逐字", style = FluentTheme.typography.badge, color = colors.textSecondary, maxLines = 1)
                }
                FluentSubtleIconButton(onClick = {}, imageVector = FluentIcons.Pause, contentDescription = "暂停", tint = colors.textPrimary, size = 34.dp, iconSize = 17.dp)
                FluentSubtleIconButton(onClick = {}, imageVector = FluentIcons.SkipNext, contentDescription = "下一首", tint = colors.textPrimary, size = 34.dp, iconSize = 17.dp)
            }
        }
    }
}

/**
 * Now Playing page previews (Cover mode & Word-by-word Lyrics mode side by side).
 */
@Preview(name = "7a · 播放页-封面模式", widthDp = 392, heightDp = 852, showBackground = true)
@Preview(name = "7b · 播放页-歌词模式", widthDp = 392, heightDp = 852, showBackground = true, uiMode = 0x20)
@Composable
fun Preview7_NowPlayingFluent() {
    val isLyricsMode = android.content.res.Configuration.UI_MODE_NIGHT_YES ==
        (androidx.compose.ui.platform.LocalConfiguration.current.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK)
    PreviewShell(dark = true) {
        val bgGradient = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1D3A4F),
                Color(0xFF122331),
                Color(0xFF0C1219),
            ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgGradient),
        ) {
            // Subtle ambient glow mimicking Miuix OS3 Now Playing backdrop
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF3E9DC7).copy(alpha = 0.28f), Color.Transparent),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.36f)),
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        FluentIcon(FluentIcons.ChevronDown, "收起播放页", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    FluentPivotTabs(
                        tabs = listOf("专辑", "歌词"),
                        selectedIndex = if (isLyricsMode) 1 else 0,
                        onSelect = {},
                        containerColor = Color.White.copy(alpha = 0.10f),
                        selectedTabColor = Color.White.copy(alpha = 0.20f),
                        borderColor = Color.White.copy(alpha = 0.14f),
                        activeTextColor = Color.White,
                        inactiveTextColor = Color.White.copy(alpha = 0.65f),
                        accentColor = Color(0xFF60CDFF),
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        FluentIcon(FluentIcons.MoreHorizontal, "更多", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                if (!isLyricsMode) {
                    Spacer(Modifier.weight(0.9f))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(312.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF4CA9FF), Color(0xFF28587A), Color(0xFF132738)),
                                    ),
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                FluentIcon(FluentIcons.MusicNote, null, tint = Color.White.copy(alpha = 0.90f), modifier = Modifier.size(64.dp))
                                FluentText("7 days to know", style = FluentTheme.typography.subtitle, color = Color.White.copy(alpha = 0.85f))
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            FluentText(
                                text = "余白を抱えてる",
                                style = FluentTheme.typography.titleLarge.copy(fontSize = 23.sp, fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            FluentText(
                                text = "thom — 7 days to know",
                                style = FluentTheme.typography.body.copy(fontSize = 14.sp),
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            FluentIcon(FluentIcons.HeartFilled, "取消收藏", tint = Color(0xFF60CDFF), modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FluentBadge("FLAC", containerColor = Color.White.copy(alpha = 0.12f), contentColor = Color.White.copy(alpha = 0.88f))
                        FluentBadge("48.0 kHz", containerColor = Color.White.copy(alpha = 0.12f), contentColor = Color.White.copy(alpha = 0.88f))
                        FluentBadge("网易云 YRC · 逐字", containerColor = Color(0xFF60CDFF).copy(alpha = 0.22f), contentColor = Color(0xFF8CE0FF))
                    }
                } else {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF4CA9FF), Color(0xFF1F4C6B))))
                                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            FluentIcon(FluentIcons.MusicNote, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            FluentText("余白を抱えてる", style = FluentTheme.typography.subtitle, color = Color.White, maxLines = 1)
                            FluentText("thom — 7 days to know", style = FluentTheme.typography.caption, color = Color.White.copy(alpha = 0.68f), maxLines = 1)
                        }
                        FluentIcon(FluentIcons.HeartFilled, "取消收藏", tint = Color(0xFF60CDFF), modifier = Modifier.size(20.dp))
                    }

                    Spacer(Modifier.height(18.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            FluentText("あなたのことを 忘れて", style = FluentTheme.typography.title.copy(fontSize = 20.sp), color = Color.White.copy(alpha = 0.24f))
                            FluentText("渐渐遗忘了关于你的事", style = FluentTheme.typography.body.copy(fontSize = 13.sp), color = Color.White.copy(alpha = 0.18f))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            FluentText("気づけば また 独りきり", style = FluentTheme.typography.title.copy(fontSize = 21.sp), color = Color.White.copy(alpha = 0.45f))
                            FluentText("不自觉又独自一人", style = FluentTheme.typography.body.copy(fontSize = 13.5.sp), color = Color.White.copy(alpha = 0.34f))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            FluentText("余白を 抱えてる", style = FluentTheme.typography.titleLarge.copy(fontSize = 27.sp, fontWeight = FontWeight.Bold), color = Color.White)
                            FluentText("心中怀抱着空白", style = FluentTheme.typography.bodyStrong.copy(fontSize = 15.5.sp), color = Color.White.copy(alpha = 0.84f))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            FluentText("はじめましてと さよならの", style = FluentTheme.typography.title.copy(fontSize = 21.sp), color = Color.White.copy(alpha = 0.44f))
                            FluentText("在初见与告别之间", style = FluentTheme.typography.body.copy(fontSize = 13.5.sp), color = Color.White.copy(alpha = 0.32f))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            FluentText("間で 転んだ かさぶたを", style = FluentTheme.typography.title.copy(fontSize = 20.sp), color = Color.White.copy(alpha = 0.22f))
                            FluentText("跌倒留下的那道结痂", style = FluentTheme.typography.body.copy(fontSize = 13.sp), color = Color.White.copy(alpha = 0.16f))
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.20f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.38f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.90f)),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        FluentText("01:18", style = FluentTheme.typography.badge, color = Color.White.copy(alpha = 0.72f))
                        FluentText("03:24", style = FluentTheme.typography.badge, color = Color.White.copy(alpha = 0.72f))
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FluentIcon(FluentIcons.RepeatAll, "循环", tint = Color.White.copy(alpha = 0.74f), modifier = Modifier.size(21.dp))
                    FluentIcon(FluentIcons.SkipPrevious, "上一首", tint = Color.White, modifier = Modifier.size(30.dp))
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF60CDFF)),
                        contentAlignment = Alignment.Center,
                    ) {
                        FluentIcon(FluentIcons.Pause, "暂停", tint = Color(0xFF0A1926), modifier = Modifier.size(28.dp))
                    }
                    FluentIcon(FluentIcons.SkipNext, "下一首", tint = Color.White, modifier = Modifier.size(30.dp))
                    FluentText("1.0x", style = FluentTheme.typography.bodyStrong, color = Color.White.copy(alpha = 0.80f))
                }

                Spacer(Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "队列" to FluentIcons.Queue,
                        "歌词" to FluentIcons.Lyrics,
                        "调音" to FluentIcons.Equalizer,
                        "评论" to FluentIcons.Comment,
                    ).forEach { (label, icon) ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FluentIcon(icon, label, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            FluentText(label, style = FluentTheme.typography.badge, color = Color.White.copy(alpha = 0.88f), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
