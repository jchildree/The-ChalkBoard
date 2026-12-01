package org.greensidegaming.chalkboard.data.health

import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Test

class WalkGpsTrackerTest {

    @Test
    fun poorFixesAndStandingJitterAreIgnored() {
        assertTrue(isUsableFix(8f))
        assertFalse(isUsableFix(60f))
        assertFalse(isRealMove(3f))
        assertTrue(isRealMove(6f))
    }

    @Test
    fun `zero meters is zero miles`() {
        assertEquals(0.0, metersToMiles(0.0), 0.0)
    }

    @Test
    fun `one mile in meters converts to one mile`() {
        assertEquals(1.0, metersToMiles(1609.344), 1e-9)
    }

    @Test
    fun `arbitrary distance converts correctly`() {
        assertEquals(5.0, metersToMiles(8046.72), 1e-9)
    }
}
