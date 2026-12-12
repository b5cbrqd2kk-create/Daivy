package ru.brodsky.daivy.domain.logic

/**
 * Проверка полей форм. Возвращает текст ошибки или null, если всё верно.
 * Те же правила повторно проверяет сервер.
 */
object Validators {
    private val loginRegex = Regex("^[A-Za-z0-9_.]{3,30}$")

    fun login(value: String): String? = when {
        value.isBlank() -> "Введите логин"
        !loginRegex.matches(value.trim()) -> "3–30 символов: латиница, цифры, _ и ."
        else -> null
    }

    fun password(value: String): String? = when {
        value.length < 6 -> "Минимум 6 символов"
        value.none { it.isLetter() } || value.none { it.isDigit() } -> "Нужны буквы и цифры"
        else -> null
    }

    fun passwordRepeat(password: String, repeat: String): String? =
        if (password != repeat) "Пароли не совпадают" else null

    fun displayName(value: String): String? =
        if (value.trim().length !in 2..60) "От 2 до 60 символов" else null

    fun notBlank(value: String): String? = if (value.isBlank()) "Заполните поле" else null

    fun title(value: String): String? =
        if (value.trim().length !in 1..60) "От 1 до 60 символов" else null

    fun bpm(value: String): String? {
        val bpm = value.toIntOrNull() ?: return "Введите число"
        return if (bpm !in MIN_BPM..MAX_BPM) "От $MIN_BPM до $MAX_BPM" else null
    }

    const val MIN_BPM = 40
    const val MAX_BPM = 240
    const val MAX_SWING = 60
}
