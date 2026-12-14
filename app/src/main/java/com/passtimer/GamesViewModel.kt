package com.passtimer

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class Game(val id: Long, val name: String, val checked: Boolean)

/** One game that was actually played: picked by the roulette or entered by hand. */
data class PlayRecord(val id: Long, val game: String, val at: Long, val fromRoulette: Boolean)

const val MAX_SKIP = 10

/** The game list and play history, saved on the phone so they survive closing the app. */
class GamesViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("games", Context.MODE_PRIVATE)

    private val _games = MutableStateFlow(load())
    val games: StateFlow<List<Game>> = _games.asStateFlow()

    /** Newest first. */
    private val _history = MutableStateFlow(loadHistory())
    val history: StateFlow<List<PlayRecord>> = _history.asStateFlow()

    /** The roulette leaves out the games of the last N plays (0 = off). */
    private val _skipLast = MutableStateFlow(prefs.getInt("skipLast", 1).coerceIn(0, MAX_SKIP))
    val skipLast: StateFlow<Int> = _skipLast.asStateFlow()

    // ---------------- game list ----------------

    fun add(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val nextId = (_games.value.maxOfOrNull { it.id } ?: 0L) + 1
        save(_games.value + Game(nextId, trimmed, checked = true))
    }

    fun toggle(id: Long) = save(_games.value.map { if (it.id == id) it.copy(checked = !it.checked) else it })

    fun remove(id: Long) = save(_games.value.filterNot { it.id == id })

    fun setAll(checked: Boolean) = save(_games.value.map { it.copy(checked = checked) })

    /** Checked games that are not being skipped because they were played recently. */
    fun spinCandidates(): List<String> {
        val skipped = skippedNames(_history.value, _skipLast.value)
        return _games.value.filter { it.checked && it.name !in skipped }.map { it.name }
    }

    // ---------------- history ----------------

    fun recordPlay(game: String, fromRoulette: Boolean) {
        val nextId = (_history.value.maxOfOrNull { it.id } ?: 0L) + 1
        saveHistory(listOf(PlayRecord(nextId, game, System.currentTimeMillis(), fromRoulette)) + _history.value)
    }

    fun removePlay(id: Long) = saveHistory(_history.value.filterNot { it.id == id })

    fun adjustSkipLast(delta: Int) {
        val n = (_skipLast.value + delta).coerceIn(0, MAX_SKIP)
        _skipLast.value = n
        prefs.edit().putInt("skipLast", n).apply()
    }

    // ---------------- persistence ----------------

    private fun save(list: List<Game>) {
        _games.value = list
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("id", it.id).put("name", it.name).put("checked", it.checked))
        }
        prefs.edit().putString("list", arr.toString()).apply()
    }

    private fun load(): List<Game> {
        val raw = prefs.getString("list", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Game(o.getLong("id"), o.getString("name"), o.getBoolean("checked"))
            }
        }.getOrDefault(emptyList())
    }

    private fun saveHistory(list: List<PlayRecord>) {
        _history.value = list
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("game", it.game).put("at", it.at)
                    .put("roulette", it.fromRoulette),
            )
        }
        prefs.edit().putString("history", arr.toString()).apply()
    }

    private fun loadHistory(): List<PlayRecord> {
        val raw = prefs.getString("history", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                PlayRecord(o.getLong("id"), o.getString("game"), o.getLong("at"), o.getBoolean("roulette"))
            }
        }.getOrDefault(emptyList())
    }
}

/** Names of the games in the newest [skipLast] history entries. */
fun skippedNames(history: List<PlayRecord>, skipLast: Int): Set<String> =
    history.take(skipLast).map { it.game }.toSet()
