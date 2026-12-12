package ru.brodsky.daivy.ui.navigation

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ru.brodsky.daivy.di.AppContainer
import ru.brodsky.daivy.ui.admin.AdminScreen
import ru.brodsky.daivy.ui.auth.ForgotPasswordScreen
import ru.brodsky.daivy.ui.auth.LoginScreen
import ru.brodsky.daivy.ui.auth.RegisterScreen
import ru.brodsky.daivy.ui.beats.BeatDetailScreen
import ru.brodsky.daivy.ui.beats.BeatEditScreen
import ru.brodsky.daivy.ui.beats.BeatsListScreen
import ru.brodsky.daivy.ui.pads.PadsScreen
import ru.brodsky.daivy.ui.profile.ProfileScreen
import ru.brodsky.daivy.ui.sequencer.SequencerScreen

/** Маршруты всех экранов приложения. */
object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val FORGOT = "forgot"
    const val SEQUENCER = "sequencer"
    const val PADS = "pads"
    const val BEATS = "beats"
    const val PROFILE = "profile"
    const val BEAT = "beat/{id}"
    const val BEAT_EDIT = "beat_edit/{id}"
    const val ADMIN = "admin"

    fun beat(id: Long) = "beat/$id"
    fun beatEdit(id: Long) = "beat_edit/$id"
}

/** Вкладки нижнего меню. */
private data class Tab(val route: String, val title: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.SEQUENCER, "Секвенсор", Icons.Filled.GridOn),
    Tab(Routes.PADS, "Пэды", Icons.Filled.TouchApp),
    Tab(Routes.BEATS, "Мои биты", Icons.AutoMirrored.Filled.QueueMusic),
    Tab(Routes.PROFILE, "Профиль", Icons.Filled.Person)
)

/**
 * Навигация: экраны входа и основное приложение с вкладками.
 * В портретной ориентации вкладки снизу (NavigationBar), в альбомной — сбоку (NavigationRail).
 */
@Composable
fun DaivyNavHost(container: AppContainer) {
    val nav = rememberNavController()
    val session by container.authRepository.session.collectAsStateWithLifecycle()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showTabs = route in tabs.map { it.route }
    val landscape = LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp

    // Реакция на вход/выход: переключаем стек экранов целиком
    LaunchedEffect(session.isActive) {
        val target = if (session.isActive) Routes.SEQUENCER else Routes.LOGIN
        if (nav.currentDestination?.route != target && (route == null || (route in authRoutes) == session.isActive)) {
            nav.navigate(target) { popUpTo(nav.graph.id) { inclusive = true } }
        }
    }

    Scaffold(
        bottomBar = {
            if (showTabs && !landscape) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = route == tab.route,
                        onClick = { nav.switchTab(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.title) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }
            }
        }
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            if (showTabs && landscape) NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                tabs.forEach { tab ->
                    NavigationRailItem(
                        selected = route == tab.route,
                        onClick = { nav.switchTab(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.title) }
                    )
                }
            }
            NavHost(
                navController = nav,
                startDestination = if (session.isActive) Routes.SEQUENCER else Routes.LOGIN,
                modifier = Modifier.weight(1f)
            ) {
                composable(Routes.LOGIN) {
                    LoginScreen(onRegister = { nav.navigate(Routes.REGISTER) }, onForgot = { nav.navigate(Routes.FORGOT) })
                }
                composable(Routes.REGISTER) { RegisterScreen(onBack = { nav.popBackStack() }) }
                composable(Routes.FORGOT) { ForgotPasswordScreen(onBack = { nav.popBackStack() }) }

                composable(Routes.SEQUENCER) {
                    SequencerScreen(
                        onSaveNew = { nav.navigate(Routes.beatEdit(0)) },
                        onNeedLogin = { container.authRepository.logout() }
                    )
                }
                composable(Routes.PADS) { PadsScreen() }
                composable(Routes.BEATS) {
                    BeatsListScreen(
                        onOpen = { nav.navigate(Routes.beat(it)) },
                        onNewBeat = { container.editor.newBeat(); nav.switchTab(Routes.SEQUENCER) },
                        onLogin = { container.authRepository.logout() }
                    )
                }
                composable(Routes.PROFILE) {
                    ProfileScreen(onAdmin = { nav.navigate(Routes.ADMIN) }, onLogin = { container.authRepository.logout() })
                }
                composable(Routes.BEAT, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                    val id = entry.arguments?.getLong("id") ?: 0L
                    BeatDetailScreen(
                        localId = id,
                        onBack = { nav.popBackStack() },
                        onOpenInEditor = { nav.switchTab(Routes.SEQUENCER) },
                        onEdit = { nav.navigate(Routes.beatEdit(id)) }
                    )
                }
                composable(Routes.BEAT_EDIT, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                    BeatEditScreen(localId = entry.arguments?.getLong("id") ?: 0L, onBack = { nav.popBackStack() })
                }
                composable(Routes.ADMIN) { AdminScreen(onBack = { nav.popBackStack() }) }
            }
        }
    }
}

private val authRoutes = setOf(Routes.LOGIN, Routes.REGISTER, Routes.FORGOT)

/** Переход на вкладку без накопления копий экранов в стеке. */
private fun NavHostController.switchTab(route: String) {
    navigate(route) {
        // секвенсор — нижний экран основного стека, к нему и «откатываемся»
        popUpTo(Routes.SEQUENCER) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
