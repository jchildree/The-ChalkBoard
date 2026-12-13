package org.greensidegaming.chalkboard.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Brushed-metal purple for the top and bottom bars: a bright band near the
// upper part of the bar reads as a specular highlight.
val ChalkMetalBrush: Brush
    get() = Appearance.premium?.let { t ->
        Brush.verticalGradient(0.00f to t.bar[0], 0.28f to t.bar[1], 0.45f to t.bar[2], 0.75f to t.bar[3], 1.00f to t.bar[4])
    } ?: Brush.verticalGradient(
        0.00f to tint(0xFF7E58A8),
        0.28f to tint(0xFFC3A2E3),
        0.45f to tint(0xFF8D66B8),
        0.75f to tint(0xFF75509E),
        1.00f to tint(0xFF5A3580),
    )

// Page behind the content: lavender fading to a deeper purple, never white.
val ChalkBackdropBrush: Brush
    get() = Appearance.premium?.let { Brush.verticalGradient(it.backdrop) } ?: if (Appearance.dark) {
        Brush.verticalGradient(listOf(ChalkPage, ChalkPage))
    } else {
        Brush.verticalGradient(
            0.00f to tint(0xFFE9DDF7),
            0.55f to tint(0xFFCDB3EA),
            1.00f to tint(0xFF9A6BD9),
        )
    }

val ChalkOnMetal = Color(0xFFFFFFFF)
val ChalkOnMetalMuted: Color
    get() = if (Appearance.highContrast) Color.White else Appearance.premium?.barMuted ?: tint(0xFFF1E6FA)
val ChalkMetalIndicator: Color get() = Appearance.premium?.indicator ?: tint(0xFFE9DDF7)
