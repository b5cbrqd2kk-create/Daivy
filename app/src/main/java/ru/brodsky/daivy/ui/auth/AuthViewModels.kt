package ru.brodsky.daivy.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.brodsky.daivy.data.remote.AppException
import ru.brodsky.daivy.domain.logic.Validators
import ru.brodsky.daivy.domain.repository.AuthRepository

// ---------- Вход ----------

data class LoginUiState(
    val login: String = "",
    val password: String = "",
    val loginError: String? = null,
    val passwordError: String? = null,
    val error: String? = null,
    val loading: Boolean = false
)

class LoginViewModel(private val auth: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onLogin(v: String) = _state.update { it.copy(login = v, loginError = null, error = null) }
    fun onPassword(v: String) = _state.update { it.copy(password = v, passwordError = null, error = null) }

    fun submit() {
        val s = _state.value
        val loginError = if (s.login.isBlank()) "Введите логин" else null
        val passwordError = if (s.password.isEmpty()) "Введите пароль" else null
        if (loginError != null || passwordError != null) {
            _state.update { it.copy(loginError = loginError, passwordError = passwordError) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                auth.login(s.login, s.password)
            } catch (e: AppException) {
                _state.update { it.copy(error = e.message) }
            } finally {
                _state.update { it.copy(loading = false) }
            }
        }
    }

    fun continueAsGuest() = auth.continueAsGuest()
}

// ---------- Регистрация ----------

val SECRET_QUESTIONS = listOf(
    "Кличка первого питомца?",
    "Любимый музыкальный жанр?",
    "Город, где вы родились?"
)

data class RegisterUiState(
    val login: String = "",
    val displayName: String = "",
    val password: String = "",
    val repeat: String = "",
    val question: String = SECRET_QUESTIONS.first(),
    val answer: String = "",
    val errors: Map<String, String> = emptyMap(),
    val error: String? = null,
    val loading: Boolean = false
)

class RegisterViewModel(private val auth: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(RegisterUiState())
    val state: StateFlow<RegisterUiState> = _state.asStateFlow()

    fun update(field: String, value: String) = _state.update {
        val s = when (field) {
            "login" -> it.copy(login = value)
            "displayName" -> it.copy(displayName = value)
            "password" -> it.copy(password = value)
            "repeat" -> it.copy(repeat = value)
            "question" -> it.copy(question = value)
            else -> it.copy(answer = value)
        }
        s.copy(errors = s.errors - field, error = null)
    }

    /** Проверяет все поля формы и возвращает ошибки по имени поля. */
    private fun validate(s: RegisterUiState): Map<String, String> = buildMap {
        Validators.login(s.login)?.let { put("login", it) }
        Validators.displayName(s.displayName)?.let { put("displayName", it) }
        Validators.password(s.password)?.let { put("password", it) }
        Validators.passwordRepeat(s.password, s.repeat)?.let { put("repeat", it) }
        Validators.notBlank(s.answer)?.let { put("answer", it) }
    }

    fun submit() {
        val s = _state.value
        val errors = validate(s)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            try {
                auth.register(s.login, s.password, s.displayName, s.question, s.answer)
            } catch (e: AppException) {
                _state.update { it.copy(error = e.message) }
            } finally {
                _state.update { it.copy(loading = false) }
            }
        }
    }
}

// ---------- Восстановление пароля ----------

data class ForgotUiState(
    val step: Int = 1,              // 1 — ввод логина, 2 — ответ и новый пароль, 3 — готово
    val login: String = "",
    val question: String = "",
    val answer: String = "",
    val password: String = "",
    val errors: Map<String, String> = emptyMap(),
    val error: String? = null,
    val loading: Boolean = false
)

class ForgotPasswordViewModel(private val auth: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(ForgotUiState())
    val state: StateFlow<ForgotUiState> = _state.asStateFlow()

    fun update(field: String, value: String) = _state.update {
        val s = when (field) {
            "login" -> it.copy(login = value)
            "answer" -> it.copy(answer = value)
            else -> it.copy(password = value)
        }
        s.copy(errors = s.errors - field, error = null)
    }

    fun loadQuestion() {
        val login = _state.value.login
        Validators.login(login)?.let { e -> _state.update { it.copy(errors = mapOf("login" to e)) }; return }
        launchCatching {
            val q = auth.secretQuestion(login)
            _state.update { it.copy(step = 2, question = q) }
        }
    }

    fun reset() {
        val s = _state.value
        val errors = buildMap {
            Validators.notBlank(s.answer)?.let { put("answer", it) }
            Validators.password(s.password)?.let { put("password", it) }
        }
        if (errors.isNotEmpty()) { _state.update { it.copy(errors = errors) }; return }
        launchCatching {
            auth.resetPassword(s.login, s.answer, s.password)
            _state.update { it.copy(step = 3) }
        }
    }

    private fun launchCatching(block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                block()
            } catch (e: AppException) {
                _state.update { it.copy(error = e.message) }
            } finally {
                _state.update { it.copy(loading = false) }
            }
        }
    }
}
