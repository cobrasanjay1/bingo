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
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Flow-level regression tests: joining, who wins (ranking order), turn hand-over,
 * rematch, and leaving mid-game. Every player uses the same card 1..25 (row-major)
 * with diagonals off, so five lines are completed exactly on call 21
 * (rows 1-4 by call 20, column 1 with number 21) for everybody at once.
 */
class GameFlowTest {

    private val card = (1..25).toList()

    private class Seat(val id: String, val name: String)

    private fun ApplicationTestBuilder.http(): HttpClient = createClient {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    }

    private suspend fun HttpClient.createRoom(max: Int = 5): Pair<String, Seat> {
        val res = post("/api/rooms") {
            contentType(ContentType.Application.Json)
            setBody(CreateRoomRequest(displayName = "Host", includeDiagonals = false, maxPlayers = max))
        }.body<CreateRoomResponse>()
        return res.roomCode to Seat(res.playerId, "Host")
    }

    private suspend fun HttpClient.join(code: String, name: String): Seat {
        val res = post("/api/rooms/$code/join") {
            contentType(ContentType.Application.Json)
            setBody(JoinRoomRequest(name))
        }.body<JoinRoomResponse>()
        return Seat(res.playerId, name)
    }

    private suspend fun HttpClient.lock(code: String, seat: Seat) {
        post("/api/rooms/$code/lock-card") {
            header("X-Player-ID", seat.id)
            contentType(ContentType.Application.Json)
            setBody(LockCardRequest(card))
        }
    }

    private suspend fun HttpClient.start(code: String, host: Seat): RoomSnapshot =
        post("/api/rooms/$code/start") { header("X-Player-ID", host.id) }.body()

    private suspend fun HttpClient.call(code: String, seat: Seat, n: Int): RoomSnapshot =
        post("/api/rooms/$code/call") {
            header("X-Player-ID", seat.id)
            contentType(ContentType.Application.Json)
            setBody(CallNumberRequest(n))
        }.body()

    private suspend fun HttpClient.snapshot(code: String): RoomSnapshot = get("/api/rooms/$code").body()

    /**
     * Calls numbers in order up to [upTo], continuing after the numbers already called (so it can be used
     * repeatedly on the same match), always letting whoever's turn it is call. Returns the last snapshot.
     */
    private suspend fun HttpClient.play(code: String, seats: List<Seat>, upTo: Int): RoomSnapshot {
        var snap = snapshot(code)
        for (n in (snap.callHistory.size + 1)..upTo) {
            val caller = seats.first { it.id == snap.currentTurnPlayerId }
            snap = call(code, caller, n)
            if (snap.status == "FINISHED") break
        }
        return snap
    }

    @Test
    fun sharedFinishRanksTheCallerFirstNotTheEarliestJoiner() = testApplication {
        application { module() }
        val client = http()
        val (code, host) = client.createRoom()
        val g1 = client.join(code, "G1")
        val g2 = client.join(code, "G2")
        listOf(host, g1, g2).forEach { client.lock(code, it) }
        client.start(code, host)

        // Call 21 is made by the third seat (turn order host, g1, g2, host, ...).
        val afterCall21 = client.play(code, listOf(host, g1, g2), 21)
        assertEquals("PLAYING", afterCall21.status) // ranking mode: others still play for places
        assertEquals(host.id, afterCall21.currentTurnPlayerId) // turn wraps to the next unfinished seat

        val last = client.call(code, host, 22)
        assertEquals("FINISHED", last.status)
        assertEquals(listOf(g2.id, host.id, g1.id), last.winners) // g2 made the finishing call
    }

    @Test
    fun samePlayerNameTwiceCreatesTwoDifferentPlayers() = testApplication {
        application { module() }
        val client = http()
        val (code, _) = client.createRoom()
        val a = client.join(code, "Player")
        val b = client.join(code, "Player")
        assertNotEquals(a.id, b.id)
        val names = client.snapshot(code).players.map { it.displayName }
        assertEquals(3, names.size)
        assertEquals(names.size, names.map { it.lowercase() }.toSet().size)
    }

    @Test
    fun rematchReopensRoomAndDropsPlayersWhoDidNotConfirm() = testApplication {
        application { module() }
        val client = http()
        val (code, host) = client.createRoom()
        val g1 = client.join(code, "G1")
        val g2 = client.join(code, "G2")
        listOf(host, g1, g2).forEach { client.lock(code, it) }
        client.start(code, host)
        assertEquals("FINISHED", client.play(code, listOf(host, g1, g2), 22).status)

        // Cards cannot change after the game, only through the rematch.
        val locked = client.post("/api/rooms/$code/lock-card") {
            header("X-Player-ID", g1.id)
            contentType(ContentType.Application.Json)
            setBody(LockCardRequest(card))
        }
        assertEquals(HttpStatusCode.Conflict, locked.status)

        val reopened: RoomSnapshot = client.post("/api/rooms/$code/rematch") { header("X-Player-ID", host.id) }.body()
        assertEquals("LOBBY", reopened.status)
        assertTrue(reopened.callHistory.isEmpty())
        assertTrue(reopened.winners.isEmpty())
        assertEquals(3, reopened.players.size)
        assertTrue(reopened.players.none { it.cardLocked })

        client.post("/api/rooms/$code/rematch") { header("X-Player-ID", g1.id) }
        client.lock(code, host)
        client.lock(code, g1)
        // g2 never confirmed.
        val started = client.start(code, host)
        assertEquals("PLAYING", started.status)
        assertEquals(setOf(host.id, g1.id), started.players.map { it.id }.toSet())
    }

    @Test
    fun leavingDuringAMatchHandsOverTheTurnAndEndsItWhenOneIsLeft() = testApplication {
        application { module() }
        val client = http()
        val (code, host) = client.createRoom()
        val g1 = client.join(code, "G1")
        val g2 = client.join(code, "G2")
        listOf(host, g1, g2).forEach { client.lock(code, it) }
        val started = client.start(code, host)
        assertEquals(host.id, started.currentTurnPlayerId)

        // Host leaves on their own turn: the turn moves on immediately and host duty migrates.
        client.post("/api/rooms/$code/leave") { header("X-Player-ID", host.id) }
        val afterHostLeft = client.snapshot(code)
        assertEquals("PLAYING", afterHostLeft.status)
        assertEquals(g1.id, afterHostLeft.currentTurnPlayerId)
        assertEquals(g1.id, afterHostLeft.hostPlayerId)

        // Only one opponent left: the match ends right away.
        client.post("/api/rooms/$code/leave") { header("X-Player-ID", g2.id) }
        val finished = client.snapshot(code)
        assertEquals("FINISHED", finished.status)
        assertEquals(listOf(g1.id), finished.winners)
    }

    @Test
    fun hostClosingTheRoomRemovesItAndOnlyTheHostMayDoIt() = testApplication {
        application { module() }
        val client = http()
        val (code, host) = client.createRoom()
        val guest = client.join(code, "G1")

        // A guest cannot close the room.
        val denied = client.post("/api/rooms/$code/close") { header("X-Player-ID", guest.id) }
        assertEquals(HttpStatusCode.Conflict, denied.status)
        assertEquals("LOBBY", client.snapshot(code).status)

        val closed = client.post("/api/rooms/$code/close") { header("X-Player-ID", host.id) }
        assertEquals(HttpStatusCode.OK, closed.status)

        // The room is really gone: it cannot be read or joined any more.
        assertTrue(client.get("/api/rooms/$code").status != HttpStatusCode.OK)
        val rejoin = client.post("/api/rooms/$code/join") {
            contentType(ContentType.Application.Json)
            setBody(JoinRoomRequest("G2"))
        }
        assertTrue(rejoin.status != HttpStatusCode.OK)

        // Closing again (retry) is harmless.
        val again = client.post("/api/rooms/$code/close") { header("X-Player-ID", host.id) }
        assertEquals(HttpStatusCode.OK, again.status)
    }

    @Test
    fun theLastPlayerLeavingDeletesTheRoom() = testApplication {
        application { module() }
        val client = http()
        val (code, host) = client.createRoom()
        val guest = client.join(code, "G1")

        client.post("/api/rooms/$code/leave") { header("X-Player-ID", guest.id) }
        val afterGuest = client.snapshot(code)
        assertEquals(1, afterGuest.players.size)

        client.post("/api/rooms/$code/leave") { header("X-Player-ID", host.id) }
        assertTrue(client.get("/api/rooms/$code").status != HttpStatusCode.OK)
    }

    @Test
    fun cardsStayPrivateWhilePlayingAndAreRevealedToEveryoneWhenTheMatchEnds() = testApplication {
        application { module() }
        val client = http()
        val (code, host) = client.createRoom()
        val g1 = client.join(code, "G1")
        val g2 = client.join(code, "G2")
        listOf(host, g1, g2).forEach { client.lock(code, it) }
        client.start(code, host)

        val running = client.snapshot(code)
        assertTrue(running.players.all { it.card == null })

        val mid = client.play(code, listOf(host, g1, g2), 5)
        assertEquals("PLAYING", mid.status)
        assertTrue(mid.players.all { it.card == null })

        val finished = client.play(code, listOf(host, g1, g2), 22)
        assertEquals("FINISHED", finished.status)
        assertEquals(3, finished.players.size)
        assertTrue(finished.players.all { it.card == card })
        // the call order is part of the same snapshot, so the comparison can be replayed on any card
        assertEquals((1..22).toList(), finished.callHistory)

        // a rematch hides the cards again
        client.post("/api/rooms/$code/rematch") { header("X-Player-ID", host.id) }
        assertTrue(client.snapshot(code).players.all { it.card == null })
    }
}
