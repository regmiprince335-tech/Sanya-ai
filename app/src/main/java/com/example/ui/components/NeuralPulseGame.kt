package com.example.ui.components

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.NeuralAqua
import com.example.ui.theme.NeuralCyan
import com.example.ui.theme.NeuralIndigo
import com.example.ui.theme.NeuralViolet
import com.example.ui.theme.PanelDark
import com.example.ui.theme.TextOnGradient
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private enum class GamePhase {
    TITLE,
    PLAYING,
    PAUSED,
    GAME_OVER,
}

private data class PulseOrb(
    val id: Int,
    var x: Float,
    var y: Float,
    var radius: Float,
    var life: Float,
    var maxLife: Float,
    val isGlitch: Boolean,
    val isViolet: Boolean,
)

private data class SparkParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val color: Color,
)

@Composable
fun NeuralPulseGameOverlay(
    bestScore: Int,
    onScoreCommitted: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var phase by remember { mutableStateOf(GamePhase.TITLE) }
    var score by remember { mutableIntStateOf(0) }
    var lives by remember { mutableIntStateOf(3) }
    var combo by remember { mutableIntStateOf(1) }
    var muted by remember { mutableStateOf(false) }
    var arenaSize by remember { mutableStateOf(IntSize.Zero) }
    var hitFlashAlpha by remember { mutableStateOf(0f) }
    var frameTick by remember { mutableIntStateOf(0) }

    val orbs = remember { mutableStateListOf<PulseOrb>() }
    val particles = remember { mutableStateListOf<SparkParticle>() }
    var nextId by remember { mutableIntStateOf(0) }

    val toneGenerator = remember {
        try {
            ToneGenerator(AudioManager.STREAM_MUSIC, 45)
        } catch (_: Exception) {
            null
        }
    }

    DisposableEffect(toneGenerator) {
        onDispose {
            try {
                toneGenerator?.release()
            } catch (_: Exception) {
            }
        }
    }

    fun playTone(tone: Int, durationMs: Int) {
        if (muted) return
        try {
            toneGenerator?.startTone(tone, durationMs)
        } catch (_: Exception) {
        }
    }

    fun spawnBurst(x: Float, y: Float, color: Color) {
        repeat(12) { i ->
            val angle = (i * 30f + Random.nextFloat() * 20f) * (Math.PI / 180.0)
            val speed = 120f + Random.nextFloat() * 240f
            particles.add(
                SparkParticle(
                    x = x,
                    y = y,
                    vx = (cos(angle) * speed).toFloat(),
                    vy = (sin(angle) * speed).toFloat(),
                    life = 0.45f,
                    color = color,
                )
            )
        }
    }

    fun startGame() {
        orbs.clear()
        particles.clear()
        score = 0
        lives = 3
        combo = 1
        hitFlashAlpha = 0f
        phase = GamePhase.PLAYING
    }

    // 60fps simulation loop
    LaunchedEffect(phase, arenaSize) {
        if (phase != GamePhase.PLAYING || arenaSize.width == 0 || arenaSize.height == 0) return@LaunchedEffect
        var lastNanos = 0L
        var spawnTimer = 0f
        while (phase == GamePhase.PLAYING) {
            withFrameNanos { nanos ->
                val rawDt = if (lastNanos == 0L) 0.016f else (nanos - lastNanos) / 1_000_000_000f
                val dt = rawDt.coerceIn(0f, 0.05f)
                lastNanos = nanos

                hitFlashAlpha = (hitFlashAlpha - dt * 2.8f).coerceAtLeast(0f)

                val spawnInterval = (1.05f - score * 0.0025f).coerceAtLeast(0.42f)
                spawnTimer -= dt
                if (spawnTimer <= 0f && orbs.size < 7) {
                    spawnTimer = spawnInterval
                    val margin = 90f
                    val isGlitch = Random.nextFloat() < 0.24f && score >= 20
                    val radius = if (isGlitch) 42f else (46f + Random.nextFloat() * 14f)
                    val maxLife = (2.6f - score * 0.004f).coerceAtLeast(1.15f)
                    orbs.add(
                        PulseOrb(
                            id = nextId++,
                            x = margin + Random.nextFloat() * (arenaSize.width - margin * 2f).coerceAtLeast(40f),
                            y = margin + Random.nextFloat() * (arenaSize.height - margin * 2f).coerceAtLeast(40f),
                            radius = radius,
                            life = maxLife,
                            maxLife = maxLife,
                            isGlitch = isGlitch,
                            isViolet = Random.nextBoolean(),
                        )
                    )
                }

                val orbIter = orbs.iterator()
                while (orbIter.hasNext()) {
                    val o = orbIter.next()
                    o.life -= dt
                    if (o.life <= 0f) {
                        orbIter.remove()
                        if (!o.isGlitch) {
                            combo = 1
                            lives -= 1
                            hitFlashAlpha = 0.35f
                            playTone(ToneGenerator.TONE_PROP_NACK, 90)
                            if (lives <= 0) {
                                phase = GamePhase.GAME_OVER
                                onScoreCommitted(score)
                            }
                        }
                    }
                }

                val pIter = particles.iterator()
                while (pIter.hasNext()) {
                    val p = pIter.next()
                    p.x += p.vx * dt
                    p.y += p.vy * dt
                    p.life -= dt
                    if (p.life <= 0f) pIter.remove()
                }
                frameTick++
            }
        }
    }

    NeuralBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Top HUD bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Neural Pulse",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    Text(
                        text = "LVL ${1 + score / 150}  •  $score  •  BEST ${maxOf(bestScore, score)}  •  x$combo",
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.4.sp),
                        color = NeuralCyan,
                        maxLines = 1,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(3) { i ->
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(if (i < lives) NeuralCyan else ErrorRed.copy(alpha = 0.25f)),
                        )
                    }
                }

                if (phase == GamePhase.PLAYING || phase == GamePhase.PAUSED) {
                    IconButton(
                        onClick = {
                            phase = if (phase == GamePhase.PLAYING) GamePhase.PAUSED else GamePhase.PLAYING
                        },
                        modifier = Modifier.testTag("pause_game_button"),
                    ) {
                        Icon(
                            imageVector = if (phase == GamePhase.PAUSED) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (phase == GamePhase.PAUSED) "Resume game" else "Pause game",
                            tint = NeuralCyan,
                        )
                    }
                }

                IconButton(onClick = { muted = !muted }) {
                    Icon(
                        imageVector = if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Toggle game audio",
                        tint = TextSecondary,
                    )
                }

                IconButton(
                    onClick = {
                        if (score > bestScore) onScoreCommitted(score)
                        onClose()
                    },
                    modifier = Modifier.testTag("close_game_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close game",
                        tint = TextPrimary,
                    )
                }
            }

            // Full-bleed interactive game arena
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { arenaSize = it }
                    .pointerInput(phase) {
                        if (phase != GamePhase.PLAYING) return@pointerInput
                        detectTapGestures { offset ->
                            val hit = orbs.firstOrNull { orb ->
                                hypot(offset.x - orb.x, offset.y - orb.y) <= orb.radius + 34f
                            }
                            if (hit != null) {
                                orbs.remove(hit)
                                if (hit.isGlitch) {
                                    combo = 1
                                    lives -= 1
                                    hitFlashAlpha = 0.45f
                                    spawnBurst(hit.x, hit.y, ErrorRed)
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    playTone(ToneGenerator.TONE_SUP_ERROR, 140)
                                    if (lives <= 0) {
                                        phase = GamePhase.GAME_OVER
                                        onScoreCommitted(score)
                                    }
                                } else {
                                    score += 10 * combo
                                    combo = (combo + 1).coerceAtMost(5)
                                    val color = if (hit.isViolet) NeuralViolet else NeuralAqua
                                    spawnBurst(hit.x, hit.y, color)
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    playTone(ToneGenerator.TONE_PROP_ACK, 55)
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Read frameTick so Canvas invalidates at 60fps
                    @Suppress("UNUSED_EXPRESSION")
                    frameTick

                    if (hitFlashAlpha > 0f) {
                        drawRect(ErrorRed.copy(alpha = hitFlashAlpha * 0.35f))
                    }

                    orbs.forEach { orb ->
                        val ratio = (orb.life / orb.maxLife).coerceIn(0f, 1f)
                        val color = when {
                            orb.isGlitch -> ErrorRed
                            orb.isViolet -> NeuralViolet
                            else -> NeuralCyan
                        }
                        val center = Offset(orb.x, orb.y)
                        val r = orb.radius * (0.65f + ratio * 0.35f)

                        // Soft radial aura
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(color.copy(alpha = 0.42f), Color.Transparent),
                                center = center,
                                radius = r * 1.9f,
                            ),
                            radius = r * 1.9f,
                            center = center,
                        )

                        // Outer countdown ring
                        drawCircle(
                            color = color.copy(alpha = 0.9f),
                            radius = r,
                            center = center,
                            style = Stroke(width = 3.dp.toPx()),
                        )

                        // Inner core
                        drawCircle(
                            color = if (orb.isGlitch) ErrorRed.copy(alpha = 0.72f) else color.copy(alpha = 0.32f),
                            radius = r * 0.56f,
                            center = center,
                        )
                    }

                    particles.forEach { p ->
                        drawCircle(
                            color = p.color.copy(alpha = (p.life / 0.45f).coerceIn(0f, 1f)),
                            radius = 4.dp.toPx() * (p.life / 0.45f),
                            center = Offset(p.x, p.y),
                        )
                    }
                }

                if (phase == GamePhase.TITLE) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = PanelDark.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.padding(28.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Neural Pulse",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Tap glowing cyan & violet orbs before they fade.\nAvoid red glitch pulses.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(22.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(Brush.linearGradient(listOf(NeuralViolet, NeuralIndigo, NeuralCyan))),
                            ) {
                                Button(
                                    onClick = { startGame() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.Transparent,
                                        contentColor = TextOnGradient,
                                    ),
                                    modifier = Modifier.testTag("start_game_button"),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Start",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                        }
                    }
                }

                if (phase == GamePhase.PAUSED) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = PanelDark.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.padding(28.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Paused",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(Brush.linearGradient(listOf(NeuralViolet, NeuralCyan))),
                            ) {
                                Button(
                                    onClick = { phase = GamePhase.PLAYING },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.Transparent,
                                        contentColor = TextOnGradient,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Resume",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                        }
                    }
                }

                if (phase == GamePhase.GAME_OVER) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = PanelDark.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.padding(28.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Pulse Lost",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "$score",
                                style = MaterialTheme.typography.displaySmall.copy(fontSize = 44.sp),
                                color = NeuralCyan,
                            )
                            Text(
                                text = "Best: ${maxOf(bestScore, score)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(Brush.linearGradient(listOf(NeuralViolet, NeuralCyan))),
                            ) {
                                Button(
                                    onClick = { startGame() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.Transparent,
                                        contentColor = TextOnGradient,
                                    ),
                                    modifier = Modifier.testTag("retry_game_button"),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Play Again",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
