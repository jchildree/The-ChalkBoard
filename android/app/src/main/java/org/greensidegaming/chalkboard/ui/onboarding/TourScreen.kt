package org.greensidegaming.chalkboard.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.greensidegaming.chalkboard.ui.theme.CaveatFamily
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** The real button a tour stop circles. */
enum class TourFocus { NONE, HOME, FAMILY, COOKBOOK, CALENDAR, HEALTH, CHALKY, MORE }

data class TourStop(val title: String, val note: String, val focus: TourFocus)

/** Kids have no Family or Cookbook tab, so their tour skips those stops. */
internal fun tourStops(isKid: Boolean): List<TourStop> = listOfNotNull(
    TourStop(
        "Welcome to The Chalkboard",
        "Let's point at a few things, right on your own screen. Skip whenever you like.",
        TourFocus.NONE,
    ),
    TourStop("Home", "Tonight's dinner, anything that needs you, and quick ways to add things.", TourFocus.HOME),
    TourStop("Family", "Projects, chores and the shopping list. Kids ask here, grown-ups say yes.", TourFocus.FAMILY)
        .takeUnless { isKid },
    TourStop("Cookbook", "Your recipes, cook mode with timers, and what's in the pantry.", TourFocus.COOKBOOK)
        .takeUnless { isKid },
    TourStop("Calendar", "Events, tasks and reminders, and the week's meals.", TourFocus.CALENDAR),
    TourStop("Health", "Weight, walks and workouts.", TourFocus.HEALTH),
    TourStop("Ask Chalky", "Tap the little robot for help from your family assistant. Part of Chalkboard Plus.", TourFocus.CHALKY),
    TourStop(
        "More",
        if (isKid) {
            "Settings and Log out live here. You can replay this tour from Settings."
        } else {
            "Lists, pantry, documents, your family, Settings and Log out. You can replay this tour from Settings."
        },
        TourFocus.MORE,
    ),
)

private val Board = Color(0xFF2B1F3D)
private val Chalk = Color(0xFFFFF1B8)

/**
 * Walks the real app: dims the screen, leaves a hole over one button, circles it in chalk and pins a
 * note to it. [anchors] holds where each button sits; [onVisit] opens the matching tab behind.
 */
@Composable
fun TourOverlay(
    isKid: Boolean,
    anchors: Map<TourFocus, Rect>,
    onVisit: (TourFocus) -> Unit,
    onDone: () -> Unit,
) {
    val stops = tourStops(isKid)
    var index by rememberSaveable { mutableIntStateOf(0) }
    val at = index.coerceAtMost(stops.lastIndex)
    val stop = stops[at]
    var origin by remember { mutableStateOf(Offset.Zero) }
    var note by remember { mutableStateOf(Rect.Zero) }
    val drawn = remember { Animatable(0f) }

    LaunchedEffect(stop.focus) {
        onVisit(stop.focus)
        drawn.snapTo(0f)
        drawn.animateTo(1f, tween(650, delayMillis = 120))
    }
    BackHandler { if (at == 0) onDone() else index = at - 1 }

    val target = anchors[stop.focus]?.translate(-origin)

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color.Black.copy(alpha = 0.62f))
            if (target != null) {
                val hole = target.inflate(10.dp.toPx())
                drawOval(Color.Transparent, hole.topLeft, hole.size, blendMode = BlendMode.Clear)
                chalkLine(loop(target.inflate(14.dp.toPx()), at, 3.dp.toPx()), drawn.value)
                if (note != Rect.Zero) arrow(note.translate(-origin), target.inflate(24.dp.toPx())).forEach { chalkLine(it, drawn.value) }
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 28.dp, vertical = 150.dp)
                .fillMaxWidth()
                .onGloballyPositioned { note = it.boundsInRoot() }
                .background(Board, RoundedCornerShape(topStart = 22.dp, topEnd = 10.dp, bottomEnd = 24.dp, bottomStart = 12.dp))
                .border(2.dp, Chalk.copy(alpha = 0.5f), RoundedCornerShape(topStart = 22.dp, topEnd = 10.dp, bottomEnd = 24.dp, bottomStart = 12.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stop.title, fontFamily = CaveatFamily, fontSize = 34.sp, lineHeight = 36.sp, color = Chalk)
            Text(stop.note, style = MaterialTheme.typography.bodyLarge, color = Color.White)
            Tally(at + 1, stops.size)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (at < stops.lastIndex) NoteButton("Skip", onClick = onDone)
                Spacer(Modifier.weight(1f))
                if (at > 0) NoteButton("Back") { index = at - 1 }
                NoteButton(if (at == stops.lastIndex) "All done" else "Next", filled = true) {
                    if (at == stops.lastIndex) onDone() else index = at + 1
                }
            }
        }
    }
}

@Composable
private fun NoteButton(text: String, filled: Boolean = false, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = MinTapTarget)
            .then(if (filled) Modifier.background(Chalk, RoundedCornerShape(50)) else Modifier),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MaterialTheme.typography.bodyLarge.fontFamily),
            fontWeight = FontWeight.Bold,
            color = if (filled) Board else Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

/** Progress as chalk tally marks, struck through in fives. */
@Composable
private fun Tally(done: Int, total: Int) {
    Canvas(
        Modifier.fillMaxWidth().heightIn(min = 22.dp).semantics { contentDescription = "Step $done of $total" },
    ) {
        val gap = 9.dp.toPx()
        val height = 18.dp.toPx()
        for (i in 0 until total) {
            val x = 4.dp.toPx() + i * gap + (i / 5) * gap
            val color = Chalk.copy(alpha = if (i < done) 1f else 0.28f)
            if (i % 5 == 4) {
                drawLine(color, Offset(x - 4.6f * gap, height * 0.8f), Offset(x - gap * 0.4f, height * 0.2f), 2.5.dp.toPx(), StrokeCap.Round)
            } else {
                drawLine(color, Offset(x, 1.dp.toPx()), Offset(x + (i % 3 - 1) * 1.5f, height), 2.5.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

/** A hand-drawn loop: wobbly, and overshooting where it started. */
private fun loop(around: Rect, seed: Int, wobble: Float) = Path().apply {
    val random = Random(seed)
    val steps = 36
    for (i in 0..steps + 4) {
        val angle = -2.4 + 2 * PI * i / steps
        val drift = (random.nextFloat() - 0.5f) * wobble + i * wobble / 24
        val x = around.center.x + (around.width / 2 + drift) * cos(angle).toFloat()
        val y = around.center.y + (around.height / 2 + drift) * sin(angle).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
}

/** A curved arrow from the note's near edge to the circled button. */
private fun arrow(note: Rect, target: Rect): List<Path> {
    val above = target.center.y < note.center.y
    val from = Offset(note.center.x, if (above) note.top - 8f else note.bottom + 8f)
    val to = Offset(target.center.x, if (above) target.bottom else target.top)
    val bend = Offset((from.x + to.x) / 2 + (to.y - from.y) * 0.25f, (from.y + to.y) / 2)
    val curve = Path().apply {
        moveTo(from.x, from.y)
        quadraticTo(bend.x, bend.y, to.x, to.y)
    }
    val back = bend - to
    val length = back.getDistance().coerceAtLeast(1f)
    val ux = back.x / length * 34f
    val uy = back.y / length * 34f
    val head = Path().apply {
        moveTo(to.x + ux - uy * 0.6f, to.y + uy + ux * 0.6f)
        lineTo(to.x, to.y)
        lineTo(to.x + ux + uy * 0.6f, to.y + uy - ux * 0.6f)
    }
    return listOf(curve, head)
}

/** Draws [shown] of a path as two passes of broken chalk. */
private fun DrawScope.chalkLine(path: Path, shown: Float) {
    val measure = PathMeasure()
    measure.setPath(path, false)
    val part = Path()
    measure.getSegment(0f, measure.length * shown, part, true)
    val patchy = PathEffect.dashPathEffect(floatArrayOf(46f, 3f, 21f, 2f, 63f, 4f))
    drawPath(part, Chalk, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, pathEffect = patchy))
    drawContext.canvas.save()
    drawContext.canvas.translate(1.5.dp.toPx(), 1.dp.toPx())
    drawPath(part, Chalk.copy(alpha = 0.45f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
    drawContext.canvas.restore()
}
