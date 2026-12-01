package org.greensidegaming.chalkboard.data.chalky

import org.greensidegaming.chalkboard.data.calendar.CalendarEventDao
import org.greensidegaming.chalkboard.data.cookbook.DinnerPinDao
import org.greensidegaming.chalkboard.data.cookbook.RecipeDao
import org.greensidegaming.chalkboard.data.inbox.PantryDao
import org.greensidegaming.chalkboard.data.projects.ProjectDao
import org.greensidegaming.chalkboard.data.projects.ProjectStepDao
import org.greensidegaming.chalkboard.data.projects.ProjectSupplyItemDao
import org.greensidegaming.chalkboard.data.sync.ItemDao
import org.greensidegaming.chalkboard.data.tasks.TaskDao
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
    projectDao: ProjectDao,
    projectStepDao: ProjectStepDao,
    projectSupplyItemDao: ProjectSupplyItemDao,
): String {
    val pantry = pantryDao.observeAll().first()
    val groceries = itemDao.observeActive().first().filter { !it.checked }
    val openTasks = taskDao.observeAll().first().filter { !it.done }
    val events = calendarDao.observeAll().first()
    val pin = dinnerPinDao.observe().first()
    val recipes = recipeDao.observeAll().first()
    val projects = projectDao.observeAll().first()
    val projectSteps = projectStepDao.observeAll().first()
    val projectSupplies = projectSupplyItemDao.observeAll().first()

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

    if (projects.isEmpty()) {
        lines += "Projects & trips: none"
    } else {
        lines += "Projects & trips:"
        for (project in projects) {
            val isVacation = project.kind == "vacation"
            val header = buildString {
                append("- ")
                append(project.name)
                append(if (isVacation) " (vacation" else " (project")
                if (isVacation && project.startDate != null && project.endDate != null) {
                    append(", ${project.startDate} to ${project.endDate}")
                }
                append("), budget ${dollars(project.budgetSpentCents)}/${dollars(project.budgetTotalCents)}")
            }
            lines += header
            val stepsLeft = projectSteps.filter { it.projectId == project.id && !it.done }.map { it.name }
            val supplies = projectSupplies.filter { it.projectId == project.id }.map { it.name }
            lines += "  " + capped(if (isVacation) "itinerary left" else "steps left", stepsLeft)
            lines += "  " + capped(if (isVacation) "packing" else "supplies", supplies)
        }
    }

    return lines.joinToString("\n")
}

private fun dollars(cents: Int): String = "$" + (cents / 100)

private fun capped(label: String, items: List<String>): String {
    if (items.isEmpty()) return "$label: none"
    val shown = items.take(LIST_CAP).joinToString(", ")
    val extra = items.size - LIST_CAP
    return if (extra > 0) "$label: $shown, +$extra more" else "$label: $shown"
}
