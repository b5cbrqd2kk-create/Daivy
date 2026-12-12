package ru.brodsky.daivy.server

import ru.brodsky.daivy.server.db.BeatRepository
import ru.brodsky.daivy.server.db.GenreRepository
import ru.brodsky.daivy.server.db.UserRepository
import ru.brodsky.daivy.server.model.BeatInput
import ru.brodsky.daivy.server.model.RegisterRequest
import ru.brodsky.daivy.server.service.AuthService

/**
 * Демо-данные для показа на защите: пользователь igor / beat123 с несколькими битами.
 * Создаются только один раз — если такого пользователя ещё нет.
 */
object DemoData {
    fun seed(auth: AuthService, users: UserRepository, genres: GenreRepository, beats: BeatRepository) {
        if (users.findByLogin("igor") != null) return
        val (_, user) = auth.register(
            RegisterRequest("igor", "beat123", "Игорь Бродский", "Любимый музыкальный жанр?", "трэп")
        )
        fun genre(name: String) = genres.findByName(name)?.id
        val demo = listOf(
            BeatInput("Ночной трэп", genre("Трэп"), 140, 12,
                "1000000010100000;0000100000001000;1010101010111010;0000000000000010;0000100000001000;1000000000100000",
                "85,80,60,55,70,90"),
            BeatInput("Дождь в спальнике", genre("Лоу-фай"), 82, 30,
                "1000000110000000;0000100000001000;1010101010101010;0000000000000000;0000000000000100;0000000000000000",
                "75,70,50,40,60,0"),
            BeatInput("Скользящий 808", genre("Дрилл"), 144, 0,
                "1000000100000010;0000000010000000;1011101010111010;0000001000000000;0000000010000000;1000000110000010",
                "80,85,60,50,70,95"),
            BeatInput("Четыре на пол", genre("Хаус"), 124, 8,
                "1000100010001000;0000000000000000;0010001000100010;0000000000000000;0000100000001000;0000000000000000",
                "90,70,65,70,75,0")
        )
        demo.forEach { beats.create(user.id, it) }
    }
}
