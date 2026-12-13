package org.greensidegaming.chalkboard.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val MinTapTarget: Dp get() = if (Appearance.largeTargets) 56.dp else 44.dp

private fun chalkColors(dark: Boolean) = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = ChalkPurple,
    onPrimary = ChalkOnPurple,
    secondary = ChalkPurpleLight,
    onSecondary = Color.White,
    primaryContainer = ChalkPurpleWash,
    onPrimaryContainer = ChalkInk,
    tertiary = ChalkCream,
    onTertiary = Color(0xFF2B1760),
    background = ChalkPage,
    onBackground = ChalkInk,
    surface = ChalkSurface,
    onSurface = ChalkInk,
    surfaceVariant = ChalkInputBg,
    surfaceContainerLowest = ChalkSurface,
    surfaceContainerLow = ChalkSurface,
    surfaceContainer = ChalkSurface,
    surfaceContainerHigh = ChalkSurface,
    surfaceContainerHighest = ChalkInputBg,
    onSurfaceVariant = ChalkPurpleText,
    outline = ChalkInputBorder,
    outlineVariant = ChalkBorder,
    error = ChalkError,
    onError = ChalkSurface,
    errorContainer = ChalkErrorWash,
    onErrorContainer = ChalkError,
)

@Composable
fun ChalkboardTheme(
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    // Set before anything below reads a color token.
    val dark = Appearance.isDark(isSystemInDarkTheme())
    Appearance.dark = dark
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * Appearance.textScale)) {
        MaterialTheme(
            colorScheme = chalkColors(dark),
            typography = Appearance.premium?.typography(ChalkboardTypography) ?: ChalkboardTypography,
            shapes = Appearance.premium?.shapes ?: ChalkboardShapes,
            content = content,
        )
    }
}
