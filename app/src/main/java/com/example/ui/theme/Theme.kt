package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SanctumDarkColorScheme = darkColorScheme(
    primary = ElectricAmethyst,
    onPrimary = Color(0xFF17042C),
    primaryContainer = DeepRoyalPurple,
    onPrimaryContainer = SoftLavender,
    secondary = MysticMagenta,
    onSecondary = Color(0xFF2B0036),
    secondaryContainer = Color(0xFF3E114D),
    onSecondaryContainer = Color(0xFFF5D0FE),
    tertiary = NebulaCyan,
    onTertiary = Color(0xFF002026),
    background = ObsidianVoid,
    onBackground = SoftLavender,
    surface = SanctumSurface,
    onSurface = SoftLavender,
    surfaceVariant = SanctumCard,
    onSurfaceVariant = MutedLavender,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = SanctumSurface,
    surfaceContainer = SanctumCard,
    surfaceContainerHigh = SanctumCardElevated,
    surfaceContainerHighest = Color(0xFF281A4D),
    outline = SanctumBorder,
    outlineVariant = Color(0xFF281947),
    error = AlertCrimson,
    onError = Color(0xFF2B000B)
)

private val SanctumShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DrStrangeAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SanctumDarkColorScheme,
        typography = SanctumTypography,
        shapes = SanctumShapes,
        content = content
    )
}
