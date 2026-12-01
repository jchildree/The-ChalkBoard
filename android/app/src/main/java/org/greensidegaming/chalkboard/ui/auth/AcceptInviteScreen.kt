package org.greensidegaming.chalkboard.ui.auth

import org.greensidegaming.chalkboard.ui.components.ChalkTextButton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.greensidegaming.chalkboard.ui.components.ChalkTextField
import org.greensidegaming.chalkboard.ui.components.PrimaryButton
import org.greensidegaming.chalkboard.ui.components.ScreenScaffold
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget

@Composable
fun AcceptInviteScreen(
    state: AuthUiState,
    prefilledCode: String,
    onAccept: (code: String, email: String, displayName: String, password: String) -> Unit,
    onGoToLogin: () -> Unit,
) {
    var code by remember { mutableStateOf(prefilledCode) }
    var email by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val codeLocked = prefilledCode.isNotBlank()

    ScreenScaffold(title = "The Chalkboard") {
        Text(text = "Join a household", style = MaterialTheme.typography.headlineMedium)

        Spacer(modifier = Modifier.height(24.dp))

        ChalkTextField(
            value = code,
            onValueChange = { code = it; validationError = null },
            label = "Invite code",
            enabled = !codeLocked,
            imeAction = ImeAction.Next,
        )

        Spacer(modifier = Modifier.height(12.dp))

        ChalkTextField(
            value = displayName,
            onValueChange = { displayName = it; validationError = null },
            label = "Your name",
            imeAction = ImeAction.Next,
        )

        Spacer(modifier = Modifier.height(12.dp))

        ChalkTextField(
            value = email,
            onValueChange = { email = it; validationError = null },
            label = "Email (kids: pick a username)",
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Next,
        )

        Spacer(modifier = Modifier.height(12.dp))

        ChalkTextField(
            value = password,
            onValueChange = { password = it; validationError = null },
            label = "Password",
            isPassword = true,
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
        )

        val displayError = validationError ?: state.error
        if (displayError != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = displayError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        PrimaryButton(
            text = "Join household",
            loading = state.loading,
            enabled = !state.loading,
            onClick = {
                when {
                    code.isBlank() -> validationError = "Invite code is required"
                    displayName.isBlank() -> validationError = "Your name is required"
                    email.isBlank() -> validationError = "Email or username is required"
                    password.length < 8 -> validationError = "Password must be at least 8 characters"
                    else -> onAccept(code.trim(), email.trim(), displayName.trim(), password)
                }
            },
        )

        Spacer(modifier = Modifier.height(8.dp))

        ChalkTextButton(
            onClick = onGoToLogin,
            modifier = Modifier.heightIn(min = MinTapTarget),
        ) {
            Text("Back to log in")
        }
    }
}
