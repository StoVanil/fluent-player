package io.github.zennmn.fluentplayer.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import eightbitlab.com.blurview.BlurTarget
import io.github.zennmn.fluentplayer.ui.theme.FluentIcons
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import com.microsoft.fluentui.theme.token.controlTokens.BasicCardInfo
import com.microsoft.fluentui.theme.token.controlTokens.BasicCardTokens
import com.microsoft.fluentui.theme.token.controlTokens.CardType
import com.microsoft.fluentui.theme.token.controlTokens.DialogInfo
import com.microsoft.fluentui.theme.token.controlTokens.DialogTokens
import com.microsoft.fluentui.theme.token.controlTokens.DividerInfo
import com.microsoft.fluentui.theme.token.controlTokens.DividerTokens
import com.microsoft.fluentui.theme.token.controlTokens.SideRailInfo
import com.microsoft.fluentui.theme.token.controlTokens.SideRailTokens
import com.microsoft.fluentui.theme.token.controlTokens.TabBarInfo
import com.microsoft.fluentui.theme.token.controlTokens.TabBarTokens
import com.microsoft.fluentui.theme.token.controlTokens.ToggleSwitchInfo
import com.microsoft.fluentui.theme.token.controlTokens.ToggleSwitchTokens
import com.microsoft.fluentui.tokenized.controls.BasicCard as MsBasicCard
import com.microsoft.fluentui.tokenized.controls.ToggleSwitch as MsToggleSwitch
import com.microsoft.fluentui.tokenized.divider.Divider as MsDivider
import com.microsoft.fluentui.tokenized.menu.Dialog as MsDialog
import com.microsoft.fluentui.tokenized.navigation.SideRail as MsSideRail
import com.microsoft.fluentui.tokenized.navigation.TabBar as MsTabBar
import com.microsoft.fluentui.tokenized.navigation.TabData as MsTabData
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Windows 11 Mica background surface.
 */
@Composable
fun FluentMicaBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = FluentTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.micaBase)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.accent.copy(alpha = if (colors.isDark) 0.14f else 0.08f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.06f),
                        radius = size.maxDimension * 0.72f,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.accentLight.copy(alpha = if (colors.isDark) 0.09f else 0.05f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.88f),
                        radius = size.maxDimension * 0.65f,
                    ),
                )
                drawRect(color = colors.micaTint.copy(alpha = 0.25f))
            },
        content = content,
    )
}

@Composable
fun FluentText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = FluentTheme.typography.body,
    color: Color = FluentTheme.colors.textPrimary,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(color = color),
        maxLines = maxLines,
        overflow = overflow,
        softWrap = softWrap,
    )
}

/**
 * Single-line marquee text with smooth DST_IN horizontal edge fade only when content overflows.
 */
@Composable
fun FadingMarqueeText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = FluentTheme.typography.body,
    color: Color = FluentTheme.colors.textPrimary,
    fadeWidth: Dp = 18.dp,
) {
    val density = LocalDensity.current
    val fadePx = with(density) { fadeWidth.toPx() }
    val textMeasurer = rememberTextMeasurer()
    val measuredWidthPx = remember(text, style) {
        textMeasurer.measure(
            text = text,
            style = style,
            maxLines = 1,
            softWrap = false,
        ).size.width
    }
    BoxWithConstraints(modifier = modifier) {
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val overflows = containerWidthPx > 0f && measuredWidthPx > containerWidthPx + 1f
        if (overflows) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        val w = size.width
                        if (w > fadePx * 2f) {
                            val leftEnd = (fadePx / w).coerceIn(0f, 0.2f)
                            val rightStart = 1f - leftEnd
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0f to Color.Transparent,
                                        leftEnd * 0.35f to Color.Black.copy(alpha = 0.28f),
                                        leftEnd to Color.Black,
                                        rightStart to Color.Black,
                                        (1f - leftEnd * 0.35f) to Color.Black.copy(alpha = 0.28f),
                                        1f to Color.Transparent,
                                    ),
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                    },
            ) {
                BasicText(
                    text = text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .basicMarquee(iterations = Int.MAX_VALUE),
                    style = style.copy(color = color),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        } else {
            BasicText(
                text = text,
                modifier = Modifier.fillMaxWidth(),
                style = style.copy(color = color),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
fun FluentIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = FluentTheme.colors.textPrimary,
) {
    Image(
        imageVector = imageVector,
        contentDescription = contentDescription,
        modifier = modifier,
        colorFilter = ColorFilter.tint(tint),
    )
}

/**
 * Backed by official Microsoft Fluent UI `BasicCard` with adaptive Mica elevation border.
 */
@Composable
fun FluentCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = FluentTheme.colors.cardFill,
    cornerRadius: Dp = FluentTheme.shapes.cardRadius,
    borderColor: Color = FluentTheme.colors.cardStroke,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = FluentTheme.colors
    val cardTokens = remember(backgroundColor, cornerRadius, borderColor) {
        object : BasicCardTokens() {
            @Composable
            override fun cornerRadius(basicCardInfo: BasicCardInfo): Dp = cornerRadius

            @Composable
            override fun backgroundBrush(basicCardInfo: BasicCardInfo): Brush = SolidColor(backgroundColor)

            @Composable
            override fun elevation(basicCardInfo: BasicCardInfo): Dp = 0.dp

            @Composable
            override fun borderColor(basicCardInfo: BasicCardInfo): Brush = SolidColor(borderColor)

            @Composable
            override fun borderStrokeWidth(basicCardInfo: BasicCardInfo): Dp = 1.dp
        }
    }
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    MsBasicCard(
        modifier = modifier,
        cardType = CardType.Outlined,
        basicCardTokens = cardTokens,
    ) {
        Box(
            modifier = Modifier
                .drawBehind {
                    drawLine(
                        color = colors.elevationTopHighlight,
                        start = Offset(cornerRadius.toPx() * 0.6f, 0.75f),
                        end = Offset(size.width - cornerRadius.toPx() * 0.6f, 0.75f),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                .then(clickMod)
                .padding(contentPadding),
            content = content,
        )
    }
}

/**
 * Backed by official Microsoft Fluent UI `Divider`.
 */
@Composable
fun FluentDivider(
    modifier: Modifier = Modifier,
    color: Color = FluentTheme.colors.divider,
) {
    val dividerTokens = remember(color) {
        object : DividerTokens() {
            @Composable
            override fun verticalPadding(dividerInfo: DividerInfo): PaddingValues = PaddingValues(0.dp)

            @Composable
            override fun startIndent(dividerInfo: DividerInfo): Dp = 0.dp

            @Composable
            override fun dividerBrush(dividerInfo: DividerInfo): Brush = SolidColor(color)
        }
    }
    Box(modifier = modifier.fillMaxWidth()) {
        MsDivider(height = 1.dp, dividerToken = dividerTokens)
    }
}

/**
 * WinUI 3 Accent Button (4dp radius, crisp bottom bevel).
 */
@Composable
fun FluentAccentButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = FluentTheme.colors.accent,
    contentColor: Color = FluentTheme.colors.onAccent,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(FluentTheme.shapes.controlRadius)
    val bg = if (enabled) accentColor else accentColor.copy(alpha = 0.4f)
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fluentPressSpringScale(interactionSource, pressedScale = 0.93f, enabled = enabled)
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
            .drawBehind {
                drawLine(
                    color = Color.Black.copy(alpha = 0.24f),
                    start = Offset(3.dp.toPx(), size.height - 0.8f),
                    end = Offset(size.width - 3.dp.toPx(), size.height - 0.8f),
                    strokeWidth = 1.2.dp.toPx(),
                )
            }
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * WinUI 3 Standard Button with hairline elevation border.
 */
@Composable
fun FluentStandardButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backgroundColor: Color = FluentTheme.colors.controlFill,
    borderColor: Color = FluentTheme.colors.controlStroke,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
    content: @Composable () -> Unit,
) {
    val colors = FluentTheme.colors
    val shape = RoundedCornerShape(FluentTheme.shapes.controlRadius)
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fluentPressSpringScale(interactionSource, pressedScale = 0.95f, enabled = enabled)
            .clip(shape)
            .background(if (enabled) backgroundColor else backgroundColor.copy(alpha = 0.45f), shape)
            .border(1.dp, borderColor, shape)
            .drawBehind {
                drawLine(
                    color = colors.controlStrokeBottom,
                    start = Offset(3.dp.toPx(), size.height - 0.7f),
                    end = Offset(size.width - 3.dp.toPx(), size.height - 0.7f),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
fun FluentSubtleIconButton(
    onClick: () -> Unit,
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = FluentTheme.colors.textPrimary,
    containerColor: Color = Color.Transparent,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
) {
    val shape = RoundedCornerShape(FluentTheme.shapes.controlRadius)
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fluentPressSpringScale(interactionSource, pressedScale = 0.90f, enabled = enabled)
            .size(size)
            .clip(shape)
            .background(containerColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        FluentIcon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.4f),
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Backed by official Microsoft Fluent UI `ToggleSwitch` with adaptive brand accent tokens.
 */
@Composable
fun FluentToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showStatusLabel: Boolean = false,
) {
    val colors = FluentTheme.colors
    val trackColor by animateColorAsState(
        targetValue = when {
            !enabled && checked -> colors.accent.copy(alpha = 0.45f)
            !enabled -> Color.Transparent
            checked -> colors.accent
            else -> if (colors.isDark) Color.White.copy(alpha = 0.04f) else Color(0xFFF3F3F3)
        },
        animationSpec = tween(160),
        label = "winUiSwitchTrack",
    )
    val trackBorder by animateColorAsState(
        targetValue = when {
            checked && enabled -> colors.accent
            checked -> colors.accent.copy(alpha = 0.45f)
            !enabled -> colors.textTertiary.copy(alpha = 0.40f)
            else -> if (colors.isDark) Color.White.copy(alpha = 0.48f) else Color(0xFF767676)
        },
        animationSpec = tween(160),
        label = "winUiSwitchBorder",
    )
    val knobColor by animateColorAsState(
        targetValue = when {
            checked -> colors.onAccent
            !enabled -> colors.textTertiary.copy(alpha = 0.65f)
            else -> if (colors.isDark) Color(0xFFC8C8C8) else Color(0xFF5A5A5A)
        },
        animationSpec = tween(160),
        label = "winUiSwitchKnob",
    )
    val knobOffset by animateDpAsState(
        targetValue = if (checked) 23.dp else 4.dp,
        animationSpec = tween(170),
        label = "winUiSwitchKnobOffset",
    )
    val knobSize by animateDpAsState(
        targetValue = if (checked) 13.dp else 12.dp,
        animationSpec = tween(170),
        label = "winUiSwitchKnobSize",
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(20.dp)
                .clip(CircleShape)
                .background(trackColor, CircleShape)
                .border(1.dp, trackBorder, CircleShape),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = knobOffset)
                    .size(knobSize)
                    .clip(CircleShape)
                    .background(knobColor),
            )
        }
        if (showStatusLabel) {
            FluentText(
                text = if (checked) "开" else "关",
                style = FluentTheme.typography.body,
                color = if (enabled) colors.textPrimary else colors.textTertiary,
                maxLines = 1,
            )
        }
    }
}

/**
 * Pure helper determining whether a progress slider should smoothly animate back
 * toward the beginning (on track switch or replay-to-zero).
 */
fun shouldAnimateSliderRewind(
    previousFraction: Float,
    targetFraction: Float,
    trackChanged: Boolean,
): Boolean {
    if (trackChanged && previousFraction > 0.015f && targetFraction < previousFraction) return true
    if (previousFraction - targetFraction >= 0.08f && targetFraction <= 0.04f) return true
    return false
}

/**
 * Shared animated fraction helper for playback progress sliders so switching songs
 * or restarting playback smoothly glides the bar back to 0 instead of snapping.
 */
@Composable
fun rememberAnimatedSliderFraction(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    isDragging: Boolean,
    dragFraction: Float,
    trackKey: Any? = null,
    enabled: Boolean = true,
): Float {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val rawFraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val anim = remember { Animatable(rawFraction) }
    var lastRaw by remember { mutableFloatStateOf(rawFraction) }
    var lastKey by remember { mutableStateOf(trackKey) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(rawFraction, trackKey, isDragging, enabled) {
        if (isDragging) {
            lastRaw = rawFraction
            lastKey = trackKey
            anim.snapTo(dragFraction)
            return@LaunchedEffect
        }
        val keyChanged = lastKey != trackKey
        val shouldRewind = enabled && shouldAnimateSliderRewind(lastRaw, rawFraction, keyChanged)
        lastRaw = rawFraction
        lastKey = trackKey
        if (shouldRewind) {
            anim.animateTo(
                targetValue = rawFraction,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
            )
        } else {
            anim.snapTo(rawFraction)
        }
    }

    return if (isDragging) dragFraction else if (enabled) anim.value else rawFraction
}

/**
 * Windows 11 Media Player concentric-ring slider with live preview, animated rewind,
 * smooth active color transition, and commit callbacks.
 */
@Composable
fun FluentSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    trackColor: Color = FluentTheme.colors.textPrimary.copy(alpha = 0.24f),
    activeTrackColor: Color = FluentTheme.colors.accent,
    thumbOuterColor: Color = if (FluentTheme.colors.isDark) Color(0xFF404040) else Color.White,
    thumbStrokeColor: Color = FluentTheme.colors.controlStroke,
    animateRewind: Boolean = false,
    trackKey: Any? = null,
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    var widthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val density = LocalDensity.current
    val motionProfile = LocalMotionCurvePreset.current.profile()
    val displayFraction = rememberAnimatedSliderFraction(
        value = value,
        valueRange = valueRange,
        isDragging = isDragging,
        dragFraction = dragFraction,
        trackKey = trackKey,
        enabled = animateRewind,
    )
    val animatedActiveColor by animateColorAsState(
        targetValue = activeTrackColor,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "fluentSliderColor",
    )
    val innerRadiusScale by animateFloatAsState(
        targetValue = if (isDragging) 1.18f else 0.92f,
        animationSpec = tween(durationMillis = motionProfile.standardDurationMs, easing = motionProfile.standard),
        label = "fluentSliderInner",
    )
    val thumbPadPx = with(density) { 10.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(30.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    val usable = (widthPx - thumbPadPx * 2f).coerceAtLeast(1f)
                    val f = ((offset.x - thumbPadPx) / usable).coerceIn(0f, 1f)
                    val v = valueRange.start + f * span
                    currentOnValueChange(v)
                    currentOnFinished(v)
                }
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val usable = (widthPx - thumbPadPx * 2f).coerceAtLeast(1f)
                        dragFraction = ((offset.x - thumbPadPx) / usable).coerceIn(0f, 1f)
                        currentOnValueChange(valueRange.start + dragFraction * span)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val usable = (widthPx - thumbPadPx * 2f).coerceAtLeast(1f)
                        dragFraction = ((change.position.x - thumbPadPx) / usable).coerceIn(0f, 1f)
                        currentOnValueChange(valueRange.start + dragFraction * span)
                    },
                    onDragEnd = {
                        val finalValue = valueRange.start + dragFraction * span
                        isDragging = false
                        currentOnFinished(finalValue)
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerY = size.height / 2f
            val trackHeight = 4.dp.toPx()
            val startX = thumbPadPx
            val endX = (size.width - thumbPadPx).coerceAtLeast(startX + 1f)
            val thumbX = startX + (endX - startX) * displayFraction

            drawLine(
                color = trackColor,
                start = Offset(startX, centerY),
                end = Offset(endX, centerY),
                strokeWidth = trackHeight,
                cap = StrokeCap.Round,
            )
            if (thumbX > startX) {
                drawLine(
                    color = animatedActiveColor,
                    start = Offset(startX, centerY),
                    end = Offset(thumbX, centerY),
                    strokeWidth = trackHeight,
                    cap = StrokeCap.Round,
                )
            }

            val outerRadius = 9.5.dp.toPx()
            drawCircle(
                color = Color.Black.copy(alpha = 0.22f),
                radius = outerRadius + 1.dp.toPx(),
                center = Offset(thumbX, centerY + 0.8.dp.toPx()),
            )
            drawCircle(
                color = thumbOuterColor,
                radius = outerRadius,
                center = Offset(thumbX, centerY),
            )
            drawCircle(
                color = thumbStrokeColor,
                radius = outerRadius,
                center = Offset(thumbX, centerY),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = animatedActiveColor,
                radius = 5.2.dp.toPx() * innerRadiusScale,
                center = Offset(thumbX, centerY),
            )
        }
    }
}

/**
 * WinUI 3 TextBox with bottom 2dp Accent focus underline.
 */
@Composable
fun FluentTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = FluentIcons.Search,
    onSearch: (() -> Unit)? = null,
    backgroundColor: Color = FluentTheme.colors.controlFill,
    textColor: Color = FluentTheme.colors.textPrimary,
    placeholderColor: Color = FluentTheme.colors.textTertiary,
) {
    val colors = FluentTheme.colors
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(FluentTheme.shapes.controlRadius)
    val underlineColor = if (focused) colors.accent else colors.controlStrokeBottom
    val underlineHeight = if (focused) 2.dp else 1.dp

    Box(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(backgroundColor, shape)
            .border(1.dp, colors.controlStroke, shape)
            .drawBehind {
                val h = underlineHeight.toPx()
                drawRect(
                    color = underlineColor,
                    topLeft = Offset(0f, size.height - h),
                    size = Size(size.width, h),
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (leadingIcon != null) {
                FluentIcon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (focused) colors.accent else colors.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    FluentText(
                        text = placeholder,
                        style = FluentTheme.typography.body,
                        color = placeholderColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = FluentTheme.typography.body.copy(color = textColor),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused },
                )
            }
            if (value.isNotEmpty()) {
                FluentSubtleIconButton(
                    onClick = { onValueChange("") },
                    imageVector = FluentIcons.Close,
                    contentDescription = "清除",
                    tint = colors.textSecondary,
                    size = 24.dp,
                    iconSize = 13.dp,
                )
            }
        }
    }
}

/**
 * Fluent 2 Pivot / Segmented tabs with Accent indicator bar.
 */
@Composable
fun FluentPivotTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = FluentTheme.colors.controlFill,
    selectedTabColor: Color = if (FluentTheme.colors.isDark) Color.White.copy(alpha = 0.14f) else Color.White,
    borderColor: Color = FluentTheme.colors.controlStroke,
    activeTextColor: Color = FluentTheme.colors.textPrimary,
    inactiveTextColor: Color = FluentTheme.colors.textSecondary,
    accentColor: Color = FluentTheme.colors.accent,
) {
    val shape = RoundedCornerShape(FluentTheme.shapes.controlRadius)
    Row(
        modifier = modifier
            .clip(shape)
            .background(containerColor, shape)
            .then(
                if (borderColor != Color.Transparent) Modifier.border(1.dp, borderColor, shape) else Modifier,
            )
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        tabs.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (selected) selectedTabColor else Color.Transparent)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                FluentText(
                    text = label,
                    style = if (selected) FluentTheme.typography.bodyStrong else FluentTheme.typography.body,
                    color = if (selected) activeTextColor else inactiveTextColor,
                    maxLines = 1,
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .width(18.dp)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                    )
                }
            }
        }
    }
}

@Composable
fun FluentBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = FluentTheme.colors.accentContainer,
    contentColor: Color = FluentTheme.colors.accent,
    borderColor: Color = Color.Transparent,
) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor, shape)
            .then(
                if (borderColor != Color.Transparent) Modifier.border(1.dp, borderColor, shape) else Modifier,
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        FluentText(
            text = text,
            style = FluentTheme.typography.badge,
            color = contentColor,
            maxLines = 1,
        )
    }
}

data class FluentNavItem(
    val label: String,
    val icon: ImageVector,
)

/**
 * Restored classic Fluent 2 phone portrait bottom navigation bar wrapped in native Acrylic:
 * top 3dp Accent capsule indicator + crisp icon + label.
 */
@Composable
fun FluentNavigationBar(
    items: List<FluentNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    acrylicEnabled: Boolean = true,
    hazeState: HazeState? = null,
    blurTarget: BlurTarget? = LocalFluentBlurTarget.current,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    val motionProfile = LocalMotionCurvePreset.current.profile()
    FluentAcrylicSurface(
        acrylicEnabled = acrylicEnabled,
        hazeState = hazeState,
        blurTarget = blurTarget,
        tintColor = if (acrylicEnabled) null else colors.layerFill,
        blurRadius = 28.dp,
        borderColor = null,
        borderWidth = 0.dp,
        showTopHighlight = false,
        showBottomDivider = false,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            FluentDivider(color = colors.divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(60.dp)
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { idx, item ->
                    val selected = idx == selectedIndex
                    val indicatorWidth by animateDpAsState(
                        targetValue = if (selected) 28.dp else 0.dp,
                        animationSpec = tween(durationMillis = motionProfile.standardDurationMs, easing = motionProfile.standard),
                        label = "navBarIndicatorWidth",
                    )
                    val itemTint by animateColorAsState(
                        targetValue = if (selected) colors.accent else colors.textSecondary,
                        animationSpec = tween(durationMillis = motionProfile.standardDurationMs, easing = motionProfile.standard),
                        label = "navBarItemTint",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelect(idx) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (indicatorWidth > 0.dp) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .width(indicatorWidth)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp))
                                    .background(colors.accent),
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            FluentIcon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = itemTint,
                                modifier = Modifier.size(21.dp),
                            )
                            FluentText(
                                text = item.label,
                                style = FluentTheme.typography.badge,
                                color = itemTint,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Windows 11 NavigationView side pane:
 * - Compact rail mode uses official Microsoft Fluent UI `SideRail`.
 * - Expanded tablet mode renders full 216dp pane driven by the same adaptive Fluent tokens.
 */
@Composable
fun FluentNavigationPane(
    items: List<FluentNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    expanded: Boolean,
    allowToggle: Boolean,
    onToggleExpanded: () -> Unit,
    nowPlayingTitle: String?,
    onOpenNowPlaying: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors

    if (!expanded) {
        val railTokens = remember(colors.flyoutSurface, colors.divider) {
            object : SideRailTokens() {
                @Composable
                override fun backgroundBrush(sideRailInfo: SideRailInfo): Brush = SolidColor(colors.flyoutSurface)

                @Composable
                override fun borderColor(sideRailInfo: SideRailInfo): Color = colors.divider
            }
        }
        val topTabs = remember(items, selectedIndex, onSelect) {
            items.mapIndexed { idx, item ->
                MsTabData(
                    title = item.label.take(3),
                    icon = item.icon,
                    selectedIcon = item.icon,
                    selected = idx == selectedIndex,
                    onClick = { onSelect(idx) },
                )
            }
        }
        val bottomTabs = remember(nowPlayingTitle, onOpenNowPlaying) {
            if (nowPlayingTitle != null && onOpenNowPlaying != null) {
                listOf(
                    MsTabData(
                        title = nowPlayingTitle.take(2),
                        icon = FluentIcons.Lyrics,
                        selectedIcon = FluentIcons.Lyrics,
                        selected = false,
                        onClick = onOpenNowPlaying,
                    ),
                )
            } else null
        }
        Box(
            modifier = modifier
                .fillMaxHeight()
                .background(colors.flyoutSurface)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            MsSideRail(
                topTabDataList = topTabs,
                topTabSelectedIndex = selectedIndex,
                bottomTabDataList = bottomTabs,
                showIconText = true,
                header = {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.accentContainer)
                            .clickable(enabled = allowToggle, onClick = onToggleExpanded),
                        contentAlignment = Alignment.Center,
                    ) {
                        FluentIcon(
                            imageVector = if (allowToggle) FluentIcons.Navigation else FluentIcons.MusicNote,
                            contentDescription = if (allowToggle) "展开侧边栏" else "FluentLyric",
                            tint = colors.accent,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                },
                sideRailTokens = railTokens,
            )
        }
        return
    }

    val paneMotionProfile = LocalMotionCurvePreset.current.profile()
    val paneWidth by animateDpAsState(
        targetValue = 216.dp,
        animationSpec = tween(durationMillis = paneMotionProfile.enterDurationMs, easing = paneMotionProfile.enterSpatial),
        label = "fluentNavPaneWidth",
    )

    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(colors.flyoutSurface)
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start)),
    ) {
        Column(
            modifier = Modifier
                .width(paneWidth)
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = allowToggle, onClick = onToggleExpanded)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.accentContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    FluentIcon(
                        imageVector = FluentIcons.MusicNote,
                        contentDescription = "收起侧边栏",
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                FluentText(
                    text = "FluentLyric",
                    style = FluentTheme.typography.subtitle,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(6.dp))

            items.forEachIndexed { index, item ->
                FluentPaneItem(
                    label = item.label,
                    icon = item.icon,
                    selected = index == selectedIndex,
                    expanded = true,
                    onClick = { onSelect(index) },
                )
            }

            Spacer(Modifier.weight(1f))

            if (nowPlayingTitle != null && onOpenNowPlaying != null) {
                FluentDivider(modifier = Modifier.padding(vertical = 4.dp))
                FluentPaneItem(
                    label = nowPlayingTitle,
                    icon = FluentIcons.Lyrics,
                    selected = false,
                    expanded = true,
                    accentTint = true,
                    onClick = onOpenNowPlaying,
                )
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
private fun FluentPaneItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    expanded: Boolean,
    accentTint: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = FluentTheme.colors
    val shape = RoundedCornerShape(6.dp)
    val bg = if (selected) {
        colors.controlFillHover.copy(alpha = if (colors.isDark) 0.16f else 0.85f)
    } else Color.Transparent

    val motionProfile = LocalMotionCurvePreset.current.profile()
    val paneIndicatorHeight by animateDpAsState(
        targetValue = if (selected) 20.dp else 0.dp,
        animationSpec = tween(durationMillis = motionProfile.standardDurationMs, easing = motionProfile.standard),
        label = "paneIndicatorHeight",
    )
    val paneIconTint by animateColorAsState(
        targetValue = if (selected || accentTint) colors.accent else colors.textSecondary,
        animationSpec = tween(durationMillis = motionProfile.standardDurationMs, easing = motionProfile.standard),
        label = "paneIconTint",
    )
    val paneTextTint by animateColorAsState(
        targetValue = if (selected) colors.textPrimary else colors.textSecondary,
        animationSpec = tween(durationMillis = motionProfile.standardDurationMs, easing = motionProfile.standard),
        label = "paneTextTint",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (expanded) 44.dp else 50.dp)
            .clip(shape)
            .background(bg, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (paneIndicatorHeight > 0.dp) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 2.dp)
                    .width(3.dp)
                    .height(paneIndicatorHeight)
                    .clip(CircleShape)
                    .background(colors.accent),
            )
        }
        if (expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FluentIcon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = paneIconTint,
                    modifier = Modifier.size(18.dp),
                )
                FluentText(
                    text = label,
                    style = if (selected) FluentTheme.typography.bodyStrong else FluentTheme.typography.body,
                    color = paneTextTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                FluentIcon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = paneIconTint,
                    modifier = Modifier.size(18.dp),
                )
                FluentText(
                    text = label.take(3),
                    style = if (selected) FluentTheme.typography.badge else FluentTheme.typography.caption,
                    color = paneTextTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Unified Phone & Pad floating drawer with centered top drag handle pill and
 * dual-detent vertical gesture (~60% half-expanded ↔ ~92% full-expanded ↔ swipe down to dismiss).
 * Phone fills full width (0dp horizontal margin); Pad floats centered with transparent backdrop.
 */
@Composable
fun FluentBottomSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    title: String,
    subtitle: String? = null,
    headerAction: (@Composable () -> Unit)? = null,
    icon: ImageVector? = null,
    tabs: List<String> = emptyList(),
    selectedTabIndex: Int = 0,
    onSelectTab: ((Int) -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FluentTheme.colors
    val motionProfile = LocalMotionCurvePreset.current.profile()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTabletSheet = maxWidth >= 600.dp
        val halfHeightPx = with(density) { (maxHeight * 0.60f).coerceAtLeast(320.dp).toPx() }
        val fullHeightPx = with(density) { (maxHeight * 0.92f).toPx() }.coerceAtLeast(halfHeightPx + 1f)
        val dismissDragThresholdPx = with(density) { 96.dp.toPx() }
        val expandDragThresholdPx = with(density) { 72.dp.toPx() }
        val flingUpVelPx = with(density) { -650.dp.toPx() }
        val flingDownVelPx = with(density) { 750.dp.toPx() }
        val flingForceDismissPx = with(density) { 1250.dp.toPx() }

        val sheetHeightPx = remember { Animatable(halfHeightPx) }
        val dragOffsetY = remember { Animatable(0f) }

        LaunchedEffect(visible, halfHeightPx) {
            if (visible) {
                dragOffsetY.snapTo(0f)
                sheetHeightPx.snapTo(halfHeightPx)
            }
        }

        val widthMod = if (isTabletSheet) {
            when {
                maxWidth >= 900.dp -> Modifier.fillMaxWidth(0.78f).widthIn(max = 860.dp)
                else -> Modifier.fillMaxWidth(0.90f).widthIn(max = 680.dp)
            }
        } else {
            Modifier.fillMaxWidth()
        }

        val dragHeaderMod = Modifier.pointerInput(onDismiss, halfHeightPx, fullHeightPx) {
            val tracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
            detectVerticalDragGestures(
                onDragStart = {
                    tracker.resetTracking()
                },
                onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    tracker.addPosition(change.uptimeMillis, change.position)
                    scope.launch {
                        if (dragAmount < 0f) {
                            if (dragOffsetY.value > 0f) {
                                val nextOff = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                                dragOffsetY.snapTo(nextOff)
                            } else {
                                val nextH = (sheetHeightPx.value - dragAmount).coerceIn(halfHeightPx, fullHeightPx)
                                sheetHeightPx.snapTo(nextH)
                            }
                        } else {
                            if (sheetHeightPx.value > halfHeightPx + 1f) {
                                val nextH = (sheetHeightPx.value - dragAmount).coerceAtLeast(halfHeightPx)
                                sheetHeightPx.snapTo(nextH)
                            } else {
                                dragOffsetY.snapTo((dragOffsetY.value + dragAmount).coerceAtLeast(0f))
                            }
                        }
                    }
                },
                onDragEnd = {
                    val vy = tracker.calculateVelocity().y
                    scope.launch {
                        val curH = sheetHeightPx.value
                        val curOff = dragOffsetY.value
                        val isCurrentlyExpanded = curH >= (halfHeightPx + fullHeightPx) * 0.5f
                        when {
                            curOff > dismissDragThresholdPx ||
                                (vy > flingForceDismissPx) ||
                                (!isCurrentlyExpanded && vy > flingDownVelPx && curOff > 12f) -> {
                                onDismiss()
                            }
                            vy < flingUpVelPx || curH > halfHeightPx + expandDragThresholdPx -> {
                                dragOffsetY.animateTo(0f, motionProfile.detentSpring())
                                sheetHeightPx.animateTo(fullHeightPx, motionProfile.detentSpring())
                            }
                            else -> {
                                dragOffsetY.animateTo(0f, motionProfile.detentSpring())
                                sheetHeightPx.animateTo(halfHeightPx, motionProfile.detentSpring())
                            }
                        }
                    }
                },
                onDragCancel = {
                    scope.launch {
                        dragOffsetY.animateTo(0f, motionProfile.detentSpring())
                        val target = if (sheetHeightPx.value > (halfHeightPx + fullHeightPx) * 0.5f) fullHeightPx else halfHeightPx
                        sheetHeightPx.animateTo(target, motionProfile.detentSpring())
                    }
                },
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(motionProfile.enterDurationMs, easing = motionProfile.enterOpacity)),
            exit = fadeOut(tween(motionProfile.exitDurationMs, easing = motionProfile.exit)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isTabletSheet) Color.Transparent else colors.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = motionProfile.detentSpring(),
            ) + fadeIn(tween(motionProfile.enterDurationMs, easing = motionProfile.enterOpacity)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(durationMillis = motionProfile.exitDurationMs, easing = motionProfile.exit),
            ) + fadeOut(tween(motionProfile.exitDurationMs, easing = motionProfile.exit)),
        ) {
            val currentHeightDp = with(density) { sheetHeightPx.value.coerceIn(halfHeightPx, fullHeightPx).toDp() }
            FluentPadFloatingDrawerPanel(
                title = title,
                icon = icon,
                tabs = tabs,
                selectedTabIndex = selectedTabIndex,
                onSelectTab = onSelectTab,
                onDismiss = onDismiss,
                showTopDragHandle = true,
                dragHeaderModifier = dragHeaderMod,
                headerTrailing = {
                    if (headerAction != null) headerAction()
                },
                showScrollbarThumb = false,
                modifier = widthMod
                    .heightIn(max = currentHeightDp)
                    .offset { IntOffset(0, dragOffsetY.value.roundToInt().coerceAtLeast(0)) }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .navigationBarsPadding(),
                content = {
                    if (!subtitle.isNullOrBlank()) {
                        FluentText(
                            text = subtitle,
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    content()
                },
            )
        }
    }
}

/**
 * Backed by official Microsoft Fluent UI `Dialog` with adaptive theme tokens.
 */
@Composable
fun FluentDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    title: String,
    content: @Composable ColumnScope.() -> Unit,
    actions: @Composable () -> Unit,
) {
    if (!visible) return
    val colors = FluentTheme.colors
    val dialogTokens = remember(colors.flyoutSurface, colors.flyoutBorder) {
        object : DialogTokens() {
            @Composable
            override fun cornerRadius(dialogInfo: DialogInfo): Dp = 8.dp

            @Composable
            override fun backgroundBrush(dialogInfo: DialogInfo): Brush = SolidColor(colors.flyoutSurface)

            @Composable
            override fun borderBrush(dialogInfo: DialogInfo): Brush = SolidColor(colors.flyoutBorder)

            @Composable
            override fun borderStrokeWidth(dialogInfo: DialogInfo): Dp = 1.dp
        }
    }
    MsDialog(
        onDismiss = onDismiss,
        dialogProperties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
        ),
        dialogTokens = dialogTokens,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .widthIn(max = 460.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FluentText(
                    text = title,
                    style = FluentTheme.typography.title,
                    color = colors.textPrimary,
                )
                content()
            }
            FluentDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.layerFill)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions()
            }
        }
    }
}

/**
 * Reusable single-song horizontal swipe container:
 * - Swipe right past threshold -> triggers `onSwipeRight` (default: 下一首播放)
 * - Swipe left past threshold -> triggers `onSwipeLeft` (default: 删除)
 */
@Composable
fun FluentSwipeSongRow(
    itemKey: Any,
    canSwipeRight: Boolean = true,
    rightLabel: String = "下一首播放",
    onSwipeRight: (() -> Unit)? = null,
    canSwipeLeft: Boolean = true,
    leftLabel: String = "删除",
    onSwipeLeft: (() -> Unit)? = null,
    enabled: Boolean = true,
    cornerRadius: Dp = FluentTheme.shapes.cardRadius,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = FluentTheme.colors
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val thresholdPx = with(density) { 72.dp.toPx() }
    val maxOffsetPx = with(density) { 104.dp.toPx() }
    val offsetX = remember(itemKey) { Animatable(0f) }
    var triggeredRightHaptic by remember(itemKey) { mutableStateOf(false) }
    var triggeredLeftHaptic by remember(itemKey) { mutableStateOf(false) }
    val latestRight by rememberUpdatedState(onSwipeRight)
    val latestLeft by rememberUpdatedState(onSwipeLeft)
    val allowRight = enabled && canSwipeRight && onSwipeRight != null
    val allowLeft = enabled && canSwipeLeft && onSwipeLeft != null
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape),
    ) {
        val dx = offsetX.value
        if (dx > 2f && allowRight) {
            val progress = (dx / thresholdPx).coerceIn(0f, 1f)
            val iconScale = 0.8f + 0.28f * progress
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(colors.accent.copy(alpha = 0.16f + 0.68f * progress), shape)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FluentIcon(
                        imageVector = FluentIcons.SkipNext,
                        contentDescription = null,
                        tint = if (progress >= 0.99f) colors.onAccent else colors.accent,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                    )
                    FluentText(
                        text = rightLabel,
                        style = FluentTheme.typography.caption,
                        color = if (progress >= 0.99f) colors.onAccent else colors.accent,
                        maxLines = 1,
                    )
                }
            }
        } else if (dx < -2f && allowLeft) {
            val progress = (-dx / thresholdPx).coerceIn(0f, 1f)
            val iconScale = 0.8f + 0.28f * progress
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(colors.danger.copy(alpha = 0.16f + 0.68f * progress), shape)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FluentText(
                        text = leftLabel,
                        style = FluentTheme.typography.caption,
                        color = if (progress >= 0.99f) Color.White else colors.danger,
                        maxLines = 1,
                    )
                    FluentIcon(
                        imageVector = FluentIcons.Close,
                        contentDescription = null,
                        tint = if (progress >= 0.99f) Color.White else colors.danger,
                        modifier = Modifier
                            .size(17.dp)
                            .graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .then(
                    if (allowRight || allowLeft) {
                        Modifier.pointerInput(itemKey, allowRight, allowLeft) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { change, dragAmount ->
                                    val target = offsetX.value + dragAmount
                                    if (target > 0f && !allowRight) return@detectHorizontalDragGestures
                                    if (target < 0f && !allowLeft) return@detectHorizontalDragGestures
                                    change.consume()
                                    val clamped = target.coerceIn(
                                        if (allowLeft) -maxOffsetPx else 0f,
                                        if (allowRight) maxOffsetPx else 0f,
                                    )
                                    if (clamped >= thresholdPx && !triggeredRightHaptic) {
                                        triggeredRightHaptic = true
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } else if (clamped < thresholdPx) {
                                        triggeredRightHaptic = false
                                    }
                                    if (clamped <= -thresholdPx && !triggeredLeftHaptic) {
                                        triggeredLeftHaptic = true
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } else if (clamped > -thresholdPx) {
                                        triggeredLeftHaptic = false
                                    }
                                    scope.launch { offsetX.snapTo(clamped) }
                                },
                                onDragEnd = {
                                    val finalDx = offsetX.value
                                    triggeredRightHaptic = false
                                    triggeredLeftHaptic = false
                                    scope.launch {
                                        when {
                                            allowRight && finalDx >= thresholdPx -> {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                offsetX.animateTo(0f, tween(200, easing = FluentEasing.Standard))
                                                latestRight?.invoke()
                                            }
                                            allowLeft && finalDx <= -thresholdPx -> {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                offsetX.animateTo(0f, tween(200, easing = FluentEasing.Standard))
                                                latestLeft?.invoke()
                                            }
                                            else -> {
                                                offsetX.animateTo(0f, tween(180, easing = FluentEasing.Standard))
                                            }
                                        }
                                    }
                                },
                                onDragCancel = {
                                    triggeredRightHaptic = false
                                    triggeredLeftHaptic = false
                                    scope.launch { offsetX.animateTo(0f, tween(180, easing = FluentEasing.Standard)) }
                                },
                            )
                        }
                    } else Modifier,
                ),
        ) {
            content()
        }
    }
}
