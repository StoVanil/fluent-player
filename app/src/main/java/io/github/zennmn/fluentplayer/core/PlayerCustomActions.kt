package io.github.zennmn.fluentplayer.core

enum class PlayerActionButton(
    val id: String,
    val label: String,
    val shortLabel: String,
) {
    QUEUE("queue", "播放队列", "队列"),
    ONLINE_LYRICS("online_lyrics", "在线歌词", "在线词"),
    AUDIO_TAGS("audio_tags", "音频标签", "标签"),
    IMPORT_LYRICS("import_lyrics", "导入歌词", "导入词"),
    PURE_MODE("pure_mode", "纯净模式", "纯净"),
    INCOGNITO("incognito", "无痕模式", "无痕"),
    REPEAT_MODE("repeat_mode", "循环模式", "循环"),
    SPEED("speed", "播放倍速", "倍速"),
    EMBEDDED_LYRICS("embedded_lyrics", "内嵌歌词", "内嵌词"),
    FAVORITE("favorite", "收藏歌曲", "收藏"),
    COMMENTS("comments", "歌曲评论", "评论"),
    SONG_WIKI("song_wiki", "歌曲百科", "百科"),
    DOWNLOAD("download", "下载歌曲", "下载"),
    SLEEP_TIMER("sleep_timer", "定时关闭", "定时"),
    VIPER_DSP("viper_dsp", "ViPER 调音", "调音"),
    MORE("more", "更多菜单", "更多");

    companion object {
        fun fromId(id: String): PlayerActionButton? = entries.firstOrNull { it.id == id }
    }
}

object PlayerCustomActions {
    const val MAX_TOP_RIGHT_CUSTOM = 2
    const val MIN_BOTTOM_ACTIONS = 1
    const val MAX_BOTTOM_ACTIONS = 5
    const val MAX_TITLE_RIGHT_ACTIONS = 3

    val DefaultTopRightActions: List<PlayerActionButton> = listOf(PlayerActionButton.MORE)

    val DefaultTitleRightActions: List<PlayerActionButton> = listOf(
        PlayerActionButton.FAVORITE,
        PlayerActionButton.COMMENTS,
    )

    val DefaultBottomActions: List<PlayerActionButton> = listOf(
        PlayerActionButton.QUEUE,
        PlayerActionButton.ONLINE_LYRICS,
        PlayerActionButton.AUDIO_TAGS,
        PlayerActionButton.IMPORT_LYRICS,
    )

    val SelectableTopRightPool: List<PlayerActionButton> =
        PlayerActionButton.entries.filter { it != PlayerActionButton.MORE }

    val SelectableTitleRightPool: List<PlayerActionButton> = listOf(
        PlayerActionButton.FAVORITE,
        PlayerActionButton.COMMENTS,
        PlayerActionButton.SONG_WIKI,
        PlayerActionButton.DOWNLOAD,
        PlayerActionButton.SLEEP_TIMER,
        PlayerActionButton.AUDIO_TAGS,
        PlayerActionButton.ONLINE_LYRICS,
        PlayerActionButton.VIPER_DSP,
        PlayerActionButton.QUEUE,
        PlayerActionButton.PURE_MODE,
        PlayerActionButton.MORE,
    )

    val SelectableBottomPool: List<PlayerActionButton> =
        PlayerActionButton.entries.filter { it != PlayerActionButton.MORE }

    /**
     * Keeps 0..3 unique action buttons placed beside the song title in player layouts.
     */
    fun normalizeTitleRightActions(raw: List<PlayerActionButton>): List<PlayerActionButton> =
        raw.distinct().take(MAX_TITLE_RIGHT_ACTIONS)

    /**
     * Always enforces that [PlayerActionButton.MORE] is present and locked at the trailing position.
     */
    fun normalizeTopRightActions(raw: List<PlayerActionButton>): List<PlayerActionButton> {
        val custom = raw
            .filter { it != PlayerActionButton.MORE }
            .distinct()
            .take(MAX_TOP_RIGHT_CUSTOM)
        return custom + PlayerActionButton.MORE
    }

    /**
     * Keeps 1..5 unique bottom action buttons excluding [PlayerActionButton.MORE].
     */
    fun normalizeBottomActions(raw: List<PlayerActionButton>): List<PlayerActionButton> {
        val filtered = raw
            .filter { it != PlayerActionButton.MORE }
            .distinct()
            .take(MAX_BOTTOM_ACTIONS)
        return if (filtered.isEmpty()) DefaultBottomActions else filtered
    }

    fun serializeActions(actions: List<PlayerActionButton>): String =
        actions.joinToString(",") { it.id }

    fun deserializeActions(raw: String?): List<PlayerActionButton> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(",")
            .mapNotNull { PlayerActionButton.fromId(it.trim()) }
    }
}
