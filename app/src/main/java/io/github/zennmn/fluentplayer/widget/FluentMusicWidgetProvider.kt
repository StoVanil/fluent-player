package io.github.zennmn.fluentplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.widget.RemoteViews
import io.github.zennmn.fluentplayer.MainActivity
import io.github.zennmn.fluentplayer.R
import io.github.zennmn.fluentplayer.service.PlaybackSessionHost

open class FluentMusicWidgetProvider : AppWidgetProvider() {

    protected open val layoutResId: Int = R.layout.widget_fluent_music

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val current = PlaybackSessionHost.syncedQueue.currentTrack
        val playing = PlaybackSessionHost.isCurrentlyPlaying()
        val art = current?.let { PlaybackSessionHost.getCachedArtworkForMedia(it.id) }
        for (widgetId in appWidgetIds) {
            val views = buildViews(
                context = context,
                layoutRes = layoutResId,
                title = current?.displayTitle ?: context.getString(R.string.app_name),
                artist = current?.displayArtist ?: context.getString(R.string.widget_idle_hint),
                isPlaying = playing,
                artworkBytes = art,
            )
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_PLAY_PAUSE -> PlaybackSessionHost.togglePlayPauseFromWidget()
            ACTION_NEXT -> PlaybackSessionHost.skipNextFromWidget(context)
            ACTION_PREV -> PlaybackSessionHost.skipPreviousFromWidget(context)
            else -> return
        }
        val current = PlaybackSessionHost.syncedQueue.currentTrack
        val playing = PlaybackSessionHost.isCurrentlyPlaying()
        val art = current?.let { PlaybackSessionHost.getCachedArtworkForMedia(it.id) }
        updateAllWidgets(
            context = context,
            title = current?.displayTitle ?: context.getString(R.string.app_name),
            artist = current?.displayArtist ?: context.getString(R.string.widget_idle_hint),
            isPlaying = playing,
            artworkBytes = art,
        )
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "io.github.zennmn.fluentplayer.WIDGET_PLAY_PAUSE"
        const val ACTION_NEXT = "io.github.zennmn.fluentplayer.WIDGET_NEXT"
        const val ACTION_PREV = "io.github.zennmn.fluentplayer.WIDGET_PREV"

        fun updateAllWidgets(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean,
            artworkBytes: ByteArray? = null,
        ) {
            val mgr = AppWidgetManager.getInstance(context)
            val providers = listOf(
                FluentMusicWidgetProvider::class.java to R.layout.widget_fluent_music,
                FluentMusicDarkWidgetProvider::class.java to R.layout.widget_fluent_music_dark,
            )
            for ((cls, layout) in providers) {
                val ids = mgr.getAppWidgetIds(ComponentName(context, cls))
                if (ids.isEmpty()) continue
                val views = buildViews(context, layout, title, artist, isPlaying, artworkBytes)
                for (id in ids) mgr.updateAppWidget(id, views)
            }
        }

        private fun buildViews(
            context: Context,
            layoutRes: Int,
            title: String,
            artist: String,
            isPlaying: Boolean,
            artworkBytes: ByteArray?,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, layoutRes)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)
            views.setImageViewResource(
                R.id.widget_btn_play_pause,
                if (isPlaying) R.drawable.widget_ic_pause else R.drawable.widget_ic_play,
            )
            if (artworkBytes != null && artworkBytes.isNotEmpty()) {
                val bmp = runCatching { BitmapFactory.decodeByteArray(artworkBytes, 0, artworkBytes.size) }.getOrNull()
                if (bmp != null) {
                    views.setImageViewBitmap(R.id.widget_cover, bmp)
                } else {
                    views.setImageViewResource(R.id.widget_cover, R.drawable.widget_ic_note)
                }
            } else {
                views.setImageViewResource(R.id.widget_cover, R.drawable.widget_ic_note)
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPi = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPi)
            views.setOnClickPendingIntent(R.id.widget_btn_prev, broadcastPi(context, ACTION_PREV, 1))
            views.setOnClickPendingIntent(R.id.widget_btn_play_pause, broadcastPi(context, ACTION_PLAY_PAUSE, 2))
            views.setOnClickPendingIntent(R.id.widget_btn_next, broadcastPi(context, ACTION_NEXT, 3))
            return views
        }

        private fun broadcastPi(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, FluentMusicWidgetProvider::class.java).setAction(action)
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}

class FluentMusicDarkWidgetProvider : FluentMusicWidgetProvider() {
    override val layoutResId: Int = R.layout.widget_fluent_music_dark
}
