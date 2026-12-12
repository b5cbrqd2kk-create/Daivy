package ru.brodsky.daivy.data.local

import android.content.Context
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ru.brodsky.daivy.domain.model.ThemeMode
import ru.brodsky.daivy.domain.model.User

/** Настройки напоминаний. */
data class ReminderSettings(val enabled: Boolean, val hour: Int, val minute: Int)

/**
 * Небольшие настройки в SharedPreferences: токен входа, данные пользователя,
 * режим гостя, тема и время напоминаний.
 */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("daivy_settings", Context.MODE_PRIVATE)
    private val gson = Gson()

    var token: String?
        get() = prefs.getString("token", null)
        set(value) = prefs.edit().putString("token", value).apply()

    var user: User?
        get() = prefs.getString("user", null)?.let { runCatching { gson.fromJson(it, User::class.java) }.getOrNull() }
        set(value) = prefs.edit().putString("user", value?.let { gson.toJson(it) }).apply()

    var isGuest: Boolean
        get() = prefs.getBoolean("guest", false)
        set(value) = prefs.edit().putBoolean("guest", value).apply()

    private val _theme = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString("theme", ThemeMode.SYSTEM.name)!!) }.getOrDefault(ThemeMode.SYSTEM)
    )
    val theme: StateFlow<ThemeMode> = _theme.asStateFlow()

    fun setTheme(mode: ThemeMode) {
        prefs.edit().putString("theme", mode.name).apply()
        _theme.value = mode
    }

    private val _reminder = MutableStateFlow(
        ReminderSettings(
            enabled = prefs.getBoolean("reminder_on", false),
            hour = prefs.getInt("reminder_hour", 20),
            minute = prefs.getInt("reminder_minute", 0)
        )
    )
    val reminder: StateFlow<ReminderSettings> = _reminder.asStateFlow()

    fun setReminder(settings: ReminderSettings) {
        prefs.edit()
            .putBoolean("reminder_on", settings.enabled)
            .putInt("reminder_hour", settings.hour)
            .putInt("reminder_minute", settings.minute)
            .apply()
        _reminder.value = settings
    }
}
