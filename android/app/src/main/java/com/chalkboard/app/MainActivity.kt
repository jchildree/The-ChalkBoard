package com.chalkboard.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chalkboard.app.ui.auth.AuthNavHost
import com.chalkboard.app.ui.auth.AuthViewModel
import com.chalkboard.app.ui.theme.ChalkboardTheme
import com.chalkboard.app.ui.theme.MinTapTarget

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ChalkboardTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
                    val isLoggedIn by authViewModel.isLoggedIn.collectAsState()

                    if (isLoggedIn) {
                        HomePlaceholder(onLogout = { authViewModel.logout() })
                    } else {
                        AuthNavHost(
                            viewModel = authViewModel,
                            startDestination = inviteStartDestination(intent),
                        )
                    }
                }
            }
        }
    }
}

private fun inviteStartDestination(intent: Intent?): String {
    val data = intent?.data ?: return "login"
    if (data.scheme != "chalkboard" || data.host != "invite") return "login"
    val code = data.getQueryParameter("code").orEmpty()
    return "acceptInvite?code=${Uri.encode(code)}"
}

@Composable
private fun HomePlaceholder(onLogout: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "You're in.",
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onLogout,
            modifier = Modifier.heightIn(min = MinTapTarget),
        ) {
            Text("Log out")
        }
    }
}
