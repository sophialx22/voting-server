package com.example.routes

import com.example.database.DatabaseFactory
import com.example.models.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.pollRoutes() {
    route("/polls") {
        get {
            if (!call.isAuthenticated()) {
                call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Не авторизован"))
                return@get
            }

            val sql = """
                SELECT p.*, 
                    o.id as option_id, o.text as option_text,
                    (SELECT COUNT(*) FROM votes v WHERE v.option_id = o.id) as votes_count
                FROM polls p
                LEFT JOIN options o ON o.poll_id = p.id
                ORDER BY p.id, o.id
            """

            val rs = DatabaseFactory.executeQuery(sql)
            val pollsMap = mutableMapOf<Int, PollResponse>()

            while (rs.next()) {
                val pollId = rs.getInt("id")
                val poll = pollsMap.getOrPut(pollId) {
                    PollResponse(
                        id = pollId,
                        title = rs.getString("title"),
                        description = rs.getString("description"),
                        createdAt = rs.getTimestamp("created_at")?.time ?: 0,
                        createdBy = rs.getString("created_by"),
                        isActive = rs.getBoolean("is_active"),
                        options = mutableListOf()
                    )
                }

                val optionId = rs.getInt("option_id")
                if (optionId != 0) {
                    (poll.options as MutableList).add(
                        OptionResponse(
                            id = optionId,
                            text = rs.getString("option_text"),
                            votesCount = rs.getInt("votes_count")
                        )
                    )
                }
            }
            rs.close()

            call.respond(pollsMap.values.toList())
        }

        get("/my") {
            if (!call.isAuthenticated()) {
                call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Не авторизован"))
                return@get
            }

            val userEmail = call.getUserEmailFromToken()
            if (userEmail == null) {
                call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Не авторизован"))
                return@get
            }

            val sql = """
                SELECT p.*, o.id as option_id, o.text as option_text
                FROM polls p
                LEFT JOIN options o ON o.poll_id = p.id
                WHERE p.created_by = '$userEmail'
                ORDER BY p.id, o.id
            """

            val rs = DatabaseFactory.executeQuery(sql)
            val pollsMap = mutableMapOf<Int, PollResponse>()

            while (rs.next()) {
                val pollId = rs.getInt("id")
                val poll = pollsMap.getOrPut(pollId) {
                    PollResponse(
                        id = pollId,
                        title = rs.getString("title"),
                        description = rs.getString("description"),
                        createdAt = rs.getTimestamp("created_at")?.time ?: 0,
                        createdBy = rs.getString("created_by"),
                        isActive = rs.getBoolean("is_active"),
                        options = mutableListOf()
                    )
                }

                val optionId = rs.getInt("option_id")
                if (optionId != 0) {
                    (poll.options as MutableList).add(
                        OptionResponse(
                            id = optionId,
                            text = rs.getString("option_text"),
                            votesCount = 0
                        )
                    )
                }
            }
            rs.close()

            call.respond(pollsMap.values.toList())
        }

        get("/{id}") {
            if (!call.isAuthenticated()) {
                call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Не авторизован"))
                return@get
            }

            val id = call.parameters["id"]?.toIntOrNull()
            if (id == null) {
                call.respond(HttpStatusCode.BadRequest, AuthResponse(false, "Неверный ID"))
                return@get
            }

            val sql = """
                SELECT p.*, 
                    o.id as option_id, o.text as option_text,
                    (SELECT COUNT(*) FROM votes v WHERE v.option_id = o.id) as votes_count
                FROM polls p
                LEFT JOIN options o ON o.poll_id = p.id
                WHERE p.id = $id
                ORDER BY o.id
            """

            val rs = DatabaseFactory.executeQuery(sql)
            var poll: PollResponse? = null
            val options = mutableListOf<OptionResponse>()

            while (rs.next()) {
                if (poll == null) {
                    poll = PollResponse(
                        id = rs.getInt("id"),
                        title = rs.getString("title"),
                        description = rs.getString("description"),
                        createdAt = rs.getTimestamp("created_at")?.time ?: 0,
                        createdBy = rs.getString("created_by"),
                        isActive = rs.getBoolean("is_active"),
                        options = options
                    )
                }

                val optionId = rs.getInt("option_id")
                if (optionId != 0) {
                    options.add(
                        OptionResponse(
                            id = optionId,
                            text = rs.getString("option_text"),
                            votesCount = rs.getInt("votes_count")
                        )
                    )
                }
            }
            rs.close()

            if (poll == null) {
                call.respond(HttpStatusCode.NotFound, AuthResponse(false, "Голосование не найдено"))
                return@get
            }

            call.respond(poll)
        }

        post("/create") {
            if (!call.isAuthenticated()) {
                call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Не авторизован"))
                return@post
            }

            val userEmail = call.getUserEmailFromToken()
            if (userEmail == null) {
                call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Не авторизован"))
                return@post
            }

            val request = call.receive<CreatePollRequest>()

            if (request.title.isBlank()) {
                call.respond(HttpStatusCode.BadRequest, AuthResponse(false, "Название не может быть пустым"))
                return@post
            }

            if (request.options.size < 2) {
                call.respond(HttpStatusCode.BadRequest, AuthResponse(false, "Нужно минимум 2 варианта ответа"))
                return@post
            }

            // Insert poll
            val insertPollSql = """
                INSERT INTO polls (title, description, created_by) 
                VALUES ('${request.title.replace("'", "''")}', '${request.description.replace("'", "''")}', '$userEmail')
            """
            DatabaseFactory.executeUpdate(insertPollSql)

            // Get last inserted id
            val getIdSql = "SELECT MAX(id) as id FROM polls WHERE created_by = '$userEmail'"
            val rs = DatabaseFactory.executeQuery(getIdSql)
            rs.next()
            val pollId = rs.getInt("id")
            rs.close()

            // Insert options
            request.options.forEach { optionText ->
                val insertOptionSql = """
                    INSERT INTO options (poll_id, text) 
                    VALUES ($pollId, '${optionText.replace("'", "''")}')
                """
                DatabaseFactory.executeUpdate(insertOptionSql)
            }

            // Получаем созданное голосование с вариантами ответов
            val pollSql = """
                SELECT p.*, 
                    o.id as option_id, o.text as option_text,
                    (SELECT COUNT(*) FROM votes v WHERE v.option_id = o.id) as votes_count
                FROM polls p
                LEFT JOIN options o ON o.poll_id = p.id
                WHERE p.id = $pollId
            """
            val pollRs = DatabaseFactory.executeQuery(pollSql)

            var titleResp = ""
            var descriptionResp = ""
            var createdAtResp: Long = 0
            var createdByResp = ""
            var isActiveResp = false
            val optionsList = mutableListOf<OptionResponse>()

            while (pollRs.next()) {
                if (titleResp.isEmpty()) {
                    titleResp = pollRs.getString("title")
                    descriptionResp = pollRs.getString("description")
                    createdAtResp = pollRs.getTimestamp("created_at")?.time ?: 0
                    createdByResp = pollRs.getString("created_by")
                    isActiveResp = pollRs.getBoolean("is_active")
                }
                val optionId = pollRs.getInt("option_id")
                if (optionId != 0) {
                    optionsList.add(
                        OptionResponse(
                            id = optionId,
                            text = pollRs.getString("option_text"),
                            votesCount = pollRs.getInt("votes_count")
                        )
                    )
                }
            }
            pollRs.close()

            val pollResponse = PollResponse(
                id = pollId,
                title = titleResp,
                description = descriptionResp,
                createdAt = createdAtResp,
                createdBy = createdByResp,
                isActive = isActiveResp,
                options = optionsList
            )

            call.respond(pollResponse)
        }

        // ✅ НОВЫЙ ЭНДПОИНТ ДЛЯ ОБНОВЛЕНИЯ ГОЛОСОВАНИЯ
        put("/{id}") {
            if (!call.isAuthenticated()) {
                call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Не авторизован"))
                return@put
            }

            val userEmail = call.getUserEmailFromToken()
            if (userEmail == null) {
                call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Не авторизован"))
                return@put
            }

            val id = call.parameters["id"]?.toIntOrNull()
            if (id == null) {
                call.respond(HttpStatusCode.BadRequest, AuthResponse(false, "Неверный ID"))
                return@put
            }

            val request = call.receive<CreatePollRequest>()

            if (request.title.isBlank()) {
                call.respond(HttpStatusCode.BadRequest, AuthResponse(false, "Название не может быть пустым"))
                return@put
            }

            if (request.options.size < 2) {
                call.respond(HttpStatusCode.BadRequest, AuthResponse(false, "Нужно минимум 2 варианта ответа"))
                return@put
            }

            // Проверяем, что пользователь является владельцем
            val checkSql = "SELECT created_by FROM polls WHERE id = $id"
            val checkRs = DatabaseFactory.executeQuery(checkSql)
            if (!checkRs.next()) {
                checkRs.close()
                call.respond(HttpStatusCode.NotFound, AuthResponse(false, "Голосование не найдено"))
                return@put
            }
            val createdBy = checkRs.getString("created_by")
            checkRs.close()

            if (createdBy != userEmail) {
                call.respond(HttpStatusCode.Forbidden, AuthResponse(false, "Нет прав для редактирования"))
                return@put
            }

            // Обновляем голосование
            val updatePollSql = """
                UPDATE polls SET title = '${request.title.replace("'", "''")}', 
                                 description = '${request.description.replace("'", "''")}'
                WHERE id = $id
            """
            DatabaseFactory.executeUpdate(updatePollSql)

            // Удаляем старые варианты
            DatabaseFactory.executeUpdate("DELETE FROM options WHERE poll_id = $id")

            // Вставляем новые варианты
            request.options.forEach { optionText ->
                val insertOptionSql = """
                    INSERT INTO options (poll_id, text) 
                    VALUES ($id, '${optionText.replace("'", "''")}')
                """
                DatabaseFactory.executeUpdate(insertOptionSql)
            }

            // Возвращаем обновлённое голосование
            val pollSql = """
                SELECT p.*, 
                    o.id as option_id, o.text as option_text,
                    (SELECT COUNT(*) FROM votes v WHERE v.option_id = o.id) as votes_count
                FROM polls p
                LEFT JOIN options o ON o.poll_id = p.id
                WHERE p.id = $id
            """
            val pollRs = DatabaseFactory.executeQuery(pollSql)

            var titleResp = ""
            var descriptionResp = ""
            var createdAtResp: Long = 0
            var createdByResp = ""
            var isActiveResp = false
            val optionsList = mutableListOf<OptionResponse>()

            while (pollRs.next()) {
                if (titleResp.isEmpty()) {
                    titleResp = pollRs.getString("title")
                    descriptionResp = pollRs.getString("description")
                    createdAtResp = pollRs.getTimestamp("created_at")?.time ?: 0
                    createdByResp = pollRs.getString("created_by")
                    isActiveResp = pollRs.getBoolean("is_active")
                }
                val optionId = pollRs.getInt("option_id")
                if (optionId != 0) {
                    optionsList.add(
                        OptionResponse(
                            id = optionId,
                            text = pollRs.getString("option_text"),
                            votesCount = pollRs.getInt("votes_count")
                        )
                    )
                }
            }
            pollRs.close()

            val pollResponse = PollResponse(
                id = id,
                title = titleResp,
                description = descriptionResp,
                createdAt = createdAtResp,
                createdBy = createdByResp,
                isActive = isActiveResp,
                options = optionsList
            )

            call.respond(pollResponse)
        }

        delete("/{id}") {
            if (!call.isAuthenticated()) {
                call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Не авторизован"))
                return@delete
            }

            val userEmail = call.getUserEmailFromToken()
            if (userEmail == null) {
                call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Не авторизован"))
                return@delete
            }

            val id = call.parameters["id"]?.toIntOrNull()
            if (id == null) {
                call.respond(HttpStatusCode.BadRequest, AuthResponse(false, "Неверный ID"))
                return@delete
            }

            // Check ownership
            val checkSql = "SELECT created_by FROM polls WHERE id = $id"
            val rs = DatabaseFactory.executeQuery(checkSql)
            if (!rs.next()) {
                rs.close()
                call.respond(HttpStatusCode.NotFound, AuthResponse(false, "Голосование не найдено"))
                return@delete
            }

            val createdBy = rs.getString("created_by")
            rs.close()

            if (createdBy != userEmail) {
                call.respond(HttpStatusCode.Forbidden, AuthResponse(false, "Нет прав для удаления"))
                return@delete
            }

            // Delete poll (cascade will delete options and votes)
            val deleteSql = "DELETE FROM polls WHERE id = $id"
            DatabaseFactory.executeUpdate(deleteSql)

            call.respond(AuthResponse(true, "Голосование удалено"))
        }
    }
}