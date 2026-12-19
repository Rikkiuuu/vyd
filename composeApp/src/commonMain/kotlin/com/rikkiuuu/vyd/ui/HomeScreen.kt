package com.rikkiuuu.vyd.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rikkiuuu.vyd.model.AudioFormat
import com.rikkiuuu.vyd.model.EngineStatus
import com.rikkiuuu.vyd.model.MediaKind
import com.rikkiuuu.vyd.model.VideoQuality
import com.rikkiuuu.vyd.state.VydController
import com.rikkiuuu.vyd.state.VydState

@Composable
fun HomeScreen(state: VydState, controller: VydController, modifier: Modifier = Modifier) {
    val clipboard = LocalClipboardManager.current
    val scheme = MaterialTheme.colorScheme

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
          Column {
            Text(
                "Download",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp, top = 8.dp),
            )
            Text(
                engineLine(state.engine),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp),
            )
          }
        }
        item {
            TextField(
                value = state.input,
                onValueChange = controller::setInput,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Paste a link") },
                singleLine = true,
                isError = state.inputError != null,
                supportingText = if (state.inputError != null) {
                    { Text(state.inputError) }
                } else null,
                shape = RoundedCornerShape(28.dp),
                trailingIcon = {
                    TextButton(onClick = {
                        clipboard.getText()?.text?.let(controller::setInput)
                    }) { Text("Paste") }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { controller.startDownload() }),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    errorIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    focusedContainerColor = scheme.surfaceContainerHigh,
                    unfocusedContainerColor = scheme.surfaceContainerHigh,
                    errorContainerColor = scheme.surfaceContainerHigh,
                ),
            )
        }
        item {
            ConnectedToggleGroup(
                options = listOf("Video", "Audio only"),
                selectedIndex = if (state.kind == MediaKind.Video) 0 else 1,
                onSelect = { controller.setKind(if (it == 0) MediaKind.Video else MediaKind.Audio) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.kind == MediaKind.Video) {
                    VideoQuality.entries.forEach { q ->
                        OptionChip(q.label, state.quality == q) { controller.setQuality(q) }
                    }
                } else {
                    AudioFormat.entries.forEach { f ->
                        OptionChip(f.label, state.audioFormat == f) { controller.setAudioFormat(f) }
                    }
                }
            }
        }
        item {
            Button(
                onClick = controller::startDownload,
                modifier = Modifier.fillMaxWidth().height(64.dp),
                shape = RoundedCornerShape(32.dp),
            ) {
                Text("Download", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            Text(
                "Active and recent",
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp),
            )
        }
        if (state.items.isEmpty()) {
            item {
                Text(
                    "Paste a link above, or share a video from another app to Vyd.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        } else {
            items(state.items, key = { it.id }) { item ->
                DownloadCard(
                    item = item,
                    onCancel = { controller.cancel(item.id) },
                    onRetry = { controller.retry(item.id) },
                    onRemove = { controller.remove(item.id) },
                )
            }
        }
    }
}

@Composable
private fun OptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = RoundedCornerShape(12.dp),
        leadingIcon = if (selected) {
            { Icon(Icons.Default.Check, contentDescription = null) }
        } else null,
    )
}

private fun engineLine(status: EngineStatus): String = when (status) {
    EngineStatus.Preparing -> "Getting ready…"
    EngineStatus.Updating -> "Updating the downloader…"
    EngineStatus.UpToDate -> "Downloader is up to date"
    EngineStatus.Updated -> "Downloader was just updated"
    EngineStatus.UpdateFailed -> "Couldn't check for downloader updates"
    EngineStatus.Broken -> "The downloader couldn't start"
}
