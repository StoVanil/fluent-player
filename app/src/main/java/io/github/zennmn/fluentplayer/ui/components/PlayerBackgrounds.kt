package io.github.zennmn.fluentplayer.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Three selectable Now Playing backdrop engines, each with its own expandable tuning panel.
 */
enum class PlayerBackgroundMode(val id: String, val label: String, val description: String) {
    HYPER_FLUID(
        id = "hyper_fluid",
        label = "澎湃流体",
        description = "Miuix OS3 四点极光流体（AGSL 着色器），支持跟随封面取色与速度调节",
    ),
    COVER_BLUR(
        id = "cover_blur",
        label = "封面模糊",
        description = "高分辨率专辑封面高斯模糊背景，可调模糊半径、饱和度、压暗与呼吸缩放",
    ),
    APPLE_MESH(
        id = "apple_mesh",
        label = "Apple 动态",
        description = "参考 MeiloX 的多轨道网格变形动态封面背景，可调细分/渲染倍率/律动响应",
    ),
}

fun parsePlayerBackgroundMode(id: String?): PlayerBackgroundMode =
    PlayerBackgroundMode.entries.firstOrNull { it.id == id } ?: PlayerBackgroundMode.HYPER_FLUID

@Immutable
data class PlayerBackgroundConfig(
    val mode: PlayerBackgroundMode = PlayerBackgroundMode.HYPER_FLUID,
    // HyperOS Fluid (Miuix OS3)
    val fluidDynamic: Boolean = true,
    val fluidFollowCover: Boolean = true,
    val fluidSpeed: Float = 1.0f,
    val fluidSaturation: Float = 1.0f,
    val fluidDarken: Float = 0.24f,
    // Cover Blur
    val blurRadiusDp: Float = 56f,
    val blurDarken: Float = 0.42f,
    val blurSaturation: Float = 1.15f,
    val blurBreathing: Boolean = true,
    // Apple Dynamic Mesh (MeiloX inspired)
    val appleFlowSpeed: Float = 1.0f,
    val appleMeshSubdivision: Int = 6,
    val appleRenderScale: Float = 0.55f,
    val appleLowFreqBeat: Float = 0.35f,
    val appleSaturation: Float = 1.18f,
    val appleDarken: Float = 0.22f,
)

/**
 * Inspired by MeiloX `MeshGradientRenderer`: samples the active artwork across three
 * counter-orbiting warped layers with mesh subdivision undulation and gentle beat zoom.
 */
private const val APPLE_MESH_ARTWORK_FRAG = """
    uniform shader uArtwork;
    uniform vec2 uResolution;
    uniform vec2 uTexSize;
    uniform float uTime;
    uniform float uSubdivision;
    uniform float uBeatZoom;
    uniform float uSaturation;
    uniform float uDarken;

    vec2 rotate2d(vec2 v, float a) {
        float c = cos(a);
        float s = sin(a);
        return vec2(v.x * c - v.y * s, v.x * s + v.y * c);
    }

    vec3 sampleArt(vec2 uv) {
        vec2 clamped = clamp(uv, vec2(0.0), vec2(1.0));
        vec2 px = clamped * max(uTexSize, vec2(1.0));
        return uArtwork.eval(px).rgb;
    }

    vec3 applySaturation(vec3 c, float sat) {
        float luma = dot(c, vec3(0.2126, 0.7152, 0.0722));
        return mix(vec3(luma), c, sat);
    }

    vec4 main(vec2 fragCoord) {
        vec2 uv = fragCoord / max(uResolution, vec2(1.0));
        float aspect = uResolution.x / max(uResolution.y, 1.0);
        vec2 p = (uv - 0.5) * vec2(aspect, 1.0);

        float warpAmp = 0.045 + uSubdivision * 0.012;
        float warpFreq = 1.6 + uSubdivision * 0.32;
        vec2 warp = vec2(
            sin(p.y * warpFreq + uTime * 0.85) * warpAmp,
            cos(p.x * warpFreq - uTime * 0.72) * warpAmp
        );

        vec2 pZoom = (p + warp) / max(uBeatZoom, 0.5);

        vec2 uvPrimary = rotate2d(pZoom * 0.78, uTime * 0.14) + 0.5;
        vec2 uvUpper = rotate2d((pZoom + vec2(0.22 * sin(uTime * 0.21), -0.24)) * 0.68, -uTime * 0.19 + 0.64) + 0.5;
        vec2 uvLower = rotate2d((pZoom + vec2(-0.18, 0.26 * cos(uTime * 0.18))) * 0.62, uTime * 0.12 - 0.41) + 0.5;

        vec3 c1 = sampleArt(uvPrimary);
        vec3 c2 = sampleArt(uvUpper);
        vec3 c3 = sampleArt(uvLower);

        float mUpper = smoothstep(0.95, 0.0, uv.y + sin(uTime * 0.25 + uv.x * 2.0) * 0.08);
        float mLower = smoothstep(0.05, 1.0, uv.y + cos(uTime * 0.22 + uv.x * 2.2) * 0.08);
        vec3 blended = mix(c1, c2, mUpper * 0.48);
        blended = mix(blended, c3, mLower * 0.42);

        blended = applySaturation(blended, uSaturation);
        float vig = smoothstep(0.15, 1.18, length(p));
        blended *= (1.0 - uDarken * (0.65 + 0.55 * vig));
        blended = clamp(blended, vec3(0.0), vec3(1.0));
        return vec4(blended, 1.0);
    }
"""

/**
 * Downscales a bitmap smoothly by [renderScale] for softer GPU blur / mesh sampling
 * and lower memory footprint.
 */
private fun scaleArtworkForBackdrop(source: Bitmap, renderScale: Float): Bitmap {
    val s = renderScale.coerceIn(0.18f, 1.0f)
    val maxSide = (maxOf(source.width, source.height) * s).roundToInt().coerceIn(32, 320)
    val ratio = maxSide.toFloat() / maxOf(source.width, source.height).coerceAtLeast(1)
    val targetW = (source.width * ratio).roundToInt().coerceAtLeast(16)
    val targetH = (source.height * ratio).roundToInt().coerceAtLeast(16)
    val argb = if (source.config == Bitmap.Config.ARGB_8888) source else source.copy(Bitmap.Config.ARGB_8888, false)
    val scaled = Bitmap.createScaledBitmap(argb, targetW, targetH, true)
    if (argb !== source && argb !== scaled && !argb.isRecycled) argb.recycle()
    return scaled
}

@Composable
fun PlayerBackdropRenderer(
    config: PlayerBackgroundConfig,
    artworkBitmap: Bitmap?,
    seedColor: Color,
    darkBase: Color,
    accentGlow: Color,
    isPlaying: Boolean,
    isWide: Boolean,
    isAppleImmersive: Boolean,
    whitePalette: ImmersiveWhitePalette,
    lightweightMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val inPreview = LocalInspectionMode.current
    val animatedSeed by animateColorAsState(
        targetValue = seedColor,
        animationSpec = tween(560, easing = FastOutSlowInEasing),
        label = "bgSeed",
    )

    Box(modifier = modifier.fillMaxSize().background(darkBase)) {
        when (config.mode) {
            PlayerBackgroundMode.HYPER_FLUID -> {
                val flowSurfaceBase = lerp(
                    Color(0xFF0A0D18),
                    animatedSeed,
                    if (config.fluidFollowCover) 0.26f else 0.08f,
                )
                MiuixFlowBackground(
                    isDark = true,
                    surfaceColor = flowSurfaceBase,
                    isWide = isWide,
                    followCoverColor = config.fluidFollowCover,
                    seedColor = animatedSeed,
                    dynamicFlow = config.fluidDynamic && !lightweightMode && !inPreview,
                    fullSize = true,
                    alpha = 1f,
                    speedMultiplier = config.fluidSpeed.coerceIn(0.25f, 2.5f),
                    saturationScale = config.fluidSaturation.coerceIn(0.5f, 1.6f),
                    modifier = Modifier.fillMaxSize(),
                )
                val darken = config.fluidDarken.coerceIn(0.05f, 0.72f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = if (isAppleImmersive) {
                                        listOf(
                                            Color.Black.copy(alpha = (darken * 0.65f + whitePalette.contrastScrimAlpha * 0.30f).coerceIn(0f, 0.85f)),
                                            Color.Black.copy(alpha = (darken * 0.42f + whitePalette.contrastScrimAlpha * 0.20f).coerceIn(0f, 0.75f)),
                                            Color.Black.copy(alpha = (darken * 1.15f + whitePalette.contrastScrimAlpha * 0.40f).coerceIn(0f, 0.90f)),
                                        )
                                    } else {
                                        listOf(
                                            Color.Black.copy(alpha = (darken * 0.85f).coerceIn(0f, 0.85f)),
                                            Color.Black.copy(alpha = (darken * 0.55f).coerceIn(0f, 0.75f)),
                                            Color.Black.copy(alpha = (darken * 1.35f).coerceIn(0f, 0.90f)),
                                        )
                                    },
                                ),
                            )
                        },
                )
            }

            PlayerBackgroundMode.COVER_BLUR -> {
                CoverBlurBackdrop(
                    artworkBitmap = artworkBitmap,
                    seedColor = animatedSeed,
                    accentGlow = accentGlow,
                    blurRadiusDp = config.blurRadiusDp.coerceIn(8f, 100f),
                    darken = config.blurDarken.coerceIn(0.08f, 0.82f),
                    saturation = config.blurSaturation.coerceIn(0.4f, 1.8f),
                    breathing = config.blurBreathing && isPlaying && !lightweightMode && !inPreview,
                    isAppleImmersive = isAppleImmersive,
                    whitePalette = whitePalette,
                )
            }

            PlayerBackgroundMode.APPLE_MESH -> {
                AppleMeshBackdrop(
                    artworkBitmap = artworkBitmap,
                    seedColor = animatedSeed,
                    accentGlow = accentGlow,
                    flowSpeed = config.appleFlowSpeed.coerceIn(0.2f, 2.5f),
                    subdivision = config.appleMeshSubdivision.coerceIn(2, 12),
                    renderScale = config.appleRenderScale.coerceIn(0.25f, 1.0f),
                    lowFreqBeat = config.appleLowFreqBeat.coerceIn(0f, 1.0f),
                    saturation = config.appleSaturation.coerceIn(0.5f, 1.8f),
                    darken = config.appleDarken.coerceIn(0.05f, 0.72f),
                    isPlaying = isPlaying,
                    animate = !lightweightMode && !inPreview,
                )
            }
        }
    }
}

@Composable
private fun CoverBlurBackdrop(
    artworkBitmap: Bitmap?,
    seedColor: Color,
    accentGlow: Color,
    blurRadiusDp: Float,
    darken: Float,
    saturation: Float,
    breathing: Boolean,
    isAppleImmersive: Boolean,
    whitePalette: ImmersiveWhitePalette,
) {
    val satFilter = remember(saturation) {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(saturation) })
    }
    val breathScale = if (breathing) {
        val inf = rememberInfiniteTransition(label = "coverBlurBreath")
        inf.animateFloat(
            initialValue = 1.06f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "coverBlurScale",
        ).value
    } else 1.06f

    AnimatedContent(
        targetState = artworkBitmap,
        transitionSpec = {
            fadeIn(tween(520, easing = FastOutSlowInEasing)) togetherWith
                fadeOut(tween(520, easing = FastOutSlowInEasing))
        },
        modifier = Modifier.fillMaxSize(),
        label = "coverBlurCrossfade",
    ) { activeArt ->
        if (activeArt != null) {
            val blurPipeline = LocalBlurPipeline.current
            val blurMod = if (blurPipeline != BlurPipeline.OFF && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(blurRadiusDp.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
            } else Modifier
            val artAlpha = if (blurPipeline == BlurPipeline.OFF) 0.30f else if (isAppleImmersive) 0.76f else 0.58f
            Image(
                bitmap = activeArt.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = satFilter,
                alpha = artAlpha,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = breathScale
                        scaleY = breathScale
                    }
                    .then(blurMod),
            )
        } else {
            Spacer(Modifier.fillMaxSize())
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(accentGlow.copy(alpha = 0.36f), Color.Transparent),
                        center = Offset(size.width * 0.22f, size.height * 0.16f),
                        radius = size.maxDimension * 0.78f,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(seedColor.copy(alpha = 0.30f), Color.Transparent),
                        center = Offset(size.width * 0.86f, size.height * 0.78f),
                        radius = size.maxDimension * 0.82f,
                    ),
                )
                val extra = if (isAppleImmersive) whitePalette.contrastScrimAlpha * 0.35f else 0f
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = (darken * 0.78f + extra).coerceIn(0f, 0.90f)),
                            Color.Black.copy(alpha = (darken * 0.55f + extra * 0.7f).coerceIn(0f, 0.85f)),
                            Color.Black.copy(alpha = (darken * 1.18f + extra).coerceIn(0f, 0.92f)),
                        ),
                    ),
                )
            },
    )
}

@Composable
private fun AppleMeshBackdrop(
    artworkBitmap: Bitmap?,
    seedColor: Color,
    accentGlow: Color,
    flowSpeed: Float,
    subdivision: Int,
    renderScale: Float,
    lowFreqBeat: Float,
    saturation: Float,
    darken: Float,
    isPlaying: Boolean,
    animate: Boolean,
) {
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animate, flowSpeed, isPlaying) {
        if (!animate) return@LaunchedEffect
        val speed = if (isPlaying) flowSpeed else flowSpeed * 0.22f
        val start = time
        val origin = withFrameNanos { it }
        var lastEmit = origin
        val minStep = 1_000_000_000L / 45L
        while (isActive) {
            val now = withFrameNanos { it }
            if (now - lastEmit < minStep) continue
            lastEmit = now
            time = start + ((now - origin) / 1_000_000_000f) * speed
        }
    }

    val scaledArt = remember(artworkBitmap, (renderScale * 10).roundToInt()) {
        artworkBitmap?.let { runCatching { scaleArtworkForBackdrop(it, renderScale) }.getOrNull() }
    }

    val beatPulse = if (isPlaying && animate && lowFreqBeat > 0.01f) {
        val wave = 0.5f + 0.5f * sin(time * 2.4f)
        1f + wave * wave * lowFreqBeat * 0.14f
    } else 1f

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && scaledArt != null && animate) {
        AppleMeshAgslCanvas(
            bitmap = scaledArt,
            time = time,
            subdivision = subdivision.toFloat(),
            beatZoom = beatPulse,
            saturation = saturation,
            darken = darken,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        AppleMeshFallbackCanvas(
            artworkBitmap = scaledArt,
            seedColor = seedColor,
            accentGlow = accentGlow,
            time = time,
            subdivision = subdivision,
            beatZoom = beatPulse,
            saturation = saturation,
            darken = darken,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AppleMeshAgslCanvas(
    bitmap: Bitmap,
    time: Float,
    subdivision: Float,
    beatZoom: Float,
    saturation: Float,
    darken: Float,
    modifier: Modifier = Modifier,
) {
    val shader = remember {
        runCatching { RuntimeShader(APPLE_MESH_ARTWORK_FRAG) }.getOrNull()
    }
    val bitmapShader = remember(bitmap) {
        runCatching {
            BitmapShader(bitmap, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR).apply {
                setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
            }
        }.getOrNull()
    }
    if (shader == null || bitmapShader == null) {
        AppleMeshFallbackCanvas(bitmap, Color(0xFF28558A), Color(0xFF6B3A8A), time, subdivision.roundToInt(), beatZoom, saturation, darken, modifier)
        return
    }
    val brush = remember(shader) { ShaderBrush(shader) }
    Canvas(modifier = modifier) {
        shader.setInputShader("uArtwork", bitmapShader)
        shader.setFloatUniform("uResolution", size.width, size.height)
        shader.setFloatUniform("uTexSize", bitmap.width.toFloat(), bitmap.height.toFloat())
        shader.setFloatUniform("uTime", time)
        shader.setFloatUniform("uSubdivision", subdivision)
        shader.setFloatUniform("uBeatZoom", beatZoom)
        shader.setFloatUniform("uSaturation", saturation)
        shader.setFloatUniform("uDarken", darken)
        drawRect(brush = brush)
    }
}

@Composable
private fun AppleMeshFallbackCanvas(
    artworkBitmap: Bitmap?,
    seedColor: Color,
    accentGlow: Color,
    time: Float,
    subdivision: Int,
    beatZoom: Float,
    saturation: Float,
    darken: Float,
    modifier: Modifier = Modifier,
) {
    val orb1 = lerp(seedColor, Color(0xFF4CA9FF), 0.35f)
    val orb2 = lerp(accentGlow, Color(0xFF9C4DF4), 0.30f)
    val orb3 = lerp(seedColor, Color(0xFF102235), 0.48f)
    val satFilter = remember(saturation) {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(saturation) })
    }
    Box(modifier = modifier.fillMaxSize()) {
        if (artworkBitmap != null) {
            val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur((38f + subdivision * 2f).dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
            } else Modifier
            Image(
                bitmap = artworkBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = satFilter,
                alpha = 0.72f,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.24f * beatZoom
                        scaleY = 1.24f * beatZoom
                        rotationZ = sin(time * 0.14f) * 14f
                    }
                    .then(blurMod),
            )
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val drift = 0.14f + subdivision * 0.01f
            val c1 = Offset(size.width * (0.28f + cos(time * 0.35f) * drift), size.height * (0.24f + sin(time * 0.28f) * drift))
            val c2 = Offset(size.width * (0.76f + sin(time * 0.31f) * drift), size.height * (0.68f + cos(time * 0.26f) * drift))
            val c3 = Offset(size.width * (0.52f + sin(time * 0.22f) * drift), size.height * (0.85f - cos(time * 0.20f) * drift))
            val r = size.maxDimension * 0.72f * beatZoom
            drawCircle(Brush.radialGradient(listOf(orb1.copy(alpha = 0.48f), Color.Transparent), c1, r), r, c1)
            drawCircle(Brush.radialGradient(listOf(orb2.copy(alpha = 0.42f), Color.Transparent), c2, r), r, c2)
            drawCircle(Brush.radialGradient(listOf(orb3.copy(alpha = 0.50f), Color.Transparent), c3, r), r, c3)
            drawRect(Color.Black.copy(alpha = darken.coerceIn(0.05f, 0.78f)))
        }
    }
}
