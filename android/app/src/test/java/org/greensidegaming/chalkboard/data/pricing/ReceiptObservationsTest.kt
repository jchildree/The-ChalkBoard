package org.greensidegaming.chalkboard.data.pricing

import org.greensidegaming.chalkboard.data.inbox.ocr.OcrLineItem
import org.junit.Assert.assertEquals
import org.junit.Test

class ReceiptObservationsTest {

    @Test
    fun mapsOcrItemsIntoObservations() {
        val items = listOf(
            OcrLineItem(name = "  Milk ", quantity = 1, unit = "gal", priceCents = 320),
            OcrLineItem(name = "Eggs", quantity = 1, unit = "dozen", priceCents = 250),
        )

        val obs = receiptObservations(items, store = " Aldi ", now = 1000L)

        assertEquals(2, obs.size)
        assertEquals(
            PriceObservationDto(item = "Milk", store = "Aldi", priceCents = 320, observedTs = 1000L),
            obs[0],
        )
        assertEquals("Eggs", obs[1].item)
        assertEquals(250L, obs[1].priceCents)
    }

    @Test
    fun dropsBlankNamesAndNonPositivePrices() {
        val items = listOf(
            OcrLineItem(name = "   ", quantity = 1, unit = "", priceCents = 500),
            OcrLineItem(name = "Butter", quantity = 1, unit = "", priceCents = 0),
            OcrLineItem(name = "Bread", quantity = 1, unit = "", priceCents = 199),
        )

        val obs = receiptObservations(items, store = "", now = 5L)

        assertEquals(1, obs.size)
        assertEquals("Bread", obs[0].item)
        assertEquals("", obs[0].store)
    }
}
