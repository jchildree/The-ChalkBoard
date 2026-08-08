package com.chalkboard.app.ui.cookbook

import androidx.compose.foundation.BorderStroke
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
                state.recipes.forEach { RecipeCard(it) }
            }
        }
    }
}

@Composable
private fun RecipeCard(recipe: RecipeEntity) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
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
