package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val BilalDarkColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = ObsidianVoid,
    primaryContainer = GoldContainer,
    onPrimaryContainer = GoldBright,
    secondary = ElectricBlue,
    onSecondary = TextPrimary,
    secondaryContainer = ElectricBlueContainer,
    onSecondaryContainer = ElectricBlueSoft,
    tertiary = SignalBuyGreen,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianElevated,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder.copy(alpha = 0.5f),
    error = SignalSellRed,
    onError = TextPrimary,
    errorContainer = SignalSellContainer,
    onErrorContainer = SignalSellRed
)

val BilalShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BilalTraderTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BilalDarkColorScheme,
        typography = BilalTypography,
        shapes = BilalShapes,
        content = content
    )
}
