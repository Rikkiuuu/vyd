package com.rikkiuuu.vyd.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.rikkiuuu.vyd.model.DownloadItem
import com.rikkiuuu.vyd.model.DownloadStatus
import com.rikkiuuu.vyd.model.MediaKind
import com.rikkiuuu.vyd.platform.LocalVydPlatform
import kotlin.math.absoluteValue

/** Finished downloads as big cards you swipe through. The card in the middle is full size. */
@Composable
fun RecentCarousel(
    items: List<DownloadItem>,
    scopes: MorphScopes,
    onOpen: (String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { items.size })
    HorizontalPager(
        state = pagerState,
        modifier = modifier.fillMaxWidth().height(232.dp),
        contentPadding = PaddingValues(horizontal = 40.dp),
        pageSpacing = 12.dp,
        key = { index -> items.getOrNull(index)?.id ?: index },
    ) { page ->
        val item = items.getOrNull(page) ?: return@HorizontalPager
        val distance = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
            .absoluteValue.coerceIn(0f, 1f)
        RecentCard(
            item = item,
            scopes = scopes,
            onOpen = onOpen,
            onRemove = onRemove,
            modifier = Modifier.graphicsLayer {
                val scale = lerp(0.9f, 1f, 1f - distance)
                scaleX = scale
                scaleY = scale
                alpha = lerp(0.55f, 1f, 1f - distance)
            },
        )
    }
}

@Composable
private fun RecentCard(
    item: DownloadItem,
    scopes: MorphScopes,
    onOpen: (String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier,
) {
    val done = item.status as? DownloadStatus.Finished ?: return
    val scheme = MaterialTheme.colorScheme
    val platform = LocalVydPlatform.current
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(28.dp)
    val isAudio = item.request.kind == MediaKind.Audio
    val format = if (isAudio) item.request.audioFormat.label else "Video"

    Box(
        modifier
            .fillMaxSize()
            .springPress(source, pressedScale = 0.96f, hoverScale = 1.02f)
            .morphBounds("item-${item.id}", scopes, shape)
            .clip(shape)
            .clickable(interactionSource = source, indication = null) { onOpen(item.id) },
    ) {
        platform.Thumbnail(
            path = done.thumbnail,
            modifier = Modifier.fillMaxSize().morphElement("thumb-${item.id}", scopes),
            fallback = {
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.linearGradient(listOf(scheme.primaryContainer, scheme.tertiaryContainer)),
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(format.uppercase(), style = MaterialTheme.typography.displaySmall, color = scheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
                }
            },
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f)),
            ),
        )
        Box(
            Modifier.align(Alignment.Center).size(56.dp).background(scheme.primaryContainer.copy(alpha = 0.92f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = scheme.onPrimaryContainer, modifier = Modifier.size(32.dp))
        }
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text(item.title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$format · ${done.location.substringBeforeLast('/')}", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(Modifier.align(Alignment.TopStart).padding(4.dp)) {
            IconButton(onClick = { platform.share(done.source, !isAudio, item.title) }) {
                Icon(Icons.Default.Share, contentDescription = "Share", tint = Color.White)
            }
            IconButton(onClick = { platform.showInFolder(done.location, done.source, !isAudio) }) {
                Icon(FolderIcon, contentDescription = "Show in folder", tint = Color.White)
            }
        }
        IconButton(onClick = { onRemove(item.id) }, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Remove from list", tint = Color.White)
        }
    }
}
