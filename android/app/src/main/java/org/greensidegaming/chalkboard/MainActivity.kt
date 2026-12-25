package org.greensidegaming.chalkboard

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.greensidegaming.chalkboard.widget.updateWidgets
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import org.greensidegaming.chalkboard.ui.onboarding.OnboardingScreen
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.ui.AppShell
import org.greensidegaming.chalkboard.ui.auth.AuthNavHost
import org.greensidegaming.chalkboard.ui.auth.AuthViewModel
import org.greensidegaming.chalkboard.ui.theme.Appearance
import org.greensidegaming.chalkboard.ui.theme.ChalkboardTheme

class MainActivity : ComponentActivity() {
    override fun onStop() {
        super.onStop()
        // Home screen widgets show what was just changed here, synced or not.
        CoroutineScope(Dispatchers.IO).launch { updateWidgets(applicationContext) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Health Connect opens the app to ask why it wants health data: show the privacy policy.
        if (intent?.action == "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE" ||
            intent?.action == "android.intent.action.VIEW_PERMISSION_USAGE"
        ) {
            openPrivacyPolicy(this)
            finish()
            return
        }
        org.greensidegaming.chalkboard.ads.Ads.attach(this)
        enableEdgeToEdge()
        setContent {
            val prefs = (application as ChalkboardApp).settingsPrefs
            LaunchedEffect(Unit) { prefs.appearance.collect { Appearance.apply(it) } }
            ChalkboardTheme {
                // System bar icons follow the app's light or dark choice, not the phone's.
                val dark = Appearance.dark
                LaunchedEffect(dark) {
                    val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                Surface(modifier = Modifier.fillMaxSize()) {
                    val authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory)
                    val isLoggedIn by authViewModel.isLoggedIn.collectAsState()

                    val onboardingDone by prefs.onboardingDone.collectAsState(initial = null)
                    val scope = rememberCoroutineScope()
                    LaunchedEffect(isLoggedIn, onboardingDone) {
                        if (isLoggedIn && onboardingDone == true) {
                            org.greensidegaming.chalkboard.ads.Ads.refresh()
                            org.greensidegaming.chalkboard.ads.Ads.start(this@MainActivity)
                            (application as ChalkboardApp).deviceCalendar.refresh()
                        }
                    }
                    // A lapsed or different account drops the Plus theme. Offline keeps it.
                    LaunchedEffect(isLoggedIn) {
                        if (isLoggedIn && prefs.appearance.first().premiumStyle.isNotEmpty()) {
                            val api = (application as ChalkboardApp).api
                            val plan = org.greensidegaming.chalkboard.data.billing.EntitlementRepository(api).getOrNull()
                            if (plan != null && !(plan.plan == "plus" && plan.status == "active")) prefs.setPremiumStyle("")
                        }
                    }
                    if (isLoggedIn) {
                        when (onboardingDone) {
                            null -> Unit
                            false -> OnboardingScreen(onDone = { scope.launch { prefs.setOnboardingDone() } })
                            true -> {
                                val tourPending by prefs.tourPending.collectAsState(initial = null)
                                when (tourPending) {
                                    null -> Unit
                                    else -> {
                                        // A new family means a fresh app shell, so nothing from the last one lingers.
                                        val familyId by (application as ChalkboardApp).tokenStore.householdId.collectAsState(initial = null)
                                        androidx.compose.runtime.key(familyId) {
                                            AppShell(
                                                onLogout = { authViewModel.logout() },
                                                showTour = tourPending == true,
                                                onTourDone = { scope.launch { prefs.setTourDone() } },
                                            )
                                        }
                                    }
                                }
                            }
                        }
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
