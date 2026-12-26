package io.github.zennmn.fluentplayer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.zennmn.fluentplayer.PlayerUiState
import io.github.zennmn.fluentplayer.PlayerViewModel
import io.github.zennmn.fluentplayer.ui.screens.ViperDspContent
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import io.github.zennmn.lyrickt.LyricBlendMode
import java.util.Locale

@Composable
fun FluentLyricTuningSheet(
    visible: Boolean,
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
) {
    val colors = FluentTheme.colors
    FluentBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "歌词外观与偏移调节",
        subtitle = "单击切页 · 双击歌词跳转 · 长按复制歌词",
        headerAction = {
            FluentStandardButton(
                onClick = { viewModel.resetLyricAppearance() },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
            ) {
                FluentText(
                    text = "重置",
                    style = FluentTheme.typography.badge,
                    color = colors.textPrimary,
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetTuningSlider(
                label = "主歌词字号偏移",
                valueText = String.format(Locale.US, "%+.1f sp", state.lyricFontSizeOffsetSp),
                value = state.lyricFontSizeOffsetSp,
                range = -6f..12f,
                onChange = { viewModel.setLyricFontSizeOffsetSp(it) },
            )
            SheetTuningSlider(
                label = "歌词行间距偏移",
                valueText = String.format(Locale.US, "%+.1f dp", state.lyricLineSpacingOffsetDp),
                value = state.lyricLineSpacingOffsetDp,
                range = -8f..16f,
                onChange = { viewModel.setLyricLineSpacingOffsetDp(it) },
            )
            SheetTuningSlider(
                label = "焦点行纵向位置",
                valueText = "${(state.lyricFocusCenterRatio * 100).toInt()}%",
                value = state.lyricFocusCenterRatio,
                range = 0.25f..0.60f,
                onChange = { viewModel.setLyricFocusCenterRatio(it) },
            )
            SheetTuningSlider(
                label = "景深模糊强度偏移",
                valueText = "${state.lyricBlurOffsetPx} px",
                value = state.lyricBlurOffsetPx.toFloat(),
                range = -3f..6f,
                onChange = { viewModel.setLyricBlurOffsetPx(it.toInt()) },
            )
            SheetTuningSlider(
                label = "歌词时间轴偏移",
                valueText = String.format(Locale.US, "%+.2f s", state.lyricOffsetMs / 1000.0),
                value = state.lyricOffsetMs.toFloat(),
                range = -3_000f..3_000f,
                onChange = { viewModel.setLyricOffsetMs((it / 50f).toLong() * 50L) },
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FluentText(
                    text = "歌词混色（参考 MeiloX）",
                    style = FluentTheme.typography.bodyStrong,
                    color = colors.textPrimary,
                )
                val modes = LyricBlendMode.entries
                FluentPivotTabs(
                    tabs = listOf("关闭", "叠加", "滤色", "封面色"),
                    selectedIndex = modes.indexOf(state.lyricBlendMode).coerceAtLeast(0),
                    onSelect = { viewModel.setLyricBlendMode(modes[it]) },
                )
                FluentText(
                    text = state.lyricBlendMode.desc,
                    style = FluentTheme.typography.badge,
                    color = colors.textSecondary,
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SheetTuningSlider(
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
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FluentText(
                text = label,
                style = FluentTheme.typography.bodyStrong,
                color = colors.textPrimary,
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
                .height(26.dp),
        )
    }
}

@Composable
fun FluentViperDspSheet(
    visible: Boolean,
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
) {
    FluentBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "ViPER4Android 调音",
        subtitle = if (state.viperConfig.masterEnabled) {
            "当前预设：${state.viperConfig.presetName} · ${state.viperConfig.activeModuleCount()} 项生效"
        } else "直通模式（开启总开关即可实时生效）",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            ViperDspContent(
                config = state.viperConfig,
                onUpdateConfig = { viewModel.updateViperConfig(it) },
                onApplyPreset = { viewModel.applyViperPreset(it) },
                onReset = { viewModel.resetViperConfig() },
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}


@Composable
fun FluentAudioQualitySheet(
    visible: Boolean,
    state: PlayerUiState,
    onSelectQuality: (io.github.zennmn.fluentplayer.core.ncm.NcmAudioQuality) -> Unit,
    onOpenViper: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FluentTheme.colors
    val track = state.queue.currentTrack
    val isNcm = track?.ncmSongId != null
    val meta = track?.metadata

    FluentBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = "音质快速切换",
        subtitle = if (isNcm) "切换后立即热重载当前网易云曲目并保持播放进度" else "本地音频流详细信息",
        icon = io.github.zennmn.fluentplayer.ui.theme.FluentIcons.Equalizer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isNcm) {
                val descriptions = mapOf(
                    io.github.zennmn.fluentplayer.core.ncm.NcmAudioQuality.STANDARD to "约 128 kbps · 省流量流畅播放",
                    io.github.zennmn.fluentplayer.core.ncm.NcmAudioQuality.HIGHER to "约 192 kbps · 均衡清晰",
                    io.github.zennmn.fluentplayer.core.ncm.NcmAudioQuality.EXHIGH to "约 320 kbps · 极高 MP3 / AAC",
                    io.github.zennmn.fluentplayer.core.ncm.NcmAudioQuality.LOSSLESS to "FLAC 无损 · 需要会员权限",
                    io.github.zennmn.fluentplayer.core.ncm.NcmAudioQuality.HIRES to "Hi-Res 高解析度（最高 24bit/192kHz）",
                )
                io.github.zennmn.fluentplayer.core.ncm.NcmAudioQuality.entries.forEach { q ->
                    val selected = q == state.ncmAudioQuality
                    FluentSettingsCard(
                        title = q.label,
                        description = descriptions[q].orEmpty(),
                        leadingIcon = io.github.zennmn.fluentplayer.ui.theme.FluentIcons.MusicNote,
                        onClick = {
                            onSelectQuality(q)
                            onDismiss()
                        },
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (q.ordinal >= io.github.zennmn.fluentplayer.core.ncm.NcmAudioQuality.LOSSLESS.ordinal) {
                                    FluentBadge(
                                        text = "VIP",
                                        containerColor = colors.infoBarWarningBg,
                                        contentColor = colors.infoBarWarningIcon,
                                    )
                                }
                                if (selected) {
                                    FluentBadge(text = "当前")
                                }
                            }
                        },
                    )
                }
            } else {
                val items = listOfNotNull(
                    meta?.containerFormat?.takeIf { it.isNotBlank() }?.let { "封装格式" to it },
                    meta?.sampleRateHz?.takeIf { it > 0 }?.let { "采样率" to "${it / 1000.0} kHz".replace(".0 ", " ") },
                    meta?.bitDepth?.takeIf { it > 0 }?.let { "位深" to "$it bit" },
                    meta?.bitrateBps?.takeIf { it > 0 }?.let { "码率" to "${it / 1000} kbps" },
                    meta?.channelCount?.takeIf { it > 0 }?.let { "声道数" to "$it ch" },
                )
                if (items.isEmpty()) {
                    FluentSettingsCard(
                        title = "本地音频",
                        description = "暂无详细流参数信息",
                        leadingIcon = io.github.zennmn.fluentplayer.ui.theme.FluentIcons.Info,
                    )
                } else {
                    items.forEach { (k, v) ->
                        FluentSettingsCard(
                            title = k,
                            description = v,
                            leadingIcon = io.github.zennmn.fluentplayer.ui.theme.FluentIcons.Equalizer,
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            FluentStandardButton(
                onClick = {
                    onDismiss()
                    onOpenViper()
                },
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 10.dp),
            ) {
                FluentText("打开 ViPER4Android 调音台", style = FluentTheme.typography.bodyStrong, color = colors.textPrimary)
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
