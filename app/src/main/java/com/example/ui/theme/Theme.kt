package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkGoldColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = ObsidianDeep,
    primaryContainer = GoldContainer,
    onPrimaryContainer = GoldBright,
    secondary = OrangeGlow,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF331906),
    onSecondaryContainer = OrangeBright,
    tertiary = EmeraldStart,
    onTertiary = ObsidianDeep,
    background = ObsidianDeep,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    outline = GoldMuted,
    outlineVariant = ObsidianBorder,
    error = CrimsonStop,
    onError = Color.White
)

@Composable
fun HidayatBmnTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkGoldColorScheme,
        typography = Typography,
        content = content
    )
}
