package com.rikkiuuu.vyd.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rikkiuuu.vyd.model.DownloadItem
import com.rikkiuuu.vyd.model.DownloadStatus
import com.rikkiuuu.vyd.model.MediaKind
import kotlin.math.PI
import kotlin.math.sin

/** Buttons joined in a row. The chosen one becomes a full pill, the rest get tighter corners. */
@Composable
fun ConnectedToggleGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEachIndexed { i, label ->
            val isSelected = i == selectedIndex
            val shape = when {
                isSelected -> RoundedCornerShape(28.dp)
                i == 0 -> RoundedCornerShape(28.dp, 8.dp, 8.dp, 28.dp)
                i == options.lastIndex -> RoundedCornerShape(8.dp, 28.dp, 28.dp, 8.dp)
                else -> RoundedCornerShape(8.dp)
            }
            val buttonModifier = Modifier
                .weight(1f)
                .height(56.dp)
                .semantics { this.selected = isSelected }
            if (isSelected) {
                Button(onClick = { onSelect(i) }, shape = shape, modifier = buttonModifier) {
                    Text(label, fontWeight = FontWeight.Bold)
                }
            } else {
                FilledTonalButton(onClick = { onSelect(i) }, shape = shape, modifier = buttonModifier) {
                    Text(label)
                }
            }
        }
    }
}

/** A wavy progress bar. Pass null progress for "working, size unknown". */
@Composable
fun WavyProgress(progress: Float?, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outlineVariant
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    Canvas(modifier.fillMaxWidth().height(12.dp)) {
        val stroke = 4.dp.toPx()
        val amplitude = 3.dp.toPx()
        val wavelength = 24.dp.toPx()
        val centerY = size.height / 2f
        val wavy = progress == null
        val end = if (progress == null) size.width * 0.35f else size.width * progress.coerceIn(0f, 1f)
        val trackStart = end + stroke * 1.5f
        if (trackStart < size.width) {
            drawLine(track, Offset(trackStart, centerY), Offset(size.width, centerY), stroke, StrokeCap.Round)
        }
        if (end > 0f) {
            val path = Path()
            var x = 0f
            path.moveTo(0f, centerY + amplitude * sin(-phase))
            while (x < end) {
                x += 2f
                path.lineTo(minOf(x, end), centerY + amplitude * sin(2f * PI.toFloat() * minOf(x, end) / wavelength - phase))
            }
            drawPath(path, if (wavy) color.copy(alpha = 0.6f) else color, style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun KindBadge(item: DownloadItem, onContainer: Color) {
    val scheme = MaterialTheme.colorScheme
    val isAudio = item.request.kind == MediaKind.Audio
    val label = if (isAudio) item.request.audioFormat.label.uppercase() else "MP4"
    Surface(
        modifier = Modifier.size(56.dp),
        shape = if (isAudio) CircleShape else RoundedCornerShape(20.dp),
        color = if (isAudio) scheme.tertiaryContainer else scheme.primaryContainer,
        contentColor = if (isAudio) scheme.onTertiaryContainer else onContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun etaText(seconds: Long?): String = when {
    seconds == null || seconds < 0 -> "Downloading"
    seconds < 60 -> "Downloading, about $seconds seconds left"
    else -> "Downloading, about ${(seconds + 30) / 60} minutes left"
}

@Composable
fun DownloadCard(
    item: DownloadItem,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val status = item.status
    val failed = status is DownloadStatus.Failed
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = if (failed) scheme.errorContainer else scheme.surfaceContainer,
        contentColor = if (failed) scheme.onErrorContainer else scheme.onSurface,
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!failed) KindBadge(item, scheme.onPrimaryContainer)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when (status) {
                    is DownloadStatus.Running -> {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.weight(1f))
                            if (status.progress != null) {
                                Text("${(status.progress * 100).toInt()}%", color = scheme.onSurfaceVariant)
                            }
                        }
                        WavyProgress(status.progress)
                        Text(etaText(status.etaSeconds), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    DownloadStatus.Updating -> {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        WavyProgress(null)
                        Text("Updating the downloader, then trying again", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    is DownloadStatus.Finished -> {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text("Saved to ${status.location}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    is DownloadStatus.Failed -> {
                        Text(status.error.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(status.error.body, style = MaterialTheme.typography.bodyMedium)
                    }
                    DownloadStatus.Cancelled -> {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text("Cancelled", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
            }
            when (status) {
                is DownloadStatus.Running, DownloadStatus.Updating ->
                    FilledTonalIconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel download")
                    }
                is DownloadStatus.Failed ->
                    Column(horizontalAlignment = Alignment.End) {
                        Button(onClick = onRetry) { Text("Try again") }
                        TextButton(onClick = onRemove) { Text("Remove") }
                    }
                else ->
                    FilledTonalIconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Remove from list")
                    }
            }
        }
    }
}
