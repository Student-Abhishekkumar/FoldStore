package com.foldstore.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp

/**
 * Crisp Anime Cel-Shaded card:
 * - Solid hard offset shadow (manga/cel aesthetic, zero blurry lag)
 * - Clean ink border
 * - Subtle diagonal speed-ribbon accent corner colored by Rank tier
 */
@Composable
fun AnimeCard(
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(12.dp)
    val shadowColor = if (dark) accentColor.copy(alpha = 0.45f) else Color(0xFF1E1B2E)

    Box(modifier = modifier) {
        // Hard cel-shaded offset shadow layer
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 3.dp, y = 4.dp)
                .clip(shape)
                .background(shadowColor),
        )
        Surface(
            modifier = Modifier
                .clickable(onClick = onClick)
                .drawWithContent {
                    drawContent()
                    // Crisp diagonal anime speed-slash corner ribbon
                    val w = size.width
                    val stripe = Path().apply {
                        moveTo(w - 28.dp.toPx(), 0f)
                        lineTo(w - 14.dp.toPx(), 0f)
                        lineTo(w, 14.dp.toPx())
                        lineTo(w, 28.dp.toPx())
                        close()
                    }
                    drawPath(stripe, color = accentColor.copy(alpha = 0.85f))
                },
            shape = shape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Box(content = content)
        }
    }
}
