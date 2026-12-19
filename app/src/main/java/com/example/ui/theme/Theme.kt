package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SanyaDarkColorScheme = darkColorScheme(
    primary = NeuralCyan,
    onPrimary = VoidBackground,
    primaryContainer = PanelElevated,
    onPrimaryContainer = TextPrimary,
    secondary = NeuralViolet,
    onSecondary = VoidBackground,
    secondaryContainer = PanelDark,
    onSecondaryContainer = TextPrimary,
    tertiary = NeuralSky,
    onTertiary = VoidBackground,
    background = VoidBackground,
    onBackground = TextPrimary,
    surface = PanelDark,
    onSurface = TextPrimary,
    surfaceVariant = PanelElevated,
    onSurfaceVariant = TextSecondary,
    outline = HairlineBorder,
    outlineVariant = HairlineBright,
    error = ErrorRed,
    onError = VoidBackground,
    errorContainer = ErrorSurface,
    onErrorContainer = ErrorRed,
)

@Composable
fun SanyaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SanyaDarkColorScheme,
        typography = SanyaTypography,
        content = content,
    )
}
