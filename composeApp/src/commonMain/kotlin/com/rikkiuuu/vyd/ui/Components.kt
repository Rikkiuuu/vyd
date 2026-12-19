package com.rikkiuuu.vyd.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rikkiuuu.vyd.model.DownloadItem
import com.rikkiuuu.vyd.model.DownloadStatus
import com.rikkiuuu.vyd.model.MediaKind
import kotlin.math.PI
import kotlin.math.sin

/** Large title that shrinks into a small bar as the list scrolls. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VydTopBar(title: String, scrollBehavior: TopAppBarScrollBehavior) {
    val scheme = MaterialTheme.colorScheme
    LargeTopAppBar(
        title = { Text(title, fontWeight = FontWeight.Bold) },
        scrollBehavior = scrollBehavior,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = scheme.background,
            scrolledContainerColor = scheme.surfaceContainer,
        ),
    )
}

/** A button whose corners tighten while pressed, with a spring. */
@Composable
fun MorphButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    restCorner: Dp = 32.dp,
    pressedCorner: Dp = 14.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) pressedCorner else restCorner,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "corner",
    )
    Button(
        onClick = onClick,
        modifier = modifier.springPress(source),
        enabled = enabled,
        shape = RoundedCornerShape(corner),
        interactionSource = source,
        content = content,
    )
}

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
            val source = remember { MutableInteractionSource() }
            val shape = when {
                isSelected -> RoundedCornerShape(28.dp)
                i == 0 -> RoundedCornerShape(28.dp, 8.dp, 8.dp, 28.dp)
                i == options.lastIndex -> RoundedCornerShape(8.dp, 28.dp, 28.dp, 8.dp)
                else -> RoundedCornerShape(8.dp)
            }
            val buttonModifier = Modifier
                .weight(1f)
                .height(56.dp)
                .springPress(source, pressedScale = 0.96f, hoverScale = 1.02f)
                .semantics { this.selected = isSelected }
            if (isSelected) {
                Button(onClick = { onSelect(i) }, shape = shape, modifier = buttonModifier, interactionSource = source) {
                    Text(label, fontWeight = FontWeight.Bold)
                }
            } else {
                FilledTonalButton(onClick = { onSelect(i) }, shape = shape, modifier = buttonModifier, interactionSource = source) {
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
    val phase = transition.animateFloat(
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
            val p = phase.value
            val path = Path()
            var x = 0f
            path.moveTo(0f, centerY + amplitude * sin(-p))
            while (x < end) {
                x = minOf(x + 2f, end)
                path.lineTo(x, centerY + amplitude * sin(2f * PI.toFloat() * x / wavelength - p))
            }
            drawPath(path, if (wavy) color.copy(alpha = 0.6f) else color, style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}

/** Square for video, circle for audio. Shows the format. */
@Composable
fun KindBadge(item: DownloadItem, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val isAudio = item.request.kind == MediaKind.Audio
    val label = if (isAudio) item.request.audioFormat.label.uppercase() else "MP4"
    Surface(
        modifier = modifier.size(56.dp),
        shape = if (isAudio) CircleShape else RoundedCornerShape(20.dp),
        color = if (isAudio) scheme.tertiaryContainer else scheme.primaryContainer,
        contentColor = if (isAudio) scheme.onTertiaryContainer else scheme.onPrimaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Blank, flashing stand-in for the thumbnail while a download is still running. */
@Composable
fun ThumbnailPlaceholder(item: DownloadItem, modifier: Modifier = Modifier) {
    val isAudio = item.request.kind == MediaKind.Audio
    Box(
        modifier
            .then(if (isAudio) Modifier.size(64.dp) else Modifier.width(100.dp).height(58.dp))
            .flashing()
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, if (isAudio) CircleShape else RoundedCornerShape(16.dp)),
    )
}

private fun etaText(seconds: Long?): String = when {
    seconds == null || seconds < 0 -> "Downloading"
    seconds < 60 -> "Downloading, about $seconds seconds left"
    else -> "Downloading, about ${(seconds + 30) / 60} minutes left"
}

/** Card for a download that is running, failed or cancelled. Finished ones live in the carousel. */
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
    var showDetails by remember { mutableStateOf(false) }
    val smooth by animateFloatAsState(
        targetValue = (status as? DownloadStatus.Running)?.progress ?: 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "smoothProgress",
    )
    Surface(
        modifier = modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)),
        shape = RoundedCornerShape(28.dp),
        color = if (failed) scheme.errorContainer else scheme.surfaceContainer,
        contentColor = if (failed) scheme.onErrorContainer else scheme.onSurface,
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                failed -> {}
                status is DownloadStatus.Running || status == DownloadStatus.Updating -> ThumbnailPlaceholder(item)
                else -> KindBadge(item)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when (status) {
                    is DownloadStatus.Running -> {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.weight(1f))
                            if (status.progress != null) {
                                Text("${(status.progress * 100).toInt()}%", color = scheme.onSurfaceVariant)
                            }
                        }
                        WavyProgress(if (status.progress == null) null else smooth)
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
                        if (status.error.details != null) {
                            TextButton(onClick = { showDetails = !showDetails }) { Text(if (showDetails) "Hide details" else "Details") }
                            if (showDetails) {
                                Text(status.error.details, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                            }
                        }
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
                        MorphButton(onClick = onRetry, restCorner = 24.dp, pressedCorner = 10.dp) { Text("Try again") }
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
