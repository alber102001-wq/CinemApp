package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CinemAppDarkScheme = darkColorScheme(
    primary = CinemaAccent,
    onPrimary = Color.White,
    secondary = CinemaGold,
    onSecondary = Color.Black,
    tertiary = CinemaAmber,
    background = CinemaBlack,
    onBackground = CinemaText,
    surface = Color(0xFF141418),
    onSurface = CinemaText,
    surfaceVariant = Color(0xFF232328),
    onSurfaceVariant = CinemaTextSecondary,
    error = CinemaRed,
    onError = Color.White,
    outline = CinemaGlassBorder,
)

@Composable
fun CinemAppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CinemAppDarkScheme,
        typography = Typography,
        content = content,
    )
}
