package io.github.zennmn.lyrickt

import kotlin.math.roundToInt

/**
 * Lyric color blending modes inspired by MeiloX / Apple Music dynamic optical lyric mixing.
 */
enum class LyricBlendMode(
    val id: String,
    val label: String,
    val desc: String,
) {
    OFF("off", "关闭（纯白）", "标准纯白高亮与半透明灰白未唱歌词"),
    MEILOX_PLUS("plus", "叠加混色", "参考 MeiloX / Apple Music：光学叠加混色 + 封面氛围浸染，随背景色彩通透发光"),
    SCREEN_SOFT("screen", "滤色柔光", "滤色柔光混合 + 柔和封面强调色，兼顾通透感与暗部可读性"),
    COVER_TINT("tint", "封面强调色", "已唱高亮融合封面动态强调色，未唱行保持柔和同色系");

    companion object {
        fun fromId(id: String?): LyricBlendMode =
            entries.firstOrNull { it.id == id } ?: MEILOX_PLUS
    }
}

/**
 * Precomputed RGB & alpha-scaling palette consumed by [LyricInkView], [LyricInterludeView],
 * and [NativeLyricsView]'s optical layer paint.
 */
data class LyricBlendColors(
    val mode: LyricBlendMode,
    val activeRgb: Int,
    val inactiveRgb: Int,
    val annotationRgb: Int,
    val glowRgb: Int,
    val activeAlphaScale: Float = 1f,
    val inactiveAlphaScale: Float = 1f,
    val useOpticalLayerBlend: Boolean = false,
)

private fun lerpChannel(from: Int, to: Int, fraction: Float): Int {
    val f = fraction.coerceIn(0f, 1f)
    return (from + (to - from) * f).roundToInt().coerceIn(0, 255)
}

private fun blendRgbTowardWhite(argb: Int, whiteWeight: Float): Int {
    val r = (argb ushr 16) and 0xFF
    val g = (argb ushr 8) and 0xFF
    val b = argb and 0xFF
    val nr = lerpChannel(r, 255, whiteWeight)
    val ng = lerpChannel(g, 255, whiteWeight)
    val nb = lerpChannel(b, 255, whiteWeight)
    return (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
}

/** Returns [rgb] with the specified 0..255 alpha byte applied (pure JVM safe). */
fun argbWithAlpha(rgb: Int, alpha: Int): Int =
    ((alpha.coerceIn(0, 255)) shl 24) or (rgb and 0x00FFFFFF)

/**
 * Pure JVM-testable lyric color blend computation adapting tint brightness and opacity
 * to the artwork seed color and perceived backdrop luminance.
 */
fun computeLyricBlendColors(
    mode: LyricBlendMode,
    seedColorArgb: Int,
    backdropLuminance: Float,
): LyricBlendColors {
    val lum = backdropLuminance.coerceIn(0f, 1f)
    val white = 0xFFFFFFFF.toInt()
    return when (mode) {
        LyricBlendMode.OFF -> LyricBlendColors(
            mode = mode,
            activeRgb = white,
            inactiveRgb = white,
            annotationRgb = white,
            glowRgb = white,
            activeAlphaScale = 1f,
            inactiveAlphaScale = 1f,
            useOpticalLayerBlend = false,
        )
        LyricBlendMode.MEILOX_PLUS -> {
            val activeAlpha = (1f - (lum - 0.35f).coerceAtLeast(0f) * 0.14f).coerceIn(0.92f, 1f)
            val inactiveAlpha = (0.96f - lum * 0.16f).coerceIn(0.82f, 0.96f)
            LyricBlendColors(
                mode = mode,
                activeRgb = blendRgbTowardWhite(seedColorArgb, 0.78f),
                inactiveRgb = blendRgbTowardWhite(seedColorArgb, 0.55f),
                annotationRgb = blendRgbTowardWhite(seedColorArgb, 0.62f),
                glowRgb = blendRgbTowardWhite(seedColorArgb, 0.42f),
                activeAlphaScale = activeAlpha,
                inactiveAlphaScale = inactiveAlpha,
                useOpticalLayerBlend = true,
            )
        }
        LyricBlendMode.SCREEN_SOFT -> {
            LyricBlendColors(
                mode = mode,
                activeRgb = blendRgbTowardWhite(seedColorArgb, 0.72f),
                inactiveRgb = blendRgbTowardWhite(seedColorArgb, 0.50f),
                annotationRgb = blendRgbTowardWhite(seedColorArgb, 0.58f),
                glowRgb = blendRgbTowardWhite(seedColorArgb, 0.32f),
                activeAlphaScale = (0.98f - lum * 0.06f).coerceIn(0.92f, 0.98f),
                inactiveAlphaScale = (0.94f - lum * 0.12f).coerceIn(0.82f, 0.94f),
                useOpticalLayerBlend = true,
            )
        }
        LyricBlendMode.COVER_TINT -> {
            LyricBlendColors(
                mode = mode,
                activeRgb = blendRgbTowardWhite(seedColorArgb, 0.46f),
                inactiveRgb = blendRgbTowardWhite(seedColorArgb, 0.70f),
                annotationRgb = blendRgbTowardWhite(seedColorArgb, 0.62f),
                glowRgb = blendRgbTowardWhite(seedColorArgb, 0.28f),
                activeAlphaScale = 1f,
                inactiveAlphaScale = 0.96f,
                useOpticalLayerBlend = false,
            )
        }
    }
}
