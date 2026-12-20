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
) {
    val isVipOnly: Boolean get() = fee == 1
}

data class NcmPlaylist(
    val id: Long,
    val name: String,
    val coverUrl: String = "",
    val trackCount: Int = 0,
    val playCount: Long = 0L,
    val creatorName: String = "",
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
