@file:OptIn(ExperimentalMaterial3Api::class)

package ru.brodsky.daivy.ui.beats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.brodsky.daivy.domain.logic.Validators
import ru.brodsky.daivy.domain.model.Beat
import ru.brodsky.daivy.domain.model.SortOrder
import ru.brodsky.daivy.ui.components.DaivyCard
import ru.brodsky.daivy.ui.components.EmptyState
import ru.brodsky.daivy.ui.components.FormField
import ru.brodsky.daivy.ui.components.OfflineBanner
import ru.brodsky.daivy.ui.components.PatternPreview
import ru.brodsky.daivy.ui.components.PrimaryButton
import ru.brodsky.daivy.ui.components.appViewModel
import ru.brodsky.daivy.ui.components.formatDate

private val barColors @Composable get() = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)

/** Экран «Мои биты»: список с поиском, фильтром по жанру и сортировкой. */
@Composable
fun BeatsListScreen(onOpen: (Long) -> Unit, onNewBeat: () -> Unit, onLogin: () -> Unit) {
    val vm = appViewModel { BeatsViewModel(it.beatRepository, it.genreRepository, it.authRepository) }
    val s by vm.state.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var sortMenu by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Мои биты", fontWeight = FontWeight.Bold) },
                actions = {
                    if (s.session.isLoggedIn) {
                        IconButton(onClick = vm::refresh) { Icon(Icons.Filled.Refresh, contentDescription = "Обновить") }
                        Box {
                            IconButton(onClick = { sortMenu = true }) { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Сортировка") }
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                SortOrder.entries.forEach { order ->
                                    DropdownMenuItem(
                                        text = { Text(order.title) },
                                        onClick = { vm.setSort(order); sortMenu = false },
                                        trailingIcon = { if (s.filter.sort == order) Icon(Icons.Filled.Check, contentDescription = null) }
                                    )
                                }
                            }
                        }
                    }
                },
                colors = barColors
            )
        },
        floatingActionButton = {
            if (s.session.isLoggedIn) ExtendedFloatingActionButton(
                onClick = onNewBeat,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Новый бит") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        },
        contentWindowInsets = WindowInsets(0)
    ) { padding ->
        if (!s.session.isLoggedIn) {
            EmptyState(
                title = "Вы вошли как гость",
                text = "Гость может играть на секвенсоре и пэдах. Чтобы сохранять биты, войдите в аккаунт.",
                modifier = Modifier.padding(padding)
            ) { Button(onClick = onLogin) { Text("Войти") } }
            return@Scaffold
        }
        // Сетка с адаптивным числом колонок: 1 на телефоне, 2–3 в альбомной ориентации/на планшете
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 320.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    if (refreshing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom = 8.dp))
                    if (s.offline) OfflineBanner(Modifier.padding(bottom = 8.dp))
                    OutlinedTextField(
                        value = s.filter.query,
                        onValueChange = vm::setQuery,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Поиск по названию или жанру") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (s.filter.query.isNotEmpty()) IconButton(onClick = { vm.setQuery("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Очистить поиск")
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    LazyRow(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { FilterChip(selected = s.filter.genreId == null, onClick = { vm.setGenre(null) }, label = { Text("Все") }) }
                        items(s.genres) { g ->
                            FilterChip(selected = s.filter.genreId == g.id, onClick = { vm.setGenre(g.id) }, label = { Text(g.name) })
                        }
                    }
                    Text(
                        "Найдено: ${s.items.size} из ${s.total} · ${s.filter.sort.title}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (s.items.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    if (s.total == 0) EmptyState("Пока нет битов", "Соберите паттерн в секвенсоре и сохраните его")
                    else EmptyState("Ничего не найдено", "Измените запрос или фильтр")
                }
            }
            items(s.items, key = { it.localId }) { beat -> BeatCard(beat) { onOpen(beat.localId) } }
        }
    }
}

@Composable
private fun BeatCard(beat: Beat, onClick: () -> Unit) {
    DaivyCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(beat.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(beat.genreName, "${beat.bpm} BPM", formatDate(beat.updatedAt)).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                if (beat.isSynced) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                contentDescription = if (beat.isSynced) "Синхронизирован" else "Ждёт отправки на сервер",
                tint = if (beat.isSynced) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        PatternPreview(beat.pattern, Modifier.fillMaxWidth())
    }
}

/** Карточка бита: прослушивание, открытие в секвенсоре, изменение, экспорт и удаление. */
@Composable
fun BeatDetailScreen(localId: Long, onBack: () -> Unit, onOpenInEditor: () -> Unit, onEdit: () -> Unit) {
    val vm = appViewModel(key = "detail_$localId") {
        BeatDetailViewModel(localId, it.beatRepository, it.editor, it.sequencer, it.wavExporter)
    }
    val beat by vm.beat.collectAsStateWithLifecycle()
    val previewing by vm.previewing.collectAsStateWithLifecycle()
    val exporting by vm.exporting.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var confirmDelete by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(beat?.title ?: "Бит", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") } },
                actions = {
                    IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Изменить") }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "Удалить") }
                },
                colors = barColors
            )
        },
        contentWindowInsets = WindowInsets(0)
    ) { padding ->
        val b = beat
        if (b == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 640.dp)) {
                DaivyCard(Modifier.fillMaxWidth()) { PatternPreview(b.pattern, Modifier.fillMaxWidth(), cell = 14.dp) }
                Spacer(Modifier.height(12.dp))
                DaivyCard(Modifier.fillMaxWidth()) {
                    InfoRow("Жанр", b.genreName ?: "Без жанра")
                    InfoRow("Темп", "${b.bpm} BPM")
                    InfoRow("Свинг", "${b.swing}%")
                    InfoRow("Ударов в паттерне", "${b.pattern.hitCount}")
                    InfoRow("Создан", formatDate(b.createdAt))
                    InfoRow("Изменён", formatDate(b.updatedAt))
                    InfoRow("Синхронизация", if (b.isSynced) "На сервере" else "Ждёт отправки", last = true)
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = vm::togglePreview,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(if (previewing) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (previewing) "Остановить" else "Прослушать", fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { vm.openInEditor(); onOpenInEditor() }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(Icons.Filled.GridOn, contentDescription = null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("В секвенсор")
                    }
                    OutlinedButton(
                        onClick = { vm.exportWav(context) },
                        enabled = !exporting,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        if (exporting) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Filled.FileDownload, contentDescription = null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Экспорт WAV")
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить бит?") },
            text = { Text("«${beat?.title}» будет удалён с телефона и с сервера. Отменить это нельзя.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; vm.delete(onBack) }) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } }
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String, last: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.Medium)
    }
    if (!last) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** Создание нового бита (из секвенсора) или изменение названия/жанра/темпа существующего. */
@Composable
fun BeatEditScreen(localId: Long, onBack: () -> Unit) {
    val vm = appViewModel(key = "edit_$localId") {
        BeatEditViewModel(localId, it.beatRepository, it.genreRepository, it.editor)
    }
    val s by vm.state.collectAsStateWithLifecycle()
    val genres by vm.genres.collectAsStateWithLifecycle()
    var genreMenu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (vm.isNew) "Сохранить бит" else "Изменить бит") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") } },
                colors = barColors
            )
        },
        contentWindowInsets = WindowInsets(0)
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 520.dp)) {
                FormField(s.title, vm::setTitle, "Название", error = s.errors["title"])

                ExposedDropdownMenuBox(expanded = genreMenu, onExpandedChange = { genreMenu = it }) {
                    OutlinedTextField(
                        value = genres.firstOrNull { it.id == s.genreId }?.name ?: "Без жанра",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Жанр") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = genreMenu) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, true).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = genreMenu, onDismissRequest = { genreMenu = false }) {
                        DropdownMenuItem(text = { Text("Без жанра") }, onClick = { vm.setGenre(null); genreMenu = false })
                        genres.forEach { g ->
                            DropdownMenuItem(text = { Text(g.name) }, onClick = { vm.setGenre(g.id); genreMenu = false })
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                FormField(s.bpm, vm::setBpm, "Темп, BPM (${Validators.MIN_BPM}–${Validators.MAX_BPM})", error = s.errors["bpm"], keyboardType = KeyboardType.Number)
                Text("Свинг: ${s.swing}%", style = MaterialTheme.typography.labelLarge)
                Slider(value = s.swing.toFloat(), onValueChange = { vm.setSwing(it.toInt()) }, valueRange = 0f..Validators.MAX_SWING.toFloat())
                s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 6.dp)) }
                Spacer(Modifier.height(16.dp))
                PrimaryButton("Сохранить", { vm.save(onBack) }, loading = s.saving, enabled = s.loaded)
            }
        }
    }
}
