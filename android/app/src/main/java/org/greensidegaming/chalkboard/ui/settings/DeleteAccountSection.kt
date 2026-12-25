package org.greensidegaming.chalkboard.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import org.greensidegaming.chalkboard.ui.theme.ChalkError
import kotlinx.coroutines.launch

@Composable
fun DeleteAccountSection() {
    val app = LocalContext.current.applicationContext as ChalkboardApp
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }

    ChalkChipButton(text = "Delete my account", onClick = { asking = true }, large = true, danger = true)

    if (!asking) return
    val close = {
        asking = false
        password = ""
        error = null
    }
    AlertDialog(
        onDismissRequest = { if (!deleting) close() },
        title = { Text("Delete your account?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "This cannot be undone. Your sign-in and step history are deleted; shared family " +
                        "records stay with your family.\n\nIf you are the only admin, the whole family " +
                        "and everything in it is deleted. To keep it, first make another person an " +
                        "admin under Family members.",
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    label = { Text("Your password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
                error?.let { Text(it, color = ChalkError, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !deleting && password.isNotEmpty(),
                onClick = {
                    deleting = true
                    scope.launch {
                        error = app.authRepository.deleteAccount(password)
                        deleting = false
                    }
                },
            ) { Text(if (deleting) "Deleting..." else "Delete", color = ChalkError) }
        },
        dismissButton = { TextButton(enabled = !deleting, onClick = { close() }) { Text("Cancel") } },
    )
}
