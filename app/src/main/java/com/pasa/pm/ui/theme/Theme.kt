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

val Lime = Color(0xFFC8F54A)
val Ink = Color(0xFF161616)
val HeroDark = Color(0xFF1B1B1B)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1C1C1C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEAF8B8),
    onPrimaryContainer = Color(0xFF1C1C1C),
    secondary = Color(0xFF5C5C5C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0EDE6),
    onSecondaryContainer = Color(0xFF1C1C1C),
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE4C4),
    onTertiaryContainer = Color(0xFF4A2500),
    background = Color(0xFFF3F1EB),
    onBackground = Color(0xFF161616),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF161616),
    surfaceVariant = Color(0xFFECE8DF),
    onSurfaceVariant = Color(0xFF5A564E),
    outline = Color(0xFFB7B1A6),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private val DarkColors = darkColorScheme(
    primary = Lime,
    onPrimary = Color(0xFF161616),
    primaryContainer = Color(0xFF2A3314),
    onPrimaryContainer = Lime,
    secondary = Color(0xFFD0D0D0),
    onSecondary = Color(0xFF161616),
    secondaryContainer = Color(0xFF2A2A2A),
    onSecondaryContainer = Color(0xFFF2F2F2),
    tertiary = Color(0xFFFFB86B),
    onTertiary = Color(0xFF3D2200),
    tertiaryContainer = Color(0xFF4A2E10),
    onTertiaryContainer = Color(0xFFFFE4C4),
    background = Color(0xFF101010),
    onBackground = Color(0xFFF4F4F4),
    surface = Color(0xFF1A1A1A),
    onSurface = Color(0xFFF4F4F4),
    surfaceVariant = Color(0xFF262626),
    onSurfaceVariant = Color(0xFFC8C8C8),
    outline = Color(0xFF6A6A6A),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
)

@Composable
fun PasaPmTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
