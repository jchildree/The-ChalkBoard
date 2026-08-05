package com.chalkboard.app.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeGreetingTest {

    @Test
    fun morningBoundaries() {
        assertEquals("Good morning, mama", greetingFor(0))
        assertEquals("Good morning, mama", greetingFor(11))
    }

    @Test
    fun afternoonBoundaries() {
        assertEquals("Good afternoon, mama", greetingFor(12))
        assertEquals("Good afternoon, mama", greetingFor(16))
    }

    @Test
    fun eveningBoundaries() {
        assertEquals("Good evening, mama", greetingFor(17))
        assertEquals("Good evening, mama", greetingFor(23))
    }
}
