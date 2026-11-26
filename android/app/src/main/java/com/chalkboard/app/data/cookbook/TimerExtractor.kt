package com.chalkboard.app.data.cookbook

data class StepTimer(val label: String, val seconds: Long)

private val COMBINED_RE = Regex(
    """(\d+)\s*h(?:ours?)?\s*(?:and\s*)?(\d+)\s*min(?:utes?)?""",
    RegexOption.IGNORE_CASE,
)
private val HOURS_RE = Regex("""(\d+)\s*h(?:ours?)?(?!\s*(?:and\s*)?\d+\s*min)""", RegexOption.IGNORE_CASE)
private val MINS_RE = Regex("""(\d+)\s*min(?:utes?)?""", RegexOption.IGNORE_CASE)
private val SECS_RE = Regex("""(\d+)\s*sec(?:onds?)?""", RegexOption.IGNORE_CASE)

private data class RawMatch(val start: Int, val end: Int, val seconds: Long)

fun extractTimers(stepText: String): List<StepTimer> {
    val matches = mutableListOf<RawMatch>()

    COMBINED_RE.findAll(stepText).forEach { m ->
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

    matches.sortBy { it.start }

    val words = stepText.split(Regex("\\s+"))
    return matches.mapIndexed { index, raw ->
        val label = extractLabel(stepText, raw.start, raw.end, words)
            .takeUnless { it.isBlank() || isDurationOnly(it) }
            ?: "Timer ${index + 1}"
        StepTimer(label, raw.seconds)
    }
}

private fun extractLabel(text: String, start: Int, end: Int, words: List<String>): String {
    val before = text.substring(0, start).trim().split(Regex("\\s+")).takeLast(2)
    val matchWord = text.substring(start, end).trim()
    val after = text.substring(end).trim().split(Regex("\\s+")).take(2)
    val window = (before + listOf(matchWord) + after).filter { it.isNotBlank() }
    return window.joinToString(" ").trim(',', '.', ';', ':', '!', '?', ' ')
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
    val timerSeconds = parsed?.timers.orEmpty().sumOf { it.seconds }.toLong()
    val seconds = if (timerSeconds > 0) timerSeconds else {
        val stepText = parsed?.steps?.takeIf { it.isNotEmpty() } ?: steps
        stepText.sumOf { step -> extractTimers(step).sumOf { it.seconds } }
    }
    return ((seconds + 59) / 60).toInt()
}
