@file:OptIn(ExperimentalMaterial3Api::class)

package ru.brodsky.daivy.ui.pads

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.brodsky.daivy.domain.model.Track
import ru.brodsky.daivy.ui.components.appViewModel
import ru.brodsky.daivy.ui.sequencer.sequencerViewModelFactory
import ru.brodsky.daivy.ui.theme.LocalDaivyColors

/** Живой режим: 6 пэдов, метроном и запись ударов в паттерн по сетке. */
@Composable
fun PadsScreen() {
    val vm = appViewModel(key = "pads") { sequencerViewModelFactory(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    val step by vm.currentStep.collectAsStateWithLifecycle()
    val playing by vm.isPlaying.collectAsStateWithLifecycle()
    var recording by remember { mutableStateOf(false) }
    val accent = LocalDaivyColors.current.accent

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Пэды", fontWeight = FontWeight.Bold)
                        Text(s.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    FilterChip(
                        selected = recording,
                        onClick = { recording = !recording; vm.recording = recording },
                        label = { Text(if (recording) "Запись" else "Запись выкл") },
                        leadingIcon = { Icon(Icons.Filled.FiberManualRecord, contentDescription = null, Modifier.size(14.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = accent
                        ),
                        modifier = Modifier.padding(end = 12.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        contentWindowInsets = WindowInsets(0)
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Метроном: 4 точки — четыре доли такта
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${s.bpm} BPM", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(16.dp))
                for (beat in 0 until 4) {
                    val active = step >= 0 && step / 4 == beat
                    Box(
                        Modifier.padding(horizontal = 4.dp).size(12.dp).clip(CircleShape)
                            .background(if (active) accent else MaterialTheme.colorScheme.outlineVariant)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            BoxWithConstraints(Modifier.fillMaxWidth().widthIn(max = 560.dp)) {
                val columns = if (maxWidth >= 500.dp) 3 else 2
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Track.entries.chunked(columns).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { track -> Pad(track.title, Modifier.weight(1f)) { vm.hitPad(track.ordinal) } }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            FilledIconButton(
                onClick = vm::togglePlay,
                modifier = Modifier.size(64.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = if (playing) "Стоп" else "Играть", Modifier.size(32.dp))
            }
            Text(
                if (recording) "Включите воспроизведение и нажимайте пэды — удары попадут в паттерн на ближайший шаг"
                else "Нажимайте пэды, чтобы играть вживую. Включите «Запись», чтобы добавить удары в паттерн",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}

/** Один пэд: подсвечивается акцентом в момент нажатия. */
@Composable
private fun Pad(title: String, modifier: Modifier, onHit: () -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    val c = LocalDaivyColors.current
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier
            .aspectRatio(1.15f)
            .clip(shape)
            .background(if (pressed) c.accent else MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, if (pressed) c.accent else MaterialTheme.colorScheme.outlineVariant, shape)
            .pointerInput(Unit) {
                // звук срабатывает в момент касания, а не при отпускании — так ритм точнее
                detectTapGestures(onPress = {
                    pressed = true
                    onHit()
                    tryAwaitRelease()
                    pressed = false
                })
            },
        contentAlignment = Alignment.BottomStart
    ) {
        Text(
            title,
            modifier = Modifier.padding(12.dp),
            fontWeight = FontWeight.SemiBold,
            color = if (pressed) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        )
    }
}

