package io.github.zennmn.fluentplayer.core

import io.github.zennmn.fluentplayer.service.computeRemainingSleepTimerMs
import org.junit.Assert.assertEquals
import org.junit.Test

class StartupAndSleepTimerTest {
    @Test
    fun appStartDestination_fromIdFallsBackToLibrary() {
        assertEquals(AppStartDestination.LIBRARY, AppStartDestination.fromId(null))
        assertEquals(AppStartDestination.LIBRARY, AppStartDestination.fromId("unknown"))
        assertEquals(AppStartDestination.NETEASE_SEARCH, AppStartDestination.fromId("ncm_search"))
        assertEquals(AppStartDestination.NOW_PLAYING, AppStartDestination.fromId("now_playing"))
        assertEquals(AppStartDestination.LAST_VISITED, AppStartDestination.fromId("last_visited"))
    }

    @Test
    fun resolveInitialNavigation_coversAllSixModes() {
        assertEquals(Triple(0, 0, false), resolveInitialNavigation(AppStartDestination.LIBRARY, 2, 1, true))
        assertEquals(Triple(1, 0, false), resolveInitialNavigation(AppStartDestination.NETEASE_RECOMMEND, 0, 2, true))
        assertEquals(Triple(1, 1, false), resolveInitialNavigation(AppStartDestination.NETEASE_SEARCH, 0, 0, false))
        assertEquals(Triple(1, 2, false), resolveInitialNavigation(AppStartDestination.NETEASE_PLAYLISTS, 0, 0, true))
        assertEquals(Triple(1, 2, true), resolveInitialNavigation(AppStartDestination.NOW_PLAYING, 1, 2, true))
        assertEquals(Triple(1, 2, false), resolveInitialNavigation(AppStartDestination.NOW_PLAYING, 1, 2, false))
        assertEquals(Triple(2, 1, false), resolveInitialNavigation(AppStartDestination.LAST_VISITED, 2, 1, true))
        assertEquals(Triple(2, 0, false), resolveInitialNavigation(AppStartDestination.LAST_VISITED, 99, -3, false))
    }

    @Test
    fun computeRemainingSleepTimerMs_handlesDozeTimeJumps() {
        assertEquals(0L, computeRemainingSleepTimerMs(0L, 10_000L))
        assertEquals(120_000L, computeRemainingSleepTimerMs(300_000L, 180_000L))
        assertEquals(0L, computeRemainingSleepTimerMs(300_000L, 300_000L))
        assertEquals(0L, computeRemainingSleepTimerMs(300_000L, 950_000L))
    }
}
