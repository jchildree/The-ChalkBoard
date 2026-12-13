package org.greensidegaming.chalkboard.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.format.DateFormat
import android.text.style.StyleSpan
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.MainActivity
import org.greensidegaming.chalkboard.R
import org.greensidegaming.chalkboard.data.mealplan.customMealName
import org.greensidegaming.chalkboard.data.mealplan.tonightId
import org.greensidegaming.chalkboard.data.tasks.choreDoneOn
import org.greensidegaming.chalkboard.data.tasks.choreDueOn
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date

/** What a widget can show. The names are stored, so do not rename them. */
enum class WidgetPart(val label: String) {
    CALENDAR("Today's calendar and tasks"),
    MEAL("Tonight's meal"),
    SHOPPING("Shopping list"),
    BUTTONS("Quick add buttons"),
}

/** Extra on the launch intent naming the screen a widget button opens. */
const val WIDGET_DEST = "widget_dest"
const val DEST_TASKS = "tasks"
const val DEST_SHOPPING = "shopping"

/** A section's lines, cut to [max] with a count of the rest. */
fun capLines(lines: List<String>, max: Int, empty: String): List<String> = when {
    lines.isEmpty() -> listOf(empty)
    lines.size <= max -> lines
    else -> lines.take(max - 1) + "+${lines.size - max + 1} more"
}

object ChalkWidgetPrefs {
    private fun prefs(context: Context) = context.getSharedPreferences("chalkboard_widget", Context.MODE_PRIVATE)

    fun parts(context: Context, id: Int): Set<WidgetPart> {
        val saved = prefs(context).getStringSet(id.toString(), null) ?: return WidgetPart.entries.toSet()
        return WidgetPart.entries.filter { it.name in saved }.toSet()
    }

    fun save(context: Context, id: Int, parts: Set<WidgetPart>) {
        prefs(context).edit().putStringSet(id.toString(), parts.map { it.name }.toSet()).apply()
    }

    fun remove(context: Context, id: Int) {
        prefs(context).edit().remove(id.toString()).apply()
    }
}

class ChalkWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgets(context)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        ids.forEach { ChalkWidgetPrefs.remove(context, it) }
    }
}

/** Redraws every placed widget from the local database. Does nothing when there are none. */
suspend fun updateWidgets(context: Context) {
    val app = context.applicationContext as ChalkboardApp
    val manager = AppWidgetManager.getInstance(app)
    val ids = manager.getAppWidgetIds(ComponentName(app, ChalkWidgetProvider::class.java))
    // A widget that cannot be drawn keeps its last picture; it must never take a sync down with it.
    runCatching { ids.forEach { manager.updateAppWidget(it, render(app, ChalkWidgetPrefs.parts(app, it))) } }
}

private suspend fun render(app: ChalkboardApp, chosen: Set<WidgetPart>): RemoteViews {
    val views = RemoteViews(app.packageName, R.layout.widget_chalk)
    val today = LocalDate.now()
    views.setTextViewText(R.id.widget_title, today.format(DateTimeFormatter.ofPattern("EEEE, MMM d")))
    views.setOnClickPendingIntent(R.id.widget_root, open(app, null, 0))
    views.setOnClickPendingIntent(R.id.widget_add_task, open(app, DEST_TASKS, 1))
    views.setOnClickPendingIntent(R.id.widget_add_item, open(app, DEST_SHOPPING, 2))

    val signedIn = app.tokenStore.isLoggedIn.first()
    // Kids do not get the meal plan or the shopping list, here as in the app.
    val kid = app.tokenStore.role.first() == "kid"
    val parts = when {
        !signedIn -> emptySet()
        kid -> chosen - WidgetPart.MEAL - WidgetPart.SHOPPING
        else -> chosen
    }
    views.setViewVisibility(R.id.widget_buttons, if (WidgetPart.BUTTONS in parts) View.VISIBLE else View.GONE)
    views.setViewVisibility(R.id.widget_add_item, if (kid) View.GONE else View.VISIBLE)
    views.setTextViewText(
        R.id.widget_body,
        if (signedIn) body(app, parts, today) else "Open Chalkboard to sign in.",
    )
    return views
}

private suspend fun body(app: ChalkboardApp, parts: Set<WidgetPart>, today: LocalDate): CharSequence {
    val out = SpannableStringBuilder()
    fun section(header: String, lines: List<String>) {
        if (out.isNotEmpty()) out.append("\n\n")
        val start = out.length
        out.append(header)
        out.setSpan(StyleSpan(Typeface.BOLD), start, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        lines.forEach { out.append("\n").append(it) }
    }
    val db = app.database
    // A widget showing fewer sections has room for longer ones.
    val max = if (parts.count { it != WidgetPart.BUTTONS } == 1) 12 else 5

    if (WidgetPart.CALENDAR in parts) {
        val zone = ZoneId.systemDefault()
        val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val time = DateFormat.getTimeFormat(app)
        val events = db.calendarEventDao().observeRange(start, end).first()
            .map { time.format(Date(it.startsAt)) + "  " + it.title }
        val chores = db.taskDao().observeChores().first()
            .filter { choreDueOn(it, today) && !choreDoneOn(it, today) }
            .map { "[ ] " + it.name }
        val tasks = db.taskDao().observeAll().first().filter { !it.done }.map { "[ ] " + it.name }
        section("TODAY", capLines(events + chores + tasks, max + 1, "Nothing on the calendar."))
    }
    if (WidgetPart.MEAL in parts) {
        val day = today.toString()
        val id = tonightId(db.mealPlanEntryDao().getRange(day, day), day, db.dinnerPinDao().observe().first()?.recipeId)
        val name = id?.let { customMealName(it) ?: db.recipeDao().findById(it)?.title }
        section("TONIGHT", listOf(name ?: "No dinner planned."))
    }
    if (WidgetPart.SHOPPING in parts) {
        val items = db.shoppingListDao().getLive().filter { !it.checked }
            .sortedWith(compareBy({ it.aisle }, { it.name.lowercase() }))
            .map { if (it.quantity.isBlank()) it.name else it.name + " - " + it.quantity }
        section("SHOPPING (${items.size})", capLines(items, max, "The list is empty."))
    }
    return out
}

private fun open(context: Context, dest: String?, requestCode: Int): PendingIntent {
    // A fresh task, so the chosen screen opens the same way whether or not the app was running.
    val intent = Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    if (dest != null) intent.putExtra(WIDGET_DEST, dest)
    return PendingIntent.getActivity(
        context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
