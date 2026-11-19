package com.android.bingo.ui

import com.android.bingo.engine.Card
import com.android.bingo.engine.generateCard
import com.android.bingo.model.LocalPlayer

enum class GameMode {
    LOCAL_BOTS,
    ONLINE_MULTIPLAYER
}

enum class GameScreenState {
    HOME,
    CREATE_ROOM,
    JOIN_ROOM,
    LOBBY,
    CARD_SETUP,
    PLAYING,
    FINISHED,
    SETTINGS
}

data class GameUiState(
    val screenState: GameScreenState = GameScreenState.HOME,
    val gameMode: GameMode = GameMode.LOCAL_BOTS,
    val playerName: String = "Alex",
    val botCount: Int = 3,
    val maxPlayers: Int = 4,
    val includeDiagonals: Boolean = true,
    val simultaneousWinners: Boolean = true,
    val turnDurationSeconds: Int = 30,
    val playerCard: Card = generateCard(),
    val players: List<LocalPlayer> = emptyList(),
    val currentTurnIndex: Int = 0,
    val callHistory: List<Int> = emptyList(),
    val turnSecondsRemaining: Int = 30,
    val winners: List<LocalPlayer> = emptyList(),

    // Online Multiplayer
    val serverUrl: String = "https://bingo-q0ln.onrender.com",
    val roomCode: String = "",
    val myPlayerId: String = "",
    val isHost: Boolean = false,
    val joinRoomInput: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,

    // Settings
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val currentTheme: String = "Midnight"
) {
    val currentPlayer: LocalPlayer?
        get() = players.getOrNull(currentTurnIndex)

    val isHumanTurn: Boolean
        get() = if (gameMode == GameMode.LOCAL_BOTS) {
            currentPlayer?.isBot == false
        } else {
            currentPlayer?.id == myPlayerId
        }

    val uncalledNumbers: List<Int>
        get() = (1..25).filter { it !in callHistory }
}
