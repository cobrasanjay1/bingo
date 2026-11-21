package com.android.bingo.network

import com.android.bingo.backend.models.CallNumberRequest
import com.android.bingo.backend.models.CreateRoomRequest
import com.android.bingo.backend.models.CreateRoomResponse
import com.android.bingo.backend.models.JoinRoomRequest
import com.android.bingo.backend.models.JoinRoomResponse
import com.android.bingo.backend.models.LockCardRequest
import com.android.bingo.backend.models.RoomSnapshot
import com.android.bingo.backend.models.WsMessage
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class BingoApiClient(
    baseUrl: String = "https://bingo-q0ln.onrender.com"
) {
    var serverUrl: String = baseUrl.trimEnd('/')

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private var activeWsSession: DefaultClientWebSocketSession? = null

    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(json)
        }
        install(WebSockets) {
            pingInterval = 10_000
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 60_000
            connectTimeoutMillis = 20_000
            socketTimeoutMillis = 60_000
        }
    }

    private suspend fun HttpResponse.fail(fallback: String): Nothing {
        val serverMessage = runCatching {
            json.parseToJsonElement(bodyAsText()).jsonObject["error"]?.jsonPrimitive?.content
        }.getOrNull()
        error(serverMessage ?: "$fallback (HTTP ${status.value})")
    }

    suspend fun createRoom(
        displayName: String,
        includeDiagonals: Boolean = true,
        maxPlayers: Int = 5,
        turnSeconds: Int = 30
    ): Result<CreateRoomResponse> = runCatching {
        val res = client.post("$serverUrl/api/rooms") {
            contentType(ContentType.Application.Json)
            setBody(CreateRoomRequest(displayName = displayName, includeDiagonals = includeDiagonals, maxPlayers = maxPlayers, turnSeconds = turnSeconds))
        }
        if (!res.status.isSuccess()) {
            res.fail("Please check your Server URL.")
        }
        res.body()
    }

    suspend fun joinRoom(
        roomCode: String,
        displayName: String
    ): Result<JoinRoomResponse> = runCatching {
        val res = client.post("$serverUrl/api/rooms/${roomCode.uppercase()}/join") {
            contentType(ContentType.Application.Json)
            setBody(JoinRoomRequest(displayName))
        }
        if (!res.status.isSuccess()) {
            res.fail("Room not found or unable to join.")
        }
        res.body()
    }

    suspend fun getRoomSnapshot(roomCode: String): Result<RoomSnapshot> = runCatching {
        val res = client.get("$serverUrl/api/rooms/${roomCode.uppercase()}")
        if (!res.status.isSuccess()) {
            res.fail("Failed to fetch room.")
        }
        res.body()
    }

    suspend fun lockCard(
        roomCode: String,
        playerId: String,
        cardCells: List<Int>
    ): Result<Unit> = runCatching {
        val res = client.post("$serverUrl/api/rooms/${roomCode.uppercase()}/lock-card") {
            header("X-Player-ID", playerId)
            contentType(ContentType.Application.Json)
            setBody(LockCardRequest(cardCells))
        }
        if (!res.status.isSuccess()) {
            res.fail("Failed to lock card.")
        }
    }

    suspend fun startGame(
        roomCode: String,
        hostPlayerId: String
    ): Result<RoomSnapshot> = runCatching {
        val res = client.post("$serverUrl/api/rooms/${roomCode.uppercase()}/start") {
            header("X-Player-ID", hostPlayerId)
        }
        if (!res.status.isSuccess()) {
            res.fail("Failed to start game.")
        }
        res.body()
    }

    suspend fun callNumber(
        roomCode: String,
        playerId: String,
        number: Int
    ): Result<RoomSnapshot> = runCatching {
        val res = client.post("$serverUrl/api/rooms/${roomCode.uppercase()}/call") {
            header("X-Player-ID", playerId)
            contentType(ContentType.Application.Json)
            setBody(CallNumberRequest(number))
        }
        if (!res.status.isSuccess()) {
            res.fail("Failed to call number.")
        }
        res.body()
    }

    suspend fun sendWebSocketMessage(message: WsMessage): Boolean {
        val session = activeWsSession ?: return false
        return runCatching {
            session.send(Frame.Text(json.encodeToString(message)))
            true
        }.getOrDefault(false)
    }

    suspend fun rematch(roomCode: String, playerId: String): Result<RoomSnapshot> = runCatching {
        val res = client.post("$serverUrl/api/rooms/${roomCode.uppercase()}/rematch") {
            header("X-Player-ID", playerId)
        }
        if (!res.status.isSuccess()) res.fail("Could not start a rematch.")
        res.body()
    }

    /** Host only: deletes the room on the server and disconnects everyone. */
    suspend fun closeRoom(roomCode: String, playerId: String): Result<Unit> = runCatching {
        if (roomCode.isBlank() || playerId.isBlank()) return@runCatching
        val res = client.post("$serverUrl/api/rooms/${roomCode.uppercase()}/close") {
            header("X-Player-ID", playerId)
        }
        if (!res.status.isSuccess()) res.fail("Could not close the room.")
    }

    suspend fun leaveRoom(
        roomCode: String,
        playerId: String
    ): Result<Unit> = runCatching {
        if (roomCode.isBlank() || playerId.isBlank()) return@runCatching
        client.post("$serverUrl/api/rooms/${roomCode.uppercase()}/leave") {
            header("X-Player-ID", playerId)
        }
    }

    /** Connects and keeps reconnecting (with back-off) until the returned Job is cancelled. */
    fun connectWebSocket(
        scope: CoroutineScope,
        roomCode: String,
        playerId: String,
        onConnection: (Boolean) -> Unit = {},
        onMessage: (WsMessage) -> Unit
    ): Job {
        val wsProtocol = if (serverUrl.startsWith("https")) "wss" else "ws"
        val cleanHost = serverUrl.removePrefix("https://").removePrefix("http://")
        val wsUrl = "$wsProtocol://$cleanHost/ws/rooms/${roomCode.uppercase()}?playerId=$playerId"

        return scope.launch(Dispatchers.IO) {
            var attempt = 0
            while (isActive) {
                try {
                    client.webSocket(wsUrl) {
                        activeWsSession = this
                        attempt = 0
                        onConnection(true)
                        try {
                            for (frame in incoming) {
                                if (frame is Frame.Text) {
                                    runCatching { json.decodeFromString<WsMessage>(frame.readText()) }
                                        .onSuccess(onMessage)
                                }
                            }
                        } finally {
                            activeWsSession = null
                        }
                    }
                } catch (e: CancellationException) {
                    activeWsSession = null
                    throw e
                } catch (e: Exception) {
                    activeWsSession = null
                    // fall through to reconnect
                }
                onConnection(false)
                delay(minOf(1000L shl attempt.coerceAtMost(4), 10_000L))
                attempt++
            }
        }
    }
}
