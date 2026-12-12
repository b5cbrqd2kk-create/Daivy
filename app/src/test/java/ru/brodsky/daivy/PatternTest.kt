package ru.brodsky.daivy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.brodsky.daivy.domain.model.Pattern
import ru.brodsky.daivy.domain.model.Volumes

/** Модульные тесты модели паттерна и её хранения в строке. */
class PatternTest {

    @Test
    fun toggleTurnsStepOnAndOff() {
        val p = Pattern.empty().toggle(0, 3)
        assertTrue(p.isOn(0, 3))
        assertFalse(p.toggle(0, 3).isOn(0, 3))
    }

    @Test
    fun toggleDoesNotChangeOriginal() {
        val original = Pattern.empty()
        original.toggle(1, 1)
        assertTrue(original.isEmpty)
    }

    @Test
    fun encodeDecodeRoundTrip() {
        val p = Pattern.starter().toggle(5, 15)
        assertEquals(p, Pattern.decode(p.encode()))
        assertEquals(6, p.encode().split(";").size)
    }

    @Test
    fun brokenStringGivesEmptyPattern() {
        assertTrue(Pattern.decode("мусор").isEmpty)
    }

    @Test
    fun hitCountCountsAllTracks() {
        val p = Pattern.empty().set(0, 0, true).set(2, 5, true).set(2, 6, true)
        assertEquals(3, p.hitCount)
    }

    @Test
    fun volumesAreClampedAndValidated() {
        assertEquals(listOf(100, 0, 50, 80, 80, 80), Volumes.decode("150,-5,50,80,80,80"))
        assertEquals(Volumes.DEFAULT, Volumes.decode("1,2"))
    }
}
