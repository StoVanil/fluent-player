package io.github.zennmn.fluentplayer.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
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
import io.github.zennmn.fluentplayer.ui.components.FluentDivider
import io.github.zennmn.fluentplayer.ui.components.FluentDrawerPaneContent
import io.github.zennmn.fluentplayer.ui.components.FluentIcon
import io.github.zennmn.fluentplayer.ui.components.FluentInfoBar
import io.github.zennmn.fluentplayer.ui.components.FluentMicaBackground
import io.github.zennmn.fluentplayer.ui.components.FluentPadFloatingDrawerPanel
import io.github.zennmn.fluentplayer.ui.components.FluentPivotTabs
import io.github.zennmn.fluentplayer.ui.components.FluentSectionHeader
import io.github.zennmn.fluentplayer.ui.components.FluentSettingsCard
import io.github.zennmn.fluentplayer.ui.components.FluentStandardButton
import io.github.zennmn.fluentplayer.ui.components.FluentSubtleIconButton
import io.github.zennmn.fluentplayer.ui.components.FluentText
import io.github.zennmn.fluentplayer.ui.components.FluentTextField
import io.github.zennmn.fluentplayer.ui.components.FluentWinUiToggleSwitch
import io.github.zennmn.fluentplayer.ui.components.HeroBannerMode
import io.github.zennmn.fluentplayer.ui.components.HeroListeningStatsOverlay
import io.github.zennmn.fluentplayer.ui.components.LocalBlurPipeline
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import io.github.zennmn.fluentplayer.ui.theme.FluentLayoutClass
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import io.github.zennmn.fluentplayer.ui.theme.LocalFluentWindowInfo
import io.github.zennmn.fluentplayer.ui.theme.resolveFluentWindowInfo

@Composable
private fun MatrixShell(
    dark: Boolean = false,
    content: @Composable (layoutClass: FluentLayoutClass, isCompactRail: Boolean) -> Unit,
) {
    FluentTheme(
        colorSchemeModeIndex = if (dark) 2 else 1,
        accentPresetIndex = 0,
        useArtworkColor = false,
        micaTintEnabled = true,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val info = resolveFluentWindowInfo(maxWidth.value, maxHeight.value)
            CompositionLocalProvider(
                LocalBlurPipeline provides BlurPipeline.OFF,
                LocalFluentWindowInfo provides info,
            ) {
                FluentMicaBackground {
                    content(info.layoutClass, !info.expandSideNavByDefault)
                }
            }
        }
    }
}

@Composable
private fun CompactWinUiRail(selectedIndex: Int) {
    val colors = FluentTheme.colors
    val items = listOf(
        FluentIcons.Library to "曲库",
        FluentIcons.MusicNote to "网易云",
        FluentIcons.Settings to "设置",
    )
    Row(
        modifier = Modifier
            .width(66.dp)
            .fillMaxHeight()
            .background(colors.flyoutSurface),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center,
            ) {
                FluentIcon(FluentIcons.Navigation, "展开", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(4.dp))
            items.forEachIndexed { idx, (icon, label) ->
                val selected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .size(width = 54.dp, height = 50.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) colors.controlFillHover else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 2.dp)
                                .width(3.dp)
                                .height(18.dp)
                                .clip(CircleShape)
                                .background(colors.accent),
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        FluentIcon(icon, label, tint = if (selected) colors.accent else colors.textSecondary, modifier = Modifier.size(18.dp))
                        FluentText(label.take(3), style = FluentTheme.typography.badge.copy(fontSize = 10.sp), color = if (selected) colors.accent else colors.textSecondary)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.accentContainer),
                contentAlignment = Alignment.Center,
            ) {
                FluentIcon(FluentIcons.Lyrics, "播放页", tint = colors.accent, modifier = Modifier.size(16.dp))
            }
        }
        Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(colors.divider))
    }
}

@Composable
private fun AdaptiveSidePane(selectedIndex: Int, expanded: Boolean) {
    if (!expanded) {
        CompactWinUiRail(selectedIndex)
        return
    }
    FluentDrawerPaneContent(
        appName = "FluentLyric",
        versionText = "v2.0.0",
        primaryEntries = listOf(
            DrawerNavEntry("lib", "曲库", FluentIcons.Library, selectedIndex == 0, listOf(DrawerSubItem("a", "全部曲目", selectedIndex == 0) {}, DrawerSubItem("f", "文件夹", false) {}), selectedIndex == 0) {},
            DrawerNavEntry("ncm", "网易云", FluentIcons.MusicNote, selectedIndex == 1, listOf(DrawerSubItem("r", "推荐", selectedIndex == 1) {}, DrawerSubItem("s", "搜索", false) {}, DrawerSubItem("p", "我的歌单", false) {}), selectedIndex == 1) {},
            DrawerNavEntry("set", "设置", FluentIcons.Settings, selectedIndex == 2, listOf(DrawerSubItem("ap", "外观与排版", selectedIndex == 2) {}, DrawerSubItem("ly", "歌词渲染", false) {}, DrawerSubItem("vi", "调音", false) {}), selectedIndex == 2) {},
        ),
        quickEntries = listOf(
            DrawerNavEntry("q", "播放队列", FluentIcons.Queue, false) {},
            DrawerNavEntry("st", "听歌统计", FluentIcons.TopList, false) {},
            DrawerNavEntry("dl", "下载管理", FluentIcons.Storage, false) {},
        ),
        aboutEntry = DrawerNavEntry("ab", "关于 FluentLyric", FluentIcons.Info, false) {},
        onClose = {},
        modifier = Modifier.width(216.dp).fillMaxHeight(),
    )
}

@Composable
private fun DockedDesktopTransportBar(compact: Boolean) {
    val colors = FluentTheme.colors
    Column(modifier = Modifier.fillMaxWidth().background(colors.flyoutSurface)) {
        FluentDivider(color = colors.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 52.dp else 66.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 34.dp else 44.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.accentContainer),
                contentAlignment = Alignment.Center,
            ) {
                FluentIcon(FluentIcons.Album, null, tint = colors.accent, modifier = Modifier.size(if (compact) 16.dp else 20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                FluentText("余白を抱えてる", style = FluentTheme.typography.bodyStrong.copy(fontSize = if (compact) 12.5.sp else 13.5.sp), color = colors.textPrimary, maxLines = 1)
                FluentText("thom · YRC 逐字", style = FluentTheme.typography.badge, color = colors.textSecondary, maxLines = 1)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 14.dp)) {
                FluentIcon(FluentIcons.SkipPrevious, "上一首", tint = colors.textPrimary, modifier = Modifier.size(19.dp))
                Box(
                    modifier = Modifier.size(if (compact) 32.dp else 38.dp).clip(RoundedCornerShape(8.dp)).background(colors.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    FluentIcon(FluentIcons.Pause, "暂停", tint = colors.onAccent, modifier = Modifier.size(17.dp))
                }
                FluentIcon(FluentIcons.SkipNext, "下一首", tint = colors.textPrimary, modifier = Modifier.size(19.dp))
            }
            if (!compact) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FluentText("01:18", style = FluentTheme.typography.badge, color = colors.textSecondary)
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.width(120.dp).height(3.dp).clip(CircleShape).background(colors.textTertiary.copy(alpha = 0.28f))) {
                        Box(modifier = Modifier.fillMaxWidth(0.4f).fillMaxHeight().clip(CircleShape).background(colors.accent))
                    }
                    Spacer(Modifier.width(8.dp))
                    FluentText("03:24", style = FluentTheme.typography.badge, color = colors.textSecondary)
                    Spacer(Modifier.width(12.dp))
                    FluentIcon(FluentIcons.Queue, "队列", tint = colors.textSecondary, modifier = Modifier.size(17.dp))
                }
            } else {
                FluentIcon(FluentIcons.Queue, "队列", tint = colors.textSecondary, modifier = Modifier.size(17.dp))
            }
        }
    }
}

/**
 * Pad Floating Drawer for Now Playing: no floating pill bar above and no dimming scrim mask behind.
 * Shows the crisp Pad Now Playing page directly underneath the centered floating drawer panel.
 */
@Preview(name = "8a · Pad横屏-悬浮抽屉-浅色", widthDp = 1200, heightDp = 760, showBackground = true)
@Preview(name = "8b · Pad横屏-悬浮抽屉-深色", widthDp = 1200, heightDp = 760, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "8c · Pad竖屏-悬浮抽屉-浅色", widthDp = 768, heightDp = 1024, showBackground = true)
@Composable
fun Preview8_PadFloatingDrawer() {
    val isDark = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    MatrixShell(dark = isDark) { layoutClass, _ ->
        val colors = FluentTheme.colors
        val isStacked = layoutClass == FluentLayoutClass.TABLET_PORTRAIT
        Box(modifier = Modifier.fillMaxSize()) {
            // Crisp unmasked Now Playing page directly behind the floating drawer
            NowPlayingSceneContent(
                isStacked = isStacked,
                isPhoneLandscape = false,
                dark = isDark,
                centerVertically = false,
            )

            // Centered wide floating drawer panel directly over Now Playing (no top pill, no scrim)
            FluentPadFloatingDrawerPanel(
                title = "高级设置",
                icon = FluentIcons.Lyrics,
                tabs = listOf("歌词样式", "调音设置", "高级设置"),
                selectedTabIndex = 2,
                onSelectTab = {},
                onDismiss = {},
                headerTrailing = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .border(1.2.dp, colors.textSecondary, RoundedCornerShape(3.dp)),
                        )
                        FluentText("按规则隐藏", style = FluentTheme.typography.caption, color = colors.textPrimary)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(if (isStacked) 0.90f else 0.84f)
                    .widthIn(max = 880.dp)
                    .height(if (isStacked) 468.dp else 440.dp),
            ) {
                FluentSectionHeader(title = "外观", icon = FluentIcons.ColorPalette)

                // Opacity slider card
                FluentSettingsCard(
                    title = "不透明度",
                    description = "控制浮层与抽屉背景的整体不透明度。",
                    leadingIcon = FluentIcons.Sparkles,
                    trailing = {
                        Box(
                            modifier = Modifier.width(190.dp).height(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(colors.textTertiary.copy(alpha = 0.25f))) {
                                Box(modifier = Modifier.fillMaxWidth(0.92f).fillMaxHeight().clip(CircleShape).background(colors.accent))
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 6.dp)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .border(1.dp, colors.controlStroke, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(colors.accent))
                            }
                        }
                    },
                )

                FluentSettingsCard(
                    title = "自定义背景颜色",
                    description = "当前抽屉背景颜色，禁用时将使用上级默认值。",
                    leadingIcon = FluentIcons.ColorPalette,
                    trailing = { FluentWinUiToggleSwitch(checked = false, onCheckedChange = {}) },
                )
                FluentSettingsCard(
                    title = "自定义背景不透明度",
                    description = "当前抽屉背景的不透明度，禁用时将使用上级默认值。",
                    leadingIcon = FluentIcons.Image,
                    trailing = { FluentWinUiToggleSwitch(checked = false, onCheckedChange = {}) },
                )
                FluentSettingsCard(
                    title = "自定义背景圆角半径",
                    description = "当前抽屉背景圆角半径，调至最大数值时左右边缘为半圆。",
                    leadingIcon = FluentIcons.ViewGrid,
                    trailing = { FluentWinUiToggleSwitch(checked = false, onCheckedChange = {}) },
                )
            }
        }
    }
}

/**
 * Library across Pad Landscape, Pad Portrait, and Phone Landscape (no big hero banner).
 */
@Preview(name = "9a · 曲库-Pad横屏", widthDp = 1200, heightDp = 760, showBackground = true)
@Preview(name = "9b · 曲库-Pad竖屏", widthDp = 768, heightDp = 1024, showBackground = true)
@Preview(name = "9c · 曲库-手机横屏", widthDp = 852, heightDp = 392, showBackground = true)
@Composable
fun Preview9_LibraryAllFormFactors() {
    MatrixShell(dark = false) { layoutClass, isCompactRail ->
        val colors = FluentTheme.colors
        val isPhoneLandscape = layoutClass == FluentLayoutClass.PHONE_LANDSCAPE
        val cols = when (layoutClass) {
            FluentLayoutClass.TABLET_LANDSCAPE -> 3
            else -> 2
        }
        val tracks = listOf(
            Triple("晨光扫光演示曲", "LyricKt Demo Synth", "FLAC · 48kHz"),
            Triple("夜航星", "不才", "Hi-Res · 96kHz"),
            Triple("余白を抱えてる", "thom", "MP3 · 320k"),
            Triple("Flash Funk", "Marshmello", "FLAC · 44.1kHz"),
            Triple("悪魔の子", "ヒグチアイ", "YRC 逐字"),
            Triple("幽霊東京", "STUDY WITH MIKU", "FLAC · 48kHz"),
        )
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                AdaptiveSidePane(selectedIndex = 0, expanded = !isCompactRail)
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    FluentCollapsingHeroHeader(
                        title = "曲库",
                        parentTitle = "曲库",
                        childTitle = "全部曲目",
                        parentIcon = FluentIcons.Library,
                        versionText = "v2.0.0",
                        heroEnabled = false,
                        bannerMode = HeroBannerMode.DEFAULT_RIBBON,
                        bannerBitmap = null,
                        collapseProgress = 1f,
                        onNavigationClick = {},
                        titleBadges = { FluentBadge("128 首") },
                        bottomBarContent = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FluentTextField(value = "", onValueChange = {}, placeholder = "搜索曲名、歌手或专辑...", modifier = Modifier.weight(1f))
                                FluentStandardButton(onClick = {}, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)) {
                                    FluentText("扫描", style = FluentTheme.typography.caption, color = colors.textPrimary)
                                }
                                FluentAccentButton(onClick = {}, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) {
                                    FluentText("导入", style = FluentTheme.typography.caption, color = colors.onAccent)
                                }
                            }
                        },
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        itemsIndexed(tracks) { idx, (t, a, badge) ->
                            FluentCard(
                                borderColor = if (idx == 0) colors.accent.copy(alpha = 0.5f) else colors.cardStroke,
                                contentPadding = PaddingValues(12.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(modifier = Modifier.size(42.dp).clip(RoundedCornerShape(6.dp)).background(colors.accentContainer), contentAlignment = Alignment.Center) {
                                        FluentIcon(FluentIcons.MusicNote, null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        FluentText(t, style = FluentTheme.typography.bodyStrong, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        FluentText(a, style = FluentTheme.typography.caption, color = colors.textSecondary, maxLines = 1)
                                    }
                                    FluentBadge(badge, containerColor = colors.controlFill, contentColor = colors.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
            DockedDesktopTransportBar(compact = isPhoneLandscape)
        }
    }
}

/**
 * NetEase Recommend Feed across Pad Landscape, Pad Portrait, and Phone Landscape.
 */
@Preview(name = "10a · 推荐流-Pad横屏", widthDp = 1200, heightDp = 760, showBackground = true)
@Preview(name = "10b · 推荐流-Pad竖屏", widthDp = 768, heightDp = 1024, showBackground = true)
@Preview(name = "10c · 推荐流-手机横屏", widthDp = 852, heightDp = 392, showBackground = true)
@Composable
fun Preview10_NeteaseRecommendAllFormFactors() {
    MatrixShell(dark = false) { layoutClass, isCompactRail ->
        val colors = FluentTheme.colors
        val isPhoneLandscape = layoutClass == FluentLayoutClass.PHONE_LANDSCAPE
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                AdaptiveSidePane(selectedIndex = 1, expanded = !isCompactRail)
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    FluentCollapsingHeroHeader(
                        title = "网易云",
                        parentTitle = "网易云",
                        childTitle = "推荐",
                        parentIcon = FluentIcons.MusicNote,
                        versionText = "v2.0.0",
                        heroEnabled = !isPhoneLandscape,
                        bannerMode = HeroBannerMode.DEFAULT_RIBBON,
                        bannerBitmap = null,
                        collapseProgress = if (isPhoneLandscape) 1f else 0f,
                        onNavigationClick = {},
                        onToggleCollapse = if (isPhoneLandscape) null else ({}),
                        heroOverlayContent = if (!isPhoneLandscape) {
                            {
                                HeroListeningStatsOverlay(
                                    slideTitle = "听歌统计",
                                    slideValue = "累计 428 分钟 · 96 次",
                                    slideSubtitle = "点击查看完整本地与网易云听歌记录",
                                    slideIndex = 0,
                                    onPrev = {},
                                    onNext = {},
                                    onClick = {},
                                )
                            }
                        } else null,
                        bottomBarContent = {
                            FluentPivotTabs(tabs = listOf("推荐", "搜索", "我的歌单"), selectedIndex = 0, onSelect = {}, modifier = Modifier.widthIn(max = 420.dp))
                        },
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        FluentText("晚上好", style = FluentTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            listOf(
                                Triple("12-26", "符合你口味的新鲜好歌", listOf(Color(0xFF3E618C), Color(0xFF1C2D42))),
                                Triple("私人雷达", "你爱的歌值得反复聆听", listOf(Color(0xFF834A6C), Color(0xFF3D2234))),
                                Triple("私人 FM", "无限随心漫游电台", listOf(Color(0xFF2D6A62), Color(0xFF163833))),
                            ).forEach { (badge, title, grad) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(if (isPhoneLandscape) 130.dp else 196.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Brush.verticalGradient(grad))
                                        .border(1.dp, colors.cardStroke, RoundedCornerShape(10.dp)),
                                ) {
                                    Column(
                                        modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color.White.copy(alpha = 0.94f)).padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        FluentText(badge, style = FluentTheme.typography.badge, color = Color(0xFF525252))
                                        FluentText(title, style = FluentTheme.typography.bodyStrong, color = Color(0xFF1A1A1A), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            DockedDesktopTransportBar(compact = isPhoneLandscape)
        }
    }
}

/**
 * Settings & About across Pad Landscape, Pad Portrait, and Phone Landscape.
 */
@Preview(name = "11a · 设置-Pad横屏双栏", widthDp = 1200, heightDp = 760, showBackground = true)
@Preview(name = "11b · 设置-Pad竖屏双栏", widthDp = 768, heightDp = 1024, showBackground = true)
@Preview(name = "11c · 设置-手机横屏", widthDp = 852, heightDp = 392, showBackground = true)
@Composable
fun Preview11_SettingsAndAboutAllFormFactors() {
    MatrixShell(dark = false) { layoutClass, isCompactRail ->
        val colors = FluentTheme.colors
        val isPhoneLandscape = layoutClass == FluentLayoutClass.PHONE_LANDSCAPE
        val categories = listOf(
            "外观与排版" to FluentIcons.ColorPalette,
            "歌词渲染与交互" to FluentIcons.Lyrics,
            "ViPER4Android 调音" to FluentIcons.Equalizer,
            "网易云与账户" to FluentIcons.Cloud,
            "播放与存储" to FluentIcons.Storage,
            "关于 FluentLyric" to FluentIcons.Info,
        )
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                AdaptiveSidePane(selectedIndex = 2, expanded = !isCompactRail)
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    FluentCollapsingHeroHeader(
                        title = "关于",
                        parentTitle = "设置",
                        childTitle = "关于",
                        parentIcon = FluentIcons.Settings,
                        versionText = "v2.0.0",
                        heroEnabled = false,
                        bannerMode = HeroBannerMode.DEFAULT_RIBBON,
                        bannerBitmap = null,
                        collapseProgress = 1f,
                        onNavigationClick = {},
                    )
                    Row(modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 14.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(
                            modifier = Modifier.width(if (layoutClass == FluentLayoutClass.TABLET_LANDSCAPE) 248.dp else 210.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            categories.forEachIndexed { idx, (label, icon) ->
                                val selected = idx == 5
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (selected) colors.accentContainer else colors.cardFill)
                                        .border(1.dp, if (selected) colors.accent.copy(alpha = 0.4f) else colors.cardStroke, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 12.dp, vertical = if (isPhoneLandscape) 8.dp else 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    FluentIcon(icon, null, tint = if (selected) colors.accent else colors.textSecondary, modifier = Modifier.size(17.dp))
                                    FluentText(label, style = FluentTheme.typography.bodyStrong, color = if (selected) colors.accent else colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(colors.divider))
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FluentInfoBar("FluentLyric是开源免费的软件（AGPL-3.0-only），仓库地址：https://github.com/StoVanil/fluent-player。", onDismiss = {})
                            FluentAboutPageContent("2.0.0", 20, {}, {}, {}, {}, {})
                        }
                    }
                }
            }
            DockedDesktopTransportBar(compact = isPhoneLandscape)
        }
    }
}

@Composable
private fun NowPlayingSceneContent(
    isStacked: Boolean,
    isPhoneLandscape: Boolean,
    dark: Boolean = true,
    centerVertically: Boolean = true,
) {
    val bgBrush = if (dark) {
        Brush.verticalGradient(listOf(Color(0xFF1D3A4F), Color(0xFF11202D), Color(0xFF0C1219)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFCDE2F3), Color(0xFFE5EFF8), Color(0xFFF3F6FA)))
    }
    val fgPrimary = if (dark) Color.White else Color(0xFF111827)
    val fgSecondary = if (dark) Color.White.copy(alpha = 0.78f) else Color(0xFF334155)
    val fgMuted = if (dark) Color.White.copy(alpha = 0.42f) else Color(0xFF64748B).copy(alpha = 0.65f)
    val fgSubMuted = if (dark) Color.White.copy(alpha = 0.30f) else Color(0xFF64748B).copy(alpha = 0.45f)
    val topBtnBg = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)
    val playBtnBg = if (dark) Color(0xFF60CDFF) else Color(0xFF0067C0)
    val playBtnFg = if (dark) Color(0xFF0A1926) else Color.White

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush),
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = if (isPhoneLandscape) 12.dp else 18.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)).background(topBtnBg), contentAlignment = Alignment.Center) {
                    FluentIcon(FluentIcons.ChevronDown, "收起", tint = fgPrimary, modifier = Modifier.size(17.dp))
                }
                FluentText("正在播放 · 余白を抱えてる", style = FluentTheme.typography.bodyStrong, color = fgPrimary.copy(alpha = 0.90f), modifier = Modifier.weight(1f))
                Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)).background(topBtnBg), contentAlignment = Alignment.Center) {
                    FluentIcon(FluentIcons.MoreHorizontal, "更多", tint = fgPrimary, modifier = Modifier.size(17.dp))
                }
            }
            Spacer(Modifier.height(if (isPhoneLandscape) 10.dp else 18.dp))

            if (isStacked) {
                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (centerVertically) 24.dp else 16.dp, if (centerVertically) Alignment.CenterVertically else Alignment.Top),
                ) {
                    if (!centerVertically) Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier.size(if (centerVertically) 340.dp else 280.dp).clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(Color(0xFF4CA9FF), Color(0xFF214A6B)))).border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        FluentIcon(FluentIcons.MusicNote, null, tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(72.dp))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FluentText("余白を 抱えてる", style = FluentTheme.typography.titleLarge.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold), color = fgPrimary)
                        FluentText("心中怀抱着空白", style = FluentTheme.typography.subtitle, color = fgSecondary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                        FluentIcon(FluentIcons.SkipPrevious, "上一首", tint = fgPrimary, modifier = Modifier.size(32.dp))
                        Box(modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(playBtnBg), contentAlignment = Alignment.Center) {
                            FluentIcon(FluentIcons.Pause, "暂停", tint = playBtnFg, modifier = Modifier.size(28.dp))
                        }
                        FluentIcon(FluentIcons.SkipNext, "下一首", tint = fgPrimary, modifier = Modifier.size(32.dp))
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = if (centerVertically) Alignment.CenterVertically else Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(0.9f).padding(top = if (isPhoneLandscape || centerVertically) 0.dp else 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (isPhoneLandscape) 10.dp else 16.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(
                                when {
                                    isPhoneLandscape -> 156.dp
                                    centerVertically -> 300.dp
                                    else -> 230.dp
                                },
                            ).clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(Color(0xFF4CA9FF), Color(0xFF214A6B)))).border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            FluentIcon(FluentIcons.MusicNote, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(if (isPhoneLandscape) 42.dp else 62.dp))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            FluentText("余白を抱えてる", style = FluentTheme.typography.titleLarge.copy(fontSize = if (isPhoneLandscape) 18.sp else 24.sp), color = fgPrimary)
                            FluentText("thom — 7 days to know", style = FluentTheme.typography.caption, color = fgSecondary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            FluentIcon(FluentIcons.SkipPrevious, "上一首", tint = fgPrimary, modifier = Modifier.size(26.dp))
                            Box(modifier = Modifier.size(if (isPhoneLandscape) 44.dp else 56.dp).clip(RoundedCornerShape(14.dp)).background(playBtnBg), contentAlignment = Alignment.Center) {
                                FluentIcon(FluentIcons.Pause, "暂停", tint = playBtnFg, modifier = Modifier.size(22.dp))
                            }
                            FluentIcon(FluentIcons.SkipNext, "下一首", tint = fgPrimary, modifier = Modifier.size(26.dp))
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1.1f).padding(top = if (isPhoneLandscape || centerVertically) 6.dp else 26.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isPhoneLandscape) 14.dp else 22.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            FluentText("気づけば また 独りきり", style = FluentTheme.typography.title.copy(fontSize = if (isPhoneLandscape) 17.sp else 22.sp), color = fgMuted)
                            FluentText("不自觉又独自一人", style = FluentTheme.typography.caption, color = fgSubMuted)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FluentText("余白を 抱えてる", style = FluentTheme.typography.titleLarge.copy(fontSize = if (isPhoneLandscape) 22.sp else 30.sp, fontWeight = FontWeight.Bold), color = fgPrimary)
                            FluentText("心中怀抱着空白", style = FluentTheme.typography.bodyStrong, color = fgSecondary)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            FluentText("はじめましてと さよならの", style = FluentTheme.typography.title.copy(fontSize = if (isPhoneLandscape) 17.sp else 22.sp), color = fgMuted)
                            FluentText("在初见与告别之间", style = FluentTheme.typography.caption, color = fgSubMuted)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Now Playing split view across Pad Landscape, Pad Portrait, and Phone Landscape.
 */
@Preview(name = "12a · 播放页-Pad横屏分栏", widthDp = 1200, heightDp = 760, showBackground = true)
@Preview(name = "12b · 播放页-Pad竖屏", widthDp = 768, heightDp = 1024, showBackground = true)
@Preview(name = "12c · 播放页-手机横屏分栏", widthDp = 852, heightDp = 392, showBackground = true)
@Composable
fun Preview12_NowPlayingAllFormFactors() {
    MatrixShell(dark = true) { layoutClass, _ ->
        NowPlayingSceneContent(
            isStacked = layoutClass == FluentLayoutClass.TABLET_PORTRAIT,
            isPhoneLandscape = layoutClass == FluentLayoutClass.PHONE_LANDSCAPE,
            dark = true,
        )
    }
}


/**
 * Unified Phone edge-to-edge dual-detent drawer (centered drag handle pill + underlined tabs)
 * showcasing the Quick Audio Quality sheet.
 */
@Preview(name = "13a · 手机统一抽屉-音质切换-浅色", widthDp = 392, heightDp = 852, showBackground = true)
@Preview(name = "13b · Pad统一抽屉-音质切换-深色", widthDp = 1200, heightDp = 760, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Preview13_UnifiedSheetAndQualityDrawer() {
    val isDark = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    MatrixShell(dark = isDark) { layoutClass, _ ->
        val colors = FluentTheme.colors
        val isTablet = layoutClass == FluentLayoutClass.TABLET_LANDSCAPE || layoutClass == FluentLayoutClass.TABLET_PORTRAIT
        Box(modifier = Modifier.fillMaxSize()) {
            NowPlayingSceneContent(isStacked = !isTablet, isPhoneLandscape = false, dark = isDark, centerVertically = false)
            if (!isTablet) {
                Box(modifier = Modifier.fillMaxSize().background(colors.scrim))
            }
            FluentPadFloatingDrawerPanel(
                title = "音质快速切换",
                icon = FluentIcons.Equalizer,
                tabs = listOf("音质切换", "调音设置"),
                selectedTabIndex = 0,
                onSelectTab = {},
                onDismiss = {},
                showTopDragHandle = true,
                showScrollbarThumb = false,
                modifier = (if (isTablet) Modifier.fillMaxWidth(0.76f).widthIn(max = 780.dp) else Modifier.fillMaxWidth())
                    .align(Alignment.BottomCenter)
                    .height(if (isTablet) 440.dp else 512.dp),
            ) {
                FluentText("切换后立即热重载当前网易云曲目并保持播放进度", style = FluentTheme.typography.caption, color = colors.textSecondary)
                listOf(
                    Triple("标准", "约 128 kbps · 省流量流畅播放", false),
                    Triple("极高", "约 320 kbps · 极高 MP3 / AAC", true),
                    Triple("无损 FLAC", "FLAC 无损 · 需要会员权限", false),
                    Triple("Hi-Res", "Hi-Res 高解析度（最高 24bit/192kHz）", false),
                ).forEach { (label, desc, current) ->
                    FluentSettingsCard(
                        title = label,
                        description = desc,
                        leadingIcon = FluentIcons.MusicNote,
                        trailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (label == "无损 FLAC" || label == "Hi-Res") {
                                    FluentBadge("VIP", containerColor = colors.infoBarWarningBg, contentColor = colors.infoBarWarningIcon)
                                }
                                if (current) FluentBadge("当前")
                            }
                        },
                    )
                }
            }
        }
    }
}

/**
 * Full-screen Artist / Album / User Hero Detail pages (Full-Bleed Hero & Centered Showcase modes).
 */
@Preview(name = "14a · 歌手全屏-头图铺满", widthDp = 392, heightDp = 852, showBackground = true)
@Composable
fun Preview14a_ArtistHeroFullBleed() {
    Preview14_ArtistHelper(showcase = false)
}

@Preview(name = "14b · 歌手全屏-圆形卡片态", widthDp = 392, heightDp = 852, showBackground = true)
@Composable
fun Preview14b_ArtistHeroShowcase() {
    Preview14_ArtistHelper(showcase = true)
}

@Preview(name = "14c · 专辑全屏-矩形卡片态", widthDp = 392, heightDp = 852, showBackground = true)
@Composable
fun Preview14c_AlbumHeroShowcase() {
    val sampleSongs = listOf(
        io.github.zennmn.fluentplayer.core.ncm.NcmSong(1L, "余白を抱えてる", "thom", "7 days to know", "", 204000L),
        io.github.zennmn.fluentplayer.core.ncm.NcmSong(2L, "Night Ferry", "thom", "7 days to know", "", 192000L),
    )
    io.github.zennmn.fluentplayer.ui.screens.AlbumDetailScreen(
        detail = io.github.zennmn.fluentplayer.core.ncm.NcmAlbumDetail(
            album = io.github.zennmn.fluentplayer.core.ncm.NcmAlbum(10L, "7 days to know", "thom", 101L, "", 1700000000000L, 12, "Indie Lab", "以留白与环境音构建的七日声音日记。"),
            songs = sampleSongs,
            isSubscribed = true,
            artistAlbums = listOf(io.github.zennmn.fluentplayer.core.ncm.NcmAlbum(11L, "After Rain", "thom", 101L, "", 1680000000000L, 8)),
        ),
        favoriteIds = setOf(1L),
        cardRevealOrigin = io.github.zennmn.fluentplayer.ui.components.CardRevealOrigin.TOP_DOWN,
        colorSchemeModeIndex = 1,
        initialShowcaseMode = true,
        onBack = {},
        onToggleSubscribe = {},
        onOpenArtist = {},
        onOpenAlbum = {},
        onPlaySongs = { _, _ -> },
        onPlayNext = {},
        onToggleFavorite = {},
        onOpenComments = {},
        onOpenWiki = {},
        onRequestDownload = {},
    )
}

@Preview(name = "14d · 用户全屏-头图铺满", widthDp = 392, heightDp = 852, showBackground = true)
@Composable
fun Preview14d_UserHeroFullBleed() {
    val sampleSongs = listOf(
        io.github.zennmn.fluentplayer.core.ncm.NcmSong(1L, "余白を抱えてる", "thom", "7 days to know", "", 204000L),
    )
    io.github.zennmn.fluentplayer.ui.screens.UserDetailScreen(
        detail = io.github.zennmn.fluentplayer.core.ncm.NcmUserDetail(
            uid = 10001L,
            nickname = "StoVanil",
            signature = "FluentLyric 开源作者 · 喜欢逐字歌词与氛围音乐",
            level = 9,
            listenSongs = 12840,
            followeds = 428,
            follows = 64,
            isFollowed = false,
            playlists = listOf(io.github.zennmn.fluentplayer.core.ncm.NcmPlaylist(1L, "我喜欢的音乐", "", 260, 12000, "StoVanil", 10001L)),
            topSongs = sampleSongs,
        ),
        favoriteIds = setOf(1L),
        cardRevealOrigin = io.github.zennmn.fluentplayer.ui.components.CardRevealOrigin.TOP_DOWN,
        colorSchemeModeIndex = 1,
        onBack = {},
        onToggleFollow = {},
        onOpenPlaylist = {},
        onPlaySongs = { _, _ -> },
        onPlayNext = {},
        onToggleFavorite = {},
        onOpenComments = {},
        onOpenWiki = {},
        onRequestDownload = {},
    )
}

@Composable
private fun Preview14_ArtistHelper(showcase: Boolean) {
    val sampleSongs = listOf(
        io.github.zennmn.fluentplayer.core.ncm.NcmSong(1L, "余白を抱えてる", "thom", "7 days to know", "", 204000L),
        io.github.zennmn.fluentplayer.core.ncm.NcmSong(2L, "Night Ferry", "thom", "7 days to know", "", 192000L),
    )
    io.github.zennmn.fluentplayer.ui.screens.ArtistDetailScreen(
        detail = io.github.zennmn.fluentplayer.core.ncm.NcmArtistDetail(
            artist = io.github.zennmn.fluentplayer.core.ncm.NcmArtist(101L, "thom", "", "独立音乐人", 6, 42, "融合氛围电子与原声吉他的创作型歌手。"),
            hotSongs = sampleSongs,
            albums = listOf(io.github.zennmn.fluentplayer.core.ncm.NcmAlbum(10L, "7 days to know", "thom", 101L, "", 1700000000000L, 12)),
            isFollowed = false,
        ),
        favoriteIds = setOf(1L),
        cardRevealOrigin = io.github.zennmn.fluentplayer.ui.components.CardRevealOrigin.TOP_DOWN,
        colorSchemeModeIndex = 1,
        initialShowcaseMode = showcase,
        onBack = {},
        onToggleFollow = {},
        onPlaySongs = { _, _ -> },
        onPlayNext = {},
        onToggleFavorite = {},
        onOpenAlbum = {},
        onOpenComments = {},
        onOpenWiki = {},
        onRequestDownload = {},
    )
}

/**
 * Three selectable Now Playing backdrop engines (HyperOS Fluid / Cover Blur / Apple Dynamic).
 */
@Preview(name = "15a · 背景-澎湃流体", widthDp = 392, heightDp = 760, showBackground = true)
@Composable
fun Preview15a_BgHyperFluid() {
    Preview15_BgHelper(io.github.zennmn.fluentplayer.ui.components.PlayerBackgroundMode.HYPER_FLUID, "澎湃流体（Miuix OS3）")
}

@Preview(name = "15b · 背景-封面模糊", widthDp = 392, heightDp = 760, showBackground = true)
@Composable
fun Preview15b_BgCoverBlur() {
    Preview15_BgHelper(io.github.zennmn.fluentplayer.ui.components.PlayerBackgroundMode.COVER_BLUR, "封面模糊")
}

@Preview(name = "15c · 背景-Apple动态", widthDp = 392, heightDp = 760, showBackground = true)
@Composable
fun Preview15c_BgAppleMesh() {
    Preview15_BgHelper(io.github.zennmn.fluentplayer.ui.components.PlayerBackgroundMode.APPLE_MESH, "Apple 动态（MeiloX 网格）")
}

@Composable
private fun Preview15_BgHelper(
    mode: io.github.zennmn.fluentplayer.ui.components.PlayerBackgroundMode,
    subtitle: String,
) {
    MatrixShell(dark = true) { _, _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            io.github.zennmn.fluentplayer.ui.components.PlayerBackdropRenderer(
                config = io.github.zennmn.fluentplayer.ui.components.PlayerBackgroundConfig(mode = mode),
                artworkBitmap = null,
                seedColor = Color(0xFF3E8EFA),
                darkBase = Color(0xFF141820),
                accentGlow = Color(0xFF8B5CF6),
                isPlaying = true,
                isWide = false,
                isAppleImmersive = true,
                whitePalette = io.github.zennmn.fluentplayer.ui.components.computeImmersiveWhitePalette(0.28f),
                lightweightMode = false,
            )
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FluentText("FluentLyric", style = FluentTheme.typography.titleLarge, color = Color.White)
                FluentText(subtitle, style = FluentTheme.typography.caption, color = Color.White.copy(alpha = 0.82f))
            }
        }
    }
}
