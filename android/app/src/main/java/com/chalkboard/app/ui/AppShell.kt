package com.chalkboard.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chalkboard.app.ui.calendar.CalendarScreen
import com.chalkboard.app.ui.mealplan.MealPlanScreen
import com.chalkboard.app.ui.chalky.ChalkyScreen
import com.chalkboard.app.ui.cookbook.CookbookScreen
import com.chalkboard.app.ui.cookbook.CookbookViewModel
import com.chalkboard.app.ui.cookbook.ImportRecipeScreen
import com.chalkboard.app.ui.health.HealthScreen
import com.chalkboard.app.ui.home.HomeScreen
import com.chalkboard.app.ui.inbox.InboxScreen
import com.chalkboard.app.ui.projects.ProjectsScreen
import com.chalkboard.app.ui.randomizer.RandomizerScreen
import com.chalkboard.app.ui.settings.SettingsScreen
import com.chalkboard.app.ui.shopping.ShoppingScreen
import com.chalkboard.app.ui.theme.ChalkPurple
import com.chalkboard.app.ui.theme.MinTapTarget
import com.chalkboard.app.ui.theme.NavLabelStyle

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Filled.Home),
    INBOX("inbox", "Inbox", Icons.Filled.Email),
    COOKBOOK("cookbook", "Cookbook", Icons.Filled.Menu),
    CALENDAR("calendar", "Calendar", Icons.Filled.DateRange),
    HEALTH("health", "Health", Icons.Filled.Favorite),
    MEAL_PLAN("meal-plan", "Meal Plan", Icons.Filled.DateRange),
}

@Composable
fun AppShell(onLogout: () -> Unit) {
    val navController = rememberNavController()

    fun selectTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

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
                    onOpenProjects = { navController.navigate("projects") },
                    onOpenChalky = { navController.navigate("chalky") },
                    onOpenRandomizer = { navController.navigate("randomizer") },
                    onOpenSettings = { navController.navigate("settings") },
                    onScanReceipt = { selectTab(Tab.INBOX.route) },
                    onAddDoc = { selectTab(Tab.INBOX.route) },
                    onAddTask = { selectTab(Tab.CALENDAR.route) },
                    onPlanMeal = { navController.navigate("randomizer") },
                    onAddEvent = { selectTab(Tab.CALENDAR.route) },
                )
            }
            composable("settings") {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
            composable("projects") {
                ProjectsScreen(onBack = { navController.popBackStack() })
            }
            composable("randomizer") {
                RandomizerScreen(onBack = { navController.popBackStack() })
            }
            composable("chalky") {
                ChalkyScreen(onBack = { navController.popBackStack() })
            }
            composable("shopping") {
                ShoppingScreen(onBack = { navController.popBackStack() })
            }
            composable(Tab.INBOX.route) { InboxScreen() }
            composable(Tab.COOKBOOK.route) {
                val cookbookViewModel: CookbookViewModel = viewModel(factory = CookbookViewModel.Factory)
                Column(modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = "Shopping list >",
                        style = MaterialTheme.typography.labelLarge,
                        color = ChalkPurple,
                        modifier = Modifier
                            .heightIn(min = MinTapTarget)
                            .clickable { navController.navigate("shopping") }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                    )
                    CookbookScreen(
                        onNavigateImport = { navController.navigate("import-recipe") },
                        modifier = Modifier.weight(1f),
                    )
                }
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
                )
            }
            composable(Tab.CALENDAR.route) { CalendarScreen() }
            composable(Tab.HEALTH.route) { HealthScreen() }
            composable(Tab.MEAL_PLAN.route) { MealPlanScreen() }
        }
    }
}
