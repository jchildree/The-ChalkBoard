package org.greensidegaming.chalkboard.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.remote.HouseholdDto
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import org.greensidegaming.chalkboard.ui.theme.ChalkError

/** Lists every family this login belongs to, switches between them, and joins another with a code. */
@Composable
fun FamiliesSection() {
    val app = LocalContext.current.applicationContext as ChalkboardApp
    val scope = rememberCoroutineScope()
    var families by remember { mutableStateOf<List<HouseholdDto>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var joining by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { families = app.authRepository.households() }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val current = families.firstOrNull { it.current }
        if (current != null) {
            Text(text = "Your family: ${current.name}", style = MaterialTheme.typography.bodyLarge)
            if (current.role == "admin") {
                ChalkChipButton(text = "Rename family", onClick = { newName = current.name; renaming = true }, large = true)
            }
        }
        if (families.size > 1) {
            families.forEach { f ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (f.current) "${f.name} (current)" else f.name,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (!f.current) {
                        ChalkChipButton(
                            text = if (busy) "Switching..." else "Switch",
                            enabled = !busy,
                            compact = true,
                            onClick = {
                                busy = true
                                scope.launch {
                                    error = app.authRepository.switchFamily(f.householdId)
                                    busy = false
                                }
                            },
                        )
                    }
                }
            }
        } else {
            Text(
                text = "Already have an account? Join another family with an invite code and switch between families here.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        error?.let { Text(it, color = ChalkError, style = MaterialTheme.typography.bodyMedium) }
        ChalkChipButton(text = "Join another family", onClick = { joining = true }, large = true)
    }

    if (renaming) {
        AlertDialog(
            onDismissRequest = { if (!busy) { renaming = false; error = null } },
            title = { Text("Rename family") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it; error = null },
                        label = { Text("Family name") },
                        singleLine = true,
                    )
                    error?.let { Text(it, color = ChalkError, style = MaterialTheme.typography.bodyMedium) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && newName.isNotBlank(),
                    onClick = {
                        busy = true
                        scope.launch {
                            val result = app.authRepository.renameFamily(newName)
                            busy = false
                            if (result == null) {
                                renaming = false
                                families = app.authRepository.households()
                            } else {
                                error = result
                            }
                        }
                    },
                ) { Text(if (busy) "Saving..." else "Save") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { renaming = false; error = null }) { Text("Cancel") } },
        )
    }

    if (!joining) return
    val close = {
        joining = false
        code = ""
        error = null
    }
    AlertDialog(
        onDismissRequest = { if (!busy) close() },
        title = { Text("Join another family") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Ask a family admin for an invite code. You keep your own sign-in and can switch back any time.")
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it; error = null },
                    label = { Text("Invite code") },
                    singleLine = true,
                )
                error?.let { Text(it, color = ChalkError, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && code.isNotBlank(),
                onClick = {
                    busy = true
                    scope.launch {
                        val result = app.authRepository.joinFamily(code)
                        busy = false
                        if (result == null) close() else error = result
                    }
                },
            ) { Text(if (busy) "Joining..." else "Join") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = { close() }) { Text("Cancel") } },
    )
}
