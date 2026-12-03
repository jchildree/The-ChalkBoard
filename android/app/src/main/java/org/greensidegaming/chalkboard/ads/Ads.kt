package org.greensidegaming.chalkboard.ads

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import org.greensidegaming.chalkboard.BuildConfig
import org.greensidegaming.chalkboard.ChalkboardApp
import java.lang.ref.WeakReference
import java.time.LocalDate

/**
 * Ads for free households. Nothing loads until the plan and role are known and consent allows it,
 * so Plus families, kids and anyone whose plan could not be read never see one.
 */
object Ads {
    private lateinit var app: ChalkboardApp
    private val prefs by lazy { app.getSharedPreferences("ads", Context.MODE_PRIVATE) }
    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private var activity: WeakReference<Activity>? = null
    private var interstitial: InterstitialAd? = null
    private var appOpenTried = false
    private var firstSession = false

    fun init(app: ChalkboardApp) {
        this.app = app
        val sessions = prefs.getInt("sessions", 0) + 1
        prefs.edit().putInt("sessions", sessions).apply()
        firstSession = sessions == 1
    }

    fun attach(activity: Activity) {
        this.activity = WeakReference(activity)
    }

    /** Re-reads the plan and role: after sign-in, and after a purchase. */
    suspend fun refresh() {
        val ent = app.entitlementRepository.getOrNull()
        _enabled.value = AdPolicy.showAds(ent?.plan, ent?.status, app.authRepository.role.first())
        if (!_enabled.value) interstitial = null
    }

    /** Consent form where the law needs one, then the SDK, then the launch ad. */
    fun start(activity: Activity) {
        if (!_enabled.value) return
        val consent = UserMessagingPlatform.getConsentInformation(activity)
        consent.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            { UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { initSdk(consent) } },
            { initSdk(consent) },
        )
    }

    fun privacyOptionsRequired(activity: Activity): Boolean =
        UserMessagingPlatform.getConsentInformation(activity).privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) = UserMessagingPlatform.showPrivacyOptionsForm(activity) {}

    private fun initSdk(consent: ConsentInformation) {
        if (_ready.value || !consent.canRequestAds()) return
        MobileAds.initialize(app) {}
        _ready.value = true
        showAppOpen()
        preloadInterstitial()
    }

    // Cold start only: once per process, and at most every 4 hours.
    private fun showAppOpen() {
        if (appOpenTried) return
        appOpenTried = true
        if (!AdPolicy.appOpenAllowed(System.currentTimeMillis(), prefs.getLong("appOpenAt", 0))) return
        val started = SystemClock.elapsedRealtime()
        AppOpenAd.load(app, BuildConfig.AD_APP_OPEN, AdRequest.Builder().build(), object : AppOpenAd.AppOpenAdLoadCallback() {
            override fun onAdLoaded(ad: AppOpenAd) {
                val act = activity?.get() ?: return
                if (!_enabled.value || SystemClock.elapsedRealtime() - started > AdPolicy.APP_OPEN_WAIT_MS) return
                prefs.edit().putLong("appOpenAt", System.currentTimeMillis()).apply()
                ad.show(act)
            }

            override fun onAdFailedToLoad(error: LoadAdError) = Unit
        })
    }

    private fun preloadInterstitial() {
        if (!_ready.value || !_enabled.value || interstitial != null) return
        InterstitialAd.load(app, BuildConfig.AD_INTERSTITIAL, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) {
                interstitial = ad
            }

            override fun onAdFailedToLoad(error: LoadAdError) = Unit
        })
    }

    /** Call once a person's own addition has saved. Never from sync, imports or seed data. */
    fun afterUserAdd(newRecipe: Boolean = false) {
        if (!_ready.value || !_enabled.value) return
        val now = System.currentTimeMillis()
        val day = LocalDate.now().toString()
        val today = if (prefs.getString("popupDay", "") == day) prefs.getInt("popupCount", 0) else 0
        if (!AdPolicy.popupAllowed(now, prefs.getLong("popupAt", 0), today, newRecipe, firstSession)) return
        val ad = interstitial ?: return preloadInterstitial()
        val act = activity?.get() ?: return
        interstitial = null
        prefs.edit().putLong("popupAt", now).putString("popupDay", day).putInt("popupCount", today + 1).apply()
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = preloadInterstitial()
        }
        ad.show(act)
    }
}
