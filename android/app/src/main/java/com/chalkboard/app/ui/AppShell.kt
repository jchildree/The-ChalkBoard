package com.chalkboard.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.chalkboard.app.data.cookbook.RecipeEntity
import com.chalkboard.app.ui.cookbook.CookModeSheet
import com.chalkboard.app.ui.cookbook.effectiveSteps
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chalkboard.app.ui.calendar.CalendarScreen
import com.chalkboard.app.ui.chalky.ChalkyScreen
import com.chalkboard.app.ui.cookbook.CookbookScreen
import com.chalkboard.app.ui.cookbook.CookbookViewModel
import com.chalkboard.app.ui.cookbook.ImportRecipeScreen
import com.chalkboard.app.ui.cookbook.RecipeDetail
import com.chalkboard.app.ui.health.HealthScreen
import com.chalkboard.app.ui.home.HomeScreen
import com.chalkboard.app.ui.inbox.InboxScreen
import com.chalkboard.app.ui.projects.ProjectsScreen
import com.chalkboard.app.ui.randomizer.RandomizerScreen
import com.chalkboard.app.ui.settings.SettingsScreen
import com.chalkboard.app.ui.shopping.ShoppingScreen
import com.chalkboard.app.ui.theme.NavLabelStyle

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Filled.Home),
    INBOX("inbox", "Family", Icons.Filled.Email),
    COOKBOOK("cookbook", "Cookbook", Icons.Filled.Menu),
    CALENDAR("calendar", "Calendar", Icons.Filled.DateRange),
    HEALTH("health", "Health", Icons.Filled.Favorite),
}

@Composable
fun AppShell(onLogout: () -> Unit) {
    val navController = rememberNavController()

    fun selectTab(route: String) {
        val currentRoute = navController.currentBackStackEntry?.destination?.route
        if (currentRoute == route) {
            navController.navigate(route) {
                popUpTo(route) { inclusive = false }
                launchSingleTop = true
            }
            return
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val chalkyNav = { navController.navigate("chalky") }
    val settingsNav = { navController.navigate("settings") }

    Scaffold(
        bottomBar = {
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.hierarchy
            NavigationBar {
                Tab.entries.forEach { tab ->
                    val selected = currentRoute?.any { it.route == tab.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = { selectTab(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, style = NavLabelStyle) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Tab.HOME.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Tab.HOME.route) {
                HomeScreen(
                    onLogout = onLogout,
                    onOpenChalky = chalkyNav,
                    onOpenRandomizer = { navController.navigate("randomizer") },
                    onOpenSettings = settingsNav,
                    onViewRecipe = { id -> navController.navigate("view-recipe/$id") },
                    onScanReceipt = { selectTab(Tab.INBOX.route) },
                    onAddDoc = { selectTab(Tab.INBOX.route) },
                    onAddTask = { selectTab(Tab.CALENDAR.route) },
                    onPlanMeal = { selectTab(Tab.CALENDAR.route) },
                    onAddEvent = { selectTab(Tab.CALENDAR.route) },
                )
            }
            composable("settings") {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
            composable("projects") {
                ProjectsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenChalky = chalkyNav,
                    onOpenSettings = settingsNav,
                    onLogout = onLogout,
                )
            }
            composable("randomizer") {
                RandomizerScreen(
                    onBack = { navController.popBackStack() },
                    onOpenChalky = chalkyNav,
                    onOpenSettings = settingsNav,
                    onLogout = onLogout,
                )
            }
            composable("chalky") {
                ChalkyScreen(onBack = { navController.popBackStack() })
            }
            composable("shopping") {
                ShoppingScreen(
                    onBack = { navController.popBackStack() },
                    onOpenChalky = chalkyNav,
                    onOpenSettings = settingsNav,
                    onLogout = onLogout,
                )
            }
            composable(Tab.INBOX.route) {
                InboxScreen(
                    onOpenProjects = { navController.navigate("projects") },
                    onOpenChalky = chalkyNav,
                    onOpenSettings = settingsNav,
                    onLogout = onLogout,
                )
            }
            composable(Tab.COOKBOOK.route) {
                CookbookScreen(
                    onNavigateImport = { navController.navigate("import-recipe") },
                    onNavigateShopping = { navController.navigate("shopping") },
                    onOpenChalky = chalkyNav,
                    onOpenSettings = settingsNav,
                    onLogout = onLogout,
                )
            }
            composable("import-recipe") {
                val cookbookViewModel: CookbookViewModel = viewModel(factory = CookbookViewModel.Factory)
                ImportRecipeScreen(
                    onBack = { navController.popBackStack() },
                    onReady = { imported ->
                        cookbookViewModel.setPendingImport(imported)
                        navController.navigate(Tab.COOKBOOK.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onViewExisting = { navController.popBackStack() },
                    onOpenChalky = chalkyNav,
                    onOpenSettings = settingsNav,
                    onLogout = onLogout,
                )
            }
            composable(Tab.CALENDAR.route) {
                CalendarScreen(
                    onOpenChalky = chalkyNav,
                    onOpenSettings = settingsNav,
                    onLogout = onLogout,
                )
            }
            composable(Tab.HEALTH.route) {
                HealthScreen(
                    onOpenChalky = chalkyNav,
                    onOpenSettings = settingsNav,
                    onLogout = onLogout,
                )
            }
            composable("view-recipe/{recipeId}") { backStackEntry ->
                val recipeId = backStackEntry.arguments?.getString("recipeId") ?: return@composable
                val cookbookViewModel: CookbookViewModel = viewModel(factory = CookbookViewModel.Factory)
                val state by cookbookViewModel.uiState.collectAsState()
                val row = state.rows.firstOrNull { it.recipe.id == recipeId }
                var cooking by remember { mutableStateOf(false) }
                var cookStep by remember { mutableStateOf(0) }

                if (row == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    return@composable
                }

                if (cooking) {
                    val steps = effectiveSteps(row.recipe)
                    CookModeSheet(
                        recipe = row.recipe,
                        steps = steps,
                        stepIndex = cookStep,
                        onNext = { if (cookStep >= steps.lastIndex) cooking = false else cookStep++ },
                        onPrev = { if (cookStep > 0) cookStep-- },
                        onDone = { cooking = false },
                        onOpenChalky = chalkyNav,
                        onOpenSettings = settingsNav,
                        onLogout = onLogout,
                    )
                    return@composable
                }

                RecipeDetail(
                    row = row,
                    pinned = state.pinnedId == recipeId,
                    onTogglePin = { cookbookViewModel.togglePin(recipeId) },
                    onEdit = {
                        navController.navigate(Tab.COOKBOOK.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onDelete = { cookbookViewModel.deleteRecipe(recipeId); navController.popBackStack() },
                    onStartCooking = { cooking = true },
                    onBack = { navController.popBackStack() },
                    onOpenChalky = chalkyNav,
                    onOpenSettings = settingsNav,
                    onLogout = onLogout,
                )
            }
        }
    }
}
