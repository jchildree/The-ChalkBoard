package org.greensidegaming.chalkboard.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class ChalkWidgetTest {
    @Test
    fun longSectionsAreCutWithACount() {
        val five = listOf("a", "b", "c", "d", "e")
        assertEquals(listOf("none"), capLines(emptyList(), 3, "none"))
        assertEquals(five, capLines(five, 5, "none"))
        assertEquals(listOf("a", "b", "+3 more"), capLines(five, 3, "none"))
    }
}
