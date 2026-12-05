package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val NeuroResetDarkColorScheme = darkColorScheme(
    primary = WarmAmber,
    onPrimary = OledBackground,
    primaryContainer = WarmAmberSurface,
    onPrimaryContainer = UltraDimAmberText,
    secondary = SoftEmerald,
    onSecondary = OledBackground,
    secondaryContainer = SoftEmeraldSurface,
    onSecondaryContainer = SoftEmerald,
    tertiary = WarmAmberDim,
    background = OledBackground,
    onBackground = NightTextPrimary,
    surface = DarkSlateCard,
    onSurface = NightTextPrimary,
    surfaceVariant = DarkSlateElevated,
    onSurfaceVariant = NightTextSecondary,
    outline = DarkSlateBorder,
    outlineVariant = DarkSlateBorder,
    error = NeuroResetTokens.Colors.Error,
    onError = OledBackground
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    // Strictly enforce Night-Safe OLED Dark Mode (zero harsh white screens, no light theme override)
    MaterialTheme(
        colorScheme = NeuroResetDarkColorScheme,
        typography = Typography,
        content = content
    )
}
