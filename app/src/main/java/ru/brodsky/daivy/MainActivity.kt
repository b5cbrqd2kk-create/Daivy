package ru.brodsky.daivy

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import android.graphics.Color
import ru.brodsky.daivy.domain.model.ThemeMode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.brodsky.daivy.ui.navigation.DaivyNavHost
import ru.brodsky.daivy.ui.theme.DaivyTheme

/** Единственная Activity: весь интерфейс построен на Jetpack Compose. */
class MainActivity : ComponentActivity() {

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)

        val container = (application as DaivyApp).container
        setContent {
            val theme by container.settings.theme.collectAsStateWithLifecycle()
            val dark = when (theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Цвет значков статус-бара подстраиваем под выбранную в приложении тему
            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            DaivyTheme(theme) {
                DaivyNavHost(container)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // приложение свернули — останавливаем воспроизведение
        (application as DaivyApp).container.sequencer.stop()
    }
}
