package com.chalkboard.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val MinTapTarget: Dp = 44.dp

private val LightColors = lightColorScheme(
    primary = ChalkPurple,
    secondary = ChalkPurpleLight,
    primaryContainer = ChalkPurpleWash,
    tertiary = ChalkCream,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    onBackground = ChalkInk,
    onSurface = ChalkInk,
)

private val DarkColors = darkColorScheme(
    primary = ChalkPurpleLight,
    secondary = ChalkPurple,
    tertiary = ChalkCream,
)

@Composable
fun ChalkboardTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = ChalkboardTypography,
        content = content,
    )
}
