package io.github.zennmn.fluentplayer.ui.components

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class SwipeVisualSession(
    val baseKey: String,
    val prev: Bitmap?,
    val current: Bitmap?,
    val next: Bitmap?,
)

/**
 * Interactive 3-panel album cover carousel modeled after MeiloX:
 * - Captures an immutable neighbor snapshot on drag start so mid-drag recompositions never flicker.
 * - Uses [VelocityTracker] + Compose physics springs (`bounceSpring`) for natural momentum settle & snap-back.
 * - Zero-flash handoff: promotes the target bitmap directly into the center slot in the exact same
 *   frame as `offsetX` resets to `0f`, clearing the pin only after `trackKey` commits.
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
    onDoubleTap: (() -> Unit)? = null,
    isFavorited: Boolean = false,
    swipeBlurEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val motionProfile = LocalMotionCurvePreset.current.profile()
    val spacingPx = with(density) { (coverSize + 28.dp).toPx() }
    val thresholdPx = with(density) { (coverSize * 0.26f).coerceAtLeast(60.dp).toPx() }
    val flingVelThresholdPx = with(density) { 620.dp.toPx() }

    val offsetX = remember { Animatable(0f) }
    val entryAnim = remember { Animatable(1f) }
    val heartScale = remember { Animatable(0f) }
    val heartAlpha = remember { Animatable(0f) }
    var burstFavColor by remember { mutableStateOf(true) }

    var activeSession by remember { mutableStateOf<SwipeVisualSession?>(null) }
    var isCommitting by remember { mutableStateOf(false) }
    var lastCommitWasSwipe by remember { mutableStateOf(false) }
    var commitPinnedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var commitSourceKey by remember { mutableStateOf<String?>(null) }

    val latestTrackKey = rememberUpdatedState(trackKey)
    val latestNext = rememberUpdatedState(onSwipeNext)
    val latestPrev = rememberUpdatedState(onSwipePrevious)
    val latestCanSkip = rememberUpdatedState(canSkip)
    val latestCurrentBitmap = rememberUpdatedState(currentBitmap)
    val latestPrevBitmap = rememberUpdatedState(prevBitmap)
    val latestNextBitmap = rememberUpdatedState(nextBitmap)
    val latestTap = rememberUpdatedState(onTap)
    val latestDoubleTap = rememberUpdatedState(onDoubleTap)
    val latestIsFav = rememberUpdatedState(isFavorited)
    val latestSpacingPx = rememberUpdatedState(spacingPx)
    val latestThresholdPx = rememberUpdatedState(thresholdPx)
    val latestFlingVelPx = rememberUpdatedState(flingVelThresholdPx)
    val latestMotionProfile = rememberUpdatedState(motionProfile)

    var lastSeenKey by remember { mutableStateOf(trackKey) }
    LaunchedEffect(trackKey) {
        val changed = lastSeenKey != trackKey
        lastSeenKey = trackKey
        val fromSwipe = lastCommitWasSwipe
        lastCommitWasSwipe = false
        if (changed) {
            // Frame-aligned reset: target artwork is already pinned at center until new bitmap arrives.
            offsetX.snapTo(0f)
            activeSession = null
            isCommitting = false
            commitSourceKey = null
            if (currentBitmap != null) {
                commitPinnedBitmap = null
            }
            if (!fromSwipe) {
                entryAnim.snapTo(0f)
                entryAnim.animateTo(1f, latestMotionProfile.value.spatialSpring(visibilityThreshold = 0.002f))
            } else {
                entryAnim.snapTo(1f)
            }
        }
    }

    LaunchedEffect(currentBitmap, isCommitting) {
        if (currentBitmap != null && !isCommitting) {
            commitPinnedBitmap = null
        }
    }

    val effectivePrev = activeSession?.prev ?: prevBitmap
    val effectiveCurrent = if (isCommitting && activeSession != null) {
        activeSession?.current
    } else {
        commitPinnedBitmap ?: currentBitmap
    }
    val effectiveNext = activeSession?.next ?: nextBitmap

    Box(
        modifier = modifier
            .size(coverSize)
            .pointerInput(Unit) {
                val tracker = VelocityTracker()
                detectHorizontalDragGestures(
                    onDragStart = {
                        if (isCommitting) return@detectHorizontalDragGestures
                        tracker.resetTracking()
                        activeSession = SwipeVisualSession(
                            baseKey = latestTrackKey.value,
                            prev = latestPrevBitmap.value,
                            current = latestCurrentBitmap.value ?: commitPinnedBitmap,
                            next = latestNextBitmap.value,
                        )
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (isCommitting) return@detectHorizontalDragGestures
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        val factor = if (latestCanSkip.value) 1f else 0.24f
                        val limit = latestSpacingPx.value
                        val next = (offsetX.value + dragAmount * factor).coerceIn(-limit, limit)
                        scope.launch { offsetX.snapTo(next) }
                    },
                    onDragEnd = {
                        if (isCommitting) return@detectHorizontalDragGestures
                        val vx = tracker.calculateVelocity().x
                        val current = offsetX.value
                        val threshold = latestThresholdPx.value
                        val flingThreshold = latestFlingVelPx.value
                        val spacing = latestSpacingPx.value
                        val mp = latestMotionProfile.value
                        val session = activeSession

                        val goNext = latestCanSkip.value && (current < -threshold || (vx < -flingThreshold && current < -16f))
                        val goPrev = latestCanSkip.value && (current > threshold || (vx > flingThreshold && current > 16f))

                        scope.launch {
                            when {
                                goNext -> {
                                    isCommitting = true
                                    lastCommitWasSwipe = true
                                    val srcKey = latestTrackKey.value
                                    commitSourceKey = srcKey
                                    val targetBmp = session?.next ?: latestNextBitmap.value
                                    offsetX.animateTo(
                                        targetValue = -spacing,
                                        initialVelocity = vx,
                                        animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
                                    )
                                    // Promote atomically right before triggering skip so zero blank frame occurs
                                    commitPinnedBitmap = targetBmp
                                    latestNext.value()
                                    delay(220L)
                                    if (isCommitting && commitSourceKey == srcKey && latestTrackKey.value == srcKey) {
                                        lastCommitWasSwipe = false
                                        commitPinnedBitmap = null
                                        commitSourceKey = null
                                        activeSession = null
                                        offsetX.animateTo(0f, mp.bounceSpring())
                                        isCommitting = false
                                    }
                                }
                                goPrev -> {
                                    isCommitting = true
                                    lastCommitWasSwipe = true
                                    val srcKey = latestTrackKey.value
                                    commitSourceKey = srcKey
                                    val targetBmp = session?.prev ?: latestPrevBitmap.value
                                    offsetX.animateTo(
                                        targetValue = spacing,
                                        initialVelocity = vx,
                                        animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
                                    )
                                    commitPinnedBitmap = targetBmp
                                    latestPrev.value()
                                    delay(220L)
                                    if (isCommitting && commitSourceKey == srcKey && latestTrackKey.value == srcKey) {
                                        lastCommitWasSwipe = false
                                        commitPinnedBitmap = null
                                        commitSourceKey = null
                                        activeSession = null
                                        offsetX.animateTo(0f, mp.bounceSpring())
                                        isCommitting = false
                                    }
                                }
                                else -> {
                                    offsetX.animateTo(
                                        targetValue = 0f,
                                        initialVelocity = vx,
                                        animationSpec = mp.bounceSpring(),
                                    )
                                    activeSession = null
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        if (isCommitting) return@detectHorizontalDragGestures
                        val mp = latestMotionProfile.value
                        scope.launch {
                            offsetX.animateTo(targetValue = 0f, animationSpec = mp.bounceSpring())
                            activeSession = null
                        }
                    },
                )
            }
            .then(
                if (onDoubleTap != null) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { latestTap.value?.invoke() },
                            onDoubleTap = {
                                burstFavColor = !latestIsFav.value
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                latestDoubleTap.value?.invoke()
                                scope.launch {
                                    heartScale.snapTo(0.45f)
                                    heartAlpha.snapTo(1f)
                                    heartScale.animateTo(
                                        1.18f,
                                        animationSpec = spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessMediumLow),
                                    )
                                    delay(160L)
                                    heartAlpha.animateTo(0f, tween(320))
                                    heartScale.snapTo(0f)
                                }
                            },
                        )
                    }
                } else if (onTap != null) {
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

        if (canSkip && dx > 2f) {
            val prevProgress = (dx / spacingPx).coerceIn(0f, 1f)
            val prevBlurDp = if (swipeBlurEnabled) ((1f - prevProgress) * 9f).dp else 0.dp
            CoverCardItem(
                bitmap = effectivePrev,
                seedColor = seedColor,
                coverSize = coverSize,
                cornerRadius = cornerRadius,
                borderColor = borderColor,
                bloomAlpha = (0.35f + 0.65f * prevProgress).coerceIn(0.35f, 1f),
                contentAlpha = (0.32f + 0.68f * prevProgress).coerceIn(0.32f, 1f),
                imageBlurDp = prevBlurDp,
                modifier = Modifier.graphicsLayer {
                    translationX = dx - spacingPx
                    val s = artScale * (0.88f + 0.12f * prevProgress)
                    scaleX = s
                    scaleY = s
                },
            )
        }

        if (canSkip && dx < -2f) {
            val nextProgress = (-dx / spacingPx).coerceIn(0f, 1f)
            val nextBlurDp = if (swipeBlurEnabled) ((1f - nextProgress) * 9f).dp else 0.dp
            CoverCardItem(
                bitmap = effectiveNext,
                seedColor = seedColor,
                coverSize = coverSize,
                cornerRadius = cornerRadius,
                borderColor = borderColor,
                bloomAlpha = (0.35f + 0.65f * nextProgress).coerceIn(0.35f, 1f),
                contentAlpha = (0.32f + 0.68f * nextProgress).coerceIn(0.32f, 1f),
                imageBlurDp = nextBlurDp,
                modifier = Modifier.graphicsLayer {
                    translationX = dx + spacingPx
                    val s = artScale * (0.88f + 0.12f * nextProgress)
                    scaleX = s
                    scaleY = s
                },
            )
        }

        val rawEntry = entryAnim.value
        val clampedEntry = rawEntry.coerceIn(0f, 1f)
        val currentBlurDp = if (swipeBlurEnabled) {
            maxOf(dragFraction * 10f, (1f - clampedEntry) * 7f).dp
        } else 0.dp
        val currentContentAlpha = ((1f - 0.55f * dragFraction) * (0.55f + 0.45f * clampedEntry)).coerceIn(0.4f, 1f)
        CoverCardItem(
            bitmap = effectiveCurrent,
            seedColor = seedColor,
            coverSize = coverSize,
            cornerRadius = cornerRadius,
            borderColor = borderColor,
            bloomAlpha = ((1f - 0.25f * dragFraction) * (0.5f + 0.5f * clampedEntry)).coerceIn(0.45f, 1f),
            contentAlpha = currentContentAlpha,
            imageBlurDp = currentBlurDp,
            modifier = Modifier.graphicsLayer {
                translationX = dx
                // Preserve spring overshoot on non-swipe entry scale
                val s = (artScale * (1f - 0.08f * dragFraction) * (0.94f + 0.06f * rawEntry)).coerceIn(0.84f, 1.08f)
                scaleX = s
                scaleY = s
            },
        )

        if (heartAlpha.value > 0.01f) {
            FluentIcon(
                imageVector = if (burstFavColor) FluentIcons.HeartFilled else FluentIcons.Heart,
                contentDescription = null,
                tint = if (burstFavColor) Color(0xFFFF4D6D) else Color.White.copy(alpha = 0.92f),
                modifier = Modifier
                    .size(coverSize * 0.34f)
                    .graphicsLayer {
                        scaleX = heartScale.value
                        scaleY = heartScale.value
                        alpha = heartAlpha.value
                    },
            )
        }
    }
}

/**
 * Reusable cover edge aura (radial `seedColor` glow + Android 12+ RenderEffect blurred artwork halo).
 * Shared between [CoverCardItem] and the NowPlayingDrawer flying cover so aura blooms smoothly
 * during MiniPlayer <-> NowPlaying expansion with zero pop-in on handoff.
 */
@Composable
internal fun CoverArtworkBloom(
    bitmap: Bitmap?,
    seedColor: Color,
    coverSize: Dp,
    bloomAlpha: Float,
    haloPadding: Dp = 84.dp,
    modifier: Modifier = Modifier,
) {
    val blurPipeline = LocalBlurPipeline.current
    if (bloomAlpha > 0.01f && blurPipeline != BlurPipeline.OFF) {
        Box(
            modifier = modifier
                .requiredSize(coverSize + haloPadding)
                .graphicsLayer { alpha = bloomAlpha },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    seedColor.copy(alpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.42f else 0.50f),
                                    seedColor.copy(alpha = 0.16f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.52f),
                                radius = size.maxDimension * 0.50f,
                            ),
                        )
                    },
            )
            if (bitmap != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPipeline == BlurPipeline.RENDER_EFFECT) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.52f,
                    modifier = Modifier
                        .requiredSize(coverSize * 1.06f)
                        .graphicsLayer { translationY = 10f }
                        .blur(28.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded),
                )
            }
        }
    }
}

@Composable
private fun CoverCardItem(
    bitmap: Bitmap?,
    seedColor: Color,
    coverSize: Dp,
    cornerRadius: Dp,
    borderColor: Color,
    bloomAlpha: Float,
    contentAlpha: Float = 1f,
    imageBlurDp: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier.size(coverSize),
        contentAlignment = Alignment.Center,
    ) {
        CoverArtworkBloom(
            bitmap = bitmap,
            seedColor = seedColor,
            coverSize = coverSize,
            bloomAlpha = bloomAlpha,
        )

        val innerBlurMod = if (imageBlurDp > 0.2.dp && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.blur(imageBlurDp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
        } else Modifier
        Box(
            modifier = Modifier
                .size(coverSize)
                .graphicsLayer { alpha = contentAlpha }
                .clip(shape)
                .then(if (bitmap == null) Modifier.background(Color.White.copy(alpha = 0.10f), shape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "专辑封面（左右滑动切歌，双击收藏，点击切换歌词）",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(innerBlurMod),
                )
            } else {
                FluentIcon(
                    imageVector = FluentIcons.Album,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.68f),
                    modifier = Modifier.size(coverSize * 0.34f),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.dp, borderColor, shape),
            )
        }
    }
}
