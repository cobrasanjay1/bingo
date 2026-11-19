package com.android.bingo.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.bingo.engine.applyCall
import com.android.bingo.engine.generateCard
import com.android.bingo.model.LocalPlayer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

class GameViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var botTurnJob: Job? = null

    fun updatePlayerName(name: String) {
        _uiState.update { it.copy(playerName = name.ifBlank { "Player 1" }) }
    }

    fun updateBotCount(count: Int) {
        val validCount = count.coerceIn(1, 4)
        _uiState.update { it.copy(botCount = validCount) }
    }

    fun toggleDiagonals(enabled: Boolean) {
        _uiState.update { it.copy(includeDiagonals = enabled) }
    }

    fun shuffleCard() {
        _uiState.update { it.copy(playerCard = generateCard()) }
    }

    fun goToCardSetup() {
        _uiState.update {
            it.copy(
                screenState = GameScreenState.CARD_SETUP,
                playerCard = generateCard()
            )
        }
    }

    fun startGame() {
        val state = _uiState.value
        val human = LocalPlayer(
            id = "human_1",
            name = state.playerName,
            isBot = false,
            card = state.playerCard
        )

        val bots = (1..state.botCount).map { index ->
            LocalPlayer(
                id = "bot_$index",
                name = "Bot $index",
                isBot = true,
                card = generateCard()
            )
        }

        val allPlayers = listOf(human) + bots

        _uiState.update {
            it.copy(
                screenState = GameScreenState.PLAYING,
                players = allPlayers,
                currentTurnIndex = 0,
                callHistory = emptyList(),
                turnSecondsRemaining = 30,
                winners = emptyList()
            )
        }

        startTurnTimer()
        checkTurn()
    }

    fun callNumber(number: Int) {
        val state = _uiState.value
        if (state.screenState != GameScreenState.PLAYING) return
        if (number !in state.uncalledNumbers) return

        val updatedPlayers = state.players.map { player ->
            val result = applyCall(
                card = player.card,
                markedNumbers = player.markedNumbers,
                number = number,
                alreadyCompleted = player.completedLines,
                includeDiagonals = state.includeDiagonals
            )
            player.copy(
                markedNumbers = result.markedNumbers,
                completedLines = result.completedLines
            )
        }

        val newHistory = state.callHistory + number
        val winningPlayers = updatedPlayers.filter { it.isWinnerPlayer }

        if (winningPlayers.isNotEmpty()) {
            stopTimerAndBotJob()
            _uiState.update {
                it.copy(
                    players = updatedPlayers,
                    callHistory = newHistory,
                    winners = winningPlayers,
                    screenState = GameScreenState.FINISHED
                )
            }
        } else {
            val nextTurnIndex = (state.currentTurnIndex + 1) % updatedPlayers.size
            _uiState.update {
                it.copy(
                    players = updatedPlayers,
                    callHistory = newHistory,
                    currentTurnIndex = nextTurnIndex,
                    turnSecondsRemaining = 30
                )
            }
            startTurnTimer()
            checkTurn()
        }
    }

    private fun checkTurn() {
        val state = _uiState.value
        if (state.screenState != GameScreenState.PLAYING) return

        val currentPlayer = state.currentPlayer ?: return
        if (currentPlayer.isBot) {
            scheduleBotTurn(currentPlayer)
        }
    }

    private fun scheduleBotTurn(bot: LocalPlayer) {
        botTurnJob?.cancel()
        botTurnJob = viewModelScope.launch {
            delay(1200) // Brief delay to simulate bot thinking
            val state = _uiState.value
            if (state.screenState != GameScreenState.PLAYING) return@launch
            if (state.currentPlayer?.id != bot.id) return@launch

            val chosenNumber = selectBotCall(bot, state.uncalledNumbers, state.includeDiagonals)
            callNumber(chosenNumber)
        }
    }

    private fun selectBotCall(
        bot: LocalPlayer,
        uncalled: List<Int>,
        includeDiagonals: Boolean
    ): Int {
        if (uncalled.isEmpty()) return 1

        // Prefer uncalled numbers present on bot's card that complete the most lines
        var bestNumber = uncalled.random()
        var maxNewlyCompleted = -1

        for (number in uncalled) {
            if (number in bot.card.cells) {
                val result = applyCall(
                    card = bot.card,
                    markedNumbers = bot.markedNumbers,
                    number = number,
                    alreadyCompleted = bot.completedLines,
                    includeDiagonals = includeDiagonals
                )
                val newCount = result.newlyCompletedLines.size
                if (newCount > maxNewlyCompleted) {
                    maxNewlyCompleted = newCount
                    bestNumber = number
                }
            }
        }
        return bestNumber
    }

    private fun startTurnTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                val state = _uiState.value
                if (state.screenState != GameScreenState.PLAYING) break

                val remaining = state.turnSecondsRemaining - 1
                if (remaining <= 0) {
                    // Turn deadline expired -> Auto-call random uncalled number
                    val autoPick = state.uncalledNumbers.randomOrNull()
                    if (autoPick != null) {
                        callNumber(autoPick)
                    }
                    break
                } else {
                    _uiState.update { it.copy(turnSecondsRemaining = remaining) }
                }
            }
        }
    }

    fun restartGame() {
        stopTimerAndBotJob()
        goToCardSetup()
    }

    fun backToHome() {
        stopTimerAndBotJob()
        _uiState.update { GameUiState() }
    }

    private fun stopTimerAndBotJob() {
        timerJob?.cancel()
        botTurnJob?.cancel()
    }

    override fun onCleared() {
        super.onCleared()
        stopTimerAndBotJob()
    }
}
