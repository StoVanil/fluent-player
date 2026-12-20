package io.github.zennmn.fluentplayer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.zennmn.fluentplayer.core.CrashLogStore

/**
 * Isolated `:crash` process recovery UI with zero blur, zero native audio, and
 * minimal Compose primitives so it reliably opens even after rendering/audio crashes.
 */
class CrashSafeModeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        CrashLogStore.init(this)

        setContent {
            val isDark = isSystemInDarkTheme()
            val bg = if (isDark) Color(0xFF1A1C20) else Color(0xFFF3F4F6)
            val cardBg = if (isDark) Color(0xFF23262C) else Color(0xFFFFFFFF)
            val stroke = if (isDark) Color(0x22FFFFFF) else Color(0x18000000)
            val textPrimary = if (isDark) Color(0xFFF5F5F5) else Color(0xFF1A1A1A)
            val textSecondary = if (isDark) Color(0xFFB8BDC7) else Color(0xFF5A606B)
            val accent = if (isDark) Color(0xFF60CDFF) else Color(0xFF0067C0)
            val onAccent = if (isDark) Color(0xFF0B141A) else Color.White
            val danger = if (isDark) Color(0xFFFF8F9B) else Color(0xFFC42B1C)
            val dangerBg = danger.copy(alpha = 0.14f)

            var logText by remember { mutableStateOf(CrashLogStore.buildFullDiagnosticLog(this)) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bg)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(dangerBg)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    BasicText(
                        text = "安全模式 · 崩溃恢复",
                        style = TextStyle(color = danger, fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    )
                }

                BasicText(
                    text = "应用遇到未处理异常",
                    style = TextStyle(color = textPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
                )
                BasicText(
                    text = "已自动捕获并保存报错日志。你可以复制日志反馈问题，或使用「安全模式重置并重启」自动关闭模糊与原生音频管线以恢复正常启动。",
                    style = TextStyle(color = textSecondary, fontSize = 13.sp, lineHeight = 19.sp),
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(cardBg)
                        .border(1.dp, stroke, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                ) {
                    SelectionContainer {
                        BasicText(
                            text = logText,
                            style = TextStyle(
                                color = textPrimary,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                fontFamily = FontFamily.Monospace,
                            ),
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState()),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent)
                        .clickable {
                            copyLogToClipboard(this@CrashSafeModeActivity, logText)
                        }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = "复制完整日志",
                        style = TextStyle(color = onAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(cardBg)
                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .clickable {
                            CrashLogStore.requestSafeResetOnNextLaunch(this@CrashSafeModeActivity)
                            CrashLogStore.clearPendingCrash(this@CrashSafeModeActivity)
                            restartMainApp()
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = "安全模式重置并重启（关闭模糊/回退 AudioTrack）",
                        style = TextStyle(color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(cardBg)
                            .border(1.dp, stroke, RoundedCornerShape(6.dp))
                            .clickable {
                                CrashLogStore.clearPendingCrash(this@CrashSafeModeActivity)
                                restartMainApp()
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = "直接重启应用",
                            style = TextStyle(color = textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(cardBg)
                            .border(1.dp, stroke, RoundedCornerShape(6.dp))
                            .clickable {
                                CrashLogStore.clearAllLogs(this@CrashSafeModeActivity)
                                logText = CrashLogStore.buildFullDiagnosticLog(this@CrashSafeModeActivity)
                                Toast.makeText(this@CrashSafeModeActivity, "已清空报错日志", Toast.LENGTH_SHORT).show()
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = "清空日志",
                            style = TextStyle(color = danger, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                        )
                    }
                }
            }
        }
    }

    private fun copyLogToClipboard(context: Context, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("FluentPlayer Crash Log", text))
        Toast.makeText(context, "已复制完整报错日志", Toast.LENGTH_SHORT).show()
    }

    private fun restartMainApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        startActivity(intent)
        finish()
    }
}
