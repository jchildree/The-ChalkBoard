package org.greensidegaming.chalkboard.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {
    private val purple = Color(0xFF5B3A9B)

    @Test
    fun zeroShiftKeepsColor() {
        assertEquals(purple, shiftHue(purple, 0f))
    }

    @Test
    fun fullTurnReturnsOriginal() {
        val back = shiftHue(shiftHue(purple, 180f), 180f)
        assertTrue(Math.abs(back.red - purple.red) < 0.01f && Math.abs(back.green - purple.green) < 0.01f && Math.abs(back.blue - purple.blue) < 0.01f)
    }

    @Test
    fun greysAreUnchanged() {
        val grey = Color(0xFF808080)
        assertEquals(grey, shiftHue(grey, 90f))
    }

    @Test
    fun shiftKeepsBrightness() {
        val green = shiftHue(purple, -125f)
        assertEquals(maxOf(purple.red, purple.green, purple.blue), maxOf(green.red, green.green, green.blue), 0.01f)
    }
}
