package org.greensidegaming.chalkboard.ui.theme

import org.greensidegaming.chalkboard.data.settings.AppearanceSettings
import org.greensidegaming.chalkboard.data.settings.THEME_LIGHT
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PremiumThemeTest {
    @After
    fun tearDown() = Appearance.apply(AppearanceSettings())

    @Test
    fun aPlusThemeOverridesColorAndLightChoice() {
        Appearance.apply(AppearanceSettings(hueShift = -40, themeMode = THEME_LIGHT, premiumStyle = "chrome"))
        assertTrue(Appearance.isDark(systemDark = false))
        assertEquals(ChromeTheme.artHue, Appearance.hueShift)

        Appearance.apply(AppearanceSettings(hueShift = -40, themeMode = THEME_LIGHT))
        assertFalse(Appearance.isDark(systemDark = true))
        assertEquals(-40f, Appearance.hueShift)
    }
}
