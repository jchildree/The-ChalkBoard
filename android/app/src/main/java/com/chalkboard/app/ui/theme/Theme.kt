package com.chalkboard.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val MinTapTarget: Dp = 44.dp

private val LightColors = lightColorScheme(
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

private val DarkColors = darkColorScheme(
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
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = ChalkboardTypography,
        shapes = ChalkboardShapes,
        content = content,
    )
}
