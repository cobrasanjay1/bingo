package com.android.bingo.backend.routes

import com.android.bingo.backend.models.HealthResponse
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.head

fun Route.healthRoutes() {
    get("/health") {
        call.respond(HealthResponse())
    }
    head("/health") {
        call.respond(HttpStatusCode.OK)
    }
}
