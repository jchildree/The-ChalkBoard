package org.greensidegaming.chalkboard.ui.auth

import androidx.compose.ui.platform.LocalContext
import org.greensidegaming.chalkboard.openPrivacyPolicy
import org.greensidegaming.chalkboard.ui.components.SecondaryButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import org.greensidegaming.chalkboard.R
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.greensidegaming.chalkboard.BuildConfig
import org.greensidegaming.chalkboard.ui.components.ChalkTextField
import org.greensidegaming.chalkboard.ui.components.PrimaryButton
import org.greensidegaming.chalkboard.ui.components.ScreenScaffold
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget

@Composable
fun LoginScreen(
    state: AuthUiState,
    onLogin: (email: String, password: String) -> Unit,
    onGoToSignup: () -> Unit,
    onGoToAcceptInvite: () -> Unit,
    onForgotPassword: () -> Unit = {},
    onDevLogin: () -> Unit = {},
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    ScreenScaffold(title = "The Chalkboard") {
        Image(
            painter = painterResource(R.drawable.chalky_login),
            contentDescription = "Chalky waving a piece of chalk",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp)),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(text = "Welcome back", style = MaterialTheme.typography.headlineMedium)

        Spacer(modifier = Modifier.height(16.dp))

        ChalkTextField(
            value = email,
            onValueChange = { email = it; validationError = null },
            label = "Email or username",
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

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            LinkText("Have an invite code?", onGoToAcceptInvite)
            LinkText("Forgot password?", onForgotPassword)
        }

        Spacer(modifier = Modifier.height(8.dp))

        PrimaryButton(
            text = "Log in",
            loading = state.loading,
            enabled = !state.loading,
            onClick = {
                when {
                    email.isBlank() -> validationError = "Email is required"
                    password.length < 8 -> validationError = "Password must be at least 8 characters"
                    else -> onLogin(email.trim(), password)
                }
            },
        )

        Spacer(modifier = Modifier.height(20.dp))

        SecondaryButton(text = "Create an account", onClick = onGoToSignup)

        Spacer(modifier = Modifier.height(4.dp))

        val context = LocalContext.current
        LinkText("Privacy policy", { openPrivacyPolicy(context) }, muted = true)

        if (BuildConfig.DEBUG) {
            LinkText("Dev admin login", onDevLogin, muted = true)
        }
    }
}

@Composable
private fun LinkText(text: String, onClick: () -> Unit, muted: Boolean = false) {
    Box(
        modifier = Modifier
            .heightIn(min = MinTapTarget)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
        )
    }
}
