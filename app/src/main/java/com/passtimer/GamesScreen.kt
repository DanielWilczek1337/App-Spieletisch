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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun GamesScreen(vm: GamesViewModel, onConfirm: () -> Unit, onHistory: () -> Unit) {
    val games by vm.games.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    val history by vm.history.collectAsStateWithLifecycle()
    val skipLast by vm.skipLast.collectAsStateWithLifecycle()
    val skipped = skippedNames(history, skipLast)
    val selectedCount = games.count { it.checked && it.name !in skipped }
    val skippedChecked = games.count { it.checked && it.name in skipped }

    fun submit() {
        vm.add(input)
        input = ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1E1E24))
            .safeDrawingPadding()
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                "Games",
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = onHistory) {
                Text("📜 History", color = Color.White, fontSize = 16.sp)
            }
        }
        Spacer(Modifier.height(12.dp))

        // Add a game
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Add a game…") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = { submit() }, enabled = input.isNotBlank(), modifier = Modifier.height(56.dp)) {
                Text("Add", fontSize = 18.sp)
            }
        }

        if (games.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { vm.setAll(true) }) { Text("Select all") }
                TextButton(onClick = { vm.setAll(false) }) { Text("Select none") }
            }
        }

        // The list
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (games.isEmpty()) {
                Text(
                    "No games yet.\nType a name above and press Add.",
                    color = Color.White.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(games, key = { it.id }) { game ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { vm.toggle(game.id) }
                                .padding(vertical = 2.dp),
                        ) {
                            Checkbox(checked = game.checked, onCheckedChange = { vm.toggle(game.id) })
                            val isSkipped = game.name in skipped
                            Column(Modifier.weight(1f)) {
                                Text(
                                    game.name,
                                    color = if (game.checked && !isSkipped) Color.White
                                    else Color.White.copy(alpha = 0.5f),
                                    fontSize = 18.sp,
                                )
                                if (isSkipped) {
                                    Text(
                                        "Played recently · skipped by the roulette",
                                        color = Color(0xFFFACC15),
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                            TextButton(onClick = { vm.remove(game.id) }) {
                                Text("✕", color = Color(0xFFF87171), fontSize = 18.sp)
                            }
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onConfirm,
            enabled = selectedCount >= 2,
            modifier = Modifier.fillMaxWidth().height(64.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7F1D1D), contentColor = Color.White),
        ) {
            Text(
                when {
                    selectedCount >= 2 -> "Spin with $selectedCount games"
                    skippedChecked > 0 -> "Need 2 games that weren't played recently"
                    else -> "Select at least 2 games"
                },
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
