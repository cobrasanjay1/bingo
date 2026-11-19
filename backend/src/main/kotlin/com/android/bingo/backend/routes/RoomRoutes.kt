package com.android.bingo.backend.routes

import com.android.bingo.backend.models.CallNumberRequest
import com.android.bingo.backend.models.CreateRoomRequest
import com.android.bingo.backend.models.CreateRoomResponse
import com.android.bingo.backend.models.JoinRoomRequest
import com.android.bingo.backend.models.JoinRoomResponse
import com.android.bingo.backend.models.LockCardRequest
import com.android.bingo.backend.service.GameService
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.roomRoutes() {
    route("/api/rooms") {
        // Create Room
        post {
            val req = call.receive<CreateRoomRequest>()
            val (roomCode, hostPlayerId) = GameService.createRoom(
                hostName = req.displayName,
                includeDiagonals = req.includeDiagonals,
                tieMode = req.tieMode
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
            call.respond(HttpStatusCode.OK, mapOf("status" to "LOCKED"))
        }

        // Start Game (Host only)
        post("/{code}/start") {
            val code = call.parameters["code"] ?: return@post call.respond(HttpStatusCode.BadRequest, "Missing room code")
            val hostPlayerId = call.request.headers["X-Player-ID"] ?: return@post call.respond(HttpStatusCode.Unauthorized, "Missing X-Player-ID header")
            GameService.startGame(code, hostPlayerId)
            val snapshot = GameService.getRoomSnapshot(code)
            call.respond(HttpStatusCode.OK, snapshot)
        }

        // Call Number
        post("/{code}/call") {
            val code = call.parameters["code"] ?: return@post call.respond(HttpStatusCode.BadRequest, "Missing room code")
            val playerId = call.request.headers["X-Player-ID"] ?: return@post call.respond(HttpStatusCode.Unauthorized, "Missing X-Player-ID header")
            val req = call.receive<CallNumberRequest>()
            val snapshot = GameService.processCall(code, playerId, req.number)
            call.respond(HttpStatusCode.OK, snapshot)
        }
    }
}
