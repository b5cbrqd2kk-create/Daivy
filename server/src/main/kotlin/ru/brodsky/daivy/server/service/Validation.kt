package ru.brodsky.daivy.server.service

import ru.brodsky.daivy.server.model.ApiException

/** Правила проверки входных данных (те же правила проверяет и приложение). */
object Validation {
    const val TRACKS = 6
    const val STEPS = 16
    private val loginRegex = Regex("^[A-Za-z0-9_.]{3,30}$")

    fun login(value: String?): String {
        val v = value?.trim().orEmpty()
        if (!loginRegex.matches(v)) bad("Логин: 3–30 символов, латиница, цифры, _ и .")
        return v
    }

    fun password(value: String?): String {
        val v = value.orEmpty()
        if (v.length < 6) bad("Пароль должен быть не короче 6 символов")
        if (v.none { it.isLetter() } || v.none { it.isDigit() }) bad("Пароль должен содержать буквы и цифры")
        return v
    }

    fun displayName(value: String?): String {
        val v = value?.trim().orEmpty()
        if (v.length !in 2..60) bad("Имя: от 2 до 60 символов")
        return v
    }

    fun notBlank(value: String?, field: String, max: Int = 200): String {
        val v = value?.trim().orEmpty()
        if (v.isEmpty()) bad("Заполните поле «$field»")
        if (v.length > max) bad("Поле «$field» слишком длинное")
        return v
    }

    fun title(value: String?): String {
        val v = value?.trim().orEmpty()
        if (v.isEmpty() || v.length > 60) bad("Название бита: от 1 до 60 символов")
        return v
    }

    fun bpm(value: Int?): Int {
        if (value == null || value !in 40..240) bad("Темп должен быть от 40 до 240 BPM")
        return value
    }

    fun swing(value: Int?): Int {
        if (value == null || value !in 0..60) bad("Свинг должен быть от 0 до 60%")
        return value
    }

    /** Паттерн: 6 дорожек по 16 шагов из 0 и 1, дорожки разделены «;». */
    fun pattern(value: String?): String {
        val rows = value.orEmpty().split(";")
        val ok = rows.size == TRACKS && rows.all { row -> row.length == STEPS && row.all { it == '0' || it == '1' } }
        if (!ok) bad("Неверный формат паттерна")
        return value!!
    }

    /** Громкости дорожек: 6 чисел 0..100 через запятую. */
    fun volumes(value: String?): String {
        val parts = value.orEmpty().split(",")
        val ok = parts.size == TRACKS && parts.all { it.toIntOrNull() in 0..100 }
        if (!ok) bad("Неверный формат громкостей")
        return value!!
    }

    fun bad(message: String): Nothing = throw ApiException(400, message)
}
