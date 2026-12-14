package com.passtimer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

enum class Screen { MENU, TIMER, GAMES, ROULETTE, CHESS, PICKER, HISTORY, SCORE }

class MainActivity : ComponentActivity() {

    private val timerVm: TimerViewModel by viewModels()
    private val gamesVm: GamesViewModel by viewModels()
    private val chessVm: ChessClockViewModel by viewModels()
    private val scoreVm: ScoreViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var screen by rememberSaveable { mutableStateOf(Screen.MENU) }

                BackHandler(enabled = screen != Screen.MENU) {
                    screen = if (screen == Screen.ROULETTE || screen == Screen.HISTORY) Screen.GAMES else Screen.MENU
                }

                when (screen) {
                    Screen.MENU -> MenuScreen(
                        onTimer = { screen = Screen.TIMER },
                        onRoulette = { screen = Screen.GAMES },
                        onChess = { screen = Screen.CHESS },
                        onPicker = { screen = Screen.PICKER },
                        onScore = { screen = Screen.SCORE },
                    )
                    Screen.TIMER -> TimerRoute(timerVm)
                    Screen.CHESS -> ChessClockRoute(chessVm)
                    Screen.PICKER -> FingerPickerScreen()
                    Screen.SCORE -> ScoreSheetScreen(scoreVm)
                    Screen.GAMES -> GamesScreen(
                        gamesVm,
                        onConfirm = { screen = Screen.ROULETTE },
                        onHistory = { screen = Screen.HISTORY },
                    )
                    Screen.HISTORY -> HistoryScreen(gamesVm, onBack = { screen = Screen.GAMES })
                    Screen.ROULETTE -> {
                        // Collected so the wheel updates as soon as a play is recorded.
                        val games by gamesVm.games.collectAsStateWithLifecycle()
                        val history by gamesVm.history.collectAsStateWithLifecycle()
                        val skipLast by gamesVm.skipLast.collectAsStateWithLifecycle()
                        val playersTonight by gamesVm.playersTonight.collectAsStateWithLifecycle()
                        val candidates = remember(games, history, skipLast, playersTonight) { gamesVm.spinCandidates() }
                        RouletteScreen(
                            games = candidates,
                            onEditGames = { screen = Screen.GAMES },
                            onPlay = { gamesVm.recordPlay(it, fromRoulette = true) },
                        )
                    }
                }
            }
        }
    }
}
