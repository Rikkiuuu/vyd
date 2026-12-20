package com.rikkiuuu.vyd.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rikkiuuu.vyd.model.EngineStatus
import com.rikkiuuu.vyd.model.ThemeMode
import com.rikkiuuu.vyd.state.VydController
import com.rikkiuuu.vyd.state.VydState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(state: VydState, controller: VydController, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Column(modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection)) {
        VydTopBar("Settings", scrollBehavior)
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsCard("Theme", Modifier.cascade(0)) {
                ConnectedToggleGroup(
                    options = ThemeMode.entries.map { it.label },
                    selectedIndex = ThemeMode.entries.indexOf(state.themeMode),
                    onSelect = { controller.setThemeMode(ThemeMode.entries[it]) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SettingsCard("Downloads", Modifier.cascade(1)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Look before downloading", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Shows the title, length and quality of a link first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = state.previewFirst, onCheckedChange = controller::setPreviewFirst)
                }
                Text("Downloads at the same time", style = MaterialTheme.typography.bodyMedium)
                ConnectedToggleGroup(
                    options = listOf("1", "2", "3"),
                    selectedIndex = state.parallel - 1,
                    onSelect = { controller.setParallel(it + 1) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "The rest wait in line. If the connection drops, Vyd waits and tries again by itself.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }

            SettingsCard("Downloader", Modifier.cascade(2)) {
                Text(engineText(state.engine), style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Vyd checks for a newer downloader every time it opens, and again if a website stops working. You can also pull down on the Download screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                FilledTonalButton(
                    onClick = controller::checkForUpdates,
                    enabled = state.engine != EngineStatus.Updating && state.engine != EngineStatus.Preparing,
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Text("  Check for updates")
                }
            }

            SettingsCard("Saved files", Modifier.cascade(3)) {
                Text(controller.saveHint, style = MaterialTheme.typography.bodyMedium)
            }

            SettingsCard("About", Modifier.cascade(4)) {
                Text("Vyd ${controller.appVersion}", style = MaterialTheme.typography.bodyMedium)
                Text("Open source under the MIT license.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

private fun engineText(status: EngineStatus): String = when (status) {
    EngineStatus.Preparing -> "Getting the downloader ready…"
    EngineStatus.Updating -> "Checking for updates…"
    EngineStatus.UpToDate -> "Up to date"
    EngineStatus.Updated -> "Updated just now"
    EngineStatus.UpdateFailed -> "Couldn't check for updates. Downloads may still work."
    EngineStatus.Broken -> "The downloader couldn't start. Restart Vyd, or reinstall it if this keeps happening."
}
