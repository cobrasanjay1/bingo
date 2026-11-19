package com.android.bingo.backend

import com.android.bingo.backend.models.CallNumberRequest
import com.android.bingo.backend.models.CreateRoomRequest
import com.android.bingo.backend.models.CreateRoomResponse
import com.android.bingo.backend.models.HealthResponse
import com.android.bingo.backend.models.JoinRoomRequest
import com.android.bingo.backend.models.JoinRoomResponse
import com.android.bingo.backend.models.LockCardRequest
import com.android.bingo.backend.models.RoomSnapshot
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.testApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackendTest {

    @Test
    fun testHealthEndpoint() = testApplication {
        application { module() }

        val client = createClient {
            install(ContentNegotiation) { json() }
        }

        val response = client.get("/health")
        assertEquals(HttpStatusCode.OK, response.status)

        val body = response.body<HealthResponse>()
        assertEquals("UP", body.status)
        assertEquals("Bingo Backend", body.service)
    }

    @Test
    fun testFullMultiplayerGameFlow() = testApplication {
        application { module() }

        val client = createClient {
            install(ContentNegotiation) { json() }
        }

        // 1. Host creates room
        val createRes = client.post("/api/rooms") {
            contentType(ContentType.Application.Json)
            setBody(CreateRoomRequest(displayName = "HostPlayer"))
        }
        assertEquals(HttpStatusCode.Created, createRes.status)
        val hostData = createRes.body<CreateRoomResponse>()

        // 2. Guest joins room
        val joinRes = client.post("/api/rooms/${hostData.roomCode}/join") {
            contentType(ContentType.Application.Json)
            setBody(JoinRoomRequest(displayName = "GuestPlayer"))
        }
        assertEquals(HttpStatusCode.OK, joinRes.status)
        val guestData = joinRes.body<JoinRoomResponse>()

        // 3. Both lock cards
        val sequentialCells = (1..25).toList()
        val lock1 = client.post("/api/rooms/${hostData.roomCode}/lock-card") {
            header("X-Player-ID", hostData.playerId)
            contentType(ContentType.Application.Json)
            setBody(LockCardRequest(cardCells = sequentialCells))
        }
        assertEquals(HttpStatusCode.OK, lock1.status)

        val lock2 = client.post("/api/rooms/${hostData.roomCode}/lock-card") {
            header("X-Player-ID", guestData.playerId)
            contentType(ContentType.Application.Json)
            setBody(LockCardRequest(cardCells = sequentialCells))
        }
        assertEquals(HttpStatusCode.OK, lock2.status)

        // 4. Host starts game
        val startRes = client.post("/api/rooms/${hostData.roomCode}/start") {
            header("X-Player-ID", hostData.playerId)
        }
        assertEquals(HttpStatusCode.OK, startRes.status)
        val startedSnap = startRes.body<RoomSnapshot>()
        assertEquals("PLAYING", startedSnap.status)
        assertEquals(hostData.playerId, startedSnap.currentTurnPlayerId)

        // 5. Host calls number 1
        val call1Res = client.post("/api/rooms/${hostData.roomCode}/call") {
            header("X-Player-ID", hostData.playerId)
            contentType(ContentType.Application.Json)
            setBody(CallNumberRequest(number = 1))
        }
        assertEquals(HttpStatusCode.OK, call1Res.status)
        val call1Snap = call1Res.body<RoomSnapshot>()
        assertEquals(1, call1Snap.callHistory.size)
        assertEquals(guestData.playerId, call1Snap.currentTurnPlayerId) // Turn advanced to Guest!

        // 6. Calling duplicate number is rejected
        val dupCallRes = client.post("/api/rooms/${hostData.roomCode}/call") {
            header("X-Player-ID", guestData.playerId)
            contentType(ContentType.Application.Json)
            setBody(CallNumberRequest(number = 1))
        }
        assertEquals(HttpStatusCode.BadRequest, dupCallRes.status)

        // 7. Calling out of turn is rejected
        val wrongTurnRes = client.post("/api/rooms/${hostData.roomCode}/call") {
            header("X-Player-ID", hostData.playerId) // It's guest's turn!
            contentType(ContentType.Application.Json)
            setBody(CallNumberRequest(number = 2))
        }
        assertEquals(HttpStatusCode.Conflict, wrongTurnRes.status)
    }
}
