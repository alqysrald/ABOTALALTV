package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

val AbotalalColorScheme = darkColorScheme(
    primary = RoyalBlueBright,
    onPrimary = CrispWhite,
    primaryContainer = RoyalBlue,
    onPrimaryContainer = CrispWhite,
    secondary = RoyalGold,
    onSecondary = DeepNavyVoid,
    secondaryContainer = RoyalGoldMuted,
    onSecondaryContainer = CrispWhite,
    tertiary = CinemaRed,
    onTertiary = CrispWhite,
    tertiaryContainer = CinemaRedDeep,
    onTertiaryContainer = CrispWhite,
    background = DeepNavyVoid,
    onBackground = CrispWhite,
    surface = DeepNavySurface,
    onSurface = CrispWhite,
    surfaceVariant = DeepNavyCard,
    onSurfaceVariant = SoftSilver,
    surfaceContainer = DeepNavyCard,
    surfaceContainerHigh = DeepNavyElevated,
    outline = SubtleBorder,
    outlineVariant = SubtleBorder,
    error = CinemaRedSoft,
    onError = CrispWhite
)

private val ColorRoseTint = androidx.compose.ui.graphics.Color(0xFFFEE2E2)

val AbotalalLightColorScheme = lightColorScheme(
    primary = RoyalBlue,
    onPrimary = CrispWhite,
    primaryContainer = RoyalBlueBright,
    onPrimaryContainer = CrispWhite,
    secondary = RoyalGoldMuted,
    onSecondary = CrispWhite,
    secondaryContainer = IceCardAlt,
    onSecondaryContainer = InkDark,
    tertiary = CinemaRed,
    onTertiary = CrispWhite,
    tertiaryContainer = ColorRoseTint,
    onTertiaryContainer = CinemaRedDeep,
    background = IceCanvas,
    onBackground = InkDark,
    surface = IceCardSurface,
    onSurface = InkDark,
    surfaceVariant = IceCardAlt,
    onSurfaceVariant = InkMuted,
    surfaceContainer = IceCardSurface,
    surfaceContainerHigh = IceCardAlt,
    surfaceContainerHighest = IceCardAlt,
    outline = IceBorder,
    outlineVariant = IceBorder,
    error = CinemaRed,
    onError = CrispWhite
)

val AbotalalShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AbotalalTVTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = AbotalalColorScheme,
            typography = AbotalalTypography,
            shapes = AbotalalShapes,
            content = content
        )
    }
}
