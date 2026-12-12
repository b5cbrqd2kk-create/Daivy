package ru.brodsky.daivy.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import ru.brodsky.daivy.R
import ru.brodsky.daivy.domain.model.Track

/** Сэмплы для каждой дорожки (файлы в res/raw). */
val TRACK_SAMPLES = mapOf(
    Track.KICK to R.raw.kick,
    Track.SNARE to R.raw.snare,
    Track.HAT to R.raw.hat,
    Track.OPEN_HAT to R.raw.openhat,
    Track.CLAP to R.raw.clap,
    Track.BASS to R.raw.bass808
)

/**
 * Проигрывание коротких звуков через SoundPool — он загружает сэмплы в память
 * заранее, поэтому задержка при нажатии минимальная.
 */
class SoundBank(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(16)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        )
        .build()

    private val soundIds: Map<Track, Int> = TRACK_SAMPLES.mapValues { (_, res) -> pool.load(context, res, 1) }

    /** Воспроизводит звук дорожки с громкостью 0..100. */
    fun play(track: Track, volume: Int) {
        val id = soundIds[track] ?: return
        val v = volume.coerceIn(0, 100) / 100f
        if (v > 0f) pool.play(id, v, v, 1, 0, 1f)
    }
}
