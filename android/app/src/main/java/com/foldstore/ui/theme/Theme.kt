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
    secondary = CyberCyan,
    background = SakuraBackground,
    onBackground = SakuraInk,
    surface = SakuraSurface,
    onSurface = SakuraInk,
    surfaceVariant = SakuraSurfaceAlt,
    onSurfaceVariant = SakuraMuted,
    outlineVariant = SakuraOutline,
)

private val DarkColors = darkColorScheme(
    primary = SakuraPinkDark,
    onPrimary = Color(0xFF120814),
    secondary = CyberCyanDark,
    background = TokyoBackground,
    onBackground = TokyoInk,
    surface = TokyoSurface,
    onSurface = TokyoInk,
    surfaceVariant = TokyoSurfaceAlt,
    onSurfaceVariant = TokyoMuted,
    outlineVariant = TokyoOutline,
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
