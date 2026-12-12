@file:OptIn(ExperimentalMaterial3Api::class)

package ru.brodsky.daivy.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.brodsky.daivy.ui.components.FormField
import ru.brodsky.daivy.ui.components.PrimaryButton
import ru.brodsky.daivy.ui.components.appViewModel
import ru.brodsky.daivy.ui.theme.LocalDaivyColors

/** Общая обёртка для экранов входа: прокрутка, отступы, ограничение ширины на планшете/в альбомной ориентации. */
@Composable
private fun AuthLayout(title: String?, onBack: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(
        topBar = {
            if (title != null) TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (onBack != null) IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(24.dp), content = content)
        }
    }
}

/** Логотип: три клетки сетки + название. */
@Composable
private fun Logo() {
    val colors = LocalDaivyColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(top = 40.dp, bottom = 32.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(colors.accent, colors.stepOn, colors.stepOn, colors.accent).forEach { c ->
                Box(Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(c))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("daivy", fontSize = 40.sp, fontWeight = FontWeight.Bold)
        Text("Карманная драм-машина", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun LoginScreen(onRegister: () -> Unit, onForgot: () -> Unit) {
    val vm = appViewModel { LoginViewModel(it.authRepository) }
    val s by vm.state.collectAsStateWithLifecycle()
    AuthLayout(title = null, onBack = null) {
        Logo()
        FormField(s.login, vm::onLogin, "Логин", error = s.loginError)
        Spacer(Modifier.height(4.dp))
        FormField(s.password, vm::onPassword, "Пароль", error = s.passwordError, isPassword = true)
        s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 4.dp)) }
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Войти", vm::submit, loading = s.loading)
        TextButton(onClick = onForgot, modifier = Modifier.align(Alignment.End)) { Text("Забыли пароль?") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onRegister, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
            Text("Создать аккаунт")
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = vm::continueAsGuest, modifier = Modifier.fillMaxWidth()) {
            Text("Продолжить как гость", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun RegisterScreen(onBack: () -> Unit) {
    val vm = appViewModel { RegisterViewModel(it.authRepository) }
    val s by vm.state.collectAsStateWithLifecycle()
    AuthLayout(title = "Регистрация", onBack = onBack) {
        FormField(s.login, { vm.update("login", it) }, "Логин", error = s.errors["login"])
        FormField(s.displayName, { vm.update("displayName", it) }, "Имя", error = s.errors["displayName"])
        FormField(s.password, { vm.update("password", it) }, "Пароль", error = s.errors["password"], isPassword = true)
        FormField(s.repeat, { vm.update("repeat", it) }, "Повторите пароль", error = s.errors["repeat"], isPassword = true)
        Text(
            "Контрольный вопрос (для восстановления пароля)",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            SECRET_QUESTIONS.forEach { q ->
                FilterChip(selected = s.question == q, onClick = { vm.update("question", q) }, label = { Text(q) })
            }
        }
        FormField(s.answer, { vm.update("answer", it) }, "Ответ", error = s.errors["answer"])
        s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 4.dp)) }
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Зарегистрироваться", vm::submit, loading = s.loading)
    }
}

@Composable
fun ForgotPasswordScreen(onBack: () -> Unit) {
    val vm = appViewModel { ForgotPasswordViewModel(it.authRepository) }
    val s by vm.state.collectAsStateWithLifecycle()
    AuthLayout(title = "Восстановление пароля", onBack = onBack) {
        when (s.step) {
            1 -> {
                Text("Введите логин — мы покажем ваш контрольный вопрос.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                FormField(s.login, { vm.update("login", it) }, "Логин", error = s.errors["login"])
                s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Далее", vm::loadQuestion, loading = s.loading)
            }
            2 -> {
                Text("Контрольный вопрос", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(s.question, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 8.dp))
                FormField(s.answer, { vm.update("answer", it) }, "Ответ", error = s.errors["answer"])
                FormField(s.password, { vm.update("password", it) }, "Новый пароль", error = s.errors["password"], isPassword = true)
                s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Сменить пароль", vm::reset, loading = s.loading)
            }
            else -> {
                Text("Пароль изменён", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text("Теперь войдите с новым паролем.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(20.dp))
                PrimaryButton("Ко входу", onBack)
            }
        }
    }
}
