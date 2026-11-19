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
        tieMode: String = "ALLOW_CO_WINNERS"
    ): Pair<String, String> { // Returns Pair(roomCode, hostPlayerId)
        val roomId = UUID.randomUUID().toString()
        val hostPlayerId = UUID.randomUUID().toString()
        val code = generateRoomCode()
        val now = Timestamp(System.currentTimeMillis())

        DatabaseFactory.query { conn ->
            val roomStmt = conn.prepareStatement(
                """
                INSERT INTO rooms (id, code, host_player_id, status, include_diagonals, tie_mode, created_at, updated_at)
                VALUES (?, ?, ?, 'LOBBY', ?, ?, ?, ?)
                """.trimIndent()
            )
            roomStmt.setString(1, roomId)
            roomStmt.setString(2, code)
            roomStmt.setString(3, hostPlayerId)
            roomStmt.setBoolean(4, includeDiagonals)
            roomStmt.setString(5, tieMode)
            roomStmt.setTimestamp(6, now)
            roomStmt.setTimestamp(7, now)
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
            val roomStmt = conn.prepareStatement("SELECT id, status FROM rooms WHERE code = ?")
            roomStmt.setString(1, code.uppercase())
            val roomRs = roomStmt.executeQuery()
            if (!roomRs.next()) {
                throw IllegalArgumentException("Room code '$code' not found.")
            }
            val roomId = roomRs.getString("id")
            val status = roomRs.getString("status")
            if (status != "LOBBY") {
                throw IllegalStateException("Cannot join room in '$status' state.")
            }

            val countStmt = conn.prepareStatement("SELECT COUNT(*) FROM players WHERE room_id = ?")
            countStmt.setString(1, roomId)
            val countRs = countStmt.executeQuery()
            countRs.next()
            val playerCount = countRs.getInt(1)
            if (playerCount >= 5) {
                throw IllegalStateException("Room is full (max 5 players).")
            }

            val playerId = UUID.randomUUID().toString()
            val now = Timestamp(System.currentTimeMillis())

            val playerStmt = conn.prepareStatement(
                """
                INSERT INTO players (id, room_id, display_name, session_user_id, join_order, status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, 'CONNECTED', ?, ?)
                """.trimIndent()
            )
            playerStmt.setString(1, playerId)
            playerStmt.setString(2, roomId)
            playerStmt.setString(3, displayName)
            playerStmt.setString(4, playerId)
            playerStmt.setInt(5, playerCount + 1)
            playerStmt.setTimestamp(6, now)
            playerStmt.setTimestamp(7, now)
            playerStmt.executeUpdate()

            playerId
        }
    }

    fun lockCard(playerId: String, cardCells: List<Int>) {
        val card = Card(cardCells)
        if (!isValidCard(card)) {
            throw IllegalArgumentException("Invalid card cells.")
        }
        val cardJson = json.encodeToString(cardCells)

        DatabaseFactory.query { conn ->
            val stmt = conn.prepareStatement("UPDATE players SET card = ?, card_locked = TRUE WHERE id = ?")
            stmt.setString(1, cardJson)
            stmt.setString(2, playerId)
            stmt.executeUpdate()
        }
    }

    fun startGame(roomCode: String, hostPlayerId: String) {
        DatabaseFactory.query { conn ->
            val roomStmt = conn.prepareStatement("SELECT id, host_player_id, status FROM rooms WHERE code = ?")
            roomStmt.setString(1, roomCode.uppercase())
            val roomRs = roomStmt.executeQuery()
            if (!roomRs.next()) throw IllegalArgumentException("Room not found.")

            val roomId = roomRs.getString("id")
            val actualHost = roomRs.getString("host_player_id")
            if (actualHost != hostPlayerId) throw IllegalStateException("Only the host can start the game.")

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
            val deadline = Timestamp(System.currentTimeMillis() + 30_000)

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

            // Update all players' marked numbers & completed lines
            val fetchPlayersStmt = conn.prepareStatement("SELECT id, card, marked_numbers, completed_lines FROM players WHERE room_id = ? ORDER BY join_order ASC")
            fetchPlayersStmt.setString(1, roomId)
            val playersRs = fetchPlayersStmt.executeQuery()

            val playerIds = mutableListOf<String>()
            val winningPlayerIds = mutableListOf<String>()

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

                if (isWinner(result.completedLines.size)) {
                    winningPlayerIds.add(pId)
                }
            }

            // Determine if game is finished or advance turn
            var nextStatus = "PLAYING"
            var nextTurnId: String? = null
            var nextDeadline: Timestamp? = null

            if (winningPlayerIds.isNotEmpty() || nextSeq >= 25) {
                nextStatus = "FINISHED"
            } else {
                val currentIndex = playerIds.indexOf(currentTurnId)
                val nextIndex = if (currentIndex != -1) (currentIndex + 1) % playerIds.size else 0
                nextTurnId = playerIds[nextIndex]
                nextDeadline = Timestamp(System.currentTimeMillis() + 30_000)
            }

            val updateRoomStmt = conn.prepareStatement(
                """
                UPDATE rooms
                SET status = ?, current_turn_player_id = ?, turn_deadline = ?, updated_at = ?
                WHERE id = ?
                """.trimIndent()
            )
            updateRoomStmt.setString(1, nextStatus)
            updateRoomStmt.setString(2, nextTurnId)
            updateRoomStmt.setTimestamp(3, nextDeadline)
            updateRoomStmt.setTimestamp(4, Timestamp(System.currentTimeMillis()))
            updateRoomStmt.setString(5, roomId)
            updateRoomStmt.executeUpdate()

            getRoomSnapshotInternal(conn, roomId)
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
            winners = winnerIds
        )
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..5).map { chars.random(Random) }.joinToString("")
    }
}
