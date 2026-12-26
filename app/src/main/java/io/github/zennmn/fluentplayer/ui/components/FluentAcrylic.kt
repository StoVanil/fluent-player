package io.github.zennmn.fluentplayer.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Shader
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import eightbitlab.com.blurview.BlurTarget
import eightbitlab.com.blurview.BlurView
import io.github.zennmn.fluentplayer.core.CrashLogStore
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import java.lang.ref.WeakReference
import kotlin.random.Random

enum class BlurPipeline(
    val id: String,
    val label: String,
    val desc: String,
) {
    RENDER_EFFECT("render_effect", "RenderEffect", "官方硬件模糊管线（Haze / API 31+）"),
    BLUR_VIEW("blur_view", "BlurView", "Dimezis BlurView 4 硬件 RenderNode 模糊"),
    OFF("off", "关闭", "关闭背景模糊以降低功耗");

    companion object {
        fun fromId(id: String?): BlurPipeline =
            entries.firstOrNull { it.id == id } ?: RENDER_EFFECT
    }
}

val LocalBlurPipeline = compositionLocalOf { BlurPipeline.RENDER_EFFECT }

/** Ambient Haze state shared with nested surfaces when RenderEffect/Haze pipeline is active. */
val LocalFluentHazeState = compositionLocalOf<HazeState?> { null }

/** Ambient BlurView 4 [BlurTarget] shared with sibling surfaces when BlurView pipeline is active. */
val LocalFluentBlurTarget = compositionLocalOf<BlurTarget?> { null }

/**
 * Only attaches `Modifier.hazeSource` when the official Haze/RenderEffect pipeline is selected,
 * preventing redundant GraphicsLayer recording while using BlurView or Off.
 */
@Composable
fun Modifier.conditionalHazeSource(hazeState: HazeState): Modifier {
    return if (LocalBlurPipeline.current == BlurPipeline.RENDER_EFFECT) {
        this.hazeSource(hazeState)
    } else {
        this
    }
}

/**
 * Fault-tolerant [BlurTarget] wrapper that records errors to [CrashLogStore] and avoids
 * crashing if an OEM GPU driver throws during RenderNode recording.
 */
class SafeBlurTarget(context: Context) : BlurTarget(context) {
    override fun dispatchDraw(canvas: Canvas) {
        if (width <= 0 || height <= 0) return
        try {
            super.dispatchDraw(canvas)
        } catch (t: Throwable) {
            CrashLogStore.recordError("BlurTarget", "dispatchDraw failed, skipping blur snapshot", t)
            runCatching {
                for (i in 0 until childCount) {
                    val child = getChildAt(i)
                    if (child.visibility == View.VISIBLE) {
                        drawChild(canvas, child, drawingTime)
                    }
                }
            }
        }
    }
}

/**
 * Fault-tolerant [BlurView] wrapper that catches rendering exceptions, logs them to
 * [CrashLogStore], and falls back to drawing a solid translucent tint color.
 */
class SafeBlurView(context: Context) : BlurView(context) {
    var fallbackOverlayColor: Int = android.graphics.Color.TRANSPARENT
    var boundTargetRef: WeakReference<BlurTarget>? = null

    override fun draw(canvas: Canvas) {
        if (width <= 0 || height <= 0) return
        try {
            super.draw(canvas)
        } catch (t: Throwable) {
            CrashLogStore.recordError("BlurView", "draw failed, falling back to solid tint", t)
            runCatching { canvas.drawColor(fallbackOverlayColor) }
        }
    }
}

private fun isViewDescendantOf(child: View, potentialAncestor: ViewGroup): Boolean {
    var cur = child.parent
    while (cur != null) {
        if (cur === potentialAncestor) return true
        cur = cur.parent
    }
    return false
}

/**
 * Unified blur backdrop source container supporting:
 * - [BlurPipeline.RENDER_EFFECT]: `Modifier.hazeSource(hazeState)`
 * - [BlurPipeline.BLUR_VIEW]: Dimezis BlurView 4 hardware [SafeBlurTarget] wrapping a child [ComposeView]
 * - [BlurPipeline.OFF]: zero-overhead plain [Box]
 */
@Composable
fun FluentBlurSourceBox(
    hazeState: HazeState,
    onBlurTargetChanged: (BlurTarget?) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val blurPipeline = LocalBlurPipeline.current
    val parentContext = rememberCompositionContext()
    val latestContent = rememberUpdatedState(content)
    val latestCallback = rememberUpdatedState(onBlurTargetChanged)

    DisposableEffect(blurPipeline) {
        if (blurPipeline != BlurPipeline.BLUR_VIEW) {
            latestCallback.value(null)
        }
        onDispose {
            if (blurPipeline == BlurPipeline.BLUR_VIEW) {
                latestCallback.value(null)
            }
        }
    }

    when (blurPipeline) {
        BlurPipeline.RENDER_EFFECT -> {
            Box(modifier = modifier.hazeSource(hazeState), content = content)
        }
        BlurPipeline.OFF -> {
            Box(modifier = modifier, content = content)
        }
        BlurPipeline.BLUR_VIEW -> {
            AndroidView(
                modifier = modifier,
                factory = { ctx ->
                    SafeBlurTarget(ctx).apply {
                        val composeView = ComposeView(ctx).apply {
                            setViewCompositionStrategy(
                                ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool,
                            )
                            setParentCompositionContext(parentContext)
                            setContent {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    latestContent.value.invoke(this)
                                }
                            }
                        }
                        addView(
                            composeView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            ),
                        )
                        latestCallback.value(this)
                    }
                },
                onRelease = {
                    latestCallback.value(null)
                },
            )
        }
    }
}

/**
 * Lightweight 64x64 tileable monochrome noise texture for WinUI 3 Acrylic fallback.
 */
private object AcrylicNoiseProvider {
    val shader: BitmapShader by lazy {
        val size = 64
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val rng = Random(0xF10E77)
        val pixels = IntArray(size * size)
        for (i in pixels.indices) {
            val lum = if (rng.nextBoolean()) 255 else 0
            val alpha = rng.nextInt(4, 15)
            pixels[i] = (alpha shl 24) or (lum shl 16) or (lum shl 8) or lum
        }
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
        BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    val nativePaint: android.graphics.Paint by lazy {
        android.graphics.Paint().apply {
            isAntiAlias = false
            shader = this@AcrylicNoiseProvider.shader
        }
    }
}

/**
 * Multi-pipeline WinUI 3 Acrylic surface supporting:
 * - Official Haze/RenderEffect (`BlurPipeline.RENDER_EFFECT`)
 * - Dimezis BlurView 4 hardware `BlurTarget` (`BlurPipeline.BLUR_VIEW`) with crash-safe fallback
 * - Flat translucent surface (`BlurPipeline.OFF`)
 */
@Composable
fun FluentAcrylicSurface(
    modifier: Modifier = Modifier,
    acrylicEnabled: Boolean = true,
    hazeState: HazeState? = LocalFluentHazeState.current,
    blurTarget: BlurTarget? = LocalFluentBlurTarget.current,
    shape: Shape = RectangleShape,
    tintColor: Color? = null,
    borderColor: Color? = null,
    borderWidth: Dp = 1.dp,
    ambientColor: Color? = null,
    blurRadius: Dp = 28.dp,
    noiseFactor: Float = 0.04f,
    progressive: HazeProgressive? = null,
    showTopHighlight: Boolean = true,
    showBottomDivider: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = FluentTheme.colors
    val blurPipeline = LocalBlurPipeline.current
    val inPreview = LocalInspectionMode.current
    val effectivePipeline = if (!acrylicEnabled || inPreview) BlurPipeline.OFF else blurPipeline
    val fallbackBg = if (colors.isDark) colors.layerFill else colors.cardFill
    val effectiveTint = tintColor ?: if (effectivePipeline != BlurPipeline.OFF) {
        if (hazeState != null || (effectivePipeline == BlurPipeline.BLUR_VIEW && blurTarget != null)) {
            if (colors.isDark) Color(0xFF2C2C2C).copy(alpha = 0.72f)
            else Color(0xFFFCFCFC).copy(alpha = 0.78f)
        } else {
            colors.acrylicSurface
        }
    } else {
        fallbackBg
    }
    val effectiveAmbient = ambientColor ?: colors.accent
    val highlightColor = colors.elevationTopHighlight
    val effectiveBorder = borderColor ?: colors.cardStroke

    val hazeStyle = remember(fallbackBg, effectiveTint, blurRadius, noiseFactor) {
        HazeStyle(
            backgroundColor = fallbackBg,
            tints = listOf(HazeTint(effectiveTint)),
            blurRadius = blurRadius,
            noiseFactor = noiseFactor,
        )
    }

    val blurModifier = if (effectivePipeline == BlurPipeline.RENDER_EFFECT && hazeState != null) {
        Modifier.hazeEffect(state = hazeState, style = hazeStyle) {
            this.progressive = progressive
        }
    } else {
        Modifier
    }

    val baseModifier = modifier
        .clip(shape)
        .then(blurModifier)
        .let { m ->
            if (borderWidth > 0.dp && borderColor != null) m.border(borderWidth, effectiveBorder, shape)
            else m
        }

    Box(modifier = baseModifier) {
        if (effectivePipeline == BlurPipeline.OFF) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(effectiveTint),
            )
        } else if (effectivePipeline == BlurPipeline.BLUR_VIEW && blurTarget != null) {
            val radiusPx = blurRadius.value.coerceIn(1f, 25f)
            val overlayArgb = effectiveTint.toArgb()
            AndroidView(
                modifier = Modifier.matchParentSize(),
                factory = { ctx ->
                    SafeBlurView(ctx).apply {
                        fallbackOverlayColor = overlayArgb
                        setOverlayColor(overlayArgb)
                    }
                },
                update = { view ->
                    view.fallbackOverlayColor = overlayArgb
                    if (blurTarget.isAttachedToWindow &&
                        !isViewDescendantOf(view, blurTarget)
                    ) {
                        val currentBound = view.boundTargetRef?.get()
                        if (currentBound !== blurTarget) {
                            runCatching {
                                view.setupWith(blurTarget)
                                    .setBlurRadius(radiusPx)
                                    .setBlurAutoUpdate(true)
                                view.setOverlayColor(overlayArgb)
                                view.boundTargetRef = WeakReference(blurTarget)
                            }.onFailure { err ->
                                CrashLogStore.recordError("BlurView", "setupWith failed", err)
                                view.setBackgroundColor(overlayArgb)
                            }
                        } else {
                            runCatching {
                                view.setOverlayColor(overlayArgb)
                                view.setBlurRadius(radiusPx)
                            }.onFailure { err ->
                                CrashLogStore.recordError("BlurView", "update failed", err)
                            }
                        }
                    } else {
                        view.setBackgroundColor(overlayArgb)
                    }
                },
                onRelease = { view ->
                    runCatching {
                        view.setBlurEnabled(false)
                        view.setBlurAutoUpdate(false)
                        view.boundTargetRef = null
                    }
                },
            )
        } else if (effectivePipeline == BlurPipeline.BLUR_VIEW || hazeState == null) {
            // Frosted translucent Acrylic + subtle grain fallback when no BlurTarget/HazeState is bound
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        drawRect(color = effectiveTint)
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    effectiveAmbient.copy(alpha = if (colors.isDark) 0.14f else 0.08f),
                                    Color.Transparent,
                                    effectiveAmbient.copy(alpha = if (colors.isDark) 0.10f else 0.06f),
                                ),
                            ),
                        )
                        drawIntoCanvas { canvas ->
                            val paint = AcrylicNoiseProvider.nativePaint
                            paint.alpha = 160
                            canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
                        }
                    },
            )
        }

        if (showTopHighlight || showBottomDivider) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        if (showTopHighlight) {
                            drawLine(
                                color = highlightColor,
                                start = Offset(0f, 0.5f),
                                end = Offset(size.width, 0.5f),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }
                        if (showBottomDivider) {
                            drawLine(
                                color = colors.divider,
                                start = Offset(0f, size.height - 0.5f),
                                end = Offset(size.width, size.height - 0.5f),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }
                    },
            )
        }

        content()
    }
}
