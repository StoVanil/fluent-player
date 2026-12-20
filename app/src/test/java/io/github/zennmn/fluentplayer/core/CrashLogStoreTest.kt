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
}
