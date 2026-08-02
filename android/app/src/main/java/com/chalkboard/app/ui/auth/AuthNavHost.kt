package com.chalkboard.app.ui.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

@Composable
fun AuthNavHost(
    viewModel: AuthViewModel,
) {
    val navController = rememberNavController()
    val state by viewModel.uiState.collectAsState()

    NavHost(navController = navController, startDestination = "login") {
        composable("login") {
            LoginScreen(
                state = state,
                onLogin = { email, password -> viewModel.login(email, password) },
                onGoToSignup = {
                    viewModel.clearError()
                    navController.navigate("signup")
                },
            )
        }
        composable("signup") {
            SignupScreen(
                state = state,
                onSignup = { householdName, email, displayName, password ->
                    viewModel.signup(householdName, email, displayName, password)
                },
                onGoToLogin = {
                    viewModel.clearError()
                    navController.popBackStack()
                },
            )
        }
    }
}
