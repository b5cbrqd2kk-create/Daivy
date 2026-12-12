package ru.brodsky.daivy.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ru.brodsky.daivy.DaivyApp
import ru.brodsky.daivy.di.AppContainer

/** Создаёт ViewModel экрана, передавая ей зависимости из контейнера. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(key: String? = null, crossinline create: (AppContainer) -> VM): VM {
    val container = (LocalContext.current.applicationContext as DaivyApp).container
    return viewModel(key = key, factory = viewModelFactory { initializer { create(container) } })
}

/** Удобное форматирование даты для списков. */
fun formatDate(millis: Long): String =
    java.text.SimpleDateFormat("d MMM yyyy, HH:mm", java.util.Locale.forLanguageTag("ru")).format(java.util.Date(millis))
