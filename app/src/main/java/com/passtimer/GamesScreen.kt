package com.passtimer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
private fun EditGameDialog(
    game: Game,
    isTaken: (String) -> Boolean,
    onSave: (name: String, min: Int?, max: Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val initial = game.name
    var text by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    var min by remember { mutableStateOf(game.minPlayers) }
    var max by remember { mutableStateOf(game.maxPlayers) }
    val taken = text.text.isNotBlank() && isTaken(text.text)
    val canSave = text.text.isNotBlank() && !taken
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit game") },
        text = {
          Column {
            OutlinedTextField(
                value = text,
                onValueChange = { text = if (it.text.length <= MAX_GAME_NAME) it else it.copy(text = it.text.take(MAX_GAME_NAME)) },
                singleLine = true,
                isError = taken,
                supportingText = {
                    Text(if (taken) "Already in the list" else "${text.text.length}/$MAX_GAME_NAME")
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { if (canSave) onSave(text.text, min, max) }),
                modifier = Modifier.focusRequester(focus),
            )
            Spacer(Modifier.height(8.dp))
            Text("Players", fontWeight = FontWeight.Bold)
            // Empty = no limit. Going below 1 (or the minimum) clears the value again.
            PlayerStepper("Min", min, onChange = { min = it }, lowest = 1)
            PlayerStepper("Max", max, onChange = { max = it }, lowest = min ?: 1)
          }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.text, min, max) }, enabled = canSave) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** − value + for a player count; null is shown as "any". */
@Composable
private fun PlayerStepper(label: String, value: Int?, onChange: (Int?) -> Unit, lowest: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f))
        TextButton(
            onClick = { onChange(if (value == null || value <= lowest) null else value - 1) },
            enabled = value != null,
        ) { Text("−", fontSize = 20.sp) }
        Text(
            value?.toString() ?: "any",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(44.dp),
        )
        TextButton(
            onClick = { onChange(((value ?: (lowest - 1)) + 1).coerceIn(lowest, MAX_GAME_PLAYERS)) },
            enabled = (value ?: 0) < MAX_GAME_PLAYERS,
        ) { Text("+", fontSize = 20.sp) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GamesScreen(vm: GamesViewModel, onConfirm: () -> Unit, onHistory: () -> Unit) {
    val games by vm.games.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    val history by vm.history.collectAsStateWithLifecycle()
    val skipLast by vm.skipLast.collectAsStateWithLifecycle()
    val playersTonight by vm.playersTonight.collectAsStateWithLifecycle()
    val skipped = skippedNames(history, skipLast)
    val selectedCount = games.count { it.checked && it.name !in skipped && it.fits(playersTonight) }
    val skippedChecked = games.count { it.checked && it.name in skipped }
    val wrongPlayerCount = games.count { it.checked && it.name !in skipped && !it.fits(playersTonight) }

    var renaming by remember { mutableStateOf<Game?>(null) }

    // Each game only once (ignoring case)
    val duplicate = input.isNotBlank() && games.any { gameKey(it.name) == gameKey(input) }

    // The add field doubles as a live search over the list
    val query = input.trim()
    val shown = (if (query.isEmpty()) games else games.filter { it.name.contains(query, ignoreCase = true) })
        .sortedWith(compareBy(GameNameOrder) { it.name })

    fun submit() {
        if (input.isBlank() || duplicate) return
        vm.add(input)
        input = ""
    }

    var deleting by remember { mutableStateOf<Game?>(null) }
    deleting?.let { game ->
        val plays = history.count { it.game == game.name }
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete \"${game.name}\"?") },
            text = {
                Text("This also removes its $plays ${if (plays == 1) "entry" else "entries"} from the history.")
            },
            confirmButton = {
                TextButton(onClick = { vm.remove(game.id); deleting = null }) {
                    Text("Delete", color = Color(0xFFF87171))
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }

    renaming?.let { game ->
        EditGameDialog(
            game = game,
            isTaken = { name -> games.any { it.id != game.id && gameKey(it.name) == gameKey(name) } },
            onSave = { name, min, max ->
                vm.rename(game.id, name)
                vm.setPlayerRange(game.id, min, max)
                renaming = null
            },
            onDismiss = { renaming = null },
        )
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
                onValueChange = { input = it.take(MAX_GAME_NAME) },
                placeholder = { Text("Search or add a game…") },
                trailingIcon = if (input.isNotEmpty()) {
                    { IconButton(onClick = { input = "" }) { Text("✕", color = Color.White.copy(alpha = 0.7f)) } }
                } else null,
                isError = duplicate,
                supportingText = when {
                    duplicate -> { { Text("Already in the list") } }
                    input.length >= MAX_GAME_NAME - 10 -> { { Text("${input.length}/$MAX_GAME_NAME") } }
                    else -> null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = { submit() }, enabled = input.isNotBlank() && !duplicate, modifier = Modifier.height(56.dp)) {
                Text("Add", fontSize = 18.sp)
            }
        }

        if (shown.isNotEmpty()) {
            // While searching, these only affect the games shown
            val ids = if (query.isEmpty()) null else shown.map { it.id }.toSet()
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (query.isEmpty()) "" else "${shown.size} of ${games.size}",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                TextButton(onClick = { vm.setAll(true, ids) }) { Text(if (ids == null) "Select all" else "Select shown") }
                TextButton(onClick = { vm.setAll(false, ids) }) { Text("Select none") }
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
            } else if (shown.isEmpty()) {
                Text(
                    "No game matches \"$query\".\nPress Add to add it.",
                    color = Color.White.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(shown, key = { it.id }) { game ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                // Tap = check/uncheck, press and hold = edit name and player count
                                .combinedClickable(
                                    onClick = { vm.toggle(game.id) },
                                    onLongClick = { renaming = game },
                                )
                                .padding(vertical = 2.dp),
                        ) {
                            Checkbox(checked = game.checked, onCheckedChange = { vm.toggle(game.id) })
                            val isSkipped = game.name in skipped
                            val fits = game.fits(playersTonight)
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        game.name,
                                        color = if (game.checked && !isSkipped && fits) Color.White
                                        else Color.White.copy(alpha = 0.5f),
                                        fontSize = 18.sp,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    game.playerRange?.let {
                                        Text(
                                            "  👥 $it",
                                            color = Color.White.copy(alpha = 0.55f),
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                if (!fits) {
                                    Text(
                                        "Not for $playersTonight players",
                                        color = Color(0xFF93C5FD),
                                        fontSize = 12.sp,
                                    )
                                }
                                if (isSkipped) {
                                    Text(
                                        "Played recently · skipped by the roulette",
                                        color = Color(0xFFFACC15),
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                            TextButton(onClick = {
                                // Ask first if deleting would also wipe history entries
                                if (vm.playCount(game.name) > 0 && games.count { it.name == game.name } == 1) deleting = game
                                else vm.remove(game.id)
                            }) {
                                Text("✕", color = Color(0xFFF87171), fontSize = 18.sp)
                            }
                        }
                        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                    }
                }
            }
        }

        // How many are playing: the roulette only offers games for that many
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp),
        ) {
            Text("👥 Players tonight", color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { vm.adjustPlayersTonight(-1) }, enabled = playersTonight > 0) {
                Text("−", color = Color.White, fontSize = 20.sp)
            }
            Text(
                if (playersTonight == 0) "any" else "$playersTonight",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(44.dp),
            )
            TextButton(onClick = { vm.adjustPlayersTonight(+1) }, enabled = playersTonight < MAX_GAME_PLAYERS) {
                Text("+", color = Color.White, fontSize = 20.sp)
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
                    wrongPlayerCount > 0 -> "Need 2 games for $playersTonight players"
                    skippedChecked > 0 -> "Need 2 games that weren't played recently"
                    else -> "Select at least 2 games"
                },
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
