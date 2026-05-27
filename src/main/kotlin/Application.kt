package com.example

import com.example.auth.FirebaseAuth
import com.example.database.DatabaseFactory
import com.example.plugins.configurePlugins
import com.example.routes.authRoutes
import com.example.routes.pollRoutes
import com.example.routes.voteRoutes
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.response.respondText
import io.ktor.server.routing.*

fun main(args: Array<String>) {
    embeddedServer(Netty, port = 8081) {
        module()
    }.start(wait = true)
}

fun Application.module() {
    FirebaseAuth.initialize()
    DatabaseFactory.init()
    configurePlugins()
    routing {
        get("/test") {
            call.respondText("Server is working!")
        }
        authRoutes()
        pollRoutes()
        voteRoutes()
    }
}