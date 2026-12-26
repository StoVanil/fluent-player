package io.github.zennmn.fluentplayer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashLogStoreTest {
    @Test
    fun formatCrashReportIncludesKeyMetadataAndStackTrace() {
        val err = IllegalStateException("BlurView exploded")
        val report = formatCrashReport(
            timestamp = "2026-12-20 18:15:00.000",
            appVersion = "1.10.1 (16)",
            deviceSummary = "TestDevice Android 15 (API 35)",
            threadName = "main",
            throwable = err,
            recentLogs = "[18:14:59] [BlurView] test warning",
        )
        assertTrue(report.contains("1.10.1 (16)"))
        assertTrue(report.contains("TestDevice Android 15"))
        assertTrue(report.contains("main"))
        assertTrue(report.contains("IllegalStateException"))
        assertTrue(report.contains("BlurView exploded"))
        assertTrue(report.contains("崩溃前最近错误日志"))
        assertTrue(report.contains("[BlurView] test warning"))
    }

    @Test
    fun truncateRollingLogKeepsShortLogAndPreservesNewestTail() {
        val short = "line1\nline2\n"
        assertEquals(short, truncateRollingLog(short, maxChars = 100))

        val longLog = buildString {
            repeat(50) { i -> append("entry-$i-payload\n") }
        }
        val truncated = truncateRollingLog(longLog, maxChars = 120)
        assertTrue(truncated.startsWith("[...较早日志已自动截断...]"))
        assertTrue(truncated.contains("entry-49-payload"))
        assertFalse(truncated.contains("entry-0-payload"))
    }

    @Test
    fun sanitizeLogText_redactsQuerySecretsCookiesAndAuthHeaders() {
        val raw = """
            Failed GET https://m801.music.126.net/abc/song.mp3?vuutv=SECRET123&e=99999
            Cookie: MUSIC_U=super_secret_cookie; __csrf=deadbeef
            Set-Cookie: MUSIC_A=anon_secret; Path=/
            Authorization: Bearer top_secret_token
            inline MUSIC_U=inline_val; __csrf=csrf_val
        """.trimIndent()
        val clean = sanitizeLogText(raw)
        assertTrue(clean.contains("https://m801.music.126.net/abc/song.mp3?[REDACTED]"))
        assertFalse(clean.contains("SECRET123"))
        assertFalse(clean.contains("super_secret_cookie"))
        assertFalse(clean.contains("anon_secret"))
        assertFalse(clean.contains("top_secret_token"))
        assertFalse(clean.contains("inline_val"))
        assertFalse(clean.contains("csrf_val"))
    }
}
