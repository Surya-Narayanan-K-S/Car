package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val EtaDriveDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    secondary = NeonBlue,
    tertiary = WarningAmber,
    background = DarkBackground,
    surface = CardBackground,
    surfaceVariant = SurfaceVariantDark,
    error = ErrorRed,
    onPrimary = DarkBackground,
    onSecondary = TextPrimary,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    onError = TextPrimary
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = EtaDriveDarkColorScheme,
        typography = Typography,
        content = content
    )
}
