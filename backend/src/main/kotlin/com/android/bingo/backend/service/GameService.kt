package com.android.bingo.backend.service

import com.android.bingo.backend.db.DatabaseFactory
import com.android.bingo.backend.models.PublicPlayerInfo
import com.android.bingo.backend.models.RoomSnapshot
import com.android.bingo.engine.Card
import com.android.bingo.engine.LineId
import com.android.bingo.engine.applyCall
import com.android.bingo.engine.generateCard
import com.android.bingo.engine.isWinner
import com.android.bingo.engine.isValidCard
import com.android.bingo.engine.lettersCrossed
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.sql.Timestamp
import java.util.UUID
import kotlin.random.Random

object GameService {

    private val json = Json { ignoreUnknownKeys = true }

    fun createRoom(
        hostName: String,
        includeDiagonals: Boolean = true,
        tieMode: String = "ALLOW_CO_WINNERS",
        maxPlayers: Int = 5,
        turnSeconds: Int = 30
    ): Pair<String, String> { // Returns Pair(roomCode, hostPlayerId)
        val roomId = UUID.randomUUID().toString()
        val hostPlayerId = UUID.randomUUID().toString()
        val code = generateRoomCode()
        val now = Timestamp(System.currentTimeMillis())

        DatabaseFactory.query { conn ->
            val roomStmt = conn.prepareStatement(
                """
                INSERT INTO rooms (id, code, host_player_id, status, include_diagonals, tie_mode, max_players, turn_seconds, created_at, updated_at)
                VALUES (?, ?, ?, 'LOBBY', ?, ?, ?, ?, ?, ?)
                """.trimIndent()
            )
            roomStmt.setString(1, roomId)
            roomStmt.setString(2, code)
            roomStmt.setString(3, hostPlayerId)
            roomStmt.setBoolean(4, includeDiagonals)
            roomStmt.setString(5, tieMode)
            roomStmt.setInt(6, maxPlayers.coerceIn(2, 5))
            roomStmt.setInt(7, turnSeconds.coerceIn(10, 90))
            roomStmt.setTimestamp(8, now)
            roomStmt.setTimestamp(9, now)
            roomStmt.executeUpdate()

            val playerStmt = conn.prepareStatement(
                """
                INSERT INTO players (id, room_id, display_name, session_user_id, join_order, status, created_at, updated_at)
                VALUES (?, ?, ?, ?, 1, 'CONNECTED', ?, ?)
                """.trimIndent()
            )
            playerStmt.setString(1, hostPlayerId)
            playerStmt.setString(2, roomId)
            playerStmt.setString(3, hostName)
            playerStmt.setString(4, hostPlayerId)
            playerStmt.setTimestamp(5, now)
            playerStmt.setTimestamp(6, now)
            playerStmt.executeUpdate()
        }

        return Pair(code, hostPlayerId)
    }

    fun joinRoom(code: String, displayName: String): String { // Returns playerId
        return DatabaseFactory.query { conn ->
            val roomStmt = conn.prepareStatement("SELECT id, status, max_players FROM rooms WHERE code = ? FOR UPDATE")
            roomStmt.setString(1, code.uppercase())
            val roomRs = roomStmt.executeQuery()
            if (!roomRs.next()) {
                throw IllegalArgumentException("Room code '$code' not found.")
            }
            val roomId = roomRs.getString("id")
            val status = roomRs.getString("status")
            val maxPlayers = roomRs.getInt("max_players")

            if (status == "FINISHED") {
                // A newcomer opening a finished room starts the next match; existing players
                // must confirm with "Play again" (rematch) to keep their seat.
                resetRoomForRematch(conn, roomId)
            } else if (status != "LOBBY") {
                throw IllegalStateException("Cannot join room in '$status' state.")
            }

            if (activePlayerCount(conn, roomId, excludePlayerId = null) >= maxPlayers) {
                throw IllegalStateException("Room is full (max $maxPlayers players).")
            }

            val orderStmt = conn.prepareStatement("SELECT COALESCE(MAX(join_order), 0), 1 FROM players WHERE room_id = ?")
            orderStmt.setString(1, roomId)
            val orderRs = orderStmt.executeQuery()
            orderRs.next()
            val lastJoinOrder = orderRs.getInt(1)

            val namesStmt = conn.prepareStatement("SELECT display_name FROM players WHERE room_id = ?")
            namesStmt.setString(1, roomId)
            val namesRs = namesStmt.executeQuery()
            val taken = mutableSetOf<String>()
            while (namesRs.next()) taken.add(namesRs.getString(1).lowercase())
            // Two people typing the same name (or leaving it blank) must stay two different players.
            var uniqueName = displayName.trim().ifBlank { "Player" }
            var suffix = 2
            val base = uniqueName
            while (uniqueName.lowercase() in taken) uniqueName = "$base ${suffix++}"

            val newId = UUID.randomUUID().toString()
            val now = Timestamp(System.currentTimeMillis())
            val playerStmt = conn.prepareStatement(
                """
                INSERT INTO players (id, room_id, display_name, session_user_id, join_order, status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, 'CONNECTED', ?, ?)
                """.trimIndent()
            )
            playerStmt.setString(1, newId)
            playerStmt.setString(2, roomId)
            playerStmt.setString(3, uniqueName)
            playerStmt.setString(4, newId)
            playerStmt.setInt(5, lastJoinOrder + 1)
            playerStmt.setTimestamp(6, now)
            playerStmt.setTimestamp(7, now)
            playerStmt.executeUpdate()
            newId
        }
    }

    /** Seats that count towards capacity: everyone who has not been parked as AWAY after a finished match. */
    private fun activePlayerCount(conn: java.sql.Connection, roomId: String, excludePlayerId: String?): Int {
        val stmt = conn.prepareStatement(
            "SELECT COUNT(*) FROM players WHERE room_id = ? AND status <> 'AWAY' AND id <> ?"
        )
        stmt.setString(1, roomId)
        stmt.setString(2, excludePlayerId ?: "")
        val rs = stmt.executeQuery()
        rs.next()
        return rs.getInt(1)
    }

    /** Reopens a FINISHED room as a fresh lobby. Everyone is parked as AWAY until they ask for a rematch. */
    private fun resetRoomForRematch(conn: java.sql.Connection, roomId: String) {
        val now = Timestamp(System.currentTimeMillis())
        val room = conn.prepareStatement(
            "UPDATE rooms SET status = 'LOBBY', current_turn_player_id = NULL, turn_deadline = NULL, winners_json = '[]', updated_at = ? WHERE id = ?"
        )
        room.setTimestamp(1, now)
        room.setString(2, roomId)
        room.executeUpdate()

        val calls = conn.prepareStatement("DELETE FROM calls WHERE room_id = ?")
        calls.setString(1, roomId)
        calls.executeUpdate()

        val players = conn.prepareStatement(
            "UPDATE players SET card = NULL, card_locked = FALSE, marked_numbers = '[]', completed_lines = '[]', status = 'AWAY' WHERE room_id = ?"
        )
        players.setString(1, roomId)
        players.executeUpdate()
    }

    /** "Play again": the first caller reopens the room, every caller confirms their own seat. */
    fun rematch(roomCode: String, playerId: String): RoomSnapshot {
        return DatabaseFactory.query { conn ->
            val roomStmt = conn.prepareStatement("SELECT id, status, max_players FROM rooms WHERE code = ? FOR UPDATE")
            roomStmt.setString(1, roomCode.uppercase())
            val roomRs = roomStmt.executeQuery()
            if (!roomRs.next()) throw IllegalArgumentException("Room not found.")
            val roomId = roomRs.getString("id")
            val status = roomRs.getString("status")
            val maxPlayers = roomRs.getInt("max_players")

            val memberStmt = conn.prepareStatement("SELECT 1 FROM players WHERE id = ? AND room_id = ?")
            memberStmt.setString(1, playerId)
            memberStmt.setString(2, roomId)
            if (!memberStmt.executeQuery().next()) throw IllegalArgumentException("You are not in this room.")

            when (status) {
                "FINISHED" -> resetRoomForRematch(conn, roomId)
                "LOBBY" -> {}
                else -> throw IllegalStateException("A match is still in progress.")
            }
            if (activePlayerCount(conn, roomId, excludePlayerId = playerId) >= maxPlayers) {
                throw IllegalStateException("Room is full (max $maxPlayers players).")
            }

            val up = conn.prepareStatement("UPDATE players SET status = 'CONNECTED', updated_at = ? WHERE id = ?")
            up.setTimestamp(1, Timestamp(System.currentTimeMillis()))
            up.setString(2, playerId)
            up.executeUpdate()

            getRoomSnapshotInternal(conn, roomId)
        }
    }

    fun lockCard(playerId: String, cardCells: List<Int>) {
        val card = Card(cardCells)
        if (!isValidCard(card)) {
            throw IllegalArgumentException("Invalid card cells.")
        }
        val cardJson = json.encodeToString(cardCells)

        DatabaseFactory.query { conn ->
            val check = conn.prepareStatement(
                "SELECT r.status FROM players p JOIN rooms r ON r.id = p.room_id WHERE p.id = ?"
            )
            check.setString(1, playerId)
            val rs = check.executeQuery()
            if (!rs.next()) throw IllegalArgumentException("Unknown player.")
            if (rs.getString(1) != "LOBBY") throw IllegalStateException("Cards are locked once the game starts.")
            val stmt = conn.prepareStatement("UPDATE players SET card = ?, card_locked = TRUE WHERE id = ?")
            stmt.setString(1, cardJson)
            stmt.setString(2, playerId)
            stmt.executeUpdate()
        }
    }

    fun startGame(roomCode: String, hostPlayerId: String) {
        DatabaseFactory.query { conn ->
            val roomStmt = conn.prepareStatement("SELECT id, host_player_id, status, turn_seconds FROM rooms WHERE code = ? FOR UPDATE")
            roomStmt.setString(1, roomCode.uppercase())
            val roomRs = roomStmt.executeQuery()
            if (!roomRs.next()) throw IllegalArgumentException("Room not found.")

            val roomId = roomRs.getString("id")
            val actualHost = roomRs.getString("host_player_id")
            if (roomRs.getString("status") != "LOBBY") throw IllegalStateException("Game already started.")
            val turnSeconds = roomRs.getInt("turn_seconds")

            if (actualHost != hostPlayerId) {
                // Allow a present player to take over only when the host never came back for the rematch.
                val hostStmt = conn.prepareStatement("SELECT status FROM players WHERE id = ? AND room_id = ?")
                hostStmt.setString(1, actualHost)
                hostStmt.setString(2, roomId)
                val hostRs = hostStmt.executeQuery()
                val hostGone = !hostRs.next() || hostRs.getString(1) == "AWAY"
                val meStmt = conn.prepareStatement("SELECT status FROM players WHERE id = ? AND room_id = ?")
                meStmt.setString(1, hostPlayerId)
                meStmt.setString(2, roomId)
                val meRs = meStmt.executeQuery()
                if (!hostGone || !meRs.next() || meRs.getString(1) == "AWAY") {
                    throw IllegalStateException("Only the host can start the game.")
                }
                val takeOver = conn.prepareStatement("UPDATE rooms SET host_player_id = ? WHERE id = ?")
                takeOver.setString(1, hostPlayerId)
                takeOver.setString(2, roomId)
                takeOver.executeUpdate()
            }

            // Players who did not ask for the rematch are dropped from this match.
            val dropAway = conn.prepareStatement("DELETE FROM players WHERE room_id = ? AND status = 'AWAY'")
            dropAway.setString(1, roomId)
            dropAway.executeUpdate()

            val playersStmt = conn.prepareStatement("SELECT id, card_locked FROM players WHERE room_id = ? ORDER BY join_order ASC")
            playersStmt.setString(1, roomId)
            val playersRs = playersStmt.executeQuery()

            val playerList = mutableListOf<String>()
            var allLocked = true

            while (playersRs.next()) {
                val pId = playersRs.getString("id")
                val locked = playersRs.getBoolean("card_locked")
                playerList.add(pId)
                if (!locked) {
                    // Auto-lock with generated card if not locked
                    val randomCard = json.encodeToString(generateCard().cells)
                    val lockStmt = conn.prepareStatement("UPDATE players SET card = ?, card_locked = TRUE WHERE id = ?")
                    lockStmt.setString(1, randomCard)
                    lockStmt.setString(2, pId)
                    lockStmt.executeUpdate()
                }
            }

            if (playerList.size < 2) throw IllegalStateException("At least 2 players are required to start.")

            val firstTurnPlayerId = playerList.first()
            val deadline = Timestamp(System.currentTimeMillis() + turnSeconds * 1000L)

            val updateStmt = conn.prepareStatement(
                """
                UPDATE rooms 
                SET status = 'PLAYING', current_turn_player_id = ?, turn_deadline = ?, updated_at = ?
                WHERE id = ?
                """.trimIndent()
            )
            updateStmt.setString(1, firstTurnPlayerId)
            updateStmt.setTimestamp(2, deadline)
            updateStmt.setTimestamp(3, Timestamp(System.currentTimeMillis()))
            updateStmt.setString(4, roomId)
            updateStmt.executeUpdate()
        }
    }

    fun processCall(roomCode: String, callerPlayerId: String?, number: Int): RoomSnapshot {
        return DatabaseFactory.query { conn ->
            val roomStmt = conn.prepareStatement("SELECT * FROM rooms WHERE code = ? FOR UPDATE")
            roomStmt.setString(1, roomCode.uppercase())
            val roomRs = roomStmt.executeQuery()
            if (!roomRs.next()) throw IllegalArgumentException("Room not found.")

            val roomId = roomRs.getString("id")
            val status = roomRs.getString("status")
            val currentTurnId = roomRs.getString("current_turn_player_id")
            val includeDiagonals = roomRs.getBoolean("include_diagonals")
            val turnSeconds = roomRs.getInt("turn_seconds")
            val tieMode = roomRs.getString("tie_mode") ?: "ALLOW_CO_WINNERS"

            if (status != "PLAYING") throw IllegalStateException("Game is not in PLAYING state.")
            if (callerPlayerId != null && callerPlayerId != currentTurnId) {
                throw IllegalStateException("It is not player '$callerPlayerId' turn.")
            }
            if (number !in 1..25) throw IllegalArgumentException("Number must be between 1 and 25.")

            // Check duplicate number call
            val checkCallStmt = conn.prepareStatement("SELECT id FROM calls WHERE room_id = ? AND number = ?")
            checkCallStmt.setString(1, roomId)
            checkCallStmt.setInt(2, number)
            val checkRs = checkCallStmt.executeQuery()
            if (checkRs.next()) throw IllegalArgumentException("Number $number has already been called.")

            // Count sequence
            val seqStmt = conn.prepareStatement("SELECT COALESCE(MAX(sequence), 0) + 1 FROM calls WHERE room_id = ?")
            seqStmt.setString(1, roomId)
            val seqRs = seqStmt.executeQuery()
            seqRs.next()
            val nextSeq = seqRs.getInt(1)

            // Insert call
            val callId = UUID.randomUUID().toString()
            val insertCallStmt = conn.prepareStatement(
                """
                INSERT INTO calls (id, room_id, number, caller_player_id, sequence, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """.trimIndent()
            )
            insertCallStmt.setString(1, callId)
            insertCallStmt.setString(2, roomId)
            insertCallStmt.setInt(3, number)
            insertCallStmt.setString(4, callerPlayerId)
            insertCallStmt.setInt(5, nextSeq)
            insertCallStmt.setTimestamp(6, Timestamp(System.currentTimeMillis()))
            insertCallStmt.executeUpdate()

            // Fetch existing winners_json
            val winnersJson = runCatching { roomRs.getString("winners_json") }.getOrNull()
            val existingWinners: List<String> = if (winnersJson.isNullOrBlank()) emptyList() else runCatching { json.decodeFromString<List<String>>(winnersJson) }.getOrDefault(emptyList())
            val winnersList = existingWinners.toMutableList()

            // Update all players' marked numbers & completed lines
            val fetchPlayersStmt = conn.prepareStatement("SELECT id, card, marked_numbers, completed_lines FROM players WHERE room_id = ? ORDER BY join_order ASC")
            fetchPlayersStmt.setString(1, roomId)
            val playersRs = fetchPlayersStmt.executeQuery()

            val playerIds = mutableListOf<String>()
            val newlyCompletedPlayerIds = mutableListOf<String>()

            while (playersRs.next()) {
                val pId = playersRs.getString("id")
                playerIds.add(pId)

                val cardCellsJson = playersRs.getString("card") ?: continue
                val cardCells: List<Int> = json.decodeFromString(cardCellsJson)
                val card = Card(cardCells)

                val markedJson = playersRs.getString("marked_numbers")
                val markedNumbers: Set<Int> = if (markedJson.isNullOrBlank()) emptySet() else json.decodeFromString(markedJson)

                val linesJson = playersRs.getString("completed_lines")
                val completedLines: Set<LineId> = if (linesJson.isNullOrBlank()) emptySet() else json.decodeFromString(linesJson)

                val result = applyCall(
                    card = card,
                    markedNumbers = markedNumbers,
                    number = number,
                    alreadyCompleted = completedLines,
                    includeDiagonals = includeDiagonals
                )

                val updatePlayerStmt = conn.prepareStatement(
                    """
                    UPDATE players
                    SET marked_numbers = ?, completed_lines = ?, updated_at = ?
                    WHERE id = ?
                    """.trimIndent()
                )
                updatePlayerStmt.setString(1, json.encodeToString(result.markedNumbers))
                updatePlayerStmt.setString(2, json.encodeToString(result.completedLines))
                updatePlayerStmt.setTimestamp(3, Timestamp(System.currentTimeMillis()))
                updatePlayerStmt.setString(4, pId)
                updatePlayerStmt.executeUpdate()

                if (pId !in winnersList && isWinner(result.completedLines.size)) {
                    newlyCompletedPlayerIds.add(pId)
                }
            }

            // Sequential Winner Ranking Logic:
            // The active caller gets first priority to secure the current rank if they complete 5 lines.
            if (newlyCompletedPlayerIds.isNotEmpty()) {
                val turnWinner = newlyCompletedPlayerIds.firstOrNull { it == currentTurnId } ?: newlyCompletedPlayerIds.first()
                if (turnWinner !in winnersList) {
                    winnersList.add(turnWinner)
                }
            }

            // Determine active players remaining (who haven't ranked yet)
            val activePlayerIds = playerIds.filter { it !in winnersList }

            var nextStatus = "PLAYING"
            var nextTurnId: String? = null
            var nextDeadline: Timestamp? = null

            val singleWinnerMode = tieMode != "ALLOW_CO_WINNERS"
            if (activePlayerIds.size <= 1 || nextSeq >= 25 || (singleWinnerMode && winnersList.isNotEmpty())) {
                // Game Over: assign the final remaining player their rank
                activePlayerIds.forEach { remId ->
                    if (remId !in winnersList) winnersList.add(remId)
                }
                nextStatus = "FINISHED"
                nextTurnId = null
                nextDeadline = null
            } else {
                nextTurnId = nextActiveAfter(playerIds, activePlayerIds, currentTurnId)
                nextDeadline = Timestamp(System.currentTimeMillis() + turnSeconds * 1000L)
            }

            val updateRoomStmt = conn.prepareStatement(
                """
                UPDATE rooms
                SET status = ?, current_turn_player_id = ?, turn_deadline = ?, winners_json = ?, updated_at = ?
                WHERE id = ?
                """.trimIndent()
            )
            updateRoomStmt.setString(1, nextStatus)
            updateRoomStmt.setString(2, nextTurnId)
            updateRoomStmt.setTimestamp(3, nextDeadline)
            updateRoomStmt.setString(4, json.encodeToString(winnersList))
            updateRoomStmt.setTimestamp(5, Timestamp(System.currentTimeMillis()))
            updateRoomStmt.setString(6, roomId)
            updateRoomStmt.executeUpdate()

            getRoomSnapshotInternal(conn, roomId)
        }
    }

    /** Next player after [current] in seating order who has not finished yet (works even if [current] just won or left). */
    private fun nextActiveAfter(order: List<String>, active: List<String>, current: String?): String {
        val start = order.indexOf(current)
        for (step in 1..order.size) {
            val candidate = order[(start + step) % order.size]
            if (candidate in active) return candidate
        }
        return active.first()
    }

    /** Auto-plays a random uncalled number for every room whose turn timer has run out. */
    fun expireTurns(): List<RoomSnapshot> {
        val expired = DatabaseFactory.query { conn ->
            val stmt = conn.prepareStatement(
                "SELECT code FROM rooms WHERE status = 'PLAYING' AND turn_deadline IS NOT NULL AND turn_deadline < ?"
            )
            stmt.setTimestamp(1, Timestamp(System.currentTimeMillis()))
            val rs = stmt.executeQuery()
            val codes = mutableListOf<String>()
            while (rs.next()) codes.add(rs.getString(1))
            codes
        }
        return expired.mapNotNull { code ->
            runCatching {
                val called = getRoomSnapshot(code).callHistory.toSet()
                val pick = (1..25).filter { it !in called }.randomOrNull() ?: return@runCatching null
                processCall(code, null, pick)
            }.getOrNull()
        }
    }

    fun getRoomSnapshot(code: String): RoomSnapshot {
        return DatabaseFactory.query { conn ->
            val roomStmt = conn.prepareStatement("SELECT id FROM rooms WHERE code = ?")
            roomStmt.setString(1, code.uppercase())
            val roomRs = roomStmt.executeQuery()
            if (!roomRs.next()) throw IllegalArgumentException("Room code '$code' not found.")
            val roomId = roomRs.getString("id")
            getRoomSnapshotInternal(conn, roomId)
        }
    }

    private fun getRoomSnapshotInternal(conn: java.sql.Connection, roomId: String): RoomSnapshot {
        val roomStmt = conn.prepareStatement("SELECT * FROM rooms WHERE id = ?")
        roomStmt.setString(1, roomId)
        val roomRs = roomStmt.executeQuery()
        roomRs.next()

        val code = roomRs.getString("code")
        val status = roomRs.getString("status")
        val includeDiagonals = roomRs.getBoolean("include_diagonals")
        val tieMode = roomRs.getString("tie_mode")
        val hostPlayerId = roomRs.getString("host_player_id")
        val currentTurnId = roomRs.getString("current_turn_player_id")
        val deadlineTs = roomRs.getTimestamp("turn_deadline")
        val maxPlayers = roomRs.getInt("max_players")
        val turnSeconds = roomRs.getInt("turn_seconds")
        val rankingJson = roomRs.getString("winners_json")
        val ranking: List<String> = if (rankingJson.isNullOrBlank()) emptyList()
            else runCatching { json.decodeFromString<List<String>>(rankingJson) }.getOrDefault(emptyList())

        val playersStmt = conn.prepareStatement("SELECT * FROM players WHERE room_id = ? ORDER BY join_order ASC")
        playersStmt.setString(1, roomId)
        val playersRs = playersStmt.executeQuery()

        val publicPlayers = mutableListOf<PublicPlayerInfo>()
        val winnerIds = mutableListOf<String>()

        while (playersRs.next()) {
            val pId = playersRs.getString("id")
            val name = playersRs.getString("display_name")
            val pStatus = playersRs.getString("status")
            val locked = playersRs.getBoolean("card_locked")
            val linesJson = playersRs.getString("completed_lines")
            val completedLines: Set<LineId> = if (linesJson.isNullOrBlank()) emptySet() else json.decodeFromString(linesJson)
            val count = completedLines.size

            if (isWinner(count)) winnerIds.add(pId)

            publicPlayers.add(
                PublicPlayerInfo(
                    id = pId,
                    displayName = name,
                    status = pStatus,
                    cardLocked = locked,
                    completedLineCount = count,
                    bingoLetters = lettersCrossed(count),
                    isHost = pId == hostPlayerId
                )
            )
        }

        val callsStmt = conn.prepareStatement("SELECT number FROM calls WHERE room_id = ? ORDER BY sequence ASC")
        callsStmt.setString(1, roomId)
        val callsRs = callsStmt.executeQuery()
        val history = mutableListOf<Int>()
        while (callsRs.next()) {
            history.add(callsRs.getInt(1))
        }

        return RoomSnapshot(
            roomCode = code,
            status = status,
            includeDiagonals = includeDiagonals,
            tieMode = tieMode,
            hostPlayerId = hostPlayerId,
            currentTurnPlayerId = currentTurnId,
            turnDeadlineEpochMs = deadlineTs?.time,
            players = publicPlayers,
            callHistory = history,
            // Single-winner mode: if several players finish on the same call, the earliest joiner wins.
            // Authoritative finishing order (caller gets priority on a shared finish), not join order.
            winners = run {
                val seated = publicPlayers.map { it.id }.toSet()
                val ordered = ranking.filter { it in seated } + winnerIds.filter { it !in ranking }
                when {
                    status != "FINISHED" -> emptyList()
                    tieMode != "ALLOW_CO_WINNERS" -> ordered.take(1)
                    else -> ordered
                }
            },
            maxPlayers = maxPlayers,
            turnSeconds = turnSeconds,
            serverTimeEpochMs = System.currentTimeMillis()
        )
    }

    fun leaveRoom(roomCode: String, playerId: String): RoomSnapshot? {
        return DatabaseFactory.query { conn ->
            val roomStmt = conn.prepareStatement(
                "SELECT id, host_player_id, status, current_turn_player_id, turn_seconds, winners_json FROM rooms WHERE code = ? FOR UPDATE"
            )
            roomStmt.setString(1, roomCode.uppercase())
            val roomRs = roomStmt.executeQuery()
            if (!roomRs.next()) return@query null

            val roomId = roomRs.getString("id")
            val hostId = roomRs.getString("host_player_id")
            val status = roomRs.getString("status")
            val currentTurnId = roomRs.getString("current_turn_player_id")
            val turnSeconds = roomRs.getInt("turn_seconds")
            val winnersJson = roomRs.getString("winners_json")

            fun seatOrder(): List<String> {
                val st = conn.prepareStatement("SELECT id FROM players WHERE room_id = ? ORDER BY join_order ASC")
                st.setString(1, roomId)
                val rs = st.executeQuery()
                val ids = mutableListOf<String>()
                while (rs.next()) ids.add(rs.getString(1))
                return ids
            }

            val orderBefore = seatOrder()
            if (playerId !in orderBefore) return@query getRoomSnapshotInternal(conn, roomId)

            val delStmt = conn.prepareStatement("DELETE FROM players WHERE id = ? AND room_id = ?")
            delStmt.setString(1, playerId)
            delStmt.setString(2, roomId)
            delStmt.executeUpdate()

            val remainingIds = seatOrder()
            val now = Timestamp(System.currentTimeMillis())

            if (remainingIds.isEmpty()) {
                val closeStmt = conn.prepareStatement("UPDATE rooms SET status = 'FINISHED', current_turn_player_id = NULL, turn_deadline = NULL WHERE id = ?")
                closeStmt.setString(1, roomId)
                closeStmt.executeUpdate()
            } else {
                if (hostId == playerId) {
                    val updateHostStmt = conn.prepareStatement("UPDATE rooms SET host_player_id = ? WHERE id = ?")
                    updateHostStmt.setString(1, remainingIds.first())
                    updateHostStmt.setString(2, roomId)
                    updateHostStmt.executeUpdate()
                }

                if (status == "PLAYING") {
                    val ranked: MutableList<String> = (if (winnersJson.isNullOrBlank()) emptyList()
                        else runCatching { json.decodeFromString<List<String>>(winnersJson) }.getOrDefault(emptyList())
                        ).filter { it in remainingIds }.toMutableList()
                    val active = remainingIds.filter { it !in ranked }

                    if (active.size <= 1) {
                        // Not enough opponents left: the match ends right away (last one standing is ranked last/first by forfeit).
                        active.forEach { ranked.add(it) }
                        val finish = conn.prepareStatement(
                            "UPDATE rooms SET status = 'FINISHED', current_turn_player_id = NULL, turn_deadline = NULL, winners_json = ?, updated_at = ? WHERE id = ?"
                        )
                        finish.setString(1, json.encodeToString(ranked))
                        finish.setTimestamp(2, now)
                        finish.setString(3, roomId)
                        finish.executeUpdate()
                    } else if (currentTurnId == playerId) {
                        // It was the leaver's turn: hand over immediately instead of waiting for the timer.
                        val next = nextActiveAfter(orderBefore, active, playerId)
                        val turn = conn.prepareStatement(
                            "UPDATE rooms SET current_turn_player_id = ?, turn_deadline = ?, updated_at = ? WHERE id = ?"
                        )
                        turn.setString(1, next)
                        turn.setTimestamp(2, Timestamp(System.currentTimeMillis() + turnSeconds * 1000L))
                        turn.setTimestamp(3, now)
                        turn.setString(4, roomId)
                        turn.executeUpdate()
                    }
                }
            }

            getRoomSnapshotInternal(conn, roomId)
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..5).map { chars.random(Random) }.joinToString("")
    }
}
