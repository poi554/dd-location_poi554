package com.duang777.phantomloc.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.duang777.phantomloc.PhantomApp
import com.duang777.phantomloc.map.AmapPrivacy
import com.duang777.phantomloc.ui.home.HomeScreen
import com.duang777.phantomloc.ui.library.LibraryScreen
import com.duang777.phantomloc.ui.settings.SettingsScreen
import com.duang777.phantomloc.ui.setup.ConsentScreen
import com.duang777.phantomloc.ui.setup.SetupScreen

private enum class Screen { HOME, LIBRARY, SETTINGS, SETUP }

/**
 * 启动流程：隐私同意 → 就绪清单（首次）→ 首页。
 * 首页一直留在组合里，二级页面盖在上面，这样地图不会因为来回切换被销毁重建。
 */
@Composable
fun AppRoot(onExit: () -> Unit) {
    val context = LocalContext.current
    val graph = PhantomApp.graph
    val flags by graph.flags.flow.collectAsState()
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }

    when {
        !flags.privacyAgreed -> ConsentScreen(
            onAgree = {
                AmapPrivacy.apply(context, agreed = true)
                graph.flags.update { it.copy(privacyAgreed = true) }
            },
            onDecline = onExit,
        )
        !flags.setupSeen -> SetupScreen(
            firstRun = true,
            onBack = null,
            onDone = { graph.flags.update { it.copy(setupSeen = true) } },
        )
        else -> {
            BackHandler(enabled = screen != Screen.HOME) { screen = Screen.HOME }
            Box(Modifier.fillMaxSize()) {
                HomeScreen(
                    visible = screen == Screen.HOME,
                    onOpenLibrary = { screen = Screen.LIBRARY },
                    onOpenSettings = { screen = Screen.SETTINGS },
                    onOpenSetup = { screen = Screen.SETUP },
                )
                Overlay(visible = screen == Screen.LIBRARY) { LibraryScreen(onBack = { screen = Screen.HOME }) }
                Overlay(visible = screen == Screen.SETTINGS) {
                    SettingsScreen(onBack = { screen = Screen.HOME }, onOpenSetup = { screen = Screen.SETUP })
                }
                Overlay(visible = screen == Screen.SETUP) {
                    SetupScreen(firstRun = false, onBack = { screen = Screen.HOME }, onDone = { screen = Screen.HOME })
                }
            }
        }
    }
}

@Composable
private fun Overlay(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally { it / 4 } + fadeIn(),
        exit = slideOutHorizontally { it / 4 } + fadeOut(),
    ) { content() }
}
