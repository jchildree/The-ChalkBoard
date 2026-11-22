package com.chalkboard.app.ui.theme

import androidx.compose.ui.graphics.Color

// Purple family tokens are getters so the user's main-color and high-contrast choices apply live.
val ChalkPurple: Color get() = tint(0xFF5B3A9B)
val ChalkPurpleLight: Color get() = tint(0xFF9A6BD9)
val ChalkPurpleMid: Color get() = tint(0xFF7C4DBE)
val ChalkPurpleWash: Color get() = tint(0xFFF3EBFB)
val ChalkPurpleText: Color get() = if (Appearance.highContrast) tint(0xFF2B1760) else tint(0xFF5B3A9B)
val ChalkInk: Color get() = if (Appearance.highContrast) tint(0xFF1A1030) else tint(0xFF3B2E52)
val ChalkCream = Color(0xFFFBEFD2)

val ChalkBorder: Color get() = if (Appearance.highContrast) tint(0xFF7C4DBE) else tint(0xFFEBE2F5)
val ChalkInputBorder: Color get() = if (Appearance.highContrast) tint(0xFF5B3A9B) else tint(0xFFE2D3F3)
val ChalkInputBg: Color get() = tint(0xFFF8F2FA)
val ChalkSurface = Color(0xFFFFFFFF)

val ChalkSuccess = Color(0xFF3E7A4C)
val ChalkWarn = Color(0xFFA8853B)
val ChalkError = Color(0xFFB04747)
val ChalkErrorWash = Color(0xFFFBE9E9)
