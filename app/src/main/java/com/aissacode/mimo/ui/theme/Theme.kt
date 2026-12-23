package com.aissacode.mimo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF0E7A5F),
    onPrimary = Color.White,
    primaryContainer = PastelMint,
    onPrimaryContainer = SoftCharcoal,
    secondary = Color(0xFF7459B8),
    onSecondary = Color.White,
    secondaryContainer = SoftLavender,
    onSecondaryContainer = SoftCharcoal,
    tertiary = Color(0xFFB45F2F),
    tertiaryContainer = GentlePeach,
    onTertiaryContainer = SoftCharcoal,
    background = WarmWhite,
    onBackground = SoftCharcoal,
    surface = WarmWhite,
    onSurface = SoftCharcoal,
    surfaceVariant = WarmCream,
    onSurfaceVariant = SoftCharcoal,
    outline = Color(0xFFD8CFC2),
)

private val DarkColors = darkColorScheme(
    primary = DarkMint,
    onPrimary = Color(0xFF10231B),
    primaryContainer = Color(0xFF234236),
    onPrimaryContainer = DarkOnBackground,
    secondary = DarkLavender,
    onSecondary = Color(0xFF1D1830),
    secondaryContainer = Color(0xFF373052),
    onSecondaryContainer = DarkOnBackground,
    tertiary = DarkPeach,
    tertiaryContainer = Color(0xFF4A3420),
    onTertiaryContainer = DarkOnBackground,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = SoftCharcoalSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = Color(0xFF24222C),
    onSurfaceVariant = DarkOnBackground,
    outline = Color(0xFF5A5666),
)

/**
 * Scaffold theme follows the device for now. A manual Light/Dark/System setting
 * is settings work in a later phase, together with bundled licensed fonts.
 */
@Composable
fun MimoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography(),
        content = content,
    )
}
