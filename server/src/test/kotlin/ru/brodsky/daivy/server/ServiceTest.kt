package ru.brodsky.daivy.server

import org.junit.Test
import ru.brodsky.daivy.server.model.ApiException
import ru.brodsky.daivy.server.model.BeatRequest
import ru.brodsky.daivy.server.model.RegisterRequest
import ru.brodsky.daivy.server.service.AuthService
import ru.brodsky.daivy.server.service.BeatService
import ru.brodsky.daivy.server.service.PasswordHasher
import ru.brodsky.daivy.server.service.Validation
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Модульные тесты бизнес-логики сервера. */
class ServiceTest {
    private val hasher = PasswordHasher(iterations = 1000)
    private val pattern = List(6) { "1000100010001000" }.joinToString(";")

    private fun register(auth: AuthService, login: String = "igor") = auth.register(
        RegisterRequest(login, "secret1", "Игорь", "Любимый жанр?", "Трэп")
    )

    @Test
    fun hashIsNotPlainPasswordAndVerifies() {
        val salt = hasher.newSalt()
        val hash = hasher.hash("secret1", salt)
        assertNotEquals("secret1", hash)
        assertTrue(hasher.verify("secret1", salt, hash))
    }

    @Test
    fun registerAndLogin() {
        val auth = AuthService(InMemoryUserRepository(), hasher)
        register(auth)
        val (token, user) = auth.login("igor", "secret1")
        assertEquals("igor", user.login)
        assertEquals(user.id, auth.authenticate(token).id)
    }

    @Test
    fun wrongPasswordIsRejected() {
        val auth = AuthService(InMemoryUserRepository(), hasher)
        register(auth)
        val e = assertFailsWith<ApiException> { auth.login("igor", "wrong12") }
        assertEquals(401, e.status)
    }

    @Test
    fun duplicateLoginIsRejected() {
        val auth = AuthService(InMemoryUserRepository(), hasher)
        register(auth)
        assertEquals(409, assertFailsWith<ApiException> { register(auth, "IGOR") }.status)
    }

    @Test
    fun resetPasswordWithSecretAnswer() {
        val auth = AuthService(InMemoryUserRepository(), hasher)
        register(auth)
        assertFailsWith<ApiException> { auth.resetPassword("igor", "Хаус", "newpass1") }
        auth.resetPassword("igor", "  трэп ", "newpass1") // ответ без учёта регистра и пробелов
        auth.login("igor", "newpass1")
    }

    @Test
    fun weakPasswordIsRejected() {
        assertFailsWith<ApiException> { Validation.password("abc") }
        assertFailsWith<ApiException> { Validation.password("abcdefgh") }
        assertEquals("abc123", Validation.password("abc123"))
    }

    @Test
    fun patternValidation() {
        Validation.pattern(pattern)
        assertFailsWith<ApiException> { Validation.pattern("1010") }
        assertFailsWith<ApiException> { Validation.pattern(List(6) { "2000100010001000" }.joinToString(";")) }
    }

    @Test
    fun userCannotSeeForeignBeat() {
        val users = InMemoryUserRepository()
        val genres = InMemoryGenreRepository()
        val auth = AuthService(users, hasher)
        val beats = BeatService(InMemoryBeatRepository(genres), genres)
        val (_, igor) = register(auth, "igor")
        val (_, other) = register(auth, "other")
        val beat = beats.create(igor, BeatRequest("Ночной трэп", 1, 140, 10, pattern, "80,80,80,80,80,80"))
        assertEquals("Трэп", beat.genreName)
        assertEquals(403, assertFailsWith<ApiException> { beats.get(other, beat.id) }.status)
        assertEquals(0, beats.list(other).size)
    }
}
