package com.example.cineai.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CineDarkColorScheme = darkColorScheme(
    primary = CinemaGold,
    onPrimary = Color.Black,
    primaryContainer = CinemaGold.copy(alpha = 0.15f),
    onPrimaryContainer = CinemaGold,
    secondary = CinemaAmber,
    onSecondary = Color.Black,
    secondaryContainer = CinemaAmber.copy(alpha = 0.15f),
    onSecondaryContainer = CinemaAmber,
    tertiary = CinemaNeonCyan,
    onTertiary = Color.Black,
    tertiaryContainer = CinemaNeonCyan.copy(alpha = 0.15f),
    onTertiaryContainer = CinemaNeonCyan,
    background = CineBackground,
    onBackground = CineTextPrimary,
    surface = CineSurface,
    onSurface = CineTextPrimary,
    surfaceVariant = CineSurfaceVariant,
    onSurfaceVariant = CineTextSecondary,
    outline = CineBorder,
    error = CinemaRed,
    onError = Color.White
)

@Composable
fun CineAITheme(
    content: @Composable () -> Unit
) {
    // Force cinematic dark theme as default for the immersive cinema experience
    MaterialTheme(
        colorScheme = CineDarkColorScheme,
        typography = Typography,
        content = content
    )
}
