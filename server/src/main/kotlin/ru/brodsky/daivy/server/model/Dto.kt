package ru.brodsky.daivy.server.model

// DTO — объекты, которые сервер принимает и отдаёт в формате JSON.
// Поля запросов nullable: Gson может не заполнить поле, поэтому всё проверяется в сервисах.

data class RegisterRequest(
    val login: String?,
    val password: String?,
    val displayName: String?,
    val secretQuestion: String?,
    val secretAnswer: String?
)

data class LoginRequest(val login: String?, val password: String?)
data class ResetPasswordRequest(val login: String?, val answer: String?, val newPassword: String?)
data class UpdateProfileRequest(val displayName: String?)
data class GenreRequest(val name: String?)
data class BlockRequest(val blocked: Boolean?)
data class RoleRequest(val role: String?)

data class BeatRequest(
    val title: String?,
    val genreId: Int?,
    val bpm: Int?,
    val swing: Int?,
    val pattern: String?,
    val volumes: String?
)

data class UserDto(
    val id: Int,
    val login: String,
    val displayName: String,
    val role: String,
    val isBlocked: Boolean,
    val createdAt: Long
)

data class AuthResponse(val token: String, val user: UserDto)
data class QuestionResponse(val question: String)
data class MessageResponse(val message: String)
data class ErrorResponse(val error: String)
data class GenreDto(val id: Int, val name: String)

data class BeatDto(
    val id: Int,
    val title: String,
    val genreId: Int?,
    val genreName: String?,
    val bpm: Int,
    val swing: Int,
    val pattern: String,
    val volumes: String,
    val createdAt: Long,
    val updatedAt: Long
)

fun UserRecord.toDto() = UserDto(id, login, displayName, role.name, isBlocked, createdAt)
fun GenreRecord.toDto() = GenreDto(id, name)
fun BeatRecord.toDto() = BeatDto(id, title, genreId, genreName, bpm, swing, pattern, volumes, createdAt, updatedAt)
