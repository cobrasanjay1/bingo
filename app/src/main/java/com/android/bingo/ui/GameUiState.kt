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
    LOBBY,
    CARD_SETUP,
    PLAYING,
    FINISHED
}

data class GameUiState(
    val screenState: GameScreenState = GameScreenState.HOME,
    val gameMode: GameMode = GameMode.LOCAL_BOTS,
    val playerName: String = "Player 1",
    val botCount: Int = 3,
    val includeDiagonals: Boolean = true,
    val playerCard: Card = generateCard(),
    val players: List<LocalPlayer> = emptyList(),
    val currentTurnIndex: Int = 0,
    val callHistory: List<Int> = emptyList(),
    val turnSecondsRemaining: Int = 30,
    val winners: List<LocalPlayer> = emptyList(),

    // Online Multiplayer
    val serverUrl: String = "https://bingo-backend.onrender.com",
    val roomCode: String = "",
    val myPlayerId: String = "",
    val isHost: Boolean = false,
    val joinRoomInput: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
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
