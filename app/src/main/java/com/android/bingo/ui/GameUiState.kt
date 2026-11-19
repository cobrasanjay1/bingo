package com.android.bingo.ui

import com.android.bingo.engine.Card
import com.android.bingo.engine.generateCard
import com.android.bingo.model.LocalPlayer

enum class GameScreenState {
    HOME,
    CARD_SETUP,
    PLAYING,
    FINISHED
}

data class GameUiState(
    val screenState: GameScreenState = GameScreenState.HOME,
    val playerName: String = "Player 1",
    val botCount: Int = 3,
    val includeDiagonals: Boolean = true,
    val playerCard: Card = generateCard(),
    val players: List<LocalPlayer> = emptyList(),
    val currentTurnIndex: Int = 0,
    val callHistory: List<Int> = emptyList(),
    val turnSecondsRemaining: Int = 30,
    val winners: List<LocalPlayer> = emptyList()
) {
    val currentPlayer: LocalPlayer?
        get() = players.getOrNull(currentTurnIndex)

    val isHumanTurn: Boolean
        get() = currentPlayer?.isBot == false

    val uncalledNumbers: List<Int>
        get() = (1..25).filter { it !in callHistory }
}
