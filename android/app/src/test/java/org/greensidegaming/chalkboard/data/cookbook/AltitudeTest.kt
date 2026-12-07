package org.greensidegaming.chalkboard.data.cookbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AltitudeTest {
    @Test
    fun classifiesIngredients() {
        assertEquals(Altitude.Kind.Leavening, Altitude.kindOf("Baking powder"))
        assertEquals(Altitude.Kind.Leavening, Altitude.kindOf("baking soda"))
        assertEquals(Altitude.Kind.Sugar, Altitude.kindOf("brown sugar"))
        assertEquals(Altitude.Kind.Flour, Altitude.kindOf("all-purpose flour"))
        assertEquals(Altitude.Kind.Liquid, Altitude.kindOf("whole milk"))
        assertEquals(Altitude.Kind.Liquid, Altitude.kindOf("water"))
        assertNull(Altitude.kindOf("water chestnuts"))
        assertNull(Altitude.kindOf("coconut milk"))
        assertNull(Altitude.kindOf("butter"))
        assertNull(Altitude.kindOf("eggs"))
    }

    @Test
    fun bakingNeedsFlourAndSomethingToRiseOrSweeten() {
        assertTrue(Altitude.isBaking(listOf("flour", "sugar", "eggs")))
        assertTrue(Altitude.isBaking(listOf("flour", "baking powder", "milk")))
        assertTrue(Altitude.isBaking(listOf("bread flour", "yeast", "water")))
        assertFalse(Altitude.isBaking(listOf("flour", "butter", "milk")))
        assertFalse(Altitude.isBaking(listOf("sugar", "lemon", "water")))
    }

    @Test
    fun adjustsLinesByTier() {
        assertEquals("1 1/4 tsp baking powder", Altitude.adjustLine("1 1/2 tsp baking powder", 5000))
        assertEquals("7/8 cup sugar", Altitude.adjustLine("1 cup sugar", 7000))
        assertEquals(1.25, Altitude.adjustAmount("baking powder", 1.5, 5000), 0.0001)
        assertEquals("2 eggs", Altitude.adjustLine("2 eggs", 5000))
        assertEquals("salt", Altitude.adjustLine("salt", 5000))
    }

    @Test
    fun factorsGrowWithAltitude() {
        val l = listOf(3000, 5000, 7000, 9000).map { Altitude.factor(Altitude.Kind.Leavening, it) }
        assertEquals(l.sortedDescending(), l)
        val w = listOf(3000, 5000, 7000, 9000).map { Altitude.factor(Altitude.Kind.Liquid, it) }
        assertEquals(w.sorted(), w)
    }

    @Test
    fun belowThresholdIsNotHigh() {
        assertFalse(Altitude.isHigh(null))
        assertFalse(Altitude.isHigh(0))
        assertTrue(Altitude.isHigh(3000))
    }

    @Test
    fun scaleLineMultipliesTheLeadingAmount() {
        assertEquals("3 cups flour", scaleLine("2 cups flour", 1.5))
        assertEquals("1 1/2 tsp salt", scaleLine("1 tsp salt", 1.5))
        assertEquals("salt to taste", scaleLine("salt to taste", 2.0))
        assertEquals("2 cups flour", scaleLine("2 cups flour", 1.0))
    }
}
