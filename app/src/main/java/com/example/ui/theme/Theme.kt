package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class NeoColors(
    val isDark: Boolean,
    val neonBlue: Color,
    val neonGreen: Color,
    val neonRed: Color,
    val hudPanel: Color,
    val hudCard: Color,
    val hudBorder: Color,
    val hudMutedText: Color,
    val gridLine: Color
)

val LocalNeoColors = staticCompositionLocalOf {
    NeoColors(
        isDark = false,
        neonBlue = ElectricBlue,
        neonGreen = EmeraldGreen,
        neonRed = CrimsonRed,
        hudPanel = CyberWhite,
        hudCard = CyberFrostSurface,
        hudBorder = SlateBorderLight,
        hudMutedText = NeutralGrey500,
        gridLine = Color(0x120070F3)
    )
}

private val NeoDarkColorScheme = darkColorScheme(
    primary = NeonBlue,
    onPrimary = ObsidianVoid,
    primaryContainer = SoftBlueContainerDark,
    onPrimaryContainer = CyberWhite,
    secondary = NeonGreen,
    onSecondary = ObsidianVoid,
    secondaryContainer = SoftGreenContainerDark,
    onSecondaryContainer = NeonGreen,
    tertiary = NeonRed,
    onTertiary = CyberWhite,
    tertiaryContainer = SoftRedContainerDark,
    onTertiaryContainer = NeonRed,
    background = ObsidianVoid,
    onBackground = CyberWhite,
    surface = ObsidianPanel,
    onSurface = CyberWhite,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = NeutralGrey300,
    outline = SlateBorderDark,
    outlineVariant = Color(0xFF1F2B47),
    error = NeonRed,
    onError = CyberWhite
)

private val NeoLightColorScheme = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = CyberWhite,
    primaryContainer = SoftBlueContainerLight,
    onPrimaryContainer = DeepBlue,
    secondary = EmeraldGreen,
    onSecondary = CyberWhite,
    secondaryContainer = SoftGreenContainerLight,
    onSecondaryContainer = Color(0xFF004D28),
    tertiary = CrimsonRed,
    onTertiary = CyberWhite,
    tertiaryContainer = SoftRedContainerLight,
    onTertiaryContainer = Color(0xFF6B001C),
    background = CyberOffWhite,
    onBackground = NeutralGrey900,
    surface = CyberWhite,
    onSurface = NeutralGrey900,
    surfaceVariant = CyberFrostSurface,
    onSurfaceVariant = NeutralGrey700,
    outline = SlateBorderLight,
    outlineVariant = NeutralGrey300,
    error = CrimsonRed,
    onError = CyberWhite
)

val NeoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NeoCartTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) NeoDarkColorScheme else NeoLightColorScheme
    val neoColors = if (darkTheme) {
        NeoColors(
            isDark = true,
            neonBlue = NeonBlue,
            neonGreen = NeonGreen,
            neonRed = NeonRed,
            hudPanel = ObsidianPanel,
            hudCard = ObsidianCard,
            hudBorder = SlateBorderDark,
            hudMutedText = NeutralGrey300,
            gridLine = Color(0x1600D2FF)
        )
    } else {
        NeoColors(
            isDark = false,
            neonBlue = ElectricBlue,
            neonGreen = EmeraldGreen,
            neonRed = CrimsonRed,
            hudPanel = CyberWhite,
            hudCard = CyberFrostSurface,
            hudBorder = SlateBorderLight,
            hudMutedText = NeutralGrey500,
            gridLine = Color(0x120070F3)
        )
    }

    CompositionLocalProvider(LocalNeoColors provides neoColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NeoTypography,
            shapes = NeoShapes,
            content = content
        )
    }
}
