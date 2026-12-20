package io.github.zennmn.fluentplayer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutConfigTest {
    @Test
    fun roundTripSerializeAndDeserialize() {
        val original = HomeLayoutConfig(
            showStatsBanner = false,
            cards = listOf(
                HomeFeatureCard.PERSONAL_FM,
                HomeFeatureCard.DOWNLOADS,
                HomeFeatureCard.HEARTBEAT,
            ),
        )
        val raw = HomeLayoutConfig.serialize(original)
        val restored = HomeLayoutConfig.deserialize(raw)
        assertFalse(restored.showStatsBanner)
        assertEquals(original.cards, restored.cards)
    }

    @Test
    fun deserializeDeduplicatesAndFallsBack() {
        val dedup = HomeLayoutConfig.deserialize("1|fm,fm,daily,unknown")
        assertTrue(dedup.showStatsBanner)
        assertEquals(listOf(HomeFeatureCard.PERSONAL_FM, HomeFeatureCard.DAILY_RECOMMEND), dedup.cards)

        val empty = HomeLayoutConfig.deserialize("")
        assertTrue(empty.showStatsBanner)
        assertEquals(HomeLayoutConfig.DefaultCards, empty.cards)
    }
}
