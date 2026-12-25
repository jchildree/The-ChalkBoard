package org.greensidegaming.chalkboard.ui.cookbook

import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.DisposableEffect
import org.greensidegaming.chalkboard.LaunchFlags
import org.greensidegaming.chalkboard.data.cookbook.formatAmount
import org.greensidegaming.chalkboard.data.cookbook.rangeChoices
import org.greensidegaming.chalkboard.data.cookbook.extractTimers
import org.greensidegaming.chalkboard.data.cookbook.durationText
import org.greensidegaming.chalkboard.data.cookbook.StepTimer
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import org.greensidegaming.chalkboard.ChalkboardApp
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.FileDownload
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import org.greensidegaming.chalkboard.ui.components.ChalkTextButton
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import org.greensidegaming.chalkboard.R
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.data.cookbook.hasEnough
import org.greensidegaming.chalkboard.data.cookbook.stockChecks
import org.greensidegaming.chalkboard.data.cookbook.totalMinutes
import org.greensidegaming.chalkboard.data.cookbook.ParsedCookwareDto
import org.greensidegaming.chalkboard.data.cookbook.ParsedIngredientDto
import org.greensidegaming.chalkboard.data.cookbook.RecipeEntity
import org.greensidegaming.chalkboard.data.cookbook.Altitude
import org.greensidegaming.chalkboard.data.cookbook.scaleLine
import org.greensidegaming.chalkboard.data.cookbook.renderStep
import org.greensidegaming.chalkboard.data.cookbook.scaleParsed
import org.greensidegaming.chalkboard.data.shopping.LineItemDto
import org.greensidegaming.chalkboard.ui.components.ChalkTopBar
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkError
import org.greensidegaming.chalkboard.ui.theme.ChalkErrorWash
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import org.greensidegaming.chalkboard.ui.theme.ChalkOnPurple

@Composable
fun CookbookScreen(
    onNavigateImport: () -> Unit = {},
    onShowPantry: () -> Unit = {},
    onOpenRandomizer: () -> Unit = {},
    onOpenMealMode: () -> Unit = {},
    onOpenChalky: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: CookbookViewModel = viewModel(factory = CookbookViewModel.Factory)
    val state by viewModel.uiState.collectAsState()
    var selectedId by remember { mutableStateOf<String?>(null) }
    // Held here so it outlives the list while a recipe is open.
    val listState = rememberLazyListState()
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    val mealStore = (LocalContext.current.applicationContext as ChalkboardApp).mealStore
    val cookingNow by mealStore.dishes.collectAsState()
    var editing by remember { mutableStateOf(false) }
    var editingNew by remember { mutableStateOf(false) }
    var cooking by remember { mutableStateOf<RecipeEntity?>(null) }
    var stepIndex by remember { mutableStateOf(0) }
    var cookFactor by remember { mutableStateOf(1.0) }
    var pendingDelete by remember { mutableStateOf<RecipeEntity?>(null) }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.exportEvents.collect { event ->
            when (event) {
                is ExportEvent.Saved -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "Cookbook saved to Downloads",
                        actionLabel = "Open",
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(event.uri, "application/pdf")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(intent)
                    }
                }
                ExportEvent.Error -> {
                    snackbarHostState.showSnackbar("Export failed")
                }
            }
        }
    }

    val selected = state.rows.firstOrNull { it.recipe.id == selectedId }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete recipe?") },
            text = { Text("\"${target.title}\" will be removed from your cookbook.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteRecipe(target.id)
                    if (selectedId == target.id) selectedId = null
                    pendingDelete = null
                }) { Text("Delete", color = ChalkError) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }

    val cookingRecipe = cooking
    if (cookingRecipe != null) {
        val cookSteps = effectiveSteps(cookingRecipe, cookFactor)
        BackHandler { cooking = null }
        CookModeSheet(
            recipe = cookingRecipe,
            steps = cookSteps,
            stepIndex = stepIndex,
            onNext = {
                if (stepIndex >= cookSteps.lastIndex) {
                    cooking = null
                } else {
                    stepIndex += 1
                }
            },
            onPrev = { if (stepIndex > 0) stepIndex -= 1 },
            onDone = { cooking = null },
            onOpenChalky = onOpenChalky,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
            modifier = modifier,
        )
        return
    }

    if (editing) {
        val editTarget = if (editingNew) null else selected?.recipe
        BackHandler { editing = false }
        RecipeEditor(
            existing = editTarget,
            onSave = { title, description, minutes, cuisine, protein, ingredients, steps, allergens, cookSource, imageUrl ->
                if (editTarget == null) {
                    viewModel.addRecipe(title, description, minutes, cuisine, protein, ingredients, steps, allergens, cookSource, imageUrl)
                } else {
                    viewModel.editRecipe(
                        editTarget.copy(
                            title = title,
                            description = description,
                            minutes = minutes,
                            cuisine = cuisine,
                            protein = protein,
                            ingredients = ingredients,
                            steps = steps,
                            allergens = allergens,
                            cookSource = cookSource,
                            imageUrl = imageUrl,
                        ),
                    )
                }
                editing = false
            },
            onCancel = { editing = false },
            onOpenChalky = onOpenChalky,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
            modifier = modifier,
        )
        return
    }

    if (selected != null) {
        BackHandler { selectedId = null }
        val isPlusActive by viewModel.isPlusActive.collectAsState()
        val altitudeFeet by viewModel.altitudeFeet.collectAsState()
        val altitudeAsked by viewModel.altitudeAsked.collectAsState()
        RecipeDetail(
            row = selected,
            altitudeFeet = altitudeFeet,
            altitudeAsked = altitudeAsked,
            onAltitude = viewModel::setAltitude,
            onSkipAltitude = viewModel::skipAltitudePrompt,
            pinned = state.pinnedId == selected.recipe.id,
            favorite = selected.recipe.id in state.favoriteIds,
            onToggleFavorite = { viewModel.toggleFavorite(selected.recipe.id) },
            isPlusActive = isPlusActive,
            onTogglePin = { viewModel.togglePin(selected.recipe.id) },
            onEdit = {
                editingNew = false
                editing = true
            },
            onDelete = { pendingDelete = selected.recipe },
            onStartCooking = { factor ->
                cookFactor = factor
                cooking = selected.recipe
                stepIndex = 0
            },
            onShareToCommunity = { viewModel.publishToCommunity(selected.recipe.id) },
            onCookToo = { factor -> mealStore.add(selected.recipe.id, factor); onOpenMealMode() },
            onAddMissing = viewModel::addToShoppingList,
            onBack = { selectedId = null },
            onOpenChalky = onOpenChalky,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
            modifier = modifier,
        )
        return
    }

    val allergens = state.allAllergens
    val visible = if (favoritesOnly) state.rows.filter { it.recipe.id in state.favoriteIds } else state.rows
    var showMenu by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column(
                    modifier = Modifier.padding(bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ChalkTopBar(
                        title = "Cookbook",
                        onOpenChalky = onOpenChalky,
                        onOpenSettings = onOpenSettings,
                        onLogout = onLogout,
                    )
                    Text(
                        text = "What's for dinner?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkPurpleText,
                    )
                    org.greensidegaming.chalkboard.ui.pantry.CookbookTabs(pantrySelected = false, onRecipes = {}, onPantry = onShowPantry)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ChalkChipButton(text = "Import", onClick = onNavigateImport, modifier = Modifier.weight(1f), large = true, compact = true)
                        ChalkChipButton(text = "Dinner spinner", onClick = onOpenRandomizer, modifier = Modifier.weight(1.6f), large = true, compact = true)
                        ChalkChipButton(text = "Favorites", onClick = { favoritesOnly = !favoritesOnly }, modifier = Modifier.weight(1.2f), large = true, compact = true, selected = favoritesOnly)
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "More options",
                                    tint = ChalkInk,
                                )
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Export Cookbook") },
                                    onClick = {
                                        showMenu = false
                                        viewModel.exportCookbook()
                                    },
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = MinTapTarget)
                            .clip(RoundedCornerShape(22.dp))
                            .background(ChalkPurple)
                            .clickable {
                                editingNew = true
                                editing = true
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Add recipe",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = ChalkOnPurple,
                        )
                    }

                    ChalkChipButton(
                        text = if (cookingNow.isEmpty()) "Meal Mode: cook several" else "Back to cooking (${cookingNow.size})",
                        onClick = onOpenMealMode,
                        modifier = Modifier.fillMaxWidth(),
                        selected = cookingNow.isNotEmpty(),
                    )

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
                                    avoided = allergen in state.avoided,
                                    onClick = { viewModel.toggleAvoid(allergen) },
                                )
                            }
                        }
                    }

                    if (state.avoided.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MinTapTarget)
                                .clickable { viewModel.setHideFlagged(!state.hideFlagged) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Hide recipes with avoided allergens",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ChalkInk,
                            )
                            Text(
                                text = if (state.hideFlagged) "ON" else "OFF",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (state.hideFlagged) ChalkPurple else ChalkPurpleText,
                            )
                        }
                    }
                }
            }
            if (visible.isEmpty() && state.loaded) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ChalkBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = when {
                                state.hideFlagged && state.avoided.isNotEmpty() -> "No recipes match your filters."
                                favoritesOnly -> "No favorites yet. Tap the heart on a recipe."
                                else -> "No recipes yet."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChalkPurpleText,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
            items(visible, key = { it.recipe.id }) { row ->
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = {
                        if (it == SwipeToDismissBoxValue.EndToStart) pendingDelete = row.recipe
                        false
                    },
                )
                SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = false,
                    backgroundContent = {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ChalkErrorWash)
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            Text("Delete", color = ChalkError, fontWeight = FontWeight.Bold)
                        }
                    },
                ) {
                    RecipeCard(
                        row = row,
                        onClick = { selectedId = row.recipe.id },
                        favorite = row.recipe.id in state.favoriteIds,
                        onToggleFavorite = { viewModel.toggleFavorite(row.recipe.id) },
                    )
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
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
            color = if (avoided) ChalkOnPurple else ChalkPurpleText,
        )
    }
}

@Composable
private fun RecipeCard(row: RecipeRow, onClick: () -> Unit, favorite: Boolean, onToggleFavorite: () -> Unit) {
    val recipe = row.recipe
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RecipeTile(id = recipe.id, title = recipe.title, size = 64.dp, imageUrl = recipe.imageUrl)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                val servings = recipeServings(recipe)
                Text(
                    text = if (servings > 0) "${recipe.totalMinutes()} min - $servings servings" else "${recipe.totalMinutes()} min",
                    style = MaterialTheme.typography.labelMedium,
                    color = ChalkPurple,
                )
                Text(
                    text = recipe.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkPurpleText,
                )
                val checks = row.checks
                val have = checks.count { it }
                val pct = if (checks.isEmpty()) 0 else have * 100 / checks.size
                Text(
                    text = "$pct% in pantry ($have/${checks.size})",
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
                if (row.warnings.isNotEmpty()) {
                    Surface(shape = RoundedCornerShape(8.dp), color = ChalkErrorWash) {
                        Text(
                            text = "Allergy warning: ${row.warnings.joinToString(", ")}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = ChalkError,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            FavoriteHeart(favorite, onToggleFavorite)
        }
    }
}

@Composable
private fun FavoriteHeart(favorite: Boolean, onToggle: () -> Unit) {
    IconButton(onClick = onToggle) {
        Icon(
            imageVector = if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            contentDescription = if (favorite) "Remove from favorites" else "Add to favorites",
            tint = ChalkPurple,
        )
    }
}

@Composable
internal fun RecipeDetail(
    row: RecipeRow,
    pinned: Boolean,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
    isPlusActive: Boolean = false,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onStartCooking: (Double) -> Unit,
    onShareToCommunity: () -> Unit = {},
    onCookToo: (Double) -> Unit,
    altitudeFeet: Int? = null,
    altitudeAsked: Boolean = true,
    onAltitude: (Int) -> Unit = {},
    onSkipAltitude: () -> Unit = {},
    onAddMissing: (List<LineItemDto>) -> Unit,
    onBack: () -> Unit,
    onOpenChalky: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val recipe = row.recipe
    // Servings is what people think in; the amounts are scaled by servings / what the recipe makes.
    val baseServings = recipeServings(recipe)
    var servings by remember(recipe.id, baseServings) { mutableStateOf(baseServings) }
    var looseFactor by remember(recipe.id) { mutableStateOf(1.0) }
    val servingsFactor = if (baseServings > 0) servings.coerceAtLeast(1).toDouble() / baseServings else looseFactor
    var altitudeApplied by remember(recipe.id) { mutableStateOf(false) }
    val ingredientNames = recipe.parsed?.ingredients?.map { it.name } ?: recipe.ingredients
    val baking = remember(recipe.id, ingredientNames) { Altitude.isBaking(ingredientNames) }
    val high = Altitude.isHigh(altitudeFeet)
    val applyAltitude = altitudeApplied && high && baking
    if (baking && altitudeFeet == null && !altitudeAsked) {
        AltitudeDialog(onPick = onAltitude, onSkip = onSkipAltitude)
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ChalkTopBar(
            title = "Recipe",
            onBack = onBack,
            onOpenChalky = onOpenChalky,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            RecipeTile(id = recipe.id, title = recipe.title, size = 72.dp, imageUrl = recipe.imageUrl)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = ChalkInk,
                )
                // Counts the same ingredients the check marks below are drawn from.
                val checks = recipe.stockChecks(row.stock, servingsFactor)
                Text(
                    text = "${recipe.totalMinutes()} min - ${checks.count { it }}/${checks.size} in pantry",
                    style = MaterialTheme.typography.labelMedium,
                    color = ChalkPurple,
                )
            }
            FavoriteHeart(favorite, onToggleFavorite)
        }
        recipeSourceUrl(recipe.cookSource)?.let { src ->
            val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
            Text(
                text = "Source: " + src.substringAfter("://").substringBefore("/"),
                style = MaterialTheme.typography.labelMedium,
                color = ChalkPurple,
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clickable { uriHandler.openUri(src) },
            )
        }
        if (row.warnings.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ChalkErrorWash,
                border = BorderStroke(1.dp, ChalkError),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Allergy warning: contains ${row.warnings.joinToString(", ")}. Consider a safe swap.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkError,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
        Text(
            text = recipe.description,
            style = MaterialTheme.typography.bodyMedium,
            color = ChalkPurpleText,
        )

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
                color = if (pinned) ChalkPurpleText else ChalkOnPurple,
            )
        }

        ChalkChipButton(text = "Cook this too", onClick = { onCookToo(servingsFactor) }, modifier = Modifier.fillMaxWidth())

        val parsed = recipe.parsed
        val detailSteps = effectiveSteps(recipe, servingsFactor)
        // Parsed with no ingredients (a recipe saved as plain text) scales from the text lines instead.
        if (parsed != null && (parsed.ingredients.isNotEmpty() || recipe.ingredients.isEmpty())) {
            val scaled = scaleParsed(parsed, servingsFactor)
            val shown = if (applyAltitude) {
                scaled.ingredients.map { it.copy(quantity = Altitude.adjustAmount(it.name, it.quantity, altitudeFeet!!)) }
            } else {
                scaled.ingredients
            }
            ServingsStepper(
                baseServings = baseServings,
                servings = servings,
                factor = servingsFactor,
                onServings = { servings = it },
                onFactor = { looseFactor = it },
            )
            if (high && (baking || Altitude.boils(detailSteps))) {
                AltitudeCard(altitudeFeet!!, baking, Altitude.boils(detailSteps), altitudeApplied) { altitudeApplied = !altitudeApplied }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Ingredients",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                shown.forEach { ingredient ->
                    val have = hasEnough(ingredient.name, ingredient.quantity, ingredient.unit, row.stock)
                    Text(
                        text = "${checkBox(have)} ${formatIngredient(ingredient)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (have) ChalkInk else ChalkPurpleText,
                    )
                }
                AddMissingButton(
                    missing = shown
                        .filterNot { hasEnough(it.name, it.quantity, it.unit, row.stock) }
                        .map { LineItemDto(it.name, it.quantity, it.unit) },
                    onAdd = onAddMissing,
                )
            }
            if (scaled.cookware.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Cookware",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ChalkInk,
                    )
                    scaled.cookware.forEach { cookware ->
                        Text(
                            text = formatCookware(cookware),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChalkPurpleText,
                        )
                    }
                }
            }
            val timers = detailSteps.flatMap { extractTimers(it) }
            if (timers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Timers",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ChalkInk,
                    )
                    timers.forEach { timer ->
                        Text(
                            text = if (timer.isRange) {
                                "${durationText(timer.minSeconds)} to ${durationText(timer.maxSeconds)}"
                            } else {
                                durationText(timer.seconds)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChalkPurpleText,
                        )
                    }
                }
            }
        } else {
            val lines = recipe.ingredients.map { raw ->
                val scaledLine = scaleLine(raw, servingsFactor)
                if (applyAltitude) Altitude.adjustLine(scaledLine, altitudeFeet!!) else scaledLine
            }
            if (recipe.ingredients.isNotEmpty()) {
                ServingsStepper(
                    baseServings = baseServings,
                    servings = servings,
                    factor = servingsFactor,
                    onServings = { servings = it },
                    onFactor = { looseFactor = it },
                )
            }
            if (high && (baking || Altitude.boils(detailSteps))) {
                AltitudeCard(altitudeFeet!!, baking, Altitude.boils(detailSteps), altitudeApplied) { altitudeApplied = !altitudeApplied }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Ingredients",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                recipe.ingredients.forEachIndexed { i, ingredient ->
                    val have = hasEnough(ingredient, 0.0, "", row.stock)
                    Text(
                        text = "${checkBox(have)} ${lines[i]}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (have) ChalkInk else ChalkPurpleText,
                    )
                }
                AddMissingButton(
                    missing = recipe.ingredients.withIndex()
                        .filterNot { (_, it) -> hasEnough(it, 0.0, "", row.stock) }
                        .map { (i, _) -> LineItemDto(lines[i], 0.0) },
                    onAdd = onAddMissing,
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

        if (detailSteps.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Steps",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ChalkInk,
                    )
                    ChalkChipButton(text = "Start cooking", onClick = { onStartCooking(servingsFactor) }, compact = true)
                }
                detailSteps.forEachIndexed { index, step ->
                    Text(
                        text = "${index + 1}. $step",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkPurpleText,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTapTarget)
                .clip(RoundedCornerShape(22.dp))
                .background(if (detailSteps.isEmpty()) ChalkPurpleWash else ChalkPurple)
                .clickable(enabled = detailSteps.isNotEmpty(), onClick = { onStartCooking(servingsFactor) })
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (detailSteps.isEmpty()) "No steps yet" else "Start cooking",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (detailSteps.isEmpty()) ChalkPurpleText else ChalkOnPurple,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = MinTapTarget)
                    .clip(RoundedCornerShape(22.dp))
                    .background(ChalkPurpleWash)
                    .clickable(onClick = onEdit)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Edit",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = ChalkPurpleText,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = MinTapTarget)
                    .clip(RoundedCornerShape(22.dp))
                    .background(ChalkPurpleWash)
                    .clickable(onClick = onDelete)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Delete",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = ChalkPurple,
                )
            }
        }

        if (LaunchFlags.PLUS && isPlusActive && !recipe.isCommunity) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTapTarget)
                    .clip(RoundedCornerShape(22.dp))
                    .background(ChalkPurpleWash)
                    .clickable(onClick = onShareToCommunity)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Share with Community",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = ChalkPurpleText,
                )
            }
        }
    }
}

// Adds what the pantry lacks. Disabled after one tap, since adding again would double the amounts.
@Composable
private fun AddMissingButton(missing: List<LineItemDto>, onAdd: (List<LineItemDto>) -> Unit) {
    var added by remember(missing) { mutableStateOf(false) }
    ChalkChipButton(
        text = when {
            added -> "Added to shopping list"
            missing.isEmpty() -> "You have everything"
            else -> "Add ${missing.size} missing to shopping list"
        },
        onClick = {
            added = true
            onAdd(missing)
        },
        enabled = !added && missing.isNotEmpty(),
        modifier = Modifier.fillMaxWidth(),
        large = true,
    )
}

@Composable
private fun RecipeEditor(
    existing: RecipeEntity?,
    onSave: (
        title: String,
        description: String,
        minutes: Int,
        cuisine: String,
        protein: String,
        ingredients: List<String>,
        steps: List<String>,
        allergens: List<String>,
        cookSource: String,
        imageUrl: String,
    ) -> Unit,
    onCancel: () -> Unit,
    onOpenChalky: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var minutes by remember {
        mutableStateOf(existing?.minutes?.toString() ?: "")
    }
    var cuisine by remember { mutableStateOf(existing?.cuisine ?: "") }
    var protein by remember { mutableStateOf(existing?.protein ?: "") }
    var ingredients by remember {
        mutableStateOf(existing?.ingredients?.joinToString("\n") ?: "")
    }
    var steps by remember {
        mutableStateOf(existing?.steps?.joinToString("\n") ?: "")
    }
    var allergens by remember { mutableStateOf(existing?.allergens?.joinToString("\n") ?: "") }
    var cookSource by remember { mutableStateOf(existing?.cookSource ?: "") }
    var imageUrl by remember { mutableStateOf(existing?.imageUrl ?: "") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ChalkTopBar(
            title = if (existing == null) "New recipe" else "Edit recipe",
            onBack = onCancel,
            onOpenChalky = onOpenChalky,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
        )

        PhotoField(
            id = existing?.id ?: "new",
            title = title,
            imageUrl = imageUrl,
            onChange = { imageUrl = it },
            // Only empty fields are filled, so nothing already typed is lost.
            onRecipe = { found ->
                if (title.isBlank()) title = found.title
                if (description.isBlank()) description = found.description
                if (minutes.isBlank() && found.minutes > 0) minutes = found.minutes.toString()
                if (cuisine.isBlank()) cuisine = found.cuisine
                if (ingredients.isBlank()) ingredients = found.ingredients.joinToString("\n")
                if (steps.isBlank()) steps = found.steps.joinToString("\n")
                if (cookSource.isBlank()) cookSource = found.cookSource
                // The link was a page, not a picture: use the page's picture.
                imageUrl = found.imageUrl
            },
        )
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            placeholder = { Text("Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            placeholder = { Text("Description") },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp),
        )
        OutlinedTextField(
            value = minutes,
            onValueChange = { input -> minutes = input.filter { it.isDigit() } },
            placeholder = { Text("Minutes") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = cuisine,
            onValueChange = { cuisine = it },
            placeholder = { Text("Cuisine") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = protein,
            onValueChange = { protein = it },
            placeholder = { Text("Protein") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "Cooklang (optional). You can also paste it into Steps.",
            style = MaterialTheme.typography.labelMedium,
            color = ChalkPurpleText,
        )
        CooklangEditor(
            value = cookSource,
            onValueChange = { cookSource = it },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp),
        )
        OutlinedTextField(
            value = ingredients,
            onValueChange = { ingredients = it },
            placeholder = { Text("Ingredients (one per line)") },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp),
        )
        OutlinedTextField(
            value = steps,
            onValueChange = { steps = it },
            placeholder = { Text("Steps (one per line)") },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp),
        )
        OutlinedTextField(
            value = allergens,
            onValueChange = { allergens = it },
            placeholder = { Text("Allergens (one per line)") },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTapTarget)
                .clip(RoundedCornerShape(22.dp))
                .background(if (title.isBlank()) ChalkPurpleWash else ChalkPurple)
                .clickable(enabled = title.isNotBlank()) {
                    onSave(
                        title.trim(),
                        description.trim(),
                        minutes.toIntOrNull() ?: 0,
                        cuisine.trim(),
                        protein.trim(),
                        splitStepLines(ingredients),
                        splitStepLines(steps),
                        splitLines(allergens),
                        cookSource.trim(),
                        imageUrl,
                    )
                }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Save",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (title.isBlank()) ChalkPurpleText else ChalkOnPurple,
            )
        }
    }
}

@Composable
internal fun CookModeSheet(
    recipe: RecipeEntity,
    steps: List<String>,
    stepIndex: Int,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onDone: () -> Unit,
    onOpenChalky: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: CookbookViewModel = viewModel(factory = CookbookViewModel.Factory)
    val timerState by viewModel.timerState.collectAsState()
    val context = LocalContext.current

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* countdown runs regardless; the alarm rings only when granted */ }

    // The screen stays on while cooking; released on leaving cook mode.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ChalkTopBar(
            title = recipe.title,
            onBack = onDone,
            onOpenChalky = onOpenChalky,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
        )

        if (steps.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ChalkBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "No steps yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkPurpleText,
                    modifier = Modifier.padding(16.dp),
                )
            }
            return@Column
        }

        val safeIndex = stepIndex.coerceIn(0, steps.lastIndex)

        LaunchedEffect(recipe.id, safeIndex) {
            viewModel.loadTimersForStep("${recipe.id}/$safeIndex", steps[safeIndex])
            while (true) {
                delay(500)
                viewModel.refreshTimers()
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Step ${safeIndex + 1} of ${steps.size}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = ChalkPurple,
                modifier = Modifier.weight(1f),
            )
            CookBuddy(finished = timerState.finished)
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ChalkPurpleWash,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = steps[safeIndex],
                style = MaterialTheme.typography.bodyLarge,
                color = ChalkInk,
                modifier = Modifier.padding(18.dp),
            )
        }

        if (timerState.remaining.isNotEmpty() && !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            Text(
                text = "Notifications are off, so the timer alarm cannot ring. Turn them on in phone settings.",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkError,
            )
        }

        StepTimerSection(
            state = timerState,
            onStart = { index ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                viewModel.startTimer(index, recipe.title)
            },
            onReset = viewModel::resetTimer,
            onPick = viewModel::setTimerSeconds,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = MinTapTarget)
                    .clip(RoundedCornerShape(22.dp))
                    .background(ChalkPurpleWash)
                    .clickable(enabled = safeIndex > 0, onClick = onPrev)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Prev",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (safeIndex == 0) ChalkBorder else ChalkPurpleText,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = MinTapTarget)
                    .clip(RoundedCornerShape(22.dp))
                    .background(ChalkPurple)
                    .clickable(onClick = onNext)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (safeIndex >= steps.lastIndex) "Finish" else "Next",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = ChalkOnPurple,
                )
            }
        }

        // Below the step controls, never over a step or a timer.
        org.greensidegaming.chalkboard.ads.NativeAdCard()
    }
}

@Composable
private fun CookBuddy(finished: Boolean) {
    val scale = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(finished) {
        if (finished) {
            scale.animateTo(1.3f, androidx.compose.animation.core.spring(androidx.compose.animation.core.Spring.DampingRatioHighBouncy))
            scale.animateTo(1f)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (finished) {
            Text(
                text = "Timer done!",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = ChalkPurple,
            )
        }
        Image(
            painter = painterResource(R.drawable.chalky_cook),
            contentDescription = if (finished) "Chalky says the timer is done" else "Chalky cooking",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(56.dp)
                .scale(scale.value)
                .clip(CircleShape)
                .border(2.dp, ChalkPurple, CircleShape),
        )
    }
}

@Composable
private fun RangePicker(timer: StepTimer, onPick: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Scroll to choose: ${durationText(timer.minSeconds)} to ${durationText(timer.maxSeconds)}",
            style = MaterialTheme.typography.bodyMedium,
            color = ChalkInk,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(rangeChoices(timer.minSeconds, timer.maxSeconds)) { seconds ->
                val selected = seconds == timer.seconds
                Box(
                    modifier = Modifier
                        .heightIn(min = MinTapTarget)
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (selected) ChalkPurple else ChalkPurpleWash)
                        .selectable(selected = selected, onClick = { onPick(seconds) })
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = durationText(seconds),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (selected) ChalkOnPurple else ChalkPurpleText,
                    )
                }
            }
        }
    }
}

@Composable
private fun StepTimerSection(
    state: CookTimerState,
    onStart: (Int) -> Unit,
    onReset: (Int) -> Unit,
    onPick: (Int, Long) -> Unit,
) {
    if (state.timers.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.timers.forEachIndexed { index, timer ->
            val left = state.remaining[index]
            val isDone = left == 0L
            val isActive = left != null && left > 0

            val chipColor = when {
                isDone -> Color(0xFF4CAF50)
                isActive -> ChalkPurple
                else -> ChalkBorder
            }
            val chipText = when {
                isDone -> "Done"
                left != null -> "Running %02d:%02d".format(left / 60, left % 60)
                else -> "Ready"
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ChalkBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = timer.label,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = ChalkInk,
                        )
                        Text(
                            text = durationText(timer.seconds),
                            style = MaterialTheme.typography.labelSmall,
                            color = ChalkPurpleText,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(chipColor)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = chipText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isDone) Color.White else if (isActive) ChalkOnPurple else ChalkInk,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .heightIn(min = MinTapTarget)
                            .clip(RoundedCornerShape(22.dp))
                            .background(if (left == null) ChalkPurple else ChalkPurpleWash)
                            .clickable { if (left == null) onStart(index) else onReset(index) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (left == null) "Start" else if (isDone) "Stop alarm" else "Reset",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (left == null) ChalkOnPurple else ChalkPurpleText,
                        )
                    }
                }
            }
            if (timer.isRange && left == null) {
                RangePicker(timer = timer, onPick = { onPick(index, it) })
            }
        }
    }
}

private fun splitLines(text: String): List<String> =
    text.split("\n", ",").map { it.trim() }.filter { it.isNotEmpty() }

private fun splitStepLines(text: String): List<String> =
    text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

internal fun effectiveSteps(recipe: RecipeEntity, factor: Double = 1.0): List<String> {
    val parsed = recipe.parsed
    val parsedSteps = parsed?.steps
    if (parsed != null && !parsedSteps.isNullOrEmpty()) {
        // Parts carry the amounts the plain steps leave out; use them only when they line up.
        return if (parsed.stepParts.size == parsedSteps.size) parsed.stepParts.map { renderStep(it, factor) } else parsedSteps
    }
    return recipe.steps
}

internal fun ingredientLines(recipe: RecipeEntity, factor: Double): List<String> {
    val parsed = recipe.parsed
    return if (parsed != null && parsed.ingredients.isNotEmpty()) scaleParsed(parsed, factor).ingredients.map(::formatIngredient) else recipe.ingredients
}

private fun formatQty(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

private fun checkBox(have: Boolean) = if (have) "[\u2713]" else "[ ]"

private fun formatIngredient(ingredient: ParsedIngredientDto): String {
    val qty = if (ingredient.quantity > 0.0) formatAmount(ingredient.quantity) else ""
    val amount = listOf(qty, ingredient.unit).filter { it.isNotBlank() }.joinToString(" ")
    return if (amount.isBlank()) ingredient.name else "${ingredient.name} - $amount"
}

private fun formatCookware(cookware: ParsedCookwareDto): String {
    val qty = if (cookware.quantity > 0.0) formatAmount(cookware.quantity) else ""
    return if (qty.isBlank()) cookware.name else "${cookware.name} - $qty"
}

@Composable
private fun ServingsStepper(
    baseServings: Int,
    servings: Int,
    factor: Double,
    onServings: (Int) -> Unit,
    onFactor: (Double) -> Unit,
) {
    // With a known serving count the buttons move one serving at a time; without one they scale by half steps.
    val byServings = baseServings > 0
    val maxServings = (baseServings * 4).coerceIn(12, 99)
    val canDown = if (byServings) servings > 1 else factor > 0.5
    val canUp = if (byServings) servings < maxServings else factor < 4.0
    val label = when {
        !byServings -> "Servings ${formatQty(factor)}x"
        servings == baseServings -> "Servings: $servings"
        else -> "Servings: $servings (recipe makes $baseServings)"
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clip(RoundedCornerShape(22.dp))
                .background(ChalkPurpleWash)
                .clickable(enabled = canDown) {
                    if (byServings) onServings(servings - 1) else onFactor((factor - 0.5).coerceAtLeast(0.5))
                }
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "-",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (canDown) ChalkPurpleText else ChalkBorder,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = ChalkInk,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clip(RoundedCornerShape(22.dp))
                .background(ChalkPurpleWash)
                .clickable(enabled = canUp) {
                    if (byServings) onServings(servings + 1) else onFactor((factor + 0.5).coerceAtMost(4.0))
                }
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "+",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (canUp) ChalkPurpleText else ChalkBorder,
            )
        }
    }
}

@Composable
private fun AltitudeCard(feet: Int, baking: Boolean, boils: Boolean, applied: Boolean, onToggle: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ChalkPurpleWash,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "At altitude (${"%,d".format(feet)} ft)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
            )
            if (baking) {
                Altitude.changes(feet).forEach {
                    Text(text = "- $it", style = MaterialTheme.typography.bodySmall, color = ChalkPurpleText)
                }
                ChalkChipButton(
                    text = if (applied) "Adjusted - tap to undo" else "Adjust ingredients",
                    onClick = onToggle,
                    selected = applied,
                )
            }
            Altitude.tips(feet, baking, boils).forEach {
                Text(text = it, style = MaterialTheme.typography.bodySmall, color = ChalkPurpleText)
            }
        }
    }
}

@Composable
private fun AltitudeDialog(onPick: (Int) -> Unit, onSkip: () -> Unit) {
    AlertDialog(
        onDismissRequest = onSkip,
        title = { Text("Cooking at altitude?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Above about 3,000 ft, baking needs less baking powder and sugar, more liquid and a hotter oven. " +
                        "Where do you live? You can change this in Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Altitude.CHOICES.forEach { (feet, label) ->
                    ChalkChipButton(text = label, onClick = { onPick(feet) }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {},
        dismissButton = { ChalkTextButton(onClick = onSkip) { Text("Not now") } },
    )
}
