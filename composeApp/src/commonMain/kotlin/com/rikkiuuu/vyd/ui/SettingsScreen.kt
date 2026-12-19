package com.rikkiuuu.vyd.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rikkiuuu.vyd.model.EngineStatus
import com.rikkiuuu.vyd.model.ThemeMode
import com.rikkiuuu.vyd.state.VydController
import com.rikkiuuu.vyd.state.VydState

@Composable
fun SettingsScreen(state: VydState, controller: VydController, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "Settings",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 8.dp, top = 8.dp),
        )

        SettingsCard("Theme") {
            ConnectedToggleGroup(
                options = ThemeMode.entries.map { it.label },
                selectedIndex = ThemeMode.entries.indexOf(state.themeMode),
                onSelect = { controller.setThemeMode(ThemeMode.entries[it]) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SettingsCard("Downloader") {
            Text(engineText(state.engine), style = MaterialTheme.typography.bodyMedium)
            Text(
                "Vyd checks for a newer downloader every time it opens, and again if a website stops working.",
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

        SettingsCard("Saved files") {
            Text(controller.saveHint, style = MaterialTheme.typography.bodyMedium)
        }

        Text(
            "Vyd ${controller.appVersion}",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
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
