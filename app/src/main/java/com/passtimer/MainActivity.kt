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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class Screen { MENU, TIMER, GAMES, ROULETTE, CHESS }

class MainActivity : ComponentActivity() {

    private val timerVm: TimerViewModel by viewModels()
    private val gamesVm: GamesViewModel by viewModels()
    private val chessVm: ChessClockViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var screen by rememberSaveable { mutableStateOf(Screen.MENU) }

                BackHandler(enabled = screen != Screen.MENU) {
                    screen = if (screen == Screen.ROULETTE) Screen.GAMES else Screen.MENU
                }

                when (screen) {
                    Screen.MENU -> MenuScreen(
                        onTimer = { screen = Screen.TIMER },
                        onRoulette = { screen = Screen.GAMES },
                        onChess = { screen = Screen.CHESS },
                    )
                    Screen.TIMER -> TimerRoute(timerVm)
                    Screen.CHESS -> ChessClockRoute(chessVm)
                    Screen.GAMES -> GamesScreen(gamesVm, onConfirm = { screen = Screen.ROULETTE })
                    Screen.ROULETTE -> RouletteScreen(
                        games = gamesVm.selectedNames(),
                        onEditGames = { screen = Screen.GAMES },
                    )
                }
            }
        }
    }
}

@Composable
fun MenuScreen(onTimer: () -> Unit, onRoulette: () -> Unit, onChess: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1E1E24))
            .safeDrawingPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MenuButton("Jonathan Timer", Color(0xFF14532D), onTimer)
        Spacer(Modifier.height(24.dp))
        MenuButton("Game Roulette", Color(0xFF7F1D1D), onRoulette)
        Spacer(Modifier.height(24.dp))
        MenuButton("Chess Clock", Color(0xFF1E3A8A), onChess)
    }
}

@Composable
private fun MenuButton(label: String, color: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(120.dp),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
    ) {
        Text(label, fontSize = 30.sp, fontWeight = FontWeight.Bold)
    }
}
