package org.greensidegaming.chalkboard.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.data.health.HealthConnectSource
import org.greensidegaming.chalkboard.ui.components.PrimaryButton
import org.greensidegaming.chalkboard.ui.components.ScreenScaffold
import org.greensidegaming.chalkboard.ui.components.SecondaryButton
import org.greensidegaming.chalkboard.ui.pantry.PantryViewModel
import org.greensidegaming.chalkboard.ui.pantry.StaplesDialog
import org.greensidegaming.chalkboard.ui.pantry.missingStaples

private enum class Step(val title: String, val body: String, val allow: String) {
    NOTIFICATIONS("Stay in the loop", "Chalkboard sends cooking timers and reminders. We only notify you about things you set up.", "Allow notifications"),
    LOCATION("Track your walks", "Location is used only while you record a walk, to measure the distance. It is never shared.", "Allow location"),
    HEALTH("Count your steps", "Connect Health Connect to show today's steps and active minutes on the Health tab.", "Connect Health Connect"),
    CALENDAR("Bring in your calendar", "Chalkboard can show the events from the calendar on this phone, such as Google Calendar, next to your family's events.", "Allow calendar access"),
    PANTRY("Stock your pantry", "Tick the basics you already have so recipes can show what you are missing.", "Add the basics"),
}

/** First-run setup: asks for each permission once, with a reason, and lets the person skip any of them. */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val health = remember { HealthConnectSource(context) }
    val steps = remember {
        Step.entries.filter {
            when (it) {
                Step.NOTIFICATIONS -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                Step.HEALTH -> health.isAvailable()
                else -> true
            }
        }
    }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val next = { if (index + 1 >= steps.size) onDone() else index += 1 }
    val step = steps[index]

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { next() }
    val healthLauncher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { next() }

    val pantry: PantryViewModel = viewModel(factory = PantryViewModel.Factory)
    val owned by pantry.items.collectAsState()
    var showStaples by rememberSaveable { mutableStateOf(false) }
    if (showStaples) {
        StaplesDialog(
            staples = missingStaples(owned.map { it.name }),
            onDismiss = { showStaples = false },
            onAdd = { pantry.addStaples(it); showStaples = false; next() },
        )
    }

    ScreenScaffold(title = null) {
        Text("Step ${index + 1} of ${steps.size}", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(16.dp))
        Text(step.title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text(step.body, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(32.dp))
        PrimaryButton(text = step.allow, onClick = {
            when (step) {
                Step.NOTIFICATIONS -> permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                Step.LOCATION -> permissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                )
                Step.HEALTH -> healthLauncher.launch(health.permissions)
                Step.CALENDAR -> permissionLauncher.launch(arrayOf(Manifest.permission.READ_CALENDAR))
                Step.PANTRY -> showStaples = true
            }
        })
        Spacer(Modifier.height(8.dp))
        SecondaryButton(text = "Skip for now", onClick = next)
    }
}
