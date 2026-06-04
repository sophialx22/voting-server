package com.example.routes
import com.example.auth.FirebaseAuth
import com.example.database.DatabaseFactory
import com.example.models.AuthResponse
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
        post("/firebase") {
            try {
                val request = call.receive<Map<String, String>>()
                val idToken = request["idToken"]

                if (idToken.isNullOrBlank()) {
                    call.respond(HttpStatusCode.BadRequest, AuthResponse(false, "Отсутствует ID токен"))
                    return@post
                }

                val email = FirebaseAuth.verifyIdToken(idToken)

                if (email == null) {
                    call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Неверный токен"))
                    return@post
                }

                val checkSql = "SELECT * FROM users WHERE email = '$email'"
                val rs = DatabaseFactory.executeQuery(checkSql)
                if (!rs.next()) {
                    rs.close()
                    val dummyPassword = BCrypt.withDefaults().hashToString(12, UUID.randomUUID().toString().toCharArray())
                    val insertSql = "INSERT INTO users (email, password_hash) VALUES ('$email', '$dummyPassword')"
                    DatabaseFactory.executeUpdate(insertSql)
                    println("Создан новый пользователь через Firebase: $email")
                } else {
                    rs.close()
                }
                val token = userTokens[email] ?: UUID.randomUUID().toString()
                userTokens[email] = token

                call.respond(AuthResponse(true, "Вход через Firebase выполнен успешно", token))
            } catch (e: Exception) {
                println("Ошибка Firebase входа: ${e.message}")
                e.printStackTrace()
                call.respond(HttpStatusCode.InternalServerError, AuthResponse(false, "Ошибка сервера: ${e.message}"))
            }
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