package ru.brodsky.daivy.di

import android.content.Context
import ru.brodsky.daivy.BuildConfig
import ru.brodsky.daivy.audio.PatternEditor
import ru.brodsky.daivy.audio.Sequencer
import ru.brodsky.daivy.audio.SoundBank
import ru.brodsky.daivy.audio.WavExporter
import ru.brodsky.daivy.data.local.AvatarStore
import ru.brodsky.daivy.data.local.BeatLocalDataSource
import ru.brodsky.daivy.data.local.DaivyDatabase
import ru.brodsky.daivy.data.local.GenreLocalDataSource
import ru.brodsky.daivy.data.local.SettingsStore
import ru.brodsky.daivy.data.remote.ApiClient
import ru.brodsky.daivy.data.repository.AdminRepositoryImpl
import ru.brodsky.daivy.data.repository.AuthRepositoryImpl
import ru.brodsky.daivy.data.repository.BeatRepositoryImpl
import ru.brodsky.daivy.data.repository.GenreRepositoryImpl
import ru.brodsky.daivy.domain.repository.AdminRepository
import ru.brodsky.daivy.domain.repository.AuthRepository
import ru.brodsky.daivy.domain.repository.BeatRepository
import ru.brodsky.daivy.domain.repository.GenreRepository
import ru.brodsky.daivy.notifications.ReminderScheduler

/**
 * Контейнер зависимостей (ручной DI): создаёт все объекты приложения в одном месте.
 * ViewModel получают отсюда только интерфейсы репозиториев.
 */
class AppContainer(context: Context) {
    val settings = SettingsStore(context)
    private val api = ApiClient.create(BuildConfig.BASE_URL) { settings.token }
    private val database = DaivyDatabase(context)

    val soundBank = SoundBank(context)
    val sequencer = Sequencer(soundBank)
    val editor = PatternEditor()
    val wavExporter = WavExporter(context)
    val avatars = AvatarStore(context)
    val reminders = ReminderScheduler(context)

    val authRepository: AuthRepository = AuthRepositoryImpl(api, settings) {
        // при выходе останавливаем звук и сбрасываем редактор
        sequencer.stop()
        editor.newBeat()
    }
    val beatRepository: BeatRepository = BeatRepositoryImpl(api, BeatLocalDataSource(database), settings)
    val genreRepository: GenreRepository = GenreRepositoryImpl(api, GenreLocalDataSource(database))
    val adminRepository: AdminRepository = AdminRepositoryImpl(api)
}
