package com.foldstore.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Soft elevated card:
 * - Rounded 20dp surface with a hairline border
 * - Gentle shadow instead of the old hard cel-shaded offset layer
 * - Rank accent tinted subtly into the border (no corner ribbon)
 */
@Composable
fun AnimeCard(
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(20.dp)
    val borderColor = if (dark) {
        accentColor.copy(alpha = 0.26f)
    } else {
        accentColor.copy(alpha = 0.18f)
    }

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (dark) 2.dp else 4.dp,
    ) {
        Box(content = content)
    }
}
