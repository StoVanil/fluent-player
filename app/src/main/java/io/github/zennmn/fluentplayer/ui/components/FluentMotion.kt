package io.github.zennmn.fluentplayer.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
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

    val SpringBrisk: Easing = spring(dampingRatio = 0.82f, durationSeconds = 1.1f)
    val SpringCritical: Easing = spring(dampingRatio = 1.0f, durationSeconds = 0.7f)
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
        description = "CurveDemo 1.3.55 阻尼谐振子（ζ=0.82 · T=1.1s 轻快回弹）",
    ),
    CURVE_DEMO_POWER(
        id = "curvedemo_power",
        label = "柔和疾速",
        description = "CurveDemo 1.3.55 关键帧缓动（PowerEase 5.5 + BackEase 0.15）",
    ),
}

data class MotionCurveProfile(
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
)

fun MotionCurvePreset.profile(): MotionCurveProfile = when (this) {
    MotionCurvePreset.FLUENT_2 -> MotionCurveProfile(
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
        enterSpatial = CurveDemoEasing.SpringBrisk,
        enterOpacity = CurveDemoEasing.SpringCritical,
        standard = CurveDemoEasing.SpringCritical,
        exit = CurveDemoEasing.Power52,
        backBounce = CurveDemoEasing.SpringBrisk,
        enterDurationMs = 360,
        exitDurationMs = 200,
        standardDurationMs = 280,
        drawerEnterDurationMs = 420,
        drawerExitDurationMs = 260,
        cardRevealDurationMs = 380,
    )
    MotionCurvePreset.CURVE_DEMO_POWER -> MotionCurveProfile(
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
 * Directional tab/view transition (subtle ±8% slide + fade) driven by active curve preset.
 */
fun fluentTabSlideTransition(
    forward: Boolean,
    preset: MotionCurvePreset = MotionCurvePreset.FLUENT_2,
): ContentTransform {
    val p = preset.profile()
    val enterOffset: (Int) -> Int = { width ->
        val delta = (width * 0.08f).toInt().coerceAtLeast(1)
        if (forward) delta else -delta
    }
    val exitOffset: (Int) -> Int = { width ->
        val delta = (width * 0.06f).toInt().coerceAtLeast(1)
        if (forward) -delta else delta
    }
    return (
        slideInHorizontally(
            animationSpec = tween(durationMillis = p.enterDurationMs, easing = p.enterSpatial),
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
 * WinUI 3 drill-in / drill-out transition for playlist detail navigation.
 */
fun fluentDrillTransition(
    drillingIn: Boolean,
    preset: MotionCurvePreset = MotionCurvePreset.FLUENT_2,
): ContentTransform {
    val p = preset.profile()
    val fadeInDur = (p.enterDurationMs - 20).coerceAtLeast(140)
    val fadeOutDur = (p.exitDurationMs - 10).coerceAtLeast(100)
    return if (drillingIn) {
        (
            scaleIn(
                initialScale = 0.95f,
                animationSpec = tween(durationMillis = p.enterDurationMs, easing = p.enterSpatial),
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
                initialScale = 1.03f,
                animationSpec = tween(durationMillis = p.enterDurationMs, easing = p.enterSpatial),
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
 * Animates a song or playlist card emerging cleanly into position using the active curve preset.
 * Automatically disables animation overhead past row 5 or while scrolling.
 */
fun Modifier.fluentCardReveal(
    itemKey: Any,
    index: Int,
    columns: Int,
    origin: CardRevealOrigin,
    skipAnimation: Boolean = false,
): Modifier = composed {
    val intensity = computeCardRevealIntensity(index, columns, skipAnimation)
    if (intensity <= 0.01f) {
        return@composed this
    }
    val curvePreset = LocalMotionCurvePreset.current
    val motionProfile = curvePreset.profile()
    val progress = remember(itemKey, columns, origin) { Animatable(0f) }
    val density = LocalDensity.current
    val shiftYPx = with(density) { (18f * intensity).dp.toPx() }
    val shiftXPx = with(density) {
        when {
            columns <= 1 || origin == CardRevealOrigin.TOP_DOWN -> 0f
            origin == CardRevealOrigin.TOP_LEFT -> -(16f * intensity).dp.toPx()
            else -> (16f * intensity).dp.toPx()
        }
    }
    LaunchedEffect(itemKey, columns, origin, curvePreset) {
        progress.snapTo(0f)
        val delayMs = (computeCardRevealDelayMs(index, columns, origin) * intensity).toInt()
        if (delayMs > 0) delay(delayMs.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = (motionProfile.cardRevealDurationMs * (0.65f + 0.35f * intensity)).toInt(),
                easing = motionProfile.enterSpatial,
            ),
        )
    }
    this.graphicsLayer {
        val p = progress.value
        val inv = 1f - p
        alpha = (1f - intensity * inv).coerceIn(0f, 1f)
        translationY = shiftYPx * inv
        translationX = shiftXPx * inv
        val scale = 1f - (0.05f * intensity) * inv
        scaleX = scale
        scaleY = scale
    }
}
