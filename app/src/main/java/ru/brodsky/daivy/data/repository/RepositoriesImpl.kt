package ru.brodsky.daivy.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ru.brodsky.daivy.data.local.BeatLocalDataSource
import ru.brodsky.daivy.data.local.GenreLocalDataSource
import ru.brodsky.daivy.data.local.SettingsStore
import ru.brodsky.daivy.data.remote.ApiClient
import ru.brodsky.daivy.data.remote.AppException
import ru.brodsky.daivy.data.remote.BeatDto
import ru.brodsky.daivy.data.remote.BeatRequest
import ru.brodsky.daivy.data.remote.BlockRequest
import ru.brodsky.daivy.data.remote.DaivyApi
import ru.brodsky.daivy.data.remote.GenreRequest
import ru.brodsky.daivy.data.remote.LoginRequest
import ru.brodsky.daivy.data.remote.OfflineException
import ru.brodsky.daivy.data.remote.RegisterRequest
import ru.brodsky.daivy.data.remote.ResetPasswordRequest
import ru.brodsky.daivy.data.remote.RoleRequest
import ru.brodsky.daivy.data.remote.UpdateProfileRequest
import ru.brodsky.daivy.data.remote.toDomain
import ru.brodsky.daivy.domain.model.Beat
import ru.brodsky.daivy.domain.model.Genre
import ru.brodsky.daivy.domain.model.Pattern
import ru.brodsky.daivy.domain.model.User
import ru.brodsky.daivy.domain.model.Volumes
import ru.brodsky.daivy.domain.repository.AdminRepository
import ru.brodsky.daivy.domain.repository.AuthRepository
import ru.brodsky.daivy.domain.repository.BeatRepository
import ru.brodsky.daivy.domain.repository.GenreRepository
import ru.brodsky.daivy.domain.repository.SessionState

class AuthRepositoryImpl(
    private val api: DaivyApi,
    private val settings: SettingsStore,
    private val onLogout: () -> Unit
) : AuthRepository {

    private val _session = MutableStateFlow(SessionState(settings.user, settings.isGuest))
    override val session: StateFlow<SessionState> = _session.asStateFlow()

    private fun startSession(token: String, user: User) {
        settings.token = token
        settings.user = user
        settings.isGuest = false
        _session.value = SessionState(user, isGuest = false)
    }

    override suspend fun login(login: String, password: String): User {
        val r = ApiClient.call { api.login(LoginRequest(login.trim(), password)) }
        return r.user.toDomain().also { startSession(r.token, it) }
    }

    override suspend fun register(
        login: String, password: String, displayName: String, question: String, answer: String
    ): User {
        val r = ApiClient.call {
            api.register(RegisterRequest(login.trim(), password, displayName.trim(), question.trim(), answer.trim()))
        }
        return r.user.toDomain().also { startSession(r.token, it) }
    }

    override suspend fun secretQuestion(login: String): String =
        ApiClient.call { api.question(login.trim()) }.question

    override suspend fun resetPassword(login: String, answer: String, newPassword: String) {
        ApiClient.call { api.reset(ResetPasswordRequest(login.trim(), answer, newPassword)) }
    }

    override suspend fun updateDisplayName(name: String): User {
        val user = ApiClient.call { api.updateMe(UpdateProfileRequest(name.trim())) }.toDomain()
        settings.user = user
        _session.value = _session.value.copy(user = user)
        return user
    }

    /** Обновляет роль и статус пользователя с сервера (например, если его сделали админом). */
    override suspend fun refreshProfile() {
        if (settings.token == null) return
        try {
            val user = ApiClient.call { api.me() }.toDomain()
            settings.user = user
            _session.value = _session.value.copy(user = user)
        } catch (e: AppException) {
            // 401/403 — токен больше не действует или аккаунт заблокирован: выходим
            if (e.code == 401 || e.code == 403) logout()
        }
    }

    override fun continueAsGuest() {
        settings.token = null
        settings.user = null
        settings.isGuest = true
        _session.value = SessionState(null, isGuest = true)
    }

    override fun logout() {
        settings.token = null
        settings.user = null
        settings.isGuest = false
        _session.value = SessionState(null, isGuest = false)
        onLogout()
    }
}

class BeatRepositoryImpl(
    private val api: DaivyApi,
    private val local: BeatLocalDataSource,
    private val settings: SettingsStore
) : BeatRepository {

    private val _beats = MutableStateFlow<List<Beat>>(emptyList())
    override val beats: StateFlow<List<Beat>> = _beats.asStateFlow()

    private val _offline = MutableStateFlow(false)
    override val isOffline: StateFlow<Boolean> = _offline.asStateFlow()

    private val mutex = Mutex() // чтобы две синхронизации не шли одновременно

    private val owner: String? get() = settings.user?.login

    private fun reload() {
        _beats.value = owner?.let { local.visibleBeats(it) } ?: emptyList()
    }

    override suspend fun sync() = withContext(Dispatchers.IO) {
        val owner = owner ?: run { _beats.value = emptyList(); return@withContext }
        reload() // сразу показываем то, что уже есть на телефоне
        mutex.withLock {
            try {
                pushPending(owner)
                val remote = ApiClient.call { api.beats() }.map { it.toDomain() }
                local.mergeFromServer(owner, remote)
                _offline.value = false
            } catch (e: OfflineException) {
                _offline.value = true
            }
        }
        reload()
    }

    /** Отправляет на сервер все локальные изменения, сделанные без сети. */
    private suspend fun pushPending(owner: String) {
        for (item in local.pending(owner)) {
            val beat = item.beat
            try {
                when {
                    item.deleted -> {
                        beat.serverId?.let { id -> ApiClient.call { api.deleteBeat(id) } }
                        local.hardDelete(beat.localId)
                    }
                    beat.serverId == null -> {
                        val created = ApiClient.call { api.createBeat(beat.toRequest()) }
                        local.markSynced(beat.localId, created.id)
                    }
                    else -> {
                        ApiClient.call { api.updateBeat(beat.serverId, beat.toRequest()) }
                        local.markSynced(beat.localId, beat.serverId)
                    }
                }
            } catch (e: OfflineException) {
                throw e
            } catch (e: AppException) {
                // 404: бит уже удалён на сервере — просто убираем локальную копию
                if (e.code == 404) local.hardDelete(beat.localId) else throw e
            }
        }
    }

    override suspend fun get(localId: Long): Beat? = withContext(Dispatchers.IO) { local.get(localId)?.beat }

    override suspend fun save(beat: Beat): Long = withContext(Dispatchers.IO) {
        val owner = owner ?: throw AppException("Войдите в аккаунт, чтобы сохранять биты")
        val now = System.currentTimeMillis()
        val id = if (beat.localId == 0L) {
            local.insert(owner, beat.copy(createdAt = now, updatedAt = now), dirty = true)
        } else {
            local.update(owner, beat.copy(updatedAt = now), dirty = true)
            beat.localId
        }
        reload()
        sync() // пытаемся сразу отправить на сервер; без сети бит останется в очереди
        id
    }

    override suspend fun delete(localId: Long) = withContext(Dispatchers.IO) {
        val item = local.get(localId) ?: return@withContext
        if (item.beat.serverId == null) local.hardDelete(localId) else local.markDeleted(localId)
        reload()
        sync()
    }

    private fun Beat.toRequest() = BeatRequest(
        title = title, genreId = genreId, bpm = bpm, swing = swing,
        pattern = pattern.encode(), volumes = Volumes.encode(volumes)
    )

    private fun BeatDto.toDomain() = Beat(
        localId = 0, serverId = id, title = title, genreId = genreId, genreName = genreName,
        bpm = bpm, swing = swing, pattern = Pattern.decode(pattern), volumes = Volumes.decode(volumes),
        createdAt = createdAt, updatedAt = updatedAt, isSynced = true
    )
}

class GenreRepositoryImpl(
    private val api: DaivyApi,
    private val local: GenreLocalDataSource
) : GenreRepository {

    private val _genres = MutableStateFlow<List<Genre>>(emptyList())
    override val genres: StateFlow<List<Genre>> = _genres.asStateFlow()

    override suspend fun refresh() = withContext(Dispatchers.IO) {
        _genres.value = local.all()
        try {
            val remote = ApiClient.call { api.genres() }.map { Genre(it.id, it.name) }
            local.replaceAll(remote)
            _genres.value = remote
        } catch (_: OfflineException) {
            // остаёмся с кэшем
        }
    }

    override suspend fun add(name: String) {
        ApiClient.call { api.addGenre(GenreRequest(name.trim())) }
        refresh()
    }

    override suspend fun delete(id: Int) {
        ApiClient.call { api.deleteGenre(id) }
        refresh()
    }
}

class AdminRepositoryImpl(private val api: DaivyApi) : AdminRepository {
    override suspend fun users(): List<User> = ApiClient.call { api.users() }.map { it.toDomain() }

    override suspend fun setBlocked(userId: Int, blocked: Boolean): User =
        ApiClient.call { api.block(userId, BlockRequest(blocked)) }.toDomain()

    override suspend fun setRole(userId: Int, admin: Boolean): User =
        ApiClient.call { api.role(userId, RoleRequest(if (admin) "ADMIN" else "USER")) }.toDomain()
}
