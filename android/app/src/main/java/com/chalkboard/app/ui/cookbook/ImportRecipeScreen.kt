package com.chalkboard.app.ui.cookbook

import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chalkboard.app.data.cookbook.CommunityRecipeDto
import com.chalkboard.app.data.cookbook.DedupCandidate
import com.chalkboard.app.data.cookbook.ImportedRecipeDto
import com.chalkboard.app.ui.components.ChalkTopBar
import com.chalkboard.app.ui.theme.ChalkBorder
import com.chalkboard.app.ui.theme.ChalkError
import com.chalkboard.app.ui.theme.ChalkInk
import com.chalkboard.app.ui.theme.ChalkPurple
import com.chalkboard.app.ui.theme.ChalkPurpleText
import com.chalkboard.app.ui.theme.ChalkPurpleWash
import com.chalkboard.app.ui.theme.MinTapTarget
import com.chalkboard.app.ui.theme.ChalkOnPurple

@Composable
fun ImportRecipeScreen(
    onBack: () -> Unit,
    onReady: (ImportedRecipeDto) -> Unit,
    onAdded: () -> Unit = {},
    onViewExisting: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenChalky: () -> Unit = {},
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: ImportRecipeViewModel = viewModel(factory = ImportRecipeViewModel.Factory)
    val importState by viewModel.state.collectAsState()
    val communityState by viewModel.communityState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }

    when (val s = importState) {
        is ImportRecipeState.Ready -> {
            onReady(s.imported)
            viewModel.resetToIdle()
        }
        is ImportRecipeState.Added -> {
            onAdded()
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
            is ImportRecipeState.Duplicate -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ChalkError),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (s.title.isBlank()) "You already have this recipe." else "You already have \"${s.title}\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChalkInk,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            com.chalkboard.app.ui.components.ChalkChipButton(text = "Add anyway", onClick = { viewModel.cloneCommunity(s.id, force = true) }, modifier = Modifier.weight(1f), large = true)
                            com.chalkboard.app.ui.components.ChalkChipButton(text = "Dismiss", onClick = { viewModel.resetToIdle() }, modifier = Modifier.weight(1f), large = true)
                        }
                    }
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

        val isCloneLoading = importState is ImportRecipeState.Loading

        when (selectedTab) {
            0 -> CommunityTab(
                state = communityState,
                isCloneLoading = isCloneLoading,
                onClone = { viewModel.cloneCommunity(it) },
                onLoadMore = { viewModel.loadMoreCommunity() },
                onSearch = { search, cuisine, protein, dietary ->
                    viewModel.loadCommunity(search, cuisine, protein, dietary)
                },
                onFlag = { id -> viewModel.flagRecipe(id) {} },
                onOpenSettings = onOpenSettings,
            )
            1 -> FromUrlTab(
                isLoading = isCloneLoading,
                onImport = { viewModel.importFromUrl(it) },
            )
        }
    }
}

private val cuisineOptions = listOf("", "Italian", "Mexican", "Asian", "American", "Mediterranean")
private val proteinOptions = listOf("", "Chicken", "Beef", "Fish", "Pork", "Vegetarian", "Vegan")
private val dietaryOptions = listOf("", "Gluten-free", "Dairy-free", "Nut-free", "Low-carb")

@Composable
private fun CommunityTab(
    state: CommunityUiState,
    isCloneLoading: Boolean,
    onClone: (String) -> Unit,
    onLoadMore: () -> Unit,
    onSearch: (search: String, cuisine: String, protein: String, dietary: String) -> Unit,
    onFlag: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var cuisine by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var dietary by remember { mutableStateOf("") }

    if (state is CommunityUiState.Locked) {
        PlusUpsellCard(onOpenSettings = onOpenSettings)
        return
    }

    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Library recipes and photos from nicholaswilde.io/recipes (Apache-2.0). Tap to visit.",
            style = MaterialTheme.typography.labelMedium,
            color = ChalkPurple,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTapTarget)
                .clickable { uriHandler.openUri("https://nicholaswilde.io/recipes/") },
        )
        OutlinedTextField(
            value = search,
            onValueChange = {
                search = it
                onSearch(it, cuisine, protein, dietary)
            },
            placeholder = { Text("Search recipes") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CycleChip(label = "Cuisine", value = cuisine, options = cuisineOptions) {
                cuisine = it
                onSearch(search, it, protein, dietary)
            }
            CycleChip(label = "Protein", value = protein, options = proteinOptions) {
                protein = it
                onSearch(search, cuisine, it, dietary)
            }
            CycleChip(label = "Dietary", value = dietary, options = dietaryOptions) {
                dietary = it
                onSearch(search, cuisine, protein, it)
            }
        }

        when (state) {
            is CommunityUiState.Loading -> {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ChalkPurple)
                }
            }
            is CommunityUiState.Error -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ChalkError),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkError,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
            is CommunityUiState.Loaded -> {
                if (state.recipes.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ChalkBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "No community recipes found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChalkPurpleText,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else {
                    val listState = rememberLazyListState()
                    LaunchedEffect(listState) {
                        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
                            .collect { lastVisible ->
                                if (lastVisible != null && lastVisible >= state.recipes.size - 3) {
                                    onLoadMore()
                                }
                            }
                    }
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.recipes, key = { it.id }) { recipe ->
                            CommunityRecipeCard(
                                recipe = recipe,
                                isCloneLoading = isCloneLoading,
                                onClone = { onClone(recipe.id) },
                                onFlag = { onFlag(recipe.id) },
                            )
                        }
                        if (state.isLoadingMore) {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(color = ChalkPurple)
                                }
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun CycleChip(
    label: String,
    value: String,
    options: List<String>,
    onSelect: (String) -> Unit,
) {
    val display = if (value.isEmpty()) label else value
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = value.isNotEmpty(),
            onClick = { expanded = true },
            label = { Text(display) },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(if (option.isEmpty()) "Any" else option) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun CommunityRecipeCard(
    recipe: CommunityRecipeDto,
    isCloneLoading: Boolean,
    onClone: () -> Unit,
    onFlag: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }

    Box {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ChalkBorder),
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTapGestures(onLongPress = { showMenu = true })
                },
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RecipeTile(id = recipe.id, title = recipe.title, size = 56.dp, imageUrl = recipe.imageUrl)
                    Text(
                        text = recipe.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ChalkInk,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (recipe.description.isNotBlank()) {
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
                        .background(if (isCloneLoading) ChalkPurpleWash else ChalkPurple)
                        .clickable(enabled = !isCloneLoading, onClick = onClone)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Add to My Cookbook",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (isCloneLoading) ChalkPurpleText else ChalkOnPurple,
                    )
                }
            }
        }

        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(
                text = { Text("Flag recipe") },
                onClick = {
                    showMenu = false
                    onFlag()
                },
            )
        }
    }
}

@Composable
private fun PlusUpsellCard(onOpenSettings: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ChalkPurpleWash,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Community recipes require ChalkBoard Plus",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
            )
            Text(
                text = "Browse and clone thousands of family recipes shared by Plus members.",
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkPurpleText,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTapTarget)
                    .clip(RoundedCornerShape(22.dp))
                    .background(ChalkPurple)
                    .clickable(onClick = onOpenSettings)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Upgrade to Plus",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = ChalkOnPurple,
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
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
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
                color = if (!isLoading && url.isNotBlank()) ChalkOnPurple else ChalkPurpleText,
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        color = ChalkOnPurple,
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
