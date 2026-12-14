package com.passtimer

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class Game(
    val id: Long,
    val name: String,
    val checked: Boolean,
    /** Player range the game works for; null = no limit on that side. */
    val minPlayers: Int? = null,
    val maxPlayers: Int? = null,
) {
    /** Whether the game can be played with [players] people (0 = player count not set → everything fits). */
    fun fits(players: Int): Boolean =
        players <= 0 || ((minPlayers ?: 0) <= players && players <= (maxPlayers ?: Int.MAX_VALUE))

    /** "2–4", "3+", "up to 5", or null if no range is set. */
    val playerRange: String?
        get() = when {
            minPlayers != null && maxPlayers != null ->
                if (minPlayers == maxPlayers) "$minPlayers" else "$minPlayers–$maxPlayers"
            minPlayers != null -> "$minPlayers+"
            maxPlayers != null -> "up to $maxPlayers"
            else -> null
        }
}

/** Largest player count you can pick for a game or for "players tonight". */
const val MAX_GAME_PLAYERS = 20

/** One game that was actually played: picked by the roulette or entered by hand. */
data class PlayRecord(val id: Long, val game: String, val at: Long, val fromRoulette: Boolean)

const val MAX_SKIP = 10

/** Longest allowed game name (keeps the roulette labels readable). */
const val MAX_GAME_NAME = 40

/** Game names are compared ignoring case and outer spaces ("catan " == "Catan"). */
fun gameKey(name: String): String = name.trim().lowercase()

/** Alphabetical, language-aware order (Ärger next to A, not after Z), ignoring case. */
private val nameCollator = java.text.Collator.getInstance().apply {
    strength = java.text.Collator.SECONDARY
}
val GameNameOrder: Comparator<String> = Comparator { a, b -> nameCollator.compare(a, b) }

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

    /** How many people are playing tonight; the roulette only offers games for that many (0 = not set). */
    private val _playersTonight = MutableStateFlow(prefs.getInt("playersTonight", 0).coerceIn(0, MAX_GAME_PLAYERS))
    val playersTonight: StateFlow<Int> = _playersTonight.asStateFlow()

    // ---------------- game list ----------------

    /** True if another game (not [exceptId]) already has this name, ignoring case and outer spaces. */
    fun isTaken(name: String, exceptId: Long? = null): Boolean =
        _games.value.any { it.id != exceptId && gameKey(it.name) == gameKey(name) }

    fun add(name: String) {
        val trimmed = name.trim().take(MAX_GAME_NAME).trim()
        if (trimmed.isEmpty() || isTaken(trimmed)) return
        val nextId = (_games.value.maxOfOrNull { it.id } ?: 0L) + 1
        save(_games.value + Game(nextId, trimmed, checked = true))
    }

    /** Renames a game; its history entries follow, so "played recently" still applies. */
    fun rename(id: Long, name: String) {
        val trimmed = name.trim().take(MAX_GAME_NAME).trim()
        val old = _games.value.firstOrNull { it.id == id }?.name ?: return
        if (trimmed.isEmpty() || trimmed == old || isTaken(trimmed, exceptId = id)) return
        save(_games.value.map { if (it.id == id) it.copy(name = trimmed) else it })
        if (_history.value.any { it.game == old }) {
            saveHistory(_history.value.map { if (it.game == old) it.copy(game = trimmed) else it })
        }
    }

    /** Sets the player range of a game (null = no limit); min and max are swapped if needed. */
    fun setPlayerRange(id: Long, min: Int?, max: Int?) {
        val (lo, hi) = if (min != null && max != null && min > max) max to min else min to max
        save(_games.value.map { if (it.id == id) it.copy(minPlayers = lo, maxPlayers = hi) else it })
    }

    fun adjustPlayersTonight(delta: Int) {
        val n = (_playersTonight.value + delta).coerceIn(0, MAX_GAME_PLAYERS)
        _playersTonight.value = n
        prefs.edit().putInt("playersTonight", n).apply()
    }

    fun toggle(id: Long) = save(_games.value.map { if (it.id == id) it.copy(checked = !it.checked) else it })

    /** Deletes a game together with its history entries (unless another game has the same name). */
    fun remove(id: Long) {
        val name = _games.value.firstOrNull { it.id == id }?.name ?: return
        val remaining = _games.value.filterNot { it.id == id }
        save(remaining)
        if (remaining.none { it.name == name } && _history.value.any { it.game == name }) {
            saveHistory(_history.value.filterNot { it.game == name })
        }
    }

    fun playCount(name: String): Int = _history.value.count { it.game == name }

    /** Checks/unchecks all games, or only those in [ids] (e.g. the current search results). */
    fun setAll(checked: Boolean, ids: Set<Long>? = null) =
        save(_games.value.map { if (ids == null || it.id in ids) it.copy(checked = checked) else it })

    /** Checked games that fit tonight's player count and weren't played recently. */
    fun spinCandidates(): List<String> {
        val skipped = skippedNames(_history.value, _skipLast.value)
        val players = _playersTonight.value
        return _games.value.filter { it.checked && it.name !in skipped && it.fits(players) }.map { it.name }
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
            val o = JSONObject().put("id", it.id).put("name", it.name).put("checked", it.checked)
            it.minPlayers?.let { v -> o.put("min", v) }
            it.maxPlayers?.let { v -> o.put("max", v) }
            arr.put(o)
        }
        prefs.edit().putString("list", arr.toString()).apply()
    }

    private fun load(): List<Game> {
        val raw = prefs.getString("list", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Game(
                    o.getLong("id"),
                    o.getString("name"),
                    o.getBoolean("checked"),
                    minPlayers = if (o.has("min")) o.getInt("min") else null,
                    maxPlayers = if (o.has("max")) o.getInt("max") else null,
                )
            }
                // Lists saved before names had to be unique: keep the first of each, checked if any was
                .groupBy { gameKey(it.name) }
                .values
                .map { same -> same.first().copy(checked = same.any { it.checked }) }
        }.getOrDefault(emptyList())
    }

    private fun saveHistory(unsorted: List<PlayRecord>) {
        val list = unsorted.sortedWith(LastPlayedFirst)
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
            }.sortedWith(LastPlayedFirst)
        }.getOrDefault(emptyList())
    }
}

/** History order: most recently played first (newer entry wins on equal times). */
private val LastPlayedFirst = compareByDescending<PlayRecord> { it.at }.thenByDescending { it.id }

/** Names of the games in the newest [skipLast] history entries. */
fun skippedNames(history: List<PlayRecord>, skipLast: Int): Set<String> =
    history.take(skipLast).map { it.game }.toSet()
