package com.android.bingo.backend.models

import kotlinx.serialization.Serializable

@Serializable
data class WsMessage(
    val type: String,
    val sequence: Long = 0,
    val playerId: String? = null,
    val roomCode: String? = null,
    val payload: String = "{}"
)

@Serializable
data class PlayerJoinedPayload(
    val playerId: String,
    val displayName: String
)

@Serializable
data class LockCardPayload(
    val cardCells: List<Int>
)

@Serializable
data class GameStartedPayload(
    val currentTurnPlayerId: String,
    val turnDeadlineEpochMs: Long
)

@Serializable
data class NumberCalledPayload(
    val number: Int,
    val callerPlayerId: String?,
    val sequence: Int
)

@Serializable
data class TurnChangedPayload(
    val currentTurnPlayerId: String,
    val turnDeadlineEpochMs: Long
)

@Serializable
data class PlayerProgressPayload(
    val playerId: String,
    val completedLineCount: Int,
    val bingoLetters: String
)

@Serializable
data class GameFinishedPayload(
    val winners: List<String>
)

@Serializable
data class ErrorPayload(
    val message: String
)
