package org.greensidegaming.chalkboard.ui.projects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import org.greensidegaming.chalkboard.ui.components.ChalkTopBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import org.greensidegaming.chalkboard.ui.components.ChalkTextButton
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.TextButton
import org.greensidegaming.chalkboard.ui.components.ChalkCheckBox
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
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
import org.greensidegaming.chalkboard.data.projects.ProjectStep
import org.greensidegaming.chalkboard.data.projects.ProjectSupplyItem
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleMid
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import org.greensidegaming.chalkboard.ui.theme.ChalkOnPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleDeep

@Composable
fun ProjectsScreen(
    onBack: () -> Unit,
    onOpenChalky: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: ProjectsViewModel = viewModel(factory = ProjectsViewModel.Factory)
    val state by viewModel.uiState.collectAsState()
    var showNewForm by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var editBudget by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ChalkTopBar(
            title = "Projects",
            onBack = onBack,
            onOpenChalky = onOpenChalky,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MinTapTarget)
                .clip(RoundedCornerShape(22.dp))
                .background(ChalkPurpleMid)
                .clickable { showNewForm = !showNewForm }
                .padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (showNewForm) "Cancel" else "Create Project / Vacation",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
        }
        if (showNewForm) {
            NewProjectForm(onCreate = { name, kind, start, end, budget ->
                viewModel.addProject(name, kind, start, end, budget)
                showNewForm = false
            })
        }

        if (state.archivedCount > 0 || state.showArchived) {
            ChalkChipButton(
                text = if (state.showArchived) "Back to projects" else "Archived (" + state.archivedCount + ")",
                onClick = viewModel::toggleArchivedView,
            )
        }

        if (state.projects.size > 1) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.projects.forEach { p ->
                    KindChip(
                        text = p.name,
                        selected = p.id == state.project?.id,
                        onClick = { viewModel.selectProject(p.id) },
                    )
                }
            }
        }

        val project = state.project
        if (project == null) {
            Text(
                text = if (state.showArchived) "Nothing archived." else "No project yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkPurpleText,
            )
            return@Column
        }

        val isVacation = project.kind == "vacation"

        Header(
            eyebrow = when {
                project.status == ProjectsViewModel.STATUS_COMPLETED -> "COMPLETED"
                project.status == ProjectsViewModel.STATUS_ARCHIVED -> "ARCHIVED"
                isVacation -> "FAMILY VACATION"
                else -> "FAMILY PROJECT"
            },
            name = project.name,
            dateRange = if (isVacation) dateRange(project.startDate, project.endDate) else null,
            budgetLabel = if (isVacation) "trip budget" else "budget",
            progress = state.progress,
            doneSteps = state.doneSteps,
            totalSteps = state.totalSteps,
            budgetSpentCents = project.budgetSpentCents,
            budgetTotalCents = project.budgetTotalCents,
        )

        val (statusLabel, nextStatus) = when (project.status) {
            ProjectsViewModel.STATUS_ARCHIVED -> "Restore" to ProjectsViewModel.STATUS_ACTIVE
            ProjectsViewModel.STATUS_COMPLETED -> "Reopen" to ProjectsViewModel.STATUS_ACTIVE
            else -> "Mark complete" to ProjectsViewModel.STATUS_COMPLETED
        }
        ChalkChipButton(text = statusLabel, onClick = { viewModel.setStatus(project, nextStatus) }, modifier = Modifier.fillMaxWidth(), large = true)
        ChalkChipButton(
            text = if (project.budgetTotalCents > 0) "Edit budget" else "Set budget",
            onClick = { editBudget = true },
            modifier = Modifier.fillMaxWidth(),
            large = true,
        )
        if (editBudget) {
            MoneyDialog(
                title = if (isVacation) "Trip budget" else "Project budget",
                label = "Budget",
                initialCents = project.budgetTotalCents.takeIf { it > 0 },
                onDismiss = { editBudget = false },
                onSave = { viewModel.setBudget(project, it ?: 0) },
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (project.status != ProjectsViewModel.STATUS_ARCHIVED) {
                ChalkChipButton(text = "Archive", onClick = { viewModel.setStatus(project, ProjectsViewModel.STATUS_ARCHIVED) }, modifier = Modifier.weight(1f), large = true)
            }
            ChalkChipButton(text = "Delete", onClick = { confirmDelete = true }, modifier = Modifier.weight(1f), large = true)
        }
        if (confirmDelete) {
            AlertDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text("Delete " + project.name + "?") },
                text = { Text("This removes the project and its steps and supplies. Archive it instead to keep it out of the way.") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmDelete = false
                        viewModel.deleteProject(project)
                    }) { Text("Delete") }
                },
                dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
            )
        }

        SectionLabel(if (isVacation) "ITINERARY" else "STEPS")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.steps.forEach { step ->
                StepRow(step = step, onToggle = { viewModel.toggleStep(step) })
            }
        }
        AddRow(placeholder = if (isVacation) "Add an itinerary item" else "Add a step", onAdd = { text, _, _ -> viewModel.addStep(text) })

        SectionLabel(if (isVacation) "PACKING LIST" else "SUPPLIES")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.supplies.forEach { supply ->
                SupplyRow(
                    supply = supply,
                    onPush = { viewModel.pushSupplyToGrocery(supply) },
                    onQuantity = { viewModel.setSupplyQuantity(supply, it) },
                    onPrice = { viewModel.setSupplyPrice(supply, it) },
                    onClear = { viewModel.clearSupply(supply) },
                )
            }
        }
        AddRow(placeholder = if (isVacation) "Add a packing item" else "Add a supply", onAdd = { text, q, price -> viewModel.addSupply(text, q, price) }, withQuantity = true)
    }
}

@Composable
private fun Header(
    eyebrow: String,
    name: String,
    dateRange: String?,
    budgetLabel: String,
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
            .background(ChalkPurpleDeep)
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f),
            )
            Text(
                text = name,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
            )
            if (dateRange != null) {
                Text(
                    text = dateRange,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f),
                )
            }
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
                text = "$doneSteps of $totalSteps steps done" + budgetSummary(budgetLabel, budgetSpentCents, budgetTotalCents),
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
            ChalkCheckBox(checked = step.done)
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
private fun SupplyRow(
    supply: ProjectSupplyItem,
    onPush: () -> Unit,
    onQuantity: (Int) -> Unit,
    onPrice: (Int?) -> Unit,
    onClear: () -> Unit,
) {
    val added = supply.groceryItemId != null
    var editing by remember { mutableStateOf(false) }
    var editingPrice by remember { mutableStateOf(false) }
    if (editingPrice) {
        MoneyDialog(
            title = "Price for " + supply.name,
            label = "Price each",
            initialCents = supply.priceCents,
            onDismiss = { editingPrice = false },
            onSave = onPrice,
        )
    }
    if (editing) {
        var text by remember { mutableStateOf(supply.quantity.toString()) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Quantity for " + supply.name) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { input -> text = input.filter { it.isDigit() }.take(6) },
                    label = { Text("Quantity") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            },
            confirmButton = {
                ChalkTextButton(
                    onClick = {
                        editing = false
                        text.toIntOrNull()?.let(onQuantity)
                    },
                    enabled = (text.toIntOrNull() ?: 0) >= 1,
                ) { Text("Save") }
            },
            dismissButton = { ChalkTextButton(onClick = { editing = false }) { Text("Cancel") } },
        )
    }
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChalkChipButton(
                        text = "qty ${supply.quantity}",
                        onClick = { editing = true },
                        compact = true,
                    )
                    ChalkChipButton(
                        text = supply.priceCents?.let { dollars(it) + " each" } ?: "add price",
                        onClick = { editingPrice = true },
                        compact = true,
                    )
                    ChalkChipButton(text = "clear", onClick = onClear, compact = true)
                }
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
                    color = if (added) ChalkPurpleText else ChalkOnPurple,
                )
            }
        }
    }
}

@Composable
private fun AddRow(placeholder: String, onAdd: (String, Int, Int?) -> Unit, withQuantity: Boolean = false) {
    var input by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("1") }
    var price by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (withQuantity) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            placeholder = { Text(placeholder) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (withQuantity) {
            OutlinedTextField(
                value = qty,
                onValueChange = { v -> qty = v.filter { it.isDigit() }.take(4) },
                label = { Text("Qty") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(80.dp),
            )
            OutlinedTextField(
                value = price,
                onValueChange = { price = moneyInput(it) },
                label = { Text("Price each (optional)") },
                prefix = { Text("$") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
        } else {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(placeholder) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Box(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clip(RoundedCornerShape(22.dp))
                .background(ChalkPurpleMid)
                .clickable {
                    onAdd(input, (qty.toIntOrNull() ?: 1).coerceAtLeast(1), parseCents(price))
                    input = ""
                    qty = "1"
                    price = ""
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
}

@Composable
private fun MoneyDialog(title: String, label: String, initialCents: Int?, onDismiss: () -> Unit, onSave: (Int?) -> Unit) {
    var text by remember { mutableStateOf(initialCents?.let { "%.2f".format(it / 100.0) } ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = moneyInput(it) },
                label = { Text(label) },
                prefix = { Text("$") },
                placeholder = { Text("Leave blank for none") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        },
        confirmButton = {
            ChalkTextButton(onClick = {
                onDismiss()
                onSave(parseCents(text))
            }) { Text("Save") }
        },
        dismissButton = { ChalkTextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
        color = ChalkInk,
    )
}

@Composable
private fun NewProjectForm(onCreate: (String, String, String?, String?, Int?) -> Unit) {
    var name by remember { mutableStateOf("") }
    var budget by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("project") }
    var startDate by remember { mutableStateOf("") }
    var endDate by remember { mutableStateOf("") }
    val isVacation = kind == "vacation"

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("NEW")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KindChip("Project", selected = !isVacation, onClick = { kind = "project" })
            KindChip("Vacation", selected = isVacation, onClick = { kind = "vacation" })
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            placeholder = { Text(if (isVacation) "Vacation name" else "Project name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (isVacation) {
            OutlinedTextField(
                value = startDate,
                onValueChange = { startDate = it },
                placeholder = { Text("Start date YYYY-MM-DD") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = endDate,
                onValueChange = { endDate = it },
                placeholder = { Text("End date YYYY-MM-DD") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        OutlinedTextField(
            value = budget,
            onValueChange = { budget = moneyInput(it) },
            label = { Text(if (isVacation) "Trip budget (optional)" else "Budget (optional)") },
            prefix = { Text("$") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clip(RoundedCornerShape(22.dp))
                .background(ChalkPurpleMid)
                .clickable {
                    onCreate(name, kind, startDate, endDate, parseCents(budget))
                    name = ""
                    budget = ""
                    startDate = ""
                    endDate = ""
                }
                .padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (isVacation) "Create vacation" else "Create project",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
        }
    }
}

@Composable
private fun KindChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .heightIn(min = MinTapTarget)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) ChalkPurple else ChalkPurpleWash)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (selected) ChalkOnPurple else ChalkPurpleText,
        )
    }
}

private val monthAbbrev = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
)

internal fun formatDate(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val parts = raw.split("-")
    if (parts.size != 3) return raw
    val month = parts[1].toIntOrNull() ?: return raw
    val day = parts[2].toIntOrNull() ?: return raw
    if (month < 1 || month > 12) return raw
    return "${monthAbbrev[month - 1]} $day"
}

internal fun dateRange(startDate: String?, endDate: String?): String? {
    val start = formatDate(startDate)
    val end = formatDate(endDate)
    return when {
        start != null && end != null -> "$start - $end"
        start != null -> start
        end != null -> end
        else -> null
    }
}

private fun dollars(cents: Int): String = "$" + "%.2f".format(cents / 100.0)

internal fun budgetSummary(label: String, spentCents: Int, totalCents: Int): String = when {
    totalCents > 0 -> " - $label ${dollars(spentCents)} of ${dollars(totalCents)}"
    spentCents > 0 -> " - spent ${dollars(spentCents)}"
    else -> ""
}

/** Keeps digits and one decimal point with at most two decimals. */
internal fun moneyInput(raw: String): String {
    val cleaned = raw.filter { it.isDigit() || it == '.' }
    val dot = cleaned.indexOf('.')
    if (dot < 0) return cleaned.take(7)
    return cleaned.substring(0, dot).take(7) + "." + cleaned.substring(dot + 1).replace(".", "").take(2)
}

/** "12.5" -> 1250; blank or unparseable -> null. */
internal fun parseCents(raw: String): Int? {
    val t = raw.trim()
    if (t.isEmpty() || t == ".") return null
    val parts = t.split('.')
    val whole = parts[0].ifEmpty { "0" }.toIntOrNull() ?: return null
    val frac = parts.getOrNull(1)?.padEnd(2, '0')?.take(2)?.toIntOrNull() ?: 0
    return whole * 100 + frac
}
