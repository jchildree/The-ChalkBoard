package org.greensidegaming.chalkboard.data.cookbook

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val UNTIMED_FLOOR = 120L
private const val UNTIMED_DEFAULT = 300L

/**
 * Seconds each step takes. [timed] holds a step's timer total, or null without one; those steps
 * share what is left of the recipe's time. The web app's mealrules.js follows the same rules.
 */
fun stepLengths(timed: List<Long?>, totalMinutes: Int): List<Long> {
    val untimed = timed.count { it == null }
    val share = when {
        untimed == 0 -> 0L
        totalMinutes <= 0 -> UNTIMED_DEFAULT
        else -> maxOf(UNTIMED_FLOOR, (totalMinutes * 60L - timed.sumOf { it ?: 0L }) / untimed)
    }
    return timed.map { it ?: share }
}

/** A step's waiting time from its timers, or null without one. */
fun timedSeconds(timers: List<StepTimer>): Long? = when {
    timers.isEmpty() -> null
    // "High for 6 hours or low for 10" is a choice of settings, not two waits.
    timers.all { it.label.endsWith(" setting") } -> timers.minOf { it.maxSeconds }
    else -> timers.sumOf { it.maxSeconds }
}

data class DishState(
    val id: String,
    val lengths: List<Long>,
    val step: Int,
    /** Seconds left on the current step's running timer, or null when none runs. */
    val running: Long? = null,
    val ringing: Boolean = false,
) {
    val done: Boolean get() = step >= lengths.size
    val remaining: Long get() = if (done) 0 else (running ?: lengths[step]) + lengths.drop(step + 1).sum()
}

/** How long this dish can be left so that everything is ready together. */
fun waitSeconds(dish: DishState, all: List<DishState>): Long = (all.maxOfOrNull { it.remaining } ?: 0) - dish.remaining

/** The dish to work on now, or null when all are done. */
fun nextDish(all: List<DishState>): String? {
    val open = all.filter { it.ringing || !it.done }
    open.firstOrNull { it.ringing }?.let { return it.id }
    val idle = open.filter { it.running == null }
    return (idle.minByOrNull { waitSeconds(it, all) } ?: open.minByOrNull { it.running!! })?.id
}

@Serializable
data class MealDish(val recipeId: String, val step: Int = 0, val factor: Double = 1.0)

/** The meal being cooked. Kept on this phone so it is still there after the app is closed. */
class MealStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("meal_mode", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(load())
    val dishes: StateFlow<List<MealDish>> = state.asStateFlow()

    private fun load(): List<MealDish> = runCatching {
        Json.decodeFromString<List<MealDish>>(prefs.getString("dishes", null) ?: "[]")
    }.getOrDefault(emptyList())

    private fun save(dishes: List<MealDish>) {
        state.value = dishes
        prefs.edit().putString("dishes", Json.encodeToString(dishes)).apply()
    }

    fun add(recipeId: String, factor: Double = 1.0) {
        if (state.value.none { it.recipeId == recipeId }) save(state.value + MealDish(recipeId, factor = factor))
    }

    fun setStep(recipeId: String, step: Int) =
        save(state.value.map { if (it.recipeId == recipeId) it.copy(step = step.coerceAtLeast(0)) else it })

    fun remove(recipeId: String) {
        stopTimers(recipeId)
        save(state.value.filterNot { it.recipeId == recipeId })
    }

    fun end() {
        state.value.forEach { stopTimers(it.recipeId) }
        save(emptyList())
    }

    private fun stopTimers(recipeId: String) {
        CookTimers.all(context).keys.filter { it.startsWith("$recipeId/") }.forEach { CookTimers.stop(context, it) }
    }
}
