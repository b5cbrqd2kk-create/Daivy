package ru.brodsky.daivy.server.model

/** Роль пользователя в системе. */
enum class Role { USER, ADMIN }

/** Запись пользователя в том виде, в каком она хранится в БД. */
data class UserRecord(
    val id: Int,
    val login: String,
    val displayName: String,
    val passwordHash: String,
    val salt: String,
    val role: Role,
    val secretQuestion: String,
    val secretAnswerHash: String,
    val isBlocked: Boolean,
    val createdAt: Long
)

/** Запись бита (паттерна) из БД. */
data class BeatRecord(
    val id: Int,
    val userId: Int,
    val genreId: Int?,
    val genreName: String?,
    val title: String,
    val bpm: Int,
    val swing: Int,
    val pattern: String,
    val volumes: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class GenreRecord(val id: Int, val name: String)

/** Данные для создания/изменения бита (после проверки). */
data class BeatInput(
    val title: String,
    val genreId: Int?,
    val bpm: Int,
    val swing: Int,
    val pattern: String,
    val volumes: String
)

/** Исключение, которое превращается в HTTP-ответ с кодом [status]. */
class ApiException(val status: Int, override val message: String) : RuntimeException(message)
