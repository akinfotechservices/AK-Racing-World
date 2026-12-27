package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.TrophyGold
import com.example.ui.theme.VictoryEmerald

/**
 * Rich stylized poster illustration for World 5 (Adventure Island Racing).
 */
@Composable
fun IslandPosterArt(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Tropical sunset sky
        drawRect(
            Brush.verticalGradient(
                listOf(Color(0xFF1A2A6C), Color(0xFFFD6E6A), Color(0xFFFFC93C))
            )
        )
        // Setting sun
        drawCircle(Color(0xFFFFF3B0), radius = h * 0.30f, center = Offset(w * 0.72f, h * 0.56f))
        // Volcano silhouette
        drawPath(
            Path().apply {
                moveTo(w * 0.34f, h * 0.68f)
                lineTo(w * 0.52f, h * 0.28f)
                lineTo(w * 0.60f, h * 0.28f)
                lineTo(w * 0.78f, h * 0.68f)
                close()
            },
            color = Color(0xFF28213D)
        )
        // Glowing lava crest
        drawCircle(Color(0xFFFF7A1A).copy(alpha = 0.75f), radius = h * 0.08f, center = Offset(w * 0.56f, h * 0.28f))
        // Turquoise ocean
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF0096C7), Color(0xFF005B84))),
            topLeft = Offset(0f, h * 0.62f),
            size = Size(w, h * 0.38f)
        )
        // Sandy curved island road
        drawPath(
            Path().apply {
                moveTo(0f, h * 0.78f)
                quadraticTo(w * 0.45f, h * 0.58f, w, h * 0.72f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            },
            color = Color(0xFFE7C27D)
        )
        // Swaying palms
        drawLine(Color(0xFF4A2E1B), Offset(w * 0.14f, h * 0.85f), Offset(w * 0.18f, h * 0.36f), strokeWidth = 10f)
        drawCircle(VictoryEmerald, 28f, Offset(w * 0.15f, h * 0.34f))
        drawCircle(Color(0xFF0E7C47), 22f, Offset(w * 0.22f, h * 0.38f))

        // Rally buggy silhouette
        drawRoundRect(Color(0xFFFF3B5C), Offset(w * 0.52f, h * 0.69f), Size(64f, 24f), CornerRadius(8f, 8f))
        drawCircle(Color(0xFF0B101B), 12f, Offset(w * 0.55f, h * 0.84f))
        drawCircle(Color(0xFF0B101B), 12f, Offset(w * 0.61f, h * 0.84f))
        // Gleaming treasure chest
        drawRoundRect(TrophyGold, Offset(w * 0.80f, h * 0.74f), Size(32f, 22f), CornerRadius(4f, 4f))
        drawCircle(NitroCyan, 5f, Offset(w * 0.84f, h * 0.80f))
    }
}
