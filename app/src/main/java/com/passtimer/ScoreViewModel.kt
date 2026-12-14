package com.passtimer

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

const val SCORE_MIN_PLAYERS = 1
const val SCORE_MAX_PLAYERS = 10
private const val START_ROWS = 10
private const val START_NAMED_ROWS = 5

/** How the rows of the sheet work. */
enum class RowMode {
    /** Numbered rows 1, 2, 3 … that keep going (one per round). */
    CONTINUOUS,
    /** A fixed set of rows the players name themselves (e.g. one per scoring rule). */
    NAMED,
}

/** Soft, lightly saturated colours; one per player. */
val PlayerColors = listOf(
    0xFFE8A9A9, 0xFFA9C9E8, 0xFFABD6B4, 0xFFE8D5A4, 0xFFC9B6E8,
    0xFFE8C2A4, 0xFFA4D8D6, 0xFFE2B4D2, 0xFFC9D8A4, 0xFFBCC0D4,
).map { androidx.compose.ui.graphics.Color(it) }

data class ScoreSheet(
    val players: List<String> = listOf("Player 1", "Player 2"),
    /** Index into [PlayerColors] for each player. */
    val colors: List<Int> = listOf(0, 1),
    /** rows[r][c] = what was typed for player c in row r (kept as text; non-numbers are ignored). */
    val rows: List<List<String>> = List(START_ROWS) { List(2) { "" } },
    /** null = not chosen yet, the sheet type selection is shown. */
    val mode: RowMode? = null,
    /** One name per row; only used with [RowMode.NAMED]. */
    val rowNames: List<String> = emptyList(),
) {
    val totals: List<Double>
        get() = players.indices.map { c -> rows.sumOf { parseScore(it.getOrElse(c) { "" }) ?: 0.0 } }
}

/** A saved set of row names for "Named Rows", e.g. all scoring categories of one game. */
data class RowTemplate(val name: String, val rows: List<String>)

private fun freeColor(used: List<Int>): Int =
    PlayerColors.indices.firstOrNull { it !in used } ?: (used.size % PlayerColors.size)

/** "12", "-3", "2,5" and "2.5" count; anything else is ignored. */
fun parseScore(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

fun formatScore(v: Double): String =
    if (v == Math.floor(v) && !v.isInfinite()) v.toLong().toString()
    else "%.2f".format(v).trimEnd('0').trimEnd('.', ',')

/** The score sheet, saved on the phone so it survives closing the app. */
class ScoreViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("score", Context.MODE_PRIVATE)

    private val _sheet = MutableStateFlow(load())
    val sheet: StateFlow<ScoreSheet> = _sheet.asStateFlow()

    /** The sheet as it was before "New game" / a type change, while that can still be undone. */
    private val _undo = MutableStateFlow<ScoreSheet?>(null)
    val undoSnapshot: StateFlow<ScoreSheet?> = _undo.asStateFlow()

    private val _templates = MutableStateFlow(loadTemplates())
    val templates: StateFlow<List<RowTemplate>> = _templates.asStateFlow()

    fun setCell(row: Int, col: Int, value: String) = edit { s ->
        val rows = s.rows.toMutableList()
        rows[row] = rows[row].toMutableList().also { it[col] = value }
        // Continuous rows: always keep an empty row at the bottom, so the sheet never runs out.
        if (s.mode != RowMode.NAMED && rows.last().any { it.isNotBlank() }) rows += List(s.players.size) { "" }
        s.copy(rows = rows)
    }

    fun rename(col: Int, name: String) = edit { s ->
        s.copy(players = s.players.toMutableList().also { it[col] = name })
    }

    fun addPlayer() = edit { s ->
        if (s.players.size >= SCORE_MAX_PLAYERS) s
        else s.copy(
            players = s.players + "Player ${s.players.size + 1}",
            colors = s.colors + freeColor(s.colors),
            rows = s.rows.map { it + "" },
        )
    }

    /** Tap the colour dot: switch this player to the next colour nobody else has. */
    fun cycleColor(col: Int) = edit { s ->
        val others = s.colors.filterIndexed { i, _ -> i != col }.toSet()
        var next = s.colors[col]
        do { next = (next + 1) % PlayerColors.size } while (next in others && next != s.colors[col])
        s.copy(colors = s.colors.toMutableList().also { it[col] = next })
    }

    fun removePlayer(col: Int) = edit { s ->
        if (s.players.size <= SCORE_MIN_PLAYERS) s
        else s.copy(
            players = s.players.filterIndexed { i, _ -> i != col },
            colors = s.colors.filterIndexed { i, _ -> i != col },
            rows = s.rows.map { r -> r.filterIndexed { i, _ -> i != col } },
        )
    }

    /** New game: same players (and row names), all scores cleared. */
    fun clearScores() = undoable { s ->
        if (s.mode == RowMode.NAMED) s.copy(rows = s.rows.map { r -> r.map { "" } })
        else s.copy(rows = List(START_ROWS) { List(s.players.size) { "" } })
    }

    /** Picks the sheet type; starts with empty scores, players stay. */
    fun chooseMode(mode: RowMode) = undoable { s ->
        when (mode) {
            RowMode.CONTINUOUS -> s.copy(
                mode = mode,
                rows = List(START_ROWS) { List(s.players.size) { "" } },
                rowNames = emptyList(),
            )
            RowMode.NAMED -> s.copy(
                mode = mode,
                rows = List(START_NAMED_ROWS) { List(s.players.size) { "" } },
                rowNames = List(START_NAMED_ROWS) { "" },
            )
        }
    }

    // ---- named rows ----

    fun addRow() = edit { s ->
        s.copy(rows = s.rows + listOf(List(s.players.size) { "" }), rowNames = s.rowNames + "")
    }

    fun renameRow(row: Int, name: String) = edit { s ->
        s.copy(rowNames = s.rowNames.toMutableList().also { it[row] = name })
    }

    fun removeRow(row: Int) = edit { s ->
        if (s.rows.size <= 1) s
        else s.copy(
            rows = s.rows.filterIndexed { i, _ -> i != row },
            rowNames = s.rowNames.filterIndexed { i, _ -> i != row },
        )
    }

    // ---- undo (for "New game" and type/template changes) ----

    /** Restores the sheet from before the last "New game" / type change. */
    fun undo() {
        val before = _undo.value ?: return
        edit { before }
    }

    fun dismissUndo() {
        _undo.value = null
    }

    /** Like [edit], but remembers the old sheet so the change can be undone. */
    private inline fun undoable(change: (ScoreSheet) -> ScoreSheet) {
        val before = _sheet.value
        edit(change)
        // Nothing to undo on the very first type choice or if nothing changed
        if (before.mode != null && before != _sheet.value) _undo.value = before
    }

    // ---- templates for named rows ----

    /** Saves the current row names under [name] (replaces a template with the same name). */
    fun saveTemplate(name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        val rows = _sheet.value.rowNames.mapIndexed { i, r -> r.ifBlank { "Row ${i + 1}" } }
        val others = _templates.value.filterNot { it.name.equals(n, ignoreCase = true) }
        saveTemplates((others + RowTemplate(n, rows)).sortedWith(compareBy(GameNameOrder) { it.name }))
    }

    fun deleteTemplate(name: String) = saveTemplates(_templates.value.filterNot { it.name == name })

    /** Starts a named-rows sheet with the template's rows; scores are empty, players stay. */
    fun applyTemplate(t: RowTemplate) = undoable { s ->
        s.copy(
            mode = RowMode.NAMED,
            rowNames = t.rows,
            rows = List(t.rows.size.coerceAtLeast(1)) { List(s.players.size) { "" } },
        )
    }

    private fun saveTemplates(list: List<RowTemplate>) {
        _templates.value = list
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("name", it.name).put("rows", JSONArray(it.rows))) }
        prefs.edit().putString("templates", arr.toString()).apply()
    }

    private fun loadTemplates(): List<RowTemplate> = runCatching {
        val arr = JSONArray(prefs.getString("templates", "[]"))
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val rows = o.getJSONArray("rows")
            RowTemplate(o.getString("name"), List(rows.length()) { rows.getString(it) })
        }
    }.getOrDefault(emptyList())

    private inline fun edit(change: (ScoreSheet) -> ScoreSheet) {
        val new = change(_sheet.value)
        _undo.value = null // any other change makes the old sheet stale
        _sheet.value = new
        prefs.edit()
            .putString("players", JSONArray(new.players).toString())
            .putString("colors", JSONArray(new.colors).toString())
            .putString("rows", JSONArray(new.rows.map { JSONArray(it) }).toString())
            .putString("mode", new.mode?.name)
            .putString("rowNames", JSONArray(new.rowNames).toString())
            .apply()
    }

    private fun load(): ScoreSheet = runCatching {
        val p = JSONArray(prefs.getString("players", null) ?: return ScoreSheet())
        val players = List(p.length()) { p.getString(it) }
        val savedColors = runCatching {
            val a = JSONArray(prefs.getString("colors", "[]"))
            List(a.length()) { a.getInt(it) % PlayerColors.size }
        }.getOrDefault(emptyList())
        val colors = if (savedColors.size == players.size) savedColors else players.indices.map { it % PlayerColors.size }
        val r = JSONArray(prefs.getString("rows", "[]"))
        val rows = List(r.length()) { i ->
            val row = r.getJSONArray(i)
            List(players.size) { c -> if (c < row.length()) row.getString(c) else "" }
        }.ifEmpty { List(START_ROWS) { List(players.size) { "" } } }
        // Sheets saved before there was a choice were continuous.
        val mode = prefs.getString("mode", null)?.let { m -> RowMode.entries.firstOrNull { it.name == m } }
            ?: RowMode.CONTINUOUS
        val rowNames = if (mode == RowMode.NAMED) {
            val a = JSONArray(prefs.getString("rowNames", "[]"))
            List(rows.size) { i -> if (i < a.length()) a.getString(i) else "" }
        } else emptyList()
        ScoreSheet(players, colors, rows, mode, rowNames)
    }.getOrDefault(ScoreSheet())
}
