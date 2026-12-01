package org.greensidegaming.chalkboard.data.shopping

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MergeQuantityTest {
    @Test
    fun sumsMatchingUnits() {
        assertEquals("3 tbsp", mergeQuantity("2 tbsp", "1 tbsp"))
        assertEquals("5", mergeQuantity("4", "1"))
        assertEquals("1 1/2 cup", mergeQuantity("1 cup", "0.5 cup"))
        assertEquals("1 cup", mergeQuantity("2/3 cup", "1/3 cup"))
    }

    @Test
    fun singularAndPluralUnitsMatch() {
        assertEquals("5 cloves", mergeQuantity("1 clove", "4 cloves"))
        assertEquals("5 cloves", mergeQuantity("4 cloves", "1 clove"))
    }

    @Test
    fun incompatibleOrMissingQuantitiesAreNotMerged() {
        assertNull(mergeQuantity("2 tbsp", "1 tsp"))
        assertNull(mergeQuantity("", "1 tsp"))
        assertNull(mergeQuantity("a bunch", "1"))
        assertNull(mergeQuantity("1", "1 cup"))
    }

    @Test
    fun negativeDeltaSubtracts() {
        assertEquals("4", mergeQuantity("6", "-2"))
        assertNull(mergeQuantity("5 cloves", "3"))
        assertNull(mergeQuantity("2 tbsp", "-1"))
    }
}
