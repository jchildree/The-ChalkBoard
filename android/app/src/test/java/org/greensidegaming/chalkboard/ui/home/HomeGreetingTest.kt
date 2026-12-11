package org.greensidegaming.chalkboard.ui.home

import org.greensidegaming.chalkboard.data.settings.greetingName
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeGreetingTest {

    @Test
    fun morningBoundaries() {
        assertEquals("Good morning, Joe", greetingFor(0, "Joe"))
        assertEquals("Good morning, Joe", greetingFor(11, "Joe"))
    }

    @Test
    fun afternoonBoundaries() {
        assertEquals("Good afternoon, Joe", greetingFor(12, "Joe"))
        assertEquals("Good afternoon, Joe", greetingFor(16, "Joe"))
    }

    @Test
    fun eveningBoundaries() {
        assertEquals("Good evening, Joe", greetingFor(17, "Joe"))
        assertEquals("Good evening, Joe", greetingFor(23, "Joe"))
    }

    @Test
    fun nameChoicesFollowTheSetting() {
        assertEquals("Joe", greetingName("name", "", "Joe Childree"))
        assertEquals("there", greetingName("name", "", null))
        assertEquals("Mama", greetingName("mama", "", "Joe"))
        assertEquals("Dad", greetingName("dad", "", "Joe"))
        assertEquals("Pops", greetingName("custom", " Pops ", "Joe"))
        assertEquals("Joe", greetingName("custom", "", "Joe"))
    }

    @Test
    fun iconFollowsSunriseAndSunset() {
        val sun = "\u2600\uFE0F"
        val moon = "\uD83C\uDF19"
        listOf(6, 12, 15).forEach { assertEquals(sun, timeOfDayIcon(it)) }
        listOf(16, 18, 19).forEach { assertEquals(sun + moon, timeOfDayIcon(it)) }
        listOf(20, 23, 0, 5).forEach { assertEquals(moon, timeOfDayIcon(it)) }
    }
}
