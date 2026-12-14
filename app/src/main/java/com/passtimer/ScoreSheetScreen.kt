package com.passtimer

import android.app.Activity
import android.content.pm.ActivityInfo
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
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay

private val SheetBg = Color(0xFF1E1E24)
private val HeaderBg = Color(0xFF2A2A33)
private val FooterBg = Color(0xFF2A2A33)
private val GridLine = Color.White.copy(alpha = 0.12f)
private val HeaderText = Color(0xFF1E1E24)
private val Gold = Color(0xFFFACC15)
private val NumColWidth = 44.dp
private val NameColWidth = 112.dp
private val MinColWidth = 84.dp

@Composable
fun ScoreSheetScreen(vm: ScoreViewModel) {
    val sheet by vm.sheet.collectAsStateWithLifecycle()
    val undoSnapshot by vm.undoSnapshot.collectAsStateWithLifecycle()
    val templates by vm.templates.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    var savingTemplate by remember { mutableStateOf(false) }

    // The rest of the app is portrait-only; the score sheet follows the phone into landscape
    // (more room for many players). Respects the phone's auto-rotate setting.
    val activity = LocalContext.current as? Activity
    DisposableEffect(activity) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
    }

    // First visit (or "Change sheet type"): pick continuous or named rows.
    if (sheet.mode == null || choosing) {
        ScoreModeChooser(
            current = sheet.mode,
            templates = templates,
            onPick = { vm.chooseMode(it); choosing = false },
            onTemplate = { vm.applyTemplate(it); choosing = false },
            onDeleteTemplate = { vm.deleteTemplate(it.name) },
            onCancel = { choosing = false },
        )
        return
    }
    val named = sheet.mode == RowMode.NAMED
    val labelWidth = if (named) NameColWidth else NumColWidth
    val hScroll = rememberScrollState()
    val totals = sheet.totals
    val best = totals.maxOrNull()
    val anyScore = sheet.rows.any { r -> r.any { parseScore(it) != null } }

    Box(Modifier.fillMaxSize()) {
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
            val colWidth = maxOf(MinColWidth, (maxWidth - labelWidth) / n)

            Column(Modifier.fillMaxSize()) {
                // ---- header: player names (always visible) ----
                Row(
                    Modifier
                        .background(HeaderBg, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                        .height(56.dp),
                ) {
                    NumberCell(if (named) "Row" else "#", labelWidth, bold = true)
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

                // ---- rows (scroll): numbered, or named by the players ----
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    itemsIndexed(sheet.rows) { r, row ->
                        Row(
                            Modifier
                                .height(48.dp)
                        ) {
                            if (named) {
                                RowNameCell(
                                    name = sheet.rowNames.getOrElse(r) { "" },
                                    placeholder = "Row ${r + 1}",
                                    canRemove = sheet.rows.size > 1,
                                    onRename = { vm.renameRow(r, it) },
                                    onRemove = { vm.removeRow(r) },
                                )
                            } else {
                                NumberCell("${r + 1}", labelWidth)
                            }
                            Row(Modifier.horizontalScroll(hScroll)) {
                                row.forEachIndexed { c, value ->
                                    val tint = colorOf(sheet, c).copy(alpha = if (r % 2 == 0) 0.10f else 0.15f)
                                    ScoreCell(value, colWidth, tint) { vm.setCell(r, c, it) }
                                }
                            }
                        }
                    }
                    if (named) {
                        item {
                            Row(Modifier.fillMaxWidth().height(48.dp)) {
                                TextButton(onClick = vm::addRow, modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    Text("+ Add row", color = Color.White.copy(alpha = 0.8f), fontSize = 16.sp)
                                }
                                TextButton(
                                    onClick = { savingTemplate = true },
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                ) {
                                    Text("💾 Save as template", color = Color.White.copy(alpha = 0.8f), fontSize = 16.sp)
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
                    NumberCell("Σ", labelWidth, bold = true)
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

    // "New game" / type change can be undone for a few seconds
    if (undoSnapshot != null) {
        LaunchedEffect(undoSnapshot) {
            delay(8_000)
            vm.dismissUndo()
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 84.dp)
                .background(Color(0xFF3A3A44), RoundedCornerShape(12.dp))
                .border(1.dp, GridLine, RoundedCornerShape(12.dp))
                .padding(start = 16.dp, end = 4.dp),
        ) {
            Text("Sheet cleared", color = Color.White, fontSize = 16.sp)
            Spacer(Modifier.width(12.dp))
            TextButton(onClick = vm::undo) {
                Text("Undo", color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    }

    if (savingTemplate) {
        TemplateNameDialog(
            existing = templates.map { it.name },
            onSave = { vm.saveTemplate(it); savingTemplate = false },
            onDismiss = { savingTemplate = false },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Start a new game?") },
            text = {
                Text(
                    if (named) "All scores are cleared. The players and row names stay."
                    else "All scores are cleared. The players stay.",
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; vm.clearScores() }) { Text("Clear scores") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmClear = false; choosing = true }) { Text("Change sheet type") }
                    TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
                }
            },
        )
    }
}

@Composable
private fun ScoreModeChooser(
    current: RowMode?,
    templates: List<RowTemplate>,
    onPick: (RowMode) -> Unit,
    onTemplate: (RowTemplate) -> Unit,
    onDeleteTemplate: (RowTemplate) -> Unit,
    onCancel: () -> Unit,
) {
    var deleting by remember { mutableStateOf<RowTemplate?>(null) }
    Column(
        Modifier
            .fillMaxSize()
            .background(SheetBg)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Score Sheet", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(
            "How should the rows work?",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 16.sp,
        )
        Spacer(Modifier.height(24.dp))
        ModeCard(
            emoji = "🔢",
            title = "Continuous Rows",
            text = "Numbered rows 1, 2, 3 … that keep going. One row per round.",
            selected = current == RowMode.CONTINUOUS,
            onClick = { onPick(RowMode.CONTINUOUS) },
        )
        Spacer(Modifier.height(16.dp))
        ModeCard(
            emoji = "🏷️",
            title = "Named Rows",
            text = "Give every row its own name, e.g. one row per scoring rule of the game.",
            selected = current == RowMode.NAMED,
            onClick = { onPick(RowMode.NAMED) },
        )
        if (templates.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Or start from a template:",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(6.dp))
            templates.forEach { t ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .background(HeaderBg, RoundedCornerShape(12.dp))
                        .clickable { onTemplate(t) }
                        .padding(start = 16.dp),
                ) {
                    Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                        Text("📋 ${t.name}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(
                            t.rows.joinToString(" · "),
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = { deleting = t }) {
                        Text("✕", color = Color(0xFFF87171), fontSize = 16.sp)
                    }
                }
            }
        }
        if (current != null) {
            Spacer(Modifier.height(16.dp))
            Text(
                "Picking a type starts with empty scores. The players stay.",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text("Back to the sheet", color = Color.White)
            }
        }
    }

    deleting?.let { t ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete template \"${t.name}\"?") },
            text = { Text("Sheets already using its rows are not affected.") },
            confirmButton = {
                TextButton(onClick = { onDeleteTemplate(t); deleting = null }) {
                    Text("Delete", color = Color(0xFFF87171))
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun TemplateNameDialog(existing: List<String>, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(TextFieldValue("")) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val overwrites = existing.any { it.equals(text.text.trim(), ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save rows as template") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                placeholder = { Text("Name, e.g. the game") },
                supportingText = if (overwrites) {
                    { Text("Replaces the template with this name") }
                } else null,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { if (text.text.isNotBlank()) onSave(text.text) }),
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.text) }, enabled = text.text.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ModeCard(emoji: String, title: String, text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(HeaderBg, RoundedCornerShape(20.dp))
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) Gold else GridLine,
                RoundedCornerShape(20.dp),
            )
            .clickable(onClick = onClick)
            .padding(20.dp),
    ) {
        Text(emoji, fontSize = 36.sp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(text, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
        }
    }
}

/** Name of a row in "Named Rows" mode: tap to rename or delete it. */
@Composable
private fun RowNameCell(
    name: String,
    placeholder: String,
    canRemove: Boolean,
    onRename: (String) -> Unit,
    onRemove: () -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    Box(
        Modifier
            .width(NameColWidth)
            .fillMaxHeight()
            .cellBorder()
            .clickable { editing = true }
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        // Long names shrink and use up to 2 lines before they're cut off.
        BasicText(
            name.ifBlank { placeholder },
            style = TextStyle(
                color = Color.White.copy(alpha = if (name.isBlank()) 0.4f else 0.9f),
                fontWeight = FontWeight.Bold,
                lineHeight = 14.sp,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 14.sp, stepSize = 0.5.sp),
        )
    }

    if (editing) {
        var draft by remember { mutableStateOf(TextFieldValue(name, TextRange(name.length))) }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Row name") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    placeholder = { Text(placeholder) },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onRename(draft.text.trim()); editing = false }),
                    modifier = Modifier.focusRequester(focus),
                )
            },
            confirmButton = {
                TextButton(onClick = { onRename(draft.text.trim()); editing = false }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (canRemove) {
                        TextButton(onClick = { onRemove(); editing = false }) {
                            Text("Delete row", color = Color(0xFFF87171))
                        }
                    }
                    TextButton(onClick = { editing = false }) { Text("Cancel") }
                }
            },
        )
    }
}

@Composable
private fun NumberCell(text: String, width: Dp, bold: Boolean = false) {
    Box(
        Modifier.width(width).fillMaxHeight().cellBorder(),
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
        var draft by remember { mutableStateOf(TextFieldValue(name, TextRange(name.length))) }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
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
                    keyboardActions = KeyboardActions(onDone = { onRename(draft.text.trim()); editing = false }),
                    modifier = Modifier.focusRequester(focus),
                )
            },
            confirmButton = {
                TextButton(onClick = { onRename(draft.text.trim()); editing = false }) { Text("Save") }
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
