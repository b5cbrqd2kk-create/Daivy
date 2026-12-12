@file:OptIn(ExperimentalMaterial3Api::class)

package ru.brodsky.daivy.ui.profile

import android.app.TimePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.brodsky.daivy.domain.model.ThemeMode
import ru.brodsky.daivy.ui.components.Avatar
import ru.brodsky.daivy.ui.components.DaivyCard
import ru.brodsky.daivy.ui.components.SectionTitle
import ru.brodsky.daivy.ui.components.appViewModel

@Composable
fun ProfileScreen(onAdmin: () -> Unit, onLogin: () -> Unit) {
    val vm = appViewModel {
        ProfileViewModel(it.authRepository, it.settings, it.avatars, it.reminders, it.beatRepository)
    }
    val session by vm.session.collectAsStateWithLifecycle()
    val theme by vm.theme.collectAsStateWithLifecycle()
    val reminder by vm.reminder.collectAsStateWithLifecycle()
    val avatarVersion by vm.avatarVersion.collectAsStateWithLifecycle()
    val beats by vm.beats.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    var renameDialog by remember { mutableStateOf(false) }
    val user = session.user

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    // Выбор фото из галереи (системный Photo Picker — разрешения не нужны)
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.setAvatarFromGallery(uri)
    }
    // Съёмка фото камерой (возвращает уменьшенный снимок)
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) vm.setAvatarFromCamera(bitmap)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Профиль", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        contentWindowInsets = WindowInsets(0)
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                DaivyCard(Modifier.fillMaxWidth()) {
                    if (user != null) {
                        val bitmap = remember(user.login, avatarVersion) { vm.loadAvatar(user.login)?.asImageBitmap() }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(bitmap, user.displayName, 72.dp)
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(user.displayName, style = MaterialTheme.typography.titleLarge)
                                Text("@${user.login}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                AssistChip(
                                    onClick = {},
                                    label = { Text(if (user.isAdmin) "Администратор" else "Пользователь · битов: ${beats.size}") }
                                )
                            }
                            IconButton(onClick = { renameDialog = true }) { Icon(Icons.Filled.Edit, contentDescription = "Изменить имя") }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp)); Text("Галерея")
                            }
                            OutlinedButton(onClick = { camera.launch(null) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp)); Text("Камера")
                            }
                        }
                        if (bitmap != null) TextButton(onClick = vm::removeAvatar) { Text("Удалить фото") }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(null, "Г", 64.dp)
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Гость", style = MaterialTheme.typography.titleLarge)
                                Text("Биты не сохраняются", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onLogin, modifier = Modifier.fillMaxWidth()) { Text("Войти или зарегистрироваться") }
                    }
                }

                if (user?.isAdmin == true) {
                    SectionTitle("Администрирование")
                    DaivyCard(Modifier.fillMaxWidth(), onClick = onAdmin) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Панель администратора", fontWeight = FontWeight.SemiBold)
                                Text("Пользователи и жанры", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                SectionTitle("Оформление")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { i, mode ->
                        SegmentedButton(
                            selected = theme == mode,
                            onClick = { vm.setTheme(mode) },
                            shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size)
                        ) { Text(mode.title) }
                    }
                }

                SectionTitle("Напоминания")
                DaivyCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Ежедневное напоминание", fontWeight = FontWeight.Medium)
                            Text("«Пора сделать новый бит»", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = reminder.enabled, onCheckedChange = vm::setReminderEnabled)
                    }
                    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Время", modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            TimePickerDialog(context, { _, h, m -> vm.setReminderTime(h, m) }, reminder.hour, reminder.minute, true).show()
                        }) { Text("%02d:%02d".format(reminder.hour, reminder.minute), style = MaterialTheme.typography.titleMedium) }
                    }
                    TextButton(onClick = vm::testReminder) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp)); Text("Показать пример уведомления")
                    }
                }

                Spacer(Modifier.height(20.dp))
                if (user != null || session.isGuest) {
                    OutlinedButton(onClick = vm::logout, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (user != null) "Выйти из аккаунта" else "Выйти из гостевого режима")
                    }
                }
                Text(
                    "Daivy 1.0 · Бродский И.А., 406-ИС-23",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp).align(Alignment.CenterHorizontally)
                )
            }
        }
    }

    if (renameDialog && user != null) {
        var name by remember { mutableStateOf(user.displayName) }
        AlertDialog(
            onDismissRequest = { renameDialog = false },
            title = { Text("Имя") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { vm.rename(name); renameDialog = false }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = { renameDialog = false }) { Text("Отмена") } }
        )
    }
}
