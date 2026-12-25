package org.greensidegaming.chalkboard.ui.home

import androidx.compose.ui.platform.LocalContext
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.LaunchFlags
import org.greensidegaming.chalkboard.ui.components.pickDinnerTime
import org.greensidegaming.chalkboard.ui.components.formatDinnerTime
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.border
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import org.greensidegaming.chalkboard.ui.components.ChalkCloseButton
import androidx.compose.foundation.Image
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import org.greensidegaming.chalkboard.R
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import org.greensidegaming.chalkboard.ui.components.ChalkTopBar
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleMid
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import java.time.LocalTime
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleDeep
import org.greensidegaming.chalkboard.ui.theme.Appearance

private data class Alert(val title: String, val subtitle: String)

@Composable
fun HomeScreen(
    onLogout: () -> Unit,
    onOpenChalky: () -> Unit,
    onOpenRandomizer: () -> Unit,
    onOpenSettings: () -> Unit,
    onViewRecipe: (String) -> Unit,
    onScanReceipt: () -> Unit,
    onAddDoc: () -> Unit,
    onAddTask: () -> Unit,
    onPlanMeal: () -> Unit,
    onAddEvent: () -> Unit,
    onOpenMealMode: () -> Unit,
    isKid: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val askChalky by (LocalContext.current.applicationContext as ChalkboardApp)
        .settingsPrefs.askChalky.collectAsState(initial = true)
    // Kids only have tasks and the calendar; receipts, docs, meals and Chalky are adult features.
    val quickActions = if (isKid) {
        listOf(
            QuickAction("Add task", Icons.Outlined.Checklist, onAddTask),
            QuickAction("Add event", Icons.Outlined.CalendarMonth, onAddEvent),
        )
    } else {
        listOfNotNull(
            QuickAction("Scan receipt", Icons.Outlined.PhotoCamera, onScanReceipt).takeIf { LaunchFlags.RECEIPT_SCAN },
            QuickAction("Add doc", Icons.Outlined.Description, onAddDoc),
            QuickAction("Add task", Icons.Outlined.Checklist, onAddTask),
            QuickAction("Plan meal", Icons.Outlined.Restaurant, onPlanMeal),
            QuickAction("Add event", Icons.Outlined.CalendarMonth, onAddEvent),
            QuickAction("Ask Chalky", Icons.Outlined.SmartToy, onOpenChalky).takeIf { askChalky },
        )
    }
    val viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
    val tonight by viewModel.tonight.collectAsState()
    val dinnerTime by viewModel.dinnerTime.collectAsState()
    val reminders by viewModel.reminders.collectAsState()
    var remindersExpanded by remember { mutableStateOf(false) }
    val cookingNow by (LocalContext.current.applicationContext as ChalkboardApp).mealStore.dishes.collectAsState()
    val name by viewModel.greetingName.collectAsState()
    val greeting = remember(name) { greetingFor(LocalTime.now().hour, name) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ChalkTopBar(
            title = "$greeting ${timeOfDayIcon(LocalTime.now().hour)}",
            onOpenChalky = onOpenChalky,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
        )
        if (cookingNow.isNotEmpty() && !isKid) {
            org.greensidegaming.chalkboard.ui.components.ChalkChipButton(
                text = "Back to cooking (${cookingNow.size})",
                onClick = onOpenMealMode,
                modifier = Modifier.fillMaxWidth(),
                selected = true,
            )
        }
        Text(
            text = "Ready to tackle the day together.",
            style = MaterialTheme.typography.bodyMedium,
            color = ChalkPurpleText,
        )

        if (!isKid) {
            DinnerSpinnerCard(onClick = onOpenRandomizer)

            TonightCard(dinner = tonight, dinnerTime = dinnerTime, onDinnerTime = viewModel::setDinnerTime, onViewRecipe = { id -> onViewRecipe(id) }, onSwap = onOpenRandomizer)
        }

        SectionLabel("KEEP AN EYE ON")
        if (reminders.isEmpty()) {
            AlertRow(Alert("All caught up", "No low-stock items or pending requests"))
        } else {
            val shown = if (remindersExpanded) reminders else reminders.take(3)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shown.forEach { reminder ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AlertRow(Alert(reminder.text, ""), modifier = Modifier.weight(1f))
                        ChalkChipButton(text = "Clear", onClick = { viewModel.clearReminders(listOf(reminder)) }, compact = true)
                    }
                }
            }
            ChalkChipButton(
                text = "Clear all reminders",
                onClick = { viewModel.clearReminders(reminders) },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            if (reminders.size > 3) {
                ChalkChipButton(
                    text = if (remindersExpanded) "Show less" else "Show ${reminders.size - 3} more",
                    onClick = { remindersExpanded = !remindersExpanded },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }

        SectionLabel("QUICK ACTIONS")
        QuickActionGrid(actions = quickActions)
    }
}

@Composable
private fun TonightCard(dinner: TonightDinner?, dinnerTime: Int, onDinnerTime: (Int) -> Unit, onViewRecipe: (String) -> Unit, onSwap: () -> Unit, modifier: Modifier = Modifier) {
    val title = dinner?.title ?: "Nothing picked yet"
    val recipeId = dinner?.takeUnless { it.custom }?.recipeId
    val subtitle = if (dinner?.custom == true) {
        "From your meal plan"
    } else if (dinner != null) {
        val allergenNote = if (dinner.allergens.isEmpty()) "allergen-free"
        else "contains ${dinner.allergens.joinToString(", ")}"
        "${dinner.matchPercent}% pantry match - ${dinner.minutes} min - $allergenNote"
    } else {
        "Spin for a recipe, or pin one in the Cookbook"
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(ChalkPurpleMid, ChalkPurpleDeep)))
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .heightIn(min = MinTapTarget)
                    .clickable(onClickLabel = "Change dinner time") {
                        pickDinnerTime(context, dinnerTime, onDinnerTime)
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = "TONIGHT - ${formatDinnerTime(context, dinnerTime)} DINNER (CHANGE)",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.9f),
            )
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (dinner?.custom != true) {
                    PillButton(
                        text = if (recipeId != null) "View recipe" else "Pick a dinner",
                        filled = true,
                        onClick = { if (recipeId != null) onViewRecipe(recipeId) else onSwap() },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (dinner != null) {
                    PillButton(
                        text = "Swap",
                        filled = false,
                        onClick = onSwap,
                    )
                }
            }
        }
    }
}

@Composable
private fun PillButton(
    text: String,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    val base = modifier
        .heightIn(min = MinTapTarget)
        .clip(shape)
        .clickable(onClick = onClick)
    val box = if (filled) base.background(Color.White) else base.border(1.5.dp, Color.White, shape).background(Color.White.copy(alpha = 0.16f))
    Box(
        modifier = box.padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (filled) ChalkPurpleDeep else Color.White,
        )
    }
}

@Composable
private fun DinnerSpinnerCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(ChalkPurpleMid, ChalkPurpleDeep)))
            .clickable(onClick = onClick)
            .heightIn(min = MinTapTarget)
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                tint = ChalkPurpleDeep,
                modifier = Modifier.size(32.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "WHAT'S FOR DINNER",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                color = Color.White.copy(alpha = 0.85f),
            )
            Text(
                text = "Spin for tonight",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
            )
            Text(
                text = "Tap or shake to pick a recipe at random",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.9f),
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp,
        ),
        color = ChalkInk,
    )
}

@Composable
private fun AlertRow(alert: Alert, modifier: Modifier = Modifier) {
    // Follows the text size setting so the row grows with its text.
    val scale = LocalDensity.current.fontScale
    val badge = 42.dp * scale
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 66.dp * scale)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(badge)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ChalkPurpleWash),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.NotificationsNone, contentDescription = null, tint = ChalkPurple, modifier = Modifier.size(24.dp * scale))
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = alert.title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp),
                    color = ChalkInk,
                    textAlign = TextAlign.Center,
                )
                if (alert.subtitle.isNotEmpty()) {
                    Text(
                        text = alert.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkPurpleText,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            // Same width as the bell, so the text sits in the true centre.
            Text(text = ">", color = ChalkPurple, fontSize = 21.sp, textAlign = TextAlign.Center, modifier = Modifier.width(badge))
        }
    }
}

@Composable
private fun QuickActionGrid(
    actions: List<QuickAction>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        actions.chunked(3).forEach { rowActions ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowActions.forEach { a ->
                    QuickActionButton(a.label, a.icon, a.onClick, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private class QuickAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .heightIn(min = 74.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(ChalkPurpleWash, if (Appearance.dark) ChalkPurpleWash else org.greensidegaming.chalkboard.ui.theme.tint(0xFFC4AEDB))))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, contentDescription = null, tint = ChalkPurple, modifier = Modifier.size(26.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = ChalkPurpleText,
            textAlign = TextAlign.Center,
        )
    }
}

// Average sunrise is about 6:00 and sunset about 18:00 worldwide. Day runs from sunrise to two
// hours before sunset, dusk is two hours either side of sunset, night is the rest.
fun timeOfDayIcon(hour: Int): String = when (hour) {
    in 6..15 -> "\u2600\uFE0F" // sun
    in 16..19 -> "\u2600\uFE0F\uD83C\uDF19" // sun and moon together
    else -> "\uD83C\uDF19" // moon
}

fun greetingFor(hour: Int, name: String): String = when (hour) {
    in 0..11 -> "Good morning, $name"
    in 12..16 -> "Good afternoon, $name"
    else -> "Good evening, $name"
}
