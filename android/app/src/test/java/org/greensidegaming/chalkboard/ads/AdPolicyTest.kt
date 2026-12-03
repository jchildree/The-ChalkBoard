package org.greensidegaming.chalkboard.ads

import org.junit.Assert.assertEquals
import org.junit.Test

class AdPolicyTest {
    @Test
    fun onlyKnownFreeNonKidSeesAds() {
        assertEquals(true, AdPolicy.showAds("free", "inactive", "adult"))
        assertEquals(true, AdPolicy.showAds("free", "inactive", "admin"))
        assertEquals(false, AdPolicy.showAds("plus", "active", "admin"))
        assertEquals(false, AdPolicy.showAds("free", "inactive", "kid"))
        assertEquals(false, AdPolicy.showAds(null, null, "adult"))
        assertEquals(false, AdPolicy.showAds("free", "inactive", null))
        assertEquals(true, AdPolicy.showAds("plus", "inactive", "adult"))
    }

    @Test
    fun popupCaps() {
        val gap = AdPolicy.POPUP_GAP_MS
        assertEquals(false, AdPolicy.popupAllowed(gap, 0, 0, newRecipe = true, firstSession = true))
        assertEquals(false, AdPolicy.popupAllowed(gap - 1, 0, 0, newRecipe = false, firstSession = false))
        assertEquals(true, AdPolicy.popupAllowed(gap, 0, 0, newRecipe = false, firstSession = false))
        assertEquals(true, AdPolicy.popupAllowed(1, 0, 3, newRecipe = true, firstSession = false))
        assertEquals(false, AdPolicy.popupAllowed(gap * 5, 0, AdPolicy.POPUP_DAILY_MAX, newRecipe = true, firstSession = false))
    }

    @Test
    fun appOpenGap() {
        assertEquals(false, AdPolicy.appOpenAllowed(AdPolicy.APP_OPEN_GAP_MS - 1, 0))
        assertEquals(true, AdPolicy.appOpenAllowed(AdPolicy.APP_OPEN_GAP_MS, 0))
    }
}
