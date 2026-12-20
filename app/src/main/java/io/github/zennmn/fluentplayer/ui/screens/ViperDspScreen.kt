package io.github.zennmn.fluentplayer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.github.zennmn.fluentplayer.core.dsp.VIPER_EQ_LABELS
import io.github.zennmn.fluentplayer.core.dsp.ViperBassMode
import io.github.zennmn.fluentplayer.core.dsp.ViperClarityMode
import io.github.zennmn.fluentplayer.core.dsp.ViperCureLevel
import io.github.zennmn.fluentplayer.core.dsp.ViperDspConfig
import io.github.zennmn.fluentplayer.core.dsp.ViperDspPreset
import io.github.zennmn.fluentplayer.core.dsp.ViperPresets
import io.github.zennmn.fluentplayer.ui.components.FluentBadge
import io.github.zennmn.fluentplayer.ui.components.FluentCard
import io.github.zennmn.fluentplayer.ui.components.FluentDivider
import io.github.zennmn.fluentplayer.ui.components.FluentPivotTabs
import io.github.zennmn.fluentplayer.ui.components.FluentSlider
import io.github.zennmn.fluentplayer.ui.components.FluentStandardButton
import io.github.zennmn.fluentplayer.ui.components.FluentText
import io.github.zennmn.fluentplayer.ui.components.FluentToggleSwitch
import io.github.zennmn.fluentplayer.ui.components.LocalMotionCurvePreset
import io.github.zennmn.fluentplayer.ui.components.profile
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import java.util.Locale

/**
 * Fluent 2 styled ViPER4Android DSP console embedded inside Settings -> 调音 and quick sheet.
 */
@Composable
fun ViperDspContent(
    config: ViperDspConfig,
    onUpdateConfig: ((ViperDspConfig) -> ViperDspConfig) -> Unit,
    onApplyPreset: (ViperDspPreset) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FluentTheme.colors
    val motionProfile = LocalMotionCurvePreset.current.profile()
    val activeCount = config.activeModuleCount()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Master power + status + presets
        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FluentText(
                                text = "ViPER4Android 总开关",
                                style = FluentTheme.typography.bodyStrong,
                                color = colors.textPrimary,
                            )
                            FluentBadge(
                                text = if (config.masterEnabled) "已启用 · $activeCount 项" else "直通",
                                containerColor = if (config.masterEnabled) colors.accentContainer else colors.controlFill,
                                contentColor = if (config.masterEnabled) colors.accent else colors.textSecondary,
                            )
                        }
                        FluentText(
                            text = "基于 Media3 PCM 实时 DSP 管线（切换即时生效，无卡顿）",
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                        )
                    }
                    FluentToggleSwitch(
                        checked = config.masterEnabled,
                        onCheckedChange = { enabled -> onUpdateConfig { it.copy(masterEnabled = enabled) } },
                    )
                }
                FluentDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FluentText(
                            text = "调音预设",
                            style = FluentTheme.typography.bodyStrong,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        FluentStandardButton(
                            onClick = onReset,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            FluentText(
                                text = "重置平坦",
                                style = FluentTheme.typography.badge,
                                color = colors.textPrimary,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ViperPresets.forEach { preset ->
                            val selected = config.presetName == preset.name
                            val shape = RoundedCornerShape(FluentTheme.shapes.controlRadius)
                            Box(
                                modifier = Modifier
                                    .clip(shape)
                                    .background(if (selected) colors.accentContainer else colors.controlFill)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) colors.accent else colors.controlStroke,
                                        shape = shape,
                                    )
                                    .clickable { onApplyPreset(preset) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                FluentText(
                                    text = preset.name,
                                    style = if (selected) FluentTheme.typography.bodyStrong else FluentTheme.typography.caption,
                                    color = if (selected) colors.accent else colors.textPrimary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 10-band FIR/IIR Equalizer card with smooth response curve preview
        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ViperModuleHeader(
                    title = "10 段均衡器 (IIR EQ)",
                    subtitle = "31 Hz – 16 kHz，范围 ±12 dB",
                    checked = config.eqEnabled,
                    onCheckedChange = { on -> onUpdateConfig { it.copy(eqEnabled = on) } },
                )
                AnimatedVisibility(
                    visible = config.eqEnabled,
                    enter = expandVertically(tween(motionProfile.enterDurationMs, easing = motionProfile.enterSpatial)) +
                        fadeIn(tween(motionProfile.enterDurationMs, easing = motionProfile.enterOpacity)),
                    exit = shrinkVertically(tween(motionProfile.exitDurationMs, easing = motionProfile.exit)) +
                        fadeOut(tween(motionProfile.exitDurationMs, easing = motionProfile.exit)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ViperEqCurveCanvas(
                            bandsDb = config.eqBandsDb,
                            accentColor = colors.accent,
                            gridColor = colors.divider,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(86.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.layerFill)
                                .border(1.dp, colors.controlStroke, RoundedCornerShape(6.dp)),
                        )
                        config.eqBandsDb.forEachIndexed { idx, gainDb ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FluentText(
                                    text = VIPER_EQ_LABELS[idx].padEnd(3, ' '),
                                    style = FluentTheme.typography.badge,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(end = 2.dp),
                                )
                                FluentSlider(
                                    value = gainDb,
                                    valueRange = -12f..12f,
                                    onValueChange = { v ->
                                        onUpdateConfig { cfg ->
                                            val next = cfg.eqBandsDb.toMutableList()
                                            next[idx] = v
                                            cfg.copy(eqBandsDb = next, presetName = "自定义")
                                        }
                                    },
                                    onValueChangeFinished = { },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(24.dp),
                                )
                                FluentText(
                                    text = formatDb(gainDb),
                                    style = FluentTheme.typography.badge,
                                    color = if (kotlin.math.abs(gainDb) > 0.1f) colors.accent else colors.textTertiary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // ViPER Bass
        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ViperModuleHeader(
                    title = "ViPER 低音增强 (Bass)",
                    subtitle = "自然低音 / 纯低音+ / 超重低音动态低频补偿",
                    checked = config.bassEnabled,
                    onCheckedChange = { on -> onUpdateConfig { it.copy(bassEnabled = on, presetName = "自定义") } },
                )
                AnimatedVisibility(visible = config.bassEnabled) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val modes = ViperBassMode.entries
                        FluentPivotTabs(
                            tabs = modes.map { it.label },
                            selectedIndex = modes.indexOf(config.bassMode).coerceAtLeast(0),
                            onSelect = { i -> onUpdateConfig { it.copy(bassMode = modes[i], presetName = "自定义") } },
                        )
                        ViperSliderRow(
                            label = "低音截止频率",
                            valueText = "${config.bassFreqHz} Hz",
                            value = config.bassFreqHz.toFloat(),
                            range = 40f..100f,
                            onChange = { v -> onUpdateConfig { it.copy(bassFreqHz = v.toInt(), presetName = "自定义") } },
                        )
                        ViperSliderRow(
                            label = "低音增益",
                            valueText = formatDb(config.bassGainDb),
                            value = config.bassGainDb,
                            range = 0f..18f,
                            onChange = { v -> onUpdateConfig { it.copy(bassGainDb = v, presetName = "自定义") } },
                        )
                    }
                }
            }
        }

        // ViPER Clarity
        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ViperModuleHeader(
                    title = "ViPER 清晰度 (Clarity)",
                    subtitle = "自然 / 臭氧+ / XHiFi 高频解析与通透感",
                    checked = config.clarityEnabled,
                    onCheckedChange = { on -> onUpdateConfig { it.copy(clarityEnabled = on, presetName = "自定义") } },
                )
                AnimatedVisibility(visible = config.clarityEnabled) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val modes = ViperClarityMode.entries
                        FluentPivotTabs(
                            tabs = modes.map { it.label },
                            selectedIndex = modes.indexOf(config.clarityMode).coerceAtLeast(0),
                            onSelect = { i -> onUpdateConfig { it.copy(clarityMode = modes[i], presetName = "自定义") } },
                        )
                        ViperSliderRow(
                            label = "清晰度增强",
                            valueText = formatDb(config.clarityGainDb),
                            value = config.clarityGainDb,
                            range = 0f..14f,
                            onChange = { v -> onUpdateConfig { it.copy(clarityGainDb = v, presetName = "自定义") } },
                        )
                    }
                }
            }
        }

        // Surround & Haas Differential Surround
        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ViperModuleHeader(
                    title = "声场环绕 (Field Surround)",
                    subtitle = "M/S 立体声场扩展与人声结像调节",
                    checked = config.surroundEnabled,
                    onCheckedChange = { on -> onUpdateConfig { it.copy(surroundEnabled = on, presetName = "自定义") } },
                )
                AnimatedVisibility(visible = config.surroundEnabled) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ViperSliderRow(
                            label = "声场宽度",
                            valueText = "${(config.fieldStrength * 100).toInt()}%",
                            value = config.fieldStrength,
                            range = 0f..1f,
                            onChange = { v -> onUpdateConfig { it.copy(fieldStrength = v, presetName = "自定义") } },
                        )
                        ViperSliderRow(
                            label = "中置人声",
                            valueText = "${(config.midImage * 100).toInt()}%",
                            value = config.midImage,
                            range = 0f..1f,
                            onChange = { v -> onUpdateConfig { it.copy(midImage = v, presetName = "自定义") } },
                        )
                    }
                }
                FluentDivider()
                ViperModuleHeader(
                    title = "差分环绕 (Differential Surround)",
                    subtitle = "Haas 微延迟打造耳机纵深感",
                    checked = config.diffSurroundEnabled,
                    onCheckedChange = { on -> onUpdateConfig { it.copy(diffSurroundEnabled = on, presetName = "自定义") } },
                )
                AnimatedVisibility(visible = config.diffSurroundEnabled) {
                    Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
                        ViperSliderRow(
                            label = "延迟时间",
                            valueText = String.format(Locale.US, "%.1f ms", config.diffDelayMs),
                            value = config.diffDelayMs,
                            range = 1f..20f,
                            onChange = { v -> onUpdateConfig { it.copy(diffDelayMs = v, presetName = "自定义") } },
                        )
                    }
                }
            }
        }

        // Tube 6N1J & Reverb
        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ViperModuleHeader(
                    title = "电子管模拟 (Tube 6N1J)",
                    subtitle = "偶次谐波温暖胆味软饱和",
                    checked = config.tubeEnabled,
                    onCheckedChange = { on -> onUpdateConfig { it.copy(tubeEnabled = on, presetName = "自定义") } },
                )
                AnimatedVisibility(visible = config.tubeEnabled) {
                    Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) {
                        ViperSliderRow(
                            label = "电子管暖度",
                            valueText = "${(config.tubeWarmth * 100).toInt()}%",
                            value = config.tubeWarmth,
                            range = 0f..1f,
                            onChange = { v -> onUpdateConfig { it.copy(tubeWarmth = v, presetName = "自定义") } },
                        )
                    }
                }
                FluentDivider()
                ViperModuleHeader(
                    title = "混响空间 (Reverberation)",
                    subtitle = "立体声 Schroeder 梳状/全通厅堂混响",
                    checked = config.reverbEnabled,
                    onCheckedChange = { on -> onUpdateConfig { it.copy(reverbEnabled = on, presetName = "自定义") } },
                )
                AnimatedVisibility(visible = config.reverbEnabled) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ViperSliderRow(
                            label = "房间大小",
                            valueText = "${(config.reverbRoomSize * 100).toInt()}%",
                            value = config.reverbRoomSize,
                            range = 0f..1f,
                            onChange = { v -> onUpdateConfig { it.copy(reverbRoomSize = v, presetName = "自定义") } },
                        )
                        ViperSliderRow(
                            label = "高频阻尼",
                            valueText = "${(config.reverbDamping * 100).toInt()}%",
                            value = config.reverbDamping,
                            range = 0f..1f,
                            onChange = { v -> onUpdateConfig { it.copy(reverbDamping = v, presetName = "自定义") } },
                        )
                        ViperSliderRow(
                            label = "干湿比",
                            valueText = "${(config.reverbWet * 100).toInt()}%",
                            value = config.reverbWet,
                            range = 0f..0.8f,
                            onChange = { v -> onUpdateConfig { it.copy(reverbWet = v, presetName = "自定义") } },
                        )
                    }
                }
            }
        }

        // Cure Tech+, AGC, Output Gain, Pan & Limiter
        FluentCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ViperModuleHeader(
                    title = "听觉保护 (Cure Tech+)",
                    subtitle = "互馈混音与中高频柔化，降低久听疲劳",
                    checked = config.cureEnabled,
                    onCheckedChange = { on -> onUpdateConfig { it.copy(cureEnabled = on, presetName = "自定义") } },
                )
                AnimatedVisibility(visible = config.cureEnabled) {
                    Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) {
                        val levels = ViperCureLevel.entries
                        FluentPivotTabs(
                            tabs = levels.map { it.label },
                            selectedIndex = levels.indexOf(config.cureLevel).coerceAtLeast(0),
                            onSelect = { i -> onUpdateConfig { it.copy(cureLevel = levels[i], presetName = "自定义") } },
                        )
                    }
                }
                FluentDivider()
                ViperModuleHeader(
                    title = "回放增益控制 (AGC)",
                    subtitle = "动态拉平不同曲目的响度差异",
                    checked = config.agcEnabled,
                    onCheckedChange = { on -> onUpdateConfig { it.copy(agcEnabled = on, presetName = "自定义") } },
                )
                AnimatedVisibility(visible = config.agcEnabled) {
                    Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) {
                        ViperSliderRow(
                            label = "目标响度",
                            valueText = formatDb(config.agcTargetDb),
                            value = config.agcTargetDb,
                            range = -6f..0f,
                            onChange = { v -> onUpdateConfig { it.copy(agcTargetDb = v, presetName = "自定义") } },
                        )
                    }
                }
                FluentDivider()
                ViperModuleHeader(
                    title = "FET 软限幅器 (Limiter)",
                    subtitle = "防止重低音与高增益叠加引发破音削波",
                    checked = config.limiterEnabled,
                    onCheckedChange = { on -> onUpdateConfig { it.copy(limiterEnabled = on) } },
                )
                FluentDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ViperSliderRow(
                        label = "总输出增益",
                        valueText = formatDb(config.outputGainDb),
                        value = config.outputGainDb,
                        range = -12f..6f,
                        onChange = { v -> onUpdateConfig { it.copy(outputGainDb = v) } },
                    )
                    val panLabel = when {
                        config.channelPan < -0.05f -> "左 ${(-config.channelPan * 100).toInt()}%"
                        config.channelPan > 0.05f -> "右 ${(config.channelPan * 100).toInt()}%"
                        else -> "居中"
                    }
                    ViperSliderRow(
                        label = "左右声道平衡",
                        valueText = panLabel,
                        value = config.channelPan,
                        range = -1f..1f,
                        onChange = { v -> onUpdateConfig { it.copy(channelPan = v) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun ViperModuleHeader(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = FluentTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FluentText(
                text = title,
                style = FluentTheme.typography.bodyStrong,
                color = colors.textPrimary,
            )
            FluentText(
                text = subtitle,
                style = FluentTheme.typography.caption,
                color = colors.textSecondary,
            )
        }
        FluentToggleSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ViperSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    val colors = FluentTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FluentText(
                text = label,
                style = FluentTheme.typography.caption,
                color = colors.textSecondary,
            )
            FluentText(
                text = valueText,
                style = FluentTheme.typography.badge,
                color = colors.accent,
            )
        }
        FluentSlider(
            value = value.coerceIn(range.start, range.endInclusive),
            valueRange = range,
            onValueChange = onChange,
            onValueChangeFinished = {},
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
        )
    }
}

@Composable
private fun ViperEqCurveCanvas(
    bandsDb: List<Float>,
    accentColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val midY = size.height / 2f
        val padX = 12.dp.toPx()
        val padY = 10.dp.toPx()
        val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)

        drawLine(
            color = gridColor,
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.dp.toPx(),
        )
        drawLine(
            color = gridColor.copy(alpha = 0.5f),
            start = Offset(0f, padY + usableH * 0.25f),
            end = Offset(size.width, padY + usableH * 0.25f),
            strokeWidth = 0.8.dp.toPx(),
        )
        drawLine(
            color = gridColor.copy(alpha = 0.5f),
            start = Offset(0f, padY + usableH * 0.75f),
            end = Offset(size.width, padY + usableH * 0.75f),
            strokeWidth = 0.8.dp.toPx(),
        )

        val points = List(10) { idx ->
            val db = bandsDb.getOrElse(idx) { 0f }.coerceIn(-12f, 12f)
            val x = padX + usableW * (idx / 9f)
            val y = midY - (db / 12f) * (usableH * 0.48f)
            Offset(x, y)
        }

        val curvePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }
        val fillPath = Path().apply {
            addPath(curvePath)
            lineTo(points.last().x, midY)
            lineTo(points.first().x, midY)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accentColor.copy(alpha = 0.28f), accentColor.copy(alpha = 0.04f)),
            ),
        )
        drawPath(
            path = curvePath,
            color = accentColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        for (pt in points) {
            drawCircle(color = accentColor, radius = 3.dp.toPx(), center = pt)
        }
    }
}

private fun formatDb(db: Float): String =
    String.format(Locale.US, "%+.1f dB", if (kotlin.math.abs(db) < 0.05f) 0f else db)
