package ru.brodsky.daivy.domain.logic

/**
 * Расчёт длительности шагов. Шаг — шестнадцатая нота: 60 / BPM / 4 секунды.
 * Свинг удлиняет чётные шаги и укорачивает нечётные, сумма пары не меняется.
 */
object StepTiming {
    /** Длительность шага [step] в наносекундах. */
    fun stepNanos(bpm: Int, swing: Int, step: Int): Long {
        val base = 60_000_000_000.0 / bpm / 4
        val shift = swing.coerceIn(0, 60) / 100.0 * 0.5
        val k = if (step % 2 == 0) 1 + shift else 1 - shift
        return (base * k).toLong()
    }

    /** Смещения начала каждого шага в сэмплах (для экспорта в WAV). */
    fun stepOffsets(bpm: Int, swing: Int, sampleRate: Int, steps: Int): IntArray {
        val result = IntArray(steps)
        var nanos = 0L
        for (i in 0 until steps) {
            result[i] = (nanos * sampleRate / 1_000_000_000L).toInt()
            nanos += stepNanos(bpm, swing, i)
        }
        return result
    }

    /** Общая длина [steps] шагов в сэмплах. */
    fun totalSamples(bpm: Int, swing: Int, sampleRate: Int, steps: Int): Int {
        var nanos = 0L
        for (i in 0 until steps) nanos += stepNanos(bpm, swing, i)
        return (nanos * sampleRate / 1_000_000_000L).toInt()
    }
}
