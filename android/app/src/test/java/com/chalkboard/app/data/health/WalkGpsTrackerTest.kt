package com.chalkboard.app.data.health

import org.junit.Assert.assertEquals
import org.junit.Test

class WalkGpsTrackerTest {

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
