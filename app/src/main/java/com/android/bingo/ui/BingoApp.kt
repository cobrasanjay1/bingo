package com.android.bingo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.bingo.offline.NearbyService
import com.android.bingo.ui.screens.CardSetupScreen
import com.android.bingo.ui.screens.CreateRoomScreen
import com.android.bingo.ui.screens.GameScreen
import com.android.bingo.ui.screens.HomeScreen
import com.android.bingo.ui.screens.JoinRoomScreen
import com.android.bingo.ui.screens.LobbyScreen
import com.android.bingo.ui.screens.NearbyScreen
import com.android.bingo.ui.screens.ResultScreen
import com.android.bingo.ui.screens.SettingsScreen
import com.android.bingo.ui.theme.BingoTheme

@Composable
fun BingoApp(
    viewModel: GameViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        val prefs = com.android.bingo.util.PreferencesManager(context.applicationContext)
        viewModel.attachPreferences(prefs)
        viewModel.attachNearby(NearbyService(context.applicationContext))
    }

    // Intercept system back button/gesture to navigate back to Home instead of closing the app
    if (uiState.screenState != GameScreenState.HOME) {
        BackHandler {
            viewModel.backToHome()
        }
    }

    BingoTheme(themeName = uiState.currentTheme) {
        when (uiState.screenState) {
            GameScreenState.HOME -> {
                HomeScreen(
                    state = uiState,
                    onPlayerNameChange = viewModel::updatePlayerName,
                    onBotCountChange = viewModel::updateBotCount,
                    onGoToCreateRoom = viewModel::goToCreateRoom,
                    onGoToJoinRoom = viewModel::goToJoinRoom,
                    onGoToSettings = viewModel::goToSettings
                )
            }
            GameScreenState.CREATE_ROOM -> {
                CreateRoomScreen(
                    state = uiState,
                    onBack = viewModel::backToHome,
                    onMaxPlayersChange = viewModel::updateMaxPlayers,
                    onToggleDiagonals = viewModel::toggleDiagonals,
                    onToggleSimultaneousWinners = viewModel::toggleSimultaneousWinners,
                    onTurnDurationChange = viewModel::updateTurnDuration,
                    onPlayVsBots = {
                        viewModel.selectGameMode(GameMode.LOCAL_BOTS)
                        viewModel.goToCardSetup()
                    },
                    onCreateOnlineRoom = viewModel::createOnlineRoom,
                    onHostNearbyRoom = viewModel::hostNearbyRoom
                )
            }
            GameScreenState.JOIN_ROOM -> {
                JoinRoomScreen(
                    state = uiState,
                    onBack = viewModel::backToHome,
                    onJoinCodeChange = viewModel::updateJoinCodeInput,
                    onPlayerNameChange = viewModel::updatePlayerName,
                    onJoinRoom = viewModel::joinOnlineRoom,
                    onSearchNearby = viewModel::searchNearbyGames,
                    onJoinNearbyHost = viewModel::joinNearbyHost
                )
            }
            GameScreenState.LOBBY -> {
                LobbyScreen(
                    state = uiState,
                    onBack = {
                        if (uiState.isHost) viewModel.goToCreateRoom()
                        else viewModel.goToJoinRoom()
                    },
                    onGoToCardSetup = viewModel::goToCardSetup,
                    onStartGame = viewModel::startGame,
                    onLeaveRoom = viewModel::backToHome,
                    onDismissError = viewModel::dismissError
                )
            }
            GameScreenState.CARD_SETUP -> {
                CardSetupScreen(
                    card = uiState.playerCard,
                    onBack = {
                        if (uiState.gameMode == GameMode.LOCAL_BOTS) viewModel.backToHome()
                        else viewModel.backToHome()
                    },
                    onShuffle = viewModel::shuffleCard,
                    onSwapCells = viewModel::swapCardCells,
                    onLockCard = viewModel::startGame,
                    isLocal = uiState.gameMode == GameMode.LOCAL_BOTS
                )
            }
            GameScreenState.PLAYING -> {
                GameScreen(
                    state = uiState,
                    onCallNumber = viewModel::callNumber,
                    onLeave = viewModel::backToHome,
                    onDismissError = viewModel::dismissError
                )
            }
            GameScreenState.FINISHED -> {
                ResultScreen(
                    state = uiState,
                    onPlayAgain = viewModel::restartGame,
                    onBackToHome = viewModel::backToHome
                )
            }
            GameScreenState.NEARBY -> {
                NearbyScreen(
                    state = uiState,
                    onBack = viewModel::backToHome,
                    onPlayerNameChange = viewModel::updatePlayerName,
                    onHost = viewModel::hostNearbyRoom,
                    onSearch = viewModel::searchNearbyGames,
                    onJoin = viewModel::joinNearbyHost,
                    onDismissError = viewModel::dismissError
                )
            }
            GameScreenState.SETTINGS -> {
                SettingsScreen(
                    state = uiState,
                    onBack = viewModel::backToHome,
                    onPlayerNameChange = viewModel::updatePlayerName,
                    onToggleSound = viewModel::toggleSound,
                    onToggleHaptics = viewModel::toggleHaptics,
                    onThemeChange = viewModel::updateTheme
                )
            }
        }
    }
}
