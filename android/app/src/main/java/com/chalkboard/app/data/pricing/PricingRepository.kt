package com.chalkboard.app.data.pricing

import com.chalkboard.app.data.inbox.ocr.OcrLineItem
import com.chalkboard.app.data.remote.ChalkboardApi

class PricingRepository(private val api: ChalkboardApi) {

    suspend fun typical(): Map<String, String> = runCatching {
        val res = api.getPrices()
        val body = res.body()
        if (res.isSuccessful && body != null) priceLabelsByItem(body.prices) else emptyMap()
    }.getOrDefault(emptyMap())

    suspend fun recordFromReceipt(items: List<OcrLineItem>, store: String, now: Long) {
        val observations = items
            .filter { it.name.isNotBlank() && it.priceCents > 0 }
            .map {
                PriceObservationDto(
                    item = it.name.trim(),
                    store = store.trim(),
                    priceCents = it.priceCents.toLong(),
                    observedTs = now,
                )
            }
        if (observations.isEmpty()) return
        runCatching { api.recordPrices(RecordPricesRequest(observations)) }
    }
}
