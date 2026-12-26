// Ported and adapted from compose-miuix-ui/miuix (component/effect)
// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package io.github.zennmn.fluentplayer.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

const val MIUIX_OS3_BG_FRAG = """
    uniform vec2 uResolution;
    uniform float uAnimTime;
    uniform vec4 uBound;
    uniform float uTranslateY;
    uniform vec3 uPoints[4];
    uniform vec2 uPointsAnim[4];
    uniform vec4 uColors[4];
    uniform float uAlphaMulti;
    uniform float uNoiseScale;
    uniform float uPointRadiusMulti;
    uniform float uSaturateOffset;
    uniform float uLightOffset;

    vec3 rgb2hsv(vec3 c) {
        vec4 K = vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0);
        vec4 p = mix(vec4(c.bg, K.wz), vec4(c.gb, K.xy), step(c.b, c.g));
        vec4 q = mix(vec4(p.xyw, c.r), vec4(c.r, p.yzx), step(p.x, c.r));
        float d = q.x - min(q.w, q.y);
        float e = 1.0e-10;
        return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + e)), d / (q.x + e), q.x);
    }

    vec3 hsv2rgb(vec3 c) {
        vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
        vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
        return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
    }

    float hash(vec2 p) {
        vec3 p3 = fract(vec3(p.xyx) * 0.13);
        p3 += dot(p3, p3.yzx + 3.333);
        return fract((p3.x + p3.y) * p3.z);
    }

    float perlin(vec2 x) {
        vec2 i = floor(x);
        vec2 f = fract(x);
        float a = hash(i);
        float b = hash(i + vec2(1.0, 0.0));
        float c = hash(i + vec2(0.0, 1.0));
        float d = hash(i + vec2(1.0, 1.0));
        vec2 u = f * f * (3.0 - 2.0 * f);
        return mix(a, b, u.x) + (c - a) * u.y * (1.0 - u.x) + (d - b) * u.x * u.y;
    }

    float gradientNoise(in vec2 uv) {
        return fract(52.9829189 * fract(dot(uv, vec2(0.06711056, 0.00583715))));
    }

    vec4 main(vec2 fragCoord) {
        vec2 vUv = fragCoord / max(uResolution, vec2(1.0));
        vUv.y = 1.0 - vUv.y;
        vec2 uv = vUv;
        uv -= vec2(0.0, uTranslateY);
        uv.xy -= uBound.xy;
        uv.xy /= max(uBound.zw, vec2(0.0001));

        vec4 color = vec4(0.0);
        float noiseValue = perlin(vUv * uNoiseScale + vec2(-uAnimTime, -uAnimTime));

        for (int i = 0; i < 4; i++) {
            vec4 pointColor = uColors[i];
            pointColor.rgb *= pointColor.a;
            vec2 point = uPointsAnim[i];
            float rad = uPoints[i].z * uPointRadiusMulti;
            float d = distance(uv, point);
            float pct = smoothstep(rad, 0.0, d);
            color.rgb = mix(color.rgb, pointColor.rgb, pct);
            color.a = mix(color.a, pointColor.a, pct);
        }

        float oppositeNoise = smoothstep(0.0, 1.0, noiseValue);
        color.rgb /= max(color.a, 0.0001);
        vec3 hsv = rgb2hsv(color.rgb);
        hsv.y = mix(hsv.y, 0.0, oppositeNoise * uSaturateOffset);
        color.rgb = hsv2rgb(hsv);
        color.rgb += oppositeNoise * uLightOffset;

        color.rgb = clamp(color.rgb, 0.0, 1.0);
        color.a = clamp(color.a, 0.0, 1.0) * uAlphaMulti;

        color += (10.0 / 255.0) * gradientNoise(fragCoord.xy) - (5.0 / 255.0);
        color.rgb = clamp(color.rgb, 0.0, 1.0);
        color.a = clamp(color.a, 0.0, 1.0);
        return vec4(color.rgb * color.a, color.a);
    }
"""

data class MiuixFlowPreset(
    val points: FloatArray,
    val colors1: FloatArray,
    val colors2: FloatArray,
    val colors3: FloatArray,
    val colorInterpPeriod: Float,
    val lightOffset: Float,
    val saturateOffset: Float,
    val pointOffset: Float,
)

private val OS3_BASE_POINTS = floatArrayOf(
    0.8f, 0.2f, 1.0f,
    0.8f, 0.9f, 1.0f,
    0.2f, 0.9f, 1.0f,
    0.2f, 0.2f, 1.0f,
)

private fun rgbToHsvPure(argb: Int): FloatArray {
    val r = ((argb ushr 16) and 0xFF) / 255f
    val g = ((argb ushr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val delta = maxC - minC
    val h = when {
        delta < 1e-6f -> 0f
        maxC == r -> 60f * (((g - b) / delta).mod(6f))
        maxC == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }
    val s = if (maxC < 1e-6f) 0f else delta / maxC
    return floatArrayOf((h + 360f) % 360f, s, maxC)
}

private fun hsvToRgbaFloats(hDeg: Float, s: Float, v: Float, a: Float): FloatArray {
    val h = ((hDeg % 360f) + 360f) % 360f
    val sat = s.coerceIn(0f, 1f)
    val valC = v.coerceIn(0f, 1f)
    val c = valC * sat
    val x = c * (1f - kotlin.math.abs((h / 60f).mod(2f) - 1f))
    val m = valC - c
    val (rp, gp, bp) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return floatArrayOf(
        (rp + m).coerceIn(0f, 1f),
        (gp + m).coerceIn(0f, 1f),
        (bp + m).coerceIn(0f, 1f),
        a.coerceIn(0f, 1f),
    )
}

private fun buildStagePalette(
    baseHue: Float,
    baseSat: Float,
    isDark: Boolean,
    phaseOffset: Int,
): FloatArray {
    val hueOffsets = floatArrayOf(-26f, 0f, 24f, 54f)
    val lightSats = floatArrayOf(0.18f, 0.28f, 0.36f, 0.24f)
    val lightVals = floatArrayOf(0.99f, 0.96f, 0.94f, 0.97f)
    val darkSats = floatArrayOf(0.76f, 0.88f, 0.68f, 0.82f)
    val darkVals = floatArrayOf(0.56f, 0.72f, 0.44f, 0.64f)
    val darkAlphas = floatArrayOf(0.46f, 0.56f, 0.48f, 0.52f)
    val out = FloatArray(16)
    val satScale = (baseSat * 0.9f + 0.35f).coerceIn(0.45f, 1.15f)
    for (i in 0 until 4) {
        val idx = (i + phaseOffset) % 4
        val hue = (baseHue + hueOffsets[idx] + phaseOffset * 14f) % 360f
        val rgba = if (!isDark) {
            hsvToRgbaFloats(
                hDeg = hue,
                s = (lightSats[idx] * satScale).coerceIn(0.14f, 0.42f),
                v = lightVals[idx],
                a = 1.0f,
            )
        } else {
            hsvToRgbaFloats(
                hDeg = hue,
                s = (darkSats[idx] * satScale).coerceIn(0.52f, 0.95f),
                v = darkVals[idx],
                a = darkAlphas[idx],
            )
        }
        out[i * 4] = rgba[0]
        out[i * 4 + 1] = rgba[1]
        out[i * 4 + 2] = rgba[2]
        out[i * 4 + 3] = rgba[3]
    }
    return out
}

/**
 * Builds an OS3 Miuix flow preset matching either the classic Miuix palettes
 * or harmonic 4-point palettes derived dynamically from the active cover seed color.
 */
fun buildMiuixFlowPreset(
    isDark: Boolean,
    isWide: Boolean,
    followCoverColor: Boolean,
    seedColorArgb: Int?,
): MiuixFlowPreset {
    if (!followCoverColor || seedColorArgb == null) {
        return when {
            !isWide && !isDark -> MiuixFlowPreset(
                points = OS3_BASE_POINTS,
                colors1 = floatArrayOf(
                    1.0f, 0.9f, 0.94f, 1.0f,
                    1.0f, 0.84f, 0.89f, 1.0f,
                    0.97f, 0.73f, 0.82f, 1.0f,
                    0.64f, 0.65f, 0.98f, 1.0f,
                ),
                colors2 = floatArrayOf(
                    0.58f, 0.74f, 1.0f, 1.0f,
                    1.0f, 0.9f, 0.93f, 1.0f,
                    0.74f, 0.76f, 1.0f, 1.0f,
                    0.97f, 0.77f, 0.84f, 1.0f,
                ),
                colors3 = floatArrayOf(
                    0.98f, 0.86f, 0.9f, 1.0f,
                    0.6f, 0.73f, 0.98f, 1.0f,
                    0.92f, 0.93f, 1.0f, 1.0f,
                    0.56f, 0.69f, 1.0f, 1.0f,
                ),
                colorInterpPeriod = 5.0f,
                lightOffset = 0.1f,
                saturateOffset = 0.2f,
                pointOffset = 0.2f,
            )
            !isWide && isDark -> MiuixFlowPreset(
                points = OS3_BASE_POINTS,
                colors1 = floatArrayOf(
                    0.2f, 0.06f, 0.88f, 0.4f,
                    0.3f, 0.14f, 0.55f, 0.5f,
                    0.0f, 0.64f, 0.96f, 0.5f,
                    0.11f, 0.16f, 0.83f, 0.4f,
                ),
                colors2 = floatArrayOf(
                    0.07f, 0.15f, 0.79f, 0.5f,
                    0.62f, 0.21f, 0.67f, 0.5f,
                    0.06f, 0.25f, 0.84f, 0.5f,
                    0.0f, 0.2f, 0.78f, 0.5f,
                ),
                colors3 = floatArrayOf(
                    0.58f, 0.3f, 0.74f, 0.4f,
                    0.27f, 0.18f, 0.6f, 0.5f,
                    0.66f, 0.26f, 0.62f, 0.5f,
                    0.12f, 0.16f, 0.7f, 0.6f,
                ),
                colorInterpPeriod = 8.0f,
                lightOffset = 0.0f,
                saturateOffset = 0.17f,
                pointOffset = 0.4f,
            )
            isWide && !isDark -> MiuixFlowPreset(
                points = OS3_BASE_POINTS,
                colors1 = floatArrayOf(
                    0.99f, 0.77f, 0.86f, 1.0f,
                    0.74f, 0.76f, 1.0f, 1.0f,
                    0.72f, 0.74f, 1.0f, 1.0f,
                    0.98f, 0.76f, 0.8f, 1.0f,
                ),
                colors2 = floatArrayOf(
                    0.66f, 0.75f, 1.0f, 1.0f,
                    1.0f, 0.86f, 0.91f, 1.0f,
                    0.74f, 0.76f, 1.0f, 1.0f,
                    0.97f, 0.77f, 0.84f, 1.0f,
                ),
                colors3 = floatArrayOf(
                    0.97f, 0.79f, 0.85f, 1.0f,
                    0.65f, 0.68f, 0.98f, 1.0f,
                    0.66f, 0.77f, 1.0f, 1.0f,
                    0.72f, 0.73f, 0.98f, 1.0f,
                ),
                colorInterpPeriod = 7.0f,
                lightOffset = 0.1f,
                saturateOffset = 0.2f,
                pointOffset = 0.2f,
            )
            else -> MiuixFlowPreset(
                points = OS3_BASE_POINTS,
                colors1 = floatArrayOf(
                    0.66f, 0.26f, 0.62f, 0.4f,
                    0.06f, 0.25f, 0.84f, 0.5f,
                    0.0f, 0.64f, 0.96f, 0.5f,
                    0.14f, 0.18f, 0.55f, 0.5f,
                ),
                colors2 = floatArrayOf(
                    0.07f, 0.15f, 0.79f, 0.5f,
                    0.11f, 0.16f, 0.83f, 0.5f,
                    0.06f, 0.25f, 0.84f, 0.5f,
                    0.66f, 0.26f, 0.62f, 0.5f,
                ),
                colors3 = floatArrayOf(
                    0.58f, 0.3f, 0.74f, 0.5f,
                    0.11f, 0.16f, 0.83f, 0.5f,
                    0.66f, 0.26f, 0.62f, 0.5f,
                    0.27f, 0.18f, 0.6f, 0.6f,
                ),
                colorInterpPeriod = 7.0f,
                lightOffset = 0.0f,
                saturateOffset = 0.0f,
                pointOffset = 0.2f,
            )
        }
    }

    val hsv = rgbToHsvPure(seedColorArgb)
    return MiuixFlowPreset(
        points = OS3_BASE_POINTS,
        colors1 = buildStagePalette(hsv[0], hsv[1], isDark, phaseOffset = 0),
        colors2 = buildStagePalette(hsv[0], hsv[1], isDark, phaseOffset = 1),
        colors3 = buildStagePalette(hsv[0], hsv[1], isDark, phaseOffset = 2),
        colorInterpPeriod = if (isDark) 7.5f else 5.5f,
        lightOffset = if (isDark) 0.0f else 0.08f,
        saturateOffset = if (isDark) 0.16f else 0.18f,
        pointOffset = if (isWide) 0.22f else 0.30f,
    )
}

private fun colorsForCycle(preset: MiuixFlowPreset, index: Int): FloatArray = when (index.mod(4)) {
    1 -> preset.colors1
    3 -> preset.colors3
    else -> preset.colors2
}

private fun updatePointsBuffer(time: Float, preset: MiuixFlowPreset, out: FloatArray) {
    val offset = preset.pointOffset
    for (i in 0 until 4) {
        val srcX = preset.points[i * 3]
        val srcY = preset.points[i * 3 + 1]
        val animX = srcX + sin(time + srcY) * offset
        val animY = srcY + cos(time + animX) * offset
        out[i * 2] = animX
        out[i * 2 + 1] = animY
    }
}

private fun updateColorsBuffer(preset: MiuixFlowPreset, stage: Float, out: FloatArray) {
    val base = stage.toInt()
    val fraction = stage - base
    val start = colorsForCycle(preset, base)
    val end = colorsForCycle(preset, base + 1)
    for (i in 0 until 16) {
        out[i] = start[i] + (end[i] - start[i]) * fraction
    }
}

/**
 * Miuix OS3 fluid aurora background powered by AGSL [RuntimeShader] on API 33+
 * with a smooth 4-point radial gradient fallback on API 26–32.
 */
@Composable
fun MiuixFlowBackground(
    isDark: Boolean,
    surfaceColor: Color,
    isWide: Boolean = false,
    followCoverColor: Boolean = true,
    seedColor: Color? = null,
    dynamicFlow: Boolean = true,
    fullSize: Boolean = true,
    alpha: Float = 1f,
    speedMultiplier: Float = 1.0f,
    saturationScale: Float = 1.0f,
    modifier: Modifier = Modifier,
) {
    val animatedSurface by animateColorAsState(
        targetValue = surfaceColor,
        animationSpec = tween(560, easing = FastOutSlowInEasing),
        label = "miuixFlowSurface",
    )
    val fallbackSeed = if (isDark) Color(0xFF1F4BFF) else Color(0xFFA7B8FF)
    val animatedSeed by animateColorAsState(
        targetValue = seedColor ?: fallbackSeed,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "miuixFlowSeed",
    )
    val safeSpeed = speedMultiplier.coerceIn(0.25f, 2.5f)
    val safeSatScale = saturationScale.coerceIn(0.5f, 1.6f)
    val preset = remember(isDark, isWide, followCoverColor, animatedSeed.toArgb(), (safeSatScale * 20).toInt()) {
        val base = buildMiuixFlowPreset(
            isDark = isDark,
            isWide = isWide,
            followCoverColor = followCoverColor,
            seedColorArgb = if (followCoverColor && seedColor != null) animatedSeed.toArgb() else null,
        )
        base.copy(
            saturateOffset = ((1f - safeSatScale) * 0.45f + base.saturateOffset).coerceIn(-0.45f, 0.65f),
        )
    }

    val colorStage = remember { Animatable(0f) }
    LaunchedEffect(dynamicFlow, preset.colorInterpPeriod, safeSpeed) {
        if (!dynamicFlow) return@LaunchedEffect
        var targetStage = floor(colorStage.value) + 1f
        while (isActive) {
            delay(((preset.colorInterpPeriod * 500f) / safeSpeed).toLong().coerceAtLeast(800L))
            colorStage.animateTo(
                targetValue = targetStage,
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 35f * safeSpeed),
            )
            targetStage += 1f
        }
    }

    var animTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(dynamicFlow, safeSpeed) {
        if (!dynamicFlow) return@LaunchedEffect
        val startOffset = animTime
        val minDeltaNanos = 1_000_000_000L / 60L
        val origin = withFrameNanos { it }
        var lastEmit = origin
        while (isActive) {
            val now = withFrameNanos { it }
            if (now - lastEmit < minDeltaNanos) continue
            lastEmit = now
            animTime = startOffset + ((now - origin) / 1_000_000_000f) * safeSpeed
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            MiuixAgslFlowCanvas(
                surfaceColor = animatedSurface,
                preset = preset,
                fullSize = fullSize,
                alpha = alpha.coerceIn(0f, 1f),
                animTime = animTime,
                colorStage = colorStage.value,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            MiuixFallbackFlowCanvas(
                surfaceColor = animatedSurface,
                preset = preset,
                alpha = alpha.coerceIn(0f, 1f),
                animTime = animTime,
                colorStage = colorStage.value,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun MiuixAgslFlowCanvas(
    surfaceColor: Color,
    preset: MiuixFlowPreset,
    fullSize: Boolean,
    alpha: Float,
    animTime: Float,
    colorStage: Float,
    modifier: Modifier = Modifier,
) {
    val shader = remember {
        runCatching {
            RuntimeShader(MIUIX_OS3_BG_FRAG).apply {
                setFloatUniform("uTranslateY", 0f)
                setFloatUniform("uNoiseScale", 1.5f)
                setFloatUniform("uPointRadiusMulti", 1f)
                setFloatUniform("uAlphaMulti", 1f)
            }
        }.getOrNull()
    }
    if (shader == null) {
        MiuixFallbackFlowCanvas(surfaceColor, preset, alpha, animTime, colorStage, modifier)
        return
    }
    val brush = remember(shader) { ShaderBrush(shader) }
    val boundBuf = remember { FloatArray(4) }
    val pointsAnimBuf = remember { FloatArray(8) }
    val colorsBuf = remember { FloatArray(16) }

    Canvas(modifier = modifier) {
        drawRect(surfaceColor)
        if (alpha <= 0.001f || size.width <= 1f || size.height <= 1f) return@Canvas
        val drawHeight = if (fullSize) size.height * 0.88f else size.height * 0.56f
        val heightRatio = drawHeight / size.height
        if (size.width <= size.height) {
            boundBuf[0] = 0f
            boundBuf[1] = 1f - heightRatio
            boundBuf[2] = 1f
            boundBuf[3] = heightRatio
        } else {
            val aspectRatio = size.width / size.height
            val centerY = 1f - heightRatio / 2f
            boundBuf[0] = 0f
            boundBuf[1] = centerY - aspectRatio / 2f
            boundBuf[2] = 1f
            boundBuf[3] = aspectRatio
        }
        updatePointsBuffer(animTime, preset, pointsAnimBuf)
        updateColorsBuffer(preset, colorStage, colorsBuf)

        shader.setFloatUniform("uResolution", size.width, size.height)
        shader.setFloatUniform("uBound", boundBuf)
        shader.setFloatUniform("uPoints", preset.points)
        shader.setFloatUniform("uPointsAnim", pointsAnimBuf)
        shader.setFloatUniform("uColors", colorsBuf)
        shader.setFloatUniform("uLightOffset", preset.lightOffset)
        shader.setFloatUniform("uSaturateOffset", preset.saturateOffset)
        shader.setFloatUniform("uAnimTime", animTime)
        drawRect(brush = brush, alpha = alpha)
    }
}

@Composable
private fun MiuixFallbackFlowCanvas(
    surfaceColor: Color,
    preset: MiuixFlowPreset,
    alpha: Float,
    animTime: Float,
    colorStage: Float,
    modifier: Modifier = Modifier,
) {
    val pointsAnimBuf = remember { FloatArray(8) }
    val colorsBuf = remember { FloatArray(16) }
    Canvas(modifier = modifier) {
        drawRect(surfaceColor)
        if (alpha <= 0.001f) return@Canvas
        updatePointsBuffer(animTime, preset, pointsAnimBuf)
        updateColorsBuffer(preset, colorStage, colorsBuf)
        val radius = size.maxDimension * 0.72f
        for (i in 0 until 4) {
            val cx = pointsAnimBuf[i * 2].coerceIn(-0.3f, 1.3f) * size.width
            val cy = (1f - pointsAnimBuf[i * 2 + 1].coerceIn(-0.3f, 1.3f)) * size.height
            val c = Color(
                red = colorsBuf[i * 4].coerceIn(0f, 1f),
                green = colorsBuf[i * 4 + 1].coerceIn(0f, 1f),
                blue = colorsBuf[i * 4 + 2].coerceIn(0f, 1f),
                alpha = (colorsBuf[i * 4 + 3] * alpha).coerceIn(0f, 1f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c, c.copy(alpha = c.alpha * 0.35f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = radius,
                ),
                radius = radius,
                center = Offset(cx, cy),
            )
        }
    }
}
