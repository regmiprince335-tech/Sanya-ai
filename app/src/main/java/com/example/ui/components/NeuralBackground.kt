package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DeepGlowCenter
import com.example.ui.theme.DeepGlowTop
import com.example.ui.theme.NeuralCyan
import com.example.ui.theme.NeuralIndigo
import com.example.ui.theme.NeuralSky
import com.example.ui.theme.SubtleGridLine
import com.example.ui.theme.VoidBackground

@Composable
fun NeuralBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Base void dark canvas
            drawRect(color = VoidBackground)

            // Subtle deep blue top atmospheric glow
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        DeepGlowTop.copy(alpha = 0.92f),
                        NeuralIndigo.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.10f),
                    radius = size.width * 0.95f,
                )
            )

            // Soft central aura behind the hero orb
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        DeepGlowCenter.copy(alpha = 0.70f),
                        NeuralSky.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.34f),
                    radius = size.width * 0.78f,
                )
            )

            // Faint bottom cyan/violet ambient sheen
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        NeuralCyan.copy(alpha = 0.07f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.32f, size.height * 0.94f),
                    radius = size.width * 0.72f,
                )
            )

            // Futuristic faint precision grid overlay matching mockup
            val cellSize = 46.dp.toPx()
            val strokeWidth = 0.8.dp.toPx()
            var x = 0f
            while (x <= size.width) {
                drawLine(
                    color = SubtleGridLine,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = strokeWidth,
                )
                x += cellSize
            }
            var y = 0f
            while (y <= size.height) {
                drawLine(
                    color = SubtleGridLine,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = strokeWidth,
                )
                y += cellSize
            }
        }
        content()
    }
}
