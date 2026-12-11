package org.greensidegaming.chalkboard.data.cookbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerExtractorTest {

    @Test
    fun `single minute duration`() {
        val result = extractTimers("Simmer for 10 minutes until reduced")
        assertEquals(1, result.size)
        assertEquals(600L, result[0].seconds)
    }

    @Test
    fun `two minute durations`() {
        val result = extractTimers("Sear 3 minutes per side, then rest 10 minutes")
        assertEquals(2, result.size)
        assertEquals(180L, result[0].seconds)
        assertEquals(600L, result[1].seconds)
    }

    @Test
    fun `combined hours and minutes`() {
        val result = extractTimers("Bake for 1 hour 15 minutes")
        assertEquals(1, result.size)
        assertEquals(4500L, result[0].seconds)
    }

    @Test
    fun `a range is one timer`() {
        listOf(
            "Bake for 45 minutes to 55 minutes, until golden" to (2700L to 3300L),
            "cookies just begin to brown, 20-22 minutes" to (1200L to 1320L),
            "cook 45 seconds to 1 minute or until done" to (45L to 60L),
            "Refrigerate 45 minutes to 1 hour" to (2700L to 3600L),
        ).forEach { (text, range) ->
            val timer = extractTimers(text).single()
            assertTrue(text, timer.isRange)
            assertEquals(text, range, timer.minSeconds to timer.maxSeconds)
            assertEquals(text, range.first, timer.seconds)
        }
    }

    @Test
    fun `range choices include both ends`() {
        assertEquals((45..55).map { it * 60L }, rangeChoices(2700, 3300))
        assertEquals(listOf(60L, 75L, 90L, 105L, 120L), rangeChoices(60, 120))
        assertEquals(50400L, rangeChoices(14400, 50400).last())
    }

    @Test
    fun `no duration`() {
        val result = extractTimers("No duration here")
        assertTrue(result.isEmpty())
    }

    @Test
    fun `number not followed by time unit`() {
        val result = extractTimers("Add 2 cups flour")
        assertTrue(result.isEmpty())
    }

    @Test
    fun `seconds pattern`() {
        val result = extractTimers("Rest for 30 seconds")
        assertEquals(1, result.size)
        assertEquals(30L, result[0].seconds)
    }

    @Test
    fun `hours only`() {
        val result = extractTimers("Marinate for 2 hours")
        assertEquals(1, result.size)
        assertEquals(7200L, result[0].seconds)
    }

    @Test
    fun `fallback label when duration is sole context`() {
        val result = extractTimers("10 minutes")
        assertEquals(1, result.size)
        assertEquals("Timer 1", result[0].label)
    }

    @Test
    fun `label includes surrounding words`() {
        val result = extractTimers("Simmer for 10 minutes until reduced")
        val label = result[0].label
        assertTrue("label should reference simmer context: $label", label.contains("10 minutes", ignoreCase = true))
    }

    @Test
    fun highOrLowSettingsAreSeparateTimersNotARange() {
        listOf(
            "Cook on high for 3 hours or on low for 6 hours.",
            "Cook on high 3 hours or 6 hours on low.",
        ).forEach { text ->
            val timers = extractTimers(text)
            assertEquals(text, listOf("High setting" to 10800L, "Low setting" to 21600L), timers.map { it.label to it.seconds })
            assertEquals(text, false, timers.any { it.isRange })
        }
        assertEquals(true, extractTimers("Bake 20 or 25 minutes.").single().isRange)
    }

    @Test
    fun `storage times are not timers`() {
        listOf(
            "Leftovers can be stored for 24 hours in the refrigerator",
            "Store in an airtight container for up to 48 hours",
            "Refrigerate for up to 12 hours",
        ).forEach { assertEquals(it, 0, extractTimers(it).size) }
        assertEquals(1, extractTimers("Refrigerate dough 2 hours until firm").size)
        assertEquals(1, extractTimers("Bake 20 minutes. Store leftovers up to 24 hours.").size)
    }
}
