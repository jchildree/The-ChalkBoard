package org.greensidegaming.chalkboard.ui.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TourCardsTest {
    @Test
    fun adultsSeeEveryButtonOnce() {
        assertEquals(TourFocus.entries.toList().sorted(), tourStops(isKid = false).map { it.focus }.sorted())
    }

    @Test
    fun kidsSkipTheTabsTheyDoNotHave() {
        val focuses = tourStops(isKid = true).map { it.focus }
        assertFalse(TourFocus.FAMILY in focuses || TourFocus.COOKBOOK in focuses)
        assertTrue(TourFocus.HOME in focuses && TourFocus.MORE in focuses)
    }

    @Test
    fun copyIsPlainAscii() {
        (tourStops(true) + tourStops(false)).forEach { stop ->
            assertTrue(stop.title, (stop.title + stop.note).all { it.code < 128 })
        }
    }
}
