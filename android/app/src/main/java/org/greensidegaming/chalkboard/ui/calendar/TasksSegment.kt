package org.greensidegaming.chalkboard.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.data.tasks.TaskEntity
import org.greensidegaming.chalkboard.ui.components.ChalkCheckBox
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkError
import org.greensidegaming.chalkboard.ui.theme.ChalkErrorWash
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash
import org.greensidegaming.chalkboard.ui.theme.ChalkWarn
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import org.greensidegaming.chalkboard.ui.theme.ChalkOnPurple

@Composable
fun TasksSegment(modifier: Modifier = Modifier) {
    val viewModel: TasksViewModel = viewModel(factory = TasksViewModel.Factory)
    val state by viewModel.uiState.collectAsState()
    var input by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Personal tasks and automatic reminders from around the house.",
            style = MaterialTheme.typography.bodyMedium,
            color = ChalkPurpleText,
        )

        if (state.reminders.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "REMINDERS",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = ChalkPurpleText,
                )
                state.reminders.forEach { reminder ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ReminderRow(reminder.text, modifier = Modifier.weight(1f))
                        ChalkChipButton(text = "Clear", onClick = { viewModel.clearReminders(listOf(reminder)) }, compact = true)
                    }
                }
                ChalkChipButton(text = "Clear all reminders", onClick = { viewModel.clearReminders(state.reminders) }, compact = true)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Add a task") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .heightIn(min = MinTapTarget)
                    .clip(RoundedCornerShape(22.dp))
                    .background(ChalkPurple)
                    .clickable {
                        viewModel.addTask(input)
                        input = ""
                    }
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Add",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = ChalkOnPurple,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.tasks.forEach { task ->
                TaskRow(
                    task = task,
                    onToggle = { viewModel.toggleDone(task) },
                    onRemove = { viewModel.deleteTask(task) },
                )
            }
            if (state.tasks.any { it.done }) {
                ChalkChipButton(text = "Clear done", onClick = viewModel::clearDone, compact = true)
            }
        }
    }
}

@Composable
private fun ReminderRow(text: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ChalkErrorWash,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = ChalkWarn,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun TaskRow(task: TaskEntity, onToggle: () -> Unit, onRemove: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clickable(onClick = onToggle)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ChalkCheckBox(checked = task.done)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (task.done) ChalkPurpleText else ChalkInk,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null,
                )
                if (task.note.isNotEmpty()) {
                    Text(
                        text = task.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkPurpleText,
                    )
                }
            }
            TagPill(task.tag)
            ChalkChipButton(text = "Remove", onClick = onRemove, compact = true)
        }
    }
}

@Composable
private fun TagPill(tag: String) {
    val color = when (tag) {
        "URGENT" -> ChalkWarn
        "WARRANTY" -> ChalkError
        "CHORE" -> ChalkPurple
        else -> ChalkPurpleText
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(ChalkPurpleWash)
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(
            text = tag,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = color,
        )
    }
}
