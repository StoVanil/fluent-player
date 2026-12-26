package io.github.zennmn.fluentplayer.exporter

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import kotlinx.coroutines.launch
import java.io.File

class ExporterActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            FluentExporterScreen()
        }
    }
}

private data class ExporterPalette(
    val isDark: Boolean,
    val micaBase: Color,
    val cardFill: Color,
    val cardStroke: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val infoBg: Color,
    val infoBorder: Color,
    val successBg: Color,
    val successText: Color,
    val warningBg: Color,
    val warningText: Color,
)

@Composable
private fun rememberExporterPalette(): ExporterPalette {
    val isDark = isSystemInDarkTheme()
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? ComponentActivity)?.window ?: return@SideEffect
            val ctrl = WindowCompat.getInsetsController(window, view)
            ctrl.isAppearanceLightStatusBars = !isDark
            ctrl.isAppearanceLightNavigationBars = !isDark
        }
    }
    return remember(isDark) {
        if (isDark) {
            ExporterPalette(
                isDark = true,
                micaBase = Color(0xFF1F2024),
                cardFill = Color(0xFF2B2C32),
                cardStroke = Color(0x18FFFFFF),
                divider = Color(0x18FFFFFF),
                textPrimary = Color(0xFFF5F6F8),
                textSecondary = Color(0xFFC2C6CE),
                textTertiary = Color(0xFF8C919B),
                accent = Color(0xFF60CDFF),
                onAccent = Color(0xFF0A1926),
                accentContainer = Color(0x2E60CDFF),
                infoBg = Color(0xFF2A261B),
                infoBorder = Color(0x33FCE100),
                successBg = Color(0x26107C41),
                successText = Color(0xFF6CCB5F),
                warningBg = Color(0x33FCE100),
                warningText = Color(0xFFFCE100),
            )
        } else {
            ExporterPalette(
                isDark = false,
                micaBase = Color(0xFFF3F4F7),
                cardFill = Color(0xFFFFFFFF),
                cardStroke = Color(0x14000000),
                divider = Color(0x12000000),
                textPrimary = Color(0xFF1A1C20),
                textSecondary = Color(0xFF565B64),
                textTertiary = Color(0xFF848A94),
                accent = Color(0xFF0067C0),
                onAccent = Color(0xFFFFFFFF),
                accentContainer = Color(0x1A0067C0),
                infoBg = Color(0xFFFFF4CE),
                infoBorder = Color(0x269D5D00),
                successBg = Color(0x1A0F7B0F),
                successText = Color(0xFF0F7B0F),
                warningBg = Color(0xFFFFF4CE),
                warningText = Color(0xFF9D5D00),
            )
        }
    }
}

@Composable
private fun FluentExporterScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val p = rememberExporterPalette()

    var inventory by remember { mutableStateOf<ExportInventory?>(null) }
    var includeAudio by remember { mutableStateOf(true) }
    var isBusy by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("正在扫描旧版数据…") }
    var lastResult by remember { mutableStateOf<ExportResultSummary?>(null) }
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val src = pendingSaveFile
        if (uri == null || src == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            statusText = "正在写入备份文件…"
            val res = LegacyDataExportEngine.copyToUri(context, src, uri)
            isBusy = false
            res.onSuccess {
                statusText = "备份已保存，请卸载旧版后安装新包名 FluentLyric 并一键导入"
                Toast.makeText(context, "导出成功！", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                statusText = "保存失败：${err.message ?: "未知错误"}"
                Toast.makeText(context, statusText, Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        val inv = LegacyDataExportEngine.scanInventory(context)
        inventory = inv
        val presentCount = inv.items.count { it.present }
        statusText = "扫描完成：共发现 $presentCount 项可迁移数据"
    }

    val runExport: (shareAfter: Boolean) -> Unit = { shareAfter ->
        scope.launch {
            isBusy = true
            val res = LegacyDataExportEngine.exportBackupZip(
                context = context,
                includeAudioFiles = includeAudio,
                onProgress = { msg -> statusText = msg },
            )
            isBusy = false
            res.onSuccess { summary ->
                lastResult = summary
                pendingSaveFile = summary.file
                statusText = "打包完成：${summary.entryCount} 个条目，大小 ${LegacyDataExportEngine.formatBytes(summary.zipSizeBytes)}"
                if (shareAfter) {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        summary.file,
                    )
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/zip"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "分享 FluentLyric 迁移备份"))
                } else {
                    saveLauncher.launch(summary.file.name)
                }
            }.onFailure { err ->
                statusText = "导出失败：${err.message ?: "未知错误"}"
                Toast.makeText(context, statusText, Toast.LENGTH_LONG).show()
            }
        }
    }

    // Authentic WinUI 3 Mica backdrop
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.micaBase)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(p.accent.copy(alpha = if (p.isDark) 0.16f else 0.09f), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.08f),
                        radius = size.maxDimension * 0.72f,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(p.accent.copy(alpha = if (p.isDark) 0.08f else 0.05f), Color.Transparent),
                        center = Offset(size.width * 0.90f, size.height * 0.90f),
                        radius = size.maxDimension * 0.65f,
                    ),
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // WinUI 3 breadcrumb + title
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(p.accentContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText("FL", style = TextStyle(color = p.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp))
                }
                BasicText(
                    "FluentLyric > 数据迁移导出工具",
                    style = TextStyle(color = p.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(p.accentContainer)
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    BasicText("旧包名覆盖版", style = TextStyle(color = p.accent, fontSize = 11.sp, fontWeight = FontWeight.Medium))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BasicText(
                    "数据打包导出",
                    style = TextStyle(color = p.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.SemiBold),
                )
                BasicText(
                    "包名 io.github.zennmn.fluentplayer → 迁移至 github.StoVanil.FluentLyric",
                    style = TextStyle(color = p.textSecondary, fontSize = 12.5.sp),
                )
            }

            // WinUI 3 InfoBar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(p.infoBg)
                    .border(1.dp, p.infoBorder, RoundedCornerShape(6.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BasicText(
                    "迁移步骤（三步完成，零数据丢失）",
                    style = TextStyle(color = p.warningText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                )
                BasicText(
                    "1. 直接覆盖安装本工具到旧版后，点击下方「一键导出备份 (.zip)」。\n" +
                        "2. 安装新版 FluentLyric（新包名可与本工具并存，先别急着删）。\n" +
                        "3. 在新版「设置 → 播放与存储 → 数据迁移备份」或首次启动弹窗导入该 zip，确认无误后再卸载本工具。",
                    style = TextStyle(color = p.textPrimary, fontSize = 12.2.sp, lineHeight = 18.sp),
                )
            }

            // Primary action card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(p.cardFill)
                    .border(1.dp, p.cardStroke, RoundedCornerShape(8.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isBusy) { includeAudio = !includeAudio },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        BasicText(
                            "包含离线下载歌曲",
                            style = TextStyle(color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                        )
                        val audioTip = inventory?.let {
                            if (it.audioFilesCount > 0) "共 ${it.audioFilesCount} 首 · ${LegacyDataExportEngine.formatBytes(it.audioTotalBytes)}"
                            else "当前未检测到离线音频文件"
                        } ?: "扫描中…"
                        BasicText(audioTip, style = TextStyle(color = p.textSecondary, fontSize = 12.sp))
                    }
                    WinUiToggle(checked = includeAudio, enabled = !isBusy, p = p) { includeAudio = it }
                }

                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(p.divider))

                BasicText(
                    statusText,
                    style = TextStyle(color = p.textSecondary, fontSize = 12.5.sp),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .weight(1.3f)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (isBusy) p.accent.copy(alpha = 0.5f) else p.accent)
                            .clickable(enabled = !isBusy) { runExport(false) }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            if (isBusy) "正在处理…" else "一键导出备份 (.zip)",
                            style = TextStyle(color = p.onAccent, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(5.dp))
                            .background(p.cardFill)
                            .border(1.dp, p.cardStroke, RoundedCornerShape(5.dp))
                            .clickable(enabled = !isBusy) { runExport(true) }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            "导出并分享",
                            style = TextStyle(color = p.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                        )
                    }
                }
            }

            // Last export result card
            val summary = lastResult
            if (summary != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(p.successBg)
                        .border(1.dp, p.successText.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
                        .padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    BasicText(
                        "备份包已就绪（v2 格式）",
                        style = TextStyle(color = p.successText, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                    )
                    BasicText(
                        "文件名：${summary.file.name}\n条目数：${summary.entryCount}（含音频 ${summary.audioFilesIncluded} 首）\n大小：${LegacyDataExportEngine.formatBytes(summary.zipSizeBytes)}",
                        style = TextStyle(color = p.textPrimary, fontSize = 12.2.sp, lineHeight = 18.sp),
                    )
                    Spacer(Modifier.height(2.dp))
                    BasicText(
                        "复制摘要信息",
                        style = TextStyle(color = p.accent, fontSize = 12.2.sp, fontWeight = FontWeight.Medium),
                        modifier = Modifier.clickable {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(
                                ClipData.newPlainText("FluentLyric Backup", "${summary.file.name} (${summary.zipSizeBytes} bytes, ${summary.entryCount} entries)"),
                            )
                            Toast.makeText(context, "已复制摘要", Toast.LENGTH_SHORT).show()
                        },
                    )
                }
            }

            // Inventory checklist
            BasicText(
                "检测到的数据清单",
                style = TextStyle(color = p.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(top = 4.dp, start = 2.dp),
            )

            val invItems = inventory?.items.orEmpty()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(p.cardFill)
                    .border(1.dp, p.cardStroke, RoundedCornerShape(8.dp)),
            ) {
                invItems.forEachIndexed { idx, item ->
                    if (idx > 0) {
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(p.divider))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (item.present) p.successText else p.textTertiary.copy(alpha = 0.4f)),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            BasicText(
                                item.title,
                                style = TextStyle(color = p.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                            )
                            BasicText(
                                item.subtitle,
                                style = TextStyle(color = p.textSecondary, fontSize = 12.sp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (item.present) p.successBg else p.micaBase)
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        ) {
                            BasicText(
                                if (item.present) LegacyDataExportEngine.formatBytes(item.sizeBytes) else "空",
                                style = TextStyle(
                                    color = if (item.present) p.successText else p.textTertiary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            BasicText(
                "本工具无任何联网权限，所有加密 Cookie 解密与 ZIP 打包均仅在设备本地完成。",
                style = TextStyle(color = p.textTertiary, fontSize = 11.5.sp),
            )
        }
    }
}

@Composable
private fun WinUiToggle(
    checked: Boolean,
    enabled: Boolean,
    p: ExporterPalette,
    onCheckedChange: (Boolean) -> Unit,
) {
    val track by animateColorAsState(
        targetValue = if (checked) p.accent else if (p.isDark) Color.White.copy(alpha = 0.05f) else Color(0xFFF3F3F3),
        animationSpec = tween(160),
        label = "expTrack",
    )
    val border by animateColorAsState(
        targetValue = if (checked) p.accent else if (p.isDark) Color.White.copy(alpha = 0.48f) else Color(0xFF767676),
        animationSpec = tween(160),
        label = "expBorder",
    )
    val knobX by animateDpAsState(targetValue = if (checked) 23.dp else 4.dp, animationSpec = tween(170), label = "expKnobX")
    val knobColor = if (checked) p.onAccent else if (p.isDark) Color(0xFFC8C8C8) else Color(0xFF5A5A5A)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(20.dp)
                .clip(CircleShape)
                .background(track, CircleShape)
                .border(1.dp, border, CircleShape)
                .clickable(enabled = enabled) { onCheckedChange(!checked) },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = knobX)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(knobColor),
            )
        }
        BasicText(if (checked) "开" else "关", style = TextStyle(color = p.textPrimary, fontSize = 13.sp))
    }
}
