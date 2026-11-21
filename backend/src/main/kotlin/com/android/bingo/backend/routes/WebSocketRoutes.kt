package com.android.bingo.backend.routes

import com.android.bingo.backend.models.ErrorPayload
import com.android.bingo.backend.models.WsMessage
import com.android.bingo.backend.service.GameService
import io.ktor.server.routing.Route
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

private val json = Json { ignoreUnknownKeys = true }

// Active WebSocket connections per room code
private val roomSessions = ConcurrentHashMap<String, MutableSet<io.ktor.websocket.DefaultWebSocketSession>>()

fun Route.webSocketRoutes() {
    webSocket("/ws/rooms/{code}") {
        val code = call.parameters["code"]?.uppercase() ?: run {
            this@webSocket.close(io.ktor.websocket.CloseReason(io.ktor.websocket.CloseReason.Codes.CANNOT_ACCEPT, "Missing room code"))
            return@webSocket
        }
        val playerId = call.request.queryParameters["playerId"]

        val sessions = roomSessions.computeIfAbsent(code) { Collections.synchronizedSet(LinkedHashSet()) }
        sessions.add(this)

        try {
            // Send initial snapshot on connect
            val snapshot = GameService.getRoomSnapshot(code)
            val initialMsg = WsMessage(
                type = "SNAPSHOT",
                roomCode = code,
                playerId = playerId,
                payload = json.encodeToString(snapshot)
            )
            send(Frame.Text(json.encodeToString(initialMsg)))

            for (frame in incoming) {
                if (frame is Frame.Text) {
                  try {
                    val text = frame.readText()
                    val msg = json.decodeFromString<WsMessage>(text)

                    when (msg.type) {
                        "PING" -> {
                            send(Frame.Text(json.encodeToString(WsMessage(type = "PONG"))))
                        }
                        "CALL_NUMBER" -> {
                            // A socket without a player id must never be able to play for the current turn.
                            if (playerId == null) throw IllegalStateException("Missing player id.")
                            val callReq = json.decodeFromString<com.android.bingo.backend.models.CallNumberRequest>(msg.payload)
                            val updatedSnapshot = GameService.processCall(code, playerId, callReq.number)
                            broadcastToRoom(code, WsMessage(
                                type = "NUMBER_CALLED",
                                roomCode = code,
                                playerId = playerId,
                                payload = json.encodeToString(updatedSnapshot)
                            ))
                        }
                        "LOCK_CARD" -> {
                            val lockReq = json.decodeFromString<com.android.bingo.backend.models.LockCardRequest>(msg.payload)
                            if (playerId != null) {
                                GameService.lockCard(playerId, lockReq.cardCells)
                                val updatedSnapshot = GameService.getRoomSnapshot(code)
                                broadcastToRoom(code, WsMessage(
                                    type = "PLAYER_PROGRESS_UPDATED",
                                    roomCode = code,
                                    playerId = playerId,
                                    payload = json.encodeToString(updatedSnapshot)
                                ))
                            }
                        }
                    }
                  } catch (e: ClosedReceiveChannelException) {
                    throw e
                  } catch (e: Exception) {
                    send(Frame.Text(json.encodeToString(WsMessage(
                        type = "ERROR",
                        payload = json.encodeToString(ErrorPayload(e.message ?: "Request failed"))
                    ))))
                  }
                }
            }
        } catch (e: ClosedReceiveChannelException) {
            // Client disconnected
        } catch (e: Exception) {
            runCatching {
                send(Frame.Text(json.encodeToString(WsMessage(
                    type = "ERROR",
                    payload = json.encodeToString(ErrorPayload(e.message ?: "Unknown error"))
                ))))
            }
        } finally {
            sessions.remove(this)
            if (sessions.isEmpty()) roomSessions.remove(code, sessions)
        }
    }
}

/** Drops the server-side socket registry of a room that no longer exists. */
fun closeRoomSessions(roomCode: String) {
    roomSessions.remove(roomCode.uppercase())
}

suspend fun broadcastToRoom(roomCode: String, message: WsMessage) {
    val sessions = roomSessions[roomCode.uppercase()] ?: return
    val text = json.encodeToString(message)
    val deadSessions = mutableListOf<io.ktor.websocket.DefaultWebSocketSession>()

    for (session in sessions) {
        try {
            session.send(Frame.Text(text))
        } catch (e: Exception) {
            deadSessions.add(session)
        }
    }
    sessions.removeAll(deadSessions)
}
