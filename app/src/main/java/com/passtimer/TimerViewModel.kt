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

enum class Phase { SETUP, RUNNING, PAUSED, FINISHED }

data class TimerState(
    val phase: Phase = Phase.SETUP,
    val durationMs: Long = 30_000L,
    val remainingMs: Long = 30_000L,
)

class TimerViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    private var tickJob: Job? = null
    /** elapsedRealtime at which the countdown reaches 0 (only valid while RUNNING). */
    private var endAt = 0L

    private val vibrator: Vibrator by lazy {
        val ctx = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }

    /** Change the configured time (only in setup). Clamped to 1 s .. 99:59. */
    fun adjustDuration(deltaMs: Long) {
        _state.update {
            if (it.phase != Phase.SETUP) return@update it
            val d = (it.durationMs + deltaMs).coerceIn(1_000L, 99 * 60_000L + 59_000L)
            it.copy(durationMs = d, remainingMs = d)
        }
    }

    /** Tapping the timer always (re)starts a fresh countdown from the configured time. */
    fun onTimerTapped() {
        vibrator.cancel()
        startCountdown(_state.value.durationMs)
    }

    /** Pause button: freezes a running timer, or continues a paused one. */
    fun onPauseTapped() {
        val s = _state.value
        when (s.phase) {
            Phase.RUNNING -> {
                tickJob?.cancel()
                val left = (endAt - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                _state.value = s.copy(phase = Phase.PAUSED, remainingMs = left)
            }
            Phase.PAUSED -> startCountdown(s.remainingMs)
            else -> Unit
        }
    }

    /** Go back to choosing the time. */
    fun backToSetup() {
        tickJob?.cancel()
        vibrator.cancel()
        _state.update { it.copy(phase = Phase.SETUP, remainingMs = it.durationMs) }
    }

    private fun startCountdown(fromMs: Long) {
        tickJob?.cancel()
        endAt = SystemClock.elapsedRealtime() + fromMs
        _state.update { it.copy(phase = Phase.RUNNING, remainingMs = fromMs) }
        tickJob = viewModelScope.launch {
            while (isActive) {
                val left = endAt - SystemClock.elapsedRealtime()
                if (left <= 0L) {
                    _state.update { it.copy(phase = Phase.FINISHED, remainingMs = 0L) }
                    vibrateFinished()
                    break
                }
                _state.update { it.copy(remainingMs = left) }
                delay(minOf(left, 50L))
            }
        }
    }

    /** 5 buzzes of 0.5 s, separated by 0.5 s pauses. */
    private fun vibrateFinished() {
        val pattern = longArrayOf(0, 500, 500, 500, 500, 500, 500, 500, 500, 500)
        vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }

    override fun onCleared() {
        vibrator.cancel()
    }
}
