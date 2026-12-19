package com.rikkiuuu.vyd

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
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
import com.rikkiuuu.vyd.ui.HomeScreen
import com.rikkiuuu.vyd.ui.SettingsScreen
import com.rikkiuuu.vyd.ui.theme.VydTheme

private enum class Tab(val label: String, val icon: ImageVector) {
    Downloads("Downloads", Icons.Default.KeyboardArrowDown),
    Settings("Settings", Icons.Default.Settings),
}

@Composable
fun VydRoot(controller: VydController) {
    val state by controller.state.collectAsState()
    var tab by remember { mutableStateOf(Tab.Downloads) }

    VydTheme(state.themeMode) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(t.label) },
                        )
                    }
                }
            },
        ) { padding ->
            val content = Modifier.padding(padding)
            when (tab) {
                Tab.Downloads -> HomeScreen(state, controller, content)
                Tab.Settings -> SettingsScreen(state, controller, content)
            }
        }
    }
}
