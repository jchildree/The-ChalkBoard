package org.greensidegaming.chalkboard.data.cookbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedTimerTest {
    @Test
    fun survivesSaveAndCountsDownFromTheClock() {
        val timer = SavedTimer(endAtMillis = 10_000, totalSeconds = 600, text = "Soup - simmer | stir")
        assertEquals(timer, SavedTimer.decode(timer.encode()))
        assertEquals(10, timer.secondsLeft(now = 0))
        assertEquals(1, timer.secondsLeft(now = 9_999))
        assertEquals(0, timer.secondsLeft(now = 10_000))
        assertEquals(0, timer.secondsLeft(now = 99_000))
        assertNull(SavedTimer.decode("garbage"))
    }
}
