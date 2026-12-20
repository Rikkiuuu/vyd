@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.rikkiuuu.vyd

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import com.rikkiuuu.vyd.ui.DownloadIcon
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.rikkiuuu.vyd.state.VydController
import com.rikkiuuu.vyd.state.VydState
import com.rikkiuuu.vyd.ui.HomeScreen
import com.rikkiuuu.vyd.ui.MorphScopes
import com.rikkiuuu.vyd.ui.PlayerScreen
import com.rikkiuuu.vyd.ui.SettingsScreen
import com.rikkiuuu.vyd.ui.theme.VydTheme

private enum class Tab(val label: String, val icon: ImageVector) {
    Downloads("Downloads", DownloadIcon),
    Settings("Settings", Icons.Default.Settings),
}

@Composable
fun VydRoot(controller: VydController) {
    val state by controller.state.collectAsState()
    var tab by remember { mutableStateOf(Tab.Downloads) }
    var playingId by remember { mutableStateOf<String?>(null) }
    var introPlayed by remember { mutableStateOf(false) }

    VydTheme(state.themeMode) {
        Surface(color = MaterialTheme.colorScheme.background) {
            SharedTransitionLayout {
                val transition = this
                AnimatedContent(
                    targetState = playingId,
                    label = "screen",
                    transitionSpec = {
                        fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                            fadeOut(spring(stiffness = Spring.StiffnessMediumLow))
                    },
                ) { id ->
                    val scopes = MorphScopes(transition, this)
                    val item = state.items.firstOrNull { it.id == id }
                    if (id != null && item != null) {
                        PlayerScreen(item, scopes, controller, onClose = { playingId = null })
                    } else {
                        MainScreens(
                            state = state,
                            controller = controller,
                            scopes = scopes,
                            tab = tab,
                            onTab = { tab = it },
                            playIntro = !introPlayed,
                            onIntroDone = { introPlayed = true },
                            onOpen = { playingId = it },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainScreens(
    state: VydState,
    controller: VydController,
    scopes: MorphScopes,
    tab: Tab,
    onTab: (Tab) -> Unit,
    playIntro: Boolean,
    onIntroDone: () -> Unit,
    onOpen: (String) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The large top bars handle the status bar themselves.
        contentWindowInsets = WindowInsets(),
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { onTab(t) },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                Tab.Downloads -> HomeScreen(state, controller, scopes, playIntro, onIntroDone, onOpen)
                Tab.Settings -> SettingsScreen(state, controller)
            }
        }
    }
}
