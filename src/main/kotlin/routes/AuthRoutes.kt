package com.example.routes

import com.example.auth.FirebaseAuth
import com.example.database.DatabaseFactory
import com.example.models.AuthResponse
import com.example.models.LoginRequest
import com.example.models.RegisterRequest
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import at.favre.lib.crypto.bcrypt.BCrypt
import java.util.UUID

private val userTokens = mutableMapOf<String, String>()

fun Route.authRoutes() {
    route("/auth") {
        // Обычная регистрация (логин/пароль) — можно удалить, если не нужна
        post("/register") {
            val request = call.receive<RegisterRequest>()

            if (request.email.isBlank() || request.password.isBlank()) {
                call.respond(HttpStatusCode.BadRequest, AuthResponse(false, "Email и пароль не могут быть пустыми"))
                return@post
            }

            if (request.password.length < 6) {
                call.respond(HttpStatusCode.BadRequest, AuthResponse(false, "Пароль должен содержать минимум 6 символов"))
                return@post
            }

            val checkSql = "SELECT * FROM users WHERE email = '${request.email}'"
            val rs = DatabaseFactory.executeQuery(checkSql)
            if (rs.next()) {
                rs.close()
                call.respond(HttpStatusCode.BadRequest, AuthResponse(false, "Пользователь с таким email уже существует"))
                return@post
            }
            rs.close()

            val passwordHash = BCrypt.withDefaults().hashToString(12, request.password.toCharArray())

            val insertSql = "INSERT INTO users (email, password_hash) VALUES ('${request.email}', '$passwordHash')"
            DatabaseFactory.executeUpdate(insertSql)

            val token = UUID.randomUUID().toString()
            userTokens[request.email] = token

            call.respond(AuthResponse(true, "Регистрация успешна", token))
        }

        // Обычный вход (логин/пароль) — можно удалить, если не нужен
        post("/login") {
            val request = call.receive<LoginRequest>()

            val sql = "SELECT * FROM users WHERE email = '${request.email}'"
            val rs = DatabaseFactory.executeQuery(sql)

            if (!rs.next()) {
                rs.close()
                call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Неверный email или пароль"))
                return@post
            }

            val passwordHash = rs.getString("password_hash")
            rs.close()

            val verified = BCrypt.verifyer().verify(request.password.toCharArray(), passwordHash).verified

            if (!verified) {
                call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Неверный email или пароль"))
                return@post
            }

            val token = userTokens[request.email] ?: UUID.randomUUID().toString()
            userTokens[request.email] = token

            call.respond(AuthResponse(true, "Вход выполнен успешно", token))
        }

        // ✅ НОВЫЙ ЭНДПОИНТ: вход через Firebase (email/пароль)
        post("/firebase") {
            try {
                val request = call.receive<Map<String, String>>()
                val idToken = request["idToken"]

                if (idToken.isNullOrBlank()) {
                    call.respond(HttpStatusCode.BadRequest, AuthResponse(false, "Отсутствует ID токен"))
                    return@post
                }

                // Проверяем токен через Firebase Admin SDK
                val email = FirebaseAuth.verifyIdToken(idToken)

                if (email == null) {
                    call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Неверный токен"))
                    return@post
                }

                // Проверяем, существует ли пользователь в БД
                val checkSql = "SELECT * FROM users WHERE email = '$email'"
                val rs = DatabaseFactory.executeQuery(checkSql)

                if (!rs.next()) {
                    rs.close()
                    // Создаём пользователя (пароль не нужен, Firebase управляет им)
                    val dummyPassword = BCrypt.withDefaults().hashToString(12, UUID.randomUUID().toString().toCharArray())
                    val insertSql = "INSERT INTO users (email, password_hash) VALUES ('$email', '$dummyPassword')"
                    DatabaseFactory.executeUpdate(insertSql)
                    println("✅ Создан новый пользователь через Firebase: $email")
                } else {
                    rs.close()
                }

                val token = userTokens[email] ?: UUID.randomUUID().toString()
                userTokens[email] = token

                call.respond(AuthResponse(true, "Вход через Firebase выполнен успешно", token))
            } catch (e: Exception) {
                println("❌ Ошибка Firebase входа: ${e.message}")
                e.printStackTrace()
                call.respond(HttpStatusCode.InternalServerError, AuthResponse(false, "Ошибка сервера: ${e.message}"))
            }
        }

        post("/logout") {
            val token = call.request.headers["Authorization"]?.removePrefix("Bearer ")
            if (token != null) {
                userTokens.entries.removeAll { it.value == token }
            }
            call.respond(AuthResponse(true, "Выход выполнен"))
        }
    }
}

fun ApplicationCall.isAuthenticated(): Boolean {
    val token = request.headers["Authorization"]?.removePrefix("Bearer ")
    return token != null && userTokens.containsValue(token)
}

fun ApplicationCall.getUserEmailFromToken(): String? {
    val token = request.headers["Authorization"]?.removePrefix("Bearer ")
    return userTokens.entries.find { it.value == token }?.key
}