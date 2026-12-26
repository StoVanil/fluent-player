package io.github.zennmn.fluentplayer.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.vector.ImageVector
import dev.chrisbanes.haze.HazeState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class HeroBannerMode(val label: String, val desc: String) {
    DEFAULT_RIBBON("默认流光横幅", "ClassIsland 风格深色透视流光胶囊艺术图"),
    CURRENT_ARTWORK("当前歌曲封面", "跟随当前播放曲目的封面铺满标题栏背景"),
    CUSTOM_IMAGE("自定义图片", "从本地相册选择一张图片作为全局抬高头图"),
    GRADIENT_ONLY("仅渐变色", "纯净主题色渐变氛围头图"),
}

enum class FluentInfoBarSeverity {
    WARNING,
    INFO,
    ERROR,
}

data class DrawerSubItem(
    val id: String,
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit,
)

data class DrawerNavEntry(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val subItems: List<DrawerSubItem> = emptyList(),
    val initiallyExpanded: Boolean = false,
    val onClick: () -> Unit,
)

data class FluentComboOption<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null,
)

val DefaultHeroRibbonQuotes = listOf(
    "余白を抱えてる",
    "星河长明，所念皆归",
    "风吹过夏末的唱片店",
    "夜航星照亮归途",
    "此刻旋律，只为你停留",
    "于无声处听见回响",
)

/**
 * ClassIsland / WinUI 3 app title bar for mobile:
 * hamburger navigation button (or back arrow) + current parent tab icon + `父页面 > 子页面` + version + actions.
 */
@Composable
fun FluentWinUiTopBar(
    parentTitle: String,
    versionText: String,
    onNavigationClick: () -> Unit,
    modifier: Modifier = Modifier,
    parentIcon: ImageVector = FluentIcons.MusicNote,
    childTitle: String? = null,
    showBackButton: Boolean = false,
    overDarkBanner: Boolean = false,
    chromeDarkBlend: Float? = null,
    backgroundColor: Color = Color.Transparent,
    showBottomDivider: Boolean = false,
    onToggleCollapse: (() -> Unit)? = null,
    isCollapsed: Boolean = false,
    stickyTitle: String? = null,
    stickyTitleHandoffProgress: Float = 0f,
    trailingActions: @Composable RowScope.() -> Unit = {},
) {
    val colors = FluentTheme.colors
    val darkBlend = (chromeDarkBlend ?: if (overDarkBanner) 0f else 1f).coerceIn(0f, 1f)
    val fgPrimary = lerpColor(Color(0xFFF5F7FA), colors.textPrimary, darkBlend)
    val fgSecondary = lerpColor(Color(0xCCF5F7FA), colors.textSecondary, darkBlend)
    val iconBadgeBg = lerpColor(Color.White.copy(alpha = 0.18f), colors.accentContainer, darkBlend)
    val iconBadgeTint = lerpColor(Color.White, colors.accent, darkBlend)
    val btnHoverBg = Color.Transparent

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(btnHoverBg)
                    .clickable(onClick = onNavigationClick),
                contentAlignment = Alignment.Center,
            ) {
                FluentIcon(
                    imageVector = if (showBackButton) FluentIcons.ArrowLeft else FluentIcons.Navigation,
                    contentDescription = if (showBackButton) "返回" else "打开侧边栏",
                    tint = fgPrimary,
                    modifier = Modifier.size(19.dp),
                )
            }

            // Parent tab icon mark (replaces fixed app mark)
            Box(
                modifier = Modifier
                    .size(21.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(iconBadgeBg),
                contentAlignment = Alignment.Center,
            ) {
                FluentIcon(
                    imageVector = parentIcon,
                    contentDescription = null,
                    tint = iconBadgeTint,
                    modifier = Modifier.size(13.dp),
                )
            }

            // Breadcrumb <-> Compact Sticky Title seamless handoff (100% reversible)
            val handoff = stickyTitleHandoffProgress.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clipToBounds(),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = if (stickyTitle != null) (1f - handoff * 1.18f).coerceIn(0f, 1f) else 1f
                            translationY = if (stickyTitle != null) -10.dp.toPx() * handoff else 0f
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FluentText(
                        text = parentTitle,
                        style = FluentTheme.typography.bodyStrong.copy(fontSize = 13.5.sp),
                        color = if (!childTitle.isNullOrBlank()) fgSecondary else fgPrimary,
                        maxLines = 1,
                    )
                    if (!childTitle.isNullOrBlank()) {
                        FluentIcon(
                            imageVector = FluentIcons.ChevronRight,
                            contentDescription = null,
                            tint = fgSecondary.copy(alpha = 0.72f),
                            modifier = Modifier.size(12.dp),
                        )
                        FluentText(
                            text = childTitle,
                            style = FluentTheme.typography.bodyStrong.copy(fontSize = 13.5.sp),
                            color = fgPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
                if (stickyTitle != null) {
                    FluentText(
                        text = stickyTitle,
                        style = FluentTheme.typography.bodyStrong.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
                        color = fgPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.graphicsLayer {
                            alpha = handoff
                            translationY = 18.dp.toPx() * (1f - handoff)
                        },
                    )
                }
            }

            if (versionText.isNotBlank()) {
                FluentText(
                    text = versionText,
                    style = FluentTheme.typography.caption.copy(fontSize = 11.5.sp),
                    color = fgSecondary,
                    maxLines = 1,
                    modifier = Modifier.padding(end = 2.dp),
                )
            }

            if (onToggleCollapse != null) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onToggleCollapse),
                    contentAlignment = Alignment.Center,
                ) {
                    FluentIcon(
                        imageVector = if (isCollapsed) FluentIcons.ChevronDown else FluentIcons.ChevronUp,
                        contentDescription = if (isCollapsed) "展开标题栏" else "收起标题栏",
                        tint = fgSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            trailingActions()
        }
        if (showBottomDivider) {
            FluentDivider(color = colors.divider)
        }
    }
}

/**
 * Pure-Canvas ClassIsland-inspired dark perspective flowing ribbon artwork for hero title bars.
 * Zero external image assets required; renders identically in Compose Preview and on device.
 */
@Composable
fun FluentRibbonHeroArtwork(
    accentColor: Color,
    accentLight: Color,
    modifier: Modifier = Modifier,
    quotes: List<String> = DefaultHeroRibbonQuotes.take(3),
) {
    val bgTop = Color(0xFF0A0D14)
    val bgBottom = Color(0xFF101724)
    val displayQuotes = if (quotes.size >= 3) quotes.take(3) else (quotes + DefaultHeroRibbonQuotes).take(3)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(bgTop, Color(0xFF111927), bgBottom))),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft aurora glows
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(w * 0.72f, h * 0.32f),
                    radius = w * 0.56f,
                ),
                center = Offset(w * 0.72f, h * 0.32f),
                radius = w * 0.56f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentLight.copy(alpha = 0.20f), Color.Transparent),
                    center = Offset(w * 0.24f, h * 0.62f),
                    radius = w * 0.44f,
                ),
                center = Offset(w * 0.24f, h * 0.62f),
                radius = w * 0.44f,
            )

            // Back sweeping glass track ribbon (hollow track holding lyric/quote pills)
            rotate(degrees = -11f, pivot = Offset(w * 0.50f, h * 0.58f)) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.04f),
                            accentColor.copy(alpha = 0.22f),
                            accentLight.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.03f),
                        ),
                    ),
                    topLeft = Offset(-w * 0.20f, h * 0.40f),
                    size = Size(w * 1.45f, h * 0.24f),
                    cornerRadius = CornerRadius(h * 0.12f, h * 0.12f),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.18f),
                    topLeft = Offset(-w * 0.20f, h * 0.40f),
                    size = Size(w * 1.45f, h * 0.24f),
                    cornerRadius = CornerRadius(h * 0.12f, h * 0.12f),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }

            // Secondary subtle crossing line ribbon
            rotate(degrees = 6f, pivot = Offset(w * 0.48f, h * 0.72f)) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.07f),
                            accentColor.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                    ),
                    topLeft = Offset(-w * 0.15f, h * 0.66f),
                    size = Size(w * 1.35f, h * 0.12f),
                    cornerRadius = CornerRadius(h * 0.06f, h * 0.06f),
                )
            }
        }

        // Three frosted random lyric / quote capsules aligned along the tilted ribbon track
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 18.dp)
                .graphicsLayer { rotationZ = -11f },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            displayQuotes.forEachIndexed { idx, line ->
                val pillBg = when (idx) {
                    0 -> accentColor.copy(alpha = 0.54f)
                    1 -> Color.White.copy(alpha = 0.14f)
                    else -> accentLight.copy(alpha = 0.42f)
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(pillBg, CircleShape)
                        .border(0.75.dp, Color.White.copy(alpha = 0.26f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    FluentText(
                        text = line,
                        style = FluentTheme.typography.badge.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.94f),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

/**
 * Global ClassIsland / FluentAvalonia collapsible hero header:
 * - Strictly continuous 1:1 scroll-locked collapse with zero conditional layout unmounts (no final-segment flash).
 * - Solid `micaBase` backing behind hero banner + frosted/solid shield behind `bottomBarContent` so cards never bleed through.
 */
@Composable
fun FluentCollapsingHeroHeader(
    title: String,
    parentTitle: String,
    versionText: String,
    heroEnabled: Boolean,
    bannerMode: HeroBannerMode,
    bannerBitmap: Bitmap?,
    collapseProgress: Float,
    onNavigationClick: () -> Unit,
    modifier: Modifier = Modifier,
    parentIcon: ImageVector = FluentIcons.MusicNote,
    childTitle: String? = null,
    ribbonQuotes: List<String> = DefaultHeroRibbonQuotes.take(3),
    showBackButton: Boolean = false,
    onToggleCollapse: (() -> Unit)? = null,
    isManuallyCollapsed: Boolean = false,
    onBannerDragDelta: ((Float) -> Unit)? = null,
    onBannerDragStopped: ((Float) -> Unit)? = null,
    hazeState: HazeState? = null,
    acrylicEnabled: Boolean = false,
    titleBadges: @Composable RowScope.() -> Unit = {},
    trailingActions: @Composable RowScope.() -> Unit = {},
    bannerBrandSubtitle: String? = null,
    heroOverlayContent: (@Composable BoxScope.() -> Unit)? = null,
    bottomBarContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colors = FluentTheme.colors
    val metrics = computeHeroHeaderCollapseMetrics(collapseProgress = collapseProgress, heroEnabled = heroEnabled)
    val effectiveProgress = if (heroEnabled) collapseProgress.coerceIn(0f, 1f) else 1f
    val bannerAlpha = metrics.bannerAlpha
    val showDarkTopChrome = heroEnabled && metrics.chromeDarkBlend < 0.5f
    val topBarBg = if (heroEnabled) colors.micaBase.copy(alpha = metrics.topBarBgAlpha) else Color.Transparent
    val bannerDragMod = if (heroEnabled && onBannerDragDelta != null) {
        Modifier.draggable(
            orientation = Orientation.Vertical,
            state = rememberDraggableState { delta -> onBannerDragDelta(delta) },
            onDragStopped = { velocity -> onBannerDragStopped?.invoke(velocity) },
        )
    } else Modifier

    Column(modifier = modifier.fillMaxWidth()) {
        if (heroEnabled) {
            Box(modifier = Modifier.fillMaxWidth().then(bannerDragMod)) {
                // Solid Mica backing + clipped fading/parallax banner layer (never bleeds behind bottomBarContent)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(colors.micaBase)
                        .clipToBounds(),
                ) {
                    if (bannerAlpha > 0.005f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    compositingStrategy = CompositingStrategy.Offscreen
                                    translationY = -metrics.bannerParallaxDp.dp.toPx()
                                    alpha = bannerAlpha
                                }
                                .drawWithContent {
                                    drawContent()
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            colorStops = arrayOf(
                                                0f to Color.Black,
                                                0.48f to Color.Black,
                                                0.76f to Color.Black.copy(alpha = 0.54f),
                                                0.94f to Color.Black.copy(alpha = 0.14f),
                                                1f to Color.Transparent,
                                            ),
                                        ),
                                        blendMode = BlendMode.DstIn,
                                    )
                                },
                        ) {
                            val showImage = bannerBitmap != null &&
                                (bannerMode == HeroBannerMode.CURRENT_ARTWORK || bannerMode == HeroBannerMode.CUSTOM_IMAGE)
                            when {
                                showImage -> {
                                    Image(
                                        bitmap = bannerBitmap.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    colorStops = arrayOf(
                                                        0f to Color.Black.copy(alpha = 0.48f),
                                                        0.52f to Color.Black.copy(alpha = 0.24f),
                                                        1f to Color.Transparent,
                                                    ),
                                                ),
                                            ),
                                    )
                                }
                                bannerMode == HeroBannerMode.GRADIENT_ONLY -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(
                                                        colors.accent.copy(alpha = 0.92f),
                                                        colors.accentLight.copy(alpha = 0.62f),
                                                        colors.accent.copy(alpha = 0.28f),
                                                    ),
                                                ),
                                            ),
                                    )
                                }
                                else -> {
                                    FluentRibbonHeroArtwork(
                                        accentColor = colors.accent,
                                        accentLight = colors.accentLight,
                                        quotes = ribbonQuotes,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }

                            if (heroOverlayContent == null && bannerBrandSubtitle != null && !showImage && bannerMode == HeroBannerMode.DEFAULT_RIBBON && metrics.overlayAlpha > 0.005f) {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .statusBarsPadding()
                                        .graphicsLayer { alpha = metrics.overlayAlpha }
                                        .padding(start = 18.dp, top = 56.dp, end = 18.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    FluentText(
                                        text = "FluentLyric · 无限可能",
                                        style = FluentTheme.typography.title.copy(
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = Color.White.copy(alpha = 0.94f),
                                        maxLines = 1,
                                    )
                                    FluentText(
                                        text = bannerBrandSubtitle,
                                        style = FluentTheme.typography.caption.copy(fontSize = 11.5.sp),
                                        color = Color.White.copy(alpha = 0.72f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // Foreground WinUI 3 top bar + strictly linear collapsible slot (ZERO conditional unmounts)
                Column(modifier = Modifier.fillMaxWidth()) {
                    FluentWinUiTopBar(
                        parentTitle = parentTitle,
                        childTitle = childTitle,
                        parentIcon = parentIcon,
                        versionText = versionText,
                        onNavigationClick = onNavigationClick,
                        showBackButton = showBackButton,
                        overDarkBanner = showDarkTopChrome,
                        chromeDarkBlend = metrics.chromeDarkBlend,
                        backgroundColor = topBarBg,
                        showBottomDivider = false,
                        onToggleCollapse = onToggleCollapse,
                        isCollapsed = isManuallyCollapsed || effectiveProgress >= 0.9f,
                        stickyTitle = title,
                        stickyTitleHandoffProgress = metrics.titleHandoff,
                        trailingActions = trailingActions,
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(metrics.extraHeightDp.dp)
                            .clipToBounds(),
                    ) {
                        if (heroOverlayContent != null && metrics.overlayAlpha > 0.005f) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .fillMaxWidth()
                                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                                    .graphicsLayer {
                                        alpha = metrics.overlayAlpha
                                        translationY = -14.dp.toPx() * (1f - metrics.overlayAlpha)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                content = heroOverlayContent,
                            )
                        }

                        // Fixed 28.sp GPU-scaled display title inside requiredHeight(46.dp) — zero reflow, zero squash
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .requiredHeight(46.dp)
                                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                                .graphicsLayer {
                                    val s = 1f - 0.20f * effectiveProgress
                                    scaleX = s
                                    scaleY = s
                                    transformOrigin = TransformOrigin(0f, 1f)
                                    alpha = metrics.bodyTitleAlpha
                                    translationY = -6.dp.toPx() * metrics.titleHandoff
                                }
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FluentText(
                                text = title,
                                style = FluentTheme.typography.display.copy(
                                    fontSize = 28.sp,
                                    lineHeight = 34.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            titleBadges()
                        }
                    }
                }
            }
        } else {
            // Compact non-hero mode (e.g., LibraryScreen): unified frosted/Mica chrome
            val compactHeaderContent: @Composable ColumnScope.() -> Unit = {
                FluentWinUiTopBar(
                    parentTitle = parentTitle,
                    childTitle = childTitle,
                    parentIcon = parentIcon,
                    versionText = versionText,
                    onNavigationClick = onNavigationClick,
                    showBackButton = showBackButton,
                    overDarkBanner = false,
                    chromeDarkBlend = 1f,
                    backgroundColor = Color.Transparent,
                    showBottomDivider = false,
                    onToggleCollapse = null,
                    isCollapsed = true,
                    trailingActions = trailingActions,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FluentText(
                        text = title,
                        style = FluentTheme.typography.display.copy(
                            fontSize = 22.sp,
                            lineHeight = 22.sp * 1.24f,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    titleBadges()
                }
            }
            if (acrylicEnabled && hazeState != null) {
                FluentAcrylicSurface(
                    acrylicEnabled = true,
                    hazeState = hazeState,
                    blurRadius = 24.dp,
                    tintColor = colors.micaBase.copy(alpha = 0.90f),
                    showTopHighlight = false,
                    showBottomDivider = false,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), content = compactHeaderContent)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.micaBase),
                    content = compactHeaderContent,
                )
            }
        }

        // Shielded bottom sub-tab / search bar surface so scrolled cards never bleed behind controls (Fig 1 fix)
        if (bottomBarContent != null) {
            if (acrylicEnabled && hazeState != null) {
                FluentAcrylicSurface(
                    acrylicEnabled = true,
                    hazeState = hazeState,
                    blurRadius = 24.dp,
                    tintColor = colors.micaBase.copy(alpha = 0.90f),
                    showTopHighlight = false,
                    showBottomDivider = true,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                            .padding(horizontal = 16.dp)
                            .padding(top = 4.dp, bottom = 8.dp),
                        content = bottomBarContent,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.micaBase),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                            .padding(horizontal = 16.dp)
                            .padding(top = 4.dp, bottom = 8.dp),
                        content = bottomBarContent,
                    )
                    FluentDivider(color = colors.divider)
                }
            }
        } else if (heroEnabled) {
            FluentDivider(color = colors.divider.copy(alpha = metrics.topBarBgAlpha))
        } else {
            FluentDivider(color = colors.divider)
        }
    }
}

/**
 * Interactive listening-statistics overlay placed directly inside the elevated hero header
 * of the NetEase Recommend feed (replaces the standalone body stats carousel card).
 */
@Composable
fun HeroListeningStatsOverlay(
    slideTitle: String,
    slideValue: String,
    slideSubtitle: String,
    slideIndex: Int,
    slideCount: Int = 3,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        // Top-left aligned stats typography matching the default hero caption position (Comment #6)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 6.dp, end = 96.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            FluentText(
                text = slideValue,
                style = FluentTheme.typography.title.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = Color.White.copy(alpha = 0.96f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            FluentText(
                text = "$slideTitle · $slideSubtitle",
                style = FluentTheme.typography.caption.copy(fontSize = 11.2.sp),
                color = Color.White.copy(alpha = 0.74f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Compact carousel controls tucked cleanly in the top-right corner
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 6.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable(onClick = onPrev),
                    contentAlignment = Alignment.Center,
                ) {
                    FluentIcon(FluentIcons.ChevronLeft, "上一项统计", tint = Color.White, modifier = Modifier.size(12.dp))
                }
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable(onClick = onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    FluentIcon(FluentIcons.ChevronRight, "下一项统计", tint = Color.White, modifier = Modifier.size(12.dp))
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(slideCount) { idx ->
                    val active = idx == slideIndex
                    Box(
                        modifier = Modifier
                            .size(width = if (active) 12.dp else 4.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(if (active) Color.White else Color.White.copy(alpha = 0.42f)),
                    )
                }
            }
        }
    }
}

/**
 * WinUI 3 InfoBar (replicates Figure 1 amber notice card).
 */
@Composable
fun FluentInfoBar(
    message: String,
    modifier: Modifier = Modifier,
    severity: FluentInfoBarSeverity = FluentInfoBarSeverity.WARNING,
    onDismiss: (() -> Unit)? = null,
) {
    val colors = FluentTheme.colors
    val bg = when (severity) {
        FluentInfoBarSeverity.WARNING -> colors.infoBarWarningBg
        FluentInfoBarSeverity.INFO -> colors.accentContainer
        FluentInfoBarSeverity.ERROR -> colors.danger.copy(alpha = 0.14f)
    }
    val border = when (severity) {
        FluentInfoBarSeverity.WARNING -> colors.infoBarWarningBorder
        FluentInfoBarSeverity.INFO -> colors.accent.copy(alpha = 0.25f)
        FluentInfoBarSeverity.ERROR -> colors.danger.copy(alpha = 0.30f)
    }
    val iconTint = when (severity) {
        FluentInfoBarSeverity.WARNING -> colors.infoBarWarningIcon
        FluentInfoBarSeverity.INFO -> colors.accent
        FluentInfoBarSeverity.ERROR -> colors.danger
    }
    val icon = when (severity) {
        FluentInfoBarSeverity.WARNING -> FluentIcons.Warning
        FluentInfoBarSeverity.INFO -> FluentIcons.Info
        FluentInfoBarSeverity.ERROR -> FluentIcons.Warning
    }
    val shape = RoundedCornerShape(6.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, border, shape)
            .padding(start = 12.dp, end = if (onDismiss != null) 6.dp else 12.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FluentIcon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(17.dp),
        )
        FluentText(
            text = message,
            style = FluentTheme.typography.body.copy(fontSize = 12.8.sp, lineHeight = 19.sp),
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        if (onDismiss != null) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                FluentIcon(
                    imageVector = FluentIcons.Close,
                    contentDescription = "关闭提示",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

/**
 * WinUI 3 section header (e.g. Figure 1 `⚡ 行为`).
 */
@Composable
fun FluentSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val colors = FluentTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) {
            FluentIcon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(14.dp),
            )
        }
        FluentText(
            text = title,
            style = FluentTheme.typography.bodyStrong.copy(fontSize = 13.sp),
            color = colors.textPrimary,
        )
    }
}

/**
 * WinUI 3 SettingsCard (replicates Figure 1 flat bordered card with leading icon + title/description + trailing slot).
 */
@Composable
fun FluentSettingsCard(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    leadingIcon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val colors = FluentTheme.colors
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.cardFill, shape)
            .border(1.dp, colors.cardStroke, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (leadingIcon != null) {
            FluentIcon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = colors.textPrimary.copy(alpha = 0.85f),
                modifier = Modifier.size(20.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            FluentText(
                text = title,
                style = FluentTheme.typography.bodyStrong.copy(fontSize = 14.sp),
                color = colors.textPrimary,
            )
            if (!description.isNullOrBlank()) {
                FluentText(
                    text = description,
                    style = FluentTheme.typography.caption.copy(fontSize = 11.8.sp, lineHeight = 16.5.sp),
                    color = colors.textSecondary,
                )
            }
        }
        trailing()
    }
}

/**
 * WinUI 3 SettingsExpander (replicates Figures 1, 3, and 5 collapsible grouped card).
 */
@Composable
fun FluentSettingsExpander(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    leadingIcon: ImageVector? = null,
    initiallyExpanded: Boolean = true,
    expandedOverride: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    headerTrailing: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FluentTheme.colors
    var internalExpanded by remember { mutableStateOf(initiallyExpanded) }
    val expanded = expandedOverride ?: internalExpanded
    val chevronAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "expanderChevron",
    )
    val shape = RoundedCornerShape(6.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.cardFill, shape)
            .border(1.dp, colors.cardStroke, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    val next = !expanded
                    internalExpanded = next
                    onExpandedChange?.invoke(next)
                }
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (leadingIcon != null) {
                FluentIcon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = colors.textPrimary.copy(alpha = 0.88f),
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                FluentText(
                    text = title,
                    style = FluentTheme.typography.bodyStrong.copy(fontSize = 14.sp),
                    color = colors.textPrimary,
                )
                if (!description.isNullOrBlank()) {
                    FluentText(
                        text = description,
                        style = FluentTheme.typography.caption.copy(fontSize = 11.8.sp, lineHeight = 16.5.sp),
                        color = colors.textSecondary,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                headerTrailing()
                FluentIcon(
                    imageVector = FluentIcons.ChevronDown,
                    contentDescription = if (expanded) "收起" else "展开",
                    tint = colors.textSecondary,
                    modifier = Modifier
                        .size(16.dp)
                        .rotate(chevronAngle),
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(210)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(140)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (colors.isDark) Color.White.copy(alpha = 0.025f) else Color(0xFFFAFAFA)),
            ) {
                FluentDivider(color = colors.divider)
                content()
            }
        }
    }
}

/**
 * Indented hairline row inside a `FluentSettingsExpander` (aligns text with header title, Figure 3/5).
 */
@Composable
fun FluentExpanderRow(
    modifier: Modifier = Modifier,
    showTopDivider: Boolean = false,
    indentWithIcon: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = FluentTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        if (showTopDivider) {
            FluentDivider(color = colors.divider)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(
                    start = if (indentWithIcon) 46.dp else 14.dp,
                    end = 14.dp,
                    top = 11.dp,
                    bottom = 11.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

/**
 * WinUI 3 ToggleSwitch with explicit `开` / `关` state text (Figure 1).
 */
@Composable
fun FluentWinUiToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FluentToggleSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        showStatusLabel = true,
        modifier = modifier,
    )
}

/**
 * WinUI 3 ComboBox button + elevated flyout dropdown menu (Figure 1).
 * Selected item displays a 3dp vertical Accent bar on the left inside the flyout.
 * `expandedOverride` lets Compose Preview render the open menu directly.
 */
@Composable
fun <T> FluentComboBox(
    options: List<FluentComboOption<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    expandedOverride: Boolean? = null,
    inlineMenuForPreview: Boolean = false,
) {
    val colors = FluentTheme.colors
    var internalExpanded by remember { mutableStateOf(false) }
    val expanded = expandedOverride ?: internalExpanded
    val selectedOption = options.firstOrNull { it.value == selectedValue } ?: options.firstOrNull()
    val shape = RoundedCornerShape(4.dp)
    val density = LocalDensity.current

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .clip(shape)
                .background(if (enabled) colors.cardFill else colors.cardSecondary.copy(alpha = 0.7f), shape)
                .border(1.dp, colors.controlStroke, shape)
                .clickable(enabled = enabled && expandedOverride == null) { internalExpanded = !internalExpanded }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (selectedOption?.icon != null) {
                FluentIcon(
                    imageVector = selectedOption.icon,
                    contentDescription = null,
                    tint = if (enabled) colors.textPrimary else colors.textTertiary,
                    modifier = Modifier.size(14.dp),
                )
            }
            FluentText(
                text = selectedOption?.label.orEmpty(),
                style = FluentTheme.typography.caption.copy(fontSize = 12.5.sp),
                color = if (enabled) colors.textPrimary else colors.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            FluentIcon(
                imageVector = FluentIcons.ChevronDown,
                contentDescription = "展开选项",
                tint = if (enabled) colors.textSecondary else colors.textTertiary,
                modifier = Modifier.size(12.dp),
            )
        }

        if (expanded && inlineMenuForPreview) {
            Spacer(Modifier.height(4.dp))
            FluentComboFlyoutMenu(
                options = options,
                selectedValue = selectedValue,
                onSelect = {
                    onSelect(it)
                    internalExpanded = false
                },
            )
        } else if (expanded) {
            val offsetY = with(density) { 4.dp.roundToPx() }
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, offsetY),
                onDismissRequest = { internalExpanded = false },
                properties = PopupProperties(focusable = true),
            ) {
                FluentComboFlyoutMenu(
                    options = options,
                    selectedValue = selectedValue,
                    onSelect = {
                        onSelect(it)
                        internalExpanded = false
                    },
                )
            }
        }
    }
}

@Composable
fun <T> FluentComboFlyoutMenu(
    options: List<FluentComboOption<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = modifier
            .widthIn(min = 168.dp, max = 236.dp)
            .shadow(10.dp, shape, ambientColor = Color.Black.copy(alpha = 0.16f), spotColor = Color.Black.copy(alpha = 0.16f))
            .clip(shape)
            .background(colors.flyoutSurface, shape)
            .border(1.dp, colors.flyoutBorder, shape)
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { option ->
            val selected = option.value == selectedValue
            val itemShape = RoundedCornerShape(5.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(itemShape)
                    .background(
                        if (selected) {
                            if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.045f)
                        } else Color.Transparent,
                        itemShape,
                    )
                    .clickable { onSelect(option.value) }
                    .padding(vertical = 8.dp, horizontal = 10.dp),
            ) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = (-6).dp)
                            .width(3.dp)
                            .height(16.dp)
                            .clip(CircleShape)
                            .background(colors.accent),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 2.dp),
                ) {
                    if (option.icon != null) {
                        FluentIcon(
                            imageVector = option.icon,
                            contentDescription = null,
                            tint = if (selected) colors.textPrimary else colors.textSecondary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    FluentText(
                        text = option.label,
                        style = if (selected) FluentTheme.typography.bodyStrong.copy(fontSize = 13.sp)
                        else FluentTheme.typography.body.copy(fontSize = 13.sp),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Global WinUI 3 Overlay Navigation Drawer (replicates Figure 2, completely replaces bottom bar on mobile).
 */
@Composable
fun FluentOverlayNavigationDrawer(
    visible: Boolean,
    appName: String,
    versionText: String,
    primaryEntries: List<DrawerNavEntry>,
    quickEntries: List<DrawerNavEntry>,
    aboutEntry: DrawerNavEntry,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val motionProfile = LocalMotionCurvePreset.current.profile()
    val drawerWidth: Dp = (config.screenWidthDp * 0.80f).dp.coerceIn(256.dp, 296.dp)
    val drawerWidthPx = with(density) { drawerWidth.toPx() }.coerceAtLeast(1f)
    val openProgress = remember { Animatable(if (visible) 1f else 0f) }

    LaunchedEffect(visible) {
        if (visible) {
            openProgress.animateTo(
                targetValue = 1f,
                animationSpec = motionProfile.detentSpring(visibilityThreshold = 0.002f),
            )
        } else {
            openProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = motionProfile.drawerExitDurationMs, easing = motionProfile.exit),
            )
        }
    }

    if (!visible && openProgress.value <= 0.001f) return
    if (visible) {
        BackHandler(enabled = true, onBack = onDismiss)
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Dim scrim backdrop synced to drawer progress
        val scrimAlpha = openProgress.value.coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrimAlpha }
                .background(colors.scrim)
                .then(
                    if (visible) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss,
                        )
                    } else Modifier,
                ),
        )

        // Slide-over WinUI 3 pane with detentSpring reveal + interactive leftward drag close
        FluentDrawerPaneContent(
            appName = appName,
            versionText = versionText,
            primaryEntries = primaryEntries,
            quickEntries = quickEntries,
            aboutEntry = aboutEntry,
            onClose = onDismiss,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(drawerWidth)
                .fillMaxHeight()
                .offset { IntOffset((-drawerWidthPx * (1f - openProgress.value)).roundToInt(), 0) }
                .pointerInput(drawerWidthPx, visible) {
                    if (!visible) return@pointerInput
                    var dragged = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragged = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            if (dragAmount < 0f || dragged < 0f) {
                                change.consume()
                                dragged = (dragged + dragAmount).coerceIn(-drawerWidthPx, 0f)
                                val target = (1f + dragged / drawerWidthPx).coerceIn(0f, 1f)
                                scope.launch { openProgress.snapTo(target) }
                            }
                        },
                        onDragEnd = {
                            if (dragged < -drawerWidthPx * 0.28f) {
                                onDismiss()
                            } else {
                                scope.launch {
                                    openProgress.animateTo(
                                        targetValue = 1f,
                                        animationSpec = motionProfile.detentSpring(visibilityThreshold = 0.002f),
                                    )
                                }
                            }
                            dragged = 0f
                        },
                        onDragCancel = {
                            dragged = 0f
                            scope.launch {
                                openProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = motionProfile.detentSpring(visibilityThreshold = 0.002f),
                                )
                            }
                        },
                    )
                },
        )
    }
}

@Composable
fun FluentDrawerPaneContent(
    appName: String,
    versionText: String,
    primaryEntries: List<DrawerNavEntry>,
    quickEntries: List<DrawerNavEntry>,
    aboutEntry: DrawerNavEntry,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    Row(
        modifier = modifier
            .shadow(16.dp)
            .background(colors.flyoutSurface),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start)),
        ) {
            // Drawer top bar (hamburger + app mark + title + version)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    FluentIcon(
                        imageVector = FluentIcons.Navigation,
                        contentDescription = "收起侧边栏",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(colors.accentContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    FluentIcon(
                        imageVector = FluentIcons.MusicNote,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(12.dp),
                    )
                }
                FluentText(
                    text = appName,
                    style = FluentTheme.typography.bodyStrong.copy(fontSize = 13.5.sp),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                FluentText(
                    text = versionText,
                    style = FluentTheme.typography.caption.copy(fontSize = 11.sp),
                    color = colors.textSecondary,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                primaryEntries.forEach { entry ->
                    DrawerEntryItem(entry = entry, onAfterClick = onClose)
                }

                if (quickEntries.isNotEmpty()) {
                    FluentDivider(
                        color = colors.divider,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                    )
                    quickEntries.forEach { entry ->
                        DrawerEntryItem(entry = entry, onAfterClick = onClose)
                    }
                }

                FluentDivider(
                    color = colors.divider,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                )
                DrawerEntryItem(entry = aboutEntry, onAfterClick = onClose)
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(colors.divider),
        )
    }
}

@Composable
private fun DrawerEntryItem(
    entry: DrawerNavEntry,
    onAfterClick: () -> Unit,
) {
    val colors = FluentTheme.colors
    var expanded by remember(entry.id, entry.initiallyExpanded) { mutableStateOf(entry.initiallyExpanded) }
    val itemShape = RoundedCornerShape(5.dp)
    val selectedBg = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.055f)
    val bg by animateColorAsState(
        targetValue = if (entry.selected) selectedBg else Color.Transparent,
        animationSpec = tween(160),
        label = "drawerItemBg",
    )
    val indicatorH by animateDpAsState(
        targetValue = if (entry.selected) 18.dp else 0.dp,
        animationSpec = tween(180),
        label = "drawerIndicatorH",
    )
    val chevronAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "drawerChevron",
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(itemShape)
                .background(bg, itemShape)
                .clickable {
                    entry.onClick()
                    if (entry.subItems.isEmpty()) {
                        onAfterClick()
                    } else {
                        expanded = !expanded
                    }
                },
        ) {
            if (indicatorH > 0.dp) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 2.dp)
                        .width(3.dp)
                        .height(indicatorH)
                        .clip(CircleShape)
                        .background(colors.accent),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FluentIcon(
                    imageVector = entry.icon,
                    contentDescription = entry.label,
                    tint = if (entry.selected) colors.textPrimary else colors.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
                FluentText(
                    text = entry.label,
                    style = if (entry.selected) FluentTheme.typography.bodyStrong.copy(fontSize = 14.sp)
                    else FluentTheme.typography.body.copy(fontSize = 14.sp),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (entry.subItems.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { expanded = !expanded },
                        contentAlignment = Alignment.Center,
                    ) {
                        FluentIcon(
                            imageVector = FluentIcons.ChevronDown,
                            contentDescription = if (expanded) "收起子菜单" else "展开子菜单",
                            tint = colors.textSecondary,
                            modifier = Modifier
                                .size(14.dp)
                                .rotate(chevronAngle),
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = expanded && entry.subItems.isNotEmpty(),
            enter = expandVertically(tween(180)) + fadeIn(tween(150)),
            exit = shrinkVertically(tween(150)) + fadeOut(tween(120)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                entry.subItems.forEach { sub ->
                    val subBg = if (sub.selected) selectedBg else Color.Transparent
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .clip(itemShape)
                            .background(subBg, itemShape)
                            .clickable {
                                sub.onClick()
                                onAfterClick()
                            },
                    ) {
                        if (sub.selected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 2.dp)
                                    .width(3.dp)
                                    .height(14.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent),
                            )
                        }
                        FluentText(
                            text = sub.label,
                            style = if (sub.selected) FluentTheme.typography.bodyStrong.copy(fontSize = 13.sp)
                            else FluentTheme.typography.body.copy(fontSize = 13.sp),
                            color = if (sub.selected) colors.accent else colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 42.dp, end = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * ClassIsland-style About page expandable cards (replicates Figures 3, 4, and 5).
 */
@Composable
fun FluentAboutPageContent(
    versionName: String,
    versionCode: Int,
    onOpenRepo: () -> Unit,
    onOpenReleases: () -> Unit,
    onOpenIssues: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenSafeMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FluentSettingsExpander(
            title = "FluentLyric",
            leadingIcon = FluentIcons.MusicNote,
            initiallyExpanded = true,
            headerTrailing = {
                FluentText(
                    text = "$versionName (build $versionCode)",
                    style = FluentTheme.typography.caption.copy(fontSize = 11.5.sp),
                    color = colors.textSecondary,
                )
            },
        ) {
            FluentExpanderRow {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FluentText(
                        text = "Copyright (c) 2026 StoVanil",
                        style = FluentTheme.typography.bodyStrong.copy(fontSize = 13.sp),
                        color = colors.textPrimary,
                    )
                    FluentText(
                        text = "本项目基于 AGPL-3.0-only 获得许可。",
                        style = FluentTheme.typography.caption.copy(fontSize = 11.5.sp),
                        color = colors.textSecondary,
                    )
                }
                FluentText(
                    text = "开放源代码许可",
                    style = FluentTheme.typography.caption.copy(fontSize = 12.sp),
                    color = colors.accent,
                    modifier = Modifier.clickable(onClick = onOpenRepo),
                )
            }
            FluentExpanderRow(showTopDivider = true) {
                FluentText(
                    text = "常用链接",
                    style = FluentTheme.typography.body.copy(fontSize = 13.sp),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    FluentText(
                        text = "GitHub",
                        style = FluentTheme.typography.caption.copy(fontSize = 12.sp),
                        color = colors.accent,
                        modifier = Modifier.clickable(onClick = onOpenRepo),
                    )
                    FluentText(
                        text = "Releases",
                        style = FluentTheme.typography.caption.copy(fontSize = 12.sp),
                        color = colors.accent,
                        modifier = Modifier.clickable(onClick = onOpenReleases),
                    )
                }
            }
        }

        FluentSettingsExpander(
            title = "遇到问题？",
            leadingIcon = FluentIcons.QuestionCircle,
            initiallyExpanded = true,
        ) {
            FluentExpanderRow(onClick = onOpenIssues) {
                FluentText(
                    text = "问题反馈 / 功能建议",
                    style = FluentTheme.typography.body.copy(fontSize = 13.5.sp),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                FluentIcon(
                    imageVector = FluentIcons.OpenExternal,
                    contentDescription = "打开外部链接",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(15.dp),
                )
            }
            FluentExpanderRow(showTopDivider = true, onClick = onOpenSafeMode) {
                FluentText(
                    text = "进入安全模式",
                    style = FluentTheme.typography.body.copy(fontSize = 13.5.sp),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                FluentIcon(
                    imageVector = FluentIcons.ChevronRight,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(14.dp),
                )
            }
            FluentExpanderRow(showTopDivider = true, onClick = onOpenDiagnostics) {
                FluentText(
                    text = "查看诊断信息",
                    style = FluentTheme.typography.body.copy(fontSize = 13.5.sp),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        FluentSettingsExpander(
            title = "鸣谢",
            leadingIcon = FluentIcons.Heart,
            initiallyExpanded = true,
        ) {
            FluentExpanderRow {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    FluentText(
                        text = "界面语言参考 ClassIsland / FluentAvalonia（WinUI 3）设计规范。",
                        style = FluentTheme.typography.caption.copy(fontSize = 12.2.sp, lineHeight = 18.sp),
                        color = colors.textSecondary,
                    )
                    FluentText(
                        text = "集成 LyricKt 逐字渲染引擎、ViPER4Android 调音、QuickJS 音源沙箱、Microsoft Fluent UI System Icons 与 Miuix OS3 流光背景。",
                        style = FluentTheme.typography.caption.copy(fontSize = 12.2.sp, lineHeight = 18.sp),
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}

/**
 * ClassIsland Pad-style centered floating bottom drawer panel (matches uploaded Pad screenshot):
 * top horizontal underlined tab strip + right quick controls + close `×` button + subtle vertical scrollbar.
 */
@Composable
fun FluentPadFloatingDrawerPanel(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tabs: List<String> = emptyList(),
    selectedTabIndex: Int = 0,
    onSelectTab: ((Int) -> Unit)? = null,
    headerTrailing: @Composable RowScope.() -> Unit = {},
    showScrollbarThumb: Boolean = true,
    showTopDragHandle: Boolean = true,
    dragHeaderModifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FluentTheme.colors
    val topShape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    val effectiveTabs = if (tabs.isNotEmpty()) tabs else listOf(title)

    Column(
        modifier = modifier
            .shadow(18.dp, topShape, ambientColor = Color.Black.copy(alpha = 0.22f), spotColor = Color.Black.copy(alpha = 0.22f))
            .clip(topShape)
            .background(colors.flyoutSurface, topShape)
            .border(1.dp, colors.flyoutBorder, topShape),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(dragHeaderModifier),
        ) {
            if (showTopDragHandle) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 9.dp, bottom = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(colors.textTertiary.copy(alpha = 0.45f)),
                    )
                }
            }
            // Horizontal underlined tab header bar (unified Phone & Pad style)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .padding(start = 18.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    effectiveTabs.forEachIndexed { idx, label ->
                        val selected = idx == selectedTabIndex.coerceIn(0, effectiveTabs.lastIndex)
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .clickable(enabled = onSelectTab != null) { onSelectTab?.invoke(idx) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (idx == 0 && icon != null) {
                                    FluentIcon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) colors.textPrimary else colors.textSecondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                FluentText(
                                    text = label,
                                    style = if (selected) FluentTheme.typography.bodyStrong.copy(fontSize = 14.sp)
                                    else FluentTheme.typography.body.copy(fontSize = 14.sp),
                                    color = if (selected) colors.textPrimary else colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .width(44.dp)
                                        .height(2.5.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent),
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    headerTrailing()
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        FluentIcon(
                            imageVector = FluentIcons.Close,
                            contentDescription = "关闭抽屉",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }

        FluentDivider(color = colors.divider)

        Box(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .padding(end = if (showScrollbarThumb) 10.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )
            if (showScrollbarThumb) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 18.dp, end = 6.dp)
                        .width(3.dp)
                        .height(92.dp)
                        .clip(CircleShape)
                        .background(colors.textTertiary.copy(alpha = 0.42f)),
                )
            }
        }
    }
}
