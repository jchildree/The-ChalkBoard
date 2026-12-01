package org.greensidegaming.chalkboard.ui.auth

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.ui.components.ChalkTextButton
import org.greensidegaming.chalkboard.ui.components.ChalkTextField
import org.greensidegaming.chalkboard.ui.components.PrimaryButton
import org.greensidegaming.chalkboard.ui.components.ScreenScaffold
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import kotlinx.coroutines.launch

private enum class ResetStep { EMAIL, CODE, DONE }

@Composable
fun ForgotPasswordScreen(onBack: () -> Unit) {
    val repository = (LocalContext.current.applicationContext as ChalkboardApp).authRepository
    val scope = rememberCoroutineScope()
    // Saved so switching to the mail app for the code does not lose the screen.
    var step by rememberSaveable { mutableStateOf(ResetStep.EMAIL) }
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun run(next: ResetStep, call: suspend () -> String?) {
        busy = true
        message = null
        scope.launch {
            message = call()
            if (message == null) step = next
            busy = false
        }
    }

    ScreenScaffold(title = "Forgot password") {
        when (step) {
            ResetStep.EMAIL -> {
                Text("Enter your email and we will send a 6-digit code.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Signing in with a username? Ask a family admin to set a new password under Family members.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(16.dp))
                ChalkTextField(value = email, onValueChange = { email = it }, label = "Email", keyboardType = KeyboardType.Email)
                Spacer(Modifier.height(16.dp))
                PrimaryButton(
                    text = "Send code",
                    loading = busy,
                    enabled = !busy && "@" in email,
                    onClick = { run(ResetStep.CODE) { repository.requestResetCode(email.trim()) } },
                )
            }
            ResetStep.CODE -> {
                Text(
                    "If ${email.trim()} has an account, a code is on its way. It works for 15 minutes.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(16.dp))
                ChalkTextField(
                    value = code,
                    onValueChange = { value -> code = value.filter { it.isDigit() }.take(6) },
                    label = "6-digit code",
                    keyboardType = KeyboardType.Number,
                )
                Spacer(Modifier.height(12.dp))
                ChalkTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = "New password (8 or more characters)",
                    isPassword = true,
                    keyboardType = KeyboardType.Password,
                )
                Spacer(Modifier.height(16.dp))
                PrimaryButton(
                    text = "Set new password",
                    loading = busy,
                    enabled = !busy && code.length == 6 && password.length >= 8,
                    onClick = { run(ResetStep.DONE) { repository.resetPassword(email.trim(), code, password) } },
                )
                ChalkTextButton(onClick = { step = ResetStep.EMAIL }, modifier = Modifier.heightIn(min = MinTapTarget)) {
                    Text("Send another code")
                }
            }
            ResetStep.DONE -> Text("Your password is changed. Log in with the new one.", style = MaterialTheme.typography.bodyLarge)
        }
        message?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(16.dp))
        ChalkTextButton(onClick = onBack, modifier = Modifier.heightIn(min = MinTapTarget)) { Text("Back to log in") }
    }
}
