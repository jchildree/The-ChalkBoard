package org.greensidegaming.chalkboard.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class Motif { CIRCUIT, HEARTS_AND_CATS, CHALK_DOODLES }

/** A Plus-only look: its own palette, bars, backdrop art, corners and heading font. */
class PremiumTheme(
    val id: String,
    val name: String,
    val dark: Boolean,
    /** Hue rotation applied to the purple artwork so icons match. */
    val artHue: Float,
    val primary: Color,
    val onPrimary: Color,
    val light: Color,
    val mid: Color,
    val deep: Color,
    val wash: Color,
    val text: Color,
    val ink: Color,
    val border: Color,
    val inputBorder: Color,
    val inputBg: Color,
    val surface: Color,
    val page: Color,
    /** Five stops, top to bottom, for the top and bottom bars. */
    val bar: List<Color>,
    val barMuted: Color,
    val indicator: Color,
    val backdrop: List<Color>,
    val motif: Motif,
    val motifColor: Color,
    val shapes: Shapes,
    val headingFont: FontFamily?,
    val headingScale: Float = 1f,
    val headingSpacing: Float = -0.3f,
)

val ChromeTheme = PremiumTheme(
    id = "chrome", name = "Chrome", dark = true, artHue = -70f,
    primary = Color(0xFF3FE3FF), onPrimary = Color(0xFF04151C),
    light = Color(0xFFB8C4D0), mid = Color(0xFF4F7C92), deep = Color(0xFF10394A),
    wash = Color(0xFF232C38), text = Color(0xFF9FEFFF), ink = Color(0xFFEFF6FA),
    border = Color(0xFF4B5B6E), inputBorder = Color(0xFF6B8198), inputBg = Color(0xFF151B23),
    surface = Color(0xFF1C232D), page = Color(0xFF0B0F14),
    bar = listOf(Color(0xFF39414C), Color(0xFF8B98A8), Color(0xFF2C333D), Color(0xFF1B2129), Color(0xFF0A0D11)),
    barMuted = Color(0xFFC9D6E2), indicator = Color(0xFFBDF5FF),
    backdrop = listOf(Color(0xFF151C26), Color(0xFF0B0F14), Color(0xFF05070A)),
    motif = Motif.CIRCUIT, motifColor = Color(0x333FE3FF),
    shapes = Shapes(
        small = CutCornerShape(6.dp),
        medium = CutCornerShape(10.dp),
        large = CutCornerShape(14.dp),
        extraLarge = CutCornerShape(20.dp),
    ),
    headingFont = FontFamily.Monospace, headingScale = 0.95f, headingSpacing = 0.5f,
)

val SweetTheme = PremiumTheme(
    id = "sweet", name = "Sweetheart", dark = false, artHue = 75f,
    primary = Color(0xFFD6206E), onPrimary = Color(0xFFFFFFFF),
    light = Color(0xFFFF8CC0), mid = Color(0xFFE5488E), deep = Color(0xFFB0175C),
    wash = Color(0xFFFFE1EF), text = Color(0xFFA8145A), ink = Color(0xFF5A1238),
    border = Color(0xFFFFB8D6), inputBorder = Color(0xFFFF9DC6), inputBg = Color(0xFFFFF0F7),
    surface = Color(0xFFFFFAFC), page = Color(0xFFFFE9F3),
    bar = listOf(Color(0xFFE5488E), Color(0xFFFF9DC6), Color(0xFFEE5A9C), Color(0xFFDB3480), Color(0xFFB0175C)),
    barMuted = Color(0xFFFFEAF4), indicator = Color(0xFFFFE1EF),
    backdrop = listOf(Color(0xFFFFEFF6), Color(0xFFFFCFE4), Color(0xFFFF9DC6)),
    motif = Motif.HEARTS_AND_CATS, motifColor = Color(0x59D6206E),
    shapes = Shapes(
        small = RoundedCornerShape(18.dp),
        medium = RoundedCornerShape(24.dp),
        large = RoundedCornerShape(30.dp),
        extraLarge = RoundedCornerShape(36.dp),
    ),
    headingFont = CaveatFamily, headingScale = 1.25f,
)

val SlateTheme = PremiumTheme(
    id = "slate", name = "Chalkboard", dark = true, artHue = -120f,
    primary = Color(0xFFF7E27C), onPrimary = Color(0xFF1C2F25),
    light = Color(0xFF9FD8C0), mid = Color(0xFF4F8A70), deep = Color(0xFF1F4D3A),
    wash = Color(0xFF35584A), text = Color(0xFFF7E9A8), ink = Color(0xFFF6F5EC),
    border = Color(0xFF6E9484), inputBorder = Color(0xFF8FB3A3), inputBg = Color(0xFF23392F),
    surface = Color(0xFF2E4A3D), page = Color(0xFF233A30),
    // A wooden chalkboard frame.
    bar = listOf(Color(0xFF8A5A32), Color(0xFFB98552), Color(0xFF8A5A32), Color(0xFF734726), Color(0xFF53311A)),
    barMuted = Color(0xFFFBEFD2), indicator = Color(0xFFF6F3E6),
    backdrop = listOf(Color(0xFF2B463A), Color(0xFF223A2F), Color(0xFF1A2E25)),
    motif = Motif.CHALK_DOODLES, motifColor = Color(0x40F6F5EC),
    shapes = Shapes(
        small = RoundedCornerShape(topStart = 4.dp, topEnd = 12.dp, bottomEnd = 5.dp, bottomStart = 11.dp),
        medium = RoundedCornerShape(topStart = 16.dp, topEnd = 6.dp, bottomEnd = 14.dp, bottomStart = 7.dp),
        large = RoundedCornerShape(topStart = 8.dp, topEnd = 20.dp, bottomEnd = 9.dp, bottomStart = 18.dp),
        extraLarge = RoundedCornerShape(24.dp),
    ),
    headingFont = CaveatFamily, headingScale = 1.3f, headingSpacing = 0f,
)

val PremiumThemes = listOf(ChromeTheme, SweetTheme, SlateTheme)

fun premiumTheme(id: String): PremiumTheme? = PremiumThemes.firstOrNull { it.id == id }

internal fun PremiumTheme.typography(base: Typography): Typography {
    fun TextStyle.heading() = copy(
        fontFamily = headingFont ?: fontFamily,
        fontSize = fontSize * headingScale,
        lineHeight = lineHeight * headingScale,
        letterSpacing = headingSpacing.sp,
    )
    return base.copy(
        headlineMedium = base.headlineMedium.heading(),
        titleLarge = base.titleLarge.heading(),
        titleMedium = base.titleMedium.heading(),
    )
}
