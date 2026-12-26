package io.github.zennmn.fluentplayer.service

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.app.NotificationCompat

data class StatusBarLyricConfig(
    val flymeEnabled: Boolean = false,
    val colorOsEnabled: Boolean = false,
    val superLyricEnabled: Boolean = false,
    val lyriconEnabled: Boolean = false,
) {
    fun anyEnabled(): Boolean =
        flymeEnabled || colorOsEnabled || superLyricEnabled || lyriconEnabled
}

/**
 * Pure JVM payload builders and deduplicator for external status-bar / desktop lyric protocols:
 * - Flyme status bar lyric notification flags
 * - ColorOS (`com.oplus.melody.ACTION_LYRIC_UPDATE`)
 * - SuperLyric (`com.hchen.superlyric.ACTION_LYRIC_DATA`)
 * - Lyricon Provider (`io.github.proify.lyricon.ACTION_LYRIC_UPDATE`)
 */
class LyricDispatchDeduplicator {
    private var lastSignature: String = ""

    fun shouldDispatch(text: String, isPlaying: Boolean): Boolean {
        val clean = text.trim()
        val sig = "$isPlaying|$clean"
        if (sig == lastSignature) return false
        lastSignature = sig
        return true
    }

    fun reset() {
        lastSignature = ""
    }
}

object StatusBarLyricBridge {
    const val FLYME_FLAG_ALWAYS_SHOW_TICKER = 0x01000000
    const val FLYME_FLAG_ONLY_UPDATE_TICKER = 0x02000000
    private const val FLYME_NOTIFICATION_ID = 0x464C59

    const val ACTION_COLOROS_LYRIC = "com.oplus.melody.ACTION_LYRIC_UPDATE"
    const val ACTION_SUPER_LYRIC = "com.hchen.superlyric.ACTION_LYRIC_DATA"
    const val ACTION_LYRICON_LYRIC = "io.github.proify.lyricon.ACTION_LYRIC_UPDATE"

    private val deduplicator = LyricDispatchDeduplicator()

    fun buildColorOsExtras(
        packageName: String,
        lyric: String,
        translation: String?,
        isPlaying: Boolean,
    ): Map<String, Any> = linkedMapOf(
        "package_name" to packageName,
        "lyric" to lyric,
        "translation" to translation.orEmpty(),
        "is_playing" to isPlaying,
    )

    fun buildSuperLyricExtras(
        packageName: String,
        lyric: String,
        delayMs: Long,
        isPlaying: Boolean,
    ): Map<String, Any> = linkedMapOf(
        "packageName" to packageName,
        "lyric" to if (isPlaying) lyric else "",
        "delay" to delayMs.coerceAtLeast(0L),
        "isStop" to !isPlaying,
    )

    fun buildLyriconExtras(
        packageName: String,
        lyric: String,
        translation: String?,
        positionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
    ): Map<String, Any> = linkedMapOf(
        "package_name" to packageName,
        "lyric_text" to lyric,
        "translation" to translation.orEmpty(),
        "position_ms" to positionMs.coerceAtLeast(0L),
        "duration_ms" to durationMs.coerceAtLeast(0L),
        "is_playing" to isPlaying,
    )

    fun dispatchLyric(
        context: Context,
        config: StatusBarLyricConfig,
        lyric: String,
        translation: String?,
        positionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
        delayMs: Long = 0L,
    ) {
        if (!config.anyEnabled()) return
        val clean = lyric.trim()
        if (!deduplicator.shouldDispatch(clean, isPlaying)) return
        val pkg = context.packageName

        if (config.colorOsEnabled) {
            runCatching {
                val map = buildColorOsExtras(pkg, clean, translation, isPlaying)
                context.sendBroadcast(Intent(ACTION_COLOROS_LYRIC).apply { putExtras(mapToBundle(map)) })
            }
        }
        if (config.superLyricEnabled) {
            runCatching {
                val map = buildSuperLyricExtras(pkg, clean, delayMs, isPlaying)
                context.sendBroadcast(Intent(ACTION_SUPER_LYRIC).apply { putExtras(mapToBundle(map)) })
            }
        }
        if (config.lyriconEnabled) {
            runCatching {
                val map = buildLyriconExtras(pkg, clean, translation, positionMs, durationMs, isPlaying)
                context.sendBroadcast(Intent(ACTION_LYRICON_LYRIC).apply { putExtras(mapToBundle(map)) })
            }
        }
        if (config.flymeEnabled) {
            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return@runCatching
                if (!isPlaying || clean.isEmpty()) {
                    nm.cancel(FLYME_NOTIFICATION_ID)
                } else {
                    val notification = NotificationCompat.Builder(context, "media_playback_channel")
                        .setSmallIcon(android.R.drawable.ic_media_play)
                        .setContentTitle(clean)
                        .setTicker(clean)
                        .setOngoing(true)
                        .setSilent(true)
                        .build()
                    notification.flags = notification.flags or
                        FLYME_FLAG_ALWAYS_SHOW_TICKER or
                        FLYME_FLAG_ONLY_UPDATE_TICKER
                    nm.notify(FLYME_NOTIFICATION_ID, notification)
                }
            }
        }
    }

    fun clearAll(context: Context) {
        deduplicator.reset()
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(FLYME_NOTIFICATION_ID)
        }
    }

    private fun mapToBundle(map: Map<String, Any>): Bundle = Bundle().apply {
        for ((k, v) in map) {
            when (v) {
                is String -> putString(k, v)
                is Boolean -> putBoolean(k, v)
                is Long -> putLong(k, v)
                is Int -> putInt(k, v)
            }
        }
    }
}
