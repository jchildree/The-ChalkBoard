package org.greensidegaming.chalkboard.data.health

import java.time.LocalDate

/**
 * Pure walk-streak / week-summary logic for M8 (Health).
 *
 * No androidx / Room / Compose dependencies - plain Kotlin (java.time allowed)
 * so it is JVM-unit-testable. Deterministic: [today] and [weekStart] are passed
 * in rather than read from a clock.
 */

/**
 * Number of consecutive days, ending at [today] (or at yesterday if [today] has
 * no walk), that have a recorded walk.
 *
 * Days are de-duplicated. A missing day (a gap) breaks the streak. If neither
 * [today] nor the day before it has a walk, the streak is 0. An empty list is 0.
 */
fun currentStreak(days: List<LocalDate>, today: LocalDate): Int {
    val walked = days.toHashSet()

    // Anchor: today if walked, else yesterday if walked, else no streak.
    val anchor = when {
        walked.contains(today) -> today
        walked.contains(today.minusDays(1)) -> today.minusDays(1)
        else -> return 0
    }

    var count = 0
    var cursor = anchor
    while (walked.contains(cursor)) {
        count++
        cursor = cursor.minusDays(1)
    }
    return count
}

data class WalkWeek(val walks: Int, val totalMiles: Double)

/**
 * Count of walks and total miles that fall within the 7-day window
 * [weekStart, weekStart + 6] inclusive.
 *
 * Signature: parallel lists - [days][i] pairs with [miles][i]. Entries past the
 * shorter list length are ignored (miles defaults are not assumed). Days outside
 * the window are excluded; duplicate days each count individually (a person can
 * walk more than once a day).
 */
fun weekSummary(days: List<LocalDate>, miles: List<Double>, weekStart: LocalDate): WalkWeek {
    val weekEnd = weekStart.plusDays(6)
    var walks = 0
    var total = 0.0
    val n = minOf(days.size, miles.size)
    for (i in 0 until n) {
        val day = days[i]
        if (!day.isBefore(weekStart) && !day.isAfter(weekEnd)) {
            walks++
            total += miles[i]
        }
    }
    return WalkWeek(walks = walks, totalMiles = total)
}
