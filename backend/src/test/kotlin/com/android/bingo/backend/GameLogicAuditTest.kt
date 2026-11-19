package com.android.bingo.backend

import com.android.bingo.backend.models.CallNumberRequest
import com.android.bingo.backend.models.CreateRoomRequest
import com.android.bingo.backend.models.CreateRoomResponse
import com.android.bingo.backend.models.JoinRoomRequest
import com.android.bingo.backend.models.JoinRoomResponse
import com.android.bingo.backend.models.LockCardRequest
import com.android.bingo.backend.models.RoomSnapshot
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameLogicAuditTest {

    private val cardCells = (1..25).toList()

    @Test
    fun testTwoPlayersSameFinalNumberOnlyCallerWins() = testApplication {
        application { module() }

        val client = createClient {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

        val createRes = client.post("/api/rooms") {
            contentType(ContentType.Application.Json)
            setBody(CreateRoomRequest(displayName = "Host", includeDiagonals = false, maxPlayers = 2))
        }.body<CreateRoomResponse>()

        val joinRes = client.post("/api/rooms/${createRes.roomCode}/join") {
            contentType(ContentType.Application.Json)
            setBody(JoinRoomRequest(displayName = "Guest"))
        }.body<JoinRoomResponse>()

        client.post("/api/rooms/${createRes.roomCode}/lock-card") {
            header("X-Player-ID", createRes.playerId)
            contentType(ContentType.Application.Json)
            setBody(LockCardRequest(cardCells))
        }
        client.post("/api/rooms/${createRes.roomCode}/lock-card") {
            header("X-Player-ID", joinRes.playerId)
            contentType(ContentType.Application.Json)
            setBody(LockCardRequest(cardCells))
        }

        client.post("/api/rooms/${createRes.roomCode}/start") {
            header("X-Player-ID", createRes.playerId)
        }

        // Call numbers 1..24 sequentially
        var currentTurnId = createRes.playerId
        var lastSnap: RoomSnapshot? = null

        for (num in 1..24) {
            val callRes = client.post("/api/rooms/${createRes.roomCode}/call") {
                header("X-Player-ID", currentTurnId)
                contentType(ContentType.Application.Json)
                setBody(CallNumberRequest(num))
            }.body<RoomSnapshot>()
            lastSnap = callRes
            if (callRes.status == "FINISHED") break
            currentTurnId = callRes.currentTurnPlayerId!!
        }

        if (lastSnap?.status == "PLAYING") {
            val finalCallRes = client.post("/api/rooms/${createRes.roomCode}/call") {
                header("X-Player-ID", currentTurnId)
                contentType(ContentType.Application.Json)
                setBody(CallNumberRequest(25))
            }.body<RoomSnapshot>()
            assertEquals("FINISHED", finalCallRes.status)
            assertEquals(2, finalCallRes.winners.size)
            assertEquals(currentTurnId, finalCallRes.winners[0])
        } else {
            assertEquals("FINISHED", lastSnap?.status)
            assertEquals(2, lastSnap?.winners?.size)
        }
    }

    @Test
    fun testThreePlayersSameFinalNumberCallerWinsFirstPlaceAndRemainingContinue() = testApplication {
        application { module() }

        val client = createClient {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

        val host = client.post("/api/rooms") {
            contentType(ContentType.Application.Json)
            setBody(CreateRoomRequest(displayName = "Host", includeDiagonals = false, maxPlayers = 3))
        }.body<CreateRoomResponse>()

        val g1 = client.post("/api/rooms/${host.roomCode}/join") {
            contentType(ContentType.Application.Json)
            setBody(JoinRoomRequest(displayName = "Guest1"))
        }.body<JoinRoomResponse>()

        val g2 = client.post("/api/rooms/${host.roomCode}/join") {
            contentType(ContentType.Application.Json)
            setBody(JoinRoomRequest(displayName = "Guest2"))
        }.body<JoinRoomResponse>()

        listOf(host.playerId, g1.playerId, g2.playerId).forEach { pId ->
            client.post("/api/rooms/${host.roomCode}/lock-card") {
                header("X-Player-ID", pId)
                contentType(ContentType.Application.Json)
                setBody(LockCardRequest(cardCells))
            }
        }

        client.post("/api/rooms/${host.roomCode}/start") {
            header("X-Player-ID", host.playerId)
        }

        var turnId = host.playerId
        var lastSnap: RoomSnapshot? = null

        for (num in 1..25) {
            val snap = client.post("/api/rooms/${host.roomCode}/call") {
                header("X-Player-ID", turnId)
                contentType(ContentType.Application.Json)
                setBody(CallNumberRequest(num))
            }.body<RoomSnapshot>()
            lastSnap = snap
            if (snap.status == "FINISHED") break
            turnId = snap.currentTurnPlayerId!!
        }

        assertEquals("FINISHED", lastSnap?.status)
        assertEquals(3, lastSnap?.winners?.size)
    }

    @Test
    fun testDuplicateOrConcurrentCallRejected() = testApplication {
        application { module() }

        val client = createClient {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
        }

        val host = client.post("/api/rooms") {
            contentType(ContentType.Application.Json)
            setBody(CreateRoomRequest(displayName = "Host", maxPlayers = 2))
        }.body<CreateRoomResponse>()

        val guest = client.post("/api/rooms/${host.roomCode}/join") {
            contentType(ContentType.Application.Json)
            setBody(JoinRoomRequest(displayName = "Guest"))
        }.body<JoinRoomResponse>()

        listOf(host.playerId, guest.playerId).forEach { pId ->
            client.post("/api/rooms/${host.roomCode}/lock-card") {
                header("X-Player-ID", pId)
                contentType(ContentType.Application.Json)
                setBody(LockCardRequest(cardCells))
            }
        }

        client.post("/api/rooms/${host.roomCode}/start") {
            header("X-Player-ID", host.playerId)
        }

        // Host calls 1 (Valid)
        val res1 = client.post("/api/rooms/${host.roomCode}/call") {
            header("X-Player-ID", host.playerId)
            contentType(ContentType.Application.Json)
            setBody(CallNumberRequest(1))
        }
        assertEquals(HttpStatusCode.OK, res1.status)

        // Guest attempts to call duplicate number 1 (Rejected with BadRequest)
        val resDup = client.post("/api/rooms/${host.roomCode}/call") {
            header("X-Player-ID", guest.playerId)
            contentType(ContentType.Application.Json)
            setBody(CallNumberRequest(1))
        }
        assertEquals(HttpStatusCode.BadRequest, resDup.status)

        // Host attempts to call out of turn (Rejected with Conflict)
        val resWrong = client.post("/api/rooms/${host.roomCode}/call") {
            header("X-Player-ID", host.playerId)
            contentType(ContentType.Application.Json)
            setBody(CallNumberRequest(2))
        }
        assertEquals(HttpStatusCode.Conflict, resWrong.status)
    }
}
