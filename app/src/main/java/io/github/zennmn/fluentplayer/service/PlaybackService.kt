package io.github.zennmn.fluentplayer.service

import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * Foreground Media3 MediaSessionService for Android media notification, lock screen
 * controls, headset/Bluetooth media keys, and background playback compliance.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        session = PlaybackSessionHost.getOrCreateSession(this)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return session ?: PlaybackSessionHost.getOrCreateSession(this).also { session = it }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || (!player.playWhenReady && !PlaybackSessionHost.isTransitioning) || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        session = null
        PlaybackSessionHost.releaseSessionOnly()
        super.onDestroy()
    }
}
