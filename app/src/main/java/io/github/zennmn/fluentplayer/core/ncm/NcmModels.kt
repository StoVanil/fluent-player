package io.github.zennmn.fluentplayer.core.ncm

enum class NcmAudioQuality(val level: String, val label: String) {
    STANDARD("standard", "标准"),
    HIGHER("higher", "较高"),
    EXHIGH("exhigh", "极高"),
    LOSSLESS("lossless", "无损 FLAC"),
    HIRES("hires", "Hi-Res"),
}

data class NcmAccount(
    val uid: Long,
    val nickname: String,
    val avatarUrl: String = "",
    val vipType: Int = 0,
) {
    val isVip: Boolean get() = vipType > 0
}

data class NcmSong(
    val id: Long,
    val name: String,
    val artists: String,
    val album: String = "",
    val artworkUrl: String = "",
    val durationMs: Long = 0L,
    val fee: Int = 0,
    val artistId: Long = 0L,
    val albumId: Long = 0L,
) {
    val isVipOnly: Boolean get() = fee == 1
}

enum class NcmSearchType(val typeCode: Int, val label: String) {
    SONG(1, "单曲"),
    ALBUM(10, "专辑"),
    ARTIST(100, "歌手"),
    PLAYLIST(1000, "歌单"),
}

data class NcmArtist(
    val id: Long,
    val name: String,
    val avatarUrl: String = "",
    val alias: String = "",
    val albumSize: Int = 0,
    val musicSize: Int = 0,
    val briefDesc: String = "",
)

data class NcmAlbum(
    val id: Long,
    val name: String,
    val artistName: String = "",
    val artistId: Long = 0L,
    val coverUrl: String = "",
    val publishTimeMs: Long = 0L,
    val size: Int = 0,
    val company: String = "",
    val description: String = "",
)

data class NcmArtistDetail(
    val artist: NcmArtist,
    val hotSongs: List<NcmSong>,
    val albums: List<NcmAlbum>,
    val isFollowed: Boolean = false,
)

data class NcmAlbumDetail(
    val album: NcmAlbum,
    val songs: List<NcmSong>,
    val isSubscribed: Boolean = false,
    val artistAlbums: List<NcmAlbum> = emptyList(),
)

data class NcmComment(
    val id: Long,
    val userName: String,
    val userAvatar: String = "",
    val content: String,
    val timeStr: String = "",
    val likedCount: Long = 0L,
    val repliedUser: String = "",
    val repliedContent: String = "",
    val userId: Long = 0L,
)

data class NcmCommentsPage(
    val total: Long,
    val hotComments: List<NcmComment>,
    val comments: List<NcmComment>,
    val hasMore: Boolean,
)

data class NcmWikiBlock(
    val title: String,
    val content: String,
)

data class NcmSongWiki(
    val songId: Long,
    val songName: String,
    val artists: String,
    val albumName: String,
    val publishTime: String = "",
    val genres: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val bpm: String = "",
    val tags: List<String> = emptyList(),
    val blocks: List<NcmWikiBlock> = emptyList(),
)

data class NcmUserPlayRecordItem(
    val song: NcmSong,
    val playCount: Int,
    val score: Int,
)

data class NcmUserDetail(
    val uid: Long,
    val nickname: String,
    val avatarUrl: String = "",
    val backgroundUrl: String = "",
    val signature: String = "",
    val level: Int = 0,
    val listenSongs: Int = 0,
    val followeds: Int = 0,
    val follows: Int = 0,
    val isFollowed: Boolean = false,
    val playlists: List<NcmPlaylist> = emptyList(),
    val topSongs: List<NcmSong> = emptyList(),
)

data class NcmPlaylist(
    val id: Long,
    val name: String,
    val coverUrl: String = "",
    val trackCount: Int = 0,
    val playCount: Long = 0L,
    val creatorName: String = "",
    val creatorUid: Long = 0L,
    val isDailyRecommend: Boolean = false,
)

data class NcmSongUrl(
    val url: String,
    val bitrateBps: Long = 0L,
    val type: String = "",
    val isTrial: Boolean = false,
)

data class NcmLyricBundle(
    val yrcText: String = "",
    val lrcText: String = "",
    val translationText: String = "",
    val romanizationText: String = "",
)

data class NcmQrStatus(
    val code: Int,
    val message: String,
    val cookie: String = "",
)
