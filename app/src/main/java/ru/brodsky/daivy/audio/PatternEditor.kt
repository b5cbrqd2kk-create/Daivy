package ru.brodsky.daivy.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ru.brodsky.daivy.domain.model.Beat
import ru.brodsky.daivy.domain.model.Pattern
import ru.brodsky.daivy.domain.model.Volumes

/** Бит, который сейчас открыт в секвенсоре. */
data class EditorState(
    val localId: Long = 0,          // 0 — новый, ещё не сохранённый бит
    val title: String = "Новый бит",
    val genreId: Int? = null,
    val genreName: String? = null,
    val bpm: Int = 120,
    val swing: Int = 0,
    val pattern: Pattern = Pattern.starter(),
    val volumes: List<Int> = Volumes.DEFAULT,
    val hasChanges: Boolean = false
) {
    val isNew get() = localId == 0L
    fun toPlayback() = PlaybackSource(pattern, bpm, swing, volumes)
}

/**
 * Общий редактор паттерна. Его используют и экран секвенсора, и экран пэдов,
 * поэтому удары, записанные на пэдах, сразу видны в сетке.
 */
class PatternEditor {
    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state.asStateFlow()

    fun toggle(track: Int, step: Int) = _state.update { it.copy(pattern = it.pattern.toggle(track, step), hasChanges = true) }
    fun setStep(track: Int, step: Int) = _state.update { it.copy(pattern = it.pattern.set(track, step, true), hasChanges = true) }
    fun setBpm(bpm: Int) = _state.update { it.copy(bpm = bpm.coerceIn(40, 240), hasChanges = true) }
    fun setSwing(swing: Int) = _state.update { it.copy(swing = swing.coerceIn(0, 60), hasChanges = true) }
    fun setVolume(track: Int, volume: Int) = _state.update {
        it.copy(volumes = it.volumes.mapIndexed { i, v -> if (i == track) volume.coerceIn(0, 100) else v }, hasChanges = true)
    }
    fun clear() = _state.update { it.copy(pattern = Pattern.empty(), hasChanges = true) }

    fun newBeat() { _state.value = EditorState() }

    fun load(beat: Beat) {
        _state.value = EditorState(
            localId = beat.localId, title = beat.title, genreId = beat.genreId, genreName = beat.genreName,
            bpm = beat.bpm, swing = beat.swing, pattern = beat.pattern, volumes = beat.volumes
        )
    }

    /** После сохранения: запоминаем id и название, изменений больше нет. */
    fun markSaved(beat: Beat) = load(beat)

    fun toBeat(): Beat {
        val s = _state.value
        return Beat(
            localId = s.localId, serverId = null, title = s.title, genreId = s.genreId, genreName = s.genreName,
            bpm = s.bpm, swing = s.swing, pattern = s.pattern, volumes = s.volumes,
            createdAt = 0, updatedAt = 0, isSynced = false
        )
    }
}
