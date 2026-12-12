package ru.brodsky.daivy.audio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ru.brodsky.daivy.domain.logic.StepTiming
import ru.brodsky.daivy.domain.model.Pattern
import ru.brodsky.daivy.domain.model.Track

/** То, что нужно секвенсору на каждом шаге: паттерн, темп, свинг и громкости. */
data class PlaybackSource(val pattern: Pattern, val bpm: Int, val swing: Int, val volumes: List<Int>)

/**
 * Секвенсор: в фоновой корутине по кругу проходит 16 шагов и проигрывает включённые удары.
 * Время следующего шага считается от абсолютного времени, поэтому темп не «уплывает».
 */
class Sequencer(private val sounds: SoundBank) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    private val _currentStep = MutableStateFlow(-1)
    val currentStep: StateFlow<Int> = _currentStep.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    /** Кто сейчас играет (секвенсор редактора или предпросмотр бита). */
    var owner: String = ""
        private set

    /** Запуск. [source] вызывается на каждом шаге, поэтому изменения слышны сразу. */
    fun start(owner: String, source: () -> PlaybackSource) {
        stop()
        this.owner = owner
        _isPlaying.value = true
        job = scope.launch {
            var step = 0
            var nextTime = System.nanoTime()
            while (isActive) {
                val s = source()
                Track.entries.forEachIndexed { t, track ->
                    if (s.pattern.isOn(t, step)) sounds.play(track, s.volumes[t])
                }
                _currentStep.value = step
                nextTime += StepTiming.stepNanos(s.bpm, s.swing, step)
                val wait = (nextTime - System.nanoTime()) / 1_000_000
                if (wait > 0) delay(wait)
                step = (step + 1) % Pattern.STEPS
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        _isPlaying.value = false
        _currentStep.value = -1
    }
}
