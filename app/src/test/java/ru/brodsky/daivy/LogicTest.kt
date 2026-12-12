package ru.brodsky.daivy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import ru.brodsky.daivy.audio.WavCodec
import ru.brodsky.daivy.domain.logic.BeatFilter
import ru.brodsky.daivy.domain.logic.StepTiming
import ru.brodsky.daivy.domain.logic.Validators
import ru.brodsky.daivy.domain.model.Beat
import ru.brodsky.daivy.domain.model.Pattern
import ru.brodsky.daivy.domain.model.SortOrder
import ru.brodsky.daivy.domain.model.Volumes

/** Модульные тесты бизнес-логики: валидация, поиск/фильтр/сортировка, расчёт времени шагов, WAV. */
class LogicTest {

    private fun beat(id: Long, title: String, genreId: Int?, genre: String?, bpm: Int, updated: Long) = Beat(
        localId = id, serverId = null, title = title, genreId = genreId, genreName = genre, bpm = bpm, swing = 0,
        pattern = Pattern.empty(), volumes = Volumes.DEFAULT, createdAt = updated, updatedAt = updated, isSynced = true
    )

    private val beats = listOf(
        beat(1, "Ночной трэп", 1, "Трэп", 140, 300),
        beat(2, "Утренний хаус", 2, "Хаус", 124, 100),
        beat(3, "Дождь", 3, "Лоу-фай", 82, 200)
    )

    @Test
    fun searchIgnoresCase() {
        assertEquals(listOf(1L), BeatFilter.apply(beats, "НОЧН", null, SortOrder.NEWEST).map { it.localId })
    }

    @Test
    fun searchAlsoLooksAtGenre() {
        assertEquals(listOf(3L), BeatFilter.apply(beats, "лоу", null, SortOrder.NEWEST).map { it.localId })
    }

    @Test
    fun filterByGenre() {
        assertEquals(listOf(2L), BeatFilter.apply(beats, "", 2, SortOrder.NEWEST).map { it.localId })
    }

    @Test
    fun sortings() {
        assertEquals(listOf(1L, 3L, 2L), BeatFilter.apply(beats, "", null, SortOrder.NEWEST).map { it.localId })
        assertEquals(listOf(2L, 3L, 1L), BeatFilter.apply(beats, "", null, SortOrder.OLDEST).map { it.localId })
        assertEquals(listOf(3L, 1L, 2L), BeatFilter.apply(beats, "", null, SortOrder.TITLE).map { it.localId })
        assertEquals(listOf(3L, 2L, 1L), BeatFilter.apply(beats, "", null, SortOrder.BPM_ASC).map { it.localId })
        assertEquals(listOf(1L, 2L, 3L), BeatFilter.apply(beats, "", null, SortOrder.BPM_DESC).map { it.localId })
    }

    @Test
    fun validators() {
        assertNull(Validators.login("igor_7"))
        assertNotNull(Validators.login("иг"))
        assertNotNull(Validators.password("123456"))
        assertNull(Validators.password("beat123"))
        assertNotNull(Validators.passwordRepeat("a", "b"))
        assertNotNull(Validators.bpm("300"))
        assertNotNull(Validators.bpm("abc"))
        assertNull(Validators.bpm("120"))
    }

    @Test
    fun stepAt120BpmLasts125ms() {
        assertEquals(125_000_000L, StepTiming.stepNanos(120, 0, 0))
    }

    @Test
    fun swingKeepsPairLength() {
        val pair = StepTiming.stepNanos(100, 40, 0) + StepTiming.stepNanos(100, 40, 1)
        assertEquals(2 * StepTiming.stepNanos(100, 0, 0), pair)
    }

    @Test
    fun offsetsAreIncreasing() {
        val offsets = StepTiming.stepOffsets(120, 20, 44_100, 16)
        assertEquals(0, offsets[0])
        assertEquals(15, (1 until 16).count { offsets[it] > offsets[it - 1] })
    }

    @Test
    fun wavEncodeDecodeRoundTrip() {
        val signal = floatArrayOf(0f, 0.5f, -0.5f, 1f)
        val decoded = WavCodec.decodeToMono(WavCodec.encodeMono16(signal, 44_100))
        assertEquals(signal.size, decoded.size)
        decoded.forEachIndexed { i, v -> assertEquals(signal[i], v, 0.001f) }
    }
}
