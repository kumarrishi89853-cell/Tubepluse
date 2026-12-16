package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkStudioColorScheme = darkColorScheme(
    primary = PulseCrimson,
    onPrimary = Color.White,
    primaryContainer = PulseCrimsonContainer,
    onPrimaryContainer = OnPulseCrimsonContainer,
    secondary = AmberSpark,
    onSecondary = Color(0xFF261900),
    secondaryContainer = AmberSparkContainer,
    onSecondaryContainer = OnAmberSparkContainer,
    tertiary = GrowthMint,
    onTertiary = Color(0xFF002116),
    tertiaryContainer = GrowthMintContainer,
    onTertiaryContainer = OnGrowthMintContainer,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = StudioSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceHighest,
    outline = StudioOutline,
    outlineVariant = StudioOutlineSubtle
)

private val LightStudioColorScheme = lightColorScheme(
    primary = PulseCrimsonDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDADB),
    onPrimaryContainer = Color(0xFF40000B),
    secondary = Color(0xFFB36B00),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDDB5),
    onSecondaryContainer = Color(0xFF392000),
    tertiary = Color(0xFF0C8A61),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFA7F7D8),
    onTertiaryContainer = Color(0xFF002116),
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightOutline
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TubePulseTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkStudioColorScheme else LightStudioColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = TubePulseTypography,
        shapes = StudioShapes,
        content = content
    )
}
