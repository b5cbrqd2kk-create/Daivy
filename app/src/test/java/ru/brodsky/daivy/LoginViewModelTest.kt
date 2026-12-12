package ru.brodsky.daivy

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.brodsky.daivy.data.remote.AppException
import ru.brodsky.daivy.domain.model.Role
import ru.brodsky.daivy.domain.model.User
import ru.brodsky.daivy.domain.repository.AuthRepository
import ru.brodsky.daivy.domain.repository.SessionState
import ru.brodsky.daivy.ui.auth.LoginViewModel
import ru.brodsky.daivy.ui.auth.RegisterViewModel

/** Фейковый репозиторий: вместо сервера — заранее известный пользователь. */
private class FakeAuthRepository : AuthRepository {
    override val session = MutableStateFlow(SessionState(null, false))
    var loginCalls = 0
    private val user = User(1, "igor", "Игорь", Role.USER, false)

    override suspend fun login(login: String, password: String): User {
        loginCalls++
        if (password != "beat123") throw AppException("Неверный логин или пароль", 401)
        session.value = SessionState(user, false)
        return user
    }
    override suspend fun register(login: String, password: String, displayName: String, question: String, answer: String) = user
    override suspend fun secretQuestion(login: String) = "?"
    override suspend fun resetPassword(login: String, answer: String, newPassword: String) {}
    override suspend fun updateDisplayName(name: String) = user
    override suspend fun refreshProfile() {}
    override fun continueAsGuest() { session.value = SessionState(null, true) }
    override fun logout() { session.value = SessionState(null, false) }
}

/** Тесты ViewModel экранов входа и регистрации (без Android и без сервера). */
@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun emptyFieldsAreNotSentToServer() {
        val repo = FakeAuthRepository()
        val vm = LoginViewModel(repo)
        vm.submit()
        assertEquals(0, repo.loginCalls)
        assertNotNull(vm.state.value.loginError)
        assertNotNull(vm.state.value.passwordError)
    }

    @Test
    fun wrongPasswordShowsError() {
        val repo = FakeAuthRepository()
        val vm = LoginViewModel(repo)
        vm.onLogin("igor"); vm.onPassword("wrong1")
        vm.submit()
        assertEquals("Неверный логин или пароль", vm.state.value.error)
    }

    @Test
    fun successfulLoginStartsSession() {
        val repo = FakeAuthRepository()
        val vm = LoginViewModel(repo)
        vm.onLogin("igor"); vm.onPassword("beat123")
        vm.submit()
        assertTrue(repo.session.value.isLoggedIn)
    }

    @Test
    fun guestModeActivatesSession() {
        val repo = FakeAuthRepository()
        LoginViewModel(repo).continueAsGuest()
        assertTrue(repo.session.value.isGuest)
    }

    @Test
    fun registerValidatesPasswordsMatch() {
        val vm = RegisterViewModel(FakeAuthRepository())
        vm.update("login", "igor"); vm.update("displayName", "Игорь")
        vm.update("password", "beat123"); vm.update("repeat", "beat124"); vm.update("answer", "трэп")
        vm.submit()
        assertEquals("Пароли не совпадают", vm.state.value.errors["repeat"])
    }
}

