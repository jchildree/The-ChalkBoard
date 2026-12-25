package org.greensidegaming.chalkboard.ui.theme

import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** The page behind every screen: the theme's gradient, plus its artwork on a Plus theme. */
@Composable
fun ChalkBackdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.background(ChalkBackdropBrush)) {
        Appearance.premium?.let { MotifLayer(it, Modifier.matchParentSize()) }
        content()
    }
}

internal data class Piece(val x: Float, val y: Float, val scale: Float, val turn: Float, val kind: Int, val phase: Float)

/**
 * Art thrown at the page: one piece per cell, pushed anywhere inside it, at a random size and tilt.
 * Seeded and row by row, so it stays put between frames and when the page grows taller.
 */
internal fun toss(
    width: Float,
    height: Float,
    cell: Float,
    kinds: Int,
    minScale: Float,
    maxScale: Float,
    seed: Int = 7,
): List<Piece> {
    val random = Random(seed)
    val pieces = mutableListOf<Piece>()
    var row = 0
    while (row * cell < height) {
        var column = 0
        while (column * cell < width) {
            val keep = random.nextFloat() > 0.12f
            val piece = Piece(
                x = (column + random.nextFloat() - 0.1f) * cell,
                y = (row + random.nextFloat() - 0.1f) * cell,
                // Even odds of small and large, not mostly large.
                scale = minScale * (maxScale / minScale).pow(random.nextFloat()),
                turn = random.nextFloat() * 70f - 35f,
                kind = random.nextInt(kinds),
                phase = random.nextFloat(),
            )
            if (keep) pieces += piece
            column++
        }
        row++
    }
    return pieces
}

@Composable
private fun MotifLayer(theme: PremiumTheme, modifier: Modifier) {
    val seconds = remember { mutableFloatStateOf(0f) }
    if (theme.motif == Motif.HEARTS_AND_CATS) {
        LaunchedEffect(Unit) {
            // "Remove animations" in the phone's settings holds the art still.
            if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
            var last = 0L
            while (true) {
                withFrameMillis {
                    // 30 frames a second is plenty for a wiggle and easier on the battery.
                    if (it - last >= 33) {
                        last = it
                        seconds.floatValue = (it % 600_000) / 1000f
                    }
                }
            }
        }
    }
    // Its own layer, so a moving backdrop does not redraw the screen on top of it.
    Spacer(
        modifier.clipToBounds().graphicsLayer {}.drawWithCache {
            when (theme.motif) {
                Motif.CIRCUIT -> {
                    val pieces = toss(size.width, size.height, 104.dp.toPx(), 4, 0.5f, 2f)
                    onDrawBehind { pieces.forEach { hardware(it, 14.dp.toPx(), theme.motifColor) } }
                }
                Motif.HEARTS_AND_CATS -> {
                    val pieces = toss(size.width, size.height, 150.dp.toPx(), 3, 0.65f, 1.6f)
                    onDrawBehind { pieces.forEach { sweet(it, 30.dp.toPx(), theme.motifColor, seconds.floatValue) } }
                }
                Motif.CHALK_DOODLES -> {
                    val chalk = chalkboard(size, 1.dp.toPx())
                    val color = theme.motifColor
                    onDrawBehind {
                        // One path, stroked twice with a sideways wipe, so it never beads up on itself.
                        val wipe = Stroke(13.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        drawPath(chalk.ghost, color.copy(alpha = 0.05f), style = wipe)
                        translate(left = 10.dp.toPx()) { drawPath(chalk.ghost, color.copy(alpha = 0.03f), style = wipe) }
                        chalk.soft.lines(this, color.copy(alpha = 0.16f), 3.6.dp.toPx())
                        chalk.core.lines(this, color.copy(alpha = 0.36f), 1.7.dp.toPx())
                        drawPoints(chalk.dust, PointMode.Points, color.copy(alpha = 0.28f), 1.3.dp.toPx(), StrokeCap.Round)
                    }
                }
            }
        },
    )
}

private fun List<Offset>.lines(scope: DrawScope, color: Color, width: Float) =
    scope.drawPoints(this, PointMode.Lines, color, width, StrokeCap.Round)

// --- Chrome: circuit traces, hex nuts, gears and bolt heads ---

private fun DrawScope.hardware(piece: Piece, unit: Float, color: Color) {
    val u = unit * piece.scale
    val at = Offset(piece.x, piece.y)
    val line = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
    val shine = color.copy(alpha = 0.6f)
    val glint = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
    withTransform({ rotate(piece.turn * 2, at) }) {
        when (piece.kind) {
            0 -> {
                val corner = Offset(at.x + u * 1.5f, at.y)
                val end = Offset(corner.x + u, corner.y + u)
                drawLine(color, at, corner, line.width)
                drawLine(color, corner, end, line.width)
                drawCircle(color, u * 0.18f, at)
                drawCircle(color, u * 0.28f, end, style = line)
            }
            1 -> {
                val nut = ring(at, 6) { u }
                drawPath(nut, color.copy(alpha = 0.06f))
                drawPath(nut, color, style = line)
                drawCircle(color, u * 0.45f, at, style = line)
                drawArc(shine, 180f, 80f, false, at - Offset(u * 0.66f, u * 0.66f), Size(u * 1.32f, u * 1.32f), style = glint)
            }
            2 -> {
                // Four points per tooth: two on the rim, two at the root.
                val gear = ring(at, 36) { if (it % 4 < 2) u else u * 0.76f }
                drawPath(gear, color.copy(alpha = 0.06f))
                drawPath(gear, color, style = line)
                drawCircle(color, u * 0.3f, at, style = line)
                drawArc(shine, 185f, 75f, false, at - Offset(u * 0.55f, u * 0.55f), Size(u * 1.1f, u * 1.1f), style = glint)
            }
            else -> {
                drawCircle(color, u * 0.7f, at, style = line)
                drawPath(ring(at, 6) { u * 0.42f }, color, style = line)
                drawArc(shine, 190f, 70f, false, at - Offset(u * 0.56f, u * 0.56f), Size(u * 1.12f, u * 1.12f), style = glint)
            }
        }
    }
}

private fun ring(at: Offset, points: Int, radius: (Int) -> Float) = Path().apply {
    for (i in 0 until points) {
        val angle = 2 * PI * i / points
        val r = radius(i)
        val p = Offset(at.x + r * cos(angle).toFloat(), at.y + r * sin(angle).toFloat())
        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}

// --- Sweetheart: big wiggling hearts, and cats that blink, twitch and swish ---

private fun DrawScope.sweet(piece: Piece, unit: Float, color: Color, t: Float) {
    val u = unit * piece.scale
    val wave = t * 2.2f + piece.phase * 6.28f
    val squash = 0.05f * sin(t * 3f + piece.phase * 6.28f)
    val bob = if (piece.kind == 0) 0f else u * 0.14f * sin(t * 1.6f + piece.phase * 6.28f)
    val at = Offset(piece.x, piece.y + bob)
    val line = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
    withTransform({
        rotate(piece.turn * 0.6f + 7f * sin(wave), at)
        scale(1f + squash, 1f - squash, at)
    }) {
        when (piece.kind) {
            0 -> cat(at, u, color, line, t, piece.phase)
            1 -> heart(at, u, color.copy(alpha = color.alpha * 0.6f), null)
            else -> heart(at, u * 0.7f, color, line)
        }
    }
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

private fun DrawScope.cat(at: Offset, u: Float, color: Color, line: Stroke, t: Float, phase: Float) {
    val blinking = (t + phase * 5f) % 4.6f < 0.16f
    val twitchClock = (t + phase * 7f) % 6.3f
    val twitch = if (twitchClock < 0.4f) sin(twitchClock / 0.4f * 6.28f) * u * 0.16f else 0f

    // Tail: a slow sway with a quick flick now and then.
    val flickClock = (t + phase * 9f) % 5.4f
    val sway = sin(t * 1.5f + phase * 6.28f) * 0.18f +
        if (flickClock < 0.5f) sin(flickClock / 0.5f * 6.28f) * 0.35f else 0f
    val tail = Path().apply {
        moveTo(at.x + u * 0.75f, at.y + u * 0.7f)
        cubicTo(
            at.x + u * 1.7f, at.y + u * 1.1f,
            at.x + u * (1.9f + sway), at.y + u * 0.2f,
            at.x + u * (1.6f + sway * 2), at.y - u * 0.4f,
        )
    }
    drawPath(tail, color, style = line)

    drawCircle(color, u, at, style = line)
    for (side in listOf(-1f, 1f)) {
        val ear = Path().apply {
            moveTo(at.x + side * u * 0.95f, at.y - u * 0.3f)
            lineTo(at.x + side * u * 0.85f + if (side > 0) twitch else 0f, at.y - u * 1.35f)
            lineTo(at.x + side * u * 0.25f, at.y - u * 0.95f)
        }
        drawPath(ear, color, style = line)
        val eye = Offset(at.x + side * u * 0.35f, at.y - u * 0.15f)
        if (blinking) {
            drawLine(color, eye - Offset(u * 0.14f, 0f), eye + Offset(u * 0.14f, 0f), line.width)
        } else {
            drawCircle(color, u * 0.12f, eye)
        }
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

// --- Chalkboard: fridge-note doodles in dry, patchy chalk over half-erased older ones ---

private class Chalk {
    val ghost = Path()
    val soft = mutableListOf<Offset>()
    val core = mutableListOf<Offset>()
    val dust = mutableListOf<Offset>()
}

private fun chalkboard(size: Size, dp: Float): Chalk {
    val chalk = Chalk()
    val random = Random(31)
    // Older drawings, wiped sideways: bigger, broad and faint.
    for (piece in toss(size.width, size.height, 230 * dp, doodles.size, 1.3f, 2.4f, seed = 23)) {
        val place = placer(piece, 24 * dp)
        for (polyline in doodles[piece.kind]) {
            polyline.map(place).forEachIndexed { i, at ->
                if (i == 0) chalk.ghost.moveTo(at.x, at.y) else chalk.ghost.lineTo(at.x, at.y)
            }
        }
    }
    for (piece in toss(size.width, size.height, 122 * dp, doodles.size, 0.55f, 1.7f)) {
        stroke(piece, 24 * dp, dp, random) { a, b, normal ->
            val drift = normal * ((random.nextFloat() - 0.5f) * 2.4f * dp)
            chalk.core += a + drift
            chalk.core += b + drift
            if (random.nextFloat() < 0.7f) {
                val edge = normal * ((random.nextFloat() - 0.5f) * 3.6f * dp)
                chalk.soft += a + edge
                chalk.soft += b + edge
            }
            repeat(2) {
                if (random.nextFloat() < 0.4f) {
                    chalk.dust += a + Offset((random.nextFloat() - 0.5f) * 9 * dp, (random.nextFloat() - 0.5f) * 9 * dp)
                }
            }
        }
    }
    return chalk
}

/** Turns a doodle's unit coordinates into this piece's spot, size and tilt. */
private fun placer(piece: Piece, unit: Float): (Offset) -> Offset {
    val angle = piece.turn * (PI.toFloat() / 180f) * 0.6f
    val c = cos(angle)
    val s = sin(angle)
    val u = unit * piece.scale
    return { p -> Offset(piece.x + (p.x * c - p.y * s) * u, piece.y + (p.x * s + p.y * c) * u) }
}

/** Walks a doodle in short dabs, leaving patches where the stick skipped. */
private fun stroke(piece: Piece, unit: Float, dp: Float, random: Random, dab: (Offset, Offset, Offset) -> Unit) {
    val place = placer(piece, unit)
    var skipping = false
    for (polyline in doodles[piece.kind]) {
        for (i in 1 until polyline.size) {
            val from = place(polyline[i - 1])
            val to = place(polyline[i])
            val length = hypot(to.x - from.x, to.y - from.y)
            if (length == 0f) continue
            val normal = Offset(-(to.y - from.y) / length, (to.x - from.x) / length)
            val steps = (length / (3 * dp)).toInt().coerceAtLeast(1)
            for (step in 0 until steps) {
                skipping = if (skipping) random.nextFloat() < 0.45f else random.nextFloat() < 0.09f
                if (!skipping) {
                    dab(from + (to - from) * (step / steps.toFloat()), from + (to - from) * ((step + 1) / steps.toFloat()), normal)
                }
            }
        }
    }
}

private fun points(vararg xy: Float) = List(xy.size / 2) { Offset(xy[it * 2], xy[it * 2 + 1]) }

private fun circle(x: Float, y: Float, r: Float) = List(13) {
    val angle = 2 * PI * it / 12
    Offset(x + r * cos(angle).toFloat(), y + r * sin(angle).toFloat())
}

private fun stickPerson(x: Float, head: Float, size: Float) = listOf(
    circle(x, head, size),
    points(x, head + size, x, head + size * 3.4f),
    points(x - size * 1.3f, head + size * 2.6f, x, head + size * 1.6f, x + size * 1.3f, head + size * 2.6f),
    points(x - size, head + size * 5f, x, head + size * 3.4f, x + size, head + size * 5f),
)

private val doodles: List<List<List<Offset>>> = listOf(
    // Tic-tac-toe, mid game.
    listOf(
        points(-0.35f, -1f, -0.33f, 1f), points(0.35f, -1f, 0.37f, 1f),
        points(-1f, -0.35f, 1f, -0.33f), points(-1f, 0.35f, 1f, 0.37f),
        points(-0.9f, -0.9f, -0.5f, -0.5f), points(-0.5f, -0.9f, -0.9f, -0.5f),
        circle(0f, 0f, 0.23f), circle(0.68f, 0.68f, 0.23f),
    ),
    // A stick family.
    stickPerson(-0.75f, -0.55f, 0.26f) + stickPerson(0f, -0.75f, 0.3f) + stickPerson(0.72f, -0.15f, 0.19f),
    // Sun.
    listOf(circle(0f, 0f, 0.48f)) + List(8) {
        val a = 2 * PI * it / 8
        points(
            0.68f * cos(a).toFloat(), 0.68f * sin(a).toFloat(),
            1.05f * cos(a).toFloat(), 1.05f * sin(a).toFloat(),
        )
    },
    // Heart with initials.
    listOf(
        points(
            0f, 1f, -0.7f, 0.35f, -1.1f, -0.2f, -0.95f, -0.75f, -0.5f, -0.9f, -0.15f, -0.7f, 0f, -0.45f,
            0.15f, -0.7f, 0.5f, -0.9f, 0.95f, -0.75f, 1.1f, -0.2f, 0.7f, 0.35f, 0f, 1f,
        ),
        points(-0.7f, 0.15f, -0.5f, -0.35f, -0.3f, 0.15f), points(-0.62f, -0.05f, -0.38f, -0.05f),
        points(-0.1f, -0.1f, 0.12f, -0.1f), points(0.01f, -0.22f, 0.01f, 0.02f),
        points(0.3f, -0.35f, 0.3f, 0.15f, 0.55f, 0.12f, 0.6f, -0.02f, 0.3f, -0.1f, 0.55f, -0.2f, 0.52f, -0.34f, 0.3f, -0.35f),
    ),
    // Tally marks.
    listOf(
        points(-0.75f, -0.7f, -0.78f, 0.7f), points(-0.3f, -0.75f, -0.28f, 0.68f),
        points(0.18f, -0.68f, 0.15f, 0.72f), points(0.62f, -0.72f, 0.65f, 0.7f),
        points(-1.05f, 0.4f, 0.95f, -0.45f),
    ),
)
