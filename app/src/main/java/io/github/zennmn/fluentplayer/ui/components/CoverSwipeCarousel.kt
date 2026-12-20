package io.github.zennmn.fluentplayer.ui.components

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Interactive 3-panel album cover carousel with live prev/next preview during horizontal drag
 * and soft edge-bleeding ambient bloom behind the rounded cover.
 */
@Composable
fun CoverSwipeCarousel(
    trackKey: String,
    currentBitmap: Bitmap?,
    prevBitmap: Bitmap?,
    nextBitmap: Bitmap?,
    seedColor: Color,
    coverSize: Dp,
    cornerRadius: Dp = 14.dp,
    borderColor: Color = Color.White.copy(alpha = 0.22f),
    artScale: Float = 1f,
    canSkip: Boolean = true,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
    onTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val motionProfile = LocalMotionCurvePreset.current.profile()
    val spacingPx = with(density) { (coverSize + 28.dp).toPx() }
    val thresholdPx = with(density) { (coverSize * 0.28f).coerceAtLeast(64.dp).toPx() }
    val offsetX = remember { Animatable(0f) }

    val latestNext = rememberUpdatedState(onSwipeNext)
    val latestPrev = rememberUpdatedState(onSwipePrevious)
    val latestCanSkip = rememberUpdatedState(canSkip)

    LaunchedEffect(trackKey) {
        offsetX.snapTo(0f)
    }

    Box(
        modifier = modifier
            .size(coverSize)
            .pointerInput(trackKey) {
                detectHorizontalDragGestures(
                    onDragStart = { /* noop */ },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val factor = if (latestCanSkip.value) 1f else 0.28f
                        val next = (offsetX.value + dragAmount * factor).coerceIn(-spacingPx, spacingPx)
                        scope.launch { offsetX.snapTo(next) }
                    },
                    onDragEnd = {
                        val current = offsetX.value
                        scope.launch {
                            when {
                                latestCanSkip.value && current < -thresholdPx -> {
                                    offsetX.animateTo(
                                        targetValue = -spacingPx,
                                        animationSpec = tween(180, easing = motionProfile.exit),
                                    )
                                    latestNext.value()
                                    offsetX.snapTo(0f)
                                }
                                latestCanSkip.value && current > thresholdPx -> {
                                    offsetX.animateTo(
                                        targetValue = spacingPx,
                                        animationSpec = tween(180, easing = motionProfile.exit),
                                    )
                                    latestPrev.value()
                                    offsetX.snapTo(0f)
                                }
                                else -> {
                                    offsetX.animateTo(
                                        targetValue = 0f,
                                        animationSpec = tween(motionProfile.enterDurationMs, easing = motionProfile.backBounce),
                                    )
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            offsetX.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(motionProfile.standardDurationMs, easing = motionProfile.standard),
                            )
                        }
                    },
                )
            }
            .then(
                if (onTap != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTap,
                    )
                } else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val dx = offsetX.value
        val dragFraction = (abs(dx) / spacingPx).coerceIn(0f, 1f)

        // Previous cover peeking from left
        if (canSkip && dx > 2f) {
            val prevProgress = (dx / spacingPx).coerceIn(0f, 1f)
            CoverCardItem(
                bitmap = prevBitmap,
                seedColor = seedColor,
                coverSize = coverSize,
                cornerRadius = cornerRadius,
                borderColor = borderColor,
                showBloom = prevProgress > 0.35f,
                modifier = Modifier.graphicsLayer {
                    translationX = dx - spacingPx
                    val s = 0.88f + 0.12f * prevProgress
                    scaleX = s
                    scaleY = s
                    alpha = (0.35f + 0.65f * prevProgress).coerceIn(0f, 1f)
                },
            )
        }

        // Next cover peeking from right
        if (canSkip && dx < -2f) {
            val nextProgress = (-dx / spacingPx).coerceIn(0f, 1f)
            CoverCardItem(
                bitmap = nextBitmap,
                seedColor = seedColor,
                coverSize = coverSize,
                cornerRadius = cornerRadius,
                borderColor = borderColor,
                showBloom = nextProgress > 0.35f,
                modifier = Modifier.graphicsLayer {
                    translationX = dx + spacingPx
                    val s = 0.88f + 0.12f * nextProgress
                    scaleX = s
                    scaleY = s
                    alpha = (0.35f + 0.65f * nextProgress).coerceIn(0f, 1f)
                },
            )
        }

        // Current active cover with rich ambient edge bloom
        CoverCardItem(
            bitmap = currentBitmap,
            seedColor = seedColor,
            coverSize = coverSize,
            cornerRadius = cornerRadius,
            borderColor = borderColor,
            showBloom = true,
            modifier = Modifier.graphicsLayer {
                translationX = dx
                val s = artScale * (1f - 0.08f * dragFraction)
                scaleX = s
                scaleY = s
                alpha = (1f - 0.32f * dragFraction).coerceIn(0.45f, 1f)
            },
        )
    }
}

@Composable
private fun CoverCardItem(
    bitmap: Bitmap?,
    seedColor: Color,
    coverSize: Dp,
    cornerRadius: Dp,
    borderColor: Color,
    showBloom: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier.size(coverSize),
        contentAlignment = Alignment.Center,
    ) {
        // Edge bloom / ambient halo bleeding softly around cover edges
        if (showBloom) {
            if (bitmap != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.60f,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.09f
                            scaleY = 1.09f
                            translationY = 12f
                        }
                        .blur(26.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                        .clip(shape),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.24f
                        scaleY = 1.24f
                    }
                    .drawBehind {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    seedColor.copy(alpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.28f else 0.46f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.54f),
                                radius = size.maxDimension * 0.56f,
                            ),
                        )
                    },
            )
        }

        // Foreground crisp rounded cover
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(16.dp, shape, ambientColor = seedColor, spotColor = seedColor)
                .clip(shape)
                .background(Color.White.copy(alpha = 0.10f))
                .border(1.dp, borderColor, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "专辑封面（左右滑动切歌，点击切换歌词）",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                FluentIcon(
                    imageVector = FluentIcons.Album,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.68f),
                    modifier = Modifier.size(coverSize * 0.34f),
                )
            }
        }
    }
}
