package com.passtimer

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray

const val MIN_PLAYERS = 2
const val MAX_PLAYERS = 8

data class ChessSettings(
    val initialMs: Long = 5 * 60_000L,
    val incrementMs: Long = 3_000L,
    /** Names in turn order. */
    val names: List<String> = listOf("Player 1", "Player 2"),
    /** Index into [names] of who moves first. */
    val starter: Int = 0,
)

enum class ChessPhase {
    SETUP,
    READY,    // clocks set, waiting for the first tap
    RUNNING,
    PAUSED,
    FLAGGED,  // active player just ran out; waiting for a tap to pass on
    OVER,     // fewer than two players have time left
}

data class ChessPlayer(val name: String, val remainingMs: Long, val flagged: Boolean = false)

data class ChessState(
    val phase: ChessPhase = ChessPhase.SETUP,
    val players: List<ChessPlayer> = emptyList(),
    val active: Int = 0,
)

class ChessClockViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("chess", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<ChessSettings> = _settings.asStateFlow()

    private val _state = MutableStateFlow(ChessState())
    val state: StateFlow<ChessState> = _state.asStateFlow()

    private var tickJob: Job? = null
    /** Active player's remaining time when their clock last started, and when that was. */
    private var turnStartRemaining = 0L
    private var turnStartedAt = 0L

    private val vibrator: Vibrator by lazy {
        val ctx = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }

    // ---------------- setup ----------------

    fun adjustInitial(deltaMs: Long) = editSettings {
        it.copy(initialMs = (it.initialMs + deltaMs).coerceIn(10_000L, 3 * 3_600_000L))
    }

    fun adjustIncrement(deltaMs: Long) = editSettings {
        it.copy(incrementMs = (it.incrementMs + deltaMs).coerceIn(0L, 5 * 60_000L))
    }

    fun rename(index: Int, name: String) = editSettings {
        it.copy(names = it.names.toMutableList().also { l -> l[index] = name })
    }

    fun addPlayer() = editSettings {
        if (it.names.size >= MAX_PLAYERS) it
        else it.copy(names = it.names + "Player ${it.names.size + 1}")
    }

    fun removePlayer(index: Int) = editSettings {
        if (it.names.size <= MIN_PLAYERS) return@editSettings it
        val starter = when {
            index < it.starter -> it.starter - 1
            index == it.starter -> 0
            else -> it.starter
        }
        it.copy(names = it.names.filterIndexed { i, _ -> i != index }, starter = starter)
    }

    /** Move a player one place up (-1) or down (+1) in the turn order. */
    fun move(index: Int, dir: Int) = editSettings {
        val j = index + dir
        if (j !in it.names.indices) return@editSettings it
        val names = it.names.toMutableList()
        names[index] = names[j].also { names[j] = names[index] }
        val starter = when (it.starter) {
            index -> j
            j -> index
            else -> it.starter
        }
        it.copy(names = names, starter = starter)
    }

    fun setStarter(index: Int) = editSettings { it.copy(starter = index) }

    // ---------------- game ----------------

    fun startGame() = resetAll()

    /** Every clock back to the initial time, starting player to move, waiting for the first tap. */
    fun resetAll() {
        tickJob?.cancel()
        vibrator.cancel()
        val s = _settings.value
        _state.value = ChessState(
            phase = ChessPhase.READY,
            players = s.names.mapIndexed { i, n ->
                ChessPlayer(n.ifBlank { "Player ${i + 1}" }, s.initialMs)
            },
            active = s.starter.coerceIn(0, s.names.lastIndex),
        )
    }

    fun backToSetup() {
        tickJob?.cancel()
        vibrator.cancel()
        _state.value = ChessState()
    }

    /** The big tap on the active player's clock. */
    fun onActiveTapped() {
        val s = _state.value
        when (s.phase) {
            ChessPhase.READY -> runClock(s.active)
            ChessPhase.RUNNING -> {
                // Move done: bank the increment and hand over.
                val left = currentRemaining()
                val players = s.players.toMutableList()
                players[s.active] = players[s.active].copy(remainingMs = left + _settings.value.incrementMs)
                _state.value = s.copy(players = players)
                passTurn(from = s.active)
            }
            ChessPhase.FLAGGED -> passTurn(from = s.active)
            else -> Unit
        }
    }

    fun togglePause() {
        val s = _state.value
        when (s.phase) {
            ChessPhase.RUNNING -> {
                tickJob?.cancel()
                val players = s.players.toMutableList()
                players[s.active] = players[s.active].copy(remainingMs = currentRemaining())
                _state.value = s.copy(phase = ChessPhase.PAUSED, players = players)
            }
            ChessPhase.PAUSED -> runClock(s.active)
            else -> Unit
        }
    }

    private fun passTurn(from: Int) {
        tickJob?.cancel()
        val players = _state.value.players
        val alive = players.count { !it.flagged }
        if (alive < 2) {
            _state.update { it.copy(phase = ChessPhase.OVER) }
            return
        }
        var next = from
        do { next = (next + 1) % players.size } while (players[next].flagged)
        runClock(next)
    }

    private fun runClock(index: Int) {
        tickJob?.cancel()
        turnStartRemaining = _state.value.players[index].remainingMs
        turnStartedAt = SystemClock.elapsedRealtime()
        _state.update { it.copy(phase = ChessPhase.RUNNING, active = index) }
        tickJob = viewModelScope.launch {
            while (isActive) {
                val left = currentRemaining()
                if (left <= 0L) {
                    flag(index)
                    break
                }
                _state.update { st ->
                    val p = st.players.toMutableList()
                    p[index] = p[index].copy(remainingMs = left)
                    st.copy(players = p)
                }
                delay(minOf(left, 50L))
            }
        }
    }

    private fun flag(index: Int) {
        _state.update { st ->
            val p = st.players.toMutableList()
            p[index] = p[index].copy(remainingMs = 0L, flagged = true)
            val over = p.count { !it.flagged } < 2
            st.copy(players = p, phase = if (over) ChessPhase.OVER else ChessPhase.FLAGGED)
        }
        vibrator.vibrate(VibrationEffect.createOneShot(400L, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun currentRemaining() =
        (turnStartRemaining - (SystemClock.elapsedRealtime() - turnStartedAt)).coerceAtLeast(0L)

    // ---------------- persistence ----------------

    private inline fun editSettings(change: (ChessSettings) -> ChessSettings) {
        val new = change(_settings.value)
        _settings.value = new
        prefs.edit()
            .putLong("initialMs", new.initialMs)
            .putLong("incrementMs", new.incrementMs)
            .putString("names", JSONArray(new.names).toString())
            .putInt("starter", new.starter)
            .apply()
    }

    private fun loadSettings(): ChessSettings {
        val d = ChessSettings()
        val names = runCatching {
            val arr = JSONArray(prefs.getString("names", null) ?: return@runCatching d.names)
            List(arr.length()) { arr.getString(it) }
        }.getOrDefault(d.names).takeIf { it.size in MIN_PLAYERS..MAX_PLAYERS } ?: d.names
        return ChessSettings(
            initialMs = prefs.getLong("initialMs", d.initialMs),
            incrementMs = prefs.getLong("incrementMs", d.incrementMs),
            names = names,
            starter = prefs.getInt("starter", 0).coerceIn(0, names.lastIndex),
        )
    }

    override fun onCleared() {
        vibrator.cancel()
    }
}
