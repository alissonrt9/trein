package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NeutralGlassColorScheme = darkColorScheme(
    primary = TextWhite,
    onPrimary = TextOnWhite,
    primaryContainer = SmokedGlassDark,
    onPrimaryContainer = TextWhite,
    secondary = TextWhiteSecondary,
    onSecondary = TextOnWhite,
    secondaryContainer = SmokedGlassDark,
    onSecondaryContainer = TextWhite,
    tertiary = TextWhiteMuted,
    onTertiary = TextOnWhite,
    background = PureBlack,
    onBackground = TextWhite,
    surface = ObsidianBg,
    onSurface = TextWhite,
    surfaceVariant = SmokedGlassDark,
    onSurfaceVariant = TextWhiteSecondary,
    outline = GlassRimSoft,
    outlineVariant = GlassRimSoft,
    error = TextWhite,
    onError = TextOnWhite,
)

private val OneUiShapes = Shapes(
    small = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(26.dp),
    large = RoundedCornerShape(32.dp),
)

@Composable
fun MeuTreinoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NeutralGlassColorScheme,
        typography = AppTypography,
        shapes = OneUiShapes,
        content = content,
    )
}
