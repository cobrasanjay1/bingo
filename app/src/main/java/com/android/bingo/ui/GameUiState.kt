package com.android.bingo.ui

import com.android.bingo.engine.Card
import com.android.bingo.engine.generateCard
import com.android.bingo.model.LocalPlayer

enum class GameMode {
    LOCAL_BOTS,
    ONLINE_MULTIPLAYER,
    /** Bluetooth / Wi-Fi Direct via Nearby Connections - no internet needed. */
    NEARBY
}

enum class GameScreenState {
    HOME,
    CREATE_ROOM,
    JOIN_ROOM,
    LOBBY,
    CARD_SETUP,
    PLAYING,
    FINISHED,
    SETTINGS,
    NEARBY
}

data class GameUiState(
    val screenState: GameScreenState = GameScreenState.HOME,
    val gameMode: GameMode = GameMode.LOCAL_BOTS,
    val playerName: String = "Player",
    val botCount: Int = 1,
    val maxPlayers: Int = 2,
    val includeDiagonals: Boolean = true,
    val turnDurationSeconds: Int = 30,
    val playerCard: Card = generateCard(),
    /** The card the server/host actually has for us. Only set after a successful lock. */
    val lockedCard: Card? = null,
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
    /** Screen the current room / local match was started from; "back" returns here. */
    val entryScreen: GameScreenState = GameScreenState.HOME,
    val joinRoomInput: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val connected: Boolean = true,
    val turnDeadlineMs: Long? = null,
    val clockOffsetMs: Long = 0L,

    // Nearby (offline) play
    val nearbyHosts: List<NearbyHost> = emptyList(),
    val nearbyStatus: String = "",

    // Settings
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val currentTheme: String = "Midnight"
) {
    val currentPlayer: LocalPlayer?
        get() = players.getOrNull(currentTurnIndex)

    /** Name typed by the user, with a sane fallback only when it is actually used. */
    val resolvedName: String
        get() = playerName.trim().ifBlank { "Player" }

    val isNetworked: Boolean
        get() = gameMode != GameMode.LOCAL_BOTS

    /** The local human's seat: the bot-game human, or "me" in a networked game. */
    val me: LocalPlayer?
        get() = if (isNetworked) players.firstOrNull { it.id == myPlayerId } else players.firstOrNull { !it.isBot }

    val isHumanTurn: Boolean
        get() = if (gameMode == GameMode.LOCAL_BOTS) {
            currentPlayer?.isBot == false
        } else {
            currentPlayer?.id == myPlayerId && myPlayerId.isNotEmpty()
        }

    val uncalledNumbers: List<Int>
        get() = (1..25).filter { it !in callHistory }
}

data class NearbyHost(val endpointId: String, val name: String)
