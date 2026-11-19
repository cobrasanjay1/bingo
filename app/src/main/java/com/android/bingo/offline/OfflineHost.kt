package com.android.bingo.offline

import com.android.bingo.backend.models.PublicPlayerInfo
import com.android.bingo.backend.models.RoomSnapshot
import com.android.bingo.engine.Card
import com.android.bingo.engine.LineId
import com.android.bingo.engine.applyCall
import com.android.bingo.engine.generateCard
import com.android.bingo.engine.isValidCard
import com.android.bingo.engine.isWinner
import com.android.bingo.engine.lettersCrossed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * In-memory, host-authoritative game room for offline (Nearby) play.
 *
 * It mirrors the rules of the online backend's GameService (same engine, same
 * snapshot shape) so the app can reuse its snapshot handling for both modes.
 * The phone that hosts is the "server": it keeps every card, validates calls,
 * runs the turn timer and publishes a [RoomSnapshot] after every change.
 *
 * All public methods are synchronized; they may be called from the Nearby
 * callback thread and from the UI thread.
 */
class OfflineHost(
    private val scope: CoroutineScope,
    private val hostId: String,
    hostName: String,
    private val includeDiagonals: Boolean,
    private val turnSeconds: Int,
    private val maxPlayers: Int,
    /** Called after every state change with the event type and the new snapshot. */
    private val onEvent: (type: String, snapshot: RoomSnapshot) -> Unit
) {
    private class Seat(
        val id: String,
        val name: String,
        var card: Card? = null,
        var marked: Set<Int> = emptySet(),
        var lines: Set<LineId> = emptySet(),
        var connected: Boolean = true
    )

    private val seats = LinkedHashMap<String, Seat>()
    private val calls = mutableListOf<Int>()
    private var status = "LOBBY"
    private var currentTurnId: String? = null
    private var deadlineMs: Long? = null
    private var timer: Job? = null

    init {
        seats[hostId] = Seat(hostId, hostName)
    }

    @Synchronized fun canAccept(): Boolean = status == "LOBBY" && seats.size < maxPlayers

    @Synchronized fun addPlayer(id: String, name: String): Boolean {
        if (!canAccept()) return false
        seats[id] = Seat(id, name)
        publish("SNAPSHOT")
        return true
    }

    @Synchronized fun removePlayer(id: String) {
        if (id == hostId) return
        if (status == "LOBBY") {
            seats.remove(id)
        } else {
            seats[id]?.connected = false
            if (status == "PLAYING" && currentTurnId == id) autoPlayNow()
        }
        publish("SNAPSHOT")
    }

    /** Returns an error message, or null on success. */
    @Synchronized fun lockCard(id: String, cells: List<Int>): String? {
        val seat = seats[id] ?: return "Unknown player."
        if (status != "LOBBY") return "Cards are locked once the game starts."
        val card = Card(cells)
        if (!isValidCard(card)) return "Invalid card."
        seat.card = card
        publish("PLAYER_PROGRESS_UPDATED")
        return null
    }

    @Synchronized fun start(requesterId: String): String? {
        if (requesterId != hostId) return "Only the host can start the game."
        if (status != "LOBBY") return "Game already started."
        if (seats.size < 2) return "At least 2 players are required to start."
        seats.values.forEach { if (it.card == null) it.card = generateCard() }
        status = "PLAYING"
        currentTurnId = seats.keys.first()
        armTimer()
        publish("GAME_STARTED")
        return null
    }

    /** [callerId] == null means "timer expired, auto-play for whoever's turn it is". */
    @Synchronized fun call(callerId: String?, number: Int): String? {
        if (status != "PLAYING") return "Game is not in progress."
        if (callerId != null && callerId != currentTurnId) return "It is not your turn."
        if (number !in 1..25) return "Number must be between 1 and 25."
        if (number in calls) return "Number $number has already been called."

        calls += number
        seats.values.forEach { seat ->
            val card = seat.card ?: return@forEach
            val result = applyCall(card, seat.marked, number, seat.lines, includeDiagonals)
            seat.marked = result.markedNumbers
            seat.lines = result.completedLines
        }

        val finished = seats.values.any { isWinner(it.lines.size) } || calls.size >= 25
        if (finished) {
            status = "FINISHED"
            currentTurnId = null
            deadlineMs = null
            timer?.cancel()
            publish("GAME_FINISHED")
        } else {
            advanceTurn()
            armTimer()
            publish("NUMBER_CALLED")
        }
        return null
    }

    @Synchronized fun shutdown() {
        timer?.cancel()
    }

    @Synchronized fun republish() = publish("SNAPSHOT")

    // ---- internals -------------------------------------------------------------------

    private fun advanceTurn() {
        val ids = seats.keys.toList()
        var idx = ids.indexOf(currentTurnId)
        repeat(ids.size) {
            idx = (idx + 1) % ids.size
            if (seats[ids[idx]]?.connected == true) {
                currentTurnId = ids[idx]
                return
            }
        }
    }

    private fun armTimer() {
        timer?.cancel()
        deadlineMs = System.currentTimeMillis() + turnSeconds * 1000L
        val expected = currentTurnId
        timer = scope.launch {
            delay(turnSeconds * 1000L)
            synchronized(this@OfflineHost) {
                if (status == "PLAYING" && currentTurnId == expected) autoPlayNow()
            }
        }
    }

    private fun autoPlayNow() {
        val pick = (1..25).filter { it !in calls }.randomOrNull() ?: return
        call(null, pick)
    }

    private fun publish(type: String) = onEvent(type, snapshot())

    fun snapshot(): RoomSnapshot = synchronized(this) {
        val winners = seats.values.filter { isWinner(it.lines.size) }.map { it.id }
        RoomSnapshot(
            roomCode = "NEARBY",
            status = status,
            includeDiagonals = includeDiagonals,
            tieMode = "ALLOW_CO_WINNERS",
            hostPlayerId = hostId,
            currentTurnPlayerId = currentTurnId,
            turnDeadlineEpochMs = deadlineMs,
            players = seats.values.map {
                PublicPlayerInfo(
                    id = it.id,
                    displayName = it.name,
                    status = if (it.connected) "CONNECTED" else "DISCONNECTED",
                    cardLocked = it.card != null,
                    completedLineCount = it.lines.size,
                    bingoLetters = lettersCrossed(it.lines.size),
                    isHost = it.id == hostId
                )
            },
            callHistory = calls.toList(),
            winners = if (status == "FINISHED") winners else emptyList(),
            maxPlayers = maxPlayers,
            turnSeconds = turnSeconds,
            serverTimeEpochMs = System.currentTimeMillis()
        )
    }
}
