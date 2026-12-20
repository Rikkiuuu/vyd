package com.rikkiuuu.vyd.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rikkiuuu.vyd.model.DownloadItem
import com.rikkiuuu.vyd.model.DownloadStatus
import com.rikkiuuu.vyd.model.MediaKind
import com.rikkiuuu.vyd.platform.LocalVydPlatform
import com.rikkiuuu.vyd.state.VydController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun PlayerScreen(
    item: DownloadItem,
    scopes: MorphScopes,
    controller: VydController,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val done = item.status as? DownloadStatus.Finished
    if (done == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val platform = LocalVydPlatform.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val isVideo = item.request.kind == MediaKind.Video

    val player = remember(done.source) { platform.createPlayer(done.source, isVideo) }
    DisposableEffect(player) { onDispose { player.release() } }
    val playback by player.state.collectAsState()

    fun close() {
        player.pause()
        onClose()
    }
    platform.BackHandler(enabled = true) { close() }

    val duration = playback.durationMs.coerceAtLeast(1L)
    var dragPosition by remember { mutableStateOf<Float?>(null) }
    var trimMode by remember { mutableStateOf(false) }
    var range by remember(playback.durationMs) { mutableStateOf(0f..duration.toFloat()) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    // While previewing a trim, stop at the end handle.
    LaunchedEffect(playback.positionMs) {
        if (trimMode && playback.playing && playback.positionMs >= range.endInclusive) player.pause()
    }

    Column(
        modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = ::close) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                item.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        // The card you tapped grows into this.
        if (isVideo) {
            val shape = RoundedCornerShape(28.dp)
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .morphBounds("item-${item.id}", scopes, shape)
                    .clip(shape)
                    .background(Color.Black),
            ) {
                platform.Thumbnail(
                    path = done.thumbnail,
                    modifier = Modifier.fillMaxSize().morphElement("thumb-${item.id}", scopes),
                    fallback = {},
                )
                if (playback.playing || playback.positionMs > 0) {
                    platform.VideoSurface(player, Modifier.fillMaxSize())
                }
            }
        } else {
            // The cover turns from a rounded square into a circle while the music plays.
            val corner by animateDpAsState(
                targetValue = if (playback.playing) 200.dp else 36.dp,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessLow),
                label = "cover",
            )
            val shape = RoundedCornerShape(corner)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .fillMaxWidth(0.8f)
                        .aspectRatio(1f)
                        .morphBounds("item-${item.id}", scopes, shape)
                        .clip(shape)
                        .background(scheme.tertiaryContainer),
                ) {
                    platform.Thumbnail(
                        path = done.thumbnail,
                        modifier = Modifier.fillMaxSize().morphElement("thumb-${item.id}", scopes),
                        fallback = {
                            Box(
                                Modifier.fillMaxSize().background(
                                    Brush.linearGradient(listOf(scheme.tertiaryContainer, scheme.primaryContainer)),
                                ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    item.request.audioFormat.label.uppercase(),
                                    style = MaterialTheme.typography.displayMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onTertiaryContainer,
                                )
                            }
                        },
                    )
                }
            }
        }

        Column {
            Slider(
                value = (dragPosition ?: playback.positionMs.toFloat()).coerceIn(0f, duration.toFloat()),
                onValueChange = { dragPosition = it },
                onValueChangeFinished = {
                    dragPosition?.let { player.seekTo(it.toLong()) }
                    dragPosition = null
                },
                valueRange = 0f..duration.toFloat(),
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime((dragPosition ?: playback.positionMs.toFloat()).toLong()), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                Text(formatTime(playback.durationMs), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }

        // Play/pause: a circle that squares off while playing.
        Box(Modifier.fillMaxWidth().cascade(0), contentAlignment = Alignment.Center) {
            val source = remember { MutableInteractionSource() }
            val corner by animateDpAsState(
                targetValue = if (playback.playing) 24.dp else 44.dp,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
                label = "playShape",
            )
            Button(
                onClick = { if (playback.playing) player.pause() else player.play() },
                modifier = Modifier.size(88.dp).springPress(source),
                shape = RoundedCornerShape(corner),
                contentPadding = PaddingValues(0.dp),
                interactionSource = source,
            ) {
                if (playback.playing) PauseGlyph() else Icon(Icons.Default.PlayArrow, contentDescription = "Play", modifier = Modifier.size(44.dp))
            }
        }

        // Opens the system share sheet (WhatsApp, Telegram, Drive and so on).
        MorphButton(
            onClick = { platform.share(done.source, isVideo, item.title) },
            modifier = Modifier.fillMaxWidth().cascade(1),
            restCorner = 28.dp,
        ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (isVideo) "Share video" else "Share audio")
        }

        FilledTonalButton(
            onClick = { trimMode = !trimMode; message = null },
            modifier = Modifier.fillMaxWidth().cascade(2),
        ) {
            Text(if (trimMode) "Close trim" else if (isVideo) "Cut a part of this video" else "Cut a part of this audio")
        }

        AnimatedVisibility(
            visible = trimMode,
            enter = expandVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                RangeSlider(
                    value = range,
                    onValueChange = { range = it },
                    valueRange = 0f..duration.toFloat(),
                    onValueChangeFinished = { player.seekTo(range.start.toLong()) },
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Start ${formatTime(range.start.toLong())}", style = MaterialTheme.typography.bodySmall)
                    Text("Length ${formatTime((range.endInclusive - range.start).toLong())}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("End ${formatTime(range.endInclusive.toLong())}", style = MaterialTheme.typography.bodySmall)
                }
                if (isVideo) {
                    Text(
                        "Videos are cut without re-encoding, so the clip can start a moment before the point you chose.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = {
                        player.seekTo(range.start.toLong())
                        player.play()
                    }) { Text("Preview") }
                    MorphButton(
                        onClick = {
                            player.pause()
                            scope.launch {
                                saving = true
                                message = null
                                message = try {
                                    val result = platform.trim(
                                        source = done.source,
                                        isVideo = isVideo,
                                        startMs = range.start.toLong(),
                                        endMs = range.endInclusive.toLong(),
                                        title = item.title,
                                    )
                                    controller.addClip(item, result)
                                    "Clip saved to ${result.location}"
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    "Couldn't save the clip. Try a different range."
                                }
                                saving = false
                            }
                        },
                        enabled = !saving && (range.endInclusive - range.start) >= 500f,
                        modifier = Modifier.weight(1f),
                    ) { Text("Save clip") }
                    if (saving) ShapeSpinner(size = 40.dp)
                }
                if (isVideo) {
                    Text(
                        "Cutting a video re-encodes it, so long clips can take a while.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }

        message?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = scheme.primary, modifier = Modifier.padding(horizontal = 8.dp))
        }
    }
}

@Composable
internal fun PauseGlyph(glyphSize: Dp = 32.dp) {
    val color = LocalContentColor.current
    Canvas(Modifier.size(glyphSize)) {
        val bar = size.width * 0.28f
        val gap = size.width * 0.16f
        val left = (size.width - 2 * bar - gap) / 2f
        val radius = CornerRadius(bar / 3f)
        drawRoundRect(color, Offset(left, 0f), Size(bar, size.height), radius)
        drawRoundRect(color, Offset(left + bar + gap, 0f), Size(bar, size.height), radius)
    }
}

private fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    val ss = s.toString().padStart(2, '0')
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:$ss" else "$m:$ss"
}
