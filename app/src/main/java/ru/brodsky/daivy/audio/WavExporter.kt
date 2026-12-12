package ru.brodsky.daivy.audio

import android.content.Context
import ru.brodsky.daivy.domain.logic.StepTiming
import ru.brodsky.daivy.domain.model.Beat
import ru.brodsky.daivy.domain.model.Track
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Экспорт бита в WAV-файл: сэмплы смешиваются программно («сведение» в памяти),
 * результат — 16-бит моно 44,1 кГц.
 */
class WavExporter(private val context: Context) {

    private val sampleRate = 44_100

    /** Сэмплы дорожек, приведённые к числам -1..1 (читаются один раз). */
    private val samples: Map<Track, FloatArray> by lazy {
        TRACK_SAMPLES.mapValues { (_, res) ->
            val bytes = context.resources.openRawResource(res).use { it.readBytes() }
            WavCodec.decodeToMono(bytes)
        }
    }

    /** Сводит [loops] повторов паттерна и сохраняет файл. Возвращает файл WAV. */
    fun export(beat: Beat, loops: Int = 4): File {
        val steps = 16 * loops
        val offsets = StepTiming.stepOffsets(beat.bpm, beat.swing, sampleRate, steps)
        val length = StepTiming.totalSamples(beat.bpm, beat.swing, sampleRate, steps) + sampleRate // +1 c «хвост»
        val mix = FloatArray(length)

        for (i in 0 until steps) {
            val step = i % 16
            Track.entries.forEachIndexed { t, track ->
                if (!beat.pattern.isOn(t, step)) return@forEachIndexed
                val sample = samples[track] ?: return@forEachIndexed
                val gain = beat.volumes[t] / 100f * 0.7f
                val start = offsets[i]
                for (j in sample.indices) {
                    val k = start + j
                    if (k >= length) break
                    mix[k] += sample[j] * gain
                }
            }
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = beat.title.replace(Regex("[^\\p{L}\\p{N} _-]"), "").ifBlank { "beat" }
        val file = File(dir, "$safeName.wav")
        file.writeBytes(WavCodec.encodeMono16(mix, sampleRate))
        return file
    }
}

/** Чтение и запись WAV (формат PCM). */
object WavCodec {

    /** Читает WAV (8/16/24 бит, моно/стерео) и возвращает моно-сигнал -1..1. */
    fun decodeToMono(bytes: ByteArray): FloatArray {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var channels = 1
        var bits = 16
        var pos = 12 // пропускаем «RIFF», размер и «WAVE»
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4, Charsets.US_ASCII)
            val size = buf.getInt(pos + 4)
            val body = pos + 8
            if (id == "fmt ") {
                channels = buf.getShort(body + 2).toInt()
                bits = buf.getShort(body + 14).toInt()
            } else if (id == "data") {
                val end = minOf(body + size, bytes.size)
                val bytesPerSample = bits / 8
                val frames = (end - body) / (bytesPerSample * channels)
                val out = FloatArray(frames)
                for (f in 0 until frames) {
                    var sum = 0f
                    for (c in 0 until channels) {
                        val p = body + (f * channels + c) * bytesPerSample
                        sum += when (bits) {
                            8 -> ((bytes[p].toInt() and 0xFF) - 128) / 128f
                            24 -> ((bytes[p].toInt() and 0xFF) or ((bytes[p + 1].toInt() and 0xFF) shl 8) or
                                (bytes[p + 2].toInt() shl 16)) / 8_388_608f
                            else -> buf.getShort(p) / 32_768f
                        }
                    }
                    out[f] = sum / channels
                }
                return out
            }
            pos = body + size + (size and 1)
        }
        return FloatArray(0)
    }

    /** Кодирует моно-сигнал в WAV 16 бит. Значения за пределами -1..1 обрезаются. */
    fun encodeMono16(signal: FloatArray, sampleRate: Int): ByteArray {
        val dataSize = signal.size * 2
        val out = ByteArrayOutputStream(44 + dataSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + dataSize); put("WAVE".toByteArray())
            put("fmt ".toByteArray()); putInt(16); putShort(1); putShort(1)
            putInt(sampleRate); putInt(sampleRate * 2); putShort(2); putShort(16)
            put("data".toByteArray()); putInt(dataSize)
        }
        out.write(header.array())
        val data = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (v in signal) data.putShort((v.coerceIn(-1f, 1f) * 32_767).toInt().toShort())
        out.write(data.array())
        return out.toByteArray()
    }
}
