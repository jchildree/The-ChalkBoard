package com.chalkboard.app.data.cookbook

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
}
