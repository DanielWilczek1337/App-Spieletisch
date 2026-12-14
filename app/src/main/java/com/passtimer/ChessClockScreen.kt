package com.passtimer

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val Bg = Color(0xFF1E1E24)
private val Blue = Color(0xFF1E3A8A)

@Composable
fun ChessClockRoute(vm: ChessClockViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    if (state.phase == ChessPhase.SETUP) {
        ChessSetupScreen(settings, vm)
    } else {
        BackHandler { vm.backToSetup() }
        val view = LocalView.current
        val keepOn = state.phase != ChessPhase.OVER
        DisposableEffect(keepOn) {
            view.keepScreenOn = keepOn
            onDispose { view.keepScreenOn = false }
        }
        ChessGameScreen(state, settings.initialMs, settings.incrementMs, vm)
    }
}

// =====================================================================
// Setup
// =====================================================================

@Composable
private fun ChessSetupScreen(s: ChessSettings, vm: ChessClockViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .safeDrawingPadding()
            .padding(16.dp),
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text("Chess Clock", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))

            SectionTitle("Time per player")
            ValueStepper(
                value = formatClock(s.initialMs),
                steps = listOf("1 min" to 60_000L, "10 s" to 10_000L),
                onAdjust = vm::adjustInitial,
            )
            Spacer(Modifier.height(12.dp))

            SectionTitle("Added after each move")
            ValueStepper(
                value = "+${s.incrementMs / 1000} s",
                steps = listOf("5 s" to 5_000L, "1 s" to 1_000L),
                onAdjust = vm::adjustIncrement,
            )
            Spacer(Modifier.height(16.dp))

            SectionTitle("Players (turn order) · ● = starts")
            s.names.forEachIndexed { i, name ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = s.starter == i, onClick = { vm.setStarter(i) })
                    OutlinedTextField(
                        value = name,
                        onValueChange = { vm.rename(i, it) },
                        singleLine = true,
                        placeholder = { Text("Player ${i + 1}") },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    SmallButton("▲", enabled = i > 0) { vm.move(i, -1) }
                    SmallButton("▼", enabled = i < s.names.lastIndex) { vm.move(i, +1) }
                    SmallButton("✕", enabled = s.names.size > MIN_PLAYERS, color = Color(0xFFF87171)) {
                        vm.removePlayer(i)
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
            if (s.names.size < MAX_PLAYERS) {
                TextButton(onClick = vm::addPlayer) { Text("+ Add player", fontSize = 18.sp) }
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = vm::startGame,
            modifier = Modifier.fillMaxWidth().height(64.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Color.White),
        ) {
            Text("Start", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = Color.White.copy(alpha = 0.7f), fontSize = 16.sp)
    Spacer(Modifier.height(4.dp))
}

/** Shows a value with −/+ buttons for each step size, e.g. [−1 min][−10 s] 5:00 [+10 s][+1 min]. */
@Composable
private fun ValueStepper(value: String, steps: List<Pair<String, Long>>, onAdjust: (Long) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        steps.forEach { (label, ms) -> StepButton("−$label") { onAdjust(-ms) } }
        Text(
            value,
            color = Color.White,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        steps.reversed().forEach { (label, ms) -> StepButton("+$label") { onAdjust(ms) } }
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = ButtonDefaults.TextButtonContentPadding,
        modifier = Modifier.padding(horizontal = 2.dp),
    ) { Text(label, color = Color.White, fontSize = 13.sp) }
}

@Composable
private fun SmallButton(label: String, enabled: Boolean, color: Color = Color.White, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.width(44.dp)) {
        Text(label, color = if (enabled) color else color.copy(alpha = 0.25f), fontSize = 16.sp)
    }
}

// =====================================================================
// Game
// =====================================================================

@Composable
private fun ChessGameScreen(state: ChessState, initialMs: Long, incrementMs: Long, vm: ChessClockViewModel) {
    var confirmReset by remember { mutableStateOf(false) }
    val active = state.players.getOrNull(state.active) ?: return

    val activeColor = when (state.phase) {
        ChessPhase.RUNNING -> Color(0xFF14532D)
        ChessPhase.PAUSED -> Color(0xFF713F12)
        ChessPhase.FLAGGED, ChessPhase.OVER -> Color(0xFF7F1D1D)
        else -> Blue
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .safeDrawingPadding()
            .padding(12.dp),
    ) {
        // ---- big card for the player whose turn it is ----
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(activeColor, RoundedCornerShape(24.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = vm::onActiveTapped,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                Text(
                    active.name,
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    formatClock(active.remainingMs),
                    color = Color.White,
                    fontSize = 96.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    when (state.phase) {
                        ChessPhase.READY -> "Tap to start the clock"
                        ChessPhase.RUNNING ->
                            if (incrementMs > 0) "Tap when your move is done (+${incrementMs / 1000} s)"
                            else "Tap when your move is done"
                        ChessPhase.PAUSED -> "Paused"
                        ChessPhase.FLAGGED -> "Out of time! Tap to pass on"
                        ChessPhase.OVER -> overText(state)
                        ChessPhase.SETUP -> ""
                    },
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // ---- everyone else, in the order they'll play ----
        Spacer(Modifier.height(12.dp))
        Text("Up next", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
        val n = state.players.size
        val others = (1 until n).map { (state.active + it) % n }
        LazyColumn(Modifier.fillMaxWidth().height((minOf(others.size, 4) * 48).dp)) {
            itemsIndexed(others) { _, idx ->
                val p = state.players[idx]
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().height(47.dp).padding(horizontal = 8.dp),
                ) {
                    Text(
                        p.name,
                        color = if (p.flagged) Color(0xFFF87171) else Color.White,
                        fontSize = 20.sp,
                        textDecoration = if (p.flagged) TextDecoration.LineThrough else null,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        formatClock(p.remainingMs),
                        color = if (p.flagged) Color(0xFFF87171) else Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
            }
        }

        // ---- controls ----
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = vm::backToSetup, modifier = Modifier.weight(1f).height(56.dp)) {
                Text("Setup", color = Color.White)
            }
            OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.weight(1f).height(56.dp)) {
                Text("Reset all", color = Color.White)
            }
            Button(
                onClick = vm::togglePause,
                enabled = state.phase == ChessPhase.RUNNING || state.phase == ChessPhase.PAUSED,
                modifier = Modifier.weight(1f).height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
            ) {
                Text(if (state.phase == ChessPhase.PAUSED) "Resume" else "Pause", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset all clocks?") },
            text = { Text("Every player goes back to ${formatClock(initialMs)} and the starting player is up again.") },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; vm.resetAll() }) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Cancel") }
            },
        )
    }
}

private fun overText(state: ChessState): String {
    val left = state.players.filter { !it.flagged }
    return when (left.size) {
        1 -> "${left[0].name} is the last one with time left"
        0 -> "Everyone is out of time"
        else -> "Game over"
    }
}

/** h:mm:ss, m:ss, or 0:ss.t under 10 seconds. */
fun formatClock(ms: Long): String {
    if (ms <= 0L) return "0:00"
    if (ms < 10_000L) return "0:%02d.%d".format(ms / 1000, (ms % 1000) / 100)
    val total = (ms + 999) / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
