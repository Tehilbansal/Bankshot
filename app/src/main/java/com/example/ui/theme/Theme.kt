package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BankshotDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnCyanDark,
    primaryContainer = DeepCyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = NeonMagenta,
    onSecondary = IceWhite,
    secondaryContainer = DeepMagentaContainer,
    onSecondaryContainer = NeonMagenta,
    tertiary = SolarAmber,
    onTertiary = OnCyanDark,
    tertiaryContainer = DeepAmberContainer,
    onTertiaryContainer = SolarAmber,
    background = MidnightBg,
    onBackground = IceWhite,
    surface = MidnightSurface,
    onSurface = IceWhite,
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = SlateMist,
    surfaceContainerHigh = MidnightSurfaceHighest,
    outline = MidnightBorder,
    outlineVariant = MidnightSurfaceVariant,
    error = DangerCoral,
    onError = IceWhite
)

private val BankshotShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BankshotTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BankshotDarkColorScheme,
        typography = BankshotTypography,
        shapes = BankshotShapes,
        content = content
    )
}
