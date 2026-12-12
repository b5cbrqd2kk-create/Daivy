@file:OptIn(ExperimentalMaterial3Api::class)

package ru.brodsky.daivy.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ru.brodsky.daivy.data.remote.AppException
import ru.brodsky.daivy.domain.model.Genre
import ru.brodsky.daivy.domain.model.User
import ru.brodsky.daivy.domain.repository.AdminRepository
import ru.brodsky.daivy.domain.repository.AuthRepository
import ru.brodsky.daivy.domain.repository.GenreRepository
import ru.brodsky.daivy.ui.components.DaivyCard
import ru.brodsky.daivy.ui.components.appViewModel

/** ViewModel панели администратора: пользователи (блокировка, роли) и справочник жанров. */
class AdminViewModel(
    private val admin: AdminRepository,
    private val genres: GenreRepository,
    auth: AuthRepository
) : ViewModel() {
    private val _users = MutableStateFlow<List<User>>(emptyList())
    val users: StateFlow<List<User>> = _users.asStateFlow()
    val genreList: StateFlow<List<Genre>> = genres.genres
    val myId: Int? = auth.session.value.user?.id
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    init { reload() }

    fun reload() = launchAction {
        _users.value = admin.users()
        genres.refresh()
    }

    fun setBlocked(user: User, blocked: Boolean) = launchAction {
        val updated = admin.setBlocked(user.id, blocked)
        _users.value = _users.value.map { if (it.id == updated.id) updated else it }
        _messages.emit(if (blocked) "${user.login} заблокирован" else "${user.login} разблокирован")
    }

    fun toggleAdmin(user: User) = launchAction {
        val updated = admin.setRole(user.id, !user.isAdmin)
        _users.value = _users.value.map { if (it.id == updated.id) updated else it }
    }

    fun addGenre(name: String) = launchAction {
        if (name.isBlank()) { _messages.emit("Введите название жанра"); return@launchAction }
        genres.add(name)
        _messages.emit("Жанр «${name.trim()}» добавлен")
    }

    fun deleteGenre(genre: Genre) = launchAction {
        genres.delete(genre.id)
        _messages.emit("Жанр «${genre.name}» удалён")
    }

    /** Запускает действие с индикатором загрузки и показом ошибки. */
    private fun launchAction(block: suspend () -> Unit) {
        viewModelScope.launch {
            _loading.value = true
            try { block() } catch (e: AppException) { _messages.emit(e.message ?: "Ошибка") } finally { _loading.value = false }
        }
    }
}

@Composable
fun AdminScreen(onBack: () -> Unit) {
    val vm = appViewModel { AdminViewModel(it.adminRepository, it.genreRepository, it.authRepository) }
    val users by vm.users.collectAsStateWithLifecycle()
    val genres by vm.genreList.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var newGenre by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Администрирование") },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
                PrimaryTabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Пользователи (${users.size})") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Жанры (${genres.size})") })
                }
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        contentWindowInsets = WindowInsets(0)
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (tab == 0) {
                items(users, key = { it.id }) { user ->
                    DaivyCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(user.displayName, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "@${user.login} · ${if (user.isAdmin) "администратор" else "пользователь"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (user.id != vm.myId) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(if (user.isBlocked) "Заблокирован" else "Активен", style = MaterialTheme.typography.labelSmall)
                                    Switch(checked = !user.isBlocked, onCheckedChange = { active -> vm.setBlocked(user, !active) })
                                }
                            } else {
                                Text("Это вы", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (user.id != vm.myId) {
                            TextButton(onClick = { vm.toggleAdmin(user) }) {
                                Text(if (user.isAdmin) "Снять права администратора" else "Сделать администратором")
                            }
                        }
                    }
                }
            } else {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newGenre,
                            onValueChange = { newGenre = it },
                            label = { Text("Новый жанр") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        FilledIconButton(onClick = { vm.addGenre(newGenre); newGenre = "" }) {
                            Icon(Icons.Filled.Add, contentDescription = "Добавить жанр")
                        }
                    }
                }
                items(genres, key = { it.id }) { genre ->
                    DaivyCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(genre.name, modifier = Modifier.weight(1f))
                            IconButton(onClick = { vm.deleteGenre(genre) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Удалить жанр", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}
