package com.pasa.pm.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B4D3E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7EDE4),
    onPrimaryContainer = Color(0xFF0C2A22),
    secondary = Color(0xFF3D6B5A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4F0EA),
    onSecondaryContainer = Color(0xFF16352B),
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE8CC),
    onTertiaryContainer = Color(0xFF4A2500),
    background = Color(0xFFF6F7F6),
    onBackground = Color(0xFF1A1C1B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1C1B),
    surfaceVariant = Color(0xFFE7EEEA),
    onSurfaceVariant = Color(0xFF3F4944),
    outline = Color(0xFF6F7974),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DCFB8),
    onPrimary = Color(0xFF0E241C),
    primaryContainer = Color(0xFF1F4B3A),
    onPrimaryContainer = Color(0xFFD7EDE4),
    secondary = Color(0xFF8FB8A6),
    onSecondary = Color(0xFF0E241C),
    tertiary = Color(0xFFFFB86B),
    onTertiary = Color(0xFF3D2200),
    tertiaryContainer = Color(0xFF6B3A00),
    onTertiaryContainer = Color(0xFFFFE8CC),
    background = Color(0xFF121412),
    onBackground = Color(0xFFE8EEEA),
    surface = Color(0xFF1B1E1C),
    onSurface = Color(0xFFE8EEEA),
    surfaceVariant = Color(0xFF2A312E),
    onSurfaceVariant = Color(0xFFC5D0CA),
    outline = Color(0xFF8A948E),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp),
)

@Composable
fun PasaPmTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
