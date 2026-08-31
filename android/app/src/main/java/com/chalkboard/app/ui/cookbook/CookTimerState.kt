package com.chalkboard.app.ui.cookbook

import com.chalkboard.app.data.cookbook.StepTimer

data class CookTimerState(
    val timers: List<StepTimer> = emptyList(),
    val activeIndex: Int = -1,
    val remainingSeconds: Long = 0L,
    val finished: Boolean = false,
)
