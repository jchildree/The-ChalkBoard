package org.greensidegaming.chalkboard.ui.shopping

import org.greensidegaming.chalkboard.data.cookbook.tidyQuantity
import org.greensidegaming.chalkboard.data.cookbook.formatAmount
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import org.greensidegaming.chalkboard.ui.components.ChalkTopBar
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import org.greensidegaming.chalkboard.ui.components.CategoryPicker
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import org.greensidegaming.chalkboard.data.shopping.ShoppingListItem
import org.greensidegaming.chalkboard.data.shopping.isSameItemName
import org.greensidegaming.chalkboard.ui.components.ChalkCheckBox
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import org.greensidegaming.chalkboard.ui.components.PrimaryButton
import org.greensidegaming.chalkboard.ui.components.ChalkTextButton
import org.greensidegaming.chalkboard.ui.components.ChalkRoundIconButton
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.data.shopping.LineItemDto
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkError
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleMid
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.greensidegaming.chalkboard.ui.theme.ChalkOnPurple

private val scaleSteps = listOf(0.5, 1.0, 1.5, 2.0, 3.0, 4.0)

private val aisleChoices = listOf(
    "Produce", "Dairy", "Meat", "Seafood", "Bakery", "Pantry", "Spices", "Condiments", "Frozen", "Household",
)

@Composable
fun ShoppingScreen(
    onBack: () -> Unit,
    onOpenChalky: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: ShoppingViewModel = viewModel(factory = ShoppingViewModel.Factory)
    val state by viewModel.uiState.collectAsState()
    val recipes by viewModel.recipes.collectAsState()
    val listItems by viewModel.listItems.collectAsState()
    var tab by rememberSaveable { mutableStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ChalkTopBar(
            title = "Shopping list",
            onBack = onBack,
            onOpenChalky = onOpenChalky,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
        )

        val listState = rememberLazyListState()
        val scope = rememberCoroutineScope()
        // A fresh result brings "Add all to my list" to the top of the screen.
        LaunchedEffect(state.loading, state.result) {
            if (tab == 1 && !state.loading && state.result != null) {
                // Four rows sit above the notes: tabs, mode, scale, picker.
                listState.animateScrollToItem(4 + listOfNotNull(state.calendarNote, state.error).size)
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Pill(label = "My list", selected = tab == 0, modifier = Modifier.weight(1f)) { tab = 0; viewModel.clearAddedNote() }
                    Pill(label = "Build from recipes", selected = tab == 1, modifier = Modifier.weight(1f)) { tab = 1; viewModel.clearAddedNote() }
                }
            }

            if (tab == 0) {
                state.addedNote?.let {
                    item { Text(text = it, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = ChalkPurple) }
                }
                myList(
                    items = listItems,
                    onAdd = viewModel::addItem,
                    onChecked = viewModel::setChecked,
                    onRemove = viewModel::removeItem,
                    onMove = viewModel::moveItem,
                    onQuantity = viewModel::setQuantity,
                    onClearChecked = viewModel::clearChecked,
                    onFinish = viewModel::finishShopping,
                )
                return@LazyColumn
            }

            item { ModeToggle(mode = state.mode, onSelect = viewModel::setMode) }

            item { ScaleStepper(scale = state.scale, onSelect = viewModel::setScale) }

            item {
                when (state.mode) {
                    SourceMode.AdHoc -> RecipePicker(
                        recipes = recipes.map { it.id to it.title },
                        selected = state.selectedRecipeIds,
                        onToggle = viewModel::toggleRecipe,
                    )
                    SourceMode.Calendar -> RangePickers(
                        startTs = state.rangeStartTs,
                        endTs = state.rangeEndTs,
                        onRange = viewModel::setRange,
                    )
                }
            }

            state.calendarNote?.let {
                item { Text(text = it, style = MaterialTheme.typography.labelSmall, color = ChalkPurpleText) }
            }
            state.error?.let {
                item { Text(text = it, style = MaterialTheme.typography.bodyMedium, color = ChalkError) }
            }

            val result = state.result
            if (result != null && !state.loading) {
                item {
                    val count = linesToAdd(result, state.struckThrough)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PrimaryButton(
                            text = when (count) {
                                0 -> "Nothing to add"
                                1 -> "Add 1 item to my list"
                                else -> "Add $count items to my list"
                            },
                            enabled = count > 0,
                            onClick = {
                                viewModel.addResultToList()
                                tab = 0
                                scope.launch { listState.scrollToItem(0) }
                            },
                        )
                        Text(
                            text = "Crossed-off items are skipped. Tap an item to cross it off or put it back.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChalkInk,
                        )
                    }
                }
            }
            if (state.loading) {
                item { Text(text = "Building your list...", color = ChalkPurpleText) }
            } else if (result != null) {
                resultList(
                    aisles = result.aisles.map { it.name to it.items } +
                        if (result.ungrouped.isEmpty()) emptyList() else listOf("Other" to result.ungrouped),
                    struckThrough = state.struckThrough,
                    onToggleStruck = viewModel::toggleStruck,
                )
                // Room below a short result, so the button can still reach the top.
                item { Spacer(Modifier.fillParentMaxHeight(0.8f)) }
            }
        }

        // Pinned, so it is reachable without scrolling past every recipe.
        if (tab == 1) {
            val picked = state.selectedRecipeIds.size
            GenerateButton(
                label = when {
                    state.mode != SourceMode.AdHoc || picked == 0 -> "Generate list"
                    picked == 1 -> "Generate list (1 recipe)"
                    else -> "Generate list ($picked recipes)"
                },
                enabled = !state.loading,
                loading = state.loading,
            ) { viewModel.generate() }
        }
    }
}

@Composable
private fun ModeToggle(mode: SourceMode, onSelect: (SourceMode) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Pill(label = "Recipes", selected = mode == SourceMode.AdHoc, modifier = Modifier.weight(1f)) {
            onSelect(SourceMode.AdHoc)
        }
        Pill(label = "Meal plan", selected = mode == SourceMode.Calendar, modifier = Modifier.weight(1f)) {
            onSelect(SourceMode.Calendar)
        }
    }
}

@Composable
private fun Pill(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = MinTapTarget)
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) ChalkPurple else ChalkPurpleWash)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (selected) ChalkOnPurple else ChalkPurpleText,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RecipePicker(
    recipes: List<Pair<String, String>>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
) {
    if (recipes.isEmpty()) {
        Text(text = "Add recipes first to build a list.", color = ChalkPurpleText)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        recipes.forEach { (id, title) ->
            val isSelected = selected.contains(id)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) ChalkPurpleWash else Color.Transparent,
                border = BorderStroke(1.dp, ChalkBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = MinTapTarget)
                        .clickable { onToggle(id) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(text = if (isSelected) "[x]" else "[ ]", color = ChalkPurple)
                    Text(text = title, color = ChalkInk)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangePickers(startTs: Long?, endTs: Long?, onRange: (Long?, Long?) -> Unit) {
    var picking by remember { mutableStateOf<String?>(null) }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        DateField(label = "Start", ts = startTs, modifier = Modifier.weight(1f)) { picking = "start" }
        DateField(label = "End", ts = endTs, modifier = Modifier.weight(1f)) { picking = "end" }
    }

    val active = picking
    if (active != null) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = if (active == "start") startTs else endTs,
        )
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    val chosen = pickerState.selectedDateMillis
                    if (active == "start") onRange(chosen, endTs) else onRange(startTs, chosen)
                    picking = null
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { picking = null }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun DateField(label: String, ts: Long?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ChalkPurpleWash,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clickable(onClick = onClick)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = ChalkPurpleText)
            Text(text = ts?.let { formatDate(it) } ?: "Pick date", color = ChalkInk)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScaleStepper(scale: Double, onSelect: (Double) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = "Scale", style = MaterialTheme.typography.labelSmall, color = ChalkPurpleText)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            scaleSteps.forEach { step ->
                Pill(
                    label = "${formatScale(step)}x",
                    selected = step == scale,
                    modifier = Modifier.width(IntrinsicSize.Max).widthIn(min = 52.dp),
                ) { onSelect(step) }
            }
        }
    }
}

@Composable
private fun GenerateButton(label: String, enabled: Boolean, loading: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTapTarget)
            .clip(RoundedCornerShape(24.dp))
            .background(if (enabled) ChalkPurple else ChalkPurpleMid)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (loading) "Working..." else label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (enabled) ChalkOnPurple else Color.White,
        )
    }
}

private fun LazyListScope.resultList(
    aisles: List<Pair<String, List<LineItemDto>>>,
    struckThrough: Set<String>,
    onToggleStruck: (String) -> Unit,
) {
    if (aisles.isEmpty()) {
        item { Text(text = "Nothing to buy.", color = ChalkPurpleText) }
        return
    }
    aisles.forEach { (aisleName, items) ->
        item {
            Text(
                text = aisleName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
            )
        }
        items(items) { line ->
            val struck = struckThrough.contains(line.name)
            Text(
                text = formatLine(line),
                style = MaterialTheme.typography.bodyLarge,
                color = if (struck) ChalkPurpleText else ChalkInk,
                textDecoration = if (struck) TextDecoration.LineThrough else TextDecoration.None,
                modifier = Modifier
                    .heightIn(min = MinTapTarget)
                    .clickable { onToggleStruck(line.name) }
                    .padding(start = 8.dp, top = 12.dp, bottom = 12.dp),
            )
        }
    }
}

internal fun formatLine(line: LineItemDto): String {
    if (line.quantity <= 0.0) return line.name
    val qty = formatAmount(line.quantity)
    val unit = line.unit.trim()
    return if (unit.isEmpty()) "$qty ${line.name}" else "$qty $unit ${line.name}"
}

private fun formatScale(scale: Double): String =
    if (scale == scale.toLong().toDouble()) scale.toLong().toString() else scale.toString()

// The date picker's value is midnight UTC of the chosen day, so show it in UTC or it reads a day early.
private fun formatDate(ts: Long): String =
    SimpleDateFormat("MMM d", Locale.getDefault()).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.format(Date(ts))

private fun LazyListScope.myList(
    items: List<ShoppingListItem>,
    onAdd: (String, String, String) -> Unit,
    onChecked: (String, Boolean) -> Unit,
    onRemove: (String) -> Unit,
    onMove: (String, String) -> Unit,
    onQuantity: (String, String) -> Unit,
    onClearChecked: () -> Unit,
    onFinish: () -> Unit,
) {
    item { AddItemRow(existing = items, onAdd = onAdd) }

    if (items.isEmpty()) {
        item {
            Text(
                text = "Nothing on your list yet. Add an item above, or build a list from recipes.",
                color = ChalkPurpleText,
            )
        }
        return
    }

    val open = items.filter { !it.checked }
    val done = items.filter { it.checked }

    open.groupBy { it.aisle.ifBlank { "Sorting..." } }.toSortedMap().forEach { (aisle, group) ->
        item(key = "aisle-$aisle") {
            Text(
                text = aisle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
            )
        }
        items(group, key = { it.id }) { ListItemRow(it, onChecked, onRemove, onMove, onQuantity) }
    }

    item(key = "finish") { FinishShopping(count = items.size, onConfirm = onFinish) }

    if (done.isNotEmpty()) {
        item(key = "done-gap") {
            androidx.compose.foundation.layout.Column {
                Spacer(Modifier.height(12.dp))
                androidx.compose.material3.HorizontalDivider(thickness = 3.dp, color = ChalkPurpleMid)
            }
        }
        item(key = "done-header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "In the cart (${done.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkPurpleText,
                )
                ChalkChipButton(text = "Clear", onClick = onClearChecked)
            }
        }
        items(done, key = { it.id }) { ListItemRow(it, onChecked, onRemove, onMove, onQuantity) }
    }
}

@Composable
private fun FinishShopping(count: Int, onConfirm: () -> Unit) {
    var asking by remember { mutableStateOf(false) }
    PrimaryButton(text = "Done shopping - add to pantry", onClick = { asking = true })
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text("Finish this list?") },
            text = { Text("All $count items and their quantities go into the pantry, and the list is cleared.") },
            confirmButton = { ChalkTextButton(onClick = { asking = false; onConfirm() }) { Text("Add to pantry") } },
            dismissButton = { ChalkTextButton(onClick = { asking = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AddItemRow(existing: List<ShoppingListItem>, onAdd: (String, String, String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var qty by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    val submit = {
        if (name.isNotBlank()) {
            onAdd(name, qty, category)
            name = ""
            qty = ""
            category = ""
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Add item") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = qty,
                onValueChange = { qty = it },
                label = { Text("Qty") },
                singleLine = true,
                modifier = Modifier.weight(0.45f),
            )
            ChalkRoundIconButton(icon = Icons.Filled.Add, description = "Add item", onClick = submit)
        }
        val duplicate = existing.firstOrNull { isSameItemName(it.name, name) }
        if (duplicate != null) {
            val amount = duplicate.quantity.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
            Text(
                text = "${duplicate.name} is already on your list$amount. Adding will update that line.",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = ChalkPurple,
            )
        }
        CategoryPicker(value = category, onValueChange = { category = it }, label = "Category (optional)", compact = true)
    }
}

@Composable
private fun ListItemRow(
    item: ShoppingListItem,
    onChecked: (String, Boolean) -> Unit,
    onRemove: (String) -> Unit,
    onMove: (String, String) -> Unit,
    onQuantity: (String, String) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    if (editing) {
        var text by remember { mutableStateOf(item.quantity) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Amount for " + item.name) },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Amount") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    editing = false
                    onQuantity(item.id, text)
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } },
        )
    }
    // The name has its own line so the buttons below never squeeze it.
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTapTarget),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChalkCheckBox(checked = item.checked, onClick = { onChecked(item.id, !item.checked) })
            Spacer(Modifier.width(8.dp))
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyLarge,
                color = if (item.checked) ChalkPurpleText else ChalkInk,
                textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onChecked(item.id, !item.checked) }
                    .padding(vertical = 12.dp),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChalkChipButton(
                text = tidyQuantity(item.quantity).ifBlank { "Qty" },
                onClick = { editing = true },
                modifier = Modifier.padding(end = 4.dp),
            )
            Box {
                ChalkChipButton(
                    text = item.aisle.ifBlank { "Sort" },
                    onClick = { menuOpen = true },
                    modifier = Modifier.padding(end = 8.dp),
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    aisleChoices.forEach { aisle ->
                        DropdownMenuItem(
                            text = { Text(aisle) },
                            onClick = {
                                menuOpen = false
                                onMove(item.id, aisle)
                            },
                        )
                    }
                }
            }
            ChalkRoundIconButton(icon = Icons.Filled.Close, description = "Remove " + item.name, onClick = { onRemove(item.id) })
        }
    }
}
