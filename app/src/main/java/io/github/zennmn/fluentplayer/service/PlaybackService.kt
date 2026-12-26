package io.github.zennmn.fluentplayer.service

import android.app.ForegroundServiceStartNotAllowedException
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import io.github.zennmn.fluentplayer.core.CrashLogStore

/**
 * Foreground Media3 [MediaLibraryService] for Android media notification, lock screen
 * controls, headset/Bluetooth media keys, Android Auto browse tree, and background compliance.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {
    private var session: MediaLibrarySession? = null

    override fun onCreate() {
        super.onCreate()
        setListener(
            object : Listener {
                override fun onForegroundServiceStartNotAllowedException() {
                    CrashLogStore.recordError(
                        "PlaybackService",
                        "MediaLibraryService blocked from starting foreground service in background",
                    )
                }
            },
        )
        PlaybackSessionHost.attachLibraryService(this)
        PlaybackSessionHost.registerSleepTimerReceiver(this)
        session = PlaybackSessionHost.getOrCreateSession(this)
    }

    override fun startForegroundService(service: Intent?): ComponentName? {
        return try {
            super.startForegroundService(service)
        } catch (e: Exception) {
            val isFgsBlocked = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                e is ForegroundServiceStartNotAllowedException) ||
                e is IllegalStateException
            if (isFgsBlocked) {
                CrashLogStore.recordError(
                    "PlaybackService",
                    "Caught ForegroundServiceStartNotAllowedException in MediaNotificationManager",
                    e,
                )
                null
            } else {
                throw e
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return session ?: PlaybackSessionHost.getOrCreateSession(this).also { session = it }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || (!player.playWhenReady && !PlaybackSessionHost.isTransitioning) || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        PlaybackSessionHost.unregisterSleepTimerReceiver(this)
        PlaybackSessionHost.detachLibraryService(this)
        session = null
        PlaybackSessionHost.releaseSessionOnly()
        super.onDestroy()
    }
}
