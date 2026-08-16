package com.chalkboard.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.chalkboard.app.ui.calendar.CalendarScreen
import com.chalkboard.app.ui.chalky.ChalkyScreen
import com.chalkboard.app.ui.cookbook.CookbookScreen
import com.chalkboard.app.ui.health.HealthScreen
import com.chalkboard.app.ui.home.HomeScreen
import com.chalkboard.app.ui.inbox.InboxScreen
import com.chalkboard.app.ui.projects.ProjectsScreen
import com.chalkboard.app.ui.randomizer.RandomizerScreen
import com.chalkboard.app.ui.settings.SettingsScreen
import com.chalkboard.app.ui.theme.NavLabelStyle

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Filled.Home),
    INBOX("inbox", "Inbox", Icons.Filled.Email),
    COOKBOOK("cookbook", "Cookbook", Icons.Filled.Menu),
    CALENDAR("calendar", "Calendar", Icons.Filled.DateRange),
    HEALTH("health", "Health", Icons.Filled.Favorite),
}

@Composable
fun AppShell(onLogout: () -> Unit) {
    val navController = rememberNavController()

    Scaffold(
        bottomBar = {
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.hierarchy
            NavigationBar {
                Tab.entries.forEach { tab ->
                    val selected = currentRoute?.any { it.route == tab.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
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
                    onScanReceipt = { navController.navigate(Tab.INBOX.route) },
                    onAddDoc = { navController.navigate(Tab.INBOX.route) },
                    onAddTask = { navController.navigate(Tab.CALENDAR.route) },
                    onPlanMeal = { navController.navigate("randomizer") },
                    onAddEvent = { navController.navigate(Tab.CALENDAR.route) },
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
            composable(Tab.INBOX.route) { InboxScreen() }
            composable(Tab.COOKBOOK.route) { CookbookScreen() }
            composable(Tab.CALENDAR.route) { CalendarScreen() }
            composable(Tab.HEALTH.route) { HealthScreen() }
        }
    }
}
