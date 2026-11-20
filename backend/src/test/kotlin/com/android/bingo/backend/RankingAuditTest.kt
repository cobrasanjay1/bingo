package com.android.bingo.backend

import com.android.bingo.backend.models.CallNumberRequest
import com.android.bingo.backend.models.CreateRoomRequest
import com.android.bingo.backend.models.CreateRoomResponse
import com.android.bingo.backend.models.JoinRoomRequest
import com.android.bingo.backend.models.JoinRoomResponse
import com.android.bingo.backend.models.LockCardRequest
import com.android.bingo.backend.models.RoomSnapshot
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Post-implementation audit of the sequential winner ranking, through the real HTTP API and database.
 *
 * Every player holds the same card 1..25 (row-major), diagonals are off, and numbers are called 1, 2, 3 ...
 * Rows 1-4 are complete after call 20 and column 1 completes with number 21, so EVERY player reaches
 * five lines on call 21. That is the "everybody needs the same final number" situation.
 */
class RankingAuditTest {

    private val card = (1..25).toList()

    private class Seat(val id: String, val name: String)

    private fun ApplicationTestBuilder.http(): HttpClient = createClient {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    }

    /** Creates a started match with [n] players. Returns the code and the seats in join order. */
    private suspend fun HttpClient.startedMatch(n: Int): Pair<String, List<Seat>> {
        val host = post("/api/rooms") {
            contentType(ContentType.Application.Json)
            setBody(CreateRoomRequest(displayName = "P1", includeDiagonals = false, maxPlayers = 5))
        }.body<CreateRoomResponse>()
        val seats = mutableListOf(Seat(host.playerId, "P1"))
        for (i in 2..n) {
            val j = post("/api/rooms/${host.roomCode}/join") {
                contentType(ContentType.Application.Json)
                setBody(JoinRoomRequest("P$i"))
            }.body<JoinRoomResponse>()
            seats += Seat(j.playerId, "P$i")
        }
        seats.forEach {
            post("/api/rooms/${host.roomCode}/lock-card") {
                header("X-Player-ID", it.id)
                contentType(ContentType.Application.Json)
                setBody(LockCardRequest(card))
            }
        }
        post("/api/rooms/${host.roomCode}/start") { header("X-Player-ID", seats[0].id) }
        return host.roomCode to seats
    }

    private suspend fun HttpClient.callRaw(code: String, seat: Seat, n: Int): HttpResponse =
        post("/api/rooms/$code/call") {
            header("X-Player-ID", seat.id)
            contentType(ContentType.Application.Json)
            setBody(CallNumberRequest(n))
        }

    private suspend fun HttpClient.call(code: String, seat: Seat, n: Int): RoomSnapshot = callRaw(code, seat, n).body()

    private suspend fun HttpClient.snapshot(code: String): RoomSnapshot = get("/api/rooms/$code").body()

    /** Calls numbers in [order], each by whoever's turn it is. Stops early at FINISHED. */
    private suspend fun HttpClient.play(code: String, seats: List<Seat>, order: List<Int>): RoomSnapshot {
        var snap = snapshot(code)
        for (n in order) {
            val caller = seats.first { it.id == snap.currentTurnPlayerId }
            snap = call(code, caller, n)
            if (snap.status == "FINISHED") break
        }
        return snap
    }

    // ---- required scenarios -------------------------------------------------------------

    @Test
    fun twoPlayersNeedTheSameFinalNumber_onlyTheCurrentPlayerWins() = testApplication {
        application { module() }
        val c = http()
        val (code, seats) = c.startedMatch(2)
        val snap = c.play(code, seats, (1..21).toList()) // call 21 is made by P1 (calls alternate P1, P2, ...)
        assertEquals("FINISHED", snap.status)
        assertEquals(listOf(seats[0].id, seats[1].id), snap.winners)
        assertEquals(snap.winners, c.snapshot(code).winners) // persisted, not just echoed
    }

    @Test
    fun threePlayersNeedTheSameFinalNumber_currentPlayerWinsFirstAndTheOthersContinue() = testApplication {
        application { module() }
        val c = http()
        val (code, seats) = c.startedMatch(3)
        val snap = c.play(code, seats, (1..21).toList()) // call 21 is made by P3
        assertEquals("PLAYING", snap.status)
        // P1 and P2 also have five lines, but snapshots rank only from the persisted ranking.
        assertEquals(listOf(seats[2].id), snap.winners)
        assertEquals(seats[0].id, snap.currentTurnPlayerId)
    }

    @Test
    fun currentPlayerWinsAndIsRemoved_nextTurnGoesToTheNextEligiblePlayer_fourPlayers() = testApplication {
        application { module() }
        val c = http()
        val (code, seats) = c.startedMatch(4)
        var snap = c.play(code, seats, (1..21).toList()) // call 21: (21-1)%4 = 0 -> P1
        assertEquals(listOf(seats[0].id), snap.winners)
        assertEquals(seats[1].id, snap.currentTurnPlayerId) // P1 is out, turn goes to P2

        snap = c.call(code, seats[1], 22) // P2 secures 2nd
        assertEquals(listOf(seats[0].id, seats[1].id), snap.winners)
        assertEquals(seats[2].id, snap.currentTurnPlayerId)

        snap = c.call(code, seats[2], 23) // P3 secures 3rd, P4 is the last one standing
        assertEquals("FINISHED", snap.status)
        assertEquals(seats.map { it.id }, snap.winners)
    }

    @Test
    fun aPlayerWinsAfterAnotherPlayerWasAlreadyEliminated() = testApplication {
        application { module() }
        val c = http()
        val (code, seats) = c.startedMatch(5)
        // P5 leaves before anyone has completed a line (eliminated from the match).
        c.post("/api/rooms/$code/leave") { header("X-Player-ID", seats[4].id) }
        val remaining = seats.take(4)
        val snap = c.play(code, remaining, (1..21).toList())
        assertEquals("PLAYING", snap.status)
        assertEquals(1, snap.winners.size)
        assertFalse(seats[4].id in snap.players.map { it.id })
        val next = c.call(code, remaining.first { it.id == snap.currentTurnPlayerId }, 22)
        assertEquals(2, next.winners.size)
        assertEquals(next.winners.toSet().size, next.winners.size) // nobody twice
    }

    @Test
    fun fivePlayersCompleteTheFifthLineOnTheSameCall_onlyTheCurrentPlayerReceivesThePosition() = testApplication {
        application { module() }
        val c = http()
        val (code, seats) = c.startedMatch(5)
        val snap = c.play(code, seats, (1..21).toList()) // call 21: (21-1)%5 = 0 -> P1
        assertEquals(1, snap.winners.size)
        assertEquals(seats[0].id, snap.winners.first())
        assertTrue(snap.players.all { it.completedLineCount >= 5 }) // all five really have BINGO
        assertEquals("PLAYING", snap.status)
    }

    @Test
    fun lastRemainingPlayerReceivesTheFinalPosition_fivePlayersOneWinPerCall() = testApplication {
        application { module() }
        val c = http()
        val (code, seats) = c.startedMatch(5)
        var snap = c.play(code, seats, (1..21).toList())
        var expectedWinners = 1
        var next = 22
        while (snap.status == "PLAYING") {
            val caller = seats.first { it.id == snap.currentTurnPlayerId }
            snap = c.call(code, caller, next++)
            expectedWinners++
            if (snap.status == "PLAYING") assertEquals(expectedWinners, snap.winners.size) // exactly one new position per call
        }
        assertEquals(seats.map { it.id }, snap.winners) // finishing order == turn order P1..P5
        assertEquals(5, snap.winners.toSet().size)
    }

    @Test
    fun gameReaches25CallsWithoutAnyoneCompletingBingoEarlier_unplacedPlayersAreRankedInTurnOrder() = testApplication {
        application { module() }
        val c = http()
        val (code, seats) = c.startedMatch(5)
        // Leaving 3 diagonal numbers (1, 7, 13) uncalled leaves at most 4 completed lines across 22 calls.
        val uncalled = listOf(1, 7, 13)
        val first22 = (1..25).filter { it !in uncalled }
        val before = c.play(code, seats, first22)
        assertEquals("PLAYING", before.status)
        assertTrue(before.winners.isEmpty())

        // Turn 23: P3 calls 1 -> completes 5 lines and secures 1st place
        var current = c.call(code, seats[2], 1)
        assertEquals(listOf(seats[2].id), current.winners)
        assertEquals(seats[3].id, current.currentTurnPlayerId)

        // Turn 24: P4 calls 7 -> completes 5 lines and secures 2nd place
        current = c.call(code, seats[3], 7)
        assertEquals(listOf(seats[2].id, seats[3].id), current.winners)
        assertEquals(seats[4].id, current.currentTurnPlayerId)

        // Turn 25: P5 makes the 25th call (13) -> reaches 25 calls.
        // P5 secures 3rd place, and remaining unplaced players (P1, P2) are ranked in turn order after P5.
        val last = c.call(code, seats[4], 13)
        assertEquals("FINISHED", last.status)
        assertEquals(25, last.callHistory.size)
        assertEquals(listOf(seats[2], seats[3], seats[4], seats[0], seats[1]).map { it.id }, last.winners)
    }

    @Test
    fun duplicateOrConcurrentRequestsProcessTheTurnOnlyOnce() = testApplication {
        application { module() }
        val c = http()
        val (code, seats) = c.startedMatch(3)

        // Two identical requests for the same turn at the same time.
        val results = coroutineScope {
            listOf(async { c.callRaw(code, seats[0], 7) }, async { c.callRaw(code, seats[0], 7) }).awaitAll()
        }
        assertEquals(1, results.count { it.status == HttpStatusCode.OK })
        assertEquals(1, results.count { it.status != HttpStatusCode.OK })
        assertEquals(listOf(7), c.snapshot(code).callHistory)

        // The same number again by the next player is rejected, and so is a call out of turn.
        assertEquals(HttpStatusCode.BadRequest, c.callRaw(code, seats[1], 7).status)
        assertEquals(HttpStatusCode.Conflict, c.callRaw(code, seats[0], 8).status)
        assertEquals(1, c.snapshot(code).callHistory.size)
    }

    // ---- ranking storage rules ----------------------------------------------------------

    @Test
    fun snapshotRankingComesFromTheStoredRanking_notFromLineCounts() = testApplication {
        application { module() }
        val c = http()
        val (code, seats) = c.startedMatch(3)
        val snap = c.play(code, seats, (1..21).toList())
        // All three have five lines, but only one position has been secured.
        assertEquals(3, snap.players.count { it.completedLineCount >= 5 })
        assertEquals(1, snap.winners.size)
        // Reading it again (fresh query / reconnect) gives the same ranking.
        assertEquals(snap.winners, c.snapshot(code).winners)
    }

    @Test
    fun noPlayerEverAppearsTwiceInTheRanking_twoToFivePlayers() = testApplication {
        application { module() }
        val c = http()
        for (n in 2..5) {
            val (code, seats) = c.startedMatch(n)
            val snap = c.play(code, seats, (1..25).toList())
            assertEquals("n=$n", "FINISHED", snap.status)
            assertEquals("n=$n", n, snap.winners.size)
            assertEquals("n=$n", n, snap.winners.toSet().size)
            assertEquals("n=$n", seats.map { it.id }.toSet(), snap.winners.toSet())
        }
    }
}
