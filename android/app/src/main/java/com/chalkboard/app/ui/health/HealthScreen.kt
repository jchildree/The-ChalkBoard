package com.chalkboard.app.ui.health

import com.chalkboard.app.data.health.WalkService
import androidx.core.location.LocationManagerCompat
import androidx.compose.ui.platform.LocalContext
import android.os.Build
import android.location.LocationManager
import android.Manifest
import com.chalkboard.app.ui.components.ChalkChipButton
import com.chalkboard.app.ui.components.ChalkTextButton
import com.chalkboard.app.ui.components.ChalkTopBar
import com.chalkboard.app.ui.components.SegmentedControl
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chalkboard.app.data.health.Equipment
import com.chalkboard.app.data.health.Exercise
import com.chalkboard.app.data.health.Focus
import com.chalkboard.app.data.health.WeightEntry
import com.chalkboard.app.data.health.WorkoutEntry
import com.chalkboard.app.ui.theme.ChalkBorder
import com.chalkboard.app.ui.theme.ChalkInk
import com.chalkboard.app.ui.theme.ChalkInputBg
import com.chalkboard.app.ui.theme.ChalkInputBorder
import com.chalkboard.app.ui.theme.ChalkPurple
import com.chalkboard.app.ui.theme.ChalkPurpleText
import com.chalkboard.app.ui.theme.ChalkPurpleWash
import com.chalkboard.app.ui.theme.ChalkSuccess
import com.chalkboard.app.ui.theme.MinTapTarget
import kotlin.math.roundToInt
import com.chalkboard.app.ui.theme.ChalkOnPurple

private const val STEP_GOAL = 8000

@Composable
fun HealthScreen(
    onOpenChalky: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: HealthViewModel = viewModel(factory = HealthViewModel.Factory)
    val state by viewModel.uiState.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { viewModel.refreshSteps() }

    var tab by remember { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 0.dp)) {
            ChalkTopBar(
                title = "Health",
                onOpenChalky = onOpenChalky,
                onOpenSettings = onOpenSettings,
                onLogout = onLogout,
            )
            Spacer(Modifier.height(8.dp))
            SegmentedControl(
                selected = tab,
                options = listOf("Weight", "Walks", "Workouts", "Stats", "Goals"),
                onSelect = { tab = it },
            )
            Spacer(Modifier.height(14.dp))
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (tab) {
                0 -> WeightTabContent(weights = state.weights, onLog = viewModel::logWeight)
                1 -> WalksTabContent(state = state, viewModel = viewModel)
                2 -> WorkoutsTabContent(state = state, viewModel = viewModel)
                3 -> StatsTabContent(
                    state = state,
                    onConnect = { permissionLauncher.launch(viewModel.healthConnect.permissions) },
                    onRefresh = viewModel::refreshSteps,
                )
                4 -> GoalsTabContent()
            }
        }
    }
}

@Composable
private fun WeightTabContent(weights: List<WeightEntry>, onLog: (Double) -> Unit) {
    WeightCard(weights = weights, onLog = onLog)
}

@Composable
private fun WalksTabContent(state: HealthUiState, viewModel: HealthViewModel) {
    WalksCard(
        walks = state.week.walks,
        miles = state.week.totalMiles,
        streak = state.streak,
        onLog = viewModel::logWalk,
    )
}

@Composable
private fun WorkoutsTabContent(state: HealthUiState, viewModel: HealthViewModel) {
    WorkoutCard(
        equipment = state.equipment,
        workout = state.workout,
        onSelectEquipment = viewModel::setEquipment,
        onSwap = viewModel::swap,
    )
    WorkoutLogCard(
        entries = state.workoutLog,
        onAdd = viewModel::addWorkout,
        onUpdate = viewModel::updateWorkout,
        onRemove = viewModel::removeWorkout,
    )
}

@Composable
private fun StatsTabContent(
    state: HealthUiState,
    onConnect: () -> Unit,
    onRefresh: () -> Unit,
) {
    StepsCard(state = state, onConnect = onConnect, onRefresh = onRefresh)
    CareRemindersCard()
}

@Composable
private fun GoalsTabContent() {
    Text(
        text = "Goals coming soon",
        style = MaterialTheme.typography.bodyMedium,
        color = ChalkInk.copy(alpha = 0.5f),
        modifier = Modifier
            .padding(top = 24.dp)
            .fillMaxWidth(),
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun CardSurface(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = ChalkInk,
    )
}

@Composable
private fun StepsCard(state: HealthUiState, onConnect: () -> Unit, onRefresh: () -> Unit) {
    CardSurface {
        SectionTitle("Today's activity")
        val today = state.today
        if (!state.healthAvailable || !state.healthGranted || today == null) {
            Text(
                text = if (!state.healthAvailable) {
                    "Health Connect is not available on this device."
                } else {
                    "Connect Health to read today's steps."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkPurpleText,
            )
            PrimaryButton(
                label = if (state.healthAvailable) "Connect Health" else "Not available",
                enabled = state.healthAvailable,
                onClick = onConnect,
            )
        } else {
            val progress = (today.steps.toFloat() / STEP_GOAL).coerceIn(0f, 1f)
            Text(
                text = "${today.steps} steps",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = ChalkPurple,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ChalkPurpleWash),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(ChalkPurple),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                StatCell("Goal", "$STEP_GOAL")
                StatCell("Active kcal", "${today.activeKcal}")
                StatCell("Active min", "${today.activeMin}")
            }
            SecondaryButton(label = "Refresh", onClick = onRefresh)
        }
    }
}

@Composable
private fun StatCell(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = ChalkInk,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ChalkPurpleText,
        )
    }
}

@Composable
private fun WeightCard(weights: List<WeightEntry>, onLog: (Double) -> Unit) {
    var input by remember { mutableStateOf("") }
    CardSurface {
        SectionTitle("Weight trend")
        if (weights.isEmpty()) {
            Text(
                text = "No weigh-ins yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkPurpleText,
            )
        } else {
            val chrono = weights.reversed()
            val values = chrono.map { it.weightLbs }
            val avg = values.average()
            val delta = values.last() - values.first()
            val max = values.max()
            val min = values.min()
            val span = (max - min).takeIf { it > 0.0 } ?: 1.0

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                chrono.forEach { entry ->
                    val frac = ((entry.weightLbs - min) / span).toFloat().coerceIn(0.05f, 1f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(frac)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(ChalkPurple),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                StatCell("Average", "${(avg * 10).roundToInt() / 10.0} lb")
                StatCell(
                    "Week delta",
                    "${if (delta >= 0) "+" else ""}${(delta * 10).roundToInt() / 10.0} lb",
                )
            }
        }
        NumberInput(
            value = input,
            onChange = { input = it },
            placeholder = "Weight (lb)",
        )
        PrimaryButton(
            label = "Log weight",
            enabled = input.toDoubleOrNull()?.let { it > 0 } == true,
            onClick = {
                input.toDoubleOrNull()?.let { onLog(it) }
                input = ""
            },
        )
    }
}

@Composable
private fun WorkoutLogCard(
    entries: List<WorkoutEntry>,
    onAdd: (String, Int, String) -> Unit,
    onUpdate: (String, String, Int, String) -> Unit,
    onRemove: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<WorkoutEntry?>(null) }
    editing?.let { entry ->
        EditWorkoutDialog(
            entry = entry,
            onDismiss = { editing = null },
            onSave = { newName, newMinutes, newNotes ->
                editing = null
                onUpdate(entry.id, newName, newMinutes, newNotes)
            },
        )
    }
    CardSurface {
        SectionTitle("Workout log")
        if (entries.isEmpty()) {
            Text(
                text = "No workouts logged yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkPurpleText,
            )
        }
        entries.forEach { entry ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTapTarget),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = ChalkInk,
                    )
                    val detail = listOf(entry.day, if (entry.minutes > 0) "${entry.minutes} min" else "", entry.notes)
                        .filter { it.isNotBlank() }
                        .joinToString(" - ")
                    Text(text = detail, style = MaterialTheme.typography.labelSmall, color = ChalkPurpleText)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChalkChipButton(text = "Edit", onClick = { editing = entry }, modifier = Modifier.weight(1f), large = true)
                    ChalkChipButton(text = "Delete", onClick = { onRemove(entry.id) }, modifier = Modifier.weight(1f), large = true)
                }
            }
        }
        NumberInput(value = name, onChange = { name = it }, placeholder = "Workout (e.g. Run, Yoga)", keyboardType = KeyboardType.Text)
        NumberInput(value = minutes, onChange = { minutes = it.filter { c -> c.isDigit() }.take(4) }, placeholder = "Minutes", keyboardType = KeyboardType.Number)
        NumberInput(value = notes, onChange = { notes = it }, placeholder = "Notes (optional)", keyboardType = KeyboardType.Text)
        PrimaryButton(
            label = "Add workout",
            enabled = name.isNotBlank(),
            onClick = {
                onAdd(name, minutes.toIntOrNull() ?: 0, notes)
                name = ""
                minutes = ""
                notes = ""
            },
        )
    }
}

@Composable
private fun EditWorkoutDialog(
    entry: WorkoutEntry,
    onDismiss: () -> Unit,
    onSave: (String, Int, String) -> Unit,
) {
    var name by remember { mutableStateOf(entry.name) }
    var minutes by remember { mutableStateOf(if (entry.minutes > 0) entry.minutes.toString() else "") }
    var notes by remember { mutableStateOf(entry.notes) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit workout") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Workout") }, singleLine = true)
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { input -> minutes = input.filter { it.isDigit() }.take(4) },
                    label = { Text("Minutes") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") })
            }
        },
        confirmButton = {
            ChalkTextButton(
                onClick = { onSave(name, minutes.toIntOrNull() ?: 0, notes) },
                enabled = name.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = { ChalkTextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun WorkoutCard(
    equipment: Equipment,
    workout: List<Exercise>,
    onSelectEquipment: (Equipment) -> Unit,
    onSwap: (Int) -> Unit,
) {
    CardSurface {
        SectionTitle("Today's workout")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(ChalkPurpleWash)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Equipment.entries.forEach { option ->
                val active = option == equipment
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = MinTapTarget)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (active) ChalkPurple else Color.Transparent)
                        .clickable { onSelectEquipment(option) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option.name,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (active) ChalkOnPurple else ChalkPurpleText,
                    )
                }
            }
        }
        workout.forEachIndexed { index, exercise ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTapTarget),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = ChalkInk,
                    )
                    Text(
                        text = exercise.sub,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkPurpleText,
                    )
                }
                Box(
                    modifier = Modifier
                        .heightIn(min = MinTapTarget)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ChalkPurpleWash)
                        .clickable { onSwap(index) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Swap",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = ChalkPurpleText,
                    )
                }
            }
        }
    }
}

@Composable
private fun WalksCard(
    walks: Int,
    miles: Double,
    streak: Int,
    onLog: (Double) -> Unit,
) {
    val context = LocalContext.current
    val walk by WalkService.state.collectAsState()
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        val locations = context.getSystemService(LocationManager::class.java)
        when {
            granted[Manifest.permission.ACCESS_FINE_LOCATION] != true ->
                WalkService.report("Allow precise location for Chalkboard in the phone's settings.")
            !LocationManagerCompat.isLocationEnabled(locations) ->
                WalkService.report("Turn on Location on your phone, then start again.")
            else -> WalkService.start(context)
        }
    }
    // Notifications are asked for too, so the walk shows while the screen is off.
    val permissions = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
    }.toTypedArray()
    CardSurface {
        SectionTitle("Walks")
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            StatCell("This week", "$walks walks")
            StatCell("Distance", "${(miles * 10).roundToInt() / 10.0} mi")
            StatCell("Streak", "$streak days")
        }
        if (walk.active) {
            Text(
                text = if (walk.hasFix) {
                    "Tracking: ${(walk.miles * 100).roundToInt() / 100.0} mi"
                } else {
                    "Waiting for GPS. Step outside for a clear signal."
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkPurple,
            )
            PrimaryButton(
                label = "Stop walk",
                onClick = { WalkService.stop(context) },
            )
        } else {
            PrimaryButton(
                label = "Start GPS walk",
                onClick = { locationLauncher.launch(permissions) },
            )
        }
        walk.message?.let {
            Text(text = it, style = MaterialTheme.typography.bodyMedium, color = ChalkInk)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.5, 1.0, 2.0).forEach { quick ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = MinTapTarget)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ChalkPurpleWash)
                        .clickable { onLog(quick) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "+${quick} mi",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = ChalkPurpleText,
                    )
                }
            }
        }
    }
}

@Composable
private fun CareRemindersCard() {
    // ponytail: seeded read-only rows until a real pet-care reminder source exists.
    val reminders = listOf(
        "Heartworm chew" to "Due in 3 days",
        "Allergy check-in" to "Next week",
        "Nail trim" to "This weekend",
    )
    CardSurface {
        SectionTitle("Care reminders")
        reminders.forEach { (title, when_) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTapTarget),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(ChalkSuccess),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = when_,
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
            }
        }
    }
}

@Composable
private fun NumberInput(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Decimal,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTapTarget)
            .clip(RoundedCornerShape(10.dp))
            .background(ChalkInputBg)
            .border(BorderStroke(1.dp, ChalkInputBorder), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkPurpleText,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = ChalkInk),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PrimaryButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTapTarget)
            .clip(RoundedCornerShape(22.dp))
            .background(if (enabled) ChalkPurple else ChalkPurpleWash)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (enabled) ChalkOnPurple else ChalkPurpleText,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SecondaryButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTapTarget)
            .clip(RoundedCornerShape(22.dp))
            .background(ChalkPurpleWash)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = ChalkPurpleText,
        )
    }
}
