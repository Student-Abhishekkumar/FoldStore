package com.foldstore.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = SakuraPink,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4EF),
    onPrimaryContainer = Color(0xFF5E0B33),
    secondary = CyberCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDF5FA),
    onSecondaryContainer = Color(0xFF06424F),
    tertiary = SakuraSuccess,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD8F3EE),
    onTertiaryContainer = Color(0xFF063E37),
    background = SakuraBackground,
    onBackground = SakuraInk,
    surface = SakuraSurface,
    onSurface = SakuraInk,
    surfaceVariant = SakuraSurfaceAlt,
    onSurfaceVariant = SakuraMuted,
    outline = SakuraOutlineStrong,
    outlineVariant = SakuraOutline,
    surfaceContainerLowest = SakuraSurface,
    surfaceContainerLow = SakuraSurfaceAlt,
    surfaceContainer = SakuraSurface,
    surfaceContainerHigh = SakuraSurfaceAlt,
    surfaceContainerHighest = SakuraSurfaceAlt,
    inverseSurface = SakuraInk,
    inverseOnSurface = SakuraSurface,
    scrim = Color(0xFF140F26),
)

private val DarkColors = darkColorScheme(
    primary = SakuraPinkDark,
    onPrimary = Color(0xFF1B0610),
    primaryContainer = Color(0xFF4A0F2E),
    onPrimaryContainer = Color(0xFFFFD9E7),
    secondary = CyberCyanDark,
    onSecondary = Color(0xFF062B33),
    secondaryContainer = Color(0xFF0B3E4A),
    onSecondaryContainer = Color(0xFFC9F6FF),
    tertiary = TokyoSuccess,
    onTertiary = Color(0xFF042F29),
    tertiaryContainer = Color(0xFF0C443B),
    onTertiaryContainer = Color(0xFFC8F7EE),
    background = TokyoBackground,
    onBackground = TokyoInk,
    surface = TokyoSurface,
    onSurface = TokyoInk,
    surfaceVariant = TokyoSurfaceAlt,
    onSurfaceVariant = TokyoMuted,
    outline = TokyoOutlineStrong,
    outlineVariant = TokyoOutline,
    surfaceContainerLowest = TokyoBackground,
    surfaceContainerLow = TokyoSurface,
    surfaceContainer = TokyoSurface,
    surfaceContainerHigh = TokyoSurfaceAlt,
    surfaceContainerHighest = TokyoSurfaceAlt,
    inverseSurface = TokyoInk,
    inverseOnSurface = TokyoBackground,
    scrim = Color(0xFF000000),
)

@Composable
fun trustTierColor(tier: String, darkTheme: Boolean = isSystemInDarkTheme()): Color {
    return when (tier) {
        "verified" -> if (darkTheme) CyberCyanDark else CyberCyan
        "trusted" -> if (darkTheme) RankVioletDark else RankViolet
        "fresh" -> if (darkTheme) StarGoldDark else StarGold
        else -> if (darkTheme) TokyoMuted else SakuraMuted
    }
}

@Composable
fun starBadgeColor(darkTheme: Boolean = isSystemInDarkTheme()): Color =
    if (darkTheme) StarGoldDark else StarGold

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
