package com.pasa.pm.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F4B3A),
    onPrimary = Color.White,
    secondary = Color(0xFF3E6B58),
    background = Color(0xFFF3F6F4),
    onBackground = Color(0xFF1B1B1B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1B1B),
    surfaceVariant = Color(0xFFE1E8E4),
    onSurfaceVariant = Color(0xFF3A414A),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DCFB8),
    onPrimary = Color(0xFF0E241C),
    secondary = Color(0xFF8FB8A6),
    background = Color(0xFF121212),
    onBackground = Color(0xFFF2F4F6),
    surface = Color(0xFF1C1C1C),
    onSurface = Color(0xFFF2F4F6),
    surfaceVariant = Color(0xFF2A2A2A),
    onSurfaceVariant = Color(0xFFD5DCE3),
    error = Color(0xFFF2B8B5),
)

@Composable
fun PasaPmTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
