package ru.brodsky.daivy.ui.profile

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.brodsky.daivy.data.local.AvatarStore
import ru.brodsky.daivy.data.local.ReminderSettings
import ru.brodsky.daivy.data.local.SettingsStore
import ru.brodsky.daivy.data.remote.AppException
import ru.brodsky.daivy.domain.logic.Validators
import ru.brodsky.daivy.domain.model.ThemeMode
import ru.brodsky.daivy.domain.repository.AuthRepository
import ru.brodsky.daivy.domain.repository.BeatRepository
import ru.brodsky.daivy.domain.repository.SessionState
import ru.brodsky.daivy.notifications.ReminderScheduler

/** Профиль и настройки: аватар, имя, тема, напоминания, выход. */
class ProfileViewModel(
    private val auth: AuthRepository,
    private val settings: SettingsStore,
    private val avatars: AvatarStore,
    private val reminders: ReminderScheduler,
    beats: BeatRepository
) : ViewModel() {

    val session: StateFlow<SessionState> = auth.session
    val theme: StateFlow<ThemeMode> = settings.theme
    val reminder: StateFlow<ReminderSettings> = settings.reminder
    val avatarVersion: StateFlow<Int> = avatars.version
    val beats = beats.beats

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    init {
        // подтягиваем актуальную роль с сервера (вдруг пользователя сделали администратором)
        viewModelScope.launch { auth.refreshProfile() }
    }

    fun loadAvatar(login: String): Bitmap? = avatars.load(login)

    fun setAvatarFromGallery(uri: Uri) {
        val login = session.value.user?.login ?: return
        viewModelScope.launch(Dispatchers.IO) { avatars.saveFromUri(login, uri) }
    }

    fun setAvatarFromCamera(bitmap: Bitmap) {
        val login = session.value.user?.login ?: return
        viewModelScope.launch(Dispatchers.IO) { avatars.saveBitmap(login, bitmap) }
    }

    fun removeAvatar() {
        val login = session.value.user?.login ?: return
        avatars.remove(login)
    }

    fun rename(name: String) {
        Validators.displayName(name)?.let { error -> _messages.tryEmit(error); return }
        viewModelScope.launch {
            try {
                auth.updateDisplayName(name)
                _messages.emit("Имя обновлено")
            } catch (e: AppException) {
                _messages.emit(e.message ?: "Ошибка")
            }
        }
    }

    fun setTheme(mode: ThemeMode) = settings.setTheme(mode)

    fun setReminderEnabled(enabled: Boolean) {
        val r = reminder.value.copy(enabled = enabled)
        settings.setReminder(r)
        if (enabled) reminders.schedule(r.hour, r.minute) else reminders.cancel()
    }

    fun setReminderTime(hour: Int, minute: Int) {
        val r = reminder.value.copy(hour = hour, minute = minute)
        settings.setReminder(r)
        if (r.enabled) reminders.schedule(hour, minute)
    }

    fun testReminder() = reminders.showNow()

    fun logout() = auth.logout()

}
