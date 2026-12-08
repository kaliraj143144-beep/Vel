package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VelLightColorScheme = lightColorScheme(
    primary = VelRoyalBlue,
    onPrimary = VelPureWhite,
    primaryContainer = VelBlueprintSky,
    onPrimaryContainer = VelDeepNavy,
    secondary = VelCyanInk,
    onSecondary = VelPureWhite,
    secondaryContainer = VelCyanContainer,
    onSecondaryContainer = VelCyanDark,
    tertiary = VelEmeraldTrust,
    onTertiary = VelPureWhite,
    tertiaryContainer = VelEmeraldContainer,
    onTertiaryContainer = VelEmeraldDark,
    background = VelPaperBackground,
    onBackground = VelInkPrimary,
    surface = VelPureWhite,
    onSurface = VelInkPrimary,
    surfaceVariant = VelSurfaceVariant,
    onSurfaceVariant = VelInkSecondary,
    outline = VelHairlineBorder,
    outlineVariant = VelSurfaceVariant,
    error = VelDangerRed,
    onError = VelPureWhite,
    errorContainer = VelDangerContainer,
    onErrorContainer = VelDangerRed
)

private val VelDarkColorScheme = darkColorScheme(
    primary = VelDarkPrimary,
    onPrimary = VelDarkOnPrimary,
    primaryContainer = VelDarkPrimaryContainer,
    onPrimaryContainer = VelBlueprintSky,
    secondary = VelCyanInk,
    onSecondary = VelPureWhite,
    secondaryContainer = VelCyanDark,
    onSecondaryContainer = VelCyanContainer,
    tertiary = VelEmeraldTrust,
    onTertiary = VelPureWhite,
    tertiaryContainer = VelEmeraldDark,
    onTertiaryContainer = VelEmeraldContainer,
    background = VelDarkBackground,
    onBackground = VelDarkText,
    surface = VelDarkSurface,
    onSurface = VelDarkText,
    surfaceVariant = VelDarkSurfaceVariant,
    onSurfaceVariant = VelDarkTextMuted,
    outline = VelDarkOutline,
    outlineVariant = VelDarkSurfaceVariant,
    error = VelDangerRed,
    onError = VelPureWhite,
    errorContainer = VelDangerContainer,
    onErrorContainer = VelDangerRed
)

val VelShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VelXeroxTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) VelDarkColorScheme else VelLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = VelShapes,
        content = content
    )
}
