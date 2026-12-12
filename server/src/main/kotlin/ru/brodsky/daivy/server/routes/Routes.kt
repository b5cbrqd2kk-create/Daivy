package ru.brodsky.daivy.server.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.serialization.gson.gson
import ru.brodsky.daivy.server.model.ApiException
import ru.brodsky.daivy.server.model.AuthResponse
import ru.brodsky.daivy.server.model.BeatRequest
import ru.brodsky.daivy.server.model.BlockRequest
import ru.brodsky.daivy.server.model.ErrorResponse
import ru.brodsky.daivy.server.model.GenreRequest
import ru.brodsky.daivy.server.model.LoginRequest
import ru.brodsky.daivy.server.model.MessageResponse
import ru.brodsky.daivy.server.model.QuestionResponse
import ru.brodsky.daivy.server.model.RegisterRequest
import ru.brodsky.daivy.server.model.ResetPasswordRequest
import ru.brodsky.daivy.server.model.RoleRequest
import ru.brodsky.daivy.server.model.UpdateProfileRequest
import ru.brodsky.daivy.server.model.UserRecord
import ru.brodsky.daivy.server.model.toDto
import ru.brodsky.daivy.server.db.GenreRepository
import ru.brodsky.daivy.server.service.AdminService
import ru.brodsky.daivy.server.service.AuthService
import ru.brodsky.daivy.server.service.BeatService

/** Зависимости, которые нужны маршрутам. */
class ServerDeps(
    val auth: AuthService,
    val beats: BeatService,
    val admin: AdminService,
    val genres: GenreRepository
)

/** Достаёт токен из заголовка «Authorization: Bearer <токен>» и возвращает пользователя. */
private fun ApplicationCall.currentUser(auth: AuthService): UserRecord =
    auth.authenticate(request.headers["Authorization"]?.removePrefix("Bearer ")?.trim())

private fun ApplicationCall.idParam(): Int =
    parameters["id"]?.toIntOrNull() ?: throw ApiException(400, "Неверный id")

/** Настройка сервера: JSON, обработка ошибок и все маршруты REST API. */
fun Application.daivyModule(deps: ServerDeps) {
    install(ContentNegotiation) { gson() }
    install(CallLogging)
    install(StatusPages) {
        exception<ApiException> { call, e ->
            call.respond(HttpStatusCode.fromValue(e.status), ErrorResponse(e.message))
        }
        exception<Throwable> { call, e ->
            e.printStackTrace()
            call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Внутренняя ошибка сервера"))
        }
    }

    routing {
        get("/health") { call.respond(MessageResponse("ok")) }

        // ---------- Авторизация ----------
        route("/auth") {
            post("/register") {
                val (token, user) = deps.auth.register(call.receive<RegisterRequest>())
                call.respond(HttpStatusCode.Created, AuthResponse(token, user.toDto()))
            }
            post("/login") {
                val r = call.receive<LoginRequest>()
                val (token, user) = deps.auth.login(r.login, r.password)
                call.respond(AuthResponse(token, user.toDto()))
            }
            get("/question") {
                call.respond(QuestionResponse(deps.auth.secretQuestion(call.request.queryParameters["login"])))
            }
            post("/reset") {
                val r = call.receive<ResetPasswordRequest>()
                deps.auth.resetPassword(r.login, r.answer, r.newPassword)
                call.respond(MessageResponse("Пароль изменён"))
            }
        }

        // ---------- Профиль ----------
        get("/me") { call.respond(call.currentUser(deps.auth).toDto()) }
        put("/me") {
            val user = call.currentUser(deps.auth)
            val r = call.receive<UpdateProfileRequest>()
            call.respond(deps.auth.updateDisplayName(user, r.displayName).toDto())
        }

        // ---------- Жанры ----------
        get("/genres") { call.respond(deps.genres.findAll().map { it.toDto() }) }
        post("/genres") {
            val user = call.currentUser(deps.auth)
            deps.admin.requireAdmin(user)
            call.respond(HttpStatusCode.Created, deps.admin.addGenre(call.receive<GenreRequest>().name).toDto())
        }
        delete("/genres/{id}") {
            val user = call.currentUser(deps.auth)
            deps.admin.requireAdmin(user)
            deps.admin.deleteGenre(call.idParam())
            call.respond(MessageResponse("Жанр удалён"))
        }

        // ---------- Биты (CRUD) ----------
        route("/beats") {
            get {
                val user = call.currentUser(deps.auth)
                call.respond(deps.beats.list(user).map { it.toDto() })
            }
            post {
                val user = call.currentUser(deps.auth)
                call.respond(HttpStatusCode.Created, deps.beats.create(user, call.receive<BeatRequest>()).toDto())
            }
            get("/{id}") {
                val user = call.currentUser(deps.auth)
                call.respond(deps.beats.get(user, call.idParam()).toDto())
            }
            put("/{id}") {
                val user = call.currentUser(deps.auth)
                call.respond(deps.beats.update(user, call.idParam(), call.receive<BeatRequest>()).toDto())
            }
            delete("/{id}") {
                val user = call.currentUser(deps.auth)
                deps.beats.delete(user, call.idParam())
                call.respond(MessageResponse("Бит удалён"))
            }
        }

        // ---------- Администрирование ----------
        route("/admin") {
            get("/users") {
                val user = call.currentUser(deps.auth)
                deps.admin.requireAdmin(user)
                call.respond(deps.admin.users().map { it.toDto() })
            }
            post("/users/{id}/block") {
                val user = call.currentUser(deps.auth)
                deps.admin.requireAdmin(user)
                val blocked = call.receive<BlockRequest>().blocked ?: throw ApiException(400, "Не указано поле blocked")
                call.respond(deps.admin.setBlocked(user, call.idParam(), blocked).toDto())
            }
            post("/users/{id}/role") {
                val user = call.currentUser(deps.auth)
                deps.admin.requireAdmin(user)
                call.respond(deps.admin.setRole(user, call.idParam(), call.receive<RoleRequest>().role).toDto())
            }
        }
    }
}
