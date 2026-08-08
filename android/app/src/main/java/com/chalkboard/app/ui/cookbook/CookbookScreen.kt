package com.chalkboard.app.ui.cookbook

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chalkboard.app.data.cookbook.RecipeEntity
import com.chalkboard.app.ui.theme.ChalkBorder
import com.chalkboard.app.ui.theme.ChalkInk
import com.chalkboard.app.ui.theme.ChalkPurple
import com.chalkboard.app.ui.theme.ChalkPurpleText

@Composable
fun CookbookScreen(modifier: Modifier = Modifier) {
    val viewModel: CookbookViewModel = viewModel(factory = CookbookViewModel.Factory)
    val state by viewModel.uiState.collectAsState()
    var selectedId by remember { mutableStateOf<String?>(null) }

    val selected = state.recipes.firstOrNull { it.id == selectedId }
    if (selected != null) {
        BackHandler { selectedId = null }
        RecipeDetail(recipe = selected, onBack = { selectedId = null }, modifier = modifier)
        return
    }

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

        if (state.recipes.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ChalkBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "No recipes yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkPurpleText,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.recipes.forEach { recipe ->
                    RecipeCard(recipe = recipe, onClick = { selectedId = recipe.id })
                }
            }
        }
    }
}

@Composable
private fun RecipeCard(recipe: RecipeEntity, onClick: () -> Unit) {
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
    recipe: RecipeEntity,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
                text = "${recipe.minutes} min",
                style = MaterialTheme.typography.labelMedium,
                color = ChalkPurple,
            )
            Text(
                text = recipe.description,
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkPurpleText,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Ingredients",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
            )
            recipe.ingredients.forEach { ingredient ->
                Text(
                    text = "- $ingredient",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkInk,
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
