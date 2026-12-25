package org.greensidegaming.chalkboard.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash
import org.greensidegaming.chalkboard.ui.theme.ChalkOnPurple

/** Done marker: a soft rounded box that fills with a chunky round-capped tick when checked. */
@Composable
fun ChalkCheckBox(
    checked: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val tap = if (onClick != null) Modifier.clickable(role = Role.Checkbox, onClick = onClick) else Modifier
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (checked) ChalkPurple else ChalkPurpleWash)
            .border(BorderStroke(1.5.dp, ChalkPurple), RoundedCornerShape(9.dp))
            .then(tap),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Canvas(modifier = Modifier.size(12.dp)) {
                val w = 3.dp.toPx()
                val knee = Offset(size.width * 0.36f, size.height * 0.86f)
                drawLine(ChalkOnPurple, Offset(0f, size.height * 0.52f), knee, w, StrokeCap.Round)
                drawLine(ChalkOnPurple, knee, Offset(size.width, size.height * 0.14f), w, StrokeCap.Round)
            }
        }
    }
}
