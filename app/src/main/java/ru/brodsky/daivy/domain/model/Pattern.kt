package ru.brodsky.daivy.domain.model

/**
 * Паттерн драм-машины: 6 дорожек × 16 шагов. true — на этом шаге звучит удар.
 * Класс неизменяемый: любое изменение возвращает новый объект (удобно для Compose).
 */
data class Pattern(val steps: List<List<Boolean>>) {

    init {
        require(steps.size == TRACKS && steps.all { it.size == STEPS }) { "Паттерн должен быть 6×16" }
    }

    fun isOn(track: Int, step: Int): Boolean = steps[track][step]

    fun toggle(track: Int, step: Int): Pattern = set(track, step, !isOn(track, step))

    fun set(track: Int, step: Int, value: Boolean): Pattern = Pattern(
        steps.mapIndexed { t, row -> if (t == track) row.mapIndexed { s, v -> if (s == step) value else v } else row }
    )

    /** Сколько ударов включено во всём паттерне. */
    val hitCount: Int get() = steps.sumOf { row -> row.count { it } }

    val isEmpty: Boolean get() = hitCount == 0

    /** Строка для хранения: «1000100010001000;0000100000001000;...». */
    fun encode(): String = steps.joinToString(";") { row -> row.joinToString("") { if (it) "1" else "0" } }

    companion object {
        const val TRACKS = 6
        const val STEPS = 16

        fun empty() = Pattern(List(TRACKS) { List(STEPS) { false } })

        fun decode(value: String): Pattern {
            val rows = value.split(";")
            if (rows.size != TRACKS || rows.any { it.length != STEPS }) return empty()
            return Pattern(rows.map { row -> row.map { it == '1' } })
        }

        /** Стартовый паттерн для нового бита, чтобы сразу было что послушать. */
        fun starter() = decode(
            listOf(
                "1000000010100000", // бочка
                "0000100000001000", // снейр
                "1010101010101010", // хэт
                "0000000000000010", // открытый хэт
                "0000000000000000", // клэп
                "1000000000100000"  // 808
            ).joinToString(";")
        )
    }
}

/** Громкости дорожек 0..100 ↔ строка «80,80,...». */
object Volumes {
    val DEFAULT: List<Int> = List(Pattern.TRACKS) { 80 }

    fun encode(volumes: List<Int>) = volumes.joinToString(",")

    fun decode(value: String): List<Int> {
        val parts = value.split(",").mapNotNull { it.trim().toIntOrNull()?.coerceIn(0, 100) }
        return if (parts.size == Pattern.TRACKS) parts else DEFAULT
    }
}
