package com.android.bingo.backend.models

import kotlinx.serialization.Serializable

@Serializable
data class CreateRoomRequest(
    val displayName: String,
    val includeDiagonals: Boolean = true,
    val tieMode: String = "ALLOW_CO_WINNERS",
    val maxPlayers: Int = 5,
    val turnSeconds: Int = 30
)

@Serializable
data class CreateRoomResponse(
    val roomCode: String,
    val playerId: String,
    val sessionToken: String
)

@Serializable
data class JoinRoomRequest(
    val displayName: String
)

@Serializable
data class JoinRoomResponse(
    val roomCode: String,
    val playerId: String,
    val sessionToken: String
)

@Serializable
data class LockCardRequest(
    val cardCells: List<Int>
)

@Serializable
data class CallNumberRequest(
    val number: Int
)

@Serializable
data class PublicPlayerInfo(
    val id: String,
    val displayName: String,
    val status: String,
    val cardLocked: Boolean,
    val completedLineCount: Int,
    val bingoLetters: String,
    val isHost: Boolean,
    /** The player's card. Sent ONLY once the match is FINISHED so everybody can compare cards; null while playing. */
    val card: List<Int>? = null
)

@Serializable
data class RoomSnapshot(
    val roomCode: String,
    val status: String,
    val includeDiagonals: Boolean,
    val tieMode: String,
    val hostPlayerId: String,
    val currentTurnPlayerId: String?,
    val turnDeadlineEpochMs: Long?,
    val players: List<PublicPlayerInfo>,
    val callHistory: List<Int>,
    val winners: List<String> = emptyList(),
    val maxPlayers: Int = 5,
    val turnSeconds: Int = 30,
    val serverTimeEpochMs: Long = 0L
)

@Serializable
data class HealthResponse(
    val status: String = "UP",
    val service: String = "Bingo Backend",
    val timestampMs: Long = System.currentTimeMillis()
)
