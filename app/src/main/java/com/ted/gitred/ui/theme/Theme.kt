package com.ted.gitred.ui.theme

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

val XhsRed = Color(0xFFFF2E4D)
val XhsRedSoft = Color(0x33FF2E4D)

private val DarkColors = darkColorScheme(
    primary = XhsRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3A1016),
    onPrimaryContainer = Color(0xFFFFC9D1),
    secondary = Color(0xFF9A9AA5),
    onSecondary = Color(0xFF141417),
    background = Color(0xFF0E0E10),
    onBackground = Color(0xFFF3F3F5),
    surface = Color(0xFF0E0E10),
    onSurface = Color(0xFFF3F3F5),
    surfaceVariant = Color(0xFF1B1B1F),
    onSurfaceVariant = Color(0xFFA9A9B3),
    surfaceContainer = Color(0xFF17171A),
    outline = Color(0xFF2E2E36),
    outlineVariant = Color(0xFF232329)
)

private val LightColors = lightColorScheme(
    primary = XhsRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE1E6),
    onPrimaryContainer = Color(0xFF5A0010),
    secondary = Color(0xFF6E6E77),
    onSecondary = Color.White,
    background = Color(0xFFF7F7F9),
    onBackground = Color(0xFF16161A),
    surface = Color(0xFFF7F7F9),
    onSurface = Color(0xFF16161A),
    surfaceVariant = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFF5C5C66),
    surfaceContainer = Color(0xFFFFFFFF),
    outline = Color(0xFFE2E2E8),
    outlineVariant = Color(0xFFEDEDF1)
)

private val AppTypography = Typography(
    titleLarge = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 13.5.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 11.5.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun GitRedTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content
    )
}
