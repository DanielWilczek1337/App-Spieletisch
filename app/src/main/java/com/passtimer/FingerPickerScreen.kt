package com.passtimer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

private const val COUNTDOWN_MS = 3000

private val FingerColors = listOf(
    Color(0xFFEF4444), Color(0xFF3B82F6), Color(0xFF22C55E), Color(0xFFFACC15),
    Color(0xFFA855F7), Color(0xFFF97316), Color(0xFF06B6D4), Color(0xFFEC4899),
    Color(0xFF84CC16), Color(0xFFF43F5E),
)

private data class Finger(val pos: Offset, val color: Color)

/**
 * Everyone puts a finger on the screen. Once at least two fingers have stayed put
 * for [COUNTDOWN_MS], one is picked at random. Lift all fingers to play again.
 */
@Composable
fun FingerPickerScreen() {
    val fingers = remember { mutableStateMapOf<Long, Finger>() }
    var winner by remember { mutableStateOf<Finger?>(null) }
    val countdown = remember { Animatable(0f) }
    val reveal = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current

    // Restart the countdown whenever a finger is added or lifted.
    val ids = fingers.keys.toSet()
    LaunchedEffect(ids, winner) {
        if (winner != null) return@LaunchedEffect
        countdown.snapTo(0f)
        if (ids.size < 2) return@LaunchedEffect
        countdown.animateTo(1f, tween(COUNTDOWN_MS, easing = LinearEasing))
        val picked = fingers.values.toList().random(Random)
        winner = picked
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    // Burst animation when someone is picked.
    LaunchedEffect(winner) {
        if (winner == null) return@LaunchedEffect
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }

    // Everyone let go after a pick → ready for the next round.
    LaunchedEffect(fingers.isEmpty(), winner) {
        if (fingers.isEmpty() && winner != null) {
            kotlinx.coroutines.delay(1500)
            if (fingers.isEmpty()) winner = null
        }
    }

    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "pulse",
    )
    val bg by animateColorAsState(
        winner?.color?.copy(alpha = 0.35f)?.compositeOverDark() ?: Color(0xFF0F1117),
        tween(600),
        label = "bg",
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(bg)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        for (change in event.changes) {
                            val id = change.id.value
                            if (change.pressed) {
                                val existing = fingers[id]
                                if (existing == null) {
                                    val used = fingers.values.map { it.color }.toSet()
                                    val color = FingerColors.firstOrNull { it !in used } ?: FingerColors.random()
                                    // New fingers can't join once someone has been picked.
                                    if (winner == null) fingers[id] = Finger(change.position, color)
                                } else {
                                    fingers[id] = existing.copy(pos = change.position)
                                }
                            } else {
                                fingers.remove(id)
                            }
                            change.consume()
                        }
                    }
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val base = 46.dp.toPx()
            val w = winner
            if (w == null) {
                fingers.values.forEach { f ->
                    val r = base * pulse
                    drawCircle(f.color.copy(alpha = 0.25f), r * 1.6f, f.pos)
                    drawCircle(f.color, r, f.pos)
                    if (countdown.value > 0f) {
                        val ring = r * 1.45f
                        drawArc(
                            color = Color.White,
                            startAngle = -90f,
                            sweepAngle = 360f * countdown.value,
                            useCenter = false,
                            topLeft = Offset(f.pos.x - ring, f.pos.y - ring),
                            size = androidx.compose.ui.geometry.Size(ring * 2, ring * 2),
                            style = Stroke(5.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                }
            } else {
                // Winner: a big ring bursts out, the finger stays highlighted.
                val t = reveal.value
                val maxR = size.maxDimension
                drawCircle(w.color.copy(alpha = 0.35f * (1f - t)), base + (maxR - base) * t, w.pos)
                drawCircle(w.color.copy(alpha = 0.3f), base * 2.2f * pulse, w.pos)
                drawCircle(w.color, base * 1.4f, w.pos)
                drawCircle(Color.White, base * 1.4f, w.pos, style = Stroke(6.dp.toPx()))
            }
        }

        val message = when {
            winner != null -> if (fingers.isEmpty()) "Get ready for another round…" else "You start! 🎉"
            fingers.size >= 2 -> "Hold still…"
            fingers.size == 1 -> "Waiting for more fingers…"
            else -> "Everyone put a finger\non the screen"
        }
        Text(
            message,
            color = Color.White.copy(alpha = if (fingers.isEmpty() || winner != null) 0.9f else 0.6f),
            fontSize = if (winner != null) 34.sp else 26.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(if (fingers.isEmpty() && winner == null) Alignment.Center else Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(24.dp),
        )
    }
}

/** Blends a translucent colour over the dark base so the background stays dark-ish. */
private fun Color.compositeOverDark(): Color {
    val base = Color(0xFF0F1117)
    return Color(
        red = red * alpha + base.red * (1 - alpha),
        green = green * alpha + base.green * (1 - alpha),
        blue = blue * alpha + base.blue * (1 - alpha),
    )
}
