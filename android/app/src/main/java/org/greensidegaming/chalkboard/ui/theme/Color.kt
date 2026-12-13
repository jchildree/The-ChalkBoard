package org.greensidegaming.chalkboard.ui.theme

import androidx.compose.ui.graphics.Color

// Tokens are getters so the user's main color, high contrast and light or dark choice apply live.
private fun pick(light: Long, dark: Long): Color = tint(if (Appearance.dark) dark else light)

// Slate does not follow the main color.
private fun slate(light: Long, dark: Long): Color = if (Appearance.dark) Color(dark) else tint(light)

val ChalkCream = Color(0xFFFBEFD2)

// Button fill, outline and icon color: main color in light, chalk cream in dark.
val ChalkPurple: Color
    get() = Appearance.premium?.primary ?: if (Appearance.dark) ChalkCream else tint(0xFF5B3A9B)

// Text and icons sitting on a ChalkPurple fill.
val ChalkOnPurple: Color
    get() = Appearance.premium?.onPrimary ?: if (Appearance.dark) tint(0xFF2B1760) else Color.White

val ChalkPurpleLight: Color get() = Appearance.premium?.light ?: tint(0xFF9A6BD9)
val ChalkPurpleMid: Color get() = Appearance.premium?.mid ?: tint(0xFF7C4DBE)

// Deep main color for hero gradients that carry white text in both modes.
val ChalkPurpleDeep: Color get() = Appearance.premium?.deep ?: tint(0xFF5B3A9B)

val ChalkPurpleWash: Color get() = Appearance.premium?.wash ?: slate(0xFFF3EBFB, 0xFF414954)
val ChalkPurpleText: Color
    get() = Appearance.premium?.let { if (Appearance.highContrast) it.ink else it.text }
        ?: if (Appearance.highContrast) pick(0xFF2B1760, 0xFFE9DDF7) else pick(0xFF5B3A9B, 0xFFCDB3EA)
val ChalkInk: Color
    get() = Appearance.premium?.let { if (Appearance.highContrast && it.dark) Color.White else it.ink }
        ?: if (Appearance.highContrast) slate(0xFF1A1030, 0xFFFFFFFF) else slate(0xFF3B2E52, 0xFFF2F2EC)

val ChalkBorder: Color
    get() = Appearance.premium?.let { if (Appearance.highContrast) it.ink else it.border }
        ?: if (Appearance.highContrast) slate(0xFF7C4DBE, 0xFF8A93A0) else slate(0xFFEBE2F5, 0xFF4A525D)
val ChalkInputBorder: Color
    get() = Appearance.premium?.let { if (Appearance.highContrast) it.ink else it.inputBorder }
        ?: if (Appearance.highContrast) slate(0xFF5B3A9B, 0xFFA7B0BC) else slate(0xFFE2D3F3, 0xFF5A636F)
val ChalkInputBg: Color get() = Appearance.premium?.inputBg ?: slate(0xFFF8F2FA, 0xFF2F353D)
val ChalkSurface: Color get() = Appearance.premium?.surface ?: if (Appearance.dark) Color(0xFF353C45) else Color.White
val ChalkPage: Color get() = Appearance.premium?.page ?: slate(0xFFF3EBFB, 0xFF2A2F36)

val ChalkSuccess: Color get() = Color(if (Appearance.dark) 0xFF86C795 else 0xFF3E7A4C)
val ChalkWarn: Color get() = Color(if (Appearance.dark) 0xFFE0BD6A else 0xFFA8853B)
val ChalkError: Color get() = Color(if (Appearance.dark) 0xFFEE9A9A else 0xFFB04747)
val ChalkErrorWash: Color get() = Color(if (Appearance.dark) 0xFF4A2F33 else 0xFFFBE9E9)
