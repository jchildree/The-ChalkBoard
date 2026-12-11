package org.greensidegaming.chalkboard.data.cookbook

/** [seconds] is what will run; a range such as "45 to 55 minutes" allows [minSeconds]..[maxSeconds]. */
data class StepTimer(
    val label: String,
    val seconds: Long,
    val minSeconds: Long = seconds,
    val maxSeconds: Long = seconds,
) {
    val isRange: Boolean get() = maxSeconds > minSeconds
}

private const val UNIT = """(hours?|hrs?|h|minutes?|mins?|seconds?|secs?)\b"""

// "45 minutes to 55 minutes", "45 seconds to 1 minute", "20-22 minutes". \u2013 is an en dash.
private val RANGE_RE = Regex(
    """(\d+)\s*(?:$UNIT)?\s*(?:-|\u2013|to\b|or\b)\s*(\d+)\s*$UNIT""",
    RegexOption.IGNORE_CASE,
)

private fun unitSeconds(unit: String): Long = when (unit.first().lowercaseChar()) {
    'h' -> 3600L
    'm' -> 60L
    else -> 1L
}

/** The times offered for a range, always including both ends. */
fun rangeChoices(min: Long, max: Long): List<Long> {
    val span = max - min
    val step = when {
        span <= 20 -> 1L
        span <= 180 -> 15L
        span <= 3600 -> 60L
        else -> 900L
    }
    return ((min..max step step).toList() + max).distinct()
}

fun durationText(seconds: Long): String {
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    val s = seconds % 60
    return listOfNotNull(
        "${h}h".takeIf { h > 0 },
        "${m}m".takeIf { m > 0 },
        "${s}s".takeIf { s > 0 || seconds == 0L },
    ).joinToString(" ")
}

private val COMBINED_RE = Regex(
    """(\d+)\s*h(?:ours?)?\s*(?:and\s*)?(\d+)\s*min(?:utes?)?""",
    RegexOption.IGNORE_CASE,
)
private val HOURS_RE = Regex("""(\d+)\s*h(?:ours?)?(?!\s*(?:and\s*)?\d+\s*min)""", RegexOption.IGNORE_CASE)
private val MINS_RE = Regex("""(\d+)\s*min(?:utes?)?""", RegexOption.IGNORE_CASE)
private val SECS_RE = Regex("""(\d+)\s*sec(?:onds?)?""", RegexOption.IGNORE_CASE)

private data class RawMatch(val start: Int, val end: Int, val seconds: Long, val max: Long = seconds)

// "High for 3 hours or low for 6 hours" offers two settings, not a range.
private val MODE_RE = Regex("""\b(high|low)\b""", RegexOption.IGNORE_CASE)
private val CLAUSE_BREAK_RE = Regex("""\bor\b|\bthen\b|[;.]""", RegexOption.IGNORE_CASE)

/** "High" or "Low" when the clause holding this time names exactly one of them. */
private fun modeFor(text: String, start: Int, end: Int): String? {
    val from = CLAUSE_BREAK_RE.findAll(text.substring(0, start)).lastOrNull()?.range?.last?.plus(1) ?: 0
    val to = CLAUSE_BREAK_RE.find(text, end)?.range?.first ?: text.length
    return MODE_RE.findAll(text.substring(from, to)).map { it.value.lowercase() }.toSet().singleOrNull()
        ?.replaceFirstChar { it.uppercase() }
}

// "Leftovers keep 24 hours in the refrigerator" is a storage time, not something to count down.
private val STORAGE_RE = Regex(
    """\b(stor(?:e|ed|es|age|ing)|keeps|kept|leftovers?|airtight|shelf[- ]life|(?:will|can)\s+last)\b|\bup\s+to\b.*\b(?:refrigerat\w*|fridge|freez\w*)\b|\b(?:refrigerat\w*|fridge|freez\w*)\b.*\bup\s+to\b""",
    RegexOption.IGNORE_CASE,
)

private fun isStorageTime(text: String, start: Int, end: Int): Boolean {
    val from = CLAUSE_BREAK_RE.findAll(text.substring(0, start)).lastOrNull()?.range?.last?.plus(1) ?: 0
    val to = CLAUSE_BREAK_RE.find(text, end)?.range?.first ?: text.length
    return STORAGE_RE.containsMatchIn(text.substring(from, to))
}

fun extractTimers(stepText: String): List<StepTimer> {
    val hasModes = MODE_RE.findAll(stepText).map { it.value.lowercase() }.toSet().size == 2
    val matches = mutableListOf<RawMatch>()

    // Ranges go first so their two numbers are not read as two timers.
    RANGE_RE.findAll(stepText).forEach { m ->
        val (low, lowUnit, high, highUnit) = m.destructured
        val min = low.toLong() * unitSeconds(lowUnit.ifEmpty { highUnit })
        val max = high.toLong() * unitSeconds(highUnit)
        val isModeChoice = hasModes && CLAUSE_BREAK_RE.containsMatchIn(m.value)
        if (min < max && !isModeChoice) matches += RawMatch(m.range.first, m.range.last + 1, min, max)
    }

    COMBINED_RE.findAll(stepText).forEach { m ->
        if (matches.any { m.range.first < it.end && it.start <= m.range.last }) return@forEach
        val h = m.groupValues[1].toLong()
        val min = m.groupValues[2].toLong()
        matches += RawMatch(m.range.first, m.range.last + 1, h * 3600 + min * 60)
    }

    HOURS_RE.findAll(stepText).forEach { m ->
        if (matches.none { it.start <= m.range.first && m.range.last < it.end }) {
            matches += RawMatch(m.range.first, m.range.last + 1, m.groupValues[1].toLong() * 3600)
        }
    }

    MINS_RE.findAll(stepText).forEach { m ->
        if (matches.none { it.start <= m.range.first && m.range.last < it.end }) {
            matches += RawMatch(m.range.first, m.range.last + 1, m.groupValues[1].toLong() * 60)
        }
    }

    SECS_RE.findAll(stepText).forEach { m ->
        if (matches.none { it.start <= m.range.first && m.range.last < it.end }) {
            matches += RawMatch(m.range.first, m.range.last + 1, m.groupValues[1].toLong())
        }
    }

    matches.removeAll { isStorageTime(stepText, it.start, it.end) }
    matches.sortBy { it.start }

    val words = stepText.split(Regex("\\s+"))
    return matches.mapIndexed { index, raw ->
        val mode = if (hasModes) modeFor(stepText, raw.start, raw.end) else null
        val label = mode?.let { "$it setting" }
            ?: extractLabel(stepText, raw.start, raw.end, words)
                .takeUnless { it.isBlank() || isDurationOnly(it) || RANGE_RE.matches(it) }
            ?: "Timer ${index + 1}"
        StepTimer(label, raw.seconds, raw.seconds, raw.max)
    }
}

private fun extractLabel(text: String, start: Int, end: Int, words: List<String>): String {
    val before = text.substring(0, start).trim().split(Regex("\\s+")).takeLast(2)
    val matchWord = text.substring(start, end).trim()
    val after = text.substring(end).trim().split(Regex("\\s+")).take(2)
    val window = (before + listOf(matchWord) + after).filter { it.isNotBlank() }
    return window.joinToString(" ").replace(Regex(""" (?=[,.;:!?])"""), "").trim(',', '.', ';', ':', '!', '?', ' ')
}

private val DURATION_ONLY_RE = Regex(
    """^(\d+\s*h(?:ours?)?\s*(?:and\s*)?\d*\s*min(?:utes?)?|\d+\s*min(?:utes?)?|\d+\s*h(?:ours?)?|\d+\s*sec(?:onds?)?)$""",
    RegexOption.IGNORE_CASE,
)

private fun isDurationOnly(label: String): Boolean = DURATION_ONLY_RE.matches(label.trim())

/**
 * Cook time to show for a recipe. A stored value wins; when it is 0, add up the recipe's
 * timers, and failing that the durations written in the steps ("10 minutes", "1 hour").
 * Rounds up to whole minutes; 0 when nothing is found.
 */
fun RecipeEntity.totalMinutes(): Int {
    if (minutes > 0) return minutes
    val stepText = parsed?.steps?.takeIf { it.isNotEmpty() } ?: steps
    val fromSteps = stepText.flatMap { extractTimers(it) }
    val timerSeconds = parsed?.timers.orEmpty().sumOf { it.seconds }.toLong()
    // Stored timers list both ends of a range, so a recipe with one is read from its text.
    val seconds = if (timerSeconds > 0 && fromSteps.none { it.isRange }) {
        timerSeconds
    } else {
        fromSteps.sumOf { it.maxSeconds }
    }
    return ((seconds + 59) / 60).toInt()
}
