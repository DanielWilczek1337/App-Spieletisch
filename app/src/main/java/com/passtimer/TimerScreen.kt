package com.passtimer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun TimerRoute(vm: TimerViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()

    // Keep the screen on while a countdown is going, since the phone is passed around.
    val view = LocalView.current
    val keepOn = state.phase == Phase.RUNNING || state.phase == Phase.PAUSED
    DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }

    TimerScreen(
        state = state,
        onTimerTap = vm::onTimerTapped,
        onPause = vm::onPauseTapped,
        onAdjust = vm::adjustDuration,
        onSetTime = vm::backToSetup,
    )
}

@Composable
fun TimerScreen(
    state: TimerState,
    onTimerTap: () -> Unit,
    onPause: () -> Unit,
    onAdjust: (Long) -> Unit,
    onSetTime: () -> Unit,
) {
    val bg = when (state.phase) {
        Phase.SETUP -> Color(0xFF1E1E24)
        Phase.RUNNING -> Color(0xFF14532D)
        Phase.PAUSED -> Color(0xFF713F12)
        Phase.FINISHED -> Color(0xFF7F1D1D)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .safeDrawingPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Setup controls (only while choosing the time)
        if (state.phase == Phase.SETUP) {
            Text("Set time", color = Color.White, fontSize = 20.sp)
            Spacer(Modifier.height(12.dp))
            AdjustRow("min", 60_000L, onAdjust)
            AdjustRow("10 s", 10_000L, onAdjust)
            AdjustRow("1 s", 1_000L, onAdjust)
        }

        // The big timer: tap = reset to the set time and count down immediately.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTimerTap,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatTime(state.remainingMs),
                    color = Color.White,
                    fontSize = 110.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = when (state.phase) {
                        Phase.SETUP -> "Tap to start"
                        Phase.RUNNING -> "Tap to restart"
                        Phase.PAUSED -> "Paused · tap to restart"
                        Phase.FINISHED -> "Time's up! Tap to restart"
                    },
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 20.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Bottom controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.phase != Phase.SETUP && state.phase != Phase.RUNNING) {
                OutlinedButton(
                    onClick = onSetTime,
                    modifier = Modifier.weight(1f).height(64.dp),
                ) { Text("Set time", color = Color.White, fontSize = 18.sp) }
            }
            if (state.phase == Phase.RUNNING || state.phase == Phase.PAUSED) {
                Button(
                    onClick = onPause,
                    modifier = Modifier.weight(1f).height(64.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black,
                    ),
                ) {
                    Text(
                        if (state.phase == Phase.PAUSED) "Resume" else "Pause",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun AdjustRow(label: String, stepMs: Long, onAdjust: (Long) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 4.dp),
    ) {
        OutlinedButton(onClick = { onAdjust(-stepMs) }) { Text("−", color = Color.White, fontSize = 22.sp) }
        Text(
            label,
            color = Color.White,
            fontSize = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(80.dp),
        )
        OutlinedButton(onClick = { onAdjust(stepMs) }) { Text("+", color = Color.White, fontSize = 22.sp) }
    }
}

/** mm:ss, rounding up so it shows 00:01 until the very end and 00:00 only when finished. */
private fun formatTime(ms: Long): String {
    val totalSec = (ms + 999) / 1000
    return "%02d:%02d".format(totalSec / 60, totalSec % 60)
}
