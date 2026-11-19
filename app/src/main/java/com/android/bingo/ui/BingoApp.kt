package com.android.bingo.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.bingo.ui.screens.CardSetupScreen
import com.android.bingo.ui.screens.GameScreen
import com.android.bingo.ui.screens.HomeScreen
import com.android.bingo.ui.screens.ResultScreen

@Composable
fun BingoApp(
    viewModel: GameViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    when (uiState.screenState) {
        GameScreenState.HOME -> {
            HomeScreen(
                state = uiState,
                onPlayerNameChange = viewModel::updatePlayerName,
                onBotCountChange = viewModel::updateBotCount,
                onToggleDiagonals = viewModel::toggleDiagonals,
                onStartGame = viewModel::goToCardSetup
            )
        }
        GameScreenState.CARD_SETUP -> {
            CardSetupScreen(
                card = uiState.playerCard,
                onShuffle = viewModel::shuffleCard,
                onLockCard = viewModel::startGame
            )
        }
        GameScreenState.PLAYING -> {
            GameScreen(
                state = uiState,
                onCallNumber = viewModel::callNumber
            )
        }
        GameScreenState.FINISHED -> {
            ResultScreen(
                state = uiState,
                onRematch = viewModel::restartGame,
                onBackToHome = viewModel::backToHome
            )
        }
    }
}
