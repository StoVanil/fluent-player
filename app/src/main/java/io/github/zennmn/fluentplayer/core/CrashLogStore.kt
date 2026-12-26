package io.github.zennmn.fluentplayer.core

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import io.github.zennmn.fluentplayer.BuildConfig
import io.github.zennmn.fluentplayer.CrashSafeModeActivity
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

/**
 * Pure helper functions for formatting and rolling crash/error logs (unit-testable on JVM).
 */
fun truncateRollingLog(existing: String, maxChars: Int = 180_000): String {
    if (existing.length <= maxChars) return existing
    val start = (existing.length - maxChars).coerceAtLeast(0)
    val nlIdx = existing.indexOf('\n', start)
    val cut = if (nlIdx in start until existing.length) nlIdx + 1 else start
    return "[...较早日志已自动截断...]\n" + existing.substring(cut)
}

/**
 * Redacts sensitive tokens, cookies, authorization headers, and URL query strings
 * (especially signed media parameters like `vuutv=`) before persisting logs to disk.
 */
fun sanitizeLogText(raw: String): String {
    if (raw.isEmpty()) return raw
    var out = raw
    // Strip query string from http/https URLs while keeping scheme://host[:port]/path
    out = out.replace(Regex("""(https?://[^\s"'<>?#]+)\?[^\s"'<>#)]*""")) { match ->
        "${match.groupValues[1]}?[REDACTED]"
    }
    // Redact Cookie / Set-Cookie / Authorization header values
    out = out.replace(Regex("""(?im)\b(Set-Cookie|Cookie|Authorization)\s*:\s*[^\r\n]+""")) { match ->
        "${match.groupValues[1]}: [REDACTED]"
    }
    // Redact inline MUSIC_U / MUSIC_A / __csrf tokens
    out = out.replace(Regex("""(?i)\b(MUSIC_U|MUSIC_A|__csrf)\s*=\s*[^;\s&"',)]+""")) { match ->
        "${match.groupValues[1]}=[REDACTED]"
    }
    return out
}

fun formatCrashReport(
    timestamp: String,
    appVersion: String,
    deviceSummary: String,
    threadName: String,
    throwable: Throwable,
    recentLogs: String = "",
): String {
    val sw = StringWriter()
    PrintWriter(sw).use { pw -> throwable.printStackTrace(pw) }
    val raw = buildString {
        appendLine("=== FluentLyric 崩溃报告 ===")
        appendLine("时间: $timestamp")
        appendLine("版本: $appVersion")
        appendLine("设备: $deviceSummary")
        appendLine("线程: $threadName")
        appendLine("异常: ${throwable::class.java.name}: ${throwable.message ?: "(无详细信息)"}")
        appendLine()
        appendLine("--- 堆栈跟踪 ---")
        appendLine(sw.toString().trimEnd())
        if (recentLogs.isNotBlank()) {
            appendLine()
            appendLine("--- 崩溃前最近错误日志 ---")
            appendLine(recentLogs.trimEnd())
        }
    }
    return sanitizeLogText(raw)
}

/**
 * Synchronous, zero-dependency persistent error logger & uncaught crash handler.
 * Uses plain files under `filesDir/crash_logs` so the isolated `:crash` process can
 * safely read crash reports and request a clean preference reset without stale
 * SharedPreferences caches.
 */
object CrashLogStore {
    private const val LOG_DIR_NAME = "crash_logs"
    private const val ERROR_LOG_FILE = "error_logs.txt"
    private const val LAST_CRASH_FILE = "last_crash.txt"
    private const val CRASH_PENDING_FLAG = "crash_pending.flag"
    private const val SAFE_RESET_FLAG = "safe_reset.flag"
    private const val MAX_LOG_CHARS = 180_000
    private const val RECENT_TAIL_CHARS = 16_000

    private val lock = Any()

    @Volatile
    private var appFilesDir: File? = null

    @Volatile
    private var appVersion: String = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

    @Volatile
    private var deviceSummary: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

    @Volatile
    private var handlerInstalled = false

    fun init(context: Context) {
        val appCtx = context.applicationContext
        appFilesDir = appCtx.filesDir
        appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
        val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty().ifBlank { "unknown" }
        deviceSummary = "${Build.BRAND} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · $abi"
        runCatching { logDir(appCtx).mkdirs() }
    }

    private fun logDir(baseFilesDir: File): File = File(baseFilesDir, LOG_DIR_NAME)

    private fun logDir(context: Context): File = logDir(context.applicationContext.filesDir)

    private fun nowString(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())

    fun installGlobalHandler(context: Context) {
        val appCtx = context.applicationContext
        init(appCtx)
        if (handlerInstalled) return
        handlerInstalled = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                handleFatalCrash(appCtx, thread, throwable)
            } catch (_: Throwable) {
                previous?.uncaughtException(thread, throwable)
            } finally {
                runCatching { Process.killProcess(Process.myPid()) }
                exitProcess(10)
            }
        }
    }

    private fun handleFatalCrash(context: Context, thread: Thread, throwable: Throwable) {
        val dir = logDir(context)
        dir.mkdirs()
        val recent = readFileSafe(File(dir, ERROR_LOG_FILE)).let {
            if (it.length > RECENT_TAIL_CHARS) it.takeLast(RECENT_TAIL_CHARS) else it
        }
        val ts = nowString()
        val report = formatCrashReport(
            timestamp = ts,
            appVersion = appVersion,
            deviceSummary = deviceSummary,
            threadName = thread.name,
            throwable = throwable,
            recentLogs = recent,
        )
        synchronized(lock) {
            runCatching { File(dir, LAST_CRASH_FILE).writeText(report) }
            runCatching { File(dir, CRASH_PENDING_FLAG).writeText(ts) }
            appendErrorInternal(
                dir = dir,
                tag = "FATAL/${thread.name}",
                message = "${throwable::class.java.simpleName}: ${throwable.message ?: ""}",
                throwable = throwable,
            )
        }
        runCatching {
            val intent = Intent(context, CrashSafeModeActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION,
                )
            }
            context.startActivity(intent)
        }
    }

    fun recordError(tag: String, message: String, throwable: Throwable? = null) {
        val base = appFilesDir ?: return
        val dir = logDir(base)
        synchronized(lock) {
            runCatching {
                dir.mkdirs()
                appendErrorInternal(dir, tag, message, throwable)
            }
        }
    }

    private fun appendErrorInternal(dir: File, tag: String, message: String, throwable: Throwable?) {
        val file = File(dir, ERROR_LOG_FILE)
        val rawEntry = buildString {
            append("[${nowString()}] [$tag] $message")
            if (throwable != null) {
                append(" | ${throwable::class.java.name}: ${throwable.message ?: ""}")
                val traceLines = throwable.stackTrace.take(8)
                for (el in traceLines) {
                    append("\n    at $el")
                }
            }
            append('\n')
        }
        val entry = sanitizeLogText(rawEntry)
        val existing = readFileSafe(file)
        val next = truncateRollingLog(existing + entry, MAX_LOG_CHARS)
        file.writeText(next)
    }

    fun hasPendingCrash(context: Context): Boolean =
        runCatching { File(logDir(context), CRASH_PENDING_FLAG).exists() }.getOrDefault(false)

    fun clearPendingCrash(context: Context) {
        runCatching {
            val flag = File(logDir(context), CRASH_PENDING_FLAG)
            if (flag.exists()) flag.delete()
        }
    }

    fun requestSafeResetOnNextLaunch(context: Context) {
        runCatching {
            val dir = logDir(context)
            dir.mkdirs()
            File(dir, SAFE_RESET_FLAG).writeText(nowString())
        }
    }

    /**
     * Called inside the main process before any ViewModel or UI reads preferences.
     * Resets potentially crashing rendering/audio pipelines to maximally compatible defaults.
     */
    fun consumeSafeResetIfRequested(context: Context): Boolean {
        val flag = File(logDir(context), SAFE_RESET_FLAG)
        if (!runCatching { flag.exists() }.getOrDefault(false)) return false
        runCatching { flag.delete() }
        runCatching {
            context.getSharedPreferences("fluent_player_prefs", Context.MODE_PRIVATE)
                .edit()
                .putString("blur_pipeline", "off")
                .putBoolean("acrylic_enabled", false)
                .putString("audio_output_pipeline", "audiotrack")
                .putBoolean("aaudio_exclusive_mode", false)
                .putBoolean("lightweight_mode", true)
                .commit()
        }
        recordError("SafeMode", "已执行安全模式重置：模糊管线=关闭，音频管线=AudioTrack，轻量模式=开启")
        return true
    }

    fun readLastCrashReport(context: Context): String =
        readFileSafe(File(logDir(context), LAST_CRASH_FILE))

    fun readErrorLogs(context: Context): String =
        readFileSafe(File(logDir(context), ERROR_LOG_FILE))

    fun buildFullDiagnosticLog(context: Context): String {
        val crash = readLastCrashReport(context).trim()
        val errors = readErrorLogs(context).trim()
        return buildString {
            appendLine("FluentLyric 诊断日志")
            appendLine("版本: $appVersion")
            appendLine("设备: $deviceSummary")
            appendLine("导出时间: ${nowString()}")
            appendLine()
            if (crash.isNotEmpty()) {
                appendLine(crash)
                appendLine()
            } else {
                appendLine("=== 最近崩溃报告 ===")
                appendLine("(暂无未处理崩溃记录)")
                appendLine()
            }
            appendLine("=== 运行时错误日志 ===")
            if (errors.isNotEmpty()) {
                appendLine(errors)
            } else {
                appendLine("(暂无错误日志)")
            }
        }.trimEnd()
    }

    fun hasAnyLogs(context: Context): Boolean =
        readLastCrashReport(context).isNotBlank() || readErrorLogs(context).isNotBlank()

    fun clearAllLogs(context: Context) {
        synchronized(lock) {
            runCatching {
                val dir = logDir(context)
                File(dir, LAST_CRASH_FILE).delete()
                File(dir, ERROR_LOG_FILE).delete()
                File(dir, CRASH_PENDING_FLAG).delete()
            }
        }
    }

    private fun readFileSafe(file: File): String =
        runCatching { if (file.exists()) file.readText() else "" }.getOrDefault("")
}
