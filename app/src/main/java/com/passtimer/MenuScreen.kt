package com.passtimer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class MenuEntry(
    val emoji: String,
    val title: String,
    val subtitle: String,
    val colors: List<Color>,
    val onClick: () -> Unit,
)

@Composable
fun MenuScreen(onTimer: () -> Unit, onRoulette: () -> Unit, onChess: () -> Unit, onPicker: () -> Unit, onScore: () -> Unit) {
    val entries = listOf(
        MenuEntry("⏱️", "Jonathan Timer", "Pass-around countdown",
            listOf(Color(0xFF16A34A), Color(0xFF0F5132)), onTimer),
        MenuEntry("🎰", "Game Roulette", "Let the marble pick the game",
            listOf(Color(0xFFDC2626), Color(0xFF7F1D1D)), onRoulette),
        MenuEntry("♞", "Chess Clock", "Up to 8 players, with increment",
            listOf(Color(0xFF3B82F6), Color(0xFF1E3A8A)), onChess),
        MenuEntry("👆", "Who starts?", "Fingers down, one gets picked",
            listOf(Color(0xFFA855F7), Color(0xFF581C87)), onPicker),
        MenuEntry("📝", "Score Sheet", "Adds up every column for you",
            listOf(Color(0xFFF97316), Color(0xFF9A3412)), onScore),
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF151A2E), Color(0xFF0A0B10)))),
    ) {
        // Soft coloured glows behind the content
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0x553B82F6), Color.Transparent),
                    center = Offset(size.width * 0.1f, size.height * 0.15f),
                    radius = size.width * 0.8f,
                ),
                radius = size.width * 0.8f,
                center = Offset(size.width * 0.1f, size.height * 0.15f),
            )
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0x44DC2626), Color.Transparent),
                    center = Offset(size.width * 0.95f, size.height * 0.85f),
                    radius = size.width * 0.9f,
                ),
                radius = size.width * 0.9f,
                center = Offset(size.width * 0.95f, size.height * 0.85f),
            )
        }

        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            FadeSlideIn(delayMs = 0) {
                Column {
                    Text(
                        "Stammtisch",
                        color = Color.White,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Box(
                        Modifier
                            .padding(top = 6.dp)
                            .width(64.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xFFFACC15), Color(0xFFF97316)))),
                    )
                    Text(
                        "What are we playing tonight?",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 17.sp,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            entries.forEachIndexed { i, entry ->
                FadeSlideIn(delayMs = 120 + i * 90) { MenuCard(entry) }
                if (i != entries.lastIndex) Spacer(Modifier.height(14.dp))
            }
        }
        }
    }
}

@Composable
private fun MenuCard(entry: MenuEntry) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(stiffness = 600f), label = "press")
    val shape = RoundedCornerShape(28.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(16.dp, shape, ambientColor = entry.colors[0], spotColor = entry.colors[0])
            .clip(shape)
            .background(Brush.linearGradient(entry.colors))
            .border(1.dp, Color.White.copy(alpha = 0.15f), shape)
            .clickable(interactionSource = interaction, indication = null, onClick = entry.onClick)
            .padding(horizontal = 20.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f))
                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
        ) {
            Text(entry.emoji, fontSize = 32.sp, color = Color.White)
        }
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(entry.title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(entry.subtitle, color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
        }
        Text("›", color = Color.White.copy(alpha = 0.8f), fontSize = 40.sp, fontWeight = FontWeight.Light)
    }
}

/** Fades and slides its content up into place once, after [delayMs]. */
@Composable
private fun FadeSlideIn(delayMs: Int, content: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 450, delayMillis = delayMs, easing = FastOutSlowInEasing))
    }
    Box(
        Modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 40.dp.toPx()
        },
    ) { content() }
}
