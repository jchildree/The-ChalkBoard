package org.greensidegaming.chalkboard.ui.onboarding

import org.greensidegaming.chalkboard.data.settings.isTourPending
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TourCardsTest {
    @Test
    fun hasEightCardsOneForEachTabAndTheBarsAndWelcome() {
        assertEquals(8, tourCards.size)
        val focuses = tourCards.map { it.focus }
        assertTrue(focuses.containsAll(listOf(TourFocus.HOME, TourFocus.FAMILY, TourFocus.COOKBOOK, TourFocus.CALENDAR, TourFocus.HEALTH)))
    }

    @Test
    fun topBarCardSaysChalkyNeedsPlus() {
        val top = tourCards.single { it.focus == TourFocus.TOP_BAR }
        assertTrue(top.bullets.any { it.contains("Chalky") && it.contains("(Plus)") })
    }

    @Test
    fun familyCardSaysKidsAskAndAdultsApprove() {
        val family = tourCards.single { it.focus == TourFocus.FAMILY }
        assertTrue(family.bullets.any { it.contains("Kids ask") && it.contains("Adults approve") })
    }

    @Test
    fun cardTextIsAscii() {
        tourCards.flatMap { listOf(it.title) + it.bullets }.forEach { assertTrue(it, it.all { c -> c.code < 128 }) }
    }

    // Only a new signup (explicit false) or a Settings replay sees the tour; people from before it existed do not.
    @Test
    fun onlyAnExplicitFalseMeansTheTourIsPending() {
        assertTrue(isTourPending(false))
        assertFalse(isTourPending(true))
        assertFalse(isTourPending(null))
    }
}
