package org.greensidegaming.chalkboard.ui.cookbook

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.cookbook.CookTimers
import org.greensidegaming.chalkboard.data.cookbook.DishState
import org.greensidegaming.chalkboard.data.cookbook.MealDish
import org.greensidegaming.chalkboard.data.cookbook.SavedTimer
import org.greensidegaming.chalkboard.data.cookbook.StepTimer
import org.greensidegaming.chalkboard.data.cookbook.durationText
import org.greensidegaming.chalkboard.data.cookbook.extractTimers
import org.greensidegaming.chalkboard.data.cookbook.nextDish
import org.greensidegaming.chalkboard.data.cookbook.stepLengths
import org.greensidegaming.chalkboard.data.cookbook.timedSeconds
import org.greensidegaming.chalkboard.data.cookbook.totalMinutes
import org.greensidegaming.chalkboard.data.cookbook.waitSeconds
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import org.greensidegaming.chalkboard.ui.components.ChalkTopBar
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkError
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash

private class Dish(
    val saved: MealDish,
    val row: RecipeRow,
    val steps: List<String>,
    val timers: List<List<StepTimer>>,
    val state: DishState,
) {
    val id get() = saved.recipeId
    val title get() = row.recipe.title
    val step get() = state.step
    fun key(timer: Int) = "$id/$step/$timer"
}

private fun clock(seconds: Long) = "%d:%02d".format(seconds / 60, seconds % 60)

private fun minutes(seconds: Long) = (seconds + 59) / 60

private fun dishOf(saved: MealDish, row: RecipeRow, running: Map<String, SavedTimer>, now: Long): Dish {
    val steps = effectiveSteps(row.recipe, saved.factor)
    val timers = steps.map { extractTimers(it) }
    val lengths = stepLengths(timers.map(::timedSeconds), row.recipe.totalMinutes())
    val step = saved.step.coerceIn(0, steps.size)
    val here = running.filterKeys { it.startsWith("${saved.recipeId}/$step/") }.values.map { it.secondsLeft(now) }
    val state = DishState(saved.recipeId, lengths, step, here.filter { it > 0 }.maxOrNull(), here.any { it == 0L })
    return Dish(saved, row, steps, timers, state)
}

@Composable
fun MealModeScreen(
    onBack: () -> Unit,
    onOpenChalky: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onLogout: () -> Unit = {},
) {
    val context = LocalContext.current
    val app = context.applicationContext as ChalkboardApp
    val viewModel: CookbookViewModel = viewModel(factory = CookbookViewModel.Factory)
    val cookbook by viewModel.uiState.collectAsState()
    val saved by app.mealStore.dishes.collectAsState()
    val scope = rememberCoroutineScope()

    var timers by remember { mutableStateOf(CookTimers.all(context)) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    fun refresh() {
        timers = CookTimers.all(context)
        // With no timers nothing on screen changes by the clock, so leave it alone.
        if (timers.isNotEmpty()) now = System.currentTimeMillis()
    }
    LaunchedEffect(Unit) { while (true) { refresh(); delay(500) } }

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    // A recipe deleted since it was added has no row, so it simply drops out.
    val rows = cookbook.allRows.associateBy { it.recipe.id }
    val dishes = saved.mapNotNull { d -> rows[d.recipeId]?.let { dishOf(d, it, timers, now) } }
    val states = dishes.map { it.state }

    var focus by rememberSaveable { mutableStateOf<String?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var shopping by rememberSaveable { mutableStateOf(false) }
    var ending by rememberSaveable { mutableStateOf(false) }
    var got by rememberSaveable { mutableStateOf(setOf<String>()) }

    // A ringing timer outranks the dish the cook chose to look at.
    val ringing = dishes.firstOrNull { it.state.ringing }
    val coach = ringing ?: dishes.firstOrNull { it.id == focus && !it.state.done } ?: dishes.firstOrNull { it.id == nextDish(states) }

    fun move(dish: Dish, step: Int) {
        dish.timers.getOrNull(dish.step)?.indices?.forEach { i ->
            // Only silence an alarm that has gone off; a pot still cooking keeps its timer.
            if (timers[dish.key(i)]?.secondsLeft(System.currentTimeMillis()) == 0L) CookTimers.stop(context, dish.key(i))
        }
        app.mealStore.setStep(dish.id, step)
        if (focus == dish.id) focus = null
        refresh()
    }

    fun start(dish: Dish, index: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val timer = dish.timers[dish.step][index]
        CookTimers.start(context, dish.key(index), timer.seconds, "${dish.title} - ${timer.label}")
        focus = null
        refresh()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ChalkTopBar(title = "Meal Mode", onBack = onBack, onOpenChalky = onOpenChalky, onOpenSettings = onOpenSettings, onLogout = onLogout)

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChalkChipButton(text = "Add dish", onClick = { picking = true })
            if (dishes.isNotEmpty()) {
                ChalkChipButton(text = "Ingredients", onClick = { shopping = true })
                ChalkChipButton(text = "End meal", onClick = { ending = true })
            }
        }

        if (dishes.isEmpty()) {
            Text("Add the dishes you are cooking.", style = MaterialTheme.typography.bodyMedium, color = ChalkPurpleText)
        } else {
            val longest = states.maxOf { it.remaining }
            Text("All ready in about ${minutes(longest)} min", style = MaterialTheme.typography.labelLarge, color = ChalkPurple)
        }

        val live = dishes.flatMap { d -> timers.filterKeys { it.startsWith("${d.id}/") }.map { Triple(d, it.key, it.value) } }
        if (live.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                live.forEach { (dish, key, timer) ->
                    val left = timer.secondsLeft(now)
                    ChalkChipButton(
                        text = if (left == 0L) "${dish.title}: DONE - stop" else "${dish.title} ${clock(left)}",
                        onClick = {
                            if (left == 0L) CookTimers.stop(context, key) else focus = dish.id
                            refresh()
                        },
                        selected = left == 0L,
                    )
                }
            }
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                Text(
                    "Notifications are off, so timer alarms cannot ring. Turn them on in phone settings.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkError,
                )
            }
        }

        if (dishes.isNotEmpty() && coach == null) {
            Card { Text("Dinner is ready.", style = MaterialTheme.typography.headlineMedium, color = ChalkInk) }
        }
        coach?.let { dish ->
            Card(color = true) {
                Text(dish.title, style = MaterialTheme.typography.headlineMedium, color = ChalkInk)
                val wait = waitSeconds(dish.state, states)
                Text(
                    text = if (dish.state.done) "All steps done" else "Step ${dish.step + 1} of ${dish.steps.size}" +
                        if (wait >= 60) " - can wait ${wait / 60} min" else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = ChalkPurple,
                )
                if (!dish.state.done) {
                    Text(dish.steps[dish.step], style = MaterialTheme.typography.titleLarge, color = ChalkInk)
                    dish.timers[dish.step].forEachIndexed { i, timer ->
                        val left = timers[dish.key(i)]?.secondsLeft(now)
                        ChalkChipButton(
                            text = when (left) {
                                null -> "Start ${durationText(timer.seconds)} - ${timer.label}"
                                0L -> "Stop alarm - ${timer.label}"
                                else -> "${clock(left)} ${timer.label} - cancel"
                            },
                            onClick = {
                                if (left == null) start(dish, i) else CookTimers.stop(context, dish.key(i))
                                refresh()
                            },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChalkChipButton(text = "Back", onClick = { move(dish, dish.step - 1) }, enabled = dish.step > 0, large = true)
                    if (!dish.state.done) {
                        ChalkChipButton(text = "Done, next", onClick = { move(dish, dish.step + 1) }, large = true, selected = true)
                    }
                }
            }
        }

        val others = dishes.filter { it.id != coach?.id && !it.state.done }
        if (others.isNotEmpty()) {
            Text("Meanwhile", style = MaterialTheme.typography.titleMedium, color = ChalkPurple)
            others.forEach { dish ->
                Card(onClick = { focus = dish.id }) {
                    Text(dish.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = ChalkInk)
                    val wait = waitSeconds(dish.state, states)
                    val running = dish.state.running
                    Text(
                        text = when {
                            running != null -> "Timer ${clock(running)}"
                            wait >= 60 -> "Can wait ${wait / 60} min"
                            else -> "Ready for you"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = ChalkPurple,
                    )
                    Text(dish.steps[dish.step], style = MaterialTheme.typography.bodyMedium, color = ChalkPurpleText)
                }
            }
        }

        if (dishes.isNotEmpty()) {
            Text("Steps by recipe", style = MaterialTheme.typography.titleMedium, color = ChalkPurple)
            BoxWithConstraints {
                val wide = maxWidth >= 700.dp
                val list: @Composable (Dish, Modifier) -> Unit = { dish, modifier ->
                    Card(modifier = modifier) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dish.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = ChalkInk)
                                Text("${dish.step} of ${dish.steps.size} done", style = MaterialTheme.typography.labelMedium, color = ChalkPurple)
                            }
                            ChalkChipButton(text = "Remove", onClick = { app.mealStore.remove(dish.id); refresh() }, compact = true)
                        }
                        if (dish.steps.isEmpty()) Text("No steps yet.", color = ChalkPurpleText)
                        dish.steps.forEachIndexed { i, text ->
                            val checked = i < dish.step
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = MinTapTarget)
                                    .clickable { move(dish, if (checked) i else i + 1) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = checked, onCheckedChange = { move(dish, if (it) i + 1 else i) })
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (i == dish.step) FontWeight.Bold else FontWeight.Normal,
                                        textDecoration = if (checked) TextDecoration.LineThrough else null,
                                    ),
                                    color = if (checked) ChalkPurpleText else ChalkInk,
                                )
                            }
                        }
                    }
                }
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        dishes.forEach { list(it, Modifier.weight(1f)) }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        dishes.forEach { list(it, Modifier.fillMaxWidth()) }
                    }
                }
            }
        }

        org.greensidegaming.chalkboard.ads.NativeAdCard()
    }

    if (picking) {
        var favoritesOnly by rememberSaveable { mutableStateOf(false) }
        var note by remember { mutableStateOf("") }
        val chosen = saved.map { it.recipeId }.toSet()
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Add dishes") },
            confirmButton = { ChalkChipButton(text = "Done", onClick = { picking = false }, selected = true) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChalkChipButton(text = "Today's plan", compact = true, onClick = {
                            scope.launch {
                                val today = LocalDate.now().toString()
                                val planned = app.database.mealPlanEntryDao().getRange(today, today)
                                    .filter { it.mealType == "dinner" && it.recipeId in rows }
                                planned.forEach { entry ->
                                    val makes = recipeServings(rows.getValue(entry.recipeId).recipe)
                                    val factor = if (makes > 0 && entry.servings > 0) entry.servings.toDouble() / makes else 1.0
                                    app.mealStore.add(entry.recipeId, factor)
                                }
                                note = if (planned.isEmpty()) "No recipe is planned for tonight." else ""
                            }
                        })
                        ChalkChipButton(text = "Favorites", compact = true, selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly })
                    }
                    if (note.isNotEmpty()) Text(note, color = ChalkError)
                    cookbook.allRows
                        .filter { !favoritesOnly || it.recipe.id in cookbook.favoriteIds }
                        .forEach { row ->
                            val id = row.recipe.id
                            fun toggle(on: Boolean) = if (on) app.mealStore.add(id) else app.mealStore.remove(id)
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = MinTapTarget).clickable { toggle(id !in chosen) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = id in chosen, onCheckedChange = { toggle(it) })
                                Text(row.recipe.title, color = ChalkInk)
                            }
                        }
                }
            },
        )
    }

    if (shopping) {
        AlertDialog(
            onDismissRequest = { shopping = false },
            title = { Text("All ingredients") },
            confirmButton = { ChalkChipButton(text = "Close", onClick = { shopping = false }) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    dishes.forEach { dish ->
                        Text(dish.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = ChalkInk)
                        ingredientLines(dish.row.recipe, dish.saved.factor).forEachIndexed { i, line ->
                            val key = "${dish.id}/$i"
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = MinTapTarget)
                                    .clickable { got = if (key in got) got - key else got + key },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = key in got, onCheckedChange = { got = if (it) got + key else got - key })
                                Text(line, color = ChalkInk)
                            }
                        }
                    }
                }
            },
        )
    }

    if (ending) {
        AlertDialog(
            onDismissRequest = { ending = false },
            title = { Text("End this meal?") },
            text = { Text("Your place in each recipe is cleared and its timers stop.") },
            confirmButton = { ChalkChipButton(text = "End meal", onClick = { app.mealStore.end(); ending = false; onBack() }) },
            dismissButton = { ChalkChipButton(text = "Keep cooking", onClick = { ending = false }) },
        )
    }
}

@Composable
private fun Card(
    modifier: Modifier = Modifier.fillMaxWidth(),
    color: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (color) ChalkPurpleWash else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = if (onClick == null) modifier else modifier.clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}
