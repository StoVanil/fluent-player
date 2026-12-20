package io.github.zennmn.fluentplayer.core

enum class RepeatMode(val label: String) {
    LIST("列表循环"),
    ONE("单曲循环"),
    SHUFFLE("随机播放");

    fun next(): RepeatMode = when (this) {
        LIST -> ONE
        ONE -> SHUFFLE
        SHUFFLE -> LIST
    }
}

data class TrackItem(
    val id: String,
    val uriString: String,
    val isDemo: Boolean = false,
    val metadata: AudioMetadata = AudioMetadata(),
    val ncmSongId: Long? = null,
    val artworkUrl: String? = null,
) {
    val displayTitle: String
        get() = metadata.title.ifBlank { metadata.fileName.ifBlank { "未知曲目" } }

    val displayArtist: String
        get() = metadata.artist.ifBlank { "未知艺术家" }

    val qualityBadge: String
        get() = buildString {
            append(metadata.containerFormat.substringBefore(" /").ifBlank { "AUDIO" })
            if (metadata.bitDepth >= 24) append(" ${metadata.bitDepth}b")
        }
}

data class PlaybackQueueState(
    val items: List<TrackItem> = emptyList(),
    val currentIndex: Int = -1,
    val repeatMode: RepeatMode = RepeatMode.LIST,
) {
    val currentTrack: TrackItem?
        get() = items.getOrNull(currentIndex)

    fun addTracks(newItems: List<TrackItem>, selectFirstAdded: Boolean = false): PlaybackQueueState {
        if (newItems.isEmpty()) return this
        val existingUris = items.mapTo(HashSet()) { it.uriString }
        val uniqueNew = newItems.filter { existingUris.add(it.uriString) }
        if (uniqueNew.isEmpty()) {
            return if (selectFirstAdded) {
                val targetUri = newItems.first().uriString
                val idx = items.indexOfFirst { it.uriString == targetUri }
                if (idx >= 0) copy(currentIndex = idx) else this
            } else this
        }
        val merged = items + uniqueNew
        val nextIndex = when {
            selectFirstAdded -> items.size
            currentIndex !in merged.indices -> 0
            else -> currentIndex
        }
        return copy(items = merged, currentIndex = nextIndex)
    }

    fun updateMetadata(trackId: String, metadata: AudioMetadata): PlaybackQueueState {
        val idx = items.indexOfFirst { it.id == trackId }
        if (idx < 0) return this
        val updated = items.toMutableList()
        updated[idx] = updated[idx].copy(metadata = metadata)
        return copy(items = updated)
    }

    fun selectTrack(trackId: String): PlaybackQueueState {
        val idx = items.indexOfFirst { it.id == trackId }
        return if (idx >= 0) copy(currentIndex = idx) else this
    }

    fun removeTrack(trackId: String): PlaybackQueueState {
        val idx = items.indexOfFirst { it.id == trackId }
        if (idx < 0) return this
        val updated = items.toMutableList().apply { removeAt(idx) }
        val nextIndex = when {
            updated.isEmpty() -> -1
            idx < currentIndex -> currentIndex - 1
            idx == currentIndex -> currentIndex.coerceAtMost(updated.lastIndex)
            else -> currentIndex
        }
        return copy(items = updated, currentIndex = nextIndex)
    }

    fun cycleRepeatMode(): PlaybackQueueState = copy(repeatMode = repeatMode.next())

    fun nextIndex(autoAdvance: Boolean, randomInt: (Int) -> Int = { (Math.random() * it).toInt() }): Int {
        if (items.isEmpty()) return -1
        if (items.size == 1) return 0
        return when (repeatMode) {
            RepeatMode.ONE -> if (autoAdvance && currentIndex in items.indices) currentIndex else (currentIndex + 1) % items.size
            RepeatMode.LIST -> (currentIndex + 1).mod(items.size)
            RepeatMode.SHUFFLE -> {
                val pick = randomInt(items.size - 1).coerceIn(0, items.size - 2)
                if (pick >= currentIndex && currentIndex >= 0) pick + 1 else pick
            }
        }
    }

    fun previousIndex(): Int {
        if (items.isEmpty()) return -1
        if (items.size == 1) return 0
        return if (currentIndex <= 0) items.lastIndex else currentIndex - 1
    }

    fun filter(query: String): List<TrackItem> {
        val q = query.trim()
        if (q.isEmpty()) return items
        return items.filter { track ->
            track.displayTitle.contains(q, ignoreCase = true) ||
                track.displayArtist.contains(q, ignoreCase = true) ||
                track.metadata.album.contains(q, ignoreCase = true) ||
                track.metadata.fileName.contains(q, ignoreCase = true)
        }
    }
}
