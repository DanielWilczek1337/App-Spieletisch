package com.passtimer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val SheetBg = Color(0xFF1E1E24)
private val HeaderBg = Color(0xFF2A2A33)
private val FooterBg = Color(0xFF2A2A33)
private val GridLine = Color.White.copy(alpha = 0.12f)
private val HeaderText = Color(0xFF1E1E24)
private val Gold = Color(0xFFFACC15)
private val NumColWidth = 44.dp
private val MinColWidth = 84.dp

@Composable
fun ScoreSheetScreen(vm: ScoreViewModel) {
    val sheet by vm.sheet.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    val hScroll = rememberScrollState()
    val totals = sheet.totals
    val best = totals.maxOrNull()
    val anyScore = sheet.rows.any { r -> r.any { parseScore(it) != null } }

    Column(
        Modifier
            .fillMaxSize()
            .background(SheetBg)
            .safeDrawingPadding()
            .padding(12.dp),
    ) {
        // ---- title bar ----
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                "Score Sheet",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = vm::addPlayer,
                enabled = sheet.players.size < SCORE_MAX_PLAYERS,
            ) { Text("+ Player", color = Color.White) }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { confirmClear = true }) { Text("New game", color = Color.White) }
        }
        Spacer(Modifier.height(12.dp))

        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .border(1.dp, GridLine, RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
        ) {
            // Columns share the width; with many players they keep a minimum width and scroll sideways.
            val n = sheet.players.size
            val colWidth = maxOf(MinColWidth, (maxWidth - NumColWidth) / n)

            Column(Modifier.fillMaxSize()) {
                // ---- header: player names (always visible) ----
                Row(
                    Modifier
                        .background(HeaderBg, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                        .height(56.dp),
                ) {
                    NumberCell("#", bold = true)
                    Row(Modifier.horizontalScroll(hScroll)) {
                        sheet.players.forEachIndexed { c, name ->
                            HeaderCell(
                                name = name,
                                placeholder = "Player ${c + 1}",
                                color = colorOf(sheet, c),
                                onCycleColor = { vm.cycleColor(c) },
                                width = colWidth,
                                canRemove = n > SCORE_MIN_PLAYERS,
                                onRename = { vm.rename(c, it) },
                                onRemove = { vm.removePlayer(c) },
                            )
                        }
                    }
                }

                // ---- numbered rows (scroll) ----
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    itemsIndexed(sheet.rows) { r, row ->
                        Row(
                            Modifier
                                .height(48.dp)
                        ) {
                            NumberCell("${r + 1}")
                            Row(Modifier.horizontalScroll(hScroll)) {
                                row.forEachIndexed { c, value ->
                                    val tint = colorOf(sheet, c).copy(alpha = if (r % 2 == 0) 0.10f else 0.15f)
                                    ScoreCell(value, colWidth, tint) { vm.setCell(r, c, it) }
                                }
                            }
                        }
                    }
                }

                // ---- totals (always visible) ----
                Row(
                    Modifier
                        .background(FooterBg, RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                        .height(56.dp),
                ) {
                    NumberCell("Σ", bold = true)
                    Row(Modifier.horizontalScroll(hScroll)) {
                        totals.forEachIndexed { c, t ->
                            val leader = anyScore && t == best
                            Box(
                                Modifier
                                    .width(colWidth)
                                    .fillMaxHeight()
                                    .background(colorOf(sheet, c).copy(alpha = 0.28f))
                                    .cellBorder(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    (if (leader) "👑 " else "") + formatScore(t),
                                    color = if (leader) Gold else Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Start a new game?") },
            text = { Text("All scores are cleared. The players stay.") },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; vm.clearScores() }) { Text("Clear scores") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun NumberCell(text: String, bold: Boolean = false) {
    Box(
        Modifier.width(NumColWidth).fillMaxHeight().cellBorder(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = Color.White.copy(alpha = if (bold) 1f else 0.5f),
            fontSize = if (bold) 18.sp else 14.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeaderCell(
    name: String,
    placeholder: String,
    color: Color,
    onCycleColor: () -> Unit,
    width: Dp,
    canRemove: Boolean,
    onRename: (String) -> Unit,
    onRemove: () -> Unit,
) {
    var confirmRemove by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }

    // Tap = next colour, press and hold = rename.
    Row(
        Modifier
            .width(width)
            .fillMaxHeight()
            .background(color)
            .cellBorder()
            .combinedClickable(onClick = onCycleColor, onLongClick = { editing = true }),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Long names shrink (16sp down to 9sp) to fit; only beyond that are they cut off.
        BasicText(
            name.ifBlank { placeholder },
            style = TextStyle(
                color = HeaderText.copy(alpha = if (name.isBlank()) 0.5f else 1f),
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 16.sp, stepSize = 0.5.sp),
            modifier = Modifier.weight(1f).padding(start = 6.dp),
        )
        if (canRemove) {
            Text(
                "✕",
                color = HeaderText.copy(alpha = 0.6f),
                fontSize = 14.sp,
                modifier = Modifier
                    .clickable { confirmRemove = true }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }
    }

    if (editing) {
        var draft by remember { mutableStateOf(name) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Player name") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    placeholder = { Text(placeholder) },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onRename(draft.trim()); editing = false }),
                )
            },
            confirmButton = {
                TextButton(onClick = { onRename(draft.trim()); editing = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } },
        )
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove ${name.ifBlank { placeholder }}?") },
            text = { Text("Their column and all their scores are deleted.") },
            confirmButton = {
                TextButton(onClick = { confirmRemove = false; onRemove() }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ScoreCell(value: String, width: Dp, tint: Color, onChange: (String) -> Unit) {
    // Text that isn't a number is kept but doesn't count; tint it so that's visible.
    val ignored = value.isNotBlank() && parseScore(value) == null
    Box(
        Modifier
            .width(width)
            .fillMaxHeight()
            .cellBorder()
            .background(tint)
            .background(if (ignored) Color(0x33F87171) else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(
                color = if (ignored) Color(0xFFF87171) else Color.White,
                fontSize = 20.sp,
                textAlign = TextAlign.Center,
            ),
            cursorBrush = SolidColor(Color.White),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        )
    }
}

private fun colorOf(sheet: ScoreSheet, col: Int): Color =
    PlayerColors[sheet.colors.getOrElse(col) { col } % PlayerColors.size]

private fun Modifier.cellBorder() = this.border(0.5.dp, GridLine)
