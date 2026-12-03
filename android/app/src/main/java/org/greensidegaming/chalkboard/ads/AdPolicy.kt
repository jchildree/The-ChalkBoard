package org.greensidegaming.chalkboard.ads

/** When ads may show. Pure rules, so they can be tested without the SDK. */
object AdPolicy {
    const val POPUP_GAP_MS = 10 * 60_000L
    const val POPUP_DAILY_MAX = 10
    const val APP_OPEN_GAP_MS = 4 * 60 * 60_000L
    const val APP_OPEN_WAIT_MS = 3_000L

    /** Only a known free plan and a known non-kid member see ads; anything unknown means none. */
    fun showAds(plan: String?, status: String?, role: String?): Boolean =
        plan != null && !(plan == "plus" && status == "active") && role != null && role != "kid"

    /** A new recipe may show the popup at once; other additions wait out the gap. */
    fun popupAllowed(now: Long, lastShown: Long, shownToday: Int, newRecipe: Boolean, firstSession: Boolean): Boolean =
        !firstSession && shownToday < POPUP_DAILY_MAX && (newRecipe || now - lastShown >= POPUP_GAP_MS)

    fun appOpenAllowed(now: Long, lastShown: Long): Boolean = now - lastShown >= APP_OPEN_GAP_MS
}
