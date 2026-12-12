package ru.brodsky.daivy

import android.app.Application
import ru.brodsky.daivy.di.AppContainer

/** Класс приложения: создаёт контейнер зависимостей и канал уведомлений. */
class DaivyApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.reminders.createChannel()
        val reminder = container.settings.reminder.value
        if (reminder.enabled) container.reminders.schedule(reminder.hour, reminder.minute)
    }
}
