package com.passtimer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val SPIN_MS = 7000

// Radii as fractions of the wheel radius
private const val TRACK_R = 0.93f   // where the marble rolls along the rim
private const val WHEEL_R = 0.86f   // edge of the coloured wheel
private const val POCKET_IN = 0.70f // inner edge of the pocket band
private const val POCKET_R = 0.78f  // where the marble rests in a pocket

/**
 * One spin: wheel turns clockwise, marble runs counter-clockwise on the rim,
 * drops into the winner's pocket and is then carried along by the wheel.
 */
private data class Spin(
    val wheelFrom: Float,
    val wheelTo: Float,
    val marbleFrom: Float,
    val marbleTo: Float,
    /** Marble angle relative to the wheel once it sits in the pocket. */
    val pocketRel: Float,
    val startInPocket: Boolean,
)

@Composable
fun RouletteScreen(games: List<String>, onEditGames: () -> Unit, onPlay: (String) -> Unit) {
    val progress = remember { Animatable(1f) }
    var spin by remember { mutableStateOf<Spin?>(null) }
    var result by remember(games) { mutableStateOf<Int?>(null) }
    var spinning by remember { mutableStateOf(false) }
    var recorded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val textMeasurer = rememberTextMeasurer()

    fun startSpin() {
        if (spinning || games.size < 2) return
        val n = games.size
        val seg = 360f / n
        val winner = Random.nextInt(n)
        val prev = spin

        val wheelFrom = (prev?.wheelTo ?: 0f) % 360f
        val wheelTo = wheelFrom + 360f * 3 + Random.nextFloat() * 360f
        // Land somewhere inside the pocket, not always dead centre.
        val pocketRel = (winner + 0.5f) * seg + (Random.nextFloat() - 0.5f) * seg * 0.4f
        val marbleFrom = (prev?.marbleTo ?: -90f) % 360f
        val target = wheelTo + pocketRel
        val d = (((marbleFrom - target) % 360f) + 360f) % 360f
        val marbleTo = marbleFrom - 360f * 6 - d // ≡ target (mod 360), 6+ turns counter-clockwise

        spin = Spin(wheelFrom, wheelTo, marbleFrom, marbleTo, pocketRel, startInPocket = prev != null)
        result = null
        recorded = false
        spinning = true
        scope.launch {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(SPIN_MS, easing = LinearEasing))
            spinning = false
            result = winner
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF14593F), Color(0xFF07261B))))
            .safeDrawingPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("Game Roulette", color = Color(0xFFFACC15), fontSize = 28.sp, fontWeight = FontWeight.Bold)

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = ::startSpin,
                ),
        ) {
            drawRoulette(games, spin, progress.value, result, textMeasurer)
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = when {
                    spinning -> "Rien ne va plus…"
                    result != null -> games.getOrNull(result!!) ?: ""
                    else -> "Tap the wheel to spin"
                },
                color = if (result != null && !spinning) Color(0xFFFACC15) else Color.White,
                fontSize = if (result != null && !spinning) 36.sp else 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            if (result != null && !spinning) {
                Text("Tap the wheel to spin again", color = Color.White.copy(alpha = 0.7f), fontSize = 16.sp)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        games.getOrNull(result!!)?.let(onPlay)
                        recorded = true
                    },
                    enabled = !recorded,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFACC15),
                        contentColor = Color.Black,
                    ),
                ) {
                    Text(
                        if (recorded) "Saved to history ✓" else "✓ We play this",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedButton(onClick = onEditGames, enabled = !spinning) {
                Text("Edit games", color = Color.White, fontSize = 18.sp)
            }
        }
    }
}

private fun DrawScope.drawRoulette(
    games: List<String>,
    spin: Spin?,
    t: Float,
    result: Int?,
    textMeasurer: TextMeasurer,
) {
    val n = games.size.coerceAtLeast(1)
    val seg = 360f / n
    val c = center
    val r = size.minDimension / 2f

    // ---- angles & marble position for this frame ----
    val wheelAngle: Float
    val marbleAngle: Float
    val marbleRadius: Float
    if (spin == null) {
        wheelAngle = 0f
        marbleAngle = -90f
        marbleRadius = TRACK_R
    } else {
        wheelAngle = lerp(spin.wheelFrom, spin.wheelTo, easeOutCubic(t))
        // Free-rolling marble on the rim
        val free = lerp(spin.marbleFrom, spin.marbleTo, easeOutQuart(t))
        // Marble sitting in its pocket, riding with the wheel (offset by whole turns so it meets `free` at t=1)
        val turns = spin.marbleTo - (spin.wheelTo + spin.pocketRel)
        val locked = wheelAngle + spin.pocketRel + turns
        marbleAngle = lerp(free, locked, smoothstep(0.70f, 0.92f, t))

        marbleRadius = when {
            t < 0.08f && spin.startInPocket -> lerp(POCKET_R, TRACK_R, easeOutCubic(t / 0.08f))
            t < 0.62f -> TRACK_R
            t < 0.88f -> lerp(TRACK_R, POCKET_R, easeOutBounce((t - 0.62f) / 0.26f))
            else -> POCKET_R
        }
    }

    // ---- outer wooden rim & marble track ----
    drawCircle(Brush.radialGradient(listOf(Color(0xFF8B5A2B), Color(0xFF3B2412)), c, r), r, c)
    drawCircle(Color(0xFF1C120A), r * 0.995f, c, style = Stroke(r * 0.01f))
    drawCircle(Color(0xFF2A1A0E), r * (WHEEL_R + 0.02f), c)
    drawCircle(Color(0xFFD4AF37), r * (WHEEL_R + 0.015f), c, style = Stroke(r * 0.012f))

    // ---- spinning wheel ----
    val wheelTopLeft = Offset(c.x - r * WHEEL_R, c.y - r * WHEEL_R)
    val wheelSize = Size(2 * r * WHEEL_R, 2 * r * WHEEL_R)
    rotate(wheelAngle, c) {
        for (i in 0 until n) {
            val color = when {
                n % 2 == 1 && i == n - 1 -> Color(0xFF15803D)
                i % 2 == 0 -> Color(0xFFB91C1C)
                else -> Color(0xFF151515)
            }
            drawArc(color, i * seg, seg, useCenter = true, topLeft = wheelTopLeft, size = wheelSize)
            if (result == i) {
                drawArc(Color.White.copy(alpha = 0.28f), i * seg, seg, true, wheelTopLeft, wheelSize)
            }
        }
        // pocket band (slightly darker) + gold frets between pockets
        val band = r * (WHEEL_R - POCKET_IN)
        drawCircle(Color.Black.copy(alpha = 0.3f), r * (POCKET_IN + WHEEL_R) / 2f, c, style = Stroke(band))
        drawCircle(Color(0xFFD4AF37), r * POCKET_IN, c, style = Stroke(r * 0.01f))
        for (i in 0 until n) {
            val a = Math.toRadians((i * seg).toDouble())
            drawLine(
                Color(0xFFD4AF37),
                c + polar(r * 0.18f, a),
                c + polar(r * WHEEL_R, a),
                strokeWidth = r * 0.012f,
            )
        }
        // labels, reading outward from the hub
        val labelStart = r * 0.22f
        val labelMax = r * (POCKET_IN - 0.25f)
        val arcAtLabel = (2 * PI * r * 0.45f / n).toFloat()
        val fontPx = min(r * 0.085f, arcAtLabel * 0.6f)
        val style = TextStyle(color = Color.White, fontSize = fontPx.toSp(), fontWeight = FontWeight.Bold)
        for (i in 0 until n) {
            val layout = textMeasurer.measure(
                games.getOrElse(i) { "" },
                style,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints(maxWidth = labelMax.toInt().coerceAtLeast(1)),
            )
            rotate(i * seg + seg / 2f, c) {
                drawText(layout, topLeft = Offset(c.x + labelStart, c.y - layout.size.height / 2f))
            }
        }
    }

    // ---- golden hub ----
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFFFFF1A8), Color(0xFFD4AF37), Color(0xFF8A6D1C)),
            center = c - Offset(r * 0.04f, r * 0.04f),
            radius = r * 0.18f,
        ),
        r * 0.16f, c,
    )
    drawCircle(Color(0xFF8A6D1C), r * 0.05f, c)

    // ---- the marble ----
    val mr = r * 0.045f
    val pos = c + polar(r * marbleRadius, Math.toRadians(marbleAngle.toDouble()))
    drawCircle(Color.Black.copy(alpha = 0.45f), mr, pos + Offset(mr * 0.35f, mr * 0.45f))
    drawCircle(
        Brush.radialGradient(
            listOf(Color.White, Color(0xFFE5E7EB), Color(0xFF9CA3AF)),
            center = pos - Offset(mr * 0.35f, mr * 0.35f),
            radius = mr * 1.4f,
        ),
        mr, pos,
    )
}

private fun polar(radius: Float, rad: Double) =
    Offset((radius * cos(rad)).toFloat(), (radius * sin(rad)).toFloat())

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun easeOutCubic(t: Float) = 1f - (1f - t) * (1f - t) * (1f - t)
private fun easeOutQuart(t: Float): Float { val u = 1f - t; return 1f - u * u * u * u }
private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
private fun easeOutBounce(x: Float): Float {
    val n1 = 7.5625f; val d1 = 2.75f
    return when {
        x < 1f / d1 -> n1 * x * x
        x < 2f / d1 -> { val y = x - 1.5f / d1; n1 * y * y + 0.75f }
        x < 2.5f / d1 -> { val y = x - 2.25f / d1; n1 * y * y + 0.9375f }
        else -> { val y = x - 2.625f / d1; n1 * y * y + 0.984375f }
    }
}
