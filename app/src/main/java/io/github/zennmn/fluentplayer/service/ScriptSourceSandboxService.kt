package io.github.zennmn.fluentplayer.service

import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import io.github.zennmn.fluentplayer.core.source.QuickJsScriptExecutor
import io.github.zennmn.fluentplayer.core.source.ScriptSourceFormat
import io.github.zennmn.fluentplayer.core.source.ScriptSourceRecord
import io.github.zennmn.fluentplayer.core.source.SourceTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Isolated `:script_sandbox` process hosting QuickJS evaluation for LX Custom Source
 * and MusicFree CommonJS plugins so script errors/OOM cannot crash the playback process.
 */
class ScriptSourceSandboxService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val incomingMessenger = Messenger(
        object : Handler(Looper.getMainLooper()) {
            override fun handleMessage(msg: Message) {
                if (msg.what != MSG_EXECUTE) return
                val replyTo = msg.replyTo ?: return
                val b = msg.data ?: return
                val action = b.getString(KEY_ACTION).orEmpty()
                val record = ScriptSourceRecord(
                    id = b.getString(KEY_ID).orEmpty(),
                    name = b.getString(KEY_NAME).orEmpty(),
                    format = ScriptSourceFormat.fromId(b.getString(KEY_FORMAT)),
                    code = b.getString(KEY_CODE).orEmpty(),
                    sha256 = b.getString(KEY_SHA256).orEmpty(),
                    allowedDomains = b.getStringArrayList(KEY_DOMAINS).orEmpty(),
                )
                val track = SourceTrack(
                    sourceId = record.id,
                    remoteId = b.getString(KEY_TRACK_ID).orEmpty(),
                    title = b.getString(KEY_TRACK_TITLE).orEmpty(),
                    artist = b.getString(KEY_TRACK_ARTIST).orEmpty(),
                    album = b.getString(KEY_TRACK_ALBUM).orEmpty(),
                    durationMs = b.getLong(KEY_TRACK_DURATION_MS, 0L),
                )
                val quality = b.getString(KEY_QUALITY).orEmpty()
                val query = b.getString(KEY_QUERY).orEmpty()
                val limit = b.getInt(KEY_LIMIT, 20)

                scope.launch {
                    val resultBundle = Bundle()
                    try {
                        when (action) {
                            "resolveMusicUrl" -> {
                                val stream = QuickJsScriptExecutor.resolveMusicUrl(record, track, quality).getOrThrow()
                                resultBundle.putBoolean(KEY_OK, true)
                                resultBundle.putString(
                                    KEY_RESULT,
                                    buildJsonObject {
                                        put("url", stream.url)
                                        put("quality", stream.qualityLabel)
                                        put("durationMs", stream.durationMs)
                                    }.toString(),
                                )
                            }
                            "searchTracks" -> {
                                val list = QuickJsScriptExecutor.searchTracks(record, query, limit).getOrThrow()
                                resultBundle.putBoolean(KEY_OK, true)
                                resultBundle.putString(
                                    KEY_RESULT,
                                    buildJsonArray {
                                        list.forEach { t ->
                                            add(
                                                buildJsonObject {
                                                    put("id", t.remoteId)
                                                    put("title", t.title)
                                                    put("artist", t.artist)
                                                    put("album", t.album)
                                                    put("durationMs", t.durationMs)
                                                },
                                            )
                                        }
                                    }.toString(),
                                )
                            }
                            "fetchLyrics" -> {
                                val lyric = QuickJsScriptExecutor.fetchLyrics(record, track).getOrThrow()
                                resultBundle.putBoolean(KEY_OK, true)
                                resultBundle.putString(
                                    KEY_RESULT,
                                    if (lyric == null) "null" else buildJsonObject {
                                        put("primaryLrc", lyric.primaryLrc)
                                        put("translationLrc", lyric.translationLrc)
                                    }.toString(),
                                )
                            }
                            else -> {
                                resultBundle.putBoolean(KEY_OK, false)
                                resultBundle.putString(KEY_ERROR, "未知沙箱指令：$action")
                            }
                        }
                    } catch (t: Throwable) {
                        resultBundle.putBoolean(KEY_OK, false)
                        resultBundle.putString(KEY_ERROR, t.message ?: t::class.java.simpleName)
                    }
                    runCatching {
                        replyTo.send(Message.obtain(null, MSG_RESULT).apply { data = resultBundle })
                    }
                }
            }
        },
    )

    override fun onBind(intent: Intent?): IBinder = incomingMessenger.binder

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val MSG_EXECUTE = 1
        const val MSG_RESULT = 2
        const val KEY_ACTION = "action"
        const val KEY_ID = "id"
        const val KEY_NAME = "name"
        const val KEY_FORMAT = "format"
        const val KEY_CODE = "code"
        const val KEY_SHA256 = "sha256"
        const val KEY_DOMAINS = "domains"
        const val KEY_QUALITY = "quality"
        const val KEY_QUERY = "query"
        const val KEY_LIMIT = "limit"
        const val KEY_TRACK_ID = "track_id"
        const val KEY_TRACK_TITLE = "track_title"
        const val KEY_TRACK_ARTIST = "track_artist"
        const val KEY_TRACK_ALBUM = "track_album"
        const val KEY_TRACK_DURATION_MS = "track_duration_ms"
        const val KEY_OK = "ok"
        const val KEY_RESULT = "result"
        const val KEY_ERROR = "error"
    }
}
