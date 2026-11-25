package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FlashbackDarkColorScheme = darkColorScheme(
    primary = TemporalAmber,
    onPrimary = ObsidianVoid,
    primaryContainer = AmberContainer,
    onPrimaryContainer = AmberBright,
    secondary = ChronoCyan,
    onSecondary = ObsidianVoid,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = CyanBright,
    tertiary = ArchiveEmerald,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = ParchmentInk,
    surface = SlateOptical,
    onSurface = ParchmentInk,
    surfaceVariant = ElevatedConsole,
    onSurfaceVariant = MistSlate,
    outline = RimBorder,
    outlineVariant = DimTelemetry,
    error = SignalCoral,
    onError = ObsidianVoid,
    errorContainer = CoralContainer,
    onErrorContainer = ParchmentInk
)

private val FlashbackShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun FlashbackTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = FlashbackDarkColorScheme,
        typography = FlashbackTypography,
        shapes = FlashbackShapes,
        content = content
    )
}
