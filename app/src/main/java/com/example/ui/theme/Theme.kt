package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColors = darkColorScheme(
    primary = CrimsonPrimary,
    onPrimary = TextPrimaryDark,
    primaryContainer = CrimsonContainer,
    onPrimaryContainer = CrimsonBright,
    secondary = SilverPrimary,
    onSecondary = ObsidianBlack,
    secondaryContainer = GraphiteElevated,
    onSecondaryContainer = TextPrimaryDark,
    background = ObsidianBlack,
    onBackground = TextPrimaryDark,
    surface = GraphiteSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = GraphiteElevated,
    onSurfaceVariant = SilverMuted,
    outline = GraphiteBorder,
    outlineVariant = GraphiteElevated,
    error = StatusCriticalColor,
    onError = ObsidianBlack
)

private val LightColors = lightColorScheme(
    primary = CrimsonPrimary,
    onPrimary = CardLight,
    primaryContainer = CrimsonContainer.copy(alpha = 0.14f),
    onPrimaryContainer = CrimsonPrimary,
    secondary = TextPrimaryLight,
    onSecondary = CardLight,
    secondaryContainer = CardBorderLight.copy(alpha = 0.55f),
    onSecondaryContainer = TextPrimaryLight,
    background = SilverCanvasLight,
    onBackground = TextPrimaryLight,
    surface = CardLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SilverCanvasLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = CardBorderLight,
    outlineVariant = CardBorderLight.copy(alpha = 0.6f),
    error = StatusCriticalColor,
    onError = CardLight
)

val MtManShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MtManTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        shapes = MtManShapes,
        content = content
    )
}
