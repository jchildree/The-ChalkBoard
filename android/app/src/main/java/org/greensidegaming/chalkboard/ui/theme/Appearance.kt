package org.greensidegaming.chalkboard.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import org.greensidegaming.chalkboard.data.settings.AppearanceSettings
import org.greensidegaming.chalkboard.data.settings.THEME_DARK
import org.greensidegaming.chalkboard.data.settings.THEME_LIGHT
import org.greensidegaming.chalkboard.data.settings.THEME_SYSTEM
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// User-chosen look, held as Compose snapshot state. The Chalk* color tokens read it through
// getters, so changing a value here recolors every screen that uses them with no call-site edits.
object Appearance {
    var hueShift by mutableFloatStateOf(0f)
    var textScale by mutableFloatStateOf(1f)
    var highContrast by mutableStateOf(false)
    var largeTargets by mutableStateOf(false)
    var themeMode by mutableStateOf(THEME_SYSTEM)
    var dark by mutableStateOf(false)
    /** The active Plus theme, or null for the classic look. It overrides color and light or dark. */
    var premium by mutableStateOf<PremiumTheme?>(null)

    fun isDark(systemDark: Boolean): Boolean = premium?.dark ?: when (themeMode) {
        THEME_DARK -> true
        THEME_LIGHT -> false
        else -> systemDark
    }

    fun apply(s: AppearanceSettings) {
        premium = premiumTheme(s.premiumStyle)
        hueShift = premium?.artHue ?: s.hueShift.toFloat()
        textScale = s.textScale
        highContrast = s.highContrast
        largeTargets = s.largeTargets
        themeMode = s.themeMode
    }
}

// Main-color choices, expressed as a hue rotation of the original purple (hue ~259).
data class AccentOption(val name: String, val shift: Int)

val AccentOptions = listOf(
    AccentOption("Purple", 0),
    AccentOption("Blue", -40),
    AccentOption("Teal", -85),
    AccentOption("Green", -125),
    AccentOption("Rose", 75),
)

// Rotates hue and keeps saturation, value and alpha, so a recolored palette keeps its contrast.
fun shiftHue(c: Color, degrees: Float): Color {
    if (degrees == 0f) return c
    val r = c.red
    val g = c.green
    val b = c.blue
    val mx = max(r, max(g, b))
    val mn = min(r, min(g, b))
    val d = mx - mn
    if (d == 0f) return c
    val h = when (mx) {
        r -> ((g - b) / d) % 6f
        g -> (b - r) / d + 2f
        else -> (r - g) / d + 4f
    } * 60f
    val nh = (((h + degrees) % 360f) + 360f) % 360f
    val s = d / mx
    val x = mx * s * (1f - abs((nh / 60f) % 2f - 1f))
    val m = mx - mx * s
    val c1 = mx * s
    val (rr, gg, bb) = when {
        nh < 60f -> Triple(c1, x, 0f)
        nh < 120f -> Triple(x, c1, 0f)
        nh < 180f -> Triple(0f, c1, x)
        nh < 240f -> Triple(0f, x, c1)
        nh < 300f -> Triple(x, 0f, c1)
        else -> Triple(c1, 0f, x)
    }
    return Color(rr + m, gg + m, bb + m, c.alpha)
}

internal fun tint(argb: Long): Color = shiftHue(Color(argb), Appearance.hueShift)
