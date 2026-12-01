package org.greensidegaming.chalkboard.ui.cookbook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.greensidegaming.chalkboard.data.cookbook.RecipeEntity

// ponytail: visuals are derived from title/id, not stored, so no schema or
// sync change. Add an imageUrl field when real photos exist.

// Escapes keep this file ASCII (pre-commit blocks non-ASCII in source).
private const val PLATE = "\uD83C\uDF7D"

private val EMOJI_RULES = listOf(
    Regex("salad") to "\uD83E\uDD57",
    Regex("taco") to "\uD83C\uDF2E",
    Regex("soup|miso|\\bdal\\b") to "\uD83C\uDF72",
    Regex("burger") to "\uD83C\uDF54",
    Regex("sandwich|blt") to "\uD83E\uDD6A",
    Regex("shrimp|scampi") to "\uD83C\uDF64",
    Regex("salmon|fish") to "\uD83D\uDC1F",
    Regex("chicken") to "\uD83C\uDF57",
    Regex("beef|steak") to "\uD83E\uDD69",
    Regex("curry") to "\uD83C\uDF5B",
    Regex("rice|risotto") to "\uD83C\uDF5A",
    Regex("pasta|spaghetti|linguine|carbonara|aglio") to "\uD83C\uDF5D",
    Regex("pancake") to "\uD83E\uDD5E",
    Regex("oat") to "\uD83E\uDD63",
    Regex("egg|omelette|shakshuka") to "\uD83C\uDF73",
    Regex("smoothie|banana") to "\uD83C\uDF4C",
    Regex("avocado|guacamole") to "\uD83E\uDD51",
    Regex("vegetable|veggie") to "\uD83E\uDD66",
)

// Pastel pairs taken from the v2 prototype recipe cards.
private val GRADIENTS = listOf(
    Color(0xFFF0E4C9) to Color(0xFFE4CB8F),
    Color(0xFFF3D9C9) to Color(0xFFE0A98A),
    Color(0xFFD9E8D2) to Color(0xFFA8C79B),
    Color(0xFFE2D3F3) to Color(0xFFB79ADF),
    Color(0xFFD6E6F2) to Color(0xFF9CC0DD),
    Color(0xFFF5D7E0) to Color(0xFFDDA0B5),
)

internal fun recipeEmoji(title: String): String {
    val t = title.lowercase()
    return EMOJI_RULES.firstOrNull { (re, _) -> re.containsMatchIn(t) }?.second ?: PLATE
}

internal fun recipeGradientIndex(id: String): Int = Math.floorMod(id.hashCode(), GRADIENTS.size)

private val SERVINGS_META = Regex(">>\\s*servings:\\s*(\\d+)")

// Seeded rows carry servings only in the Cooklang header, parsed is null.
internal fun recipeServings(r: RecipeEntity): Int =
    r.parsed?.servings?.takeIf { it > 0 }
        ?: SERVINGS_META.find(r.cookSource)?.groupValues?.get(1)?.toIntOrNull()
        ?: 0

@Composable
internal fun RecipeTile(id: String, title: String, size: Dp = 56.dp, imageUrl: String = "") {
    val (a, b) = GRADIENTS[recipeGradientIndex(id)]
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(a, b)))
            // Decorative: the title next to it already names the recipe.
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(text = recipeEmoji(title), fontSize = (size.value * 0.5f).sp)
        if (imageUrl.isNotEmpty()) RecipePhoto(imageUrl, Modifier.fillMaxSize())
    }
}
