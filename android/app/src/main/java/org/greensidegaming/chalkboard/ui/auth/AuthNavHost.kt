package org.greensidegaming.chalkboard.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import org.greensidegaming.chalkboard.ui.theme.ChalkBackdropBrush
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

@Composable
fun AuthNavHost(
    viewModel: AuthViewModel,
    startDestination: String = "login",
) {
    val navController = rememberNavController()
    val state by viewModel.uiState.collectAsState()

    Box(modifier = Modifier.fillMaxSize().background(ChalkBackdropBrush)) {
    NavHost(navController = navController, startDestination = startDestination) {
        composable("login") {
            LoginScreen(
                state = state,
                onLogin = { email, password -> viewModel.login(email, password) },
                onGoToSignup = {
                    viewModel.clearError()
                    navController.navigate("signup")
                },
                onGoToAcceptInvite = {
                    viewModel.clearError()
                    navController.navigate("acceptInvite")
                },
                onForgotPassword = {
                    viewModel.clearError()
                    navController.navigate("forgotPassword")
                },
                onDevLogin = { viewModel.devLogin() },
            )
        }
        composable("forgotPassword") {
            ForgotPasswordScreen(onBack = { navController.popBackStack() })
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
        composable(
            route = "acceptInvite?code={code}",
            arguments = listOf(
                navArgument("code") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { backStackEntry ->
            val code = backStackEntry.arguments?.getString("code").orEmpty()
            AcceptInviteScreen(
                state = state,
                prefilledCode = code,
                onAccept = { c, email, displayName, password ->
                    viewModel.acceptInvite(c, email, displayName, password)
                },
                onGoToLogin = {
                    viewModel.clearError()
                    if (!navController.popBackStack("login", inclusive = false)) {
                        navController.navigate("login")
                    }
                },
            )
        }
    }
    }
}
