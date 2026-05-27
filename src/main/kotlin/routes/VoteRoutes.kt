package com.example.routes

import com.example.database.DatabaseFactory
import com.example.models.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.voteRoutes() {
    route("/votes") {
        post("/cast") {
            if (!call.isAuthenticated()) {
                call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Не авторизован"))
                return@post
            }

            val userEmail = call.getUserEmailFromToken()
            if (userEmail == null) {
                call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Не авторизован"))
                return@post
            }

            val request = call.receive<VoteRequest>()

            // Check if option exists
            val checkOptionSql = "SELECT * FROM options WHERE id = ${request.optionId}"
            val optionRs = DatabaseFactory.executeQuery(checkOptionSql)
            if (!optionRs.next()) {
                optionRs.close()
                call.respond(HttpStatusCode.BadRequest, VoteResponse(false, "Вариант не найден"))
                return@post
            }
            optionRs.close()

            // Check if already voted
            val checkVoteSql = "SELECT * FROM votes WHERE poll_id = ${request.pollId} AND user_email = '$userEmail'"
            val voteRs = DatabaseFactory.executeQuery(checkVoteSql)
            if (voteRs.next()) {
                voteRs.close()
                call.respond(HttpStatusCode.BadRequest, VoteResponse(false, "Вы уже голосовали"))
                return@post
            }
            voteRs.close()

            // Insert vote
            val insertSql = """
                INSERT INTO votes (poll_id, option_id, user_email) 
                VALUES (${request.pollId}, ${request.optionId}, '$userEmail')
            """
            DatabaseFactory.executeUpdate(insertSql)

            call.respond(VoteResponse(true, "Голос учтён"))
        }

        get("/results/{pollId}") {
            if (!call.isAuthenticated()) {
                call.respond(HttpStatusCode.Unauthorized, AuthResponse(false, "Не авторизован"))
                return@get
            }

            val pollId = call.parameters["pollId"]?.toIntOrNull()
            if (pollId == null) {
                call.respond(HttpStatusCode.BadRequest, AuthResponse(false, "Неверный ID"))
                return@get
            }

            // Get poll title
            val pollSql = "SELECT title FROM polls WHERE id = $pollId"
            val pollRs = DatabaseFactory.executeQuery(pollSql)
            if (!pollRs.next()) {
                pollRs.close()
                call.respond(HttpStatusCode.NotFound, AuthResponse(false, "Голосование не найдено"))
                return@get
            }
            val title = pollRs.getString("title")
            pollRs.close()

            // Get results
            val resultsSql = """
                SELECT o.id, o.text, COUNT(v.id) as votes
                FROM options o
                LEFT JOIN votes v ON v.option_id = o.id
                WHERE o.poll_id = $pollId
                GROUP BY o.id, o.text
            """
            val rs = DatabaseFactory.executeQuery(resultsSql)
            val options = mutableListOf<OptionResultResponse>()
            var totalVotes = 0

            while (rs.next()) {
                val votes = rs.getInt("votes")
                totalVotes += votes
                options.add(
                    OptionResultResponse(
                        optionId = rs.getInt("id"),
                        text = rs.getString("text"),
                        votes = votes,
                        percentage = 0.0
                    )
                )
            }
            rs.close()

            // Calculate percentages
            val optionsWithPercentage = options.map { option ->
                option.copy(percentage = if (totalVotes > 0) (option.votes.toDouble() / totalVotes * 100) else 0.0)
            }

            val response = PollResultResponse(
                pollId = pollId,
                title = title,
                totalVotes = totalVotes,
                options = optionsWithPercentage
            )
            call.respond(response)
        }

        get("/has-voted/{pollId}") {
            if (!call.isAuthenticated()) {
                call.respond(false)
                return@get
            }

            val userEmail = call.getUserEmailFromToken()
            if (userEmail == null) {
                call.respond(false)
                return@get
            }

            val pollId = call.parameters["pollId"]?.toIntOrNull()
            if (pollId == null) {
                call.respond(false)
                return@get
            }

            val sql = "SELECT * FROM votes WHERE poll_id = $pollId AND user_email = '$userEmail'"
            val rs = DatabaseFactory.executeQuery(sql)
            val hasVoted = rs.next()
            rs.close()

            call.respond(hasVoted)
        }
    }
}