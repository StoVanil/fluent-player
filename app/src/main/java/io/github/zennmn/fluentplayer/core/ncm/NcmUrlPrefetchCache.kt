package io.github.zennmn.fluentplayer.core.ncm

/**
 * Thread-safe bounded TTL cache for pre-fetched NetEase playback URLs so background
 * track transitions can swap MediaItems synchronously without dropping audio focus
 * or waiting for CPU/network wake-up.
 */
class NcmUrlPrefetchCache(
    private val maxEntries: Int = 16,
    private val defaultTtlMs: Long = 360_000L,
) {
    private data class Key(
        val songId: Long,
        val quality: NcmAudioQuality,
        val accountScopeTag: String,
    )

    private data class Entry(
        val songUrl: NcmSongUrl,
        val storedAtMs: Long,
    )

    private val entries = LinkedHashMap<Key, Entry>(maxEntries, 0.75f, true)

    @Synchronized
    fun put(
        songId: Long,
        quality: NcmAudioQuality,
        accountScopeTag: String,
        songUrl: NcmSongUrl,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        if (songUrl.url.isBlank()) return
        val key = Key(songId, quality, accountScopeTag)
        entries[key] = Entry(songUrl = songUrl, storedAtMs = nowMs)
        while (entries.size > maxEntries) {
            val eldest = entries.entries.iterator()
            if (eldest.hasNext()) {
                eldest.next()
                eldest.remove()
            } else {
                break
            }
        }
    }

    @Synchronized
    fun getValid(
        songId: Long,
        quality: NcmAudioQuality,
        accountScopeTag: String,
        nowMs: Long = System.currentTimeMillis(),
        ttlMs: Long = defaultTtlMs,
    ): NcmSongUrl? {
        val key = Key(songId, quality, accountScopeTag)
        val entry = entries[key] ?: return null
        val age = nowMs - entry.storedAtMs
        if (age < 0L || age > ttlMs) {
            entries.remove(key)
            return null
        }
        return entry.songUrl
    }

    @Synchronized
    fun invalidate(songId: Long) {
        val iter = entries.entries.iterator()
        while (iter.hasNext()) {
            if (iter.next().key.songId == songId) {
                iter.remove()
            }
        }
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }
}
