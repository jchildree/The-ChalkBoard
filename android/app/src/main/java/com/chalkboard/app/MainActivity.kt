package com.chalkboard.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chalkboard.app.ui.auth.AuthNavHost
import com.chalkboard.app.ui.auth.AuthViewModel
import com.chalkboard.app.ui.home.HomeScreen
import com.chalkboard.app.ui.theme.ChalkboardTheme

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
                        HomeScreen(onLogout = { authViewModel.logout() })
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
