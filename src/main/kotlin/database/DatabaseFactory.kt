package com.example.database
import java.sql.Connection
import java.sql.DriverManager

object DatabaseFactory {
    private var connection: Connection? = null
    private const val URL = "jdbc:postgresql://localhost:5432/voting_db"
    private const val USER = "postgres"
    private const val PASSWORD = "MyPass123"

    fun init() {
        try {
            Class.forName("org.postgresql.Driver")
            connection = DriverManager.getConnection(URL, USER, PASSWORD)
            createTables()
            println("PostgreSQL подключен успешно!")
        } catch (e: Exception) {
            println("Ошибка подключения к PostgreSQL: ${e.message}")
            e.printStackTrace()
        }
    }

    private fun createTables() {
        val statements = listOf(
            """
            CREATE TABLE IF NOT EXISTS users (
                id SERIAL PRIMARY KEY,
                email VARCHAR(255) UNIQUE NOT NULL,
                password_hash VARCHAR(255) NOT NULL
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS polls (
                id SERIAL PRIMARY KEY,
                title VARCHAR(255) NOT NULL,
                description TEXT,
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                created_by VARCHAR(255) NOT NULL,
                is_active BOOLEAN DEFAULT TRUE
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS options (
                id SERIAL PRIMARY KEY,
                poll_id INT NOT NULL,
                text VARCHAR(255) NOT NULL,
                FOREIGN KEY (poll_id) REFERENCES polls(id) ON DELETE CASCADE
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS votes (
                id SERIAL PRIMARY KEY,
                poll_id INT NOT NULL,
                option_id INT NOT NULL,
                user_email VARCHAR(255) NOT NULL,
                voted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                FOREIGN KEY (poll_id) REFERENCES polls(id) ON DELETE CASCADE,
                FOREIGN KEY (option_id) REFERENCES options(id) ON DELETE CASCADE,
                CONSTRAINT unique_vote UNIQUE (poll_id, user_email)
            )
            """
        )

        connection?.let { conn ->
            statements.forEach { sql ->
                conn.createStatement().execute(sql)
            }
            println("Таблицы созданы/проверены")
        }
    }

    fun getConnection(): Connection {
        return connection ?: throw Exception("Database not initialized")
    }
    fun executeUpdate(sql: String): Int {
        return getConnection().createStatement().executeUpdate(sql)
    }
    fun executeQuery(sql: String): java.sql.ResultSet {
        return getConnection().createStatement().executeQuery(sql)
    }
}