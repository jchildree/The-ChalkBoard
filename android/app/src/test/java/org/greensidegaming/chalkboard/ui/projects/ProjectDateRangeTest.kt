package org.greensidegaming.chalkboard.ui.projects

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProjectDateRangeTest {

    @Test
    fun bothDatesFormatAsRange() {
        assertEquals("Jul 4 - Jul 11", dateRange("2026-07-04", "2026-07-11"))
    }

    @Test
    fun startOnlyReturnsStart() {
        assertEquals("Jul 4", dateRange("2026-07-04", null))
    }

    @Test
    fun endOnlyReturnsEnd() {
        assertEquals("Jul 11", dateRange(null, "2026-07-11"))
    }

    @Test
    fun noDatesReturnsNull() {
        assertNull(dateRange(null, null))
        assertNull(dateRange("", "   "))
    }

    @Test
    fun malformedDatePassesThroughRaw() {
        assertEquals("not-a-date", formatDate("not-a-date"))
        assertEquals("2026-13-40", formatDate("2026-13-40"))
    }
}
