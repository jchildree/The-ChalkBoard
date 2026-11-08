package com.chalkboard.app.ui.shopping

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import com.chalkboard.app.ui.components.ChalkTopBar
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
import com.chalkboard.app.data.shopping.LineItemDto
import com.chalkboard.app.ui.theme.ChalkBorder
import com.chalkboard.app.ui.theme.ChalkError
import com.chalkboard.app.ui.theme.ChalkInk
import com.chalkboard.app.ui.theme.ChalkPurple
import com.chalkboard.app.ui.theme.ChalkPurpleMid
import com.chalkboard.app.ui.theme.ChalkPurpleText
import com.chalkboard.app.ui.theme.ChalkPurpleWash
import com.chalkboard.app.ui.theme.MinTapTarget
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val scaleSteps = listOf(0.5, 1.0, 1.5, 2.0, 3.0, 4.0)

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

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { ModeToggle(mode = state.mode, onSelect = viewModel::setMode) }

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

            item { ScaleStepper(scale = state.scale, onSelect = viewModel::setScale) }

            item { GenerateButton(enabled = !state.loading, loading = state.loading) { viewModel.generate() } }

            state.calendarNote?.let {
                item { Text(text = it, style = MaterialTheme.typography.labelSmall, color = ChalkPurpleText) }
            }
            state.error?.let {
                item { Text(text = it, style = MaterialTheme.typography.bodyMedium, color = ChalkError) }
            }

            val result = state.result
            if (state.loading) {
                item { Text(text = "Building your list...", color = ChalkPurpleText) }
            } else if (result != null) {
                resultList(
                    aisles = result.aisles.map { it.name to it.items } +
                        if (result.ungrouped.isEmpty()) emptyList() else listOf("Other" to result.ungrouped),
                    struckThrough = state.struckThrough,
                    onToggleStruck = viewModel::toggleStruck,
                )
            }
        }
    }
}

@Composable
private fun ModeToggle(mode: SourceMode, onSelect: (SourceMode) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Pill(label = "Recipes", selected = mode == SourceMode.AdHoc, modifier = Modifier.weight(1f)) {
            onSelect(SourceMode.AdHoc)
        }
        Pill(label = "Calendar", selected = mode == SourceMode.Calendar, modifier = Modifier.weight(1f)) {
            onSelect(SourceMode.Calendar)
        }
    }
}

@Composable
private fun Pill(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .heightIn(min = MinTapTarget)
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) ChalkPurple else ChalkPurpleWash)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (selected) Color.White else ChalkPurpleText,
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

@Composable
private fun ScaleStepper(scale: Double, onSelect: (Double) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = "Scale", style = MaterialTheme.typography.labelSmall, color = ChalkPurpleText)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            scaleSteps.forEach { step ->
                Pill(
                    label = "${formatScale(step)}x",
                    selected = step == scale,
                    modifier = Modifier.weight(1f),
                ) { onSelect(step) }
            }
        }
    }
}

@Composable
private fun GenerateButton(enabled: Boolean, loading: Boolean, onClick: () -> Unit) {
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
            text = if (loading) "Working..." else "Generate list",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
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

internal fun formatQuantity(quantity: Double): String =
    if (quantity == quantity.toLong().toDouble()) quantity.toLong().toString()
    else quantity.toString()

internal fun formatLine(line: LineItemDto): String {
    val qty = formatQuantity(line.quantity)
    val unit = line.unit.trim()
    return if (unit.isEmpty()) "$qty ${line.name}" else "$qty $unit ${line.name}"
}

private fun formatScale(scale: Double): String =
    if (scale == scale.toLong().toDouble()) scale.toLong().toString() else scale.toString()

private fun formatDate(ts: Long): String =
    SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(ts))
