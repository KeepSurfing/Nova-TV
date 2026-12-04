package dev.plume

import android.view.KeyEvent
import org.junit.Assert.*
import org.junit.Test

class NovaPlatformHelpersTest {
    @Test fun tvEntriesTakePrecedenceAndPhoneOnlyAppsRemain() {
        val tv = listOf("both" to "tv", "tv-only" to "tv")
        val other = listOf("both" to "phone", "phone-only" to "phone")
        assertEquals(tv + ("phone-only" to "phone"), preferTvApps(tv, other) { it.first })
    }

    @Test fun onlyReadableSeasonAndEpisodeNumbersShow() {
        assertEquals("5", displayNumber("5"))
        assertEquals("12", displayNumber(" 12 "))
        assertEquals("1A", displayNumber("1A"))
        // What Alder stores: a letter and an encoded blob. Neither prints, so the card shows only the time left.
        assertEquals(null, displayNumber("e"))
        assertEquals(null, displayNumber("eyJzIjoidHYiLCJrIjoidHUgaGkgcmUgZGlsIG1laW4iLCJ0IjoidHUgaGkgcmUgZGlsIG1laW4ifQ"))
        assertEquals(null, displayNumber(""))
        assertEquals(null, displayNumber(null))
    }

    @Test fun idUsesBothCodesWhenAvailable() {
        assertEquals("k183s398", KeyIdentity.id(KeyEvent.KEYCODE_PROG_RED, 398))
        assertEquals("k183", KeyIdentity.id(KeyEvent.KEYCODE_PROG_RED, 0))
        assertEquals("s398", KeyIdentity.id(KeyEvent.KEYCODE_UNKNOWN, 398))
    }

    @Test fun espnTimeReads() = assertEquals(1_794_765_600_000L, sportsTime("2026-11-15T18:00Z"))

    @Test fun badTimeIsZero() = assertEquals(0L, sportsTime("soon"))

    @Test fun datesJoinLeagueQuery() = assertEquals("?groups=80&dates=20261115", sportsQuery("groups=80", "20261115"))

    @Test fun datesAlone() = assertEquals("?dates=20261115", sportsQuery("", "20261115"))

    @Test fun noQueryNoMark() = assertEquals("", sportsQuery("", null))
}
