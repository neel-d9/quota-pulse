package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val MonochromeDarkColorScheme = darkColorScheme(
    primary = SoftIce,
    onPrimary = OledBlack,
    primaryContainer = SlateElevated,
    onPrimaryContainer = SoftIce,
    secondary = EmeraldNeon,
    onSecondary = OledBlack,
    secondaryContainer = EmeraldMuted,
    onSecondaryContainer = EmeraldNeon,
    tertiary = ElectricCyan,
    onTertiary = OledBlack,
    tertiaryContainer = CyanMuted,
    onTertiaryContainer = ElectricCyan,
    error = SignalCoral,
    onError = OledBlack,
    errorContainer = CoralMuted,
    onErrorContainer = SignalCoral,
    background = OledBlack,
    onBackground = SoftIce,
    surface = ObsidianSurface,
    onSurface = SoftIce,
    surfaceVariant = SlateCard,
    onSurfaceVariant = MutedSteel,
    surfaceContainerLowest = OledBlack,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateElevated,
    outline = HairlineBorder,
    outlineVariant = HairlineSubtle
)

@Composable
fun QuotaPulseTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MonochromeDarkColorScheme,
        typography = Typography,
        content = content
    )
}
