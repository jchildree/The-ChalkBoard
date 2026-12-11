package org.greensidegaming.chalkboard.data.cookbook

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

// The fractions found on measuring cups and spoons.
private val FRACTIONS = listOf(
    0.0 to "", 0.125 to "1/8", 1.0 / 6 to "1/6", 0.25 to "1/4", 1.0 / 3 to "1/3", 0.375 to "3/8",
    0.5 to "1/2", 0.625 to "5/8", 2.0 / 3 to "2/3", 0.75 to "3/4", 5.0 / 6 to "5/6", 0.875 to "7/8", 1.0 to "",
)
private const val TOLERANCE = 0.01

/** 0.333... -> "1/3", 1.5 -> "1 1/2". Amounts that match no kitchen fraction keep two decimals. */
fun formatAmount(value: Double): String {
    if (value < 0) return "-" + formatAmount(-value)
    var whole = floor(value).toLong()
    val rest = value - whole
    val (fraction, text) = FRACTIONS.minBy { abs(it.first - rest) }
    if (abs(fraction - rest) > TOLERANCE || (value > 0 && whole == 0L && fraction == 0.0)) {
        return ((value * 100).roundToLong() / 100.0).toString().removeSuffix(".0")
    }
    if (fraction == 1.0) whole += 1
    return when {
        text.isEmpty() -> whole.toString()
        whole == 0L -> text
        else -> "$whole $text"
    }
}

private val AMOUNT = Regex("""^(?:(\d+)\s+)?(\d+)/(\d+)(?=\s|$)""")

/** Reads a leading "2", "1.5", "1/3" or "1 1/2" and returns it with the rest of the text. */
fun parseAmount(text: String): Pair<Double, String>? {
    val trimmed = expandVulgar(text).trim()
    AMOUNT.find(trimmed)?.let { match ->
        val (whole, top, bottom) = match.destructured
        if (bottom.toDouble() == 0.0) return null
        val amount = (whole.toDoubleOrNull() ?: 0.0) + top.toDouble() / bottom.toDouble()
        return amount to trimmed.substring(match.range.last + 1).trim()
    }
    val amount = trimmed.substringBefore(' ').toDoubleOrNull() ?: return null
    return amount to trimmed.substringAfter(' ', "").trim()
}

/** Rewrites a stored quantity such as "0.3333333333333333 cup" for display. */
fun tidyQuantity(text: String): String {
    val (amount, rest) = parseAmount(text) ?: return text
    return "${formatAmount(amount)} $rest".trim()
}

private val VULGAR = mapOf(
    '\u00bd' to " 1/2", '\u00bc' to " 1/4", '\u00be' to " 3/4", '\u2153' to " 1/3", '\u2154' to " 2/3",
    '\u215b' to " 1/8", '\u215c' to " 3/8", '\u215d' to " 5/8", '\u215e' to " 7/8", '\u2159' to " 1/6", '\u215a' to " 5/6",
)

/** "1\u00bd cups" -> "1 1/2 cups" so the fraction parser can read it. */
private fun expandVulgar(text: String): String =
    if (text.none { it in VULGAR }) text else text.map { VULGAR[it] ?: it.toString() }.joinToString("")

private val RANGE_LINE = Regex("""^(\d+(?:\.\d+)?)\s*(?:-|\u2013|to)\s*(\d+(?:\.\d+)?)\s+(.*)$""")

/** "2 cups flour" at factor 1.5 -> "3 cups flour". Lines with no leading amount are kept. */
fun scaleLine(line: String, factor: Double): String {
    if (factor == 1.0) return line
    RANGE_LINE.find(line.trim())?.let { m ->
        val (low, high, rest) = m.destructured
        return "${formatAmount(low.toDouble() * factor)}-${formatAmount(high.toDouble() * factor)} $rest"
    }
    val (amount, rest) = parseAmount(line) ?: return line
    return "${formatAmount(amount * factor)} $rest".trim()
}
