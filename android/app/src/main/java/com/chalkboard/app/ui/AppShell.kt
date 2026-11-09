package com.chalkboard.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.chalkboard.app.ui.components.ChalkBrandBar
import com.chalkboard.app.ui.more.MoreScreen
import com.chalkboard.app.ui.theme.ChalkBackdropBrush
import com.chalkboard.app.ui.theme.ChalkMetalBrush
import com.chalkboard.app.ui.theme.ChalkMetalIndicator
import com.chalkboard.app.ui.theme.ChalkOnMetal
import com.chalkboard.app.ui.theme.ChalkOnMetalMuted
import com.chalkboard.app.ui.theme.NavLabelStyle

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Outlined.Home),
    INBOX("inbox", "Family", Icons.Outlined.Email),
    COOKBOOK("cookbook", "Cookbook", Icons.Outlined.MenuBook),
    CALENDAR("calendar", "Calendar", Icons.Outlined.CalendarMonth),
    HEALTH("health", "Health", Icons.Outlined.Favorite),
    MORE("more", "More", Icons.Outlined.MoreHoriz),
}

private val barTabs = Tab.entries.toList()

// Kids get home, calendar, health and more; the server enforces the same limits.
private val kidTabs = setOf(Tab.HOME, Tab.CALENDAR, Tab.HEALTH, Tab.MORE)

// Screens reached from the More tab keep More highlighted.
private val moreRoutes = setOf("more", "shopping", "projects", "settings", "family")

// Screens reached from the Cookbook tab keep Cookbook highlighted.
private val cookbookRoutes = setOf("pantry")

@Composable
fun AppShell(onLogout: () -> Unit) {
    val navController = rememberNavController()
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as com.chalkboard.app.ChalkboardApp
    val role by app.authRepository.role.collectAsState(initial = null)
    androidx.compose.runtime.LaunchedEffect(Unit) { app.authRepository.refreshRole() }
    val isKid = role == "kid"
    val isAdmin = role == "admin"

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

    var resetTick by remember { mutableIntStateOf(0) }
    val haptics = LocalHapticFeedback.current

    // Long press or double tap: land on the tab's main menu, not where it was left.
    fun resetTab(route: String) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = false }
            launchSingleTop = true
            restoreState = false
        }
        resetTick++
    }

    val chalkyNav = { navController.navigate("chalky") }
    val settingsNav = { navController.navigate("settings") }

    Box(modifier = Modifier.fillMaxSize().background(ChalkBackdropBrush)) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = { ChalkBrandBar(onOpenChalky = chalkyNav, onOpenSettings = settingsNav) },
        bottomBar = {
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.hierarchy
            NavigationBar(
                containerColor = Color.Transparent,
                modifier = Modifier.background(ChalkMetalBrush),
            ) {
                barTabs.filter { !isKid || it in kidTabs }.forEach { tab ->
                    val selected = currentRoute?.any {
                        it.route == tab.route || (tab == Tab.MORE && it.route in moreRoutes) ||
                            (tab == Tab.COOKBOOK && it.route in cookbookRoutes)
                    } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = { selectTab(tab.route) },
                        modifier = Modifier.resetGestures { resetTab(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, style = NavLabelStyle.copy(fontSize = 11.sp), maxLines = 1, softWrap = false) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ChalkOnMetal,
                            selectedTextColor = ChalkOnMetal,
                            unselectedIconColor = ChalkOnMetalMuted,
                            unselectedTextColor = ChalkOnMetalMuted,
                            indicatorColor = ChalkMetalIndicator,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        key(resetTick) {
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
                    isKid = isKid,
                )
            }
            composable(Tab.MORE.route) {
                MoreScreen(
                    onOpenLists = { navController.navigate("shopping") },
                    onOpenPantry = { navController.navigate("pantry") { launchSingleTop = true } },
                    onOpenProjects = { navController.navigate("projects") },
                    onOpenSettings = settingsNav,
                    onOpenFamily = { navController.navigate("family") },
                    onLogout = onLogout,
                    isKid = isKid,
                )
            }
            composable("family") {
                com.chalkboard.app.ui.family.FamilyScreen(isAdmin = isAdmin, onBack = { navController.popBackStack() })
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
                    onOpenShopping = { navController.navigate("shopping") },
                    onOpenChalky = chalkyNav,
                    onOpenSettings = settingsNav,
                    onLogout = onLogout,
                )
            }
            composable(Tab.COOKBOOK.route) {
                CookbookScreen(
                    onNavigateImport = { navController.navigate("import-recipe") },
                    onShowPantry = { navController.navigate("pantry") { launchSingleTop = true } },
                    onOpenRandomizer = { navController.navigate("randomizer") },
                    onOpenChalky = chalkyNav,
                    onOpenSettings = settingsNav,
                    onLogout = onLogout,
                )
            }
            composable("pantry") {
                com.chalkboard.app.ui.pantry.PantryScreen(
                    onShowRecipes = {
                        if (!navController.popBackStack(Tab.COOKBOOK.route, false)) {
                            navController.navigate(Tab.COOKBOOK.route) {
                                popUpTo("pantry") { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    },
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
                    onAdded = {
                        cookbookViewModel.refresh()
                        navController.popBackStack()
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
    }
}

// Runs in the Initial pass so it sees presses before the nav item does, and
// consumes the gesture it handles so the item does not also treat it as a tap.
private fun Modifier.resetGestures(onReset: () -> Unit): Modifier = pointerInput(Unit) {
    var lastTapUp = 0L
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var released = false
        val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            waitForUpOrCancellation(PointerEventPass.Initial).also { released = true }
        }
        if (!released) {
            onReset()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        } else if (up != null) {
            if (up.uptimeMillis - lastTapUp <= viewConfiguration.doubleTapTimeoutMillis) {
                up.consume()
                lastTapUp = 0L
                onReset()
            } else {
                lastTapUp = up.uptimeMillis
            }
        }
    }
}
