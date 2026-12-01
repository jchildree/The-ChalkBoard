package org.greensidegaming.chalkboard.ui.randomizer

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import android.content.Context
import org.greensidegaming.chalkboard.ui.components.ChalkTopBar
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.data.cookbook.Cooktime
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleMid
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import kotlinx.coroutines.delay
import kotlin.math.sqrt
import kotlin.random.Random
import org.greensidegaming.chalkboard.ui.theme.ChalkOnPurple

private val cuisineFaces = listOf("Italian", "Mexican", "Thai", "Indian", "American", "Greek")
private val proteinFaces = listOf("Chicken", "Beef", "Pork", "Tofu", "Fish", "Beans")
private val cooktimeFaces = listOf("Quick", "Medium", "Long")

@Composable
fun RandomizerScreen(
    onBack: () -> Unit,
    onViewRecipe: (String) -> Unit,
    onOpenChalky: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: RandomizerViewModel = viewModel(factory = RandomizerViewModel.Factory)
    val state by viewModel.uiState.collectAsState()
    val hasRecipes by viewModel.hasRecipes.collectAsState()
    val pinnedId by viewModel.pinnedId.collectAsState()

    ShakeToSpin(enabled = hasRecipes && !state.spinning && !viewModel.filters.value.pickMode) { viewModel.spinNow() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ChalkTopBar(
            title = "What's for dinner?",
            onBack = onBack,
            onOpenChalky = onOpenChalky,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
        )
        Text(
            text = "Shake your phone or tap Spin.",
            style = MaterialTheme.typography.bodyMedium,
            color = ChalkPurpleText,
        )

        if (!hasRecipes) {
            EmptyPool()
            return@Column
        }

        val filters by viewModel.filters.collectAsState()
        val options by viewModel.options.collectAsState()
        val matches by viewModel.matches.collectAsState()
        val pick = filters.pickMode

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChalkChipButton(text = if (pick) "Spin" else "Spin (on)", onClick = { viewModel.setPickMode(false) }, modifier = Modifier.weight(1f), large = true)
            ChalkChipButton(text = if (pick) "Pick (on)" else "Pick", onClick = { viewModel.setPickMode(true) }, modifier = Modifier.weight(1f), large = true)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SelectReel(
                label = "CUISINE",
                faces = cuisineFaces,
                options = options.cuisines,
                selected = filters.cuisine,
                lockTo = state.result?.cuisine,
                spinning = state.spinning && !pick,
                spinKey = state.result,
                pick = pick,
                onSelect = { viewModel.selectCuisine(it) },
                modifier = Modifier.weight(1f),
            )
            SelectReel(
                label = "PROTEIN",
                faces = proteinFaces,
                options = options.proteins,
                selected = filters.protein,
                lockTo = state.result?.protein,
                spinning = state.spinning && !pick,
                spinKey = state.result,
                pick = pick,
                onSelect = { viewModel.selectProtein(it) },
                modifier = Modifier.weight(1f),
            )
            SelectReel(
                label = "TIME",
                faces = cooktimeFaces,
                options = options.cooktimes.map { cooktimeLabel(it) },
                selected = filters.cooktime?.let { cooktimeLabel(it) },
                lockTo = state.result?.cooktime?.let { cooktimeLabel(it) },
                spinning = state.spinning && !pick,
                spinKey = state.result,
                pick = pick,
                onSelect = { l -> viewModel.selectCooktime(Cooktime.entries.firstOrNull { cooktimeLabel(it) == l }) },
                modifier = Modifier.weight(1f),
            )
        }

        if (pick) {
            Text(
                text = "${matches.size} recipe(s) match. Tap for tonight's dinner, double tap to open.",
                style = MaterialTheme.typography.labelMedium,
                color = ChalkPurpleText,
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(matches, key = { it.id }) { m ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ChalkPurpleWash,
                        border = BorderStroke(1.dp, ChalkBorder),
                        modifier = Modifier.fillMaxWidth().heightIn(min = MinTapTarget).dinnerTaps(
                            onAdd = { viewModel.pinRecipe(m.id) },
                            onOpen = { onViewRecipe(m.id) },
                        ),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(m.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = ChalkInk)
                            Text(
                                text = "${m.minutes} min - ${m.cuisine} - ${m.protein}" + if (m.id == pinnedId) " - pinned for tonight" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = ChalkPurpleText,
                            )
                        }
                    }
                }
            }
        } else {
            SpinButton(enabled = !state.spinning) { viewModel.spinNow() }

            val winner = state.winner
            if (!state.spinning && winner != null) {
                WinnerCard(
                    title = winner.title,
                    minutes = winner.minutes,
                    cuisine = winner.cuisine,
                    protein = winner.protein,
                    pinned = winner.id == pinnedId,
                    onPin = { viewModel.pinWinner() },
                    onOpen = { onViewRecipe(winner.id) },
                )
            }
        }
    }

    LaunchedEffect(state.result, state.spinning) {
        if (state.spinning) {
            delay(1200)
            viewModel.onSpinSettled()
        }
    }
}

@Composable
private fun ShakeToSpin(enabled: Boolean, onShake: () -> Unit) {
    val context = LocalContext.current
    val currentOnShake by rememberUpdatedState(onShake)
    val currentEnabled by rememberUpdatedState(enabled)

    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var lastShakeTs = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val gForce = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
                if (gForce <= SHAKE_THRESHOLD) return
                val now = System.currentTimeMillis()
                if (now - lastShakeTs < SHAKE_DEBOUNCE_MS) return
                lastShakeTs = now
                if (currentEnabled) currentOnShake()
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (accelerometer != null) {
            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }
}

@Composable
private fun SelectReel(
    label: String,
    faces: List<String>,
    options: List<String>,
    selected: String?,
    lockTo: String?,
    spinning: Boolean,
    spinKey: Any?,
    pick: Boolean,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Reel(
            label = label,
            faces = faces,
            lockTo = if (pick) (selected ?: "Any") else (selected ?: lockTo),
            spinning = spinning,
            spinKey = if (pick) selected else spinKey,
            modifier = Modifier.fillMaxWidth().clickable { open = true },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Any") }, onClick = { open = false; onSelect(null) })
            options.forEach { o ->
                DropdownMenuItem(text = { Text(o) }, onClick = { open = false; onSelect(o) })
            }
        }
    }
}

@Composable
private fun Reel(
    label: String,
    faces: List<String>,
    lockTo: String?,
    spinning: Boolean,
    spinKey: Any?,
    modifier: Modifier = Modifier,
) {
    var display by remember { mutableStateOf(lockTo ?: faces.first()) }

    LaunchedEffect(spinKey, spinning, lockTo) {
        if (spinning) {
            repeat(REEL_CYCLES) {
                display = faces[Random.nextInt(faces.size)]
                delay(REEL_TICK_MS)
            }
        }
        if (lockTo != null) display = lockTo
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ChalkPurpleWash,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .heightIn(min = 96.dp)
                .padding(vertical = 14.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                color = ChalkPurpleText,
            )
            Text(
                text = display,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SpinButton(enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTapTarget)
            .clip(RoundedCornerShape(24.dp))
            .background(if (enabled) ChalkPurple else ChalkPurpleMid)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (enabled) "Spin" else "Spinning...",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (enabled) ChalkOnPurple else Color.White,
        )
    }
}

@Composable
private fun WinnerCard(
    title: String,
    minutes: Int,
    cuisine: String,
    protein: String,
    pinned: Boolean,
    onPin: () -> Unit,
    onOpen: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ChalkPurpleWash,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .dinnerTaps(onAdd = { if (!pinned) onPin() }, onOpen = onOpen)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "TONIGHT'S PICK",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                color = ChalkPurpleText,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
            )
            Text(
                text = "$minutes min - $cuisine - $protein",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkPurpleText,
            )
            Text(
                text = if (pinned) {
                    "Pinned as tonight's dinner. Double tap to open."
                } else {
                    "Tap for tonight's dinner. Double tap to open."
                },
                style = MaterialTheme.typography.labelSmall,
                color = ChalkPurple,
            )
        }
    }
}

// Screen readers use double tap to activate, so "Open recipe" is also a named action.
@OptIn(ExperimentalFoundationApi::class)
private fun Modifier.dinnerTaps(onAdd: () -> Unit, onOpen: () -> Unit): Modifier =
    combinedClickable(onClickLabel = "Make tonight's dinner", onClick = onAdd, onDoubleClick = onOpen)
        .semantics { customActions = listOf(CustomAccessibilityAction("Open recipe") { onOpen(); true }) }

@Composable
private fun EmptyPool() {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ChalkPurpleWash,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = "Add some recipes first, then come back to spin for dinner.",
            style = MaterialTheme.typography.bodyMedium,
            color = ChalkPurpleText,
            modifier = Modifier.padding(18.dp),
        )
    }
}

private fun cooktimeLabel(cooktime: Cooktime): String = when (cooktime) {
    Cooktime.QUICK -> "Quick"
    Cooktime.MEDIUM -> "Medium"
    Cooktime.LONG -> "Long"
}

private const val SHAKE_THRESHOLD = 2.4f
private const val SHAKE_DEBOUNCE_MS = 1000L
private const val REEL_CYCLES = 10
private const val REEL_TICK_MS = 90L
