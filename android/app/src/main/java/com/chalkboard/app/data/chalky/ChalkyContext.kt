package com.chalkboard.app.data.chalky

import com.chalkboard.app.data.calendar.CalendarEventDao
import com.chalkboard.app.data.cookbook.DinnerPinDao
import com.chalkboard.app.data.cookbook.RecipeDao
import com.chalkboard.app.data.inbox.PantryDao
import com.chalkboard.app.data.sync.ItemDao
import com.chalkboard.app.data.tasks.TaskDao
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId

private const val LIST_CAP = 15

suspend fun assembleContext(
    pantryDao: PantryDao,
    itemDao: ItemDao,
    taskDao: TaskDao,
    calendarDao: CalendarEventDao,
    dinnerPinDao: DinnerPinDao,
    recipeDao: RecipeDao,
): String {
    val pantry = pantryDao.observeAll().first()
    val groceries = itemDao.observeActive().first().filter { !it.checked }
    val openTasks = taskDao.observeAll().first().filter { !it.done }
    val events = calendarDao.observeAll().first()
    val pin = dinnerPinDao.observe().first()
    val recipes = recipeDao.observeAll().first()

    val zone = ZoneId.systemDefault()
    val today = Instant.now().atZone(zone).toLocalDate()
    val todaysEvents = events.filter {
        Instant.ofEpochMilli(it.startsAt).atZone(zone).toLocalDate() == today
    }

    val lines = mutableListOf<String>()

    lines += capped("Pantry", pantry.map { "${it.name} x${it.quantity}" })
    lines += capped("Groceries to buy", groceries.map { "${it.name} x${it.quantity}" })
    lines += capped("Open tasks", openTasks.map { it.name })
    lines += capped(
        "Today's events",
        todaysEvents.map {
            val time = Instant.ofEpochMilli(it.startsAt).atZone(zone).toLocalTime()
            val kind = if (it.isAppointment) " (appointment)" else ""
            "%02d:%02d %s%s".format(time.hour, time.minute, it.title, kind)
        },
    )

    val dinnerTitle = pin?.let { p -> recipes.firstOrNull { it.id == p.recipeId }?.title }
    lines += "Tonight's dinner: " + (dinnerTitle ?: "not planned")

    return lines.joinToString("\n")
}

private fun capped(label: String, items: List<String>): String {
    if (items.isEmpty()) return "$label: none"
    val shown = items.take(LIST_CAP).joinToString(", ")
    val extra = items.size - LIST_CAP
    return if (extra > 0) "$label: $shown, +$extra more" else "$label: $shown"
}
