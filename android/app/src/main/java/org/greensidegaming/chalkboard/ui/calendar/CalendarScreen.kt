package org.greensidegaming.chalkboard.ui.calendar

import org.greensidegaming.chalkboard.ui.chores.ChoresViewModel
import org.greensidegaming.chalkboard.ui.chores.ChoreChecklist
import org.greensidegaming.chalkboard.data.tasks.choreDueOn
import org.greensidegaming.chalkboard.LaunchFlags
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import org.greensidegaming.chalkboard.ui.components.ChalkRoundIconButton
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.data.calendar.CalendarEvent
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import org.greensidegaming.chalkboard.ui.components.ChalkTopBar
import org.greensidegaming.chalkboard.ui.components.SegmentedControl
import org.greensidegaming.chalkboard.ui.mealplan.MealPlanScreen
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkInputBg
import org.greensidegaming.chalkboard.ui.theme.ChalkInputBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash
import org.greensidegaming.chalkboard.ui.theme.ChalkWarn
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import org.greensidegaming.chalkboard.ui.theme.ChalkSuccess
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import org.greensidegaming.chalkboard.ui.theme.ChalkOnPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkSurface

private val zone: ZoneId = ZoneId.systemDefault()

private fun startOfDayMillis(date: LocalDate): Long =
    date.atStartOfDay(zone).toInstant().toEpochMilli()

private fun dateOf(epochMillis: Long): LocalDate =
    Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

private fun timeLabel(epochMillis: Long): String {
    val t = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalTime()
    return "%d:%02d %s".format(
        if (t.hour % 12 == 0) 12 else t.hour % 12,
        t.minute,
        if (t.hour < 12) "AM" else "PM",
    )
}

private fun accentFor(event: CalendarEvent): Color = when {
    event.isAppointment -> ChalkWarn
    event.priority >= 1 -> ChalkPurple
    event.kind == "meal" -> ChalkSuccess
    else -> ChalkPurpleText
}

@Composable
fun CalendarScreen(
    onOpenChalky: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onLogout: () -> Unit = {},
    onViewRecipe: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: CalendarViewModel = viewModel(factory = CalendarViewModel.Factory)
    val state by viewModel.uiState.collectAsState()

    var tab by rememberSaveable { mutableStateOf(0) }
    var visibleMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDay by remember { mutableStateOf(LocalDate.now()) }
    var showForm by remember { mutableStateOf(false) }
    var detailId by remember { mutableStateOf<String?>(null) }

    val detail = state.events.firstOrNull { it.id == detailId }
    if (detail != null) {
        BackHandler { detailId = null }
        val documents by viewModel.documents.collectAsState()
        AppointmentDetail(
            event = detail,
            documents = documents,
            onLinkedChange = { ids -> viewModel.setLinkedDocuments(detail, ids) },
            onEdit = { f -> viewModel.editEvent(detail, f) },
            onDelete = {
                viewModel.deleteEvent(detail.id)
                detailId = null
            },
            onBack = { detailId = null },
            onOpenChalky = onOpenChalky,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
            modifier = modifier,
        )
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 0.dp),
        ) {
            ChalkTopBar(
                title = "Calendar",
                onOpenChalky = onOpenChalky,
                onOpenSettings = onOpenSettings,
                onLogout = onLogout,
            )

            SegmentedControl(
                selected = tab,
                options = listOf("Calendar", "Tasks & reminders", "Meal Plan"),
                onSelect = { tab = it },
            )
        }

        if (tab == 2) {
            MealPlanScreen(onViewRecipe = onViewRecipe)
            return@Column
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (tab == 1) {
                TasksSegment()
                return@Column
            }

            if (LaunchFlags.GOOGLE_CALENDAR) GoogleSyncRow(viewModel = viewModel)

            val meals by viewModel.meals.collectAsState()
            val choresViewModel: ChoresViewModel = viewModel(factory = ChoresViewModel.Factory)
            val chores by choresViewModel.chores.collectAsState()
            val monthDays = (1..visibleMonth.lengthOfMonth()).map { visibleMonth.atDay(it) }

            MonthGrid(
                month = visibleMonth,
                selectedDay = selectedDay,
                eventDays = state.events.map { dateOf(it.startsAt) }.toSet() + meals.map { it.date } +
                    monthDays.filter { day -> chores.any { choreDueOn(it, day) } },
                onPrev = { visibleMonth = visibleMonth.minusMonths(1) },
                onNext = { visibleMonth = visibleMonth.plusMonths(1) },
                onSelectDay = { selectedDay = it },
            )

            ChoreChecklist(date = selectedDay, viewModel = choresViewModel)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTapTarget)
                    .clip(RoundedCornerShape(22.dp))
                    .background(ChalkPurple)
                    .clickable { showForm = !showForm }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (showForm) "Close" else "Add event",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = ChalkOnPurple,
                )
            }

            if (showForm) {
                AddEventForm(
                    day = selectedDay,
                    onAdd = { title, startsAt, endsAt, priority, kind, isAppt, provider, driver, prep ->
                        viewModel.addEvent(
                            title = title,
                            startsAt = startsAt,
                            endsAt = endsAt,
                            priority = priority,
                            kind = kind,
                            isAppointment = isAppt,
                            provider = provider,
                            driver = driver,
                            prepNotes = prep,
                        )
                        showForm = false
                    },
                )
            }

            val prefs = (LocalContext.current.applicationContext as org.greensidegaming.chalkboard.ChalkboardApp).settingsPrefs
            val cleared by prefs.clearedEvents.collectAsState(initial = emptySet())
            val clearScope = androidx.compose.runtime.rememberCoroutineScope()
            Agenda(
                events = state.events.filter { it.id !in cleared },
                onClear = { id -> clearScope.launch { prefs.clearEvent(id) } },
                meals = meals,
                onOpen = { detailId = it },
                onOpenMeal = { meal -> meal.recipeId?.let(onViewRecipe) ?: run { tab = 2 } },
            )
        }
    }
}

@Composable
private fun GoogleSyncRow(viewModel: CalendarViewModel) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val connected = state.googleConnected

    val indicatorColor = when (connected) {
        true -> ChalkSuccess
        false -> ChalkBorder
        null -> ChalkBorder
    }
    val statusText = when (connected) {
        true -> "Connected"
        false -> "Not connected"
        null -> "Checking..."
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
                .clickable(enabled = connected != true) {
                    viewModel.getConnectUrl { url ->
                        if (url != null) {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            )
                        }
                    }
                }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(indicatorColor),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Connect Google Calendar",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
            }
            if (connected != true) {
                Text(text = ">", color = ChalkPurple, fontSize = 18.sp)
            }
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    selectedDay: LocalDate,
    eventDays: Set<LocalDate>,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSelectDay: (LocalDate) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChalkRoundIconButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month", onPrev)
                Text(
                    text = "${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${month.year}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                ChalkRoundIconButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month", onNext)
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                    Text(
                        text = d,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ChalkPurpleText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            val first = month.atDay(1)
            val leading = first.dayOfWeek.value % 7
            val cells = ArrayList<LocalDate?>()
            repeat(leading) { cells.add(null) }
            for (day in 1..month.lengthOfMonth()) cells.add(month.atDay(day))
            while (cells.size % 7 != 0) cells.add(null)

            cells.chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        DayCell(
                            day = day,
                            selected = day == selectedDay,
                            hasEvent = day != null && day in eventDays,
                            onClick = { if (day != null) onSelectDay(day) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate?,
    selected: Boolean,
    hasEvent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = MinTapTarget)
            .padding(2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) ChalkPurple else Color.Transparent)
            .clickable(enabled = day != null, onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (day != null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = day.dayOfMonth.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) ChalkOnPurple else ChalkInk,
                )
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            when {
                                !hasEvent -> Color.Transparent
                                selected -> ChalkOnPurple
                                else -> ChalkPurple
                            },
                        ),
                )
            }
        }
    }
}

@Composable
private fun Agenda(
    events: List<CalendarEvent>,
    onClear: (String) -> Unit,
    meals: List<PlannedMeal>,
    onOpen: (String) -> Unit,
    onOpenMeal: (PlannedMeal) -> Unit,
) {
    val today = LocalDate.now()
    val tomorrow = today.plusDays(1)
    val grouped = events.sortedBy { it.startsAt }.groupBy { dateOf(it.startsAt) }

    var pendingClear by remember { mutableStateOf<CalendarEvent?>(null) }
    pendingClear?.let { target ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingClear = null },
            title = { Text("Clear event?") },
            text = { Text("\"${target.title}\" will be hidden here. It stays in your phone's calendar.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { onClear(target.id); pendingClear = null }) { Text("Clear") }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { pendingClear = null }) { Text("Cancel") } },
        )
    }

    val mealsByDay = meals.groupBy { it.date }
    val days = (grouped.keys + mealsByDay.keys).filter { !it.isBefore(today) }.sorted()

    if (days.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ChalkBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "No events yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkPurpleText,
                modifier = Modifier.padding(16.dp),
            )
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        days.forEach { day ->
            val header = when (day) {
                today -> "TODAY"
                tomorrow -> "TOMORROW"
                else -> "${day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase()} ${day.monthValue}/${day.dayOfMonth}"
            }
            Text(
                text = header,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                ),
                color = ChalkInk,
            )
            grouped[day].orEmpty().forEach { event ->
                if (event.source == "device") {
                    ClearableEventRow(event = event, onOpen = onOpen, onClear = { pendingClear = event })
                } else {
                    EventRow(event = event, onClick = { onOpen(event.id) })
                }
            }
            mealsByDay[day].orEmpty().forEach { meal -> MealRow(meal = meal, onClick = { onOpenMeal(meal) }) }
        }
    }
}

@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
private fun ClearableEventRow(event: CalendarEvent, onOpen: (String) -> Unit, onClear: () -> Unit) {
    val dismissState = androidx.compose.material3.rememberSwipeToDismissBoxState(
        confirmValueChange = {
            if (it == androidx.compose.material3.SwipeToDismissBoxValue.EndToStart) onClear()
            false
        },
    )
    androidx.compose.material3.SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(org.greensidegaming.chalkboard.ui.theme.ChalkErrorWash)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text("Clear", color = org.greensidegaming.chalkboard.ui.theme.ChalkError, fontWeight = FontWeight.Bold)
            }
        },
    ) {
        EventRow(event = event, onClick = { onOpen(event.id) })
    }
}

@Composable
private fun MealRow(meal: PlannedMeal, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.heightIn(min = MinTapTarget).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = meal.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
            )
            Text(
                text = meal.mealType.replaceFirstChar { it.uppercase() } + " - meal plan",
                style = MaterialTheme.typography.labelSmall,
                color = ChalkPurple,
            )
        }
    }
}

@Composable
private fun EventRow(event: CalendarEvent, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.heightIn(min = MinTapTarget),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 5.dp, height = 52.dp)
                    .padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accentFor(event)),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = ChalkInk,
                        modifier = Modifier.weight(1f),
                    )
                    if (event.autoShifted) {
                        AutoShiftedPill()
                    }
                }
                Text(
                    text = "${timeLabel(event.startsAt)} - ${timeLabel(event.endsAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurple,
                )
                if (event.isAppointment && event.provider.isNotBlank()) {
                    Text(
                        text = event.provider,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkPurpleText,
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoShiftedPill() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(ChalkWarn)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = "AUTO-SHIFTED",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
            color = ChalkSurface,
        )
    }
}

@Composable
private fun AppointmentDetail(
    event: CalendarEvent,
    documents: List<org.greensidegaming.chalkboard.data.inbox.PaperEntity>,
    onLinkedChange: (List<String>) -> Unit,
    onEdit: (EventFields) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
    onOpenChalky: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ChalkTopBar(
            title = event.title,
            onBack = onBack,
            onOpenChalky = onOpenChalky,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
        )
        var editing by remember { mutableStateOf(false) }
        var confirmDelete by remember { mutableStateOf(false) }
        if (editing) {
            AddEventForm(
                day = dateOf(event.startsAt),
                initial = event,
                onAdd = { title, startsAt, endsAt, priority, _, isAppt, provider, driver, prep ->
                    onEdit(EventFields(title, startsAt, endsAt, priority, isAppt, provider, driver, prep))
                    editing = false
                },
            )
        }
        if (event.autoShifted) AutoShiftedPill()
        Text(
            text = "${dateOf(event.startsAt)} - ${timeLabel(event.startsAt)} to ${timeLabel(event.endsAt)}",
            style = MaterialTheme.typography.labelMedium,
            color = ChalkPurple,
        )

        if (event.isAppointment) {
            DetailField("Provider", event.provider)
            DetailField("Driver", event.driver)
            DetailField("Prep notes", event.prepNotes)
        }
        if (event.source == "native") {
            LinkedDocuments(
                linkedIds = parseDocumentIds(event.documentIds),
                documents = documents,
                onChange = onLinkedChange,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val half = Modifier.weight(1f)
                // Two at a time, so large labels are not clipped.
                if (confirmDelete) {
                    ChalkChipButton(text = "Delete for good", onClick = onDelete, modifier = half, large = true)
                    ChalkChipButton(text = "Keep", onClick = { confirmDelete = false }, modifier = half, large = true)
                } else {
                    ChalkChipButton(text = if (editing) "Cancel edit" else "Edit", onClick = { editing = !editing }, modifier = half, large = true)
                    ChalkChipButton(text = "Delete", onClick = { confirmDelete = true }, modifier = half, large = true)
                }
            }
        }
    }
}

@Composable
private fun DetailField(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp),
            color = ChalkPurpleText,
        )
        Text(
            text = value.ifBlank { "-" },
            style = MaterialTheme.typography.bodyMedium,
            color = ChalkInk,
        )
    }
}

@Composable
private fun AddEventForm(
    day: LocalDate,
    initial: CalendarEvent? = null,
    onAdd: (
        title: String,
        startsAt: Long,
        endsAt: Long,
        priority: Int,
        kind: String,
        isAppointment: Boolean,
        provider: String,
        driver: String,
        prepNotes: String,
    ) -> Unit,
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var startText by remember { mutableStateOf(initial?.let { hhmm(it.startsAt) } ?: "09:00") }
    var endText by remember { mutableStateOf(initial?.let { hhmm(it.endsAt) } ?: "10:00") }
    var high by remember { mutableStateOf((initial?.priority ?: 0) >= 1) }
    var isAppointment by remember { mutableStateOf(initial?.isAppointment ?: false) }
    var provider by remember { mutableStateOf(initial?.provider ?: "") }
    var driver by remember { mutableStateOf(initial?.driver ?: "") }
    var prep by remember { mutableStateOf(initial?.prepNotes ?: "") }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = if (initial == null) "New event on ${day.monthValue}/${day.dayOfMonth}" else "Edit event",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
            )
            FormField(label = "Title", value = title, onChange = { title = it })
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    FormField(label = "Start (HH:MM)", value = startText, onChange = { startText = it }, keyboard = KeyboardType.Number)
                }
                Box(modifier = Modifier.weight(1f)) {
                    FormField(label = "End (HH:MM)", value = endText, onChange = { endText = it }, keyboard = KeyboardType.Number)
                }
            }
            ToggleRow(label = "High priority", checked = high, onToggle = { high = !high })
            ToggleRow(label = "Appointment", checked = isAppointment, onToggle = { isAppointment = !isAppointment })
            if (isAppointment) {
                FormField(label = "Provider", value = provider, onChange = { provider = it })
                FormField(label = "Driver", value = driver, onChange = { driver = it })
                FormField(label = "Prep notes", value = prep, onChange = { prep = it })
            }

            val startTime = parseTime(startText)
            val endTime = parseTime(endText)
            val valid = title.isNotBlank() && startTime != null && endTime != null && endTime.isAfter(startTime)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTapTarget)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (valid) ChalkPurple else ChalkPurpleWash)
                    .clickable(enabled = valid) {
                        val base = startOfDayMillis(day)
                        val startsAt = base + (startTime!!.hour * 60L + startTime.minute) * 60_000L
                        val endsAt = base + (endTime!!.hour * 60L + endTime.minute) * 60_000L
                        onAdd(
                            title.trim(),
                            startsAt,
                            endsAt,
                            if (high) 1 else 0,
                            if (isAppointment) "appointment" else "normal",
                            isAppointment,
                            provider.trim(),
                            driver.trim(),
                            prep.trim(),
                        )
                    }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (initial == null) "Save event" else "Save changes",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (valid) ChalkOnPurple else ChalkPurpleText,
                )
            }
        }
    }
}

@Composable
private fun FormField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    keyboard: KeyboardType = KeyboardType.Text,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ChalkPurpleText,
        )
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
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = ChalkInk, textAlign = TextAlign.Center),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboard),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTapTarget)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (checked) ChalkPurple else ChalkPurpleWash),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Text(text = "x", color = ChalkOnPurple, fontWeight = FontWeight.Bold)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = ChalkInk,
        )
    }
}

private fun hhmm(epochMillis: Long): String {
    val t = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalTime()
    return "%02d:%02d".format(t.hour, t.minute)
}

private fun parseTime(text: String): LocalTime? {
    val parts = text.trim().split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return LocalTime.of(h, m)
}
