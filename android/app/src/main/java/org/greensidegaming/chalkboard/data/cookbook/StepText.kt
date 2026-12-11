package org.greensidegaming.chalkboard.data.cookbook

private val SPACES = Regex("""\s+""")

/** Joins a step's parts into text, scaling ingredient amounts: "Add @flour{2%cups}" -> "Add 2 cups flour". */
fun renderStep(parts: List<ParsedStepPartDto>, factor: Double): String =
    parts.joinToString("") { part ->
        when (part.kind) {
            "ingredient" -> {
                // Cooklang reads a bare "@salt" as quantity 1 with no unit; that is no amount.
                val hasAmount = part.quantity > 0 && (part.unit.isNotBlank() || part.quantity != 1.0)
                if (hasAmount) {
                    listOf(formatAmount(part.quantity * factor), part.unit, part.text).filter { it.isNotBlank() }.joinToString(" ")
                } else {
                    part.text
                }
            }
            "timer" -> if (part.quantity > 0) "${formatAmount(part.quantity)} ${part.unit}".trim() else part.text
            else -> part.text
        }
    }.replace(SPACES, " ").trim()
