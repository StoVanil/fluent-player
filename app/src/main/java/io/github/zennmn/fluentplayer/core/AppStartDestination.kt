package io.github.zennmn.fluentplayer.core

/**
 * User-configurable landing screen opened when the app launches.
 */
enum class AppStartDestination(
    val id: String,
    val label: String,
    val desc: String,
) {
    LIBRARY("library", "本地曲库", "启动后进入本地曲库"),
    NETEASE_RECOMMEND("ncm_recommend", "网易云 · 推荐", "启动后进入网易云首页推荐"),
    NETEASE_SEARCH("ncm_search", "网易云 · 搜索", "启动后进入网易云搜索"),
    NETEASE_PLAYLISTS("ncm_playlists", "网易云 · 我的歌单", "启动后进入我的歌单与收藏"),
    NOW_PLAYING("now_playing", "展开播放页", "启动后自动展开上次播放界面"),
    LAST_VISITED("last_visited", "记忆上次位置", "启动后自动回到上次退出时的界面");

    companion object {
        fun fromId(id: String?): AppStartDestination =
            entries.firstOrNull { it.id == id } ?: LIBRARY
    }
}

/**
 * Resolves initial `(selectedTab, ncmSubTab, expandPlayer)` from user preference.
 */
fun resolveInitialNavigation(
    dest: AppStartDestination,
    lastTab: Int,
    lastNcmSubTab: Int,
    hasActiveTrack: Boolean,
): Triple<Int, Int, Boolean> {
    val safeTab = lastTab.coerceIn(0, 2)
    val safeSub = lastNcmSubTab.coerceIn(0, 2)
    return when (dest) {
        AppStartDestination.LIBRARY -> Triple(0, 0, false)
        AppStartDestination.NETEASE_RECOMMEND -> Triple(1, 0, false)
        AppStartDestination.NETEASE_SEARCH -> Triple(1, 1, false)
        AppStartDestination.NETEASE_PLAYLISTS -> Triple(1, 2, false)
        AppStartDestination.NOW_PLAYING -> Triple(safeTab, safeSub, hasActiveTrack)
        AppStartDestination.LAST_VISITED -> Triple(safeTab, safeSub, false)
    }
}
