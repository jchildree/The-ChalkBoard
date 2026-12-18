package org.greensidegaming.chalkboard.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.greensidegaming.chalkboard.R
import org.greensidegaming.chalkboard.ui.components.PrimaryButton
import org.greensidegaming.chalkboard.ui.components.SecondaryButton
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkMetalBrush
import org.greensidegaming.chalkboard.ui.theme.ChalkOnMetal
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText

/** Which part of the drawn phone gets the highlight ring on a card. */
enum class TourFocus { NONE, BAR, FAMILY, COOKBOOK, HOME, CALENDAR, HEALTH, TOP_BAR }

data class TourCard(val title: String, val bullets: List<String>, val focus: TourFocus)

/** One card per tab, plus a welcome, the bar as a whole, and the top bar. Same for every role. */
internal val tourCards = listOf(
    TourCard(
        "Welcome to The Chalkboard",
        listOf("A quick look at where everything lives.", "Swipe, or tap Next. You can skip at any time."),
        TourFocus.NONE,
    ),
    TourCard(
        "The bottom bar",
        listOf(
            "Five tabs: Family, Cookbook, Home, Calendar, Health.",
            "Tap the tab you are on to jump back to its top.",
            "More holds Lists, Pantry, Documents and Settings.",
            "Kids see Home, Calendar and Health.",
        ),
        TourFocus.BAR,
    ),
    TourCard(
        "Home",
        listOf("Tonight's dinner, with Swap and View recipe.", "Quick actions to add things fast.", "Keep an eye on: low stock and waiting requests."),
        TourFocus.HOME,
    ),
    TourCard(
        "Family",
        listOf("Kids ask for things. Adults approve.", "Scan a receipt to restock the pantry.", "Ask Chalky from here."),
        TourFocus.FAMILY,
    ),
    TourCard(
        "Cookbook",
        listOf("Recipes, plus import from a web link.", "Cook mode steps you through with timers.", "The shopping list skips what you already have."),
        TourFocus.COOKBOOK,
    ),
    TourCard(
        "Calendar",
        listOf("Events, with clashes sorted for you.", "Tasks and reminders.", "Meal Plan: pick dinners for the week."),
        TourFocus.CALENDAR,
    ),
    TourCard(
        "Health",
        listOf("Log weight and workouts.", "Record a walk with GPS.", "Stats show steps from Health Connect."),
        TourFocus.HEALTH,
    ),
    TourCard(
        "The top bar",
        listOf(
            "C opens Chalky, the family assistant (Plus).",
            "The gear opens Settings: the how-to guide, and this tour again.",
            "Log out is here too.",
        ),
        TourFocus.TOP_BAR,
    ),
)

private val Ring = Color(0xFFFFC857)

/** First-run walkthrough shown once after setup. [onDone] runs on Skip and on the last card. */
@Composable
fun TourScreen(onDone: () -> Unit) {
    val pager = rememberPagerState { tourCards.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == tourCards.lastIndex

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text("${pager.currentPage + 1} of ${tourCards.size}", style = MaterialTheme.typography.labelLarge, color = ChalkPurpleText)
            Spacer(Modifier.height(12.dp))
            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
                val card = tourCards[page]
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(card.title, style = MaterialTheme.typography.headlineMedium, color = ChalkInk)
                    MiniPhone(card.focus)
                    card.bullets.forEach { Text("- $it", style = MaterialTheme.typography.bodyLarge, color = ChalkInk) }
                }
            }
            PrimaryButton(
                text = if (last) "Start using The Chalkboard" else "Next",
                onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                modifier = Modifier.fillMaxWidth(),
            )
            if (!last) {
                Spacer(Modifier.height(8.dp))
                SecondaryButton(text = "Skip", onClick = onDone, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

private fun Modifier.ring(on: Boolean, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(10.dp)) =
    if (on) border(BorderStroke(3.dp, Ring), shape) else this

private fun areasFor(focus: TourFocus): List<String> = when (focus) {
    TourFocus.HOME -> listOf("Tonight's dinner", "Quick actions", "Keep an eye on")
    TourFocus.FAMILY -> listOf("Ask for something", "Scan a receipt", "Ask Chalky")
    TourFocus.COOKBOOK -> listOf("Recipes", "Import", "Cook mode", "Shopping list")
    TourFocus.CALENDAR -> listOf("Events", "Tasks", "Meal Plan")
    TourFocus.HEALTH -> listOf("Weight", "Walks", "Workouts", "Stats")
    else -> emptyList()
}

private val bar = listOf(
    TourFocus.FAMILY to Pair("Family", R.drawable.nav_inbox),
    TourFocus.COOKBOOK to Pair("Cookbook", R.drawable.nav_cookbook),
    TourFocus.HOME to Pair("Home", R.drawable.nav_home),
    TourFocus.CALENDAR to Pair("Calendar", R.drawable.nav_calendar),
    TourFocus.HEALTH to Pair("Health", R.drawable.nav_health),
)

/** A small drawn phone: top bar, a few areas of the focused tab, and the bottom bar. */
@Composable
private fun MiniPhone(focus: TourFocus) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, ChalkBorder, RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Today", style = MaterialTheme.typography.titleMedium, color = ChalkInk, modifier = Modifier.weight(1f))
            Row(
                modifier = Modifier.ring(focus == TourFocus.TOP_BAR).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(ChalkPurple), contentAlignment = Alignment.Center) {
                    Text("C", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
                Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = ChalkInk, modifier = Modifier.size(26.dp))
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = "Log out", tint = ChalkInk, modifier = Modifier.size(26.dp))
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth().height(116.dp).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            areasFor(focus).forEach { area ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ChalkBorder.copy(alpha = 0.35f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) { Text(area, style = MaterialTheme.typography.bodyMedium, color = ChalkInk) }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ChalkMetalBrush)
                .ring(focus == TourFocus.BAR, RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            bar.forEach { (tab, item) ->
                Column(
                    modifier = Modifier.ring(focus == tab).padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(painterResource(item.second), contentDescription = item.first, modifier = Modifier.size(34.dp))
                    Text(item.first, style = MaterialTheme.typography.labelSmall, color = ChalkOnMetal)
                }
            }
        }
    }
}
