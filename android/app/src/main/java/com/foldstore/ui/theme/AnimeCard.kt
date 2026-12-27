package com.foldstore.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Bold Pop chunky card:
 * - Rounded 20dp surface with a 2dp ink border (light) / hairline (dark)
 * - Hard offset shadow drawn behind (solid ink rect shifted 4dp) — the
 *   neo-brutalist depth cue from the approved Bold Pop preview, 1:1 in
 *   Compose via drawBehind (no blur/glow shaders involved)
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
        accentColor.copy(alpha = 0.35f)
    } else {
        Color(0xFF1D1235)
    }
    val hardShadowColor = if (dark) Color.Black.copy(alpha = 0.55f) else Color(0xFF1D1235)

    Box(
        modifier = modifier.drawBehind {
            drawRoundRect(
                color = hardShadowColor,
                topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                size = size,
                cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
            )
        }
    ) {
        Surface(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(if (dark) 1.dp else 2.dp, borderColor),
            shadowElevation = if (dark) 2.dp else 0.dp,
        ) {
            Box(content = content)
        }
    }
}
