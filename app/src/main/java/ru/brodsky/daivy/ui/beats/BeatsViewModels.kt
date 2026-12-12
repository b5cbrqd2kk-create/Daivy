package ru.brodsky.daivy.ui.beats

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.brodsky.daivy.audio.PatternEditor
import ru.brodsky.daivy.audio.PlaybackSource
import ru.brodsky.daivy.audio.Sequencer
import ru.brodsky.daivy.audio.WavExporter
import ru.brodsky.daivy.data.remote.AppException
import ru.brodsky.daivy.domain.logic.BeatFilter
import ru.brodsky.daivy.domain.logic.Validators
import ru.brodsky.daivy.domain.model.Beat
import ru.brodsky.daivy.domain.model.Genre
import ru.brodsky.daivy.domain.model.SortOrder
import ru.brodsky.daivy.domain.repository.AuthRepository
import ru.brodsky.daivy.domain.repository.BeatRepository
import ru.brodsky.daivy.domain.repository.GenreRepository
import ru.brodsky.daivy.domain.repository.SessionState
import java.io.File

// ---------- Список битов: поиск, фильтр, сортировка ----------

data class BeatsFilterState(val query: String = "", val genreId: Int? = null, val sort: SortOrder = SortOrder.NEWEST)

data class BeatsUiState(
    val items: List<Beat> = emptyList(),
    val total: Int = 0,
    val filter: BeatsFilterState = BeatsFilterState(),
    val genres: List<Genre> = emptyList(),
    val offline: Boolean = false,
    val session: SessionState = SessionState(null, false)
)

class BeatsViewModel(
    private val beats: BeatRepository,
    private val genres: GenreRepository,
    auth: AuthRepository
) : ViewModel() {

    private val filter = MutableStateFlow(BeatsFilterState())
    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    val state: StateFlow<BeatsUiState> = combine(
        beats.beats, filter, genres.genres, beats.isOffline, auth.session
    ) { list, f, g, offline, session ->
        BeatsUiState(BeatFilter.apply(list, f.query, f.genreId, f.sort), list.size, f, g, offline, session)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BeatsUiState())

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _refreshing.value = true
            try {
                genres.refresh()
                beats.sync()
            } catch (e: AppException) {
                _messages.emit(e.message ?: "Ошибка")
            } finally {
                _refreshing.value = false
            }
        }
    }

    fun setQuery(q: String) = filter.update { it.copy(query = q) }
    fun setGenre(id: Int?) = filter.update { it.copy(genreId = id) }
    fun setSort(sort: SortOrder) = filter.update { it.copy(sort = sort) }
}

// ---------- Карточка бита ----------

class BeatDetailViewModel(
    private val localId: Long,
    private val beats: BeatRepository,
    private val editor: PatternEditor,
    private val sequencer: Sequencer,
    private val exporter: WavExporter
) : ViewModel() {

    private val _beat = MutableStateFlow<Beat?>(null)
    val beat: StateFlow<Beat?> = _beat.asStateFlow()
    val currentStep = sequencer.currentStep
    private val _previewing = MutableStateFlow(false)
    val previewing: StateFlow<Boolean> = _previewing.asStateFlow()
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages
    private val _exporting = MutableStateFlow(false)
    val exporting: StateFlow<Boolean> = _exporting.asStateFlow()

    init {
        // обновляем карточку, когда меняется список (например, после редактирования)
        viewModelScope.launch { beats.beats.collect { _beat.value = beats.get(localId) } }
    }

    fun togglePreview() {
        val b = _beat.value ?: return
        if (_previewing.value) {
            sequencer.stop(); _previewing.value = false
        } else {
            sequencer.start("preview") { PlaybackSource(b.pattern, b.bpm, b.swing, b.volumes) }
            _previewing.value = true
        }
    }

    fun openInEditor() {
        val b = _beat.value ?: return
        sequencer.stop()
        _previewing.value = false
        editor.load(b)
    }

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            sequencer.stop()
            try {
                beats.delete(localId)
                if (editor.state.value.localId == localId) editor.newBeat()
                onDone()
            } catch (e: AppException) {
                _messages.emit(e.message ?: "Не удалось удалить")
            }
        }
    }

    /** Сводит бит в WAV и открывает системное окно «Поделиться». */
    fun exportWav(context: Context) {
        val b = _beat.value ?: return
        viewModelScope.launch {
            _exporting.value = true
            try {
                val file: File = withContext(Dispatchers.Default) { exporter.export(b) }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "audio/wav"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(send, "Отправить ${file.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                _messages.emit("Файл ${file.name} готов")
            } catch (e: Exception) {
                _messages.emit("Не удалось экспортировать: ${e.message}")
            } finally {
                _exporting.value = false
            }
        }
    }

    override fun onCleared() {
        if (_previewing.value) sequencer.stop()
    }
}

// ---------- Создание / редактирование бита ----------

data class BeatEditUiState(
    val title: String = "",
    val genreId: Int? = null,
    val bpm: String = "120",
    val swing: Int = 0,
    val errors: Map<String, String> = emptyMap(),
    val error: String? = null,
    val saving: Boolean = false,
    val loaded: Boolean = false
)

/**
 * [localId] == 0 — сохраняем новый бит из секвенсора (паттерн берём из редактора),
 * иначе — меняем название/жанр/темп существующего бита.
 */
class BeatEditViewModel(
    private val localId: Long,
    private val beats: BeatRepository,
    genres: GenreRepository,
    private val editor: PatternEditor
) : ViewModel() {

    private val _state = MutableStateFlow(BeatEditUiState())
    val state: StateFlow<BeatEditUiState> = _state.asStateFlow()
    val genres: StateFlow<List<Genre>> = genres.genres
    val isNew get() = localId == 0L
    private var original: Beat? = null

    init {
        viewModelScope.launch {
            runCatching { genres.refresh() }
            if (isNew) {
                val e = editor.state.value
                _state.value = BeatEditUiState(title = "", genreId = e.genreId, bpm = e.bpm.toString(), swing = e.swing, loaded = true)
            } else {
                val b = beats.get(localId)
                original = b
                _state.value = if (b != null) {
                    BeatEditUiState(b.title, b.genreId, b.bpm.toString(), b.swing, loaded = true)
                } else BeatEditUiState(error = "Бит не найден", loaded = true)
            }
        }
    }

    fun setTitle(v: String) = _state.update { it.copy(title = v, errors = it.errors - "title") }
    fun setGenre(id: Int?) = _state.update { it.copy(genreId = id) }
    fun setBpm(v: String) = _state.update { it.copy(bpm = v.filter { c -> c.isDigit() }.take(3), errors = it.errors - "bpm") }
    fun setSwing(v: Int) = _state.update { it.copy(swing = v) }

    fun save(onSaved: () -> Unit) {
        val s = _state.value
        val errors = buildMap {
            Validators.title(s.title)?.let { put("title", it) }
            Validators.bpm(s.bpm)?.let { put("bpm", it) }
        }
        if (errors.isNotEmpty()) { _state.update { it.copy(errors = errors) }; return }

        val genreName = genres.value.firstOrNull { it.id == s.genreId }?.name
        val base = if (isNew) editor.toBeat() else original ?: return
        val beat = base.copy(title = s.title.trim(), genreId = s.genreId, genreName = genreName, bpm = s.bpm.toInt(), swing = s.swing)

        viewModelScope.launch {
            _state.update { it.copy(saving = true, error = null) }
            try {
                val id = beats.save(beat)
                val saved = beats.get(id)
                // если бит открыт в секвенсоре — обновляем и там
                if (saved != null && (isNew || editor.state.value.localId == id)) editor.markSaved(saved)
                onSaved()
            } catch (e: AppException) {
                _state.update { it.copy(error = e.message) }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }
}
