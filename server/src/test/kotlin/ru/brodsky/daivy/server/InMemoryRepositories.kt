package ru.brodsky.daivy.server

import ru.brodsky.daivy.server.db.BeatRepository
import ru.brodsky.daivy.server.db.GenreRepository
import ru.brodsky.daivy.server.db.UserRepository
import ru.brodsky.daivy.server.model.BeatInput
import ru.brodsky.daivy.server.model.BeatRecord
import ru.brodsky.daivy.server.model.GenreRecord
import ru.brodsky.daivy.server.model.Role
import ru.brodsky.daivy.server.model.UserRecord

// Реализации репозиториев в памяти — подменяют PostgreSQL в тестах.

class InMemoryUserRepository : UserRepository {
    private val users = mutableMapOf<Int, UserRecord>()
    private val sessions = mutableMapOf<String, Int>()
    private var nextId = 1

    override fun findById(id: Int) = users[id]
    override fun findByLogin(login: String) = users.values.firstOrNull { it.login.equals(login, ignoreCase = true) }
    override fun create(
        login: String, displayName: String, passwordHash: String, salt: String,
        role: Role, secretQuestion: String, secretAnswerHash: String
    ): UserRecord {
        val user = UserRecord(nextId++, login, displayName, passwordHash, salt, role, secretQuestion, secretAnswerHash, false, 0)
        users[user.id] = user
        return user
    }
    override fun updatePassword(id: Int, passwordHash: String, salt: String, secretAnswerHash: String) {
        users[id] = users.getValue(id).copy(passwordHash = passwordHash, salt = salt, secretAnswerHash = secretAnswerHash)
    }
    override fun updateDisplayName(id: Int, displayName: String) {
        users[id] = users.getValue(id).copy(displayName = displayName)
    }
    override fun setBlocked(id: Int, blocked: Boolean) {
        users[id] = users.getValue(id).copy(isBlocked = blocked)
    }
    override fun setRole(id: Int, role: Role) {
        users[id] = users.getValue(id).copy(role = role)
    }
    override fun findAll() = users.values.sortedBy { it.id }
    override fun createSession(userId: Int, token: String) { sessions[token] = userId }
    override fun findBySessionToken(token: String) = sessions[token]?.let { users[it] }
    override fun deleteSessionsOf(userId: Int) { sessions.values.removeAll { it == userId } }
}

class InMemoryGenreRepository : GenreRepository {
    private val genres = mutableMapOf(1 to GenreRecord(1, "Трэп"), 2 to GenreRecord(2, "Хаус"))
    private var nextId = 3
    override fun findAll() = genres.values.sortedBy { it.name }
    override fun findById(id: Int) = genres[id]
    override fun findByName(name: String) = genres.values.firstOrNull { it.name.equals(name, ignoreCase = true) }
    override fun create(name: String) = GenreRecord(nextId++, name).also { genres[it.id] = it }
    override fun delete(id: Int) = genres.remove(id) != null
}

class InMemoryBeatRepository(private val genres: GenreRepository) : BeatRepository {
    private val beats = mutableMapOf<Int, BeatRecord>()
    private var nextId = 1
    override fun findByUser(userId: Int) = beats.values.filter { it.userId == userId }
    override fun findById(id: Int) = beats[id]
    override fun create(userId: Int, input: BeatInput): BeatRecord {
        val b = BeatRecord(
            nextId++, userId, input.genreId, input.genreId?.let { genres.findById(it)?.name },
            input.title, input.bpm, input.swing, input.pattern, input.volumes, 1, 1
        )
        beats[b.id] = b
        return b
    }
    override fun update(id: Int, input: BeatInput): BeatRecord {
        val b = beats.getValue(id).copy(
            title = input.title, genreId = input.genreId, bpm = input.bpm, swing = input.swing,
            pattern = input.pattern, volumes = input.volumes, updatedAt = 2
        )
        beats[id] = b
        return b
    }
    override fun delete(id: Int) = beats.remove(id) != null
}
