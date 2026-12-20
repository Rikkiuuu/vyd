package com.rikkiuuu.vyd.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import com.rikkiuuu.vyd.model.PreviewState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rikkiuuu.vyd.model.AudioFormat
import com.rikkiuuu.vyd.model.DownloadStatus
import com.rikkiuuu.vyd.model.EngineStatus
import com.rikkiuuu.vyd.model.MediaKind
import com.rikkiuuu.vyd.model.VideoQuality
import com.rikkiuuu.vyd.state.VydController
import com.rikkiuuu.vyd.state.VydState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    state: VydState,
    controller: VydController,
    scopes: MorphScopes,
    playIntro: Boolean,
    onIntroDone: () -> Unit,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(1200)
        onIntroDone()
    }

    val finished = state.items.filter { it.status is DownloadStatus.Finished }
    val active = state.items.filter { it.status !is DownloadStatus.Finished }

    Column(modifier.nestedScroll(scrollBehavior.nestedScrollConnection)) {
        VydTopBar("Download", scrollBehavior)
        ElasticPullToRefresh(
            refreshing = refreshing,
            onRefresh = {
                scope.launch {
                    refreshing = true
                    delay(500)
                    controller.refreshEngine()
                    refreshing = false
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "input") { InputBlock(state, controller, playIntro) }

                item(key = "preview") {
                    AnimatedVisibility(
                        visible = state.preview != null,
                        enter = fadeIn() + expandVertically(spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        // Keep the last card on screen while it animates out.
                        var last by remember { mutableStateOf<PreviewState?>(null) }
                        SideEffect { if (state.preview != null) last = state.preview }
                        (state.preview ?: last)?.let { PreviewCard(it, state, controller) }
                    }
                }

                if (finished.isNotEmpty()) {
                    stickyHeader(key = "header-ready") { SectionHeader("Ready to play") }
                    item(key = "carousel") {
                        RecentCarousel(finished, scopes, onOpen, onRemove = controller::remove)
                    }
                }

                if (active.isNotEmpty()) {
                    stickyHeader(key = "header-active") { SectionHeader("Active") }
                    items(active, key = { it.id }) { item ->
                        DownloadCard(
                            item = item,
                            onCancel = { controller.cancel(item.id) },
                            onPause = { controller.pause(item.id) },
                            onResume = { controller.resume(item.id) },
                            onRetry = { controller.retry(item.id) },
                            onRemove = { controller.remove(item.id) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }

                if (state.items.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            "Paste a link above, or share a video from another app to Vyd.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
        Text(
            text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun InputBlock(state: VydState, controller: VydController, playIntro: Boolean) {
    val clipboard = LocalClipboardManager.current
    val scheme = MaterialTheme.colorScheme

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            Modifier.cascade(0, playIntro).padding(start = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.engine == EngineStatus.Preparing || state.engine == EngineStatus.Updating) {
                ShapeSpinner(size = 20.dp, contained = false)
            }
            Text(engineLine(state.engine), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }

        TextField(
            value = state.input,
            onValueChange = controller::setInput,
            modifier = Modifier.fillMaxWidth().cascade(1, playIntro),
            placeholder = { Text("Paste a link") },
            singleLine = true,
            isError = state.inputError != null,
            supportingText = if (state.inputError != null) {
                { Text(state.inputError) }
            } else null,
            shape = RoundedCornerShape(28.dp),
            trailingIcon = {
                TextButton(onClick = { clipboard.getText()?.text?.let(controller::setInput) }) { Text("Paste") }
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

        ConnectedToggleGroup(
            options = listOf("Video", "Audio only"),
            selectedIndex = if (state.kind == MediaKind.Video) 0 else 1,
            onSelect = { controller.setKind(if (it == 0) MediaKind.Video else MediaKind.Audio) },
            modifier = Modifier.fillMaxWidth().cascade(2, playIntro),
        )

        // The options change with Video / Audio: the old row slides out, the new one slides in.
        AnimatedContent(
            targetState = state.kind,
            modifier = Modifier.cascade(3, playIntro),
            transitionSpec = {
                val dir = if (targetState == MediaKind.Audio) 1 else -1
                (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + slideInHorizontally(spring(0.8f, Spring.StiffnessMediumLow)) { dir * it / 3 }) togetherWith
                    (fadeOut() + slideOutHorizontally { -dir * it / 3 })
            },
            label = "options",
        ) { kind ->
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (kind == MediaKind.Video) {
                    VideoQuality.entries.forEach { q -> OptionChip(q.label, state.quality == q) { controller.setQuality(q) } }
                } else {
                    AudioFormat.entries.forEach { f -> OptionChip(f.label, state.audioFormat == f) { controller.setAudioFormat(f) } }
                }
            }
        }

        MorphButton(
            onClick = controller::startDownload,
            modifier = Modifier.fillMaxWidth().height(64.dp).cascade(4, playIntro),
        ) {
            Icon(DownloadIcon, contentDescription = null)
            Spacer(Modifier.width(10.dp))
            Text("Download", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
