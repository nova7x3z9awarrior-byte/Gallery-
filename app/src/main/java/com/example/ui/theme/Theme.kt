package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val LuminaDarkColorScheme = darkColorScheme(
    primary = AppleBlue,
    onPrimary = TextPrimary,
    secondary = FloatingPillSelected,
    onSecondary = TextPrimary,
    tertiary = AppleRose,
    onTertiary = TextPrimary,
    background = PureBlack,
    onBackground = TextPrimary,
    surface = PureBlack,
    onSurface = TextPrimary,
    surfaceVariant = TactileCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = BottomBarBlack,
    surfaceContainerHigh = TactileCard,
    surfaceContainerHighest = TactileCardElevated,
    outline = HairlineDivider,
    outlineVariant = HairlineDivider,
    error = AppleRed,
    onError = TextPrimary
)

val LuminaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LuminaGalleryTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LuminaDarkColorScheme,
        typography = LuminaTypography,
        shapes = LuminaShapes,
        content = content
    )
}
