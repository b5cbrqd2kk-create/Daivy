package ru.brodsky.daivy.domain.repository

import kotlinx.coroutines.flow.StateFlow
import ru.brodsky.daivy.domain.model.Beat
import ru.brodsky.daivy.domain.model.Genre
import ru.brodsky.daivy.domain.model.User

// Интерфейсы слоя данных. ViewModel работают только с ними,
// а реализации (сервер + локальная SQLite) лежат в пакете data.

/** Состояние сессии: вошёл пользователь, гость или никто. */
data class SessionState(val user: User?, val isGuest: Boolean) {
    val isLoggedIn get() = user != null
    val isActive get() = user != null || isGuest
}

interface AuthRepository {
    val session: StateFlow<SessionState>
    suspend fun login(login: String, password: String): User
    suspend fun register(login: String, password: String, displayName: String, question: String, answer: String): User
    suspend fun secretQuestion(login: String): String
    suspend fun resetPassword(login: String, answer: String, newPassword: String)
    suspend fun updateDisplayName(name: String): User
    suspend fun refreshProfile()
    fun continueAsGuest()
    fun logout()
}

interface BeatRepository {
    /** Биты текущего пользователя из локальной базы (обновляются автоматически). */
    val beats: StateFlow<List<Beat>>
    /** true, если последняя попытка связаться с сервером не удалась. */
    val isOffline: StateFlow<Boolean>
    /** Отправляет несинхронизированные изменения и загружает свежие данные с сервера. */
    suspend fun sync()
    suspend fun get(localId: Long): Beat?
    /** Сохраняет бит (новый, если localId == 0) и возвращает его localId. */
    suspend fun save(beat: Beat): Long
    suspend fun delete(localId: Long)
}

interface GenreRepository {
    val genres: StateFlow<List<Genre>>
    suspend fun refresh()
    suspend fun add(name: String)
    suspend fun delete(id: Int)
}

interface AdminRepository {
    suspend fun users(): List<User>
    suspend fun setBlocked(userId: Int, blocked: Boolean): User
    suspend fun setRole(userId: Int, admin: Boolean): User
}
