package com.foldstore.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = RoyalRed,
    onPrimary = Color.White,
    primaryContainer = RoyalRedContainer,
    onPrimaryContainer = RoyalOnRedContainer,
    secondary = RoyalGold,
    onSecondary = Color.White,
    secondaryContainer = RoyalGoldContainer,
    onSecondaryContainer = RoyalOnGoldContainer,
    tertiary = RoyalGold,
    onTertiary = Color.White,
    tertiaryContainer = RoyalGoldContainer,
    onTertiaryContainer = RoyalOnGoldContainer,
    background = RoyalBackground,
    onBackground = RoyalInk,
    surface = RoyalSurface,
    onSurface = RoyalInk,
    surfaceVariant = RoyalSurfaceAlt,
    onSurfaceVariant = RoyalMuted,
    outline = RoyalOutlineStrong,
    outlineVariant = RoyalOutline,
    surfaceContainerLowest = RoyalSurface,
    surfaceContainerLow = RoyalSurfaceAlt,
    surfaceContainer = RoyalSurface,
    surfaceContainerHigh = RoyalSurfaceAlt,
    surfaceContainerHighest = RoyalSurfaceAlt,
    inverseSurface = RoyalInk,
    inverseOnSurface = RoyalSurface,
    scrim = Color(0xFF1A0908),
)

private val DarkColors = darkColorScheme(
    primary = VelvetRed,
    onPrimary = Color(0xFF2B0607),
    primaryContainer = VelvetRedContainer,
    onPrimaryContainer = VelvetOnRedContainer,
    secondary = VelvetGold,
    onSecondary = Color(0xFF3A2500),
    secondaryContainer = VelvetGoldContainer,
    onSecondaryContainer = VelvetOnGoldContainer,
    tertiary = VelvetGold,
    onTertiary = Color(0xFF3A2500),
    tertiaryContainer = VelvetGoldContainer,
    onTertiaryContainer = VelvetOnGoldContainer,
    background = VelvetBackground,
    onBackground = VelvetInk,
    surface = VelvetSurface,
    onSurface = VelvetInk,
    surfaceVariant = VelvetSurfaceAlt,
    onSurfaceVariant = VelvetMuted,
    outline = VelvetOutlineStrong,
    outlineVariant = VelvetOutline,
    surfaceContainerLowest = VelvetBackground,
    surfaceContainerLow = VelvetSurface,
    surfaceContainer = VelvetSurface,
    surfaceContainerHigh = VelvetSurfaceAlt,
    surfaceContainerHighest = VelvetSurfaceAlt,
    inverseSurface = VelvetInk,
    inverseOnSurface = VelvetBackground,
    scrim = Color(0xFF000000),
)

@Composable
fun trustTierColor(tier: String, darkTheme: Boolean = isSystemInDarkTheme()): Color {
    return when (tier) {
        "verified" -> if (darkTheme) RankVerifiedDark else RankVerifiedLight
        "trusted" -> if (darkTheme) RankTrustedDark else RankTrustedLight
        "fresh" -> if (darkTheme) RankFreshDark else RankFreshLight
        else -> if (darkTheme) VelvetMuted else RoyalMuted
    }
}

@Composable
fun starBadgeColor(darkTheme: Boolean = isSystemInDarkTheme()): Color =
    if (darkTheme) RankVerifiedDark else RankVerifiedLight

@Composable
fun FoldStoreTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = FoldTypography,
        content = content,
    )
}
