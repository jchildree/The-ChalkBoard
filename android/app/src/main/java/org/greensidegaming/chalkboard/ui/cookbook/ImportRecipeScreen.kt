package org.greensidegaming.chalkboard.ui.cookbook

import org.greensidegaming.chalkboard.LaunchFlags
import org.greensidegaming.chalkboard.ui.components.PrimaryButton
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.key
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Checkbox
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.data.cookbook.CommunityRecipeDto
import org.greensidegaming.chalkboard.data.cookbook.DedupCandidate
import org.greensidegaming.chalkboard.data.cookbook.ImportedRecipeDto
import org.greensidegaming.chalkboard.ui.components.ChalkTopBar
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkError
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import org.greensidegaming.chalkboard.ui.theme.ChalkOnPurple

@Composable
fun ImportRecipeScreen(
    onBack: () -> Unit,
    onAdd: (ImportedRecipeDto) -> Unit,
    onAdded: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenChalky: () -> Unit = {},
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: ImportRecipeViewModel = viewModel(factory = ImportRecipeViewModel.Factory)
    val importState by viewModel.state.collectAsState()
    val communityState by viewModel.communityState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(if (LaunchFlags.PLUS) 0 else 1) }
    val urlImports by viewModel.urlImports.collectAsState()
    val urlLoading by viewModel.urlLoading.collectAsState()
    val selected by viewModel.selected.collectAsState()

    when (importState) {
        is ImportRecipeState.Added -> {
            onAdded()
            viewModel.resetToIdle()
        }
        else -> Unit
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ChalkTopBar(
            title = if (LaunchFlags.PLUS) "Browse & Import" else "Import from link",
            onBack = onBack,
            onOpenChalky = onOpenChalky,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
        )

        if (LaunchFlags.PLUS) {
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
                            text = (if (s.added > 0) "Added ${s.added}. " else "") +
                                "You already have: " + s.titles.joinToString(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChalkInk,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            org.greensidegaming.chalkboard.ui.components.ChalkChipButton(text = "Add anyway", onClick = { viewModel.addSelected(force = true) }, modifier = Modifier.weight(1f), large = true)
                            org.greensidegaming.chalkboard.ui.components.ChalkChipButton(text = "Dismiss", onClick = { viewModel.clearSelected() }, modifier = Modifier.weight(1f), large = true)
                        }
                    }
                }
            }
            else -> Unit
        }

        val isAdding = importState is ImportRecipeState.Loading

        when (selectedTab) {
            0 -> CommunityTab(
                state = communityState,
                isAdding = isAdding,
                selected = selected.keys,
                onToggle = viewModel::toggleSelected,
                onAddSelected = { viewModel.addSelected() },
                onClearSelected = viewModel::clearSelected,
                onLoadMore = { viewModel.loadMoreCommunity() },
                onSearch = { search, cuisine, protein, dietary ->
                    viewModel.loadCommunity(search, cuisine, protein, dietary)
                },
                onFlag = { id -> viewModel.flagRecipe(id) {} },
                onOpenSettings = onOpenSettings,
            )
            1 -> FromUrlTab(
                isLoading = urlLoading,
                results = urlImports,
                onImport = { viewModel.importFromUrls(it) },
                onAdd = { item ->
                    item.recipe?.let(onAdd)
                    viewModel.markAdded(item.url)
                },
                onSkip = { viewModel.skipImport(it) },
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
    isAdding: Boolean,
    selected: Set<String>,
    onToggle: (CommunityRecipeDto) -> Unit,
    onAddSelected: () -> Unit,
    onClearSelected: () -> Unit,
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
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicTextField(
            value = search,
            onValueChange = {
                search = it
                onSearch(it, cuisine, protein, dietary)
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = ChalkInk),
            cursorBrush = SolidColor(ChalkPurple),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { field ->
                Box(
                    modifier = Modifier
                        .heightIn(min = MinTapTarget)
                        .border(1.dp, ChalkBorder, RoundedCornerShape(22.dp))
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (search.isEmpty()) {
                        Text("Search recipes", style = MaterialTheme.typography.bodyMedium, color = ChalkPurpleText)
                    }
                    field()
                }
            },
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
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    ) {
                        // Scrolls away with the list, so it costs no fixed space.
                        item {
                            Text(
                                text = "Recipes and photos: nicholaswilde.io/recipes (Apache-2.0)",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChalkPurple,
                                modifier = Modifier.clickable { uriHandler.openUri("https://nicholaswilde.io/recipes/") },
                            )
                        }
                        items(state.recipes, key = { it.id }) { recipe ->
                            CommunityRecipeCard(
                                recipe = recipe,
                                selected = recipe.id in selected,
                                onToggle = { onToggle(recipe) },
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

        if (selected.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ChalkChipButton(text = "Clear", onClick = onClearSelected, enabled = !isAdding, large = true)
                PrimaryButton(
                    text = if (isAdding) "Adding..." else "Add ${selected.size} to My Cookbook",
                    onClick = onAddSelected,
                    enabled = !isAdding,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun CycleChip(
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CommunityRecipeCard(
    recipe: CommunityRecipeDto,
    selected: Boolean,
    onToggle: () -> Unit,
    onFlag: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }

    Box {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (selected) ChalkPurpleWash else MaterialTheme.colorScheme.surface,
            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) ChalkPurple else ChalkBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .combinedClickable(onClick = onToggle, onLongClick = { showMenu = true }),
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RecipeTile(id = recipe.id, title = recipe.title, size = 56.dp, imageUrl = recipe.imageUrl)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = recipe.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ChalkInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (recipe.description.isNotBlank()) {
                        Text(
                            text = recipe.description,
                            style = MaterialTheme.typography.labelMedium,
                            color = ChalkPurpleText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Checkbox(checked = selected, onCheckedChange = null)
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
    results: List<UrlImport>,
    onImport: (String) -> Unit,
    onAdd: (UrlImport) -> Unit,
    onSkip: (String) -> Unit,
) {
    var links by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = links,
            onValueChange = { links = it },
            placeholder = { Text("Paste recipe links, one per line (up to 10)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth(),
        )
        PrimaryButton(
            text = if (isLoading) "Importing..." else "Import",
            onClick = { onImport(links) },
            enabled = !isLoading && links.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        )
        results.forEach { item ->
            key(item.url) {
                ImportResultCard(item, onAdd = { onAdd(item) }, onSkip = { onSkip(item.url) })
            }
        }
    }
}

@Composable
private fun ImportResultCard(item: UrlImport, onAdd: () -> Unit, onSkip: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val recipe = item.recipe
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ChalkPurpleWash,
        border = BorderStroke(1.dp, if (item.error != null) ChalkError else ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (recipe == null) {
                Text(text = item.url, style = MaterialTheme.typography.labelMedium, color = ChalkInk)
                Text(text = item.error.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = ChalkError)
                ChalkChipButton(text = "Dismiss", onClick = onSkip, large = true)
                return@Column
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                RecipeTile(id = item.url, title = recipe.title, imageUrl = recipe.imageUrl)
                Column {
                    Text(
                        text = recipe.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ChalkInk,
                    )
                    val time = if (recipe.minutes > 0) "${recipe.minutes} min - " else ""
                    Text(
                        text = "$time${recipe.ingredients.size} ingredients - ${recipe.steps.size} steps",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkPurpleText,
                    )
                }
            }
            if (item.duplicates.isNotEmpty() && !item.added) {
                Text(
                    text = "You may already have: " + item.duplicates.joinToString { it.title },
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkError,
                )
            }
            if (expanded) {
                Text(
                    text = recipe.ingredients.joinToString("\n") { "- $it" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkInk,
                )
                recipe.steps.forEachIndexed { index, step ->
                    Text(text = "${index + 1}. $step", style = MaterialTheme.typography.bodyMedium, color = ChalkInk)
                }
            }
            ChalkChipButton(
                text = if (expanded) "Hide details" else "Show details",
                onClick = { expanded = !expanded },
                large = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (item.added) {
                Text(
                    text = "Added to your cookbook.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
            } else {
                PrimaryButton(text = "Add to cookbook", onClick = onAdd, modifier = Modifier.fillMaxWidth())
                ChalkChipButton(text = "Skip", onClick = onSkip, large = true, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
