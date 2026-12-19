package com.rikkiuuu.vyd.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Pull-to-refresh with a rubber-band feel. The content follows your finger with growing
 * resistance, springs back on release, and the morphing spinner shows above it.
 */
@Composable
fun ElasticPullToRefresh(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    threshold: Dp = 80.dp,
    content: @Composable () -> Unit,
) {
    val thresholdPx = with(LocalDensity.current) { threshold.toPx() }
    var pull by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    var springJob by remember { mutableStateOf<Job?>(null) }
    val currentOnRefresh by rememberUpdatedState(onRefresh)
    val currentRefreshing by rememberUpdatedState(refreshing)

    fun springTo(target: Float) {
        springJob?.cancel()
        springJob = scope.launch {
            Animatable(pull).animateTo(
                target,
                spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
            ) { pull = value }
        }
    }

    // Hold the content open while refreshing, then let it settle back.
    LaunchedEffect(refreshing) { springTo(if (refreshing) thresholdPx * 0.75f else 0f) }

    val connection = remember(thresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && pull > 0f && available.y < 0f) {
                    springJob?.cancel()
                    val used = maxOf(available.y, -pull)
                    pull += used
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && !currentRefreshing) {
                    springJob?.cancel()
                    // The further you pull, the harder it gets.
                    val resistance = 0.55f * (1f - (pull / (thresholdPx * 3f)).coerceIn(0f, 0.85f))
                    pull += available.y * resistance
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pull > 0f) {
                    if (pull >= thresholdPx && !currentRefreshing) currentOnRefresh() else if (!currentRefreshing) springTo(0f)
                }
                return Velocity.Zero
            }
        }
    }

    Box(modifier.nestedScroll(connection)) {
        PullSpinner(
            fraction = { pull / thresholdPx },
            isRefreshing = refreshing,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .graphicsLayer {
                    val f = (pull / thresholdPx).coerceIn(0f, 1.3f)
                    translationY = pull / 2f - size.height / 2f
                    alpha = f.coerceIn(0f, 1f)
                    val s = 0.6f + 0.4f * f.coerceIn(0f, 1f)
                    scaleX = s
                    scaleY = s
                },
        )
        Box(Modifier.graphicsLayer { translationY = pull }) { content() }
    }
}
