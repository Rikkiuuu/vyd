package com.rikkiuuu.vyd.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rikkiuuu.vyd.model.MediaInfo
import com.rikkiuuu.vyd.model.MediaKind
import com.rikkiuuu.vyd.model.PreviewState
import com.rikkiuuu.vyd.platform.LocalVydPlatform
import com.rikkiuuu.vyd.state.VydController
import com.rikkiuuu.vyd.state.VydState

/** Shows what a link is before it is downloaded: thumbnail, title, length and best quality. */
@Composable
fun PreviewCard(preview: PreviewState, state: VydState, controller: VydController, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when (preview) {
                is PreviewState.Loading -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(120.dp).height(68.dp).flashing().background(scheme.surfaceContainerHighest, RoundedCornerShape(18.dp)))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.fillMaxWidth(0.9f).height(16.dp).flashing().background(scheme.surfaceContainerHighest, RoundedCornerShape(8.dp)))
                            Box(Modifier.fillMaxWidth(0.55f).height(12.dp).flashing().background(scheme.surfaceContainerHighest, RoundedCornerShape(6.dp)))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Looking at the link…", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        TextButton(onClick = controller::dismissPreview) { Text("Cancel") }
                    }
                }

                is PreviewState.Ready -> {
                    val info = preview.info
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        LocalVydPlatform.current.Thumbnail(
                            path = info.thumbnail,
                            modifier = Modifier.width(120.dp).height(68.dp).clip(RoundedCornerShape(18.dp)),
                            fallback = { Box(Modifier.width(120.dp).height(68.dp).background(scheme.surfaceContainerHighest)) },
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(info.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(metaLine(info), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    estimate(info, state)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium) }
                    val note = qualityNote(info, state)
                    if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        MorphButton(onClick = controller::confirmPreview, modifier = Modifier.weight(1f).height(52.dp)) {
                            Text("Download ${selectionLabel(state)}", fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(onClick = controller::dismissPreview) { Text("Cancel") }
                    }
                }

                is PreviewState.Failed -> {
                    Text(preview.error.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(preview.error.body, style = MaterialTheme.typography.bodyMedium)
                    preview.error.details?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, fontFamily = FontFamily.Monospace, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        MorphButton(onClick = controller::downloadWithoutPreview) { Text("Try downloading anyway") }
                        TextButton(onClick = controller::dismissPreview) { Text("Dismiss") }
                    }
                }
            }
        }
    }
}

private fun selectionLabel(state: VydState): String =
    if (state.kind == MediaKind.Video) "video, ${state.quality.label}" else "audio, ${state.audioFormat.label}"

private fun metaLine(info: MediaInfo): String = listOfNotNull(
    info.uploader?.takeIf { it.isNotBlank() },
    info.durationSeconds?.let(::formatDuration),
    info.maxHeight?.let { "up to ${it}p" },
).joinToString(" · ")

/** Tells the person when what they picked is more than the video offers. */
private fun qualityNote(info: MediaInfo, state: VydState): String? {
    val wanted = state.quality.maxHeight
    val best = info.maxHeight
    return if (state.kind == MediaKind.Video && wanted != null && best != null && best < wanted) {
        "This video only goes up to ${best}p, so that is what you'll get."
    } else null
}

private fun formatDuration(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    fun two(n: Long) = n.toString().padStart(2, '0')
    return if (h > 0) "$h:${two(m)}:${two(s)}" else "$m:${two(s)}"
}

/** What the current choice will be: resolution and rough file size, e.g. "Video · 720p · ~24.3 MB". */
private fun estimate(info: MediaInfo, state: VydState): String? {
    if (state.kind == MediaKind.Audio) {
        return "Audio · ${state.audioFormat.label}" + (info.audioSize?.let { " · ~${formatSize(it)}" } ?: "")
    }
    val cap = state.quality.maxHeight
    val height = info.videoSizes.keys.filter { cap == null || it <= cap }.maxOrNull() ?: info.maxHeight ?: return null
    val bytes = info.videoSizes[height]?.let { it + (info.audioSize ?: 0L) }
    return "Video · ${height}p" + (bytes?.let { " · ~${formatSize(it)}" } ?: "")
}

private fun formatSize(bytes: Long): String {
    val mb = bytes * 10 / (1L shl 20)
    return if (mb >= 10240) "${mb / 10240}.${mb % 10240 * 10 / 10240} GB" else "${mb / 10}.${mb % 10} MB"
}
