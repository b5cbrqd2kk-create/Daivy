package ru.brodsky.daivy.domain.logic

import ru.brodsky.daivy.domain.model.Beat
import ru.brodsky.daivy.domain.model.SortOrder

/** Поиск, фильтрация по жанру и сортировка списка битов (чистая функция — легко тестировать). */
object BeatFilter {
    fun apply(beats: List<Beat>, query: String, genreId: Int?, sort: SortOrder): List<Beat> {
        val q = query.trim().lowercase()
        val filtered = beats.filter { beat ->
            (q.isEmpty() || beat.title.lowercase().contains(q) || beat.genreName.orEmpty().lowercase().contains(q)) &&
                (genreId == null || beat.genreId == genreId)
        }
        return when (sort) {
            SortOrder.NEWEST -> filtered.sortedByDescending { it.updatedAt }
            SortOrder.OLDEST -> filtered.sortedBy { it.updatedAt }
            SortOrder.TITLE -> filtered.sortedBy { it.title.lowercase() }
            SortOrder.BPM_ASC -> filtered.sortedWith(compareBy<Beat> { it.bpm }.thenBy { it.title.lowercase() })
            SortOrder.BPM_DESC -> filtered.sortedWith(compareByDescending<Beat> { it.bpm }.thenBy { it.title.lowercase() })
        }
    }
}
