package org.greensidegaming.chalkboard.ui.mealplan

import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import org.greensidegaming.chalkboard.data.mealplan.customMealName
import org.greensidegaming.chalkboard.ui.components.ChalkTextField
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import org.greensidegaming.chalkboard.ui.components.ChalkRoundIconButton
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.data.mealplan.MealPlanEntry
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import org.greensidegaming.chalkboard.ui.theme.ChalkSurface

private val MEAL_TYPES = listOf("breakfast", "lunch", "dinner", "snack")
private val DAY_LABELS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MealPlanScreen(
    modifier: Modifier = Modifier,
    onViewRecipe: (String) -> Unit = {},
    vm: MealPlanViewModel = viewModel(factory = MealPlanViewModel.Factory),
) {
    val state by vm.uiState.collectAsState()

    var pickerTarget by remember { mutableStateOf<Pair<LocalDate, String>?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Day boxes grow with the text size; the page and the week scroll instead of squeezing them.
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val dayWidth = ((LocalConfiguration.current.screenWidthDp - 8) / 7f).dp * scale
    val cellHeight = 88.dp * scale
    val weekScroll = rememberScrollState()

    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        WeekHeader(
            weekStart = state.weekStart,
            onPrev = vm::previousWeek,
            onNext = vm::nextWeek,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(weekScroll)
                .padding(horizontal = 4.dp),
        ) {
            DAY_LABELS.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(dayWidth),
                )
            }
        }

        MEAL_TYPES.forEach { mealType ->
            // Name sits above its row so the seven days get the full width.
            Text(
                text = mealType.replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(weekScroll)
                    .padding(horizontal = 4.dp),
            ) {
                (0..6).forEach { dayOffset ->
                    val date = state.weekStart.plusDays(dayOffset.toLong())
                    val dateStr = date.format(DATE_FMT)
                    val entry = state.entries.firstOrNull {
                        it.plannedDate == dateStr && it.mealType == mealType
                    }
                    val recipe = entry?.let { e -> state.recipes.firstOrNull { it.id == e.recipeId } }

                    MealCell(
                        title = recipe?.title ?: entry?.let { customMealName(it.recipeId) },
                        modifier = Modifier
                            .width(dayWidth)
                            .height(cellHeight)
                            .padding(2.dp),
                        // A planned recipe opens on tap; hold it to change or remove it.
                        onClick = { if (recipe != null) onViewRecipe(recipe.id) else pickerTarget = date to mealType },
                        onLongClick = { if (recipe != null) pickerTarget = date to mealType else entry?.let { vm.removeEntry(it.id) } },
                    )
                }
            }
        }

        val weekHasMeals = state.entries.any {
            it.plannedDate >= state.weekStart.format(DATE_FMT) &&
                it.plannedDate <= state.weekStart.plusDays(6).format(DATE_FMT)
        }
        // Stacked so the labels fit at large text sizes.
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        ) {
            ChalkChipButton(
                text = "Spin dinners",
                onClick = { vm.spinDinners(state.weekStart) },
                icon = Icons.Filled.Casino,
                modifier = Modifier.fillMaxWidth(),
                large = true,
            )
            ChalkChipButton(
                text = "Clear week",
                onClick = { confirmClear = true },
                enabled = weekHasMeals,
                modifier = Modifier.fillMaxWidth(),
                large = true,
            )
        }
        Button(
            onClick = { vm.addToShoppingList(state.weekStart) },
            enabled = !state.loading,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTapTarget)
                .padding(horizontal = 16.dp),
        ) {
            Text("Add to Shopping List")
        }

        state.note?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = ChalkPurple,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        state.error?.let { msg ->
            Text(
                text = msg,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    }

    if (confirmClear) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear this week?") },
            text = { Text("This removes every planned meal from this week. Your recipes are not affected.") },
            confirmButton = {
                ChalkChipButton(
                    text = "Clear week",
                    onClick = {
                        vm.clearWeek(state.weekStart)
                        confirmClear = false
                    },
                )
            },
            dismissButton = { ChalkChipButton(text = "Cancel", onClick = { confirmClear = false }) },
        )
    }

    state.shoppingResult?.let { result ->
        val lines = result.aisles.flatMap { it.items } + result.ungrouped
        androidx.compose.material3.AlertDialog(
            onDismissRequest = vm::dismissShoppingResult,
            title = { Text("Shopping list") },
            text = {
                if (lines.isEmpty()) {
                    Text("Nothing to buy. Plan some meals this week first.")
                } else {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        lines.forEach { line ->
                            val qty = org.greensidegaming.chalkboard.data.shopping.formatQuantity(line)
                            Text(
                                text = if (qty.isEmpty()) line.name else "$qty ${line.name}",
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (lines.isNotEmpty()) {
                    org.greensidegaming.chalkboard.ui.components.ChalkChipButton(
                        text = "Add to my list",
                        onClick = vm::addShoppingResultToList,
                    )
                }
            },
            dismissButton = {
                org.greensidegaming.chalkboard.ui.components.ChalkChipButton(text = "Close", onClick = vm::dismissShoppingResult)
            },
        )
    }

    if (pickerTarget != null) {
        ModalBottomSheet(
            onDismissRequest = { pickerTarget = null },
            sheetState = sheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() },
        ) {
            val (slotDate, slotMeal) = pickerTarget!!
            val slotEntry = state.entries.firstOrNull {
                it.plannedDate == slotDate.format(DATE_FMT) && it.mealType == slotMeal
            }
            RecipePickerSheet(
                recipes = state.recipes,
                onSpin = {
                    vm.spinSlot(slotDate, slotMeal)
                    pickerTarget = null
                },
                onRemove = slotEntry?.let { e ->
                    {
                        vm.removeEntry(e.id)
                        pickerTarget = null
                    }
                },
                onPick = { recipeId ->
                    vm.addEntry(recipeId, slotDate, slotMeal)
                    pickerTarget = null
                },
                onCustom = { name ->
                    vm.addCustomEntry(name, slotDate, slotMeal)
                    pickerTarget = null
                },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MealCell(
    title: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .border(1.dp, if (title != null) ChalkPurple.copy(alpha = 0.4f) else ChalkPurple, MaterialTheme.shapes.small)
            .background(
                if (title != null) ChalkSurface.copy(alpha = 0.75f) else ChalkSurface.copy(alpha = 0.5f),
                MaterialTheme.shapes.small,
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .heightIn(min = MinTapTarget),
    ) {
        Text(
            text = title ?: "+",
            style = if (title != null) MaterialTheme.typography.labelMedium else MaterialTheme.typography.headlineSmall,
            maxLines = 5,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            color = if (title != null) MaterialTheme.colorScheme.onSurface else ChalkPurple,
            modifier = Modifier.padding(2.dp),
        )
    }
}

@Composable
private fun WeekHeader(
    weekStart: LocalDate,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTapTarget)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ChalkRoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Previous week", onPrev)
        Text(
            text = "${weekStart.format(DateTimeFormatter.ofPattern("MMM d"))} - " +
                "${weekStart.plusDays(6).format(DateTimeFormatter.ofPattern("MMM d, yyyy"))}",
            style = MaterialTheme.typography.titleSmall,
        )
        ChalkRoundIconButton(Icons.AutoMirrored.Filled.ArrowForward, "Next week", onNext)
    }
}

@Composable
private fun RecipePickerSheet(
    recipes: List<org.greensidegaming.chalkboard.data.cookbook.RecipeEntity>,
    onSpin: () -> Unit,
    onRemove: (() -> Unit)?,
    onPick: (String) -> Unit,
    onCustom: (String) -> Unit,
) {
    var customName by remember { mutableStateOf<String?>(null) }
    customName?.let { name ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { customName = null },
            title = { Text("Custom meal") },
            text = {
                ChalkTextField(
                    value = name,
                    onValueChange = { customName = it },
                    label = "Meal name, like Sandwiches",
                    imeAction = ImeAction.Done,
                )
            },
            confirmButton = { ChalkChipButton(text = "Add", onClick = { onCustom(name) }, enabled = name.isNotBlank()) },
            dismissButton = { ChalkChipButton(text = "Cancel", onClick = { customName = null }) },
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 32.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text(
            text = "Pick a recipe",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            ChalkChipButton(text = "Spin for me", onClick = onSpin, icon = Icons.Filled.Casino, modifier = Modifier.weight(1f), large = true)
            if (onRemove != null) {
                ChalkChipButton(text = "Remove meal", onClick = onRemove, modifier = Modifier.weight(1f), large = true)
            }
        }
        Text(
            text = "+ Custom Meal",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = ChalkPurple,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTapTarget)
                .clickable { customName = "" }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
        recipes.forEach { recipe ->
            Text(
                text = recipe.title,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTapTarget)
                    .clickable { onPick(recipe.id) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}
