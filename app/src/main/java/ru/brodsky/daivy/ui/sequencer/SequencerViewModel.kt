package ru.brodsky.daivy.ui.sequencer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ru.brodsky.daivy.audio.EditorState
import ru.brodsky.daivy.audio.PatternEditor
import ru.brodsky.daivy.audio.Sequencer
import ru.brodsky.daivy.audio.SoundBank
import ru.brodsky.daivy.data.remote.AppException
import ru.brodsky.daivy.domain.model.Track
import ru.brodsky.daivy.domain.repository.AuthRepository
import ru.brodsky.daivy.domain.repository.BeatRepository
import ru.brodsky.daivy.domain.repository.SessionState

const val EDITOR_OWNER = "editor"

/**
 * ViewModel секвенсора и пэдов: управляет общим редактором паттерна,
 * воспроизведением и сохранением бита.
 */
class SequencerViewModel(
    private val editor: PatternEditor,
    private val sequencer: Sequencer,
    private val sounds: SoundBank,
    private val beats: BeatRepository,
    auth: AuthRepository
) : ViewModel() {

    val state: StateFlow<EditorState> = editor.state
    val currentStep: StateFlow<Int> = sequencer.currentStep
    val isPlaying: StateFlow<Boolean> = sequencer.isPlaying
    val session: StateFlow<SessionState> = auth.session

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    /** Включена ли запись с пэдов. */
    var recording: Boolean = false

    fun togglePlay() {
        if (sequencer.isPlaying.value && sequencer.owner == EDITOR_OWNER) sequencer.stop()
        else sequencer.start(EDITOR_OWNER) { editor.state.value.toPlayback() }
    }

    fun toggleStep(track: Int, step: Int) {
        editor.toggle(track, step)
        // при включении шага проигрываем звук, чтобы было слышно, что добавили
        if (editor.state.value.pattern.isOn(track, step)) sounds.play(Track.entries[track], state.value.volumes[track])
    }

    fun setBpm(bpm: Int) = editor.setBpm(bpm)
    fun setSwing(swing: Int) = editor.setSwing(swing)
    fun setVolume(track: Int, volume: Int) = editor.setVolume(track, volume)
    fun clear() = editor.clear()

    fun newBeat() {
        sequencer.stop()
        editor.newBeat()
    }

    /** Удар по пэду: звук сразу, а при записи — шаг в паттерн. */
    fun hitPad(track: Int) {
        sounds.play(Track.entries[track], state.value.volumes[track])
        val step = sequencer.currentStep.value
        if (recording && step >= 0) editor.setStep(track, step)
    }

    /** Сохраняет изменения уже существующего бита. Новый бит сохраняется через экран редактирования. */
    fun saveExisting() {
        viewModelScope.launch {
            try {
                val id = beats.save(editor.toBeat())
                beats.get(id)?.let { editor.markSaved(it) }
                _messages.emit("Бит сохранён")
            } catch (e: AppException) {
                _messages.emit(e.message ?: "Не удалось сохранить")
            }
        }
    }
}
