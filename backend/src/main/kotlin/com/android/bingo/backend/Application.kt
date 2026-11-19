package com.android.bingo.backend

import com.android.bingo.backend.db.DatabaseFactory
import com.android.bingo.backend.routes.healthRoutes
import com.android.bingo.backend.routes.roomRoutes
import com.android.bingo.backend.routes.webSocketRoutes
import com.android.bingo.backend.routes.broadcastToRoom
import com.android.bingo.backend.routes.snapshotMessage
import com.android.bingo.backend.service.GameService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import kotlinx.serialization.json.Json
import java.time.Duration

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    embeddedServer(Netty, port = port, host = "0.0.0.0", module = Application::module)
        .start(wait = true)
}

fun Application.module() {
    DatabaseFactory.init()

    install(ContentNegotiation) {
        json(Json {
            prettyPrint = true
            isLenient = true
            ignoreUnknownKeys = true
        })
    }

    install(WebSockets) {
        pingPeriodMillis = 15000L
        timeoutMillis = 15000L
        maxFrameSize = Long.MAX_VALUE
        masking = false
    }

    install(CORS) {
        allowMethod(HttpMethod.Options)
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Head)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Delete)
        allowHeader(HttpHeaders.ContentType)
        allowHeader(HttpHeaders.Authorization)
        allowHeader("X-Player-ID")
        anyHost()
    }

    install(StatusPages) {
        exception<IllegalArgumentException> { call, cause ->
            call.respond(HttpStatusCode.BadRequest, mapOf("error" to (cause.message ?: "Invalid request")))
        }
        exception<IllegalStateException> { call, cause ->
            call.respond(HttpStatusCode.Conflict, mapOf("error" to (cause.message ?: "Conflict")))
        }
        exception<Throwable> { call, cause ->
            call.respond(HttpStatusCode.InternalServerError, mapOf("error" to (cause.message ?: "Internal server error")))
        }
    }

    // Server-side turn timer: auto-plays a random number when a player runs out of time.
    launch {
        while (true) {
            delay(1000)
            runCatching {
                GameService.expireTurns().forEach { snap ->
                    broadcastToRoom(
                        snap.roomCode,
                        snapshotMessage(if (snap.status == "FINISHED") "GAME_FINISHED" else "NUMBER_CALLED", snap.roomCode, null, snap)
                    )
                }
            }
        }
    }

    routing {
        healthRoutes()
        roomRoutes()
        webSocketRoutes()
    }
}
