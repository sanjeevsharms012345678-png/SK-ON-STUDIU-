package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val SkStudioDarkColorScheme = darkColorScheme(
    primary = NeonPurple,
    onPrimary = VoidBlack,
    primaryContainer = DeepViolet,
    onPrimaryContainer = TextPrimary,
    secondary = CyberCyan,
    onSecondary = VoidBlack,
    secondaryContainer = Color(0xFF0A3333),
    onSecondaryContainer = CyberCyan,
    tertiary = NeonMagenta,
    onTertiary = TextPrimary,
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = CardSlate,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ElevatedDeck,
    surfaceContainerHigh = CardSlate,
    surfaceContainerHighest = CardSlateHigh,
    outline = GlassBorder,
    outlineVariant = DividerViolet,
    error = LiveRed,
    onError = TextPrimary
)

private val SkStudioShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun SkLiveStudioTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SkStudioDarkColorScheme,
        typography = Typography,
        shapes = SkStudioShapes,
        content = content
    )
}
