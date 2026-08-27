package com.chalkboard.app.ui.cookbook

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.chalkboard.app.data.cookbook.DedupCandidate
import com.chalkboard.app.data.cookbook.ImportedRecipeDto
import com.chalkboard.app.data.cookbook.RecipeEntity
import com.chalkboard.app.ui.theme.ChalkBorder
import com.chalkboard.app.ui.theme.ChalkError
import com.chalkboard.app.ui.theme.ChalkInk
import com.chalkboard.app.ui.theme.ChalkPurple
import com.chalkboard.app.ui.theme.ChalkPurpleText
import com.chalkboard.app.ui.theme.ChalkPurpleWash
import com.chalkboard.app.ui.theme.MinTapTarget

@Composable
fun ImportRecipeScreen(
    onBack: () -> Unit,
    onReady: (ImportedRecipeDto) -> Unit,
    onViewExisting: (String) -> Unit,
    onOpenChalky: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: ImportRecipeViewModel = viewModel(factory = ImportRecipeViewModel.Factory)
    val cookbookViewModel: CookbookViewModel = viewModel(factory = CookbookViewModel.Factory)
    val importState by viewModel.state.collectAsState()
    val cookbookState by cookbookViewModel.uiState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }

    val communityRecipes = cookbookState.rows.filter { it.recipe.isCommunity }

    when (val s = importState) {
        is ImportRecipeState.Ready -> {
            onReady(s.imported)
            viewModel.resetToIdle()
        }
        else -> Unit
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ChalkTopBar(
            title = "Browse & Import",
            onBack = onBack,
            onOpenChalky = onOpenChalky,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
        )

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Community") },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("From URL") },
            )
        }

        when (val s = importState) {
            is ImportRecipeState.Error -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ChalkError),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = s.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkError,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
            is ImportRecipeState.DedupCheck -> {
                DedupBottomSheet(
                    candidates = s.candidates,
                    onProceed = { viewModel.confirmImport(s.imported) },
                    onViewExisting = onViewExisting,
                )
            }
            else -> Unit
        }

        val isLoading = importState is ImportRecipeState.Loading

        when (selectedTab) {
            0 -> CommunityTab(
                recipes = communityRecipes,
                isLoading = isLoading,
                onClone = { viewModel.cloneCommunity(it) },
            )
            1 -> FromUrlTab(
                isLoading = isLoading,
                onImport = { viewModel.importFromUrl(it) },
            )
        }
    }
}

@Composable
private fun CommunityTab(
    recipes: List<RecipeRow>,
    isLoading: Boolean,
    onClone: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (recipes.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ChalkBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "No community recipes available.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkPurpleText,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            recipes.forEach { row ->
                CommunityRecipeCard(
                    row = row,
                    isLoading = isLoading,
                    onClone = { onClone(row.recipe.id) },
                )
            }
        }
    }
}

@Composable
private fun CommunityRecipeCard(
    row: RecipeRow,
    isLoading: Boolean,
    onClone: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = row.recipe.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
            )
            if (row.recipe.description.isNotBlank()) {
                Text(
                    text = row.recipe.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkPurpleText,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTapTarget)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (isLoading) ChalkPurpleWash else ChalkPurple)
                    .clickable(enabled = !isLoading, onClick = onClone)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Add to My Cookbook",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (isLoading) ChalkPurpleText else Color.White,
                )
            }
        }
    }
}

@Composable
private fun FromUrlTab(
    isLoading: Boolean,
    onImport: (String) -> Unit,
) {
    var url by remember { mutableStateOf("") }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            placeholder = { Text("Paste recipe URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTapTarget)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    when {
                        isLoading -> ChalkPurpleWash
                        url.isBlank() -> ChalkPurpleWash
                        else -> ChalkPurple
                    }
                )
                .clickable(enabled = !isLoading && url.isNotBlank()) { onImport(url.trim()) }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (isLoading) "Importing..." else "Import",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (!isLoading && url.isNotBlank()) Color.White else ChalkPurpleText,
            )
        }
    }
}

@Composable
private fun DedupBottomSheet(
    candidates: List<DedupCandidate>,
    onProceed: () -> Unit,
    onViewExisting: (String) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ChalkPurpleWash,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Similar recipes found",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
            )
            candidates.forEach { candidate ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ChalkBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = candidate.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = ChalkInk,
                        )
                        Text(
                            text = "Title match: ${(candidate.titleSimilarity * 100).toInt()}%  |  Ingredients: ${(candidate.ingredientOverlap * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChalkPurpleText,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = MinTapTarget)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(ChalkPurpleWash)
                                    .clickable { onViewExisting(candidate.id) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "View existing",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ChalkPurpleText,
                                )
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = MinTapTarget)
                        .clip(RoundedCornerShape(22.dp))
                        .background(ChalkPurple)
                        .clickable(onClick = onProceed)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Keep mine",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = MinTapTarget)
                        .clip(RoundedCornerShape(22.dp))
                        .background(ChalkPurpleWash)
                        .clickable(onClick = onProceed)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Keep both",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = ChalkPurpleText,
                    )
                }
            }
        }
    }
}
