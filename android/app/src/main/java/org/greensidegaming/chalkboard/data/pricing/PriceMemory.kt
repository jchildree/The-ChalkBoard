package org.greensidegaming.chalkboard.data.pricing

import java.util.Locale

fun priceMemoryLabel(cents: Long, store: String): String {
    if (cents <= 0) return ""
    val dollars = String.format(Locale.US, "$%,.2f", cents / 100.0)
    val place = store.trim()
    return if (place.isEmpty()) "usually $dollars" else "usually $dollars at $place"
}

fun typicalByItem(list: List<TypicalPriceDto>): Map<String, TypicalPriceDto> =
    list.associateBy { it.item.trim().lowercase() }

fun priceLabelsByItem(list: List<TypicalPriceDto>): Map<String, String> =
    typicalByItem(list).mapValues { (_, t) -> priceMemoryLabel(t.priceCents, t.store) }
        .filterValues { it.isNotEmpty() }
