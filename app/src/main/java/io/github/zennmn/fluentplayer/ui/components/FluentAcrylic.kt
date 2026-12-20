package io.github.zennmn.fluentplayer.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import kotlin.random.Random

/**
 * Ambient Haze state shared with nested surfaces when a screen provides a live
 * backdrop blur source via `Modifier.hazeSource(...)`.
 */
val LocalFluentHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Lightweight 64x64 tileable monochrome noise texture for WinUI 3 Acrylic fallback
 * when no HazeState source is available.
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
 * True real-time background-blurring WinUI 3 Acrylic surface powered by Haze 1.7.2:
 * - When [acrylicEnabled] and [hazeState] is provided, renders live GPU backdrop blur
 *   of the underlying `hazeSource` content (RenderEffect on API 31+, graceful fallback below).
 * - Adds subtle luminosity tint, noise grain, crisp top specular highlight, and hairline borders.
 */
@Composable
fun FluentAcrylicSurface(
    modifier: Modifier = Modifier,
    acrylicEnabled: Boolean = true,
    hazeState: HazeState? = LocalFluentHazeState.current,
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
    val fallbackBg = if (colors.isDark) colors.layerFill else colors.cardFill
    val effectiveTint = tintColor ?: if (acrylicEnabled) {
        if (hazeState != null) {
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

    val blurModifier = if (acrylicEnabled && hazeState != null) {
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
        if (!acrylicEnabled) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(effectiveTint),
            )
        } else if (hazeState == null) {
            // Fallback translucent luminosity tint + subtle grain when no hazeSource is attached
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

/**
 * Progressive blurred Acrylic edge masks overlaid at the top and bottom of the
 * lyrics viewport. Uses `HazeProgressive.verticalGradient` when [hazeState] is attached.
 */
@Composable
fun LyricsAcrylicEdgeMask(
    topColor: Color,
    bottomColor: Color,
    enabled: Boolean,
    hazeState: HazeState? = null,
    topHeight: Dp = 46.dp,
    bottomHeight: Dp = 56.dp,
    modifier: Modifier = Modifier,
) {
    if (!enabled) return
    val topStyle = remember(topColor) {
        HazeStyle(
            backgroundColor = Color.Transparent,
            tints = listOf(HazeTint(topColor.copy(alpha = 0.28f))),
            blurRadius = 20.dp,
            noiseFactor = 0.06f,
        )
    }
    val bottomStyle = remember(bottomColor) {
        HazeStyle(
            backgroundColor = Color.Transparent,
            tints = listOf(HazeTint(bottomColor.copy(alpha = 0.34f))),
            blurRadius = 22.dp,
            noiseFactor = 0.06f,
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (hazeState != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(topHeight)
                    .hazeEffect(state = hazeState, style = topStyle) {
                        progressive = HazeProgressive.verticalGradient(
                            startIntensity = 1f,
                            endIntensity = 0f,
                        )
                    },
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(bottomHeight)
                    .hazeEffect(state = hazeState, style = bottomStyle) {
                        progressive = HazeProgressive.verticalGradient(
                            startIntensity = 0f,
                            endIntensity = 1f,
                        )
                    },
            )
        } else {
            val noisePaint = remember { AcrylicNoiseProvider.nativePaint }
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(topHeight),
            ) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            topColor.copy(alpha = 0.72f),
                            topColor.copy(alpha = 0.28f),
                            Color.Transparent,
                        ),
                    ),
                )
                drawIntoCanvas { canvas ->
                    noisePaint.alpha = 40
                    canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height * 0.55f, noisePaint)
                }
            }
            Canvas(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(bottomHeight),
            ) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            bottomColor.copy(alpha = 0.30f),
                            bottomColor.copy(alpha = 0.76f),
                        ),
                    ),
                )
                drawIntoCanvas { canvas ->
                    noisePaint.alpha = 46
                    canvas.nativeCanvas.drawRect(
                        0f,
                        size.height * 0.45f,
                        size.width,
                        size.height,
                        noisePaint,
                    )
                }
            }
        }
    }
}
