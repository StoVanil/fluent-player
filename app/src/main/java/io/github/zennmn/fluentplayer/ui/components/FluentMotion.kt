package io.github.zennmn.fluentplayer.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Official Microsoft Fluent 2 / WinUI 3 motion curves.
 */
object FluentEasing {
    val Standard = CubicBezierEasing(0.33f, 0.0f, 0.0f, 1.0f)
    val Decelerate = CubicBezierEasing(0.1f, 0.9f, 0.2f, 1.0f)
    val Accelerate = CubicBezierEasing(0.7f, 0.0f, 1.0f, 0.5f)
}

/**
 * Motion curves extracted from CurveDemo v1.3.55.0 (`MSEDGE-CORE/CurveDemo`).
 */
object CurveDemoEasing {
    /**
     * Damped harmonic oscillator with ω = 4π / T (matching `MainPage.xaml.cs:120-152`).
     * Normalized against raw(T) so `transform(0f) == 0f` and `transform(1f) == 1f`
     * while preserving genuine underdamped overshoot (e.g., ~1.1% at ζ=0.82, T=1.1s).
     */
    fun spring(dampingRatio: Float, durationSeconds: Float = 1.1f): Easing {
        val tDur = durationSeconds.coerceAtLeast(0.1f).toDouble()
        val z = dampingRatio.coerceAtLeast(0.05f).toDouble()
        val w = (4.0 * PI) / tDur

        fun evalRaw(t: Double): Double = when {
            z < 0.999 -> {
                val wd = w * sqrt(1.0 - z * z)
                1.0 - exp(-z * w * t) * (cos(wd * t) + z * (w / wd) * sin(wd * t))
            }
            z <= 1.001 -> {
                1.0 - exp(-w * t) * (1.0 + w * t)
            }
            else -> {
                val s = sqrt(z * z - 1.0)
                val l1 = w * (z - s)
                val l2 = w * (z + s)
                1.0 + (l1 * exp(-l2 * t) - l2 * exp(-l1 * t)) / (l2 - l1)
            }
        }

        val endValue = evalRaw(tDur).takeIf { it > 1e-6 } ?: 1.0
        return Easing { fraction ->
            when {
                fraction <= 0f -> 0f
                fraction >= 1f -> 1f
                else -> (evalRaw(fraction.toDouble() * tDur) / endValue).toFloat()
            }
        }
    }

    /**
     * WinUI/WPF PowerEase EaseOut: `1 - (1 - t)^p`.
     */
    fun powerEaseOut(power: Float): Easing = Easing { t ->
        val x = t.coerceIn(0f, 1f)
        1f - (1f - x).pow(power)
    }

    /**
     * WinUI/WPF BackEase EaseOut: `1 - ((1 - t)^3 - (1 - t) * sin((1 - t) * π) * a)`.
     */
    fun backEaseOut(amplitude: Float = 0.15f): Easing = Easing { t ->
        val u = (1f - t.coerceIn(0f, 1f)).toDouble()
        (1.0 - (u.pow(3.0) - u * sin(u * PI) * amplitude.toDouble())).toFloat()
    }

    val SpringBrisk: Easing = spring(dampingRatio = 0.62f, durationSeconds = 0.85f)
    val SpringCritical: Easing = spring(dampingRatio = 1.0f, durationSeconds = 0.65f)
    val Power55: Easing = powerEaseOut(5.5f)
    val Power52: Easing = powerEaseOut(5.2f)
    val Power50: Easing = powerEaseOut(5.0f)
    val Power40: Easing = powerEaseOut(4.0f)
    val Power30: Easing = powerEaseOut(3.0f)
    val BackSoft: Easing = backEaseOut(0.15f)
    val KeySplineFastIn: Easing = CubicBezierEasing(0.2f, 1.0f, 0.0f, 1.0f)
    val KeySplineSoftOut: Easing = CubicBezierEasing(0.4f, 0.0f, 0.7f, 1.0f)
}

enum class MotionCurvePreset(
    val id: String,
    val label: String,
    val description: String,
) {
    FLUENT_2(
        id = "fluent_2",
        label = "Fluent 2",
        description = "微软官方 Fluent 2 贝塞尔曲线（Decelerate / Standard / Accelerate）",
    ),
    CURVE_DEMO_SPRING(
        id = "curvedemo_spring",
        label = "轻快弹簧",
        description = "物理阻尼弹簧（ζ=0.62 · 末尾轻快回弹过冲，覆盖切页/抽屉/封面）",
    ),
    CURVE_DEMO_POWER(
        id = "curvedemo_power",
        label = "柔和疾速",
        description = "CurveDemo 1.3.55 关键帧缓动（PowerEase 5.5 + BackEase 0.15）",
    ),
    MEILOX_APPLE(
        id = "meilox_apple",
        label = "MeiloX",
        description = "移植 MeiloX / Apple Music 丝滑阻尼弹簧（容器无过冲 · 封面/歌词双源联动）",
    ),
}

data class MotionCurveProfile(
    val preset: MotionCurvePreset,
    val enterSpatial: Easing,
    val enterOpacity: Easing,
    val standard: Easing,
    val exit: Easing,
    val backBounce: Easing,
    val enterDurationMs: Int,
    val exitDurationMs: Int,
    val standardDurationMs: Int,
    val drawerEnterDurationMs: Int,
    val drawerExitDurationMs: Int,
    val cardRevealDurationMs: Int,
) {
    /** Physics spring / tween spec for spatial transitions (morphs, reveals, tab slides). */
    fun <T> spatialSpring(visibilityThreshold: T? = null): FiniteAnimationSpec<T> = when (preset) {
        MotionCurvePreset.CURVE_DEMO_SPRING -> spring(
            dampingRatio = 0.62f,
            stiffness = 360f,
            visibilityThreshold = visibilityThreshold,
        )
        MotionCurvePreset.CURVE_DEMO_POWER -> spring(
            dampingRatio = 0.80f,
            stiffness = 480f,
            visibilityThreshold = visibilityThreshold,
        )
        MotionCurvePreset.MEILOX_APPLE -> spring(
            dampingRatio = MeiloXMotionConstants.LyricMorphDamping,
            stiffness = MeiloXMotionConstants.LyricMorphStiffness,
            visibilityThreshold = visibilityThreshold,
        )
        MotionCurvePreset.FLUENT_2 -> tween(durationMillis = enterDurationMs, easing = enterSpatial)
    }

    /** Livelier spring spec for swipe snap-back and cover settlement. */
    fun <T> bounceSpring(visibilityThreshold: T? = null): FiniteAnimationSpec<T> = when (preset) {
        MotionCurvePreset.CURVE_DEMO_SPRING -> spring(
            dampingRatio = 0.56f,
            stiffness = 420f,
            visibilityThreshold = visibilityThreshold,
        )
        MotionCurvePreset.CURVE_DEMO_POWER -> spring(
            dampingRatio = 0.72f,
            stiffness = 460f,
            visibilityThreshold = visibilityThreshold,
        )
        MotionCurvePreset.MEILOX_APPLE -> spring(
            dampingRatio = MeiloXMotionConstants.CoverPlayDamping,
            stiffness = MeiloXMotionConstants.FavoriteSettleStiffness,
            visibilityThreshold = visibilityThreshold,
        )
        MotionCurvePreset.FLUENT_2 -> spring(
            dampingRatio = 0.88f,
            stiffness = 440f,
            visibilityThreshold = visibilityThreshold,
        )
    }

    /** Smooth detent spring for MiniPlayer expand/collapse and dual-detent sheets. */
    fun <T> detentSpring(visibilityThreshold: T? = null): FiniteAnimationSpec<T> = when (preset) {
        MotionCurvePreset.CURVE_DEMO_SPRING -> spring(
            dampingRatio = 0.68f,
            stiffness = 340f,
            visibilityThreshold = visibilityThreshold,
        )
        MotionCurvePreset.CURVE_DEMO_POWER -> spring(
            dampingRatio = 0.86f,
            stiffness = 400f,
            visibilityThreshold = visibilityThreshold,
        )
        MotionCurvePreset.MEILOX_APPLE -> spring(
            dampingRatio = MeiloXMotionConstants.PlayerSheetDamping,
            stiffness = MeiloXMotionConstants.PlayerSheetStiffness,
            visibilityThreshold = visibilityThreshold,
        )
        MotionCurvePreset.FLUENT_2 -> spring(
            dampingRatio = 0.94f,
            stiffness = 420f,
            visibilityThreshold = visibilityThreshold,
        )
    }
}

fun MotionCurvePreset.profile(): MotionCurveProfile = when (this) {
    MotionCurvePreset.FLUENT_2 -> MotionCurveProfile(
        preset = this,
        enterSpatial = FluentEasing.Decelerate,
        enterOpacity = FluentEasing.Decelerate,
        standard = FluentEasing.Standard,
        exit = FluentEasing.Accelerate,
        backBounce = FluentEasing.Decelerate,
        enterDurationMs = 260,
        exitDurationMs = 160,
        standardDurationMs = 220,
        drawerEnterDurationMs = 320,
        drawerExitDurationMs = 220,
        cardRevealDurationMs = 300,
    )
    MotionCurvePreset.CURVE_DEMO_SPRING -> MotionCurveProfile(
        preset = this,
        enterSpatial = CurveDemoEasing.SpringBrisk,
        enterOpacity = CurveDemoEasing.SpringCritical,
        standard = CurveDemoEasing.SpringCritical,
        exit = CurveDemoEasing.Power52,
        backBounce = CurveDemoEasing.SpringBrisk,
        enterDurationMs = 420,
        exitDurationMs = 200,
        standardDurationMs = 300,
        drawerEnterDurationMs = 460,
        drawerExitDurationMs = 260,
        cardRevealDurationMs = 440,
    )
    MotionCurvePreset.CURVE_DEMO_POWER -> MotionCurveProfile(
        preset = this,
        enterSpatial = CurveDemoEasing.Power55,
        enterOpacity = CurveDemoEasing.Power40,
        standard = CurveDemoEasing.Power50,
        exit = CurveDemoEasing.KeySplineSoftOut,
        backBounce = CurveDemoEasing.BackSoft,
        enterDurationMs = 340,
        exitDurationMs = 190,
        standardDurationMs = 260,
        drawerEnterDurationMs = 400,
        drawerExitDurationMs = 250,
        cardRevealDurationMs = 360,
    )
    MotionCurvePreset.MEILOX_APPLE -> MotionCurveProfile(
        preset = this,
        enterSpatial = MeiloXMotionConstants.CoverPauseEasing,
        enterOpacity = MeiloXMotionConstants.EaseOutQuad,
        standard = MeiloXMotionConstants.CoverPauseEasing,
        exit = MeiloXMotionConstants.EaseOutQuad,
        backBounce = MeiloXMotionConstants.CoverPauseEasing,
        enterDurationMs = 360,
        exitDurationMs = 220,
        standardDurationMs = 280,
        drawerEnterDurationMs = 420,
        drawerExitDurationMs = 260,
        cardRevealDurationMs = 380,
    )
}

val LocalMotionCurvePreset = staticCompositionLocalOf { MotionCurvePreset.FLUENT_2 }

object FluentDuration {
    const val Enter = 280
    const val Exit = 170
    const val Standard = 220
    const val PureFadeIn = 320
    const val PureFadeOut = 680
}

/**
 * Pure geometry rect for continuous shared-element cover/card morph animations.
 * Allows slight underdamped spring overshoot (fraction < 0 or > 1) while keeping width/height >= 1f.
 */
data class MorphRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val cornerDp: Float,
)

fun lerpMorphRect(start: MorphRect, end: MorphRect, fraction: Float): MorphRect = MorphRect(
    left = start.left + (end.left - start.left) * fraction,
    top = start.top + (end.top - start.top) * fraction,
    width = (start.width + (end.width - start.width) * fraction).coerceAtLeast(1f),
    height = (start.height + (end.height - start.height) * fraction).coerceAtLeast(1f),
    cornerDp = (start.cornerDp + (end.cornerDp - start.cornerDp) * fraction).coerceAtLeast(0f),
)

/**
 * Converts root-space bounds into a container's local coordinate space so shared-element
 * cover & title morph overlays align pixel-accurately regardless of window/inset origin.
 */
fun normalizeRootRectToLocal(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    containerOriginX: Float,
    containerOriginY: Float,
    cornerDp: Float,
): MorphRect = MorphRect(
    left = left - containerOriginX,
    top = top - containerOriginY,
    width = (right - left).coerceAtLeast(1f),
    height = (bottom - top).coerceAtLeast(1f),
    cornerDp = cornerDp,
)

/**
 * Seamless title handoff progress for collapsible hero headers:
 * stays at 0f while the display title is clear below the banner, then glides 0 -> 1
 * as the title crosses into the sticky top bar.
 */
fun computeHeroTitleHandoff(collapseProgress: Float): Float =
    ((collapseProgress.coerceIn(0f, 1f) - 0.52f) / 0.48f).coerceIn(0f, 1f)

const val FLUENT_HERO_COLLAPSE_TRAVEL_DP = 176f

/**
 * Strictly continuous visual metrics for [FluentCollapsingHeroHeader] (zero conditional layout
 * jumps, zero final-segment flashes, 1:1 scroll-locked height travel).
 */
data class HeroHeaderCollapseMetrics(
    val extraHeightDp: Float,
    val bannerAlpha: Float,
    val bannerParallaxDp: Float,
    val overlayAlpha: Float,
    val chromeDarkBlend: Float,
    val topBarBgAlpha: Float,
    val titleHandoff: Float,
    val bodyTitleAlpha: Float,
    val titleFontSp: Float,
)

fun computeHeroHeaderCollapseMetrics(
    collapseProgress: Float,
    heroEnabled: Boolean,
): HeroHeaderCollapseMetrics {
    val p = if (heroEnabled) collapseProgress.coerceIn(0f, 1f) else 1f
    val extraHeightDp = if (heroEnabled) FLUENT_HERO_COLLAPSE_TRAVEL_DP * (1f - p) else 0f
    val bannerAlpha = (1f - p * 1.18f).coerceIn(0f, 1f)
    val bannerParallaxDp = p * 44f
    val overlayAlpha = (1f - p * 1.85f).coerceIn(0f, 1f)
    val chromeDarkBlend = ((p - 0.35f) / 0.35f).coerceIn(0f, 1f)
    val topBarBgAlpha = ((p - 0.40f) / 0.45f).coerceIn(0f, 1f)
    val titleHandoff = if (heroEnabled) computeHeroTitleHandoff(p) else 0f
    val bodyTitleAlpha = if (heroEnabled) (1f - titleHandoff * 1.15f).coerceIn(0f, 1f) else 1f
    val titleFontSp = 30f + (22f - 30f) * p
    return HeroHeaderCollapseMetrics(
        extraHeightDp = extraHeightDp,
        bannerAlpha = bannerAlpha,
        bannerParallaxDp = bannerParallaxDp,
        overlayAlpha = overlayAlpha,
        chromeDarkBlend = chromeDarkBlend,
        topBarBgAlpha = topBarBgAlpha,
        titleHandoff = titleHandoff,
        bodyTitleAlpha = bodyTitleAlpha,
        titleFontSp = titleFontSp,
    )
}

/**
 * Pure 1:1 scroll-consumption step for collapsible hero headers.
 * Returns `(newOffsetPx, consumedDeltaY)` where `deltaY < 0` collapses and `deltaY > 0` expands.
 */
fun computeHeroCollapseDelta(
    currentOffsetPx: Float,
    maxCollapsePx: Float,
    deltaY: Float,
): Pair<Float, Float> {
    val safeMax = maxCollapsePx.coerceAtLeast(0f)
    val safeCurrent = currentOffsetPx.coerceIn(0f, safeMax)
    val next = (safeCurrent - deltaY).coerceIn(0f, safeMax)
    val consumedY = safeCurrent - next
    return next to consumedY
}

/**
 * CoordinatorLayout-style nested scroll state for [FluentCollapsingHeroHeader]:
 * - Consumes upward scroll (`deltaY < 0`) strictly 1:1 before inner lists scroll.
 * - Re-expands on downward scroll (`deltaY > 0`) once the inner list reaches its top.
 * - Gently snaps half-collapsed states on fling end so headers never stall halfway.
 */
@Stable
class FluentHeroCollapseState(
    maxCollapsePx: Float,
    initialCollapsed: Boolean,
    private val scope: CoroutineScope,
) {
    var maxCollapsePx: Float = maxCollapsePx.coerceAtLeast(1f)
        internal set
    var enabled: Boolean = true
        internal set
    var offsetPx by mutableFloatStateOf(if (initialCollapsed) this.maxCollapsePx else 0f)
        private set
    private var settleJob: Job? = null

    val progress: Float
        get() = if (maxCollapsePx <= 0f) 1f else (offsetPx / maxCollapsePx).coerceIn(0f, 1f)

    val isCollapsed: Boolean
        get() = progress >= 0.5f

    fun snapTo(collapsed: Boolean) {
        settleJob?.cancel()
        offsetPx = if (collapsed) maxCollapsePx else 0f
    }

    fun animateTo(collapsed: Boolean, initialVelocityPx: Float = 0f) {
        settleJob?.cancel()
        val start = offsetPx
        val target = if (collapsed) maxCollapsePx else 0f
        if (kotlin.math.abs(target - start) < 0.5f) {
            offsetPx = target
            return
        }
        settleJob = scope.launch {
            Animatable(start).animateTo(
                targetValue = target,
                initialVelocity = initialVelocityPx,
                animationSpec = spring(dampingRatio = 0.92f, stiffness = 420f, visibilityThreshold = 0.5f),
            ) {
                offsetPx = value.coerceIn(0f, maxCollapsePx)
            }
        }
    }

    fun consumeBannerDrag(deltaY: Float) {
        if (!enabled) return
        settleJob?.cancel()
        val (next, _) = computeHeroCollapseDelta(offsetPx, maxCollapsePx, deltaY)
        offsetPx = next
    }

    fun settleBannerDrag(velocityY: Float) {
        if (!enabled) return
        val shouldCollapse = when {
            velocityY < -250f -> true
            velocityY > 250f -> false
            else -> progress >= 0.45f
        }
        animateTo(shouldCollapse, initialVelocityPx = -velocityY)
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (!enabled || available.y >= 0f || offsetPx >= maxCollapsePx) return Offset.Zero
            settleJob?.cancel()
            val (next, consumedY) = computeHeroCollapseDelta(offsetPx, maxCollapsePx, available.y)
            offsetPx = next
            return Offset(0f, consumedY)
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (!enabled || available.y <= 0f || offsetPx <= 0f) return Offset.Zero
            settleJob?.cancel()
            val (next, consumedY) = computeHeroCollapseDelta(offsetPx, maxCollapsePx, available.y)
            offsetPx = next
            return Offset(0f, consumedY)
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (enabled && offsetPx > 1f && offsetPx < maxCollapsePx - 1f) {
                val shouldCollapse = when {
                    available.y < -250f -> true
                    available.y > 250f -> false
                    else -> progress >= 0.45f
                }
                animateTo(shouldCollapse, initialVelocityPx = -available.y)
            }
            return Velocity.Zero
        }
    }
}

@Composable
fun rememberFluentHeroCollapseState(
    maxCollapseDp: Dp = FLUENT_HERO_COLLAPSE_TRAVEL_DP.dp,
    initialCollapsed: Boolean = false,
    enabled: Boolean = true,
): FluentHeroCollapseState {
    val density = LocalDensity.current
    val maxPx = with(density) { maxCollapseDp.toPx() }.coerceAtLeast(1f)
    val scope = rememberCoroutineScope()
    val state = remember(scope) {
        FluentHeroCollapseState(
            maxCollapsePx = maxPx,
            initialCollapsed = initialCollapsed,
            scope = scope,
        )
    }
    state.maxCollapsePx = maxPx
    state.enabled = enabled
    return state
}

/**
 * Scroll-driven visual metrics for the X (Twitter) iOS-style profile header used on
 * Artist, Album, and User detail screens. Every property is a pure continuous function
 * of real-time scroll & pull-down offsets (fully reversible, zero triggered timers).
 */
data class XProfileHeaderMetrics(
    val bannerHeightPx: Float,
    val bannerOffsetYPx: Float,
    val bannerScale: Float,
    val bannerBlurDp: Float,
    val bannerScrimAlpha: Float,
    val isBannerOnTop: Boolean,
    val avatarScale: Float,
    val pullIndicatorAlpha: Float,
    val pullIndicatorSpinning: Boolean,
    val titleHandoffProgress: Float,
    val stickyTitleTranslationYPx: Float,
)

fun computeXProfileHeaderMetrics(
    scrollOffsetPx: Float,
    pullOffsetPx: Float,
    baseBannerHeightPx: Float,
    stickyBarHeightPx: Float,
    maxPullPx: Float,
    refreshThresholdPx: Float,
    postStickyBlurRangePx: Float,
    titleHandoffStartPx: Float,
    titleHandoffEndPx: Float,
    stickyTitleSlidePx: Float,
): XProfileHeaderMetrics {
    val collapseRangePx = (baseBannerHeightPx - stickyBarHeightPx).coerceAtLeast(1f)
    val safeScroll = scrollOffsetPx.coerceAtLeast(0f)
    val safePull = pullOffsetPx.coerceAtLeast(0f)
    val pullFrac = (safePull / maxPullPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val collapseFrac = (safeScroll / collapseRangePx).coerceIn(0f, 1f)
    val postStickyFrac = ((safeScroll - collapseRangePx) / postStickyBlurRangePx.coerceAtLeast(1f)).coerceIn(0f, 1f)

    val bannerHeightPx = baseBannerHeightPx + safePull
    val bannerOffsetYPx = if (safePull > 0f) 0f else -minOf(safeScroll, collapseRangePx)
    val bannerScale = 1f + pullFrac * 0.35f
    val bannerBlurDp = maxOf(pullFrac * 20f, postStickyFrac * 18f)
    val bannerScrimAlpha = (0.16f + pullFrac * 0.22f + postStickyFrac * 0.44f).coerceIn(0f, 0.78f)
    val isBannerOnTop = safePull <= 0f && safeScroll >= collapseRangePx
    val avatarScale = 1f - 0.35f * collapseFrac
    val safeThreshold = refreshThresholdPx.coerceAtLeast(1f)
    val pullIndicatorAlpha = ((safePull - safeThreshold * 0.35f) / (safeThreshold * 0.65f)).coerceIn(0f, 1f)
    val pullIndicatorSpinning = safePull >= safeThreshold
    val handoffSpan = (titleHandoffEndPx - titleHandoffStartPx).coerceAtLeast(1f)
    val titleHandoffProgress = ((safeScroll - titleHandoffStartPx) / handoffSpan).coerceIn(0f, 1f)
    val stickyTitleTranslationYPx = (1f - titleHandoffProgress) * stickyTitleSlidePx

    return XProfileHeaderMetrics(
        bannerHeightPx = bannerHeightPx,
        bannerOffsetYPx = bannerOffsetYPx,
        bannerScale = bannerScale,
        bannerBlurDp = bannerBlurDp,
        bannerScrimAlpha = bannerScrimAlpha,
        isBannerOnTop = isBannerOnTop,
        avatarScale = avatarScale,
        pullIndicatorAlpha = pullIndicatorAlpha,
        pullIndicatorSpinning = pullIndicatorSpinning,
        titleHandoffProgress = titleHandoffProgress,
        stickyTitleTranslationYPx = stickyTitleTranslationYPx,
    )
}

/**
 * Directional tab/view transition driven by active curve preset.
 * Uses real physics `spring` with 14% horizontal travel on `CURVE_DEMO_SPRING`.
 */
fun fluentTabSlideTransition(
    forward: Boolean,
    preset: MotionCurvePreset = MotionCurvePreset.FLUENT_2,
): ContentTransform {
    val p = preset.profile()
    val enterFrac = if (preset == MotionCurvePreset.CURVE_DEMO_SPRING) 0.14f else 0.08f
    val enterOffset: (Int) -> Int = { width ->
        val delta = (width * enterFrac).toInt().coerceAtLeast(1)
        if (forward) delta else -delta
    }
    val exitOffset: (Int) -> Int = { width ->
        val delta = (width * 0.06f).toInt().coerceAtLeast(1)
        if (forward) -delta else delta
    }
    val slideInSpec: FiniteAnimationSpec<IntOffset> = when (preset) {
        MotionCurvePreset.CURVE_DEMO_SPRING -> spring(dampingRatio = 0.62f, stiffness = 340f)
        MotionCurvePreset.MEILOX_APPLE -> spring(
            dampingRatio = MeiloXMotionConstants.PlayerSheetDamping,
            stiffness = MeiloXMotionConstants.PlayerSheetStiffness,
        )
        else -> tween(durationMillis = p.enterDurationMs, easing = p.enterSpatial)
    }
    return (
        slideInHorizontally(
            animationSpec = slideInSpec,
            initialOffsetX = enterOffset,
        ) + fadeIn(animationSpec = tween(durationMillis = (p.enterDurationMs - 20).coerceAtLeast(140), easing = p.enterOpacity))
        ) togetherWith (
        slideOutHorizontally(
            animationSpec = tween(durationMillis = p.exitDurationMs, easing = p.exit),
            targetOffsetX = exitOffset,
        ) + fadeOut(animationSpec = tween(durationMillis = (p.exitDurationMs - 10).coerceAtLeast(100), easing = p.exit))
        )
}

/**
 * WinUI 3 drill-in / drill-out transition for playlist & entity detail navigation.
 * Uses real physics `spring` on `CURVE_DEMO_SPRING` for visible brisk overshoot.
 */
fun fluentDrillTransition(
    drillingIn: Boolean,
    preset: MotionCurvePreset = MotionCurvePreset.FLUENT_2,
): ContentTransform {
    val p = preset.profile()
    val fadeInDur = (p.enterDurationMs - 20).coerceAtLeast(140)
    val fadeOutDur = (p.exitDurationMs - 10).coerceAtLeast(100)
    val scaleInSpec: FiniteAnimationSpec<Float> = when (preset) {
        MotionCurvePreset.CURVE_DEMO_SPRING -> spring(dampingRatio = 0.62f, stiffness = 340f)
        MotionCurvePreset.MEILOX_APPLE -> spring(
            dampingRatio = MeiloXMotionConstants.PlayerSheetDamping,
            stiffness = MeiloXMotionConstants.PlayerSheetStiffness,
        )
        else -> tween(durationMillis = p.enterDurationMs, easing = p.enterSpatial)
    }
    return if (drillingIn) {
        (
            scaleIn(
                initialScale = if (preset == MotionCurvePreset.CURVE_DEMO_SPRING) 0.93f else 0.95f,
                animationSpec = scaleInSpec,
            ) + fadeIn(animationSpec = tween(durationMillis = fadeInDur, easing = p.enterOpacity))
            ) togetherWith (
            scaleOut(
                targetScale = 1.03f,
                animationSpec = tween(durationMillis = p.exitDurationMs, easing = p.exit),
            ) + fadeOut(animationSpec = tween(durationMillis = fadeOutDur, easing = p.exit))
            )
    } else {
        (
            scaleIn(
                initialScale = if (preset == MotionCurvePreset.CURVE_DEMO_SPRING) 1.04f else 1.03f,
                animationSpec = scaleInSpec,
            ) + fadeIn(animationSpec = tween(durationMillis = fadeInDur, easing = p.enterOpacity))
            ) togetherWith (
            scaleOut(
                targetScale = 0.96f,
                animationSpec = tween(durationMillis = p.exitDurationMs, easing = p.exit),
            ) + fadeOut(animationSpec = tween(durationMillis = fadeOutDur, easing = p.exit))
            )
    }
}

/**
 * Subtle crossfade + slight scale transition for mode switches and cover swaps.
 */
fun fluentCrossfadeTransition(
    durationIn: Int? = null,
    durationOut: Int? = null,
    preset: MotionCurvePreset = MotionCurvePreset.FLUENT_2,
): ContentTransform {
    val p = preset.profile()
    val inMs = durationIn ?: p.enterDurationMs
    val outMs = durationOut ?: p.exitDurationMs
    return (
        fadeIn(animationSpec = tween(durationMillis = inMs, easing = p.enterOpacity)) +
            scaleIn(
                initialScale = 0.985f,
                animationSpec = tween(durationMillis = inMs, easing = p.enterSpatial),
            )
        ) togetherWith fadeOut(
        animationSpec = tween(durationMillis = outMs, easing = p.exit),
    )
}

enum class PlayerControlsStyle(val id: String, val label: String) {
    FLUENT("fluent", "默认 Fluent"),
    MACOS_IMMERSIVE("macos", "Apple 沉浸白透"),
}

enum class PlayerLayoutStyle(val id: String, val label: String) {
    CLASSIC_FLUENT("classic", "经典双页"),
    LYRICS_INTEGRATED("integrated", "歌词集成"),
    MINIMAL_COVER("minimal_cover", "极简封面"),
}

/**
 * Pure alpha schedule for Apple Music-style white playback controls whose
 * translucency and gradient-to-white ramp adapt dynamically to backdrop luminance.
 */
data class ImmersiveWhitePalette(
    val primaryAlpha: Float,
    val secondaryAlpha: Float,
    val trackAlpha: Float,
    val fillAlpha: Float,
    val pillAlpha: Float,
    val borderAlpha: Float,
    val contrastScrimAlpha: Float,
    val gradientStartAlpha: Float,
    val gradientEndAlpha: Float,
)

fun computeImmersiveWhitePalette(backdropLuminance: Float): ImmersiveWhitePalette {
    val lum = backdropLuminance.coerceIn(0f, 1f)
    val t = ((lum - 0.12f) / 0.68f).coerceIn(0f, 1f)
    return ImmersiveWhitePalette(
        primaryAlpha = 0.88f + 0.11f * t,
        secondaryAlpha = 0.58f + 0.28f * t,
        trackAlpha = 0.20f + 0.16f * t,
        fillAlpha = 0.86f + 0.12f * t,
        pillAlpha = 0.13f + 0.15f * t,
        borderAlpha = 0.16f + 0.20f * t,
        contrastScrimAlpha = 0.24f * t,
        gradientStartAlpha = 0.22f + 0.26f * t,
        gradientEndAlpha = 0.84f + 0.15f * t,
    )
}

enum class CardRevealOrigin(val id: String, val label: String) {
    TOP_DOWN("top_down", "自上而下"),
    TOP_LEFT("top_left", "左上角展开"),
    TOP_RIGHT("top_right", "右上角展开"),
}

/**
 * Pure delay calculation for staggered song/playlist card reveal animations.
 */
fun computeCardRevealDelayMs(
    index: Int,
    columns: Int,
    origin: CardRevealOrigin,
): Int {
    val safeIndex = index.coerceAtLeast(0)
    val safeCols = columns.coerceAtLeast(1)
    val row = safeIndex / safeCols
    val col = safeIndex % safeCols
    return if (safeCols == 1 || origin == CardRevealOrigin.TOP_DOWN) {
        (row * 34).coerceAtMost(340)
    } else {
        val colRank = if (origin == CardRevealOrigin.TOP_LEFT) col else (safeCols - 1 - col)
        ((row + colRank) * 42).coerceAtMost(380)
    }
}

/**
 * Pure intensity taper for list card reveal animations:
 * returns `0f` immediately while fast-scrolling ([skipAnimation]) or past row 5 so
 * recycled items incur zero animation/graphicsLayer overhead during scroll flings.
 */
fun computeCardRevealIntensity(
    index: Int,
    columns: Int,
    skipAnimation: Boolean,
): Float {
    if (skipAnimation) return 0f
    val safeCols = columns.coerceAtLeast(1)
    val row = index.coerceAtLeast(0) / safeCols
    if (row >= 6) return 0f
    return (1f - row / 6f).coerceIn(0f, 1f)
}

/**
 * Computes the vertical reveal start offset (in dp) as a function of live scroll speed.
 * - Slow scroll (<= 280 dp/s): gentle 20dp reveal right near the card position.
 * - Fast scroll (280..2200 dp/s): ramps smoothly downward toward the bottom tab bar (156dp).
 */
fun computeVelocityRevealStartOffsetDp(
    scrollSpeedDpPerSec: Float,
    baseOffsetDp: Float = 20f,
    maxBottomOffsetDp: Float = 156f,
): Float {
    val speed = scrollSpeedDpPerSec.coerceAtLeast(0f)
    if (speed <= 280f) return baseOffsetDp
    val t = ((speed - 280f) / (2200f - 280f)).coerceIn(0f, 1f)
    val eased = t * t * (3f - 2f * t)
    return baseOffsetDp + (maxBottomOffsetDp - baseOffsetDp) * eased
}

@Stable
class ListScrollVelocityState {
    var scrollSpeedDpPerSec by mutableFloatStateOf(0f)
        internal set
    var isFastScrolling by mutableStateOf(false)
        internal set
}

@Composable
fun rememberListScrollVelocity(listState: LazyListState): ListScrollVelocityState {
    val state = remember(listState) { ListScrollVelocityState() }
    val density = LocalDensity.current
    LaunchedEffect(listState, density) {
        var prevIndex = listState.firstVisibleItemIndex
        var prevOffsetPx = listState.firstVisibleItemScrollOffset
        var prevTimeMs = System.nanoTime() / 1_000_000L
        snapshotFlow {
            Triple(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
                listState.isScrollInProgress,
            )
        }.collect { (idx, offsetPx, scrolling) ->
            val nowMs = System.nanoTime() / 1_000_000L
            val dtSec = ((nowMs - prevTimeMs).coerceAtLeast(16L)) / 1000f
            val estItemPx = with(density) { 68.dp.toPx() }
            val deltaPx = kotlin.math.abs(((idx - prevIndex) * estItemPx) + (offsetPx - prevOffsetPx))
            val instantDpPerSec = (deltaPx / density.density) / dtSec
            if (!scrolling) {
                state.scrollSpeedDpPerSec = 0f
                state.isFastScrolling = false
            } else {
                val smoothed = state.scrollSpeedDpPerSec * 0.45f + instantDpPerSec * 0.55f
                state.scrollSpeedDpPerSec = smoothed
                state.isFastScrolling = smoothed > 850f
            }
            prevIndex = idx
            prevOffsetPx = offsetPx
            prevTimeMs = nowMs
        }
    }
    return state
}

@Composable
fun rememberGridScrollVelocity(gridState: LazyGridState): ListScrollVelocityState {
    val state = remember(gridState) { ListScrollVelocityState() }
    val density = LocalDensity.current
    LaunchedEffect(gridState, density) {
        var prevIndex = gridState.firstVisibleItemIndex
        var prevOffsetPx = gridState.firstVisibleItemScrollOffset
        var prevTimeMs = System.nanoTime() / 1_000_000L
        snapshotFlow {
            Triple(
                gridState.firstVisibleItemIndex,
                gridState.firstVisibleItemScrollOffset,
                gridState.isScrollInProgress,
            )
        }.collect { (idx, offsetPx, scrolling) ->
            val nowMs = System.nanoTime() / 1_000_000L
            val dtSec = ((nowMs - prevTimeMs).coerceAtLeast(16L)) / 1000f
            val estRowPx = with(density) { 148.dp.toPx() }
            val deltaPx = kotlin.math.abs(((idx - prevIndex) * estRowPx * 0.5f) + (offsetPx - prevOffsetPx))
            val instantDpPerSec = (deltaPx / density.density) / dtSec
            if (!scrolling) {
                state.scrollSpeedDpPerSec = 0f
                state.isFastScrolling = false
            } else {
                val smoothed = state.scrollSpeedDpPerSec * 0.45f + instantDpPerSec * 0.55f
                state.scrollSpeedDpPerSec = smoothed
                state.isFastScrolling = smoothed > 850f
            }
            prevIndex = idx
            prevOffsetPx = offsetPx
            prevTimeMs = nowMs
        }
    }
    return state
}

/**
 * Animates a song or playlist card emerging cleanly into position using the active curve preset.
 *
 * Key guarantees:
 * - Each [itemKey] in [revealedKeys] animates AT MOST ONCE so stopping a scroll NEVER replays
 *   the reveal animation on cards already visible on screen (including the first 6 songs).
 * - While scrolling fast, the reveal origin shifts smoothly downward toward the bottom tab bar
 *   and stagger delay tapers to 0ms.
 */
fun Modifier.fluentCardReveal(
    itemKey: Any,
    index: Int,
    columns: Int,
    origin: CardRevealOrigin,
    skipAnimation: Boolean = false,
    revealedKeys: MutableSet<Any>? = null,
    scrollSpeedDpPerSec: Float = 0f,
): Modifier = composed {
    val curvePreset = LocalMotionCurvePreset.current
    val motionProfile = curvePreset.profile()
    val density = LocalDensity.current

    val alreadyRevealed = remember(itemKey) {
        if (revealedKeys != null) !revealedKeys.add(itemKey) else skipAnimation
    }
    val startOffsetDp = remember(itemKey) {
        if (alreadyRevealed) 0f else computeVelocityRevealStartOffsetDp(scrollSpeedDpPerSec)
    }
    val initialProgress = if (alreadyRevealed) 1f else 0f
    val progress = remember(itemKey) { Animatable(initialProgress) }

    val shiftYPx = with(density) { startOffsetDp.dp.toPx() }
    val speedFactor = ((scrollSpeedDpPerSec - 280f) / 1400f).coerceIn(0f, 1f)
    val shiftXPx = with(density) {
        when {
            alreadyRevealed || columns <= 1 || origin == CardRevealOrigin.TOP_DOWN -> 0f
            origin == CardRevealOrigin.TOP_LEFT -> -(14f * (1f - speedFactor * 0.5f)).dp.toPx()
            else -> (14f * (1f - speedFactor * 0.5f)).dp.toPx()
        }
    }

    LaunchedEffect(itemKey) {
        if (!alreadyRevealed && progress.value < 1f) {
            val baseDelay = computeCardRevealDelayMs(index, columns, origin)
            val delayMs = if (scrollSpeedDpPerSec > 280f) {
                (baseDelay * (1f - speedFactor)).toInt()
            } else {
                baseDelay.coerceAtMost(220)
            }
            if (delayMs > 0) delay(delayMs.toLong())
            if (curvePreset == MotionCurvePreset.CURVE_DEMO_SPRING) {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = motionProfile.spatialSpring(visibilityThreshold = 0.002f),
                )
            } else {
                val durationMs = (motionProfile.cardRevealDurationMs * (1f - speedFactor * 0.25f))
                    .toInt()
                    .coerceAtLeast(180)
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = durationMs,
                        easing = motionProfile.enterSpatial,
                    ),
                )
            }
        }
    }

    this.graphicsLayer {
        // Keep raw overshoot so spring curves visibly bounce past resting position before settling
        val rawInv = 1f - progress.value
        val clampedAlphaInv = rawInv.coerceIn(0f, 1f)
        if (kotlin.math.abs(rawInv) <= 0.001f && clampedAlphaInv <= 0.001f) {
            alpha = 1f
            translationY = 0f
            translationX = 0f
            scaleX = 1f
            scaleY = 1f
        } else {
            alpha = (1f - 0.85f * clampedAlphaInv).coerceIn(0f, 1f)
            translationY = shiftYPx * rawInv
            translationX = shiftXPx * rawInv
            val scale = (1f - 0.045f * rawInv).coerceIn(0.92f, 1.04f)
            scaleX = scale
            scaleY = scale
        }
    }
}

/**
 * Micro-interaction spring press scale matching MeiloX / Fluent tactile feedback.
 */
fun Modifier.fluentPressSpringScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.94f,
    enabled: Boolean = true,
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val motionProfile = LocalMotionCurvePreset.current.profile()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = motionProfile.bounceSpring(visibilityThreshold = 0.002f),
        label = "fluentPressSpringScale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * MeiloX Apple Music Play ↔ Pause icon morph:
 * shrinks current glyph to `0.3f` in `60ms EaseOutQuad`, swaps glyph cleanly, then expands to `1.0f`
 * in `220ms EaseOutQuad`.
 */
@Composable
fun AnimatedPlayPauseIcon(
    isPlaying: Boolean,
    contentDescription: String,
    tint: Color,
    iconSize: Dp,
    modifier: Modifier = Modifier,
) {
    var displayedPlaying by remember { mutableStateOf(isPlaying) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying != displayedPlaying) {
            scale.animateTo(
                targetValue = MeiloXMotionConstants.PlayIconMidScale,
                animationSpec = tween(
                    durationMillis = MeiloXMotionConstants.PlayIconShrinkMs,
                    easing = MeiloXMotionConstants.EaseOutQuad,
                ),
            )
            displayedPlaying = isPlaying
            scale.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = MeiloXMotionConstants.PlayIconGrowMs,
                    easing = MeiloXMotionConstants.EaseOutQuad,
                ),
            )
        }
    }
    FluentIcon(
        imageVector = if (displayedPlaying) FluentIcons.Pause else FluentIcons.Play,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
            .size(iconSize)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                alpha = (scale.value / 1f).coerceIn(0.3f, 1f)
            },
    )
}
