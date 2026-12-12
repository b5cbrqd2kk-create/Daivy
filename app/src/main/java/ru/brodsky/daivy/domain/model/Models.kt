package ru.brodsky.daivy.domain.model

/** Дорожки драм-машины. Порядок важен: он совпадает с порядком строк в паттерне. */
enum class Track(val title: String) {
    KICK("Бочка"),
    SNARE("Снейр"),
    HAT("Хэт"),
    OPEN_HAT("Откр. хэт"),
    CLAP("Клэп"),
    BASS("808")
}

enum class Role { USER, ADMIN }

data class User(
    val id: Int,
    val login: String,
    val displayName: String,
    val role: Role,
    val isBlocked: Boolean
) {
    val isAdmin get() = role == Role.ADMIN
}

data class Genre(val id: Int, val name: String)

/**
 * Бит пользователя. [localId] — id в локальной базе телефона,
 * [serverId] — id на сервере (null, пока бит не синхронизирован).
 */
data class Beat(
    val localId: Long,
    val serverId: Int?,
    val title: String,
    val genreId: Int?,
    val genreName: String?,
    val bpm: Int,
    val swing: Int,
    val pattern: Pattern,
    val volumes: List<Int>,
    val createdAt: Long,
    val updatedAt: Long,
    val isSynced: Boolean
)

/** Варианты сортировки списка битов. */
enum class SortOrder(val title: String) {
    NEWEST("Сначала новые"),
    OLDEST("Сначала старые"),
    TITLE("По названию"),
    BPM_ASC("Темп ↑"),
    BPM_DESC("Темп ↓")
}

/** Тема оформления. */
enum class ThemeMode(val title: String) { SYSTEM("Система"), LIGHT("Светлая"), DARK("Тёмная") }
