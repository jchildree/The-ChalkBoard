package com.chalkboard.app.ui.cookbook

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chalkboard.app.ui.theme.ChalkBorder
import com.chalkboard.app.ui.theme.ChalkInk
import com.chalkboard.app.ui.theme.ChalkPurple
import com.chalkboard.app.ui.theme.ChalkPurpleText
import com.chalkboard.app.ui.theme.ChalkPurpleWash
import com.chalkboard.app.ui.theme.MinTapTarget

@Composable
fun CookbookScreen(modifier: Modifier = Modifier) {
    val viewModel: CookbookViewModel = viewModel(factory = CookbookViewModel.Factory)
    val state by viewModel.uiState.collectAsState()
    var selectedId by remember { mutableStateOf<String?>(null) }
    var avoided by remember { mutableStateOf(emptySet<String>()) }

    val selected = state.rows.firstOrNull { it.recipe.id == selectedId }
    if (selected != null) {
        BackHandler { selectedId = null }
        RecipeDetail(
            row = selected,
            pinned = state.pinnedId == selected.recipe.id,
            onTogglePin = { viewModel.togglePin(selected.recipe.id) },
            onBack = { selectedId = null },
            modifier = modifier,
        )
        return
    }

    val allergens = state.rows.flatMap { it.recipe.allergens }.distinct().sorted()
    val visible = state.rows.filter { row -> row.recipe.allergens.none { it in avoided } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text(
                text = "Cookbook",
                style = MaterialTheme.typography.headlineMedium,
                color = ChalkInk,
            )
            Text(
                text = "What's for dinner?",
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkPurpleText,
            )
        }

        if (allergens.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                allergens.forEach { allergen ->
                    AllergenChip(
                        label = allergen,
                        avoided = allergen in avoided,
                        onClick = {
                            avoided = if (allergen in avoided) avoided - allergen else avoided + allergen
                        },
                    )
                }
            }
        }

        if (visible.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ChalkBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (state.rows.isEmpty()) "No recipes yet." else "No recipes match your filters.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkPurpleText,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                visible.forEach { row ->
                    RecipeCard(row = row, onClick = { selectedId = row.recipe.id })
                }
            }
        }
    }
}

@Composable
private fun AllergenChip(label: String, avoided: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = MinTapTarget)
            .clip(RoundedCornerShape(50))
            .background(if (avoided) ChalkPurple else ChalkPurpleWash)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (avoided) "no $label" else label,
            style = MaterialTheme.typography.labelMedium,
            color = if (avoided) Color.White else ChalkPurpleText,
        )
    }
}

@Composable
private fun RecipeCard(row: RecipeRow, onClick: () -> Unit) {
    val recipe = row.recipe
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${recipe.minutes} min",
                    style = MaterialTheme.typography.labelMedium,
                    color = ChalkPurple,
                )
            }
            Text(
                text = recipe.description,
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkPurpleText,
            )
            Text(
                text = "${row.matched.size}/${recipe.ingredients.size} in pantry",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkPurple,
            )
            if (recipe.allergens.isNotEmpty()) {
                Text(
                    text = "contains: ${recipe.allergens.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
            }
        }
    }
}

@Composable
private fun RecipeDetail(
    row: RecipeRow,
    pinned: Boolean,
    onTogglePin: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val recipe = row.recipe
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "< Back",
            style = MaterialTheme.typography.labelLarge,
            color = ChalkPurple,
            modifier = Modifier.clickable(onClick = onBack),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = recipe.title,
                style = MaterialTheme.typography.headlineMedium,
                color = ChalkInk,
            )
            Text(
                text = "${recipe.minutes} min - ${row.matched.size}/${recipe.ingredients.size} in pantry",
                style = MaterialTheme.typography.labelMedium,
                color = ChalkPurple,
            )
            Text(
                text = recipe.description,
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkPurpleText,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTapTarget)
                .clip(RoundedCornerShape(22.dp))
                .background(if (pinned) ChalkPurpleWash else ChalkPurple)
                .clickable(onClick = onTogglePin)
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (pinned) "Pinned - tap to remove" else "Pin to dinner",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (pinned) ChalkPurpleText else Color.White,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Ingredients",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
            )
            recipe.ingredients.forEach { ingredient ->
                val have = ingredient in row.matched
                Text(
                    text = "${if (have) "[x]" else "[ ]"} $ingredient",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (have) ChalkInk else ChalkPurpleText,
                )
            }
        }

        if (recipe.allergens.isNotEmpty()) {
            Text(
                text = "Contains: ${recipe.allergens.joinToString(", ")}",
                style = MaterialTheme.typography.labelMedium,
                color = ChalkPurpleText,
            )
        }
    }
}
