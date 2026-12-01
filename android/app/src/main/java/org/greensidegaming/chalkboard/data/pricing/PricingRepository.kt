package org.greensidegaming.chalkboard.data.pricing

import org.greensidegaming.chalkboard.data.inbox.ocr.OcrLineItem
import org.greensidegaming.chalkboard.data.remote.ChalkboardApi

class PricingRepository(private val api: ChalkboardApi) {

    suspend fun typical(): Map<String, String> = runCatching {
        val res = api.getPrices()
        val body = res.body()
        if (res.isSuccessful && body != null) priceLabelsByItem(body.prices) else emptyMap()
    }.getOrDefault(emptyMap())

    suspend fun recordFromReceipt(items: List<OcrLineItem>, store: String, now: Long) {
        val observations = receiptObservations(items, store, now)
        if (observations.isEmpty()) return
        runCatching { api.recordPrices(RecordPricesRequest(observations)) }
    }
}

// receiptObservations is the 04->10 seam: OCR line items become price
// observations. Pure so the mapping/filtering is testable without Retrofit.
fun receiptObservations(items: List<OcrLineItem>, store: String, now: Long): List<PriceObservationDto> =
    items
        .filter { it.name.isNotBlank() && it.priceCents > 0 }
        .map {
            PriceObservationDto(
                item = it.name.trim(),
                store = store.trim(),
                priceCents = it.priceCents.toLong(),
                observedTs = now,
            )
        }
