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
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class BingoApiClient(
    baseUrl: String = "https://bingo-q0ln.onrender.com"
) {
    var serverUrl: String = baseUrl.trimEnd('/')

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(json)
        }
        install(WebSockets)
    }

    suspend fun createRoom(
        displayName: String,
        includeDiagonals: Boolean = true,
        tieMode: String = "ALLOW_CO_WINNERS"
    ): Result<CreateRoomResponse> = runCatching {
        val res = client.post("$serverUrl/api/rooms") {
            contentType(ContentType.Application.Json)
            setBody(CreateRoomRequest(displayName, includeDiagonals, tieMode))
        }
        if (!res.status.isSuccess()) {
            error("Server Error (${res.status}): Please check your Server URL.")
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
            error("Server Error (${res.status}): Room not found or unable to join.")
        }
        res.body()
    }

    suspend fun getRoomSnapshot(roomCode: String): Result<RoomSnapshot> = runCatching {
        val res = client.get("$serverUrl/api/rooms/${roomCode.uppercase()}")
        if (!res.status.isSuccess()) {
            error("Server Error (${res.status}): Failed to fetch room.")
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
            error("Server Error (${res.status}): Failed to lock card.")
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
            error("Server Error (${res.status}): Failed to start game.")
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
            error("Server Error (${res.status}): Failed to call number.")
        }
        res.body()
    }

    fun connectWebSocket(
        scope: CoroutineScope,
        roomCode: String,
        playerId: String,
        onMessage: (WsMessage) -> Unit
    ): Job {
        val wsProtocol = if (serverUrl.startsWith("https")) "wss" else "ws"
        val cleanHost = serverUrl.removePrefix("https://").removePrefix("http://")
        val wsUrl = "$wsProtocol://$cleanHost/ws/rooms/${roomCode.uppercase()}?playerId=$playerId"

        return scope.launch(Dispatchers.IO) {
            try {
                val session = client.webSocketSession(wsUrl)
                for (frame in session.incoming) {
                    if (frame is Frame.Text) {
                        val text = frame.readText()
                        val msg = json.decodeFromString<WsMessage>(text)
                        onMessage(msg)
                    }
                }
            } catch (e: ClosedReceiveChannelException) {
                // Connection closed normally
            } catch (e: Exception) {
                // Error handling
            }
        }
    }
}
