package com.chalkboard.app.ui.randomizer

import android.content.Context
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
import com.chalkboard.app.data.cookbook.Cooktime
import com.chalkboard.app.ui.theme.ChalkBorder
import com.chalkboard.app.ui.theme.ChalkInk
import com.chalkboard.app.ui.theme.ChalkPurple
import com.chalkboard.app.ui.theme.ChalkPurpleMid
import com.chalkboard.app.ui.theme.ChalkPurpleText
import com.chalkboard.app.ui.theme.ChalkPurpleWash
import com.chalkboard.app.ui.theme.MinTapTarget
import kotlinx.coroutines.delay
import kotlin.math.sqrt
import kotlin.random.Random

private val cuisineFaces = listOf("Italian", "Mexican", "Thai", "Indian", "American", "Greek")
private val proteinFaces = listOf("Chicken", "Beef", "Pork", "Tofu", "Fish", "Beans")
private val cooktimeFaces = listOf("Quick", "Medium", "Long")

@Composable
fun RandomizerScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: RandomizerViewModel = viewModel(factory = RandomizerViewModel.Factory)
    val state by viewModel.uiState.collectAsState()
    val hasRecipes by viewModel.hasRecipes.collectAsState()
    val pinnedId by viewModel.pinnedId.collectAsState()

    ShakeToSpin(enabled = hasRecipes && !state.spinning) { viewModel.spinNow() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "< Back",
            style = MaterialTheme.typography.labelLarge,
            color = ChalkPurple,
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clickable(onClick = onBack)
                .padding(vertical = 12.dp),
        )

        Text(
            text = "What's for dinner?",
            style = MaterialTheme.typography.headlineSmall,
            color = ChalkInk,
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Reel(
                label = "CUISINE",
                faces = cuisineFaces,
                lockTo = state.result?.cuisine,
                spinning = state.spinning,
                spinKey = state.result,
                modifier = Modifier.weight(1f),
            )
            Reel(
                label = "PROTEIN",
                faces = proteinFaces,
                lockTo = state.result?.protein,
                spinning = state.spinning,
                spinKey = state.result,
                modifier = Modifier.weight(1f),
            )
            Reel(
                label = "TIME",
                faces = cooktimeFaces,
                lockTo = state.result?.cooktime?.let { cooktimeLabel(it) },
                spinning = state.spinning,
                spinKey = state.result,
                modifier = Modifier.weight(1f),
            )
        }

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
            )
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
private fun Reel(
    label: String,
    faces: List<String>,
    lockTo: String?,
    spinning: Boolean,
    spinKey: Any?,
    modifier: Modifier = Modifier,
) {
    var display by remember { mutableStateOf(lockTo ?: faces.first()) }

    LaunchedEffect(spinKey, spinning) {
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
            color = Color.White,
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
                .clickable(enabled = !pinned, onClick = onPin)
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
                text = if (pinned) "Pinned as tonight's dinner" else "Tap to make tonight's dinner",
                style = MaterialTheme.typography.labelSmall,
                color = ChalkPurple,
            )
        }
    }
}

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
