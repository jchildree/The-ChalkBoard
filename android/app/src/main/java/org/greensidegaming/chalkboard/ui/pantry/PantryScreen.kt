package org.greensidegaming.chalkboard.ui.pantry

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.data.inbox.PantryItemEntity
import org.greensidegaming.chalkboard.ui.components.CategoryPicker
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import org.greensidegaming.chalkboard.ui.components.ChalkTextButton
import org.greensidegaming.chalkboard.ui.components.ChalkTopBar
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import org.greensidegaming.chalkboard.ui.theme.ChalkOnPurple

// Recipes | Pantry switch shared by the two Cookbook-section screens.
@Composable
fun CookbookTabs(pantrySelected: Boolean, onRecipes: () -> Unit, onPantry: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TabPill("Recipes", !pantrySelected, onRecipes, Modifier.weight(1f))
        TabPill("Pantry", pantrySelected, onPantry, Modifier.weight(1f))
    }
}

@Composable
private fun TabPill(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .heightIn(min = MinTapTarget)
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) ChalkPurple else ChalkPurpleWash)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (selected) ChalkOnPurple else ChalkPurple,
        )
    }
}

@Composable
fun PantryScreen(
    onShowRecipes: () -> Unit,
    onOpenChalky: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: PantryViewModel = viewModel(factory = PantryViewModel.Factory)
    val items by viewModel.items.collectAsState()
    val priceLabels by viewModel.priceLabels.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }
    var showStaples by rememberSaveable { mutableStateOf(false) }

    val missing = missingStaples(items.map { it.name })

    if (showStaples) {
        StaplesDialog(
            staples = missing,
            onDismiss = { showStaples = false },
            onAdd = {
                viewModel.addStaples(it)
                showStaples = false
            },
        )
    }

    if (showAdd) {
        AddPantryDialog(
            existing = items,
            onDismiss = { showAdd = false },
            onAdd = { name, category, quantity ->
                viewModel.add(name, category, quantity)
                showAdd = false
            },
        )
    }

    val shown = items.filter {
        query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) ||
            it.category.contains(query.trim(), ignoreCase = true)
    }
    val grouped = shown.groupBy { it.category.ifBlank { "Uncategorized" } }.toSortedMap(String.CASE_INSENSITIVE_ORDER)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ChalkTopBar(title = "Pantry", onOpenChalky = onOpenChalky, onOpenSettings = onOpenSettings, onLogout = onLogout)
        Text(
            text = "What's in the Pantry?",
            style = MaterialTheme.typography.bodyMedium,
            color = ChalkPurpleText,
        )
        CookbookTabs(pantrySelected = true, onRecipes = onShowRecipes, onPantry = {})
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search ${items.size} items") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChalkChipButton(text = "Add", onClick = { showAdd = true }, modifier = Modifier.weight(1f), large = true)
            if (missing.isNotEmpty()) {
                ChalkChipButton(text = "Add the basics", onClick = { showStaples = true }, modifier = Modifier.weight(1f), large = true)
            }
        }
        if (items.isEmpty()) {
            Text(
                text = "Nothing tracked yet. Add an item, or scan a receipt in Family to stock the pantry.",
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkPurpleText,
            )
        } else if (shown.isEmpty()) {
            Text("No items match.", style = MaterialTheme.typography.bodyMedium, color = ChalkPurpleText)
        }
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            grouped.forEach { (category, rows) ->
                item(key = "h-$category") {
                    Text(
                        text = "${category.uppercase()} - ${rows.size}",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                        color = ChalkPurpleText,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                items(rows, key = { it.id }) { item ->
                    PantryRow(
                        item = item,
                        priceLabel = priceLabels[item.name.trim().lowercase()],
                        onChange = { viewModel.setQuantity(item, it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PantryRow(item: PantryItemEntity, priceLabel: String?, onChange: (Int) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    if (editing) {
        // Starts empty so typing does not append to the old number.
        var text by remember { mutableStateOf("") }
        val entered = text.toIntOrNull() ?: 0
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Quantity for ${item.name}") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { input -> text = input.filter { it.isDigit() }.take(6) },
                    label = { Text("Quantity (now ${item.quantity})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            },
            confirmButton = {
                ChalkTextButton(
                    onClick = {
                        editing = false
                        onChange(entered)
                    },
                    // 0 would delete the item; that stays on the minus button.
                    enabled = entered >= 1,
                ) { Text("Save") }
            },
            dismissButton = { ChalkTextButton(onClick = { editing = false }) { Text("Cancel") } },
        )
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.heightIn(min = MinTapTarget).padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                if (!priceLabel.isNullOrEmpty()) {
                    Text(text = priceLabel, style = MaterialTheme.typography.labelSmall, color = ChalkPurpleText)
                }
            }
            // Minus at 1 removes the item.
            IconButton(onClick = { onChange(item.quantity - 1) }) {
                Icon(Icons.Default.Remove, contentDescription = "Use one ${item.name}", tint = ChalkPurple)
            }
            Box(
                modifier = Modifier
                    .heightIn(min = MinTapTarget)
                    .widthIn(min = MinTapTarget)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ChalkPurpleWash)
                    .clickable(onClickLabel = "Enter quantity for ${item.name}") { editing = true }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${item.quantity}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
            }
            IconButton(onClick = { onChange(item.quantity + 1) }) {
                Icon(Icons.Default.Add, contentDescription = "Add one ${item.name}", tint = ChalkPurple)
            }
        }
    }
}

@Composable
internal fun StaplesDialog(staples: List<Staple>, onDismiss: () -> Unit, onAdd: (List<Staple>) -> Unit) {
    var picked by rememberSaveable { mutableStateOf(listOf<String>()) }
    // A sync can add a ticked staple while the dialog is open.
    val chosen = staples.filter { it.name in picked }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("What do you have?") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                staples.groupBy { it.category }.forEach { (category, rows) ->
                    Text(
                        text = category.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                        color = ChalkPurpleText,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    rows.forEach { staple ->
                        val checked = staple.name in picked
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MinTapTarget)
                                .toggleable(value = checked, role = Role.Checkbox) {
                                    picked = if (it) picked + staple.name else picked - staple.name
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Text(staple.name, style = MaterialTheme.typography.bodyMedium, color = ChalkInk)
                        }
                    }
                }
            }
        },
        confirmButton = {
            ChalkTextButton(
                onClick = { onAdd(chosen) },
                enabled = chosen.isNotEmpty(),
            ) { Text("Add ${chosen.size}") }
        },
        dismissButton = { ChalkTextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AddPantryDialog(
    existing: List<PantryItemEntity>,
    onDismiss: () -> Unit,
    onAdd: (name: String, category: String, quantity: Int) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add pantry item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                findPantryItem(existing, name)?.let { dup ->
                    val total = dup.quantity + (quantity.toIntOrNull() ?: 1).coerceAtLeast(1)
                    Text(
                        text = "${dup.name} is already in your pantry (${dup.quantity}). Adding raises it to $total.",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ChalkPurpleText,
                    )
                }
                CategoryPicker(value = category, onValueChange = { category = it })
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { input -> quantity = input.filter { it.isDigit() } },
                    label = { Text("Quantity") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            ChalkTextButton(
                onClick = { onAdd(name, category, quantity.toIntOrNull() ?: 1) },
                enabled = name.isNotBlank(),
            ) { Text("Add") }
        },
        dismissButton = { ChalkTextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
