package org.greensidegaming.chalkboard.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class PlusStatusLineTest {
    private val jan5 = LocalDate.of(2027, 1, 5).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun cancelledShowsEndDateAndResubscribe() {
        assertEquals("Ends Jan 5. Resubscribe to keep no ads, Chalky and community recipes.", plusStatusLine(true, jan5))
    }

    @Test
    fun activeShowsDate() {
        assertTrue(plusStatusLine(false, jan5).startsWith("Active through Jan 5."))
    }

    @Test
    fun unknownDateStillReads() {
        assertEquals("Thanks for supporting the family board.", plusStatusLine(false, 0))
        assertTrue(plusStatusLine(true, 0).startsWith("Ends at the end"))
    }
}
