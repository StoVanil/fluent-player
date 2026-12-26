package io.github.zennmn.fluentplayer.service

import io.github.zennmn.fluentplayer.core.TrackItem

data class BrowseNode(
    val mediaId: String,
    val title: String,
    val subtitle: String = "",
    val isBrowsable: Boolean = false,
    val isPlayable: Boolean = false,
    val artworkUrl: String? = null,
    val uriString: String? = null,
)

/**
 * Pure JVM Android Auto / Automotive MediaBrowser hierarchy:
 * `root` -> `queue` (当前队列) | `local` (本地曲库) | `favorites` (本地收藏).
 */
object AutomotiveBrowseTree {
    const val ROOT_ID = "root"
    const val NODE_QUEUE = "folder:queue"
    const val NODE_LOCAL = "folder:local"
    const val NODE_FAVORITES = "folder:favorites"

    fun rootNode(title: String = "FluentLyric"): BrowseNode = BrowseNode(
        mediaId = ROOT_ID,
        title = title,
        isBrowsable = true,
        isPlayable = false,
    )

    fun childrenOf(
        parentId: String,
        queueTracks: List<TrackItem>,
        localTracks: List<TrackItem>,
        favoriteTracks: List<TrackItem>,
    ): List<BrowseNode> = when (parentId) {
        ROOT_ID -> listOf(
            BrowseNode(
                mediaId = NODE_QUEUE,
                title = "当前播放队列",
                subtitle = "${queueTracks.size} 首",
                isBrowsable = true,
            ),
            BrowseNode(
                mediaId = NODE_LOCAL,
                title = "本地曲库",
                subtitle = "${localTracks.size} 首",
                isBrowsable = true,
            ),
            BrowseNode(
                mediaId = NODE_FAVORITES,
                title = "本地收藏",
                subtitle = "${favoriteTracks.size} 首",
                isBrowsable = true,
            ),
        )
        NODE_QUEUE -> queueTracks.map { it.toBrowseNode() }
        NODE_LOCAL -> localTracks.map { it.toBrowseNode() }
        NODE_FAVORITES -> favoriteTracks.map { it.toBrowseNode() }
        else -> emptyList()
    }

    fun findItem(
        mediaId: String,
        queueTracks: List<TrackItem>,
        localTracks: List<TrackItem>,
        favoriteTracks: List<TrackItem>,
    ): BrowseNode? {
        if (mediaId == ROOT_ID) return rootNode()
        val folders = childrenOf(ROOT_ID, queueTracks, localTracks, favoriteTracks)
        folders.firstOrNull { it.mediaId == mediaId }?.let { return it }
        return (queueTracks + localTracks + favoriteTracks)
            .firstOrNull { it.id == mediaId }
            ?.toBrowseNode()
    }

    private fun TrackItem.toBrowseNode(): BrowseNode = BrowseNode(
        mediaId = id,
        title = displayTitle,
        subtitle = displayArtist,
        isBrowsable = false,
        isPlayable = true,
        artworkUrl = artworkUrl,
        uriString = uriString,
    )
}
