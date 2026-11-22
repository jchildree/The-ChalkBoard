package com.chalkboard.app.ui.theme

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

private fun lightColors() = lightColorScheme(
    primary = ChalkPurple,
    onPrimary = Color.White,
    secondary = ChalkPurpleLight,
    onSecondary = Color.White,
    primaryContainer = ChalkPurpleWash,
    onPrimaryContainer = ChalkInk,
    tertiary = ChalkCream,
    onTertiary = ChalkInk,
    background = ChalkPurpleWash,
    onBackground = ChalkInk,
    surface = ChalkSurface,
    onSurface = ChalkInk,
    surfaceVariant = ChalkInputBg,
    onSurfaceVariant = ChalkPurpleText,
    outline = ChalkInputBorder,
    outlineVariant = ChalkBorder,
    error = ChalkError,
    onError = Color.White,
    errorContainer = ChalkErrorWash,
    onErrorContainer = ChalkError,
)

private fun darkColors() = darkColorScheme(
    primary = ChalkPurpleLight,
    secondary = ChalkPurple,
    tertiary = ChalkCream,
    error = ChalkError,
)

@Composable
fun ChalkboardTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * Appearance.textScale)) {
        MaterialTheme(
            colorScheme = if (darkTheme) darkColors() else lightColors(),
            typography = ChalkboardTypography,
            shapes = ChalkboardShapes,
            content = content,
        )
    }
}
