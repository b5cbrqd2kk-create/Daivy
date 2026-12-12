@file:OptIn(ExperimentalMaterial3Api::class)

package ru.brodsky.daivy.ui.sequencer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.brodsky.daivy.audio.EditorState
import ru.brodsky.daivy.domain.logic.Validators
import ru.brodsky.daivy.domain.model.Track
import ru.brodsky.daivy.ui.components.DaivyCard
import ru.brodsky.daivy.ui.components.appViewModel
import ru.brodsky.daivy.ui.theme.LocalDaivyColors

fun sequencerViewModelFactory(c: ru.brodsky.daivy.di.AppContainer) =
    SequencerViewModel(c.editor, c.sequencer, c.soundBank, c.beatRepository, c.authRepository)

/** Главный экран: сетка шагов, темп, свинг и управление воспроизведением. */
@Composable
fun SequencerScreen(onSaveNew: () -> Unit, onNeedLogin: () -> Unit) {
    val vm = appViewModel(key = "sequencer") { sequencerViewModelFactory(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    val step by vm.currentStep.collectAsStateWithLifecycle()
    val playing by vm.isPlaying.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var volumeTrack by remember { mutableStateOf<Int?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                        Text(
                            when {
                                s.isNew -> "Не сохранён"
                                s.hasChanges -> "Есть несохранённые изменения"
                                else -> "Сохранено" + (s.genreName?.let { " · $it" } ?: "")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = vm::newBeat) { Icon(Icons.Outlined.Add, contentDescription = "Новый бит") }
                    IconButton(onClick = { confirmClear = true }) { Icon(Icons.Filled.Delete, contentDescription = "Очистить") }
                    IconButton(onClick = {
                        when {
                            !session.isLoggedIn -> onNeedLogin()
                            s.isNew -> onSaveNew()
                            else -> vm.saveExisting()
                        }
                    }) { Icon(Icons.Filled.Save, contentDescription = "Сохранить") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0)
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
        ) {
            TempoRow(s, vm::setBpm, vm::setSwing)
            Spacer(Modifier.height(16.dp))
            StepGrid(
                state = s,
                currentStep = step,
                onToggle = vm::toggleStep,
                onTrackClick = { volumeTrack = it }
            )
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                FilledIconButton(
                    onClick = vm::togglePlay,
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(
                        if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = if (playing) "Стоп" else "Играть",
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
            Text(
                "Нажмите на название дорожки, чтобы изменить её громкость",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }

    volumeTrack?.let { t ->
        var value by remember(t) { mutableIntStateOf(s.volumes[t]) }
        AlertDialog(
            onDismissRequest = { volumeTrack = null },
            title = { Text("Громкость: ${Track.entries[t].title}") },
            text = {
                Column {
                    Text("$value%", style = MaterialTheme.typography.headlineSmall)
                    Slider(value = value.toFloat(), onValueChange = { value = it.toInt() }, valueRange = 0f..100f)
                }
            },
            confirmButton = { TextButton(onClick = { vm.setVolume(t, value); volumeTrack = null }) { Text("Готово") } },
            dismissButton = { TextButton(onClick = { volumeTrack = null }) { Text("Отмена") } }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Очистить паттерн?") },
            text = { Text("Все шаги будут выключены.") },
            confirmButton = { TextButton(onClick = { vm.clear(); confirmClear = false }) { Text("Очистить") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Отмена") } }
        )
    }
}

/** Карточки темпа и свинга. */
@Composable
private fun TempoRow(s: EditorState, onBpm: (Int) -> Unit, onSwing: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DaivyCard(Modifier.weight(1f)) {
            Text("Темп, BPM", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onBpm(s.bpm - 1) }, enabled = s.bpm > Validators.MIN_BPM) {
                    Icon(Icons.Filled.Remove, contentDescription = "Медленнее")
                }
                Text(
                    "${s.bpm}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                IconButton(onClick = { onBpm(s.bpm + 1) }, enabled = s.bpm < Validators.MAX_BPM) {
                    Icon(Icons.Filled.Add, contentDescription = "Быстрее")
                }
            }
        }
        DaivyCard(Modifier.weight(1f)) {
            Text("Свинг: ${s.swing}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                value = s.swing.toFloat(),
                onValueChange = { onSwing(it.toInt()) },
                valueRange = 0f..Validators.MAX_SWING.toFloat(),
                modifier = Modifier.height(48.dp)
            )
        }
    }
}

/**
 * Сетка 6×16. В портретной ориентации шаги листаются свайпом: две страницы по 8 шагов,
 * названия дорожек при этом стоят на месте. На широком экране (альбомная ориентация, планшет)
 * видны сразу все 16 шагов.
 */
@Composable
private fun StepGrid(state: EditorState, currentStep: Int, onToggle: (Int, Int) -> Unit, onTrackClick: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 600.dp
        val gap = if (wide) 4.dp else 6.dp
        val labelWidth = 76.dp
        val stepsVisible = if (wide) 16 else 8
        // размер клетки считаем из ширины экрана, чтобы подписи и клетки были одной высоты
        val cell = (maxWidth - labelWidth - gap * stepsVisible) / stepsVisible
        val pager = rememberPagerState(pageCount = { if (wide) 1 else 2 })

        // во время воспроизведения сетка сама перелистывается вслед за текущим шагом
        // (ключ — номер страницы, а не шаг: так анимация не прерывается на каждом шаге)
        val followPage = if (!wide && currentStep >= 0) currentStep / 8 else -1
        LaunchedEffect(followPage) {
            if (followPage >= 0) pager.animateScrollToPage(followPage)
        }
        // если перелистывание остановилось на полпути — доводим до ближайшей страницы
        LaunchedEffect(pager.isScrollInProgress) {
            if (!pager.isScrollInProgress && pager.currentPageOffsetFraction != 0f) {
                pager.animateScrollToPage(pager.currentPage)
            }
        }

        Column {
            Row {
                // названия дорожек (не листаются)
                Column(Modifier.width(labelWidth), verticalArrangement = Arrangement.spacedBy(gap)) {
                    Track.entries.forEachIndexed { t, track ->
                        Column(
                            Modifier.height(cell).fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onTrackClick(t) },
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(track.title, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            // тонкая полоска показывает громкость дорожки
                            Box(Modifier.padding(top = 3.dp, end = 12.dp).fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.outlineVariant)) {
                                Box(Modifier.fillMaxWidth(state.volumes[t] / 100f).height(3.dp).background(MaterialTheme.colorScheme.onSurfaceVariant))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.width(gap))
                // клетки шагов: страницы листаются свайпом
                HorizontalPager(state = pager, modifier = Modifier.weight(1f), pageSpacing = gap) { page ->
                    val range = if (wide) 0 until 16 else (page * 8) until (page * 8 + 8)
                    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                        Track.entries.forEachIndexed { t, _ ->
                            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                                for (stepIndex in range) {
                                    StepCell(
                                        on = state.pattern.isOn(t, stepIndex),
                                        current = stepIndex == currentStep,
                                        altBeat = (stepIndex / 4) % 2 == 1,
                                        modifier = Modifier.size(cell),
                                        onClick = { onToggle(t, stepIndex) }
                                    )
                                }
                            }
                        }
                        // индикатор текущего шага под сеткой
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            for (stepIndex in range) {
                                Box(
                                    Modifier.width(cell).height(4.dp).clip(RoundedCornerShape(2.dp))
                                        .background(if (stepIndex == currentStep) LocalDaivyColors.current.accent else MaterialTheme.colorScheme.outlineVariant)
                                )
                            }
                        }
                    }
                }
            }
            if (!wide) {
                // точки-страницы и подсказка про свайп
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(2) { i ->
                        Box(
                            Modifier.padding(horizontal = 4.dp).size(if (pager.currentPage == i) 10.dp else 8.dp).clip(CircleShape)
                                .background(if (pager.currentPage == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (pager.currentPage == 0) "Шаги 1–8 · листайте влево" else "Шаги 9–16 · листайте вправо",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StepCell(on: Boolean, current: Boolean, altBeat: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalDaivyColors.current
    val fill = when {
        on && current -> c.accent
        on -> c.stepOn
        altBeat -> c.stepOffAlt
        else -> c.stepOff
    }
    Box(
        modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(fill)
            .then(if (current) Modifier.border(2.dp, c.accent, RoundedCornerShape(8.dp)) else Modifier)
            .clickable(onClick = onClick)
    )
}
