package ru.brodsky.daivy.server.db

import ru.brodsky.daivy.server.model.BeatInput
import ru.brodsky.daivy.server.model.BeatRecord
import ru.brodsky.daivy.server.model.GenreRecord
import ru.brodsky.daivy.server.model.Role
import ru.brodsky.daivy.server.model.UserRecord

// Интерфейсы доступа к данным. Сервисы зависят только от них,
// поэтому в тестах вместо PostgreSQL подставляются реализации в памяти.

interface UserRepository {
    fun findById(id: Int): UserRecord?
    fun findByLogin(login: String): UserRecord?
    fun create(
        login: String, displayName: String, passwordHash: String, salt: String,
        role: Role, secretQuestion: String, secretAnswerHash: String
    ): UserRecord
    fun updatePassword(id: Int, passwordHash: String, salt: String, secretAnswerHash: String)
    fun updateDisplayName(id: Int, displayName: String)
    fun setBlocked(id: Int, blocked: Boolean)
    fun setRole(id: Int, role: Role)
    fun findAll(): List<UserRecord>

    fun createSession(userId: Int, token: String)
    fun findBySessionToken(token: String): UserRecord?
    fun deleteSessionsOf(userId: Int)
}

interface GenreRepository {
    fun findAll(): List<GenreRecord>
    fun findById(id: Int): GenreRecord?
    fun findByName(name: String): GenreRecord?
    fun create(name: String): GenreRecord
    fun delete(id: Int): Boolean
}

interface BeatRepository {
    fun findByUser(userId: Int): List<BeatRecord>
    fun findById(id: Int): BeatRecord?
    fun create(userId: Int, input: BeatInput): BeatRecord
    fun update(id: Int, input: BeatInput): BeatRecord
    fun delete(id: Int): Boolean
}
