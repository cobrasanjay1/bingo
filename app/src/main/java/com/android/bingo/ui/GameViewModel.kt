package com.android.bingo.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.bingo.backend.models.CallNumberRequest
import com.android.bingo.backend.models.LockCardRequest
import com.android.bingo.backend.models.RoomSnapshot
import com.android.bingo.backend.models.WsMessage
import com.android.bingo.engine.Card
import com.android.bingo.engine.LineId
import com.android.bingo.engine.RankingRules
import com.android.bingo.engine.applyCall
import com.android.bingo.engine.generateCard
import com.android.bingo.model.LocalPlayer
import com.android.bingo.network.BingoApiClient
import com.android.bingo.offline.NearbyService
import com.android.bingo.offline.OfflineHost
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class GameViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val apiClient = BingoApiClient()
    private val json = Json { ignoreUnknownKeys = true }

    private var timerJob: Job? = null
    private var botTurnJob: Job? = null
    private var wsJob: Job? = null

    /**
     * Bumped every time a room session ends (leave, close, back). Network replies and socket
     * messages from an older session are ignored, so a late snapshot can never pull the user back
     * into a room screen they already left.
     */
    private var sessionId = 0

    // Nearby (offline) play
    private var nearby: NearbyService? = null
    private var offlineHost: OfflineHost? = null
    private var hostEndpointId: String? = null
    private var prefs: com.android.bingo.util.PreferencesManager? = null
    private val emptyCard = Card(emptyList())

    /** Call once from the UI layer; keeps this ViewModel free of Android Context. */
    fun attachNearby(service: NearbyService) {
        nearby = service
    }

    fun attachPreferences(preferencesManager: com.android.bingo.util.PreferencesManager) {
        prefs = preferencesManager
        _uiState.update {
            it.copy(
                playerName = preferencesManager.playerName,
                serverUrl = preferencesManager.serverUrl,
                currentTheme = preferencesManager.currentTheme,
                soundEnabled = preferencesManager.soundEnabled,
                hapticsEnabled = preferencesManager.hapticsEnabled,
                botCount = preferencesManager.botCount,
                maxPlayers = preferencesManager.maxPlayers,
                includeDiagonals = preferencesManager.includeDiagonals,
                turnDurationSeconds = preferencesManager.turnDurationSeconds
            )
        }
        apiClient.serverUrl = preferencesManager.serverUrl
    }

    fun updatePlayerName(name: String) {
        val sanitized = name.take(16)
        prefs?.playerName = sanitized
        _uiState.update { it.copy(playerName = sanitized) }
    }

    fun updateBotCount(count: Int) {
        val valid = count.coerceIn(1, 4)
        prefs?.botCount = valid
        _uiState.update { it.copy(botCount = valid) }
    }

    fun toggleDiagonals(enabled: Boolean) {
        prefs?.includeDiagonals = enabled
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
        val valid = max.coerceIn(2, 5)
        prefs?.maxPlayers = valid
        _uiState.update { it.copy(maxPlayers = valid) }
    }

    fun updateTurnDuration(seconds: Int) {
        val valid = seconds.coerceIn(15, 60)
        prefs?.turnDurationSeconds = valid
        _uiState.update { it.copy(turnDurationSeconds = valid) }
    }

    fun toggleSound(enabled: Boolean) {
        prefs?.soundEnabled = enabled
        _uiState.update { it.copy(soundEnabled = enabled) }
    }

    fun toggleHaptics(enabled: Boolean) {
        prefs?.hapticsEnabled = enabled
        _uiState.update { it.copy(hapticsEnabled = enabled) }
    }

    fun updateTheme(theme: String) {
        prefs?.currentTheme = theme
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
        prefs?.serverUrl = cleanUrl
        _uiState.update { it.copy(serverUrl = cleanUrl) }
    }

    fun shuffleCard() {
        _uiState.update { it.copy(playerCard = generateCard()) }
    }

    fun goToCardSetup() {
        _uiState.update {
            it.copy(
                // A local match remembers the screen it was started from; rooms keep the entry they already have.
                entryScreen = if (!it.isNetworked && (it.screenState == GameScreenState.CREATE_ROOM || it.screenState == GameScreenState.HOME)) it.screenState else it.entryScreen,
                screenState = GameScreenState.CARD_SETUP,
                // In a room, edit the card you already locked instead of silently swapping it for a random one.
                playerCard = if (it.isNetworked && it.lockedCard != null) it.lockedCard else generateCard()
            )
        }
    }

    // --- LOCAL PLAY (BOTS) ---

    fun startGame() {
        if (_uiState.value.isNetworked) {
            startOnlineMatch()
            return
        }

        val state = _uiState.value
        val human = LocalPlayer(
            id = "human_1",
            name = state.resolvedName,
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
                turnSecondsRemaining = state.turnDurationSeconds,
                winners = emptyList()
            )
        }

        startTurnTimer()
        checkBotTurn()
    }

    fun callNumber(number: Int) {
        val state = _uiState.value
        if (state.isNetworked) {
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

        // Same sequential-ranking rules as the server and the Nearby host.
        val resolution = RankingRules.resolveCall(
            seatOrder = updatedPlayers.map { it.id },
            ranking = state.winners.map { it.id },
            currentTurnId = state.currentPlayer?.id,
            lineCounts = updatedPlayers.associate { it.id to it.completedLineCount },
            totalCalls = newHistory.size
        )
        val ranked = resolution.ranking.mapNotNull { id -> updatedPlayers.firstOrNull { it.id == id } }

        if (resolution.finished) {
            stopTimerAndBotJob()
            _uiState.update {
                it.copy(
                    players = updatedPlayers,
                    callHistory = newHistory,
                    winners = ranked,
                    screenState = GameScreenState.FINISHED
                )
            }
        } else {
            val nextTurnIndex = updatedPlayers.indexOfFirst { it.id == resolution.nextTurnId }.coerceAtLeast(0)
            _uiState.update {
                it.copy(
                    players = updatedPlayers,
                    callHistory = newHistory,
                    winners = ranked,
                    currentTurnIndex = nextTurnIndex,
                    turnSecondsRemaining = state.turnDurationSeconds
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

    /**
     * Greedy bot: for every candidate number, score the resulting board. Finishing a line
     * is worth a lot; otherwise prefer numbers that sit on lines that are already close
     * to done (squared so a 4/5 line matters more than two 2/5 lines). Ties are random,
     * so bots are not predictable.
     */
    private fun selectBotCall(bot: LocalPlayer, uncalled: List<Int>, includeDiagonals: Boolean): Int {
        if (uncalled.isEmpty()) return 1
        val lines = com.android.bingo.engine.allLines(includeDiagonals).filter { it.id !in bot.completedLines }

        fun score(num: Int): Int {
            val idx = bot.card.cells.indexOf(num)
            if (idx < 0) return 0
            return lines.filter { idx in it.cellIndices }.sumOf { line ->
                val marked = line.cellIndices.count { bot.card.cells[it] in bot.markedNumbers }
                if (marked == 4) 100 else (marked + 1) * (marked + 1)
            }
        }

        val best = uncalled.maxOf { score(it) }
        return uncalled.filter { score(it) == best }.random()
    }

    // --- ONLINE MULTIPLAYER ---

    fun createOnlineRoom() {
        val state = _uiState.value
        val session = ++sessionId
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            apiClient.createRoom(
                displayName = state.resolvedName,
                includeDiagonals = state.includeDiagonals,
                maxPlayers = state.maxPlayers,
                turnSeconds = state.turnDurationSeconds
            )
                .onSuccess { res ->
                    if (session != sessionId) {
                        // The user backed out while the room was being created: do not leave it dangling.
                        apiClient.closeRoom(res.roomCode, res.playerId)
                        return@onSuccess
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            roomCode = res.roomCode,
                            myPlayerId = res.playerId,
                            isHost = true,
                            entryScreen = GameScreenState.CREATE_ROOM,
                            screenState = GameScreenState.LOBBY
                        )
                    }
                    lockCurrentCardOnline(res.roomCode, res.playerId)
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
        val session = ++sessionId
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            apiClient.joinRoom(state.joinRoomInput, state.resolvedName)
                .onSuccess { res ->
                    if (session != sessionId) {
                        apiClient.leaveRoom(res.roomCode, res.playerId)
                        return@onSuccess
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            roomCode = res.roomCode,
                            myPlayerId = res.playerId,
                            isHost = false,
                            entryScreen = GameScreenState.JOIN_ROOM,
                            screenState = GameScreenState.LOBBY
                        )
                    }
                    lockCurrentCardOnline(res.roomCode, res.playerId)
                    connectOnlineWebSocket(res.roomCode, res.playerId)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to join room") }
                }
        }
    }

    /** The server auto-locks a random card if we never send one, which would not match what we show. */
    private suspend fun lockCurrentCardOnline(roomCode: String, playerId: String) {
        val card = _uiState.value.playerCard
        val session = sessionId
        apiClient.lockCard(roomCode, playerId, card.cells)
            .onSuccess { if (session == sessionId) _uiState.update { it.copy(lockedCard = card) } }
            .onFailure { err -> _uiState.update { it.copy(errorMessage = err.message) } }
    }

    private fun connectOnlineWebSocket(roomCode: String, playerId: String) {
        wsJob?.cancel()
        val session = sessionId
        wsJob = apiClient.connectWebSocket(
            scope = viewModelScope,
            roomCode = roomCode,
            playerId = playerId,
            onConnection = { up -> _uiState.update { it.copy(connected = up) } }
        ) { msg ->
            if (session == sessionId) handleWebSocketMessage(msg)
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
            "WELCOME" -> {
                // Nearby guest: the host tells us which seat we have, then we send our card.
                _uiState.update { it.copy(myPlayerId = msg.playerId.orEmpty()) }
                sendNearbyLock(_uiState.value.playerCard)
            }
            "ROOM_CLOSED" -> {
                // The host closed the room (online or nearby): go back to where the user came from.
                if (!_uiState.value.isHost) {
                    endSession(_uiState.value.entryScreen.ifNotRoom(), "The host closed the room.", callServer = false)
                }
            }
            "ERROR" -> {
                val text = runCatching {
                    json.decodeFromString<com.android.bingo.backend.models.ErrorPayload>(msg.payload).message
                }.getOrDefault("Something went wrong")
                if (_uiState.value.roomCode.isNotBlank() && text.contains("not found", ignoreCase = true)) {
                    // Reconnected to a room that no longer exists.
                    endSession(_uiState.value.entryScreen.ifNotRoom(), "This room no longer exists.", callServer = false)
                    return
                }
                _uiState.update { it.copy(errorMessage = sanitizeError(text)) }
                resyncFromServer()
            }
        }
    }

    private fun sanitizeError(msg: String?): String? {
        if (msg.isNullOrBlank()) return null
        val upper = msg.uppercase()
        if (upper.contains("STATUS_") || upper.contains("8002") || upper.contains("RENDER") || upper.contains("API WARNING") || upper.contains("HTTP 5") || upper.contains("RECONNECT")) {
            return null
        }
        return msg
    }

    private fun applyRoomSnapshot(snapshot: RoomSnapshot) {
        val state = _uiState.value
        // No active room (the user already left) or a snapshot of some other room: ignore it.
        if (state.roomCode.isBlank() || !snapshot.roomCode.equals(state.roomCode, ignoreCase = true)) return
        val myCard = state.lockedCard ?: state.playerCard

        // Only our own card is known on this device. Opponents are shown from the
        // server-reported line count; we never invent cards for them.
        val updatedPlayers = snapshot.players.map { p ->
            val isMe = p.id == state.myPlayerId
            // Opponents' cards are only known after the match (the server reveals them then).
            val revealed = p.card?.takeIf { it.size == 25 }?.let { Card(it) }
            val shownCard = if (isMe) myCard else revealed ?: emptyCard
            val hasCard = isMe || revealed != null
            LocalPlayer(
                id = p.id,
                name = p.displayName,
                isBot = false,
                card = shownCard,
                markedNumbers = if (hasCard) snapshot.callHistory.filter { it in shownCard.cells }.toSet() else emptySet(),
                completedLines = if (hasCard) calculateCompletedLines(shownCard, snapshot.callHistory, snapshot.includeDiagonals) else emptySet(),
                serverLineCount = p.completedLineCount,
                isHost = p.isHost,
                cardLocked = p.cardLocked
            )
        }

        val turnIndex = updatedPlayers.indexOfFirst { it.id == snapshot.currentTurnPlayerId }.coerceAtLeast(0)
        // Keep the server's finishing order (1st place first); filtering the player list would lose it.
        val winningPlayers = snapshot.winners.mapNotNull { id -> updatedPlayers.firstOrNull { it.id == id } }

        val newScreenState = when (snapshot.status) {
            "LOBBY" -> if (state.screenState == GameScreenState.CARD_SETUP) GameScreenState.CARD_SETUP else GameScreenState.LOBBY
            "PLAYING" -> GameScreenState.PLAYING
            "FINISHED" -> GameScreenState.FINISHED
            else -> state.screenState
        }

        val offset = if (snapshot.serverTimeEpochMs > 0) snapshot.serverTimeEpochMs - System.currentTimeMillis() else 0L

        _uiState.update {
            it.copy(
                screenState = newScreenState,
                players = updatedPlayers,
                currentTurnIndex = turnIndex,
                callHistory = snapshot.callHistory,
                winners = winningPlayers,
                includeDiagonals = snapshot.includeDiagonals,
                maxPlayers = snapshot.maxPlayers,
                turnDurationSeconds = snapshot.turnSeconds,
                turnDeadlineMs = snapshot.turnDeadlineEpochMs,
                clockOffsetMs = offset,
                isHost = snapshot.hostPlayerId == it.myPlayerId
            )
        }

        if (snapshot.status == "PLAYING" && timerJob?.isActive != true) startDeadlineTimer()
    }

    /** Networked games: derive the countdown from the host/server deadline instead of counting locally. */
    private fun startDeadlineTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                val s = _uiState.value
                if (s.screenState != GameScreenState.PLAYING) break
                val deadline = s.turnDeadlineMs
                if (deadline != null) {
                    val now = System.currentTimeMillis() + s.clockOffsetMs
                    val remaining = ((deadline - now + 999) / 1000).toInt().coerceAtLeast(0)
                    if (remaining != s.turnSecondsRemaining) {
                        _uiState.update { it.copy(turnSecondsRemaining = remaining) }
                    }
                }
                delay(250)
            }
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

    /**
     * Lobby "START GAME" (host only) for networked rooms. Starts the match with the card that is
     * already locked; it only locks the on-screen card first if nothing was locked yet.
     */
    private fun startOnlineMatch() {
        val state = _uiState.value
        if (!state.isHost) return
        val card = state.lockedCard ?: state.playerCard

        if (state.gameMode == GameMode.NEARBY) {
            val host = offlineHost ?: return
            if (state.lockedCard == null) {
                host.lockCard(state.myPlayerId, card.cells)
                _uiState.update { it.copy(lockedCard = card) }
            }
            host.start(state.myPlayerId)?.let { err -> _uiState.update { it.copy(errorMessage = err) } }
            return
        }

        viewModelScope.launch {
            if (state.lockedCard == null) {
                val locked = apiClient.lockCard(state.roomCode, state.myPlayerId, card.cells)
                locked.onSuccess { _uiState.update { it.copy(lockedCard = card) } }
                locked.onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message) }
                    return@launch
                }
            }
            apiClient.startGame(state.roomCode, state.myPlayerId)
                .onFailure { err -> _uiState.update { it.copy(errorMessage = err.message) } }
        }
    }

    /**
     * Card setup "LOCK CARD". In a networked room this ONLY locks the card and returns to the lobby;
     * the host starts the match separately from the lobby. Against bots there is no lobby, so it starts the game.
     */
    fun lockCardAndReturnToLobby() {
        val state = _uiState.value
        if (!state.isNetworked) {
            startGame()
            return
        }
        val card = state.playerCard

        if (state.gameMode == GameMode.NEARBY) {
            val host = offlineHost
            if (host != null) {
                host.lockCard(state.myPlayerId, card.cells)?.let { err ->
                    _uiState.update { it.copy(errorMessage = err) }
                }
                _uiState.update { it.copy(lockedCard = card) }
            } else {
                sendNearbyLock(card) // also records lockedCard
            }
            _uiState.update { it.copy(screenState = GameScreenState.LOBBY) }
            return
        }

        viewModelScope.launch {
            apiClient.lockCard(state.roomCode, state.myPlayerId, card.cells)
                .onSuccess {
                    _uiState.update { it.copy(lockedCard = card, screenState = GameScreenState.LOBBY) }
                }
                .onFailure { err ->
                    // Keep showing the card the server really has.
                    _uiState.update {
                        it.copy(
                            playerCard = it.lockedCard ?: it.playerCard,
                            errorMessage = err.message,
                            screenState = GameScreenState.LOBBY
                        )
                    }
                }
        }
    }

    fun callOnlineNumber(number: Int) {
        val state = _uiState.value
        if (!state.isHumanTurn) return

        if (state.gameMode == GameMode.NEARBY) {
            val host = offlineHost
            if (host != null) {
                host.call(state.myPlayerId, number)?.let { err -> _uiState.update { it.copy(errorMessage = err) } }
            } else {
                hostEndpointId?.let { nearby?.send(it, WsMessage(
                    type = "CALL_NUMBER", playerId = state.myPlayerId,
                    payload = json.encodeToString(CallNumberRequest(number))
                )) }
            }
            return
        }

        // Optimistic UI update: mark cell locally with ZERO latency for instant feedback!
        val mePlayer = state.me
        if (mePlayer != null && number in mePlayer.card.cells && number !in mePlayer.markedNumbers) {
            val res = applyCall(mePlayer.card, mePlayer.markedNumbers, number, mePlayer.completedLines, state.includeDiagonals)
            val updatedMe = mePlayer.copy(markedNumbers = res.markedNumbers, completedLines = res.completedLines)
            val updatedPlayers = state.players.map { if (it.id == mePlayer.id) updatedMe else it }
            _uiState.update {
                it.copy(
                    players = updatedPlayers,
                    callHistory = if (number !in it.callHistory) it.callHistory + number else it.callHistory
                )
            }
        }

        viewModelScope.launch {
            val callMsg = WsMessage(
                type = "CALL_NUMBER",
                roomCode = state.roomCode,
                playerId = state.myPlayerId,
                payload = json.encodeToString(CallNumberRequest(number))
            )
            val sentWs = apiClient.sendWebSocketMessage(callMsg)
            if (!sentWs) {
                // Fallback to HTTP REST if WebSocket is reconnecting
                apiClient.callNumber(state.roomCode, state.myPlayerId, number)
                    .onFailure { err ->
                        _uiState.update { it.copy(errorMessage = err.message) }
                        resyncFromServer()
                    }
            }
        }
    }

    /**
     * The optimistic call update can disagree with the server (rejected call, timer auto-play won the race).
     * Re-read the authoritative snapshot so the board never shows a line that does not exist.
     */
    private fun resyncFromServer() {
        val s = _uiState.value
        if (s.gameMode != GameMode.ONLINE_MULTIPLAYER || s.roomCode.isBlank()) return
        viewModelScope.launch {
            apiClient.getRoomSnapshot(s.roomCode).onSuccess { applyRoomSnapshot(it) }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    // --- NEARBY (OFFLINE) PLAY: Bluetooth / Wi-Fi Direct, no internet ---

    fun goToNearby() {
        stopNearby()
        _uiState.update {
            it.copy(
                screenState = GameScreenState.NEARBY,
                gameMode = GameMode.NEARBY,
                errorMessage = null,
                nearbyHosts = emptyList(),
                nearbyStatus = "",
                playerCard = generateCard(),
                lockedCard = null
            )
        }
    }

    fun hostNearbyRoom() {
        val svc = nearby ?: return failNearby("Nearby play is not available on this device.")
        val s = _uiState.value
        val hostId = "host"
        val host = OfflineHost(
            scope = viewModelScope,
            hostId = hostId,
            hostName = s.resolvedName,
            includeDiagonals = s.includeDiagonals,
            turnSeconds = s.turnDurationSeconds,
            maxPlayers = s.maxPlayers
        ) { type, snapshot -> onOfflineEvent(type, snapshot) }
        offlineHost = host
        host.onKick = { endpointId -> svc.disconnect(endpointId) }

        svc.listener = object : NearbyService.Listener {
            override fun onPeerConnected(endpointId: String, name: String) {
                if (host.addPlayer(endpointId, name)) {
                    svc.send(endpointId, WsMessage(type = "WELCOME", playerId = endpointId))
                    host.republish()
                } else {
                    svc.disconnect(endpointId)
                }
            }
            override fun onPeerDisconnected(endpointId: String) = host.removePlayer(endpointId)
            override fun onMessage(fromEndpointId: String, message: WsMessage) {
                val error = when (message.type) {
                    "LOCK_CARD" -> runCatching { json.decodeFromString<LockCardRequest>(message.payload) }
                        .getOrNull()?.let { host.lockCard(fromEndpointId, it.cardCells) } ?: "Bad card."
                    "REMATCH" -> host.rematch(fromEndpointId)
                    "CALL_NUMBER" -> runCatching { json.decodeFromString<CallNumberRequest>(message.payload) }
                        .getOrNull()?.let { host.call(fromEndpointId, it.number) } ?: "Bad call."
                    else -> null
                }
                if (error != null) svc.send(fromEndpointId, WsMessage(
                    type = "ERROR",
                    payload = json.encodeToString(com.android.bingo.backend.models.ErrorPayload(error))
                ))
            }
            override fun onError(message: String) = failNearby(message)
        }
        svc.startAdvertising(s.resolvedName) { host.canAccept() }

        sessionId++
        _uiState.update {
            it.copy(
                myPlayerId = hostId, isHost = true, roomCode = "NEARBY", errorMessage = null,
                gameMode = GameMode.NEARBY,
                entryScreen = if (it.screenState == GameScreenState.NEARBY) GameScreenState.NEARBY else GameScreenState.CREATE_ROOM,
                screenState = GameScreenState.LOBBY
            )
        }
        host.lockCard(hostId, s.playerCard.cells)
        _uiState.update { it.copy(lockedCard = it.playerCard) }
    }

    fun searchNearbyGames() {
        val svc = nearby ?: return failNearby("Nearby play is not available on this device.")
        svc.listener = object : NearbyService.Listener {
            override fun onHostFound(host: NearbyHost) {
                _uiState.update { s -> s.copy(nearbyHosts = (s.nearbyHosts.filter { it.endpointId != host.endpointId } + host)) }
            }
            override fun onHostLost(endpointId: String) {
                _uiState.update { s -> s.copy(nearbyHosts = s.nearbyHosts.filter { it.endpointId != endpointId }) }
            }
            override fun onPeerConnected(endpointId: String, name: String) {
                hostEndpointId = endpointId
                svc.stopDiscovery()
                sessionId++
                _uiState.update {
                    it.copy(
                        gameMode = GameMode.NEARBY, screenState = GameScreenState.LOBBY, roomCode = "NEARBY", isHost = false,
                        connected = true, nearbyStatus = "",
                        entryScreen = if (it.screenState == GameScreenState.NEARBY) GameScreenState.NEARBY else GameScreenState.JOIN_ROOM
                    )
                }
            }
            override fun onPeerDisconnected(endpointId: String) {
                val s = _uiState.value
                if (s.roomCode.isNotBlank()) {
                    endSession(s.entryScreen.ifNotRoom(), "Disconnected from the host.", callServer = false)
                }
            }
            override fun onMessage(fromEndpointId: String, message: WsMessage) = handleWebSocketMessage(message)
            override fun onError(message: String) = failNearby(message)
        }
        svc.startDiscovery()
        _uiState.update { it.copy(nearbyHosts = emptyList(), nearbyStatus = "Searching for nearby games...", errorMessage = null) }
    }

    fun joinNearbyHost(host: NearbyHost) {
        nearby?.requestConnection(_uiState.value.resolvedName, host.endpointId)
        _uiState.update { it.copy(nearbyStatus = "Connecting to ${host.name}...") }
    }

    private fun sendNearbyLock(card: Card) {
        val target = hostEndpointId ?: return
        nearby?.send(target, WsMessage(
            type = "LOCK_CARD",
            playerId = _uiState.value.myPlayerId,
            payload = json.encodeToString(LockCardRequest(card.cells))
        ))
        _uiState.update { it.copy(lockedCard = card) }
    }

    private fun onOfflineEvent(type: String, snapshot: RoomSnapshot) {
        applyRoomSnapshot(snapshot)
        nearby?.broadcast(WsMessage(type = type, roomCode = "NEARBY", payload = json.encodeToString(snapshot)))
    }

    private fun failNearby(message: String) {
        _uiState.update { it.copy(errorMessage = sanitizeError(message), nearbyStatus = "") }
    }

    private fun stopNearby() {
        offlineHost?.shutdown()
        offlineHost = null
        hostEndpointId = null
        nearby?.stopAll()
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
                    val autoPick = state.uncalledNumbers.randomOrNull()
                    if (autoPick != null) callNumber(autoPick)
                    break
                } else {
                    _uiState.update { it.copy(turnSecondsRemaining = remaining) }
                }
            }
        }
    }

    fun restartGame() {
        stopTimerAndBotJob()
        val state = _uiState.value
        if (state.gameMode == GameMode.LOCAL_BOTS) {
            goToCardSetup()
        } else if (state.gameMode == GameMode.NEARBY) {
            val card = generateCard()
            _uiState.update {
                it.copy(
                    screenState = GameScreenState.LOBBY,
                    callHistory = emptyList(),
                    winners = emptyList(),
                    playerCard = card,
                    lockedCard = null,
                    errorMessage = null
                )
            }
            val host = offlineHost
            if (host != null) {
                host.rematch(state.myPlayerId)
                host.lockCard(state.myPlayerId, card.cells)
                _uiState.update { it.copy(lockedCard = card) }
            } else {
                hostEndpointId?.let { target ->
                    nearby?.send(target, WsMessage(type = "REMATCH", playerId = state.myPlayerId))
                }
                sendNearbyLock(card)
            }
        } else {
            // Online: the server reopens the finished room; every player confirms with their own rematch call
            // and re-locks a fresh card, so the card on screen always matches the one the server holds.
            val card = generateCard()
            _uiState.update {
                it.copy(
                    callHistory = emptyList(),
                    winners = emptyList(),
                    playerCard = card,
                    lockedCard = null,
                    errorMessage = null,
                    isLoading = true
                )
            }
            viewModelScope.launch {
                apiClient.rematch(state.roomCode, state.myPlayerId)
                    .onSuccess {
                        _uiState.update { it.copy(isLoading = false, screenState = GameScreenState.LOBBY) }
                        lockCurrentCardOnline(state.roomCode, state.myPlayerId)
                    }
                    .onFailure { err ->
                        _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
                    }
            }
        }
    }

    // --- NAVIGATION (system back and on-screen back arrows) ---

    /** A "back" target must be a pre-room screen; never a room screen. */
    private fun GameScreenState.ifNotRoom(): GameScreenState = when (this) {
        GameScreenState.CREATE_ROOM, GameScreenState.JOIN_ROOM, GameScreenState.NEARBY -> this
        else -> GameScreenState.HOME
    }

    /**
     * One place that decides what "back" means, so system back, the header arrow and the in-game
     * back all behave the same: go to the PREVIOUS screen, not Home.
     */
    fun navigateBack() {
        val s = _uiState.value
        when (s.screenState) {
            GameScreenState.HOME -> Unit
            GameScreenState.CREATE_ROOM,
            GameScreenState.JOIN_ROOM,
            GameScreenState.NEARBY,
            GameScreenState.SETTINGS -> leavePreRoomScreen()
            GameScreenState.CARD_SETUP -> backFromCardSetup()
            GameScreenState.LOBBY -> leaveRoomOrClose()
            GameScreenState.PLAYING -> leaveMatch()
            GameScreenState.FINISHED -> leaveMatch()
        }
    }

    /** Create / Join / Nearby / Settings: cancel anything in flight and return to Home. */
    private fun leavePreRoomScreen() {
        sessionId++ // a room that is still being created/joined is discarded (and cleaned up) when the reply arrives
        nearby?.stopDiscovery()
        _uiState.update {
            it.copy(screenState = GameScreenState.HOME, isLoading = false, nearbyHosts = emptyList(), nearbyStatus = "", errorMessage = null)
        }
    }

    /** Card setup: back to the lobby inside a room, or to the screen the local match was started from. */
    fun backFromCardSetup() {
        val state = _uiState.value
        if (state.isNetworked && state.roomCode.isNotBlank()) {
            _uiState.update {
                it.copy(playerCard = it.lockedCard ?: it.playerCard, screenState = GameScreenState.LOBBY)
            }
        } else {
            _uiState.update {
                it.copy(
                    screenState = if (it.entryScreen == GameScreenState.CARD_SETUP) GameScreenState.CREATE_ROOM else it.entryScreen,
                    errorMessage = null
                )
            }
        }
    }

    /**
     * Lobby back: the host CLOSES the room (deleted on the server, guests are told), a guest LEAVES it.
     * The screen asks for confirmation before calling this.
     */
    fun leaveRoomOrClose() {
        val s = _uiState.value
        endSession(s.entryScreen.ifNotRoom(), message = null, callServer = true, closeRoom = s.isHost)
    }

    /** Game / result back: leave the running match and go to the previous screen. */
    fun leaveMatch() {
        val s = _uiState.value
        if (s.isNetworked) {
            endSession(s.entryScreen.ifNotRoom(), message = null, callServer = true, closeRoom = false)
        } else {
            stopTimerAndBotJob()
            val destination = if (s.screenState == GameScreenState.FINISHED) GameScreenState.CREATE_ROOM else GameScreenState.CARD_SETUP
            _uiState.update {
                it.copy(
                    screenState = destination,
                    // Create Room is an online/rules screen; only the card setup stays in bot mode.
                    gameMode = if (destination == GameScreenState.CARD_SETUP) GameMode.LOCAL_BOTS else GameMode.ONLINE_MULTIPLAYER,
                    players = emptyList(),
                    callHistory = emptyList(),
                    winners = emptyList(),
                    currentTurnIndex = 0,
                    playerCard = generateCard()
                )
            }
        }
    }

    /**
     * Ends the current room session. Order matters: invalidate the session and stop the socket FIRST, so
     * no late snapshot can re-open the lobby, then tell the server, then change the screen.
     */
    private fun endSession(
        destination: GameScreenState,
        message: String?,
        callServer: Boolean,
        closeRoom: Boolean = false
    ) {
        val s = _uiState.value
        sessionId++
        wsJob?.cancel()
        wsJob = null
        stopTimerAndBotJob()

        if (callServer && s.gameMode == GameMode.ONLINE_MULTIPLAYER && s.roomCode.isNotBlank() && s.myPlayerId.isNotBlank()) {
            val code = s.roomCode
            val pid = s.myPlayerId
            viewModelScope.launch {
                if (closeRoom) apiClient.closeRoom(code, pid) else apiClient.leaveRoom(code, pid)
            }
        }
        if (s.gameMode == GameMode.NEARBY) {
            val host = offlineHost
            if (closeRoom && host != null) {
                // Tell guests why, give the message a moment to go out, then drop the connections.
                nearby?.broadcast(WsMessage(type = "ROOM_CLOSED", roomCode = "NEARBY", payload = ""))
                viewModelScope.launch {
                    delay(300)
                    stopNearby()
                }
                offlineHost?.shutdown()
                offlineHost = null
            } else {
                stopNearby()
            }
        }

        _uiState.update {
            it.copy(
                screenState = destination,
                gameMode = GameMode.ONLINE_MULTIPLAYER,
                players = emptyList(),
                currentTurnIndex = 0,
                callHistory = emptyList(),
                winners = emptyList(),
                roomCode = "",
                myPlayerId = "",
                isHost = false,
                lockedCard = null,
                playerCard = generateCard(),
                turnDeadlineMs = null,
                connected = true,
                isLoading = false,
                nearbyHosts = emptyList(),
                nearbyStatus = "",
                errorMessage = message
            )
        }
    }

    /** Explicit "Back to home" button: leave whatever session exists and go Home with settings kept. */
    fun backToHome() {
        val s = _uiState.value
        if (s.roomCode.isNotBlank()) {
            endSession(GameScreenState.HOME, message = null, callServer = true, closeRoom = false)
        } else {
            sessionId++
            stopTimerAndBotJob()
            stopNearby()
        }
        // Keep the user's identity and settings; only the game/session state is reset.
        _uiState.update {
            GameUiState(
                playerName = it.playerName,
                botCount = it.botCount,
                maxPlayers = it.maxPlayers,
                includeDiagonals = it.includeDiagonals,
                turnDurationSeconds = it.turnDurationSeconds,
                serverUrl = it.serverUrl,
                soundEnabled = it.soundEnabled,
                hapticsEnabled = it.hapticsEnabled,
                currentTheme = it.currentTheme
            )
        }
    }

    private fun stopTimerAndBotJob() {
        timerJob?.cancel()
        botTurnJob?.cancel()
    }

    override fun onCleared() {
        super.onCleared()
        stopTimerAndBotJob()
        wsJob?.cancel()
        stopNearby()
    }
}
