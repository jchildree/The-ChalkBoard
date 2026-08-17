package com.chalkboard.app.ui.home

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
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chalkboard.app.ui.theme.ChalkBorder
import com.chalkboard.app.ui.theme.ChalkInk
import com.chalkboard.app.ui.theme.ChalkPurple
import com.chalkboard.app.ui.theme.ChalkPurpleMid
import com.chalkboard.app.ui.theme.ChalkPurpleText
import com.chalkboard.app.ui.theme.ChalkPurpleWash
import com.chalkboard.app.ui.theme.MinTapTarget
import java.time.LocalTime

private data class Alert(val title: String, val subtitle: String)

@Composable
fun HomeScreen(
    onLogout: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenChalky: () -> Unit,
    onOpenRandomizer: () -> Unit,
    onOpenSettings: () -> Unit,
    onScanReceipt: () -> Unit,
    onAddDoc: () -> Unit,
    onAddTask: () -> Unit,
    onPlanMeal: () -> Unit,
    onAddEvent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val quickActions = listOf(
        "Scan receipt" to onScanReceipt,
        "Add doc" to onAddDoc,
        "Add task" to onAddTask,
        "Plan meal" to onPlanMeal,
        "Add event" to onAddEvent,
        "Ask Chalky" to onOpenChalky,
    )
    val viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
    val tonight by viewModel.tonight.collectAsState()
    val reminders by viewModel.reminders.collectAsState()
    val tipsEnabled by viewModel.tipsEnabled.collectAsState()
    var remindersExpanded by remember { mutableStateOf(false) }
    var tipDismissed by remember { mutableStateOf(false) }
    val greeting = remember { greetingFor(LocalTime.now().hour) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineMedium,
                    color = ChalkInk,
                )
                Text(
                    text = "Ready to tackle the day together.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkPurpleText,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(MinTapTarget)
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenChalky)
                        .background(ChalkPurple)
                        .semantics { contentDescription = "Ask Chalky" },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = "C", color = Color.White, fontWeight = FontWeight.ExtraBold)
                }
                Box(
                    modifier = Modifier
                        .size(MinTapTarget)
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenSettings)
                        .background(ChalkPurple)
                        .semantics { contentDescription = "Settings" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        tint = Color.White,
                    )
                }
                Text(
                    text = "Log out",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurple,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onLogout)
                        .heightIn(min = MinTapTarget)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                )
            }
        }

        DinnerSpinnerCard(onClick = onOpenRandomizer)

        TonightCard(dinner = tonight)

        ProjectCard(onClick = onOpenProjects)

        ChalkyCard(onClick = onOpenChalky)

        SectionLabel("KEEP AN EYE ON")
        if (reminders.isEmpty()) {
            AlertRow(Alert("All caught up", "No low-stock items or pending requests"))
        } else {
            val shown = if (remindersExpanded) reminders else reminders.take(3)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shown.forEach { AlertRow(Alert(it.text, "")) }
            }
            if (reminders.size > 3) {
                Text(
                    text = if (remindersExpanded) "Show less" else "Show ${reminders.size - 3} more",
                    style = MaterialTheme.typography.labelMedium,
                    color = ChalkPurple,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { remindersExpanded = !remindersExpanded }
                        .heightIn(min = MinTapTarget)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                )
            }
        }

        SectionLabel("QUICK ACTIONS")
        QuickActionGrid(actions = quickActions)

        if (tipsEnabled && !tipDismissed) {
            ChalkyTip(onDismiss = { tipDismissed = true })
        }
    }
}

@Composable
private fun TonightCard(dinner: TonightDinner?, modifier: Modifier = Modifier) {
    val title = dinner?.title ?: "One-Pan Lemon Chicken"
    val subtitle = if (dinner != null) {
        val allergenNote = if (dinner.allergens.isEmpty()) "allergen-free"
        else "contains ${dinner.allergens.joinToString(", ")}"
        "${dinner.matchPercent}% pantry match - ${dinner.minutes} min - $allergenNote"
    } else {
        "92% pantry match - 30 min - peanut-safe for Noah"
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(ChalkPurpleMid, ChalkPurple)))
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "TONIGHT - 7:15 DINNER",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                color = Color.White.copy(alpha = 0.85f),
            )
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
                PillButton(
                    text = "View recipe",
                    filled = true,
                    onClick = {},
                    modifier = Modifier.weight(1f),
                )
                PillButton(
                    text = "Swap",
                    filled = false,
                    onClick = {},
                )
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
    val box = if (filled) base.background(Color.White) else base
    Box(
        modifier = box.padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (filled) ChalkPurpleText else Color.White,
        )
    }
}

@Composable
private fun ProjectCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ChalkPurpleWash,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "FAMILY PROJECT",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                color = ChalkPurpleText,
            )
            Text(
                text = "Backyard remodel",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
            )
            Text(
                text = "Tap to open steps, supplies, and budget",
                style = MaterialTheme.typography.labelSmall,
                color = ChalkPurpleText,
            )
        }
    }
}

@Composable
private fun DinnerSpinnerCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(ChalkPurpleMid, ChalkPurple)))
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
                tint = ChalkPurple,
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
private fun ChalkyCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ChalkPurpleWash,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clickable(onClick = onClick)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ChalkPurple),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "C", color = Color.White, fontWeight = FontWeight.ExtraBold)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ASK CHALKY",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                    color = ChalkPurpleText,
                )
                Text(
                    text = "Chat with your family assistant",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                Text(
                    text = "Tap to ask about meals, tasks, and the calendar",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
            }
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
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ChalkPurple),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = alert.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                Text(
                    text = alert.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
            }
            Text(text = ">", color = ChalkPurple, fontSize = 18.sp)
        }
    }
}

@Composable
private fun QuickActionGrid(
    actions: List<Pair<String, () -> Unit>>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        actions.chunked(3).forEach { rowActions ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowActions.forEach { (label, onClick) ->
                    QuickActionButton(label, onClick, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 74.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(ChalkPurpleWash, Color(0xFFC4AEDB))))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = ChalkPurpleText,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ChalkyTip(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ChalkPurpleWash,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ChalkPurple),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "C", color = Color.White, fontWeight = FontWeight.ExtraBold)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "A tip from Chalky",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = ChalkPurpleText,
                )
                Text(
                    text = "3 warranties expire in the next 30 days: dishwasher, weed trimmer, and the tablet for Noah.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkInk,
                )
            }
            Text(
                text = "x",
                color = ChalkPurpleText,
                fontSize = 16.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onDismiss)
                    .size(MinTapTarget)
                    .padding(12.dp),
            )
        }
    }
}

fun greetingFor(hour: Int): String = when (hour) {
    in 0..11 -> "Good morning, mama"
    in 12..16 -> "Good afternoon, mama"
    else -> "Good evening, mama"
}
