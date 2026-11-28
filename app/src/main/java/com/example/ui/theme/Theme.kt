package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val KaziDarkColorScheme = darkColorScheme(
    primary = NeonCyanBlue,
    onPrimary = ObsidianBlack,
    primaryContainer = DeepSpaceSurface,
    onPrimaryContainer = NeonSkyBlue,
    secondary = ElectricPurple,
    onSecondary = TextPrimaryWhite,
    secondaryContainer = ColorTokens.PurpleContainer,
    onSecondaryContainer = TextPrimaryWhite,
    tertiary = VividViolet,
    onTertiary = TextPrimaryWhite,
    background = ObsidianBlack,
    onBackground = TextPrimaryWhite,
    surface = MidnightNavy,
    onSurface = TextPrimaryWhite,
    surfaceVariant = DeepSpaceSurface,
    onSurfaceVariant = TextSecondarySlate,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = MidnightNavy,
    surfaceContainer = DeepSpaceSurface,
    surfaceContainerHigh = ElevatedNavyCard,
    outline = SubtleBorderNavy,
    outlineVariant = ColorTokens.SubtleDivider,
    error = BearishCrimson,
    onError = TextPrimaryWhite
)

private object ColorTokens {
    val PurpleContainer = androidx.compose.ui.graphics.Color(0xFF2B1B4D)
    val SubtleDivider = androidx.compose.ui.graphics.Color(0xFF1D2947)
}

val KaziShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KaziAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = KaziDarkColorScheme,
        typography = KaziTypography,
        shapes = KaziShapes,
        content = content
    )
}
