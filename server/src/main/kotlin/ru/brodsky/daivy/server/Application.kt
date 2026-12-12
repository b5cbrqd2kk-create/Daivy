package ru.brodsky.daivy.server

import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import ru.brodsky.daivy.server.db.Database
import ru.brodsky.daivy.server.db.PgBeatRepository
import ru.brodsky.daivy.server.db.PgGenreRepository
import ru.brodsky.daivy.server.db.PgUserRepository
import ru.brodsky.daivy.server.routes.ServerDeps
import ru.brodsky.daivy.server.routes.daivyModule
import ru.brodsky.daivy.server.service.AdminService
import ru.brodsky.daivy.server.service.AuthService
import ru.brodsky.daivy.server.service.BeatService

private fun env(name: String, default: String) = System.getenv(name)?.takeIf { it.isNotBlank() } ?: default

/**
 * Точка входа сервера Daivy.
 * Параметры подключения можно переопределить переменными окружения DB_URL, DB_USER, DB_PASSWORD, PORT.
 */
fun main() {
    val db = Database(
        url = env("DB_URL", "jdbc:postgresql://localhost:5433/daivy"),
        user = env("DB_USER", System.getProperty("user.name")),
        passwords = listOfNotNull(System.getenv("DB_PASSWORD"), "", "1926").distinct()
    )
    db.initSchema()

    val users = PgUserRepository(db)
    val genres = PgGenreRepository(db)
    val beats = PgBeatRepository(db)
    val auth = AuthService(users)
    auth.ensureAdmin(login = "admin", password = "admin123")
    DemoData.seed(auth, users, genres, beats)

    val deps = ServerDeps(
        auth = auth,
        beats = BeatService(beats, genres),
        admin = AdminService(users, genres),
        genres = genres
    )

    val port = env("PORT", "8080").toInt()
    println("Daivy server: http://localhost:$port (эмулятор: http://10.0.2.2:$port)")
    embeddedServer(Netty, port = port, host = "0.0.0.0") { daivyModule(deps) }.start(wait = true)
}
