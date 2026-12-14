package com.passtimer

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

const val SCORE_MIN_PLAYERS = 1
const val SCORE_MAX_PLAYERS = 10
private const val START_ROWS = 10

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
) {
    val totals: List<Double>
        get() = players.indices.map { c -> rows.sumOf { parseScore(it.getOrElse(c) { "" }) ?: 0.0 } }
}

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

    fun setCell(row: Int, col: Int, value: String) = edit { s ->
        val rows = s.rows.toMutableList()
        rows[row] = rows[row].toMutableList().also { it[col] = value }
        // Always keep an empty row at the bottom, so the sheet never runs out.
        if (rows.last().any { it.isNotBlank() }) rows += List(s.players.size) { "" }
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

    /** New game: same players, all scores cleared. */
    fun clearScores() = edit { s ->
        s.copy(rows = List(START_ROWS) { List(s.players.size) { "" } })
    }

    private inline fun edit(change: (ScoreSheet) -> ScoreSheet) {
        val new = change(_sheet.value)
        _sheet.value = new
        prefs.edit()
            .putString("players", JSONArray(new.players).toString())
            .putString("colors", JSONArray(new.colors).toString())
            .putString("rows", JSONArray(new.rows.map { JSONArray(it) }).toString())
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
        ScoreSheet(players, colors, rows)
    }.getOrDefault(ScoreSheet())
}
