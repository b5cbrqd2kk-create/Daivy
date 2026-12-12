package ru.brodsky.daivy.server.service

import ru.brodsky.daivy.server.db.BeatRepository
import ru.brodsky.daivy.server.db.GenreRepository
import ru.brodsky.daivy.server.db.UserRepository
import ru.brodsky.daivy.server.model.ApiException
import ru.brodsky.daivy.server.model.BeatInput
import ru.brodsky.daivy.server.model.BeatRecord
import ru.brodsky.daivy.server.model.BeatRequest
import ru.brodsky.daivy.server.model.GenreRecord
import ru.brodsky.daivy.server.model.RegisterRequest
import ru.brodsky.daivy.server.model.Role
import ru.brodsky.daivy.server.model.UserRecord

/** Регистрация, вход, восстановление пароля и проверка токена. */
class AuthService(
    private val users: UserRepository,
    private val hasher: PasswordHasher = PasswordHasher()
) {
    fun register(request: RegisterRequest): Pair<String, UserRecord> {
        val login = Validation.login(request.login)
        val password = Validation.password(request.password)
        val name = Validation.displayName(request.displayName)
        val question = Validation.notBlank(request.secretQuestion, "Контрольный вопрос")
        val answer = Validation.notBlank(request.secretAnswer, "Ответ")
        if (users.findByLogin(login) != null) throw ApiException(409, "Логин уже занят")

        val salt = hasher.newSalt()
        val user = users.create(
            login = login,
            displayName = name,
            passwordHash = hasher.hash(password, salt),
            salt = salt,
            role = Role.USER,
            secretQuestion = question,
            secretAnswerHash = hasher.hash(normalizeAnswer(answer), salt)
        )
        return openSession(user) to user
    }

    fun login(login: String?, password: String?): Pair<String, UserRecord> {
        val user = users.findByLogin(login?.trim().orEmpty())
        if (user == null || !hasher.verify(password.orEmpty(), user.salt, user.passwordHash)) {
            throw ApiException(401, "Неверный логин или пароль")
        }
        if (user.isBlocked) throw ApiException(403, "Аккаунт заблокирован администратором")
        return openSession(user) to user
    }

    fun secretQuestion(login: String?): String =
        users.findByLogin(login?.trim().orEmpty())?.secretQuestion
            ?: throw ApiException(404, "Пользователь не найден")

    fun resetPassword(login: String?, answer: String?, newPassword: String?) {
        val user = users.findByLogin(login?.trim().orEmpty()) ?: throw ApiException(404, "Пользователь не найден")
        if (!hasher.verify(normalizeAnswer(answer.orEmpty()), user.salt, user.secretAnswerHash)) {
            throw ApiException(403, "Неверный ответ на контрольный вопрос")
        }
        val password = Validation.password(newPassword)
        // Новая соль — значит, перехэшируем и ответ
        val salt = hasher.newSalt()
        users.updatePassword(
            user.id,
            hasher.hash(password, salt),
            salt,
            hasher.hash(normalizeAnswer(answer.orEmpty()), salt)
        )
        users.deleteSessionsOf(user.id) // старые входы становятся недействительны
    }

    /** Возвращает пользователя по токену из заголовка Authorization. */
    fun authenticate(token: String?): UserRecord {
        if (token.isNullOrBlank()) throw ApiException(401, "Требуется вход")
        val user = users.findBySessionToken(token) ?: throw ApiException(401, "Сессия истекла, войдите снова")
        if (user.isBlocked) throw ApiException(403, "Аккаунт заблокирован администратором")
        return user
    }

    fun updateDisplayName(user: UserRecord, name: String?): UserRecord {
        users.updateDisplayName(user.id, Validation.displayName(name))
        return users.findById(user.id)!!
    }

    /** Создаёт администратора по умолчанию, если в системе его ещё нет. */
    fun ensureAdmin(login: String, password: String) {
        if (users.findByLogin(login) != null) return
        val salt = hasher.newSalt()
        users.create(
            login = login,
            displayName = "Администратор",
            passwordHash = hasher.hash(password, salt),
            salt = salt,
            role = Role.ADMIN,
            secretQuestion = "Название приложения?",
            secretAnswerHash = hasher.hash(normalizeAnswer("daivy"), salt)
        )
    }

    private fun openSession(user: UserRecord): String {
        val token = hasher.newToken()
        users.createSession(user.id, token)
        return token
    }

    private fun normalizeAnswer(answer: String) = answer.trim().lowercase()
}

/** Работа с битами: пользователь видит и меняет только свои биты. */
class BeatService(
    private val beats: BeatRepository,
    private val genres: GenreRepository
) {
    fun list(user: UserRecord): List<BeatRecord> = beats.findByUser(user.id)

    fun get(user: UserRecord, id: Int): BeatRecord {
        val beat = beats.findById(id) ?: throw ApiException(404, "Бит не найден")
        if (beat.userId != user.id) throw ApiException(403, "Нет доступа к этому биту")
        return beat
    }

    fun create(user: UserRecord, request: BeatRequest): BeatRecord = beats.create(user.id, validate(request))

    fun update(user: UserRecord, id: Int, request: BeatRequest): BeatRecord {
        get(user, id) // проверка, что бит существует и принадлежит пользователю
        return beats.update(id, validate(request))
    }

    fun delete(user: UserRecord, id: Int) {
        get(user, id)
        beats.delete(id)
    }

    private fun validate(r: BeatRequest): BeatInput {
        val genreId = r.genreId?.takeIf { genres.findById(it) != null }
        return BeatInput(
            title = Validation.title(r.title),
            genreId = genreId,
            bpm = Validation.bpm(r.bpm),
            swing = Validation.swing(r.swing),
            pattern = Validation.pattern(r.pattern),
            volumes = Validation.volumes(r.volumes)
        )
    }
}

/** Действия, доступные только администратору. */
class AdminService(
    private val users: UserRepository,
    private val genres: GenreRepository
) {
    fun requireAdmin(user: UserRecord) {
        if (user.role != Role.ADMIN) throw ApiException(403, "Доступно только администратору")
    }

    fun users(): List<UserRecord> = users.findAll()

    fun setBlocked(admin: UserRecord, userId: Int, blocked: Boolean): UserRecord {
        if (admin.id == userId) throw ApiException(400, "Нельзя заблокировать самого себя")
        users.findById(userId) ?: throw ApiException(404, "Пользователь не найден")
        users.setBlocked(userId, blocked)
        if (blocked) users.deleteSessionsOf(userId)
        return users.findById(userId)!!
    }

    fun setRole(admin: UserRecord, userId: Int, role: String?): UserRecord {
        val newRole = runCatching { Role.valueOf(role.orEmpty()) }.getOrNull()
            ?: throw ApiException(400, "Роль должна быть USER или ADMIN")
        if (admin.id == userId) throw ApiException(400, "Нельзя изменить свою роль")
        users.findById(userId) ?: throw ApiException(404, "Пользователь не найден")
        users.setRole(userId, newRole)
        return users.findById(userId)!!
    }

    fun addGenre(name: String?): GenreRecord {
        val value = Validation.notBlank(name, "Жанр", 40)
        if (genres.findByName(value) != null) throw ApiException(409, "Такой жанр уже есть")
        return genres.create(value)
    }

    fun deleteGenre(id: Int) {
        if (!genres.delete(id)) throw ApiException(404, "Жанр не найден")
    }
}
