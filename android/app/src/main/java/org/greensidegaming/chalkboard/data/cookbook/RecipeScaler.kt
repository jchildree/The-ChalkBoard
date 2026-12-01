package org.greensidegaming.chalkboard.data.cookbook

fun scaleParsed(parsed: ParsedRecipeDto, factor: Double): ParsedRecipeDto {
    if (factor <= 0.0) return parsed
    return parsed.copy(
        ingredients = parsed.ingredients.map { it.copy(quantity = it.quantity * factor) },
        cookware = parsed.cookware.map { it.copy(quantity = it.quantity * factor) },
    )
}
