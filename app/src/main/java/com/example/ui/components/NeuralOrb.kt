package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.OrbMode
import com.example.ui.theme.HairlineBright
import com.example.ui.theme.NeuralAqua
import com.example.ui.theme.NeuralCyan
import com.example.ui.theme.NeuralIndigo
import com.example.ui.theme.NeuralSky
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.PanelDark
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class OrbitParticle(
    val radiusFactor: Float,
    val angleOffset: Float,
    val speed: Float,
    val sizeFactor: Float,
    val alpha: Float,
    val isCyan: Boolean,
)

private val ORB_PARTICLES = List(34) { idx ->
    OrbitParticle(
        radiusFactor = 0.30f + ((idx * 17) % 100) / 100f * 0.16f,
        angleOffset = (idx * 360f / 34f),
        speed = if (idx % 2 == 0) 1f else -0.7f,
        sizeFactor = 0.005f + ((idx * 7) % 10) / 10f * 0.007f,
        alpha = 0.25f + ((idx * 13) % 10) / 10f * 0.55f,
        isCyan = idx % 3 != 0,
    )
}

@Composable
fun NeuralOrb(
    mode: OrbMode,
    modifier: Modifier = Modifier,
    size: Dp = 216.dp,
    description: String = "Sanya neural orb",
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sanya_orb")

    val rotationFast by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mode) {
                    OrbMode.LISTENING -> 2600
                    OrbMode.THINKING -> 2200
                    OrbMode.SPEAKING -> 3800
                    OrbMode.IDLE -> 9500
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "rotation_fast",
    )

    val rotationSlow by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mode) {
                    OrbMode.LISTENING -> 3800
                    OrbMode.THINKING -> 3200
                    OrbMode.SPEAKING -> 5200
                    OrbMode.IDLE -> 14000
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "rotation_slow",
    )

    val breathe by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = when (mode) {
            OrbMode.LISTENING -> 1.07f
            OrbMode.SPEAKING -> 1.06f
            OrbMode.THINKING -> 1.03f
            OrbMode.IDLE -> 1.02f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mode) {
                    OrbMode.LISTENING -> 720
                    OrbMode.SPEAKING -> 580
                    OrbMode.THINKING -> 900
                    OrbMode.IDLE -> 2600
                },
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathe",
    )

    val wavePulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_pulse",
    )

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = description },
    ) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val baseRadius = this.size.minDimension * 0.34f * breathe
        val glowAlphaMultiplier = when (mode) {
            OrbMode.LISTENING -> 1.35f
            OrbMode.SPEAKING -> 1.25f
            OrbMode.THINKING -> 1.18f
            OrbMode.IDLE -> 1.0f
        }

        // Expanding pulse ripple when listening or speaking
        if (mode == OrbMode.LISTENING || mode == OrbMode.SPEAKING) {
            val rippleRadius = baseRadius * (1.02f + wavePulse * 0.42f)
            val rippleAlpha = (1f - wavePulse) * 0.42f
            drawCircle(
                color = if (mode == OrbMode.LISTENING) NeuralCyan.copy(alpha = rippleAlpha)
                else NeuralViolet.copy(alpha = rippleAlpha),
                radius = rippleRadius,
                center = center,
                style = Stroke(width = 1.8.dp.toPx()),
            )
        }

        // Outer ambient atmospheric glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    NeuralAqua.copy(alpha = (0.26f * glowAlphaMultiplier).coerceAtMost(0.45f)),
                    NeuralViolet.copy(alpha = (0.16f * glowAlphaMultiplier).coerceAtMost(0.32f)),
                    Color.Transparent,
                ),
                center = center,
                radius = baseRadius * 1.65f,
            ),
            radius = baseRadius * 1.65f,
            center = center,
        )

        // Subtle inner luminous sphere shell
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    NeuralSky.copy(alpha = 0.08f * glowAlphaMultiplier),
                    NeuralIndigo.copy(alpha = 0.14f * glowAlphaMultiplier),
                    Color.Transparent,
                ),
                center = center,
                radius = baseRadius * 1.02f,
            ),
            radius = baseRadius * 1.02f,
            center = center,
        )

        // Draw delicate stardust orbiting particles
        val angleRadScale = PI / 180.0
        for (p in ORB_PARTICLES) {
            val angle = (p.angleOffset + rotationFast * p.speed * 0.5f) * angleRadScale
            val dist = this.size.minDimension * p.radiusFactor * breathe
            val px = center.x + (cos(angle) * dist).toFloat()
            val py = center.y + (sin(angle) * dist * 0.92f).toFloat()
            drawCircle(
                color = (if (p.isCyan) NeuralCyan else NeuralViolet).copy(
                    alpha = (p.alpha * glowAlphaMultiplier).coerceAtMost(0.95f)
                ),
                radius = this.size.minDimension * p.sizeFactor,
                center = Offset(px, py),
            )
        }

        // Luminous intertwined orbital rings matching mockup
        drawGlowingOrbitRing(
            center = center,
            rx = baseRadius * 1.02f,
            ry = baseRadius * 0.64f,
            rotationDegrees = rotationFast + 26f,
            colors = listOf(NeuralCyan, NeuralSky, NeuralViolet, NeuralCyan),
            coreWidth = this.size.minDimension * 0.013f,
            glowAlpha = 0.34f * glowAlphaMultiplier,
        )

        drawGlowingOrbitRing(
            center = center,
            rx = baseRadius * 0.98f,
            ry = baseRadius * 0.68f,
            rotationDegrees = rotationSlow - 38f,
            colors = listOf(NeuralViolet, NeuralIndigo, NeuralCyan, NeuralViolet),
            coreWidth = this.size.minDimension * 0.012f,
            glowAlpha = 0.30f * glowAlphaMultiplier,
        )

        drawGlowingOrbitRing(
            center = center,
            rx = baseRadius * 0.92f,
            ry = baseRadius * 0.72f,
            rotationDegrees = rotationFast * 0.75f + 88f,
            colors = listOf(NeuralAqua, NeuralCyan, NeuralViolet, NeuralAqua),
            coreWidth = this.size.minDimension * 0.010f,
            glowAlpha = 0.28f * glowAlphaMultiplier,
        )

        drawGlowingOrbitRing(
            center = center,
            rx = baseRadius * 1.12f,
            ry = baseRadius * 0.42f,
            rotationDegrees = rotationSlow * 0.5f + 12f,
            colors = listOf(
                NeuralCyan.copy(alpha = 0.55f),
                NeuralViolet.copy(alpha = 0.4f),
                Color.Transparent,
                NeuralCyan.copy(alpha = 0.55f),
            ),
            coreWidth = this.size.minDimension * 0.005f,
            glowAlpha = 0.16f * glowAlphaMultiplier,
        )
    }
}

private fun DrawScope.drawGlowingOrbitRing(
    center: Offset,
    rx: Float,
    ry: Float,
    rotationDegrees: Float,
    colors: List<Color>,
    coreWidth: Float,
    glowAlpha: Float,
) {
    val topLeft = Offset(center.x - rx, center.y - ry)
    val ovalSize = Size(rx * 2f, ry * 2f)
    val brush = Brush.sweepGradient(colors = colors, center = center)

    withTransform({
        rotate(degrees = rotationDegrees, pivot = center)
    }) {
        // Outer soft bloom halo
        drawOval(
            brush = brush,
            topLeft = topLeft,
            size = ovalSize,
            alpha = glowAlpha.coerceAtMost(0.55f),
            style = Stroke(width = coreWidth * 5.2f, cap = StrokeCap.Round),
        )
        // Mid glow layer
        drawOval(
            brush = brush,
            topLeft = topLeft,
            size = ovalSize,
            alpha = (glowAlpha * 1.55f).coerceAtMost(0.75f),
            style = Stroke(width = coreWidth * 2.6f, cap = StrokeCap.Round),
        )
        // Crisp glowing core filament
        drawOval(
            brush = brush,
            topLeft = topLeft,
            size = ovalSize,
            alpha = 0.96f,
            style = Stroke(width = coreWidth, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun SanyaAvatarOrb(
    mode: OrbMode,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(shape)
            .background(PanelDark)
            .border(
                width = 1.dp,
                color = when (mode) {
                    OrbMode.LISTENING -> NeuralCyan.copy(alpha = 0.7f)
                    OrbMode.SPEAKING -> NeuralViolet.copy(alpha = 0.7f)
                    else -> HairlineBright.copy(alpha = 0.7f)
                },
                shape = shape,
            )
            .padding(2.dp),
    ) {
        NeuralOrb(
            mode = mode,
            size = 36.dp,
            modifier = Modifier.fillMaxSize(),
            description = "Sanya AI avatar",
        )
    }
}
