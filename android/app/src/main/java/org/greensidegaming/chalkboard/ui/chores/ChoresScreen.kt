package org.greensidegaming.chalkboard.ui.chores

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.data.tasks.TaskEntity
import org.greensidegaming.chalkboard.data.tasks.choreDoneOn
import org.greensidegaming.chalkboard.data.tasks.choreDueOn
import org.greensidegaming.chalkboard.data.tasks.dayBit
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import org.greensidegaming.chalkboard.ui.components.ChalkTextField
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkError
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private fun shortName(day: DayOfWeek) = day.getDisplayName(TextStyle.SHORT, Locale.getDefault())

private fun daysLabel(days: Int): String =
    if (days == 127) "Every day" else DayOfWeek.entries.filter { days and dayBit(it) != 0 }.joinToString(", ", transform = ::shortName)

@Composable
fun ChoresScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: ChoresViewModel = viewModel(factory = ChoresViewModel.Factory)
    val chores by viewModel.chores.collectAsState()
    val viewer by viewModel.viewer.collectAsState()
    var editing by remember { mutableStateOf<TaskEntity?>(null) }
    var adding by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ChalkChipButton(text = "Back", onClick = onBack, icon = Icons.AutoMirrored.Filled.ArrowBack)
        Text(text = "Chores", style = MaterialTheme.typography.headlineMedium, color = ChalkInk)
        if (viewer.isParent) {
            ChalkChipButton(text = "Add chore", onClick = { adding = true }, icon = Icons.Outlined.Add, modifier = Modifier.fillMaxWidth(), large = true)
        }

        ChoreChecklist(date = LocalDate.now(), viewModel = viewModel)

        SectionTitle("ALL CHORES")
        if (chores.isEmpty()) {
            Text(text = "No chores yet.", style = MaterialTheme.typography.bodyMedium, color = ChalkPurpleText)
        }
        chores.forEach { chore ->
            ChoreCard(modifier = if (viewer.isParent) Modifier.clickable { editing = chore } else Modifier) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(text = chore.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), color = ChalkInk)
                    Text(
                        text = chore.assigneeName + " - " + daysLabel(chore.days),
                        style = MaterialTheme.typography.labelMedium,
                        color = ChalkPurpleText,
                    )
                }
            }
        }
    }

    if (adding || editing != null) {
        ChoreDialog(
            chore = editing,
            viewModel = viewModel,
            onDismiss = {
                adding = false
                editing = null
            },
        )
    }
}

/** The chores due on one day, each with a checkbox. Shows nothing when none are due. */
@Composable
fun ChoreChecklist(date: LocalDate, viewModel: ChoresViewModel) {
    val chores by viewModel.chores.collectAsState()
    val viewer by viewModel.viewer.collectAsState()
    val due = chores.filter { choreDueOn(it, date) }
    if (due.isEmpty()) return
    val today = LocalDate.now()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(
            if (date == today) "CHORES TODAY" else "CHORES " + shortName(date.dayOfWeek).uppercase() + " ${date.monthValue}/${date.dayOfMonth}",
        )
        due.forEach { chore ->
            val done = choreDoneOn(chore, date)
            ChoreCard {
                Row(modifier = Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = done,
                        enabled = viewer.canTick(chore),
                        onCheckedChange = { viewModel.toggle(chore, date) },
                    )
                    Column(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
                        Text(
                            text = chore.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            textDecoration = if (done) TextDecoration.LineThrough else null,
                            color = ChalkInk,
                        )
                        Text(text = chore.assigneeName, style = MaterialTheme.typography.labelSmall, color = ChalkPurpleText)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text = text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = ChalkInk)
}

@Composable
private fun ChoreCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = modifier.fillMaxWidth().heightIn(min = MinTapTarget),
        content = content,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoreDialog(chore: TaskEntity?, viewModel: ChoresViewModel, onDismiss: () -> Unit) {
    val members by viewModel.members.collectAsState()
    val membersError by viewModel.membersError.collectAsState()
    var name by remember { mutableStateOf(chore?.name.orEmpty()) }
    var assigneeId by remember { mutableStateOf(chore?.assigneeId.orEmpty()) }
    var days by remember { mutableStateOf(chore?.days ?: 0) }
    LaunchedEffect(Unit) { viewModel.loadMembers() }
    val assignee = members.firstOrNull { it.id == assigneeId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (chore == null) "New chore" else "Edit chore") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ChalkTextField(value = name, onValueChange = { name = it.take(100) }, label = "Chore")
                SectionTitle("WHO")
                membersError?.let { Text(it, color = ChalkError, style = MaterialTheme.typography.bodyMedium) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    members.forEach { m ->
                        ChalkChipButton(text = m.displayName, selected = m.id == assigneeId, onClick = { assigneeId = m.id })
                    }
                }
                SectionTitle("DAYS (REPEATS WEEKLY)")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        ChalkChipButton(
                            text = shortName(day),
                            selected = days and dayBit(day) != 0,
                            onClick = { days = days xor dayBit(day) },
                        )
                    }
                }
                if (chore != null) {
                    TextButton(onClick = {
                        viewModel.delete(chore.id)
                        onDismiss()
                    }) { Text("Delete chore", color = ChalkError) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && assignee != null && days != 0,
                onClick = {
                    assignee?.let { viewModel.save(chore?.id, name, it, days) }
                    onDismiss()
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
