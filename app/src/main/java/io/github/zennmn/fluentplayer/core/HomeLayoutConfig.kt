package io.github.zennmn.fluentplayer.core

enum class HomeFeatureCard(
    val id: String,
    val label: String,
    val subtitle: String,
) {
    DAILY_RECOMMEND("daily", "每日推荐", "今日限定好歌推荐"),
    HEARTBEAT("heartbeat", "红心与心动", "红心歌曲与相似推荐"),
    PERSONAL_FM("fm", "私人 FM", "漫游专属音乐电台"),
    DOWNLOADS("downloads", "离线下载", "管理已下载无损音频");

    companion object {
        fun fromId(id: String): HomeFeatureCard? = entries.firstOrNull { it.id == id }
    }
}

data class HomeLayoutConfig(
    val showStatsBanner: Boolean = true,
    val cards: List<HomeFeatureCard> = DefaultCards,
) {
    companion object {
        val DefaultCards: List<HomeFeatureCard> = listOf(
            HomeFeatureCard.DAILY_RECOMMEND,
            HomeFeatureCard.HEARTBEAT,
            HomeFeatureCard.PERSONAL_FM,
        )

        fun normalize(config: HomeLayoutConfig): HomeLayoutConfig {
            val cleaned = config.cards.distinct().ifEmpty { DefaultCards }
            return config.copy(cards = cleaned)
        }

        fun serialize(config: HomeLayoutConfig): String {
            val show = if (config.showStatsBanner) "1" else "0"
            val ids = normalize(config).cards.joinToString(",") { it.id }
            return "$show|$ids"
        }

        fun deserialize(raw: String?): HomeLayoutConfig {
            if (raw.isNullOrBlank()) return HomeLayoutConfig()
            val parts = raw.split("|", limit = 2)
            val showStats = if (parts.size == 2) parts[0] != "0" else true
            val cardsRaw = if (parts.size == 2) parts[1] else parts[0]
            val parsedCards = cardsRaw.split(",")
                .mapNotNull { HomeFeatureCard.fromId(it.trim()) }
                .distinct()
                .ifEmpty { DefaultCards }
            return HomeLayoutConfig(showStatsBanner = showStats, cards = parsedCards)
        }
    }
}
