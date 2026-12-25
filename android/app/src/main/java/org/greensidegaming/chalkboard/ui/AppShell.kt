package org.greensidegaming.chalkboard.ui

import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.NavigationBarDefaults
import org.greensidegaming.chalkboard.ui.theme.Appearance
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.mutableStateMapOf
import org.greensidegaming.chalkboard.ui.onboarding.TourFocus
import org.greensidegaming.chalkboard.ui.onboarding.TourOverlay
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.res.painterResource
import org.greensidegaming.chalkboard.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.greensidegaming.chalkboard.data.cookbook.RecipeEntity
import org.greensidegaming.chalkboard.ui.cookbook.CookModeSheet
import org.greensidegaming.chalkboard.ui.cookbook.effectiveSteps
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.ui.calendar.CalendarScreen
import org.greensidegaming.chalkboard.ui.chalky.ChalkyScreen
import org.greensidegaming.chalkboard.ui.cookbook.CookbookScreen
import org.greensidegaming.chalkboard.ui.cookbook.CookbookViewModel
import org.greensidegaming.chalkboard.ui.cookbook.ImportRecipeScreen
import org.greensidegaming.chalkboard.ui.cookbook.RecipeDetail
import org.greensidegaming.chalkboard.ui.health.HealthScreen
import org.greensidegaming.chalkboard.ui.home.HomeScreen
import org.greensidegaming.chalkboard.ui.inbox.InboxScreen
import org.greensidegaming.chalkboard.ui.projects.ProjectsScreen
import org.greensidegaming.chalkboard.ui.randomizer.RandomizerScreen
import org.greensidegaming.chalkboard.ui.settings.SettingsScreen
import org.greensidegaming.chalkboard.ui.shopping.ShoppingScreen
import org.greensidegaming.chalkboard.ui.components.ChalkBrandBar
import org.greensidegaming.chalkboard.ui.more.MoreScreen
import org.greensidegaming.chalkboard.ui.theme.ChalkBackdrop
import org.greensidegaming.chalkboard.ui.theme.ChalkMetalBrush
import org.greensidegaming.chalkboard.ui.theme.ChalkMetalIndicator
import org.greensidegaming.chalkboard.ui.theme.ChalkOnMetal
import org.greensidegaming.chalkboard.ui.theme.ChalkOnMetalMuted
import org.greensidegaming.chalkboard.ui.theme.NavLabelStyle
import org.greensidegaming.chalkboard.widget.DEST_SHOPPING
import org.greensidegaming.chalkboard.widget.DEST_TASKS
import org.greensidegaming.chalkboard.widget.WIDGET_DEST

private enum class Tab(val route: String, val label: String, @DrawableRes val icon: Int, val tour: TourFocus) {
    INBOX("inbox", "Family", R.drawable.nav_inbox, TourFocus.FAMILY),
    COOKBOOK("cookbook", "Cookbook", R.drawable.nav_cookbook, TourFocus.COOKBOOK),
    HOME("home", "Home", R.drawable.nav_home, TourFocus.HOME),
    CALENDAR("calendar", "Calendar", R.drawable.nav_calendar, TourFocus.CALENDAR),
    HEALTH("health", "Health", R.drawable.nav_health, TourFocus.HEALTH),
    MORE("more", "More", R.drawable.nav_more, TourFocus.MORE),
}

// Unselected icons: desaturate and lift to light silver with dark outlines so they read against the purple bar.
private val UnselectedNavFilter = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(0.277f,0.929f,0.094f,0f,15f, 0.277f,0.929f,0.094f,0f,15f, 0.277f,0.929f,0.094f,0f,15f, 0f,0f,0f,1f,0f)))

// Rotates the purple artwork to the chosen main color; null keeps the original pixels.
private fun hueFilter(degrees: Float): ColorFilter? {
    if (degrees == 0f) return null
    val r = Math.toRadians(degrees.toDouble())
    val c = Math.cos(r).toFloat()
    val s = Math.sin(r).toFloat()
    return ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
        0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f, 0f, 0f,
        0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f, 0f, 0f,
        0.213f - c * 0.213f - s * 0.787f, 0.715f - c * 0.715f + s * 0.715f, 0.072f + c * 0.928f + s * 0.072f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )))
}

// More sits in the top bar; the rest share the bottom bar.
private val barTabs = Tab.entries - Tab.MORE

// Kids get home, calendar, health and more; the server enforces the same limits.
private val kidTabs = setOf(Tab.HOME, Tab.CALENDAR, Tab.HEALTH, Tab.MORE)

// Screens reached from the More tab keep More highlighted.
private val moreRoutes = setOf("more", "shopping", "projects", "settings", "family", "documents", "document/{id}")

// Screens reached from the Cookbook tab keep Cookbook highlighted.
private val overlayRoutes = setOf("settings", "chalky")

private val cookbookRoutes = setOf("pantry", "meal-mode")

@Composable
fun AppShell(onLogout: () -> Unit, showTour: Boolean = false, onTourDone: () -> Unit = {}) {
    val navController = rememberNavController()
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as org.greensidegaming.chalkboard.ChalkboardApp
    val role by app.authRepository.role.collectAsState(initial = null)
    androidx.compose.runtime.LaunchedEffect(Unit) { app.authRepository.refreshRole() }
    val isKid = role == "kid"
    val isAdmin = role == "admin"

    fun selectTab(route: String) {
        // Settings and Chalky open over the current tab; leave them rather than saving them into that tab's state.
        if (navController.currentBackStackEntry?.destination?.route in overlayRoutes) navController.popBackStack()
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
            // More always opens on its menu; restoring would reopen e.g. Pantry and trap the user there.
            restoreState = route != Tab.MORE.route
        }
    }

    var calendarStartTab by remember { mutableIntStateOf(0) }
    var resetTick by remember { mutableIntStateOf(0) }
    val haptics = LocalHapticFeedback.current

    // Long press or double tap: land on the tab's main menu, not where it was left.
    fun resetTab(route: String) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        calendarStartTab = 0
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = false }
            launchSingleTop = true
            restoreState = false
        }
        resetTick++
    }

    // A home screen widget button names a screen; open it once.
    val activity = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    var widgetHandled by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val dest = activity?.intent?.getStringExtra(WIDGET_DEST)
        activity?.intent?.removeExtra(WIDGET_DEST)
        if (widgetHandled) return@LaunchedEffect
        widgetHandled = true
        when (dest) {
            DEST_TASKS -> {
                calendarStartTab = 1
                selectTab(Tab.CALENDAR.route)
            }
            DEST_SHOPPING -> navController.navigate("shopping")
        }
    }

    // Where each button sits, so the tour can circle the real one.
    val tourAnchors = remember { mutableStateMapOf<TourFocus, Rect>() }
    fun Modifier.tourAnchor(focus: TourFocus) = onGloballyPositioned { tourAnchors[focus] = it.boundsInRoot() }

    val chalkyNav = { navController.navigate("chalky") }
    val settingsNav = { navController.navigate("settings") }

    ChalkBackdrop(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        // A screen reader stays on the tour note instead of wandering the screen behind it.
        modifier = if (showTour) Modifier.clearAndSetSemantics {} else Modifier,
        containerColor = Color.Transparent,
        topBar = {
            val entry by navController.currentBackStackEntryAsState()
            val onMore = entry?.destination?.hierarchy?.any { it.route == Tab.MORE.route || it.route in moreRoutes } == true
            androidx.compose.foundation.layout.Column {
            ChalkBrandBar(
                onOpenChalky = chalkyNav,
                chalkyModifier = Modifier.tourAnchor(TourFocus.CHALKY),
                moreButton = {
                    Box(
                        modifier = Modifier
                            .tourAnchor(TourFocus.MORE)
                            .size(MinTapTarget)
                            .clip(CircleShape)
                            .background(if (onMore) ChalkMetalIndicator else Color.Transparent)
                            .clickable { if (onMore) resetTab(Tab.MORE.route) else selectTab(Tab.MORE.route) },
                        contentAlignment = androidx.compose.ui.Alignment.Center,
                    ) {
                        Image(
                            painterResource(Tab.MORE.icon),
                            contentDescription = Tab.MORE.label,
                            modifier = Modifier.requiredSize(48.dp),
                            colorFilter = if (onMore) hueFilter(Appearance.hueShift) else UnselectedNavFilter,
                        )
                    }
                },
            )
            org.greensidegaming.chalkboard.ui.components.SyncBanner()
            }
        },
        bottomBar = {
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.hierarchy
            Row(
                modifier = Modifier
                    .background(ChalkMetalBrush)
                    .fillMaxWidth()
                    .windowInsetsPadding(NavigationBarDefaults.windowInsets)
                    .height(96.dp)
                    .padding(horizontal = 6.dp)
                    .selectableGroup(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                barTabs.filter { !isKid || it in kidTabs }.forEach { tab ->
                    val selected = currentRoute?.any {
                        it.route == tab.route ||
                            (tab == Tab.COOKBOOK && it.route in cookbookRoutes)
                    } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = { selectTab(tab.route) },
                        modifier = Modifier.tourAnchor(tab.tour).resetGestures { resetTab(tab.route) },
                        icon = { Box(Modifier.size(40.dp), contentAlignment = androidx.compose.ui.Alignment.Center) { Image(painterResource(tab.icon), contentDescription = tab.label, modifier = Modifier.requiredSize(50.dp), colorFilter = if (selected) hueFilter(Appearance.hueShift) else UnselectedNavFilter) } },
                        label = {
                            val d = LocalDensity.current
                            CompositionLocalProvider(LocalDensity provides Density(d.density, 1f)) {
                                // Long labels borrow the spare width beside short ones instead of clipping.
                                val size = if (LocalConfiguration.current.screenWidthDp >= 400) 15.sp else 14.sp
                                Text(tab.label, style = NavLabelStyle.copy(fontSize = size), maxLines = 1, softWrap = false, modifier = Modifier.wrapContentWidth(unbounded = true))
                            }
                        },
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
                    onAddDoc = { navController.navigate("document/new") },
                    onAddTask = { selectTab(Tab.CALENDAR.route) },
                    onPlanMeal = { selectTab(Tab.CALENDAR.route) },
                    onAddEvent = { selectTab(Tab.CALENDAR.route) },
                    onOpenMealMode = { navController.navigate("meal-mode") { launchSingleTop = true } },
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
                    onOpenDocuments = { navController.navigate("documents") },
                    onLogout = onLogout,
                    isKid = isKid,
                )
            }
            composable("chores") {
                org.greensidegaming.chalkboard.ui.chores.ChoresScreen(onBack = { navController.popBackStack() })
            }
            composable("documents") {
                org.greensidegaming.chalkboard.ui.documents.DocumentsScreen(
                    onBack = { navController.popBackStack() },
                    onOpen = { id -> navController.navigate("document/$id") },
                    onNew = { navController.navigate("document/new") },
                )
            }
            composable("document/{id}") { entry ->
                org.greensidegaming.chalkboard.ui.documents.DocumentDetailScreen(
                    id = entry.arguments?.getString("id")?.takeUnless { it == "new" },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("family") {
                org.greensidegaming.chalkboard.ui.family.FamilyScreen(isAdmin = isAdmin, onBack = { navController.popBackStack() })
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
                    onViewRecipe = { id -> navController.navigate("view-recipe/$id") },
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
                    onOpenChores = { navController.navigate("chores") },
                    onOpenShopping = { navController.navigate("shopping") },
                    onOpenDocuments = { navController.navigate("documents") },
                    onOpenDocument = { id -> navController.navigate("document/$id") },
                    onNewDocument = { navController.navigate("document/new") },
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
                    onOpenMealMode = { navController.navigate("meal-mode") { launchSingleTop = true } },
                    onOpenChalky = chalkyNav,
                    onOpenSettings = settingsNav,
                    onLogout = onLogout,
                )
            }
            composable("meal-mode") {
                org.greensidegaming.chalkboard.ui.cookbook.MealModeScreen(
                    onBack = { navController.popBackStack() },
                    onOpenChalky = chalkyNav,
                    onOpenSettings = settingsNav,
                    onLogout = onLogout,
                )
            }
            composable("pantry") {
                org.greensidegaming.chalkboard.ui.pantry.PantryScreen(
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
                    onAdd = { r ->
                        cookbookViewModel.addRecipe(
                            r.title, r.description, r.minutes, r.cuisine, "",
                            r.ingredients, r.steps, emptyList(), r.cookSource, r.imageUrl,
                        )
                    },
                    onAdded = {
                        cookbookViewModel.refresh()
                        navController.popBackStack()
                    },
                    onOpenChalky = chalkyNav,
                    onOpenSettings = settingsNav,
                    onLogout = onLogout,
                )
            }
            composable(Tab.CALENDAR.route) {
                CalendarScreen(
                    initialTab = calendarStartTab,
                    onViewRecipe = { id -> navController.navigate("view-recipe/$id") },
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
                // allRows: a recipe hidden by the allergen filter must still open.
                val row = state.allRows.firstOrNull { it.recipe.id == recipeId }
                var cooking by remember { mutableStateOf(false) }
                var cookStep by remember { mutableStateOf(0) }
                var cookFactor by remember { mutableStateOf(1.0) }

                if (row == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    return@composable
                }

                if (cooking) {
                    val steps = effectiveSteps(row.recipe, cookFactor)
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
                    favorite = recipeId in state.favoriteIds,
                    onToggleFavorite = { cookbookViewModel.toggleFavorite(recipeId) },
                    onTogglePin = { cookbookViewModel.togglePin(recipeId) },
                    onEdit = {
                        navController.navigate(Tab.COOKBOOK.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onDelete = { cookbookViewModel.deleteRecipe(recipeId); navController.popBackStack() },
                    onStartCooking = { factor -> cookFactor = factor; cooking = true },
                    onCookToo = { factor ->
                        app.mealStore.add(recipeId, factor)
                        navController.navigate("meal-mode") { launchSingleTop = true }
                    },
                    onAddMissing = cookbookViewModel::addToShoppingList,
                    onBack = { navController.popBackStack() },
                    onOpenChalky = chalkyNav,
                    onOpenSettings = settingsNav,
                    onLogout = onLogout,
                )
            }
        }
        }
    }
    if (showTour) {
        TourOverlay(
            isKid = isKid,
            anchors = tourAnchors,
            onVisit = { focus ->
                val tab = Tab.entries.firstOrNull { it.tour == focus && it != Tab.MORE }
                selectTab(tab?.route ?: if (focus == TourFocus.MORE) Tab.MORE.route else Tab.HOME.route)
            },
            onDone = {
                selectTab(Tab.HOME.route)
                onTourDone()
            },
        )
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
