package org.greensidegaming.chalkboard.data.cookbook

/**
 * High-altitude baking changes. Amounts follow the USDA high-altitude baking guide, averaged
 * per tier: leavening, sugar and flour go down or up a little, liquid goes up. The oven and
 * timing changes cannot be calculated from a recipe, so they are shown as tips.
 */
object Altitude {
    const val MIN_FEET = 3000

    /** What Settings and the prompt offer: feet, where 0 means below 3,000 ft. */
    val CHOICES: List<Pair<Int, String>> = listOf(
        0 to "Below 3,000 ft",
        3000 to "3,000 ft",
        5000 to "5,000 ft",
        7000 to "7,000 ft",
        9000 to "9,000+ ft",
    )

    enum class Kind { Leavening, Sugar, Liquid, Flour }

    fun isHigh(feet: Int?): Boolean = feet != null && feet >= MIN_FEET

    private fun tier(feet: Int): Int = when {
        feet >= 9000 -> 9000
        feet >= 7000 -> 7000
        feet >= 5000 -> 5000
        else -> 3000
    }

    private val NOT_LIQUID = Regex("""chestnut|coconut|condensed|evaporated|powdered""")
    private val LIQUID = Regex("""\b(milk|buttermilk|water|juice)\b""")

    fun kindOf(name: String): Kind? {
        val n = name.lowercase()
        return when {
            "baking powder" in n || "baking soda" in n || "bicarbonate" in n -> Kind.Leavening
            "sugar" in n -> Kind.Sugar
            "flour" in n -> Kind.Flour
            LIQUID.containsMatchIn(n) && !NOT_LIQUID.containsMatchIn(n) -> Kind.Liquid
            else -> null
        }
    }

    /** Multiplier for one kind of ingredient. */
    fun factor(kind: Kind, feet: Int): Double = when (tier(feet)) {
        3000 -> when (kind) { Kind.Leavening -> 0.875; Kind.Sugar -> 0.97; Kind.Liquid -> 1.09; Kind.Flour -> 1.0 }
        5000 -> when (kind) { Kind.Leavening -> 0.81; Kind.Sugar -> 0.94; Kind.Liquid -> 1.19; Kind.Flour -> 1.03 }
        7000 -> when (kind) { Kind.Leavening -> 0.75; Kind.Sugar -> 0.875; Kind.Liquid -> 1.22; Kind.Flour -> 1.05 }
        else -> when (kind) { Kind.Leavening -> 0.65; Kind.Sugar -> 0.85; Kind.Liquid -> 1.25; Kind.Flour -> 1.07 }
    }

    fun factor(name: String, feet: Int): Double = kindOf(name)?.let { factor(it, feet) } ?: 1.0

    /** Flour plus something that rises or sweetens: cakes, cookies, muffins, breads, pancakes. */
    fun isBaking(ingredientNames: List<String>): Boolean {
        val kinds = ingredientNames.mapNotNull { kindOf(it) }.toSet()
        val yeast = ingredientNames.any { "yeast" in it.lowercase() }
        return Kind.Flour in kinds && (Kind.Leavening in kinds || Kind.Sugar in kinds || yeast)
    }

    fun boils(steps: List<String>): Boolean =
        steps.any { s -> s.lowercase().let { "boil" in it || "simmer" in it } }

    /** The adjusted amount for one ingredient, rounded to the nearest 1/8 so it can be measured. */
    fun adjustAmount(name: String, quantity: Double, feet: Int): Double {
        val f = factor(name, feet)
        if (f == 1.0 || quantity <= 0.0) return quantity
        return (Math.round(quantity * f * 8) / 8.0).coerceAtLeast(0.125)
    }

    /** Rewrites a plain ingredient line such as "1 1/2 tsp baking powder". Lines with no leading amount are kept. */
    fun adjustLine(line: String, feet: Int): String {
        if (factor(line, feet) == 1.0) return line
        val (amount, rest) = parseAmount(line) ?: return line
        return "${formatAmount(adjustAmount(line, amount, feet))} $rest".trim()
    }

    private fun percent(f: Double): Int = kotlin.math.abs(((f - 1.0) * 100).let { Math.round(it).toInt() })

    /** What Apply changes, one short line per kind of ingredient. */
    fun changes(feet: Int): List<String> = buildList {
        add("Baking powder and soda: about ${percent(factor(Kind.Leavening, feet))}% less")
        add("Sugar: about ${percent(factor(Kind.Sugar, feet))}% less")
        add("Milk, water and juice: about ${percent(factor(Kind.Liquid, feet))}% more")
        if (factor(Kind.Flour, feet) != 1.0) add("Flour: about ${percent(factor(Kind.Flour, feet))}% more")
    }

    /** Advice that cannot be turned into amounts. */
    fun tips(feet: Int, baking: Boolean, boils: Boolean): List<String> = buildList {
        if (baking) {
            add("Oven: raise the temperature 15 to 25 F (10 to 15 C) and start checking for doneness a few minutes early.")
            add("Grease the pan well; cakes can stick and rise too fast.")
            if (feet >= 7000) add("Above 7,000 ft recipes often need testing: bake a small batch first.")
        }
        if (boils) add("Water boils at a lower temperature here, so pasta, rice, beans and eggs take longer. Allow 15 to 25% more time.")
    }
}
