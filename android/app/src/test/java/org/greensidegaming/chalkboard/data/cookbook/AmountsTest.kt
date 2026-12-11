package org.greensidegaming.chalkboard.data.cookbook

import org.junit.Assert.assertEquals
import org.junit.Test

class AmountsTest {

    @Test
    fun decimalsReadAsKitchenFractions() {
        assertEquals("1/3", formatAmount(0.3333333333333333))
        assertEquals("2/3", formatAmount(0.6666666666666666))
        assertEquals("1 1/2", formatAmount(1.5))
        assertEquals("2", formatAmount(1.999999))
        assertEquals("250", formatAmount(250.0))
        assertEquals("0.05", formatAmount(0.05))
        assertEquals("2.43", formatAmount(2.4321))
    }

    @Test
    fun fractionsCanBeReadBack() {
        assertEquals(1.5 to "cup", parseAmount("1 1/2 cup"))
        assertEquals(0.25 to "", parseAmount("1/4"))
        assertEquals("1/3 cup", tidyQuantity("0.3333333333333333 cup"))
        assertEquals("a bunch", tidyQuantity("a bunch"))
    }

    @Test
    fun `scaleLine reads unicode fractions and ranges`() {
        assertEquals("3 cups flour", scaleLine("1\u00bd cups flour", 2.0))
        assertEquals("4-6 cloves garlic", scaleLine("2-3 cloves garlic", 2.0))
    }
}
