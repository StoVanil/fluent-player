package io.github.zennmn.fluentplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.zennmn.fluentplayer.core.update.AppUpdateState
import io.github.zennmn.fluentplayer.core.update.UpdateStatus
import io.github.zennmn.fluentplayer.formatFileSize
import io.github.zennmn.fluentplayer.ui.theme.FluentTheme
import java.util.Locale

@Composable
fun FluentUpdateDialog(
    state: AppUpdateState,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: () -> Unit,
    onSkipVersion: (String) -> Unit,
    onOpenInBrowser: (String) -> Unit,
) {
    val release = state.latestRelease
    val colors = FluentTheme.colors
    val title = when (state.status) {
        UpdateStatus.DOWNLOADING -> "正在下载更新"
        UpdateStatus.READY_TO_INSTALL -> "更新已就绪"
        UpdateStatus.ERROR -> "更新失败"
        else -> "发现新版本"
    }

    FluentDialog(
        visible = state.showUpdateDialog && (release != null || state.status == UpdateStatus.ERROR),
        onDismiss = {
            if (state.status != UpdateStatus.DOWNLOADING) onDismiss()
        },
        title = title,
        content = {
            if (release != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FluentBadge(
                        text = "v${state.currentVersionName} → v${release.versionName}",
                        containerColor = colors.accentContainer,
                        contentColor = colors.accent,
                    )
                    if (release.isPrerelease) {
                        FluentBadge(
                            text = "预发布",
                            containerColor = colors.controlFill,
                            contentColor = colors.textSecondary,
                        )
                    }
                    if (release.publishedAt.length >= 10) {
                        FluentText(
                            text = release.publishedAt.take(10),
                            style = FluentTheme.typography.badge,
                            color = colors.textTertiary,
                        )
                    }
                }

                FluentText(
                    text = release.releaseName,
                    style = FluentTheme.typography.bodyStrong,
                    color = colors.textPrimary,
                )

                val metaParts = buildList {
                    if (!release.apkName.isNullOrBlank()) add(release.apkName)
                    if (release.apkSizeBytes > 0L) add(formatFileSize(release.apkSizeBytes))
                }
                if (metaParts.isNotEmpty()) {
                    FluentText(
                        text = metaParts.joinToString(" · "),
                        style = FluentTheme.typography.caption,
                        color = colors.textSecondary,
                    )
                }

                val notes = release.body.trim().ifBlank { "本次发布未附带更新说明。" }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp, max = 220.dp)
                        .clip(RoundedCornerShape(FluentTheme.shapes.controlRadius))
                        .background(colors.controlFill)
                        .border(1.dp, colors.controlStroke, RoundedCornerShape(FluentTheme.shapes.controlRadius))
                        .padding(10.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        FluentText(
                            text = notes,
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                        )
                    }
                }
            }

            if (state.status == UpdateStatus.DOWNLOADING) {
                val pct = (state.downloadProgress * 100f).coerceIn(0f, 100f)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(colors.textPrimary.copy(alpha = 0.12f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(state.downloadProgress.coerceIn(0.02f, 1f))
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.accent),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val sizeText = if (state.totalBytes > 0L) {
                            "${formatFileSize(state.downloadedBytes)} / ${formatFileSize(state.totalBytes)}"
                        } else {
                            formatFileSize(state.downloadedBytes)
                        }
                        FluentText(
                            text = sizeText,
                            style = FluentTheme.typography.badge,
                            color = colors.textSecondary,
                        )
                        FluentText(
                            text = String.format(Locale.US, "%.0f%%", pct),
                            style = FluentTheme.typography.badge,
                            color = colors.accent,
                        )
                    }
                }
            }

            if (state.status == UpdateStatus.ERROR && !state.errorMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FluentTheme.shapes.controlRadius))
                        .background(colors.danger.copy(alpha = 0.12f))
                        .border(1.dp, colors.danger.copy(alpha = 0.35f), RoundedCornerShape(FluentTheme.shapes.controlRadius))
                        .padding(10.dp),
                ) {
                    FluentText(
                        text = state.errorMessage,
                        style = FluentTheme.typography.caption,
                        color = colors.danger,
                    )
                }
            }
        },
        actions = {
            val browserUrl = release?.apkDownloadUrl?.takeIf { it.isNotBlank() }
                ?: release?.htmlUrl?.takeIf { it.isNotBlank() }
                ?: "https://github.com/${state.githubRepo}/releases"

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (state.status) {
                    UpdateStatus.DOWNLOADING -> {
                        FluentStandardButton(
                            onClick = onCancelDownload,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                        ) {
                            FluentText(
                                text = "取消下载",
                                style = FluentTheme.typography.bodyStrong,
                                color = colors.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    UpdateStatus.READY_TO_INSTALL -> {
                        FluentAccentButton(
                            onClick = onInstall,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            FluentText(
                                text = "立即安装",
                                style = FluentTheme.typography.bodyStrong,
                                color = colors.onAccent,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        FluentStandardButton(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            FluentText(
                                text = "稍后",
                                style = FluentTheme.typography.caption,
                                color = colors.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    UpdateStatus.ERROR -> {
                        FluentAccentButton(
                            onClick = onDownload,
                            enabled = !release?.apkDownloadUrl.isNullOrBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            FluentText(
                                text = "重试",
                                style = FluentTheme.typography.bodyStrong,
                                color = colors.onAccent,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        FluentStandardButton(
                            onClick = { onOpenInBrowser(browserUrl) },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            FluentText(
                                text = "浏览器下载",
                                style = FluentTheme.typography.caption,
                                color = colors.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    else -> {
                        FluentAccentButton(
                            onClick = onDownload,
                            enabled = !release?.apkDownloadUrl.isNullOrBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            FluentText(
                                text = if (!release?.apkDownloadUrl.isNullOrBlank()) "下载更新" else "暂无安装包",
                                style = FluentTheme.typography.bodyStrong,
                                color = colors.onAccent,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (release != null) {
                                FluentStandardButton(
                                    onClick = { onSkipVersion(release.tagName) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                ) {
                                    FluentText(
                                        text = "忽略此版",
                                        style = FluentTheme.typography.caption,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            FluentStandardButton(
                                onClick = { onOpenInBrowser(browserUrl) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                FluentText(
                                    text = "浏览器打开",
                                    style = FluentTheme.typography.caption,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
fun FluentSignatureMismatchDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    onExportBackup: () -> Unit,
    onShareBackup: () -> Unit,
) {
    val colors = FluentTheme.colors
    FluentDialog(
        visible = visible,
        onDismiss = onDismiss,
        title = "检测到签名变更",
        content = {
            FluentText(
                text = "待安装的新版本使用了新的正式签名证书，与当前已安装版本不一致，系统无法直接覆盖安装。",
                style = FluentTheme.typography.body,
                color = colors.textPrimary,
            )
            FluentText(
                text = "需卸载重装，请先导出数据（含登录态、本地收藏、收听统计、播放队列与已下载歌曲副本）。新版本安装后首次启动可一键导入恢复。",
                style = FluentTheme.typography.caption,
                color = colors.textSecondary,
            )
        },
        actions = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FluentAccentButton(
                    onClick = {
                        onDismiss()
                        onExportBackup()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    FluentText(
                        text = "导出迁移备份（zip）",
                        style = FluentTheme.typography.bodyStrong,
                        color = colors.onAccent,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FluentStandardButton(
                        onClick = {
                            onDismiss()
                            onShareBackup()
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        FluentText(
                            text = "分享备份",
                            style = FluentTheme.typography.caption,
                            color = colors.textPrimary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    FluentStandardButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        FluentText(
                            text = "稍后处理",
                            style = FluentTheme.typography.caption,
                            color = colors.textSecondary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        },
    )
}

@Composable
fun FluentFirstLaunchMigrationDialog(
    visible: Boolean,
    onImportBackup: () -> Unit,
    onSkip: () -> Unit,
) {
    val colors = FluentTheme.colors
    FluentDialog(
        visible = visible,
        onDismiss = onSkip,
        title = "导入旧版数据",
        content = {
            FluentText(
                text = "如果你是从旧版（Debug 签名）卸载重装，可选择之前导出的迁移备份 zip，一键恢复登录态、本地歌单、收听统计、播放队列与已下载歌曲。",
                style = FluentTheme.typography.body,
                color = colors.textPrimary,
            )
        },
        actions = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FluentStandardButton(
                    onClick = onSkip,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    FluentText(
                        text = "全新开始",
                        style = FluentTheme.typography.caption,
                        color = colors.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                FluentAccentButton(
                    onClick = onImportBackup,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    FluentText(
                        text = "导入备份",
                        style = FluentTheme.typography.bodyStrong,
                        color = colors.onAccent,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        },
    )
}
