package com.chalkboard.app.ui.projects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.chalkboard.app.data.projects.ProjectStep
import com.chalkboard.app.data.projects.ProjectSupplyItem
import com.chalkboard.app.ui.theme.ChalkBorder
import com.chalkboard.app.ui.theme.ChalkInk
import com.chalkboard.app.ui.theme.ChalkPurple
import com.chalkboard.app.ui.theme.ChalkPurpleMid
import com.chalkboard.app.ui.theme.ChalkPurpleText
import com.chalkboard.app.ui.theme.ChalkPurpleWash
import com.chalkboard.app.ui.theme.MinTapTarget

@Composable
fun ProjectsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: ProjectsViewModel = viewModel(factory = ProjectsViewModel.Factory)
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "< Back",
            style = MaterialTheme.typography.labelLarge,
            color = ChalkPurple,
            modifier = Modifier.clickable(onClick = onBack),
        )

        val project = state.project
        if (project == null) {
            Text(
                text = "No project yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkPurpleText,
            )
            return@Column
        }

        Header(
            name = project.name,
            progress = state.progress,
            doneSteps = state.doneSteps,
            totalSteps = state.totalSteps,
            budgetSpentCents = project.budgetSpentCents,
            budgetTotalCents = project.budgetTotalCents,
        )

        SectionLabel("STEPS")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.steps.forEach { step ->
                StepRow(step = step, onToggle = { viewModel.toggleStep(step) })
            }
        }
        AddRow(placeholder = "Add a step", onAdd = { viewModel.addStep(it) })

        SectionLabel("SUPPLIES")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.supplies.forEach { supply ->
                SupplyRow(supply = supply, onPush = { viewModel.pushSupplyToGrocery(supply) })
            }
        }
        AddRow(placeholder = "Add a supply", onAdd = { viewModel.addSupply(it, 1) })
    }
}

@Composable
private fun Header(
    name: String,
    progress: Float,
    doneSteps: Int,
    totalSteps: Int,
    budgetSpentCents: Int,
    budgetTotalCents: Int,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(ChalkPurple)
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "FAMILY PROJECT",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f),
            )
            Text(
                text = name,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.25f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White),
                )
            }
            Text(
                text = "$doneSteps of $totalSteps steps done - budget ${dollars(budgetSpentCents)} of ${dollars(budgetTotalCents)}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.9f),
            )
        }
    }
}

@Composable
private fun StepRow(step: ProjectStep, onToggle: () -> Unit) {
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
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (step.done) ChalkPurple else ChalkPurpleWash)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            ) {
                Text(
                    text = if (step.done) "v" else " ",
                    color = if (step.done) Color.White else ChalkPurpleText,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = step.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (step.done) ChalkPurpleText else ChalkInk,
                    textDecoration = if (step.done) TextDecoration.LineThrough else null,
                )
                if (step.note.isNotEmpty()) {
                    Text(
                        text = step.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkPurpleText,
                    )
                }
            }
        }
    }
}

@Composable
private fun SupplyRow(supply: ProjectSupplyItem, onPush: () -> Unit) {
    val added = supply.groceryItemId != null
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = supply.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                Text(
                    text = "qty ${supply.quantity}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
            }
            Box(
                modifier = Modifier
                    .heightIn(min = MinTapTarget)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (added) ChalkPurpleWash else ChalkPurple)
                    .then(if (added) Modifier else Modifier.clickable(onClick = onPush))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (added) "Added" else "Add to groceries",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (added) ChalkPurpleText else Color.White,
                )
            }
        }
    }
}

@Composable
private fun AddRow(placeholder: String, onAdd: (String) -> Unit) {
    var input by remember { mutableStateOf("") }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            placeholder = { Text(placeholder) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clip(RoundedCornerShape(22.dp))
                .background(ChalkPurpleMid)
                .clickable {
                    onAdd(input)
                    input = ""
                }
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Add",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
        color = ChalkInk,
    )
}

private fun dollars(cents: Int): String = "$" + "%.2f".format(cents / 100.0)
