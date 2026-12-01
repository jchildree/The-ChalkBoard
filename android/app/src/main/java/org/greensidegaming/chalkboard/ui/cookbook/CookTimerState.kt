package org.greensidegaming.chalkboard.ui.cookbook

import org.greensidegaming.chalkboard.data.cookbook.StepTimer

data class CookTimerState(
    val timers: List<StepTimer> = emptyList(),
    // Seconds left by timer index. Absent means not started; 0 means done.
    val remaining: Map<Int, Long> = emptyMap(),
) {
    val finished: Boolean get() = remaining.containsValue(0L)
}
