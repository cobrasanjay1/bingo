package com.android.bingo.backend.routes

import com.android.bingo.backend.models.CallNumberRequest
import com.android.bingo.backend.models.CreateRoomRequest
import com.android.bingo.backend.models.CreateRoomResponse
import com.android.bingo.backend.models.JoinRoomRequest
import com.android.bingo.backend.models.JoinRoomResponse
import com.android.bingo.backend.models.LockCardRequest
import com.android.bingo.backend.models.RoomSnapshot
import com.android.bingo.backend.models.WsMessage
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.android.bingo.backend.service.GameService
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

private val wsJson = Json { ignoreUnknownKeys = true }

fun snapshotMessage(type: String, code: String, playerId: String?, snapshot: RoomSnapshot) = WsMessage(
    type = type,
    roomCode = code.uppercase(),
    playerId = playerId,
    payload = wsJson.encodeToString(snapshot)
)

suspend fun broadcastSnapshot(code: String, type: String, playerId: String?) {
    val snapshot = GameService.getRoomSnapshot(code)
    broadcastToRoom(code, snapshotMessage(type, code, playerId, snapshot))
}

fun Route.roomRoutes() {
    route("/api/rooms") {
        // Create Room
        post {
            val req = call.receive<CreateRoomRequest>()
            val (roomCode, hostPlayerId) = GameService.createRoom(
                hostName = req.displayName,
                includeDiagonals = req.includeDiagonals,
                tieMode = req.tieMode,
                maxPlayers = req.maxPlayers,
                turnSeconds = req.turnSeconds
            )
            call.respond(
                HttpStatusCode.Created,
                CreateRoomResponse(
                    roomCode = roomCode,
                    playerId = hostPlayerId,
                    sessionToken = hostPlayerId
                )
            )
        }

        // Join Room
        post("/{code}/join") {
            val code = call.parameters["code"] ?: return@post call.respond(HttpStatusCode.BadRequest, "Missing room code")
            val req = call.receive<JoinRoomRequest>()
            val playerId = GameService.joinRoom(code, req.displayName)
            broadcastSnapshot(code, "SNAPSHOT", playerId)
            call.respond(
                HttpStatusCode.OK,
                JoinRoomResponse(
                    roomCode = code.uppercase(),
                    playerId = playerId,
                    sessionToken = playerId
                )
            )
        }

        // Get Room Snapshot
        get("/{code}") {
            val code = call.parameters["code"] ?: return@get call.respond(HttpStatusCode.BadRequest, "Missing room code")
            val snapshot = GameService.getRoomSnapshot(code)
            call.respond(HttpStatusCode.OK, snapshot)
        }

        // Lock Card
        post("/{code}/lock-card") {
            val playerId = call.request.headers["X-Player-ID"] ?: return@post call.respond(HttpStatusCode.Unauthorized, "Missing X-Player-ID header")
            val req = call.receive<LockCardRequest>()
            GameService.lockCard(playerId, req.cardCells)
            call.parameters["code"]?.let { broadcastSnapshot(it, "PLAYER_PROGRESS_UPDATED", playerId) }
            call.respond(HttpStatusCode.OK, mapOf("status" to "LOCKED"))
        }

        // Start Game (Host only)
        post("/{code}/start") {
            val code = call.parameters["code"] ?: return@post call.respond(HttpStatusCode.BadRequest, "Missing room code")
            val hostPlayerId = call.request.headers["X-Player-ID"] ?: return@post call.respond(HttpStatusCode.Unauthorized, "Missing X-Player-ID header")
            GameService.startGame(code, hostPlayerId)
            val snapshot = GameService.getRoomSnapshot(code)
            broadcastToRoom(code, snapshotMessage("GAME_STARTED", code, hostPlayerId, snapshot))
            call.respond(HttpStatusCode.OK, snapshot)
        }

        // Call Number
        post("/{code}/call") {
            val code = call.parameters["code"] ?: return@post call.respond(HttpStatusCode.BadRequest, "Missing room code")
            val playerId = call.request.headers["X-Player-ID"] ?: return@post call.respond(HttpStatusCode.Unauthorized, "Missing X-Player-ID header")
            val req = call.receive<CallNumberRequest>()
            val snapshot = GameService.processCall(code, playerId, req.number)
            broadcastToRoom(
                code,
                snapshotMessage(if (snapshot.status == "FINISHED") "GAME_FINISHED" else "NUMBER_CALLED", code, playerId, snapshot)
            )
            call.respond(HttpStatusCode.OK, snapshot)
        }

        // Play again (rematch): reopen a finished room and confirm this player's seat
        post("/{code}/rematch") {
            val code = call.parameters["code"] ?: return@post call.respond(HttpStatusCode.BadRequest, "Missing room code")
            val playerId = call.request.headers["X-Player-ID"] ?: return@post call.respond(HttpStatusCode.Unauthorized, "Missing X-Player-ID header")
            val snapshot = GameService.rematch(code, playerId)
            broadcastToRoom(code, snapshotMessage("SNAPSHOT", code, playerId, snapshot))
            call.respond(HttpStatusCode.OK, snapshot)
        }

        // Close Room (host only): removes the room and tells everyone still connected
        post("/{code}/close") {
            val code = call.parameters["code"] ?: return@post call.respond(HttpStatusCode.BadRequest, "Missing room code")
            val playerId = call.request.headers["X-Player-ID"] ?: return@post call.respond(HttpStatusCode.Unauthorized, "Missing X-Player-ID header")
            GameService.closeRoom(code, playerId)
            broadcastToRoom(code, WsMessage(type = "ROOM_CLOSED", roomCode = code.uppercase(), playerId = playerId, payload = ""))
            closeRoomSessions(code)
            call.respond(HttpStatusCode.OK, mapOf("status" to "CLOSED"))
        }

        // Leave Room
        post("/{code}/leave") {
            val code = call.parameters["code"] ?: return@post call.respond(HttpStatusCode.BadRequest, "Missing room code")
            val playerId = call.request.headers["X-Player-ID"]
            if (playerId != null) {
                val snapshot = GameService.leaveRoom(code, playerId)
                if (snapshot != null) {
                    broadcastToRoom(code, snapshotMessage("SNAPSHOT", code, playerId, snapshot))
                }
            }
            call.respond(HttpStatusCode.OK, mapOf("status" to "LEFT"))
        }
    }
}
