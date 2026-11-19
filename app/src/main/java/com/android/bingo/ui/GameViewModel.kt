package com.android.bingo.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.bingo.backend.models.RoomSnapshot
import com.android.bingo.backend.models.WsMessage
import com.android.bingo.engine.Card
import com.android.bingo.engine.LineId
import com.android.bingo.engine.applyCall
import com.android.bingo.engine.generateCard
import com.android.bingo.model.LocalPlayer
import com.android.bingo.network.BingoApiClient
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class GameViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val apiClient = BingoApiClient()
    private val json = Json { ignoreUnknownKeys = true }

    private var timerJob: Job? = null
    private var botTurnJob: Job? = null
    private var wsJob: Job? = null

    fun updatePlayerName(name: String) {
        _uiState.update { it.copy(playerName = name.ifBlank { "Player 1" }) }
    }

    fun updateBotCount(count: Int) {
        _uiState.update { it.copy(botCount = count.coerceIn(1, 4)) }
    }

    fun toggleDiagonals(enabled: Boolean) {
        _uiState.update { it.copy(includeDiagonals = enabled) }
    }

    fun selectGameMode(mode: GameMode) {
        _uiState.update { it.copy(gameMode = mode, errorMessage = null) }
    }

    fun goToCreateRoom() {
        _uiState.update { it.copy(screenState = GameScreenState.CREATE_ROOM, gameMode = GameMode.ONLINE_MULTIPLAYER) }
    }

    fun goToJoinRoom() {
        _uiState.update { it.copy(screenState = GameScreenState.JOIN_ROOM, gameMode = GameMode.ONLINE_MULTIPLAYER) }
    }

    fun goToSettings() {
        _uiState.update { it.copy(screenState = GameScreenState.SETTINGS) }
    }

    fun updateMaxPlayers(max: Int) {
        _uiState.update { it.copy(maxPlayers = max.coerceIn(2, 5)) }
    }

    fun toggleSimultaneousWinners(enabled: Boolean) {
        _uiState.update { it.copy(simultaneousWinners = enabled) }
    }

    fun updateTurnDuration(seconds: Int) {
        _uiState.update { it.copy(turnDurationSeconds = seconds.coerceIn(15, 60)) }
    }

    fun toggleSound(enabled: Boolean) {
        _uiState.update { it.copy(soundEnabled = enabled) }
    }

    fun toggleHaptics(enabled: Boolean) {
        _uiState.update { it.copy(hapticsEnabled = enabled) }
    }

    fun updateTheme(theme: String) {
        _uiState.update { it.copy(currentTheme = theme) }
    }

    fun swapCardCells(index1: Int, index2: Int) {
        val currentCells = _uiState.value.playerCard.cells.toMutableList()
        if (index1 in currentCells.indices && index2 in currentCells.indices) {
            val temp = currentCells[index1]
            currentCells[index1] = currentCells[index2]
            currentCells[index2] = temp
            _uiState.update { it.copy(playerCard = Card(currentCells)) }
        }
    }

    fun updateJoinCodeInput(code: String) {
        _uiState.update { it.copy(joinRoomInput = code.uppercase().take(5)) }
    }

    fun updateServerUrl(url: String) {
        val cleanUrl = url.trim()
        apiClient.serverUrl = cleanUrl
        _uiState.update { it.copy(serverUrl = cleanUrl) }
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

    // --- LOCAL PLAY (BOTS) ---

    fun startGame() {
        if (_uiState.value.gameMode == GameMode.ONLINE_MULTIPLAYER) {
            lockAndStartOnlineGame()
            return
        }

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

        _uiState.update {
            it.copy(
                screenState = GameScreenState.PLAYING,
                players = listOf(human) + bots,
                currentTurnIndex = 0,
                callHistory = emptyList(),
                turnSecondsRemaining = 30,
                winners = emptyList()
            )
        }

        startTurnTimer()
        checkBotTurn()
    }

    fun callNumber(number: Int) {
        val state = _uiState.value
        if (state.gameMode == GameMode.ONLINE_MULTIPLAYER) {
            callOnlineNumber(number)
            return
        }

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
            checkBotTurn()
        }
    }

    private fun checkBotTurn() {
        val state = _uiState.value
        if (state.screenState != GameScreenState.PLAYING) return
        val currentPlayer = state.currentPlayer ?: return

        if (currentPlayer.isBot) {
            botTurnJob?.cancel()
            botTurnJob = viewModelScope.launch {
                delay(1200)
                val currentState = _uiState.value
                if (currentState.screenState == GameScreenState.PLAYING && currentState.currentPlayer?.id == currentPlayer.id) {
                    val chosen = selectBotCall(currentPlayer, currentState.uncalledNumbers, currentState.includeDiagonals)
                    callNumber(chosen)
                }
            }
        }
    }

    private fun selectBotCall(bot: LocalPlayer, uncalled: List<Int>, includeDiagonals: Boolean): Int {
        if (uncalled.isEmpty()) return 1
        var bestNumber = uncalled.random()
        var maxNewlyCompleted = -1

        for (num in uncalled) {
            if (num in bot.card.cells) {
                val result = applyCall(
                    card = bot.card,
                    markedNumbers = bot.markedNumbers,
                    number = num,
                    alreadyCompleted = bot.completedLines,
                    includeDiagonals = includeDiagonals
                )
                if (result.newlyCompletedLines.size > maxNewlyCompleted) {
                    maxNewlyCompleted = result.newlyCompletedLines.size
                    bestNumber = num
                }
            }
        }
        return bestNumber
    }

    // --- ONLINE MULTIPLAYER ---

    fun createOnlineRoom() {
        val state = _uiState.value
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            apiClient.createRoom(state.playerName, state.includeDiagonals)
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            roomCode = res.roomCode,
                            myPlayerId = res.playerId,
                            isHost = true,
                            screenState = GameScreenState.LOBBY
                        )
                    }
                    connectOnlineWebSocket(res.roomCode, res.playerId)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to create room") }
                }
        }
    }

    fun joinOnlineRoom() {
        val state = _uiState.value
        if (state.joinRoomInput.length < 5) return
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            apiClient.joinRoom(state.joinRoomInput, state.playerName)
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            roomCode = res.roomCode,
                            myPlayerId = res.playerId,
                            isHost = false,
                            screenState = GameScreenState.LOBBY
                        )
                    }
                    connectOnlineWebSocket(res.roomCode, res.playerId)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to join room") }
                }
        }
    }

    private fun connectOnlineWebSocket(roomCode: String, playerId: String) {
        wsJob?.cancel()
        wsJob = apiClient.connectWebSocket(viewModelScope, roomCode, playerId) { msg ->
            handleWebSocketMessage(msg)
        }
    }

    private fun handleWebSocketMessage(msg: WsMessage) {
        when (msg.type) {
            "SNAPSHOT", "GAME_STARTED", "NUMBER_CALLED", "PLAYER_PROGRESS_UPDATED", "GAME_FINISHED" -> {
                try {
                    val snapshot = json.decodeFromString<RoomSnapshot>(msg.payload)
                    applyRoomSnapshot(snapshot)
                } catch (e: Exception) {
                    // Ignore parse issues
                }
            }
        }
    }

    private fun applyRoomSnapshot(snapshot: RoomSnapshot) {
        val state = _uiState.value

        val updatedPlayers = snapshot.players.map { publicPlayer ->
            val existingPlayer = state.players.find { it.id == publicPlayer.id }
            val card = existingPlayer?.card ?: generateCard()

            LocalPlayer(
                id = publicPlayer.id,
                name = publicPlayer.displayName,
                isBot = false,
                card = card,
                markedNumbers = snapshot.callHistory.filter { it in card.cells }.toSet(),
                completedLines = calculateCompletedLines(card, snapshot.callHistory, snapshot.includeDiagonals)
            )
        }

        val turnIndex = updatedPlayers.indexOfFirst { it.id == snapshot.currentTurnPlayerId }.coerceAtLeast(0)
        val winningPlayers = updatedPlayers.filter { it.id in snapshot.winners }

        val newScreenState = when (snapshot.status) {
            "LOBBY" -> if (state.screenState == GameScreenState.CARD_SETUP) GameScreenState.CARD_SETUP else GameScreenState.LOBBY
            "PLAYING" -> GameScreenState.PLAYING
            "FINISHED" -> GameScreenState.FINISHED
            else -> state.screenState
        }

        _uiState.update {
            it.copy(
                screenState = newScreenState,
                players = updatedPlayers,
                currentTurnIndex = turnIndex,
                callHistory = snapshot.callHistory,
                winners = winningPlayers,
                includeDiagonals = snapshot.includeDiagonals
            )
        }
    }

    private fun calculateCompletedLines(card: Card, history: List<Int>, includeDiagonals: Boolean): Set<LineId> {
        var marked = emptySet<Int>()
        var lines = emptySet<LineId>()
        for (num in history) {
            if (num in card.cells) {
                val res = applyCall(card, marked, num, lines, includeDiagonals)
                marked = res.markedNumbers
                lines = res.completedLines
            }
        }
        return lines
    }

    private fun lockAndStartOnlineGame() {
        val state = _uiState.value
        viewModelScope.launch {
            apiClient.lockCard(state.roomCode, state.myPlayerId, state.playerCard.cells)
            if (state.isHost) {
                apiClient.startGame(state.roomCode, state.myPlayerId)
            } else {
                _uiState.update { it.copy(screenState = GameScreenState.LOBBY) }
            }
        }
    }

    fun callOnlineNumber(number: Int) {
        val state = _uiState.value
        if (!state.isHumanTurn) return

        viewModelScope.launch {
            apiClient.callNumber(state.roomCode, state.myPlayerId, number)
        }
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
                    if (state.gameMode == GameMode.LOCAL_BOTS) {
                        val autoPick = state.uncalledNumbers.randomOrNull()
                        if (autoPick != null) callNumber(autoPick)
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
        if (_uiState.value.gameMode == GameMode.LOCAL_BOTS) {
            goToCardSetup()
        } else {
            backToHome()
        }
    }

    fun backToHome() {
        stopTimerAndBotJob()
        wsJob?.cancel()
        _uiState.update { GameUiState() }
    }

    private fun stopTimerAndBotJob() {
        timerJob?.cancel()
        botTurnJob?.cancel()
    }

    override fun onCleared() {
        super.onCleared()
        stopTimerAndBotJob()
        wsJob?.cancel()
    }
}
