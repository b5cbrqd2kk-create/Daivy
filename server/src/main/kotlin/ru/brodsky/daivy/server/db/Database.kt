package ru.brodsky.daivy.server.db

import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException

/**
 * Простое подключение к PostgreSQL через JDBC.
 * На каждый запрос открывается отдельное соединение — для учебного сервера этого достаточно.
 */
class Database(
    private val url: String,
    private val user: String,
    passwords: List<String>
) {
    private var password: String = passwords.first()

    init {
        Class.forName("org.postgresql.Driver")
        // Пробуем пароли по очереди: в Postgres.app пароль обычно не нужен
        var lastError: SQLException? = null
        for (candidate in passwords) {
            try {
                DriverManager.getConnection(url, user, candidate).close()
                password = candidate
                lastError = null
                break
            } catch (e: SQLException) {
                lastError = e
            }
        }
        lastError?.let { throw it }
    }

    fun <T> use(block: (Connection) -> T): T =
        DriverManager.getConnection(url, user, password).use(block)

    /** Создаёт таблицы (если их ещё нет) из файла schema.sql. */
    fun initSchema() {
        val sql = Database::class.java.getResource("/schema.sql")!!.readText()
        use { connection -> connection.createStatement().use { it.execute(sql) } }
    }
}
