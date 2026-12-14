package com.passtimer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.DateFormat
import java.util.Date

private val SkipColor = Color(0xFFFACC15)

@Composable
fun HistoryScreen(vm: GamesViewModel, onBack: () -> Unit) {
    val history by vm.history.collectAsStateWithLifecycle()
    val games by vm.games.collectAsStateWithLifecycle()
    val skipLast by vm.skipLast.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf(false) }
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF1E1E24))
            .safeDrawingPadding()
            .padding(16.dp),
    ) {
        Text("Played games", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))

        // How many recent plays the roulette leaves out
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Roulette skips", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    when (skipLast) {
                        0 -> "Nothing — every checked game can come up"
                        1 -> "The last played game"
                        else -> "Games from the last $skipLast plays"
                    },
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                )
            }
            OutlinedButton(onClick = { vm.adjustSkipLast(-1) }, enabled = skipLast > 0) {
                Text("−", color = Color.White, fontSize = 20.sp)
            }
            Text(
                "$skipLast",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(40.dp),
            )
            OutlinedButton(onClick = { vm.adjustSkipLast(+1) }, enabled = skipLast < MAX_SKIP) {
                Text("+", color = Color.White, fontSize = 20.sp)
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { picking = true },
            enabled = games.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7F1D1D), contentColor = Color.White),
        ) {
            Text("+ We played a game", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (history.isEmpty()) {
                Text(
                    "Nothing played yet.\nPicks you confirm in the roulette and games you add here show up in this list.",
                    color = Color.White.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(history, key = { _, r -> r.id }) { i, record ->
                        val skipped = i < skipLast
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        ) {
                            // 1. = most recently played
                            Text(
                                "${i + 1}.",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(36.dp).padding(end = 6.dp),
                            )
                            Text(
                                if (record.fromRoulette) "🎰" else "✍️",
                                fontSize = 22.sp,
                                modifier = Modifier.width(40.dp),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(record.game, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    dateFormat.format(Date(record.at)),
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 13.sp,
                                )
                            }
                            if (skipped) {
                                Text(
                                    "skipped",
                                    color = Color.Black,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .background(SkipColor, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                            TextButton(onClick = { vm.removePlay(record.id) }) {
                                Text("✕", color = Color(0xFFF87171), fontSize = 18.sp)
                            }
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("Back to games", color = Color.White, fontSize = 18.sp)
        }
    }

    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Which game did you play?") },
            text = {
                LazyColumn(Modifier.heightIn(max = 400.dp)) {
                    items(games.sortedWith(compareBy(GameNameOrder) { it.name }), key = { it.id }) { game ->
                        Text(
                            game.name,
                            fontSize = 18.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.recordPlay(game.name, fromRoulette = false)
                                    picking = false
                                }
                                .padding(vertical = 12.dp),
                        )
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        )
    }
}
