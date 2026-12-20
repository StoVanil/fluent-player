package io.github.zennmn.fluentplayer.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerCustomActionsTest {
    @Test
    fun normalizeTopRight_alwaysEndsWithMoreEvenWhenEmpty() {
        assertEquals(listOf(PlayerActionButton.MORE), PlayerCustomActions.normalizeTopRightActions(emptyList()))
    }

    @Test
    fun normalizeTopRight_locksMoreAtEndAndCapsCustomAtTwo() {
        val result = PlayerCustomActions.normalizeTopRightActions(
            listOf(
                PlayerActionButton.MORE,
                PlayerActionButton.PURE_MODE,
                PlayerActionButton.QUEUE,
                PlayerActionButton.PURE_MODE,
                PlayerActionButton.SPEED,
                PlayerActionButton.AUDIO_TAGS,
            ),
        )
        assertEquals(
            listOf(PlayerActionButton.PURE_MODE, PlayerActionButton.QUEUE, PlayerActionButton.MORE),
            result,
        )
    }

    @Test
    fun normalizeBottom_fallsBackWhenEmptyAndDeduplicates() {
        assertEquals(
            PlayerCustomActions.DefaultBottomActions,
            PlayerCustomActions.normalizeBottomActions(emptyList()),
        )
        assertEquals(
            PlayerCustomActions.DefaultBottomActions,
            PlayerCustomActions.normalizeBottomActions(listOf(PlayerActionButton.MORE)),
        )
        val capped = PlayerCustomActions.normalizeBottomActions(
            listOf(
                PlayerActionButton.QUEUE,
                PlayerActionButton.QUEUE,
                PlayerActionButton.ONLINE_LYRICS,
                PlayerActionButton.AUDIO_TAGS,
                PlayerActionButton.IMPORT_LYRICS,
                PlayerActionButton.PURE_MODE,
                PlayerActionButton.SPEED,
            ),
        )
        assertEquals(
            listOf(
                PlayerActionButton.QUEUE,
                PlayerActionButton.ONLINE_LYRICS,
                PlayerActionButton.AUDIO_TAGS,
                PlayerActionButton.IMPORT_LYRICS,
                PlayerActionButton.PURE_MODE,
            ),
            capped,
        )
    }

    @Test
    fun serializeDeserialize_roundTripMatches() {
        val original = listOf(PlayerActionButton.PURE_MODE, PlayerActionButton.INCOGNITO, PlayerActionButton.QUEUE, PlayerActionButton.MORE)
        val raw = PlayerCustomActions.serializeActions(original)
        assertEquals(original, PlayerCustomActions.deserializeActions(raw))
        assertEquals(emptyList<PlayerActionButton>(), PlayerCustomActions.deserializeActions("unknown,invalid"))
    }

    @Test
    fun defaults_useLyricPickerAndDropStandaloneImportLyrics() {
        assertEquals("歌词选择", PlayerActionButton.ONLINE_LYRICS.label)
        assertEquals(false, PlayerActionButton.IMPORT_LYRICS in PlayerCustomActions.DefaultBottomActions)
    }
}
