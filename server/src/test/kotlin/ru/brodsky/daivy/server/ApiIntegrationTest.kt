package ru.brodsky.daivy.server

import com.google.gson.Gson
import com.google.gson.JsonObject
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import org.junit.Test
import ru.brodsky.daivy.server.routes.ServerDeps
import ru.brodsky.daivy.server.routes.daivyModule
import ru.brodsky.daivy.server.service.AdminService
import ru.brodsky.daivy.server.service.AuthService
import ru.brodsky.daivy.server.service.BeatService
import ru.brodsky.daivy.server.service.PasswordHasher
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Интеграционные тесты: настоящие HTTP-запросы к серверу (база — в памяти). */
class ApiIntegrationTest {
    private val gson = Gson()

    private fun ApplicationTestBuilder.setup(): AuthService {
        val users = InMemoryUserRepository()
        val genres = InMemoryGenreRepository()
        val auth = AuthService(users, PasswordHasher(iterations = 1000))
        auth.ensureAdmin("admin", "admin123")
        application {
            daivyModule(ServerDeps(auth, BeatService(InMemoryBeatRepository(genres), genres), AdminService(users, genres), genres))
        }
        return auth
    }

    private suspend fun ApplicationTestBuilder.postJson(path: String, body: Any, token: String? = null): HttpResponse =
        client.post(path) {
            contentType(ContentType.Application.Json)
            token?.let { bearerAuth(it) }
            setBody(gson.toJson(body))
        }

    private suspend fun HttpResponse.json(): JsonObject = gson.fromJson(bodyAsText(), JsonObject::class.java)

    @Test
    fun fullBeatScenario() = testApplication {
        setup()
        val reg = postJson(
            "/auth/register",
            mapOf("login" to "igor", "password" to "secret1", "displayName" to "Игорь",
                "secretQuestion" to "Жанр?", "secretAnswer" to "трэп")
        )
        assertEquals(HttpStatusCode.Created, reg.status)
        val token = reg.json()["token"].asString

        val pattern = List(6) { "1000000010000000" }.joinToString(";")
        val created = postJson(
            "/beats",
            mapOf("title" to "Бит 1", "genreId" to 1, "bpm" to 140, "swing" to 0,
                "pattern" to pattern, "volumes" to "80,80,80,80,80,80"),
            token
        )
        assertEquals(HttpStatusCode.Created, created.status)

        val list = client.get("/beats") { bearerAuth(token) }
        assertTrue(list.bodyAsText().contains("Бит 1"))
    }

    @Test
    fun requestsWithoutTokenAreRejected() = testApplication {
        setup()
        assertEquals(HttpStatusCode.Unauthorized, client.get("/beats").status)
    }

    @Test
    fun onlyAdminCanSeeUsers() = testApplication {
        setup()
        val userToken = postJson(
            "/auth/register",
            mapOf("login" to "user1", "password" to "secret1", "displayName" to "User",
                "secretQuestion" to "?", "secretAnswer" to "a")
        ).json()["token"].asString
        assertEquals(HttpStatusCode.Forbidden, client.get("/admin/users") { bearerAuth(userToken) }.status)

        val adminToken = postJson("/auth/login", mapOf("login" to "admin", "password" to "admin123")).json()["token"].asString
        assertEquals(HttpStatusCode.OK, client.get("/admin/users") { bearerAuth(adminToken) }.status)
    }

    @Test
    fun invalidBpmReturnsError() = testApplication {
        setup()
        val token = postJson("/auth/login", mapOf("login" to "admin", "password" to "admin123")).json()["token"].asString
        val response = postJson(
            "/beats",
            mapOf("title" to "x", "bpm" to 999, "swing" to 0,
                "pattern" to List(6) { "0".repeat(16) }.joinToString(";"), "volumes" to "1,1,1,1,1,1"),
            token
        )
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue(response.bodyAsText().contains("Темп"))
    }
}
