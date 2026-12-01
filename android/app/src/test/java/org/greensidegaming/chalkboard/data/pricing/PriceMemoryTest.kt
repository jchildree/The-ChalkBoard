package org.greensidegaming.chalkboard.data.pricing

import org.junit.Assert.assertEquals
import org.junit.Test

class PriceMemoryTest {

    @Test
    fun formatsDollarsWithStore() {
        assertEquals("usually $3.20 at Aldi", priceMemoryLabel(320, "Aldi"))
    }

    @Test
    fun omitsStoreWhenBlank() {
        assertEquals("usually $3.20", priceMemoryLabel(320, "  "))
    }

    @Test
    fun emptyForNonPositivePrice() {
        assertEquals("", priceMemoryLabel(0, "Aldi"))
        assertEquals("", priceMemoryLabel(-5, "Aldi"))
    }

    @Test
    fun labelsMapKeyedByLowercasedItem() {
        val labels = priceLabelsByItem(
            listOf(
                TypicalPriceDto(item = "Milk", store = "Aldi", priceCents = 320),
                TypicalPriceDto(item = "Eggs", store = "", priceCents = 0),
            )
        )
        assertEquals("usually $3.20 at Aldi", labels["milk"])
        assertEquals(null, labels["eggs"])
    }
}
