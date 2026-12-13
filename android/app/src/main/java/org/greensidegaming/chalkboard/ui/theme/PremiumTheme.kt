package org.greensidegaming.chalkboard.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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

/** The page behind every screen: the theme's gradient, plus its artwork on a Plus theme. */
fun Modifier.chalkBackdrop(): Modifier {
    val theme = Appearance.premium
    val painted = background(ChalkBackdropBrush)
    return if (theme == null) painted else painted.drawBehind { drawMotif(theme) }
}

// Fixed grid with a repeating offset, so the art stays put between frames.
private fun DrawScope.drawMotif(theme: PremiumTheme) {
    val cell = 96.dp.toPx()
    val unit = 14.dp.toPx()
    val line = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
    var row = 0
    var y = cell / 3
    while (y < size.height) {
        var column = 0
        var x = cell / 3 + if (row % 2 == 0) 0f else cell / 2
        while (x < size.width) {
            val at = Offset(x, y)
            val kind = (row * 2 + column) % 3
            when (theme.motif) {
                Motif.CIRCUIT -> circuit(at, unit, kind, theme.motifColor, line)
                Motif.HEARTS_AND_CATS -> when (kind) {
                    0 -> cat(at, unit, theme.motifColor, line)
                    1 -> heart(at, unit, theme.motifColor, null)
                    else -> heart(at, unit * 0.6f, theme.motifColor, line)
                }
                Motif.CHALK_DOODLES -> when (kind) {
                    0 -> star(at, unit, theme.motifColor, line)
                    1 -> swirl(at, unit, theme.motifColor, line)
                    else -> cross(at, unit * 0.6f, theme.motifColor, line)
                }
            }
            x += cell
            column++
        }
        y += cell * 0.75f
        row++
    }
}

private fun DrawScope.circuit(at: Offset, u: Float, kind: Int, color: Color, line: Stroke) {
    val turn = if (kind == 1) -u else u
    val corner = Offset(at.x + u * 1.5f, at.y)
    val end = Offset(corner.x + u, corner.y + turn)
    drawLine(color, at, corner, line.width)
    drawLine(color, corner, end, line.width)
    drawCircle(color, u * 0.18f, at)
    drawCircle(color, u * 0.28f, end, style = line)
}

private fun DrawScope.heart(at: Offset, u: Float, color: Color, line: Stroke?) {
    val path = Path().apply {
        moveTo(at.x, at.y + u)
        cubicTo(at.x - u * 1.6f, at.y - u * 0.1f, at.x - u * 0.6f, at.y - u * 1.3f, at.x, at.y - u * 0.35f)
        cubicTo(at.x + u * 0.6f, at.y - u * 1.3f, at.x + u * 1.6f, at.y - u * 0.1f, at.x, at.y + u)
        close()
    }
    if (line == null) drawPath(path, color) else drawPath(path, color, style = line)
}

private fun DrawScope.cat(at: Offset, u: Float, color: Color, line: Stroke) {
    drawCircle(color, u, at, style = line)
    for (side in listOf(-1f, 1f)) {
        val ear = Path().apply {
            moveTo(at.x + side * u * 0.95f, at.y - u * 0.3f)
            lineTo(at.x + side * u * 0.85f, at.y - u * 1.35f)
            lineTo(at.x + side * u * 0.25f, at.y - u * 0.95f)
        }
        drawPath(ear, color, style = line)
        drawCircle(color, u * 0.12f, Offset(at.x + side * u * 0.35f, at.y - u * 0.15f))
        for (tilt in listOf(0f, 0.35f)) {
            drawLine(
                color,
                Offset(at.x + side * u * 0.45f, at.y + u * (0.25f + tilt * 0.4f)),
                Offset(at.x + side * u * 1.4f, at.y + u * (0.05f + tilt)),
                line.width,
            )
        }
    }
    drawCircle(color, u * 0.1f, Offset(at.x, at.y + u * 0.2f))
}

private fun DrawScope.star(at: Offset, u: Float, color: Color, line: Stroke) {
    val path = Path().apply {
        moveTo(at.x, at.y - u)
        lineTo(at.x + u * 0.6f, at.y + u * 0.8f)
        lineTo(at.x - u * 0.95f, at.y - u * 0.3f)
        lineTo(at.x + u * 0.95f, at.y - u * 0.3f)
        lineTo(at.x - u * 0.6f, at.y + u * 0.8f)
        close()
    }
    drawPath(path, color, style = line)
}

private fun DrawScope.swirl(at: Offset, u: Float, color: Color, line: Stroke) {
    for (i in 1..3) {
        val r = u * i / 3f
        val bounds = Rect(at, r)
        drawArc(color, i * 140f, 250f, false, bounds.topLeft, bounds.size, style = line)
    }
}

private fun DrawScope.cross(at: Offset, u: Float, color: Color, line: Stroke) {
    drawLine(color, Offset(at.x - u, at.y - u), Offset(at.x + u, at.y + u), line.width)
    drawLine(color, Offset(at.x - u, at.y + u), Offset(at.x + u, at.y - u), line.width)
}
