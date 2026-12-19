@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.rikkiuuu.vyd.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Springy scale on press, and a little growth on hover (mouse, later on desktop). */
@Composable
fun Modifier.springPress(
    source: InteractionSource,
    pressedScale: Float = 0.95f,
    hoverScale: Float = 1.03f,
): Modifier {
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> pressedScale
            hovered -> hoverScale
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Staggered entrance: each element slides up and fades in a moment after the one before it.
 * Pass play = false to skip the animation (for example when coming back to the screen).
 */
@Composable
fun Modifier.cascade(index: Int, play: Boolean = true): Modifier {
    val progress = remember { Animatable(if (play) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay(index.coerceAtMost(8) * 60L)
            progress.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow))
        }
    }
    return graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * 40.dp.toPx()
    }
}

/** The two scopes a shared-element morph needs. */
class MorphScopes(val transition: SharedTransitionScope, val visibility: AnimatedVisibilityScope)

/** Marks a container that morphs into the same key on another screen (card into player). */
@Composable
fun Modifier.morphBounds(key: Any, scopes: MorphScopes, shape: Shape): Modifier =
    with(scopes.transition) {
        this@morphBounds.sharedBounds(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = scopes.visibility,
            boundsTransform = { _, _ -> spring<Rect>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow) },
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }

/** Marks an element (like the thumbnail) that travels between screens. */
@Composable
fun Modifier.morphElement(key: Any, scopes: MorphScopes): Modifier =
    with(scopes.transition) {
        this@morphElement.sharedElement(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = scopes.visibility,
            boundsTransform = { _, _ -> spring<Rect>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow) },
        )
    }

/** Slow pulse, for a placeholder that stands in for something still loading. */
@Composable
fun Modifier.flashing(): Modifier {
    val transition = rememberInfiniteTransition(label = "flash")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "flashAlpha",
    )
    return graphicsLayer { this.alpha = alpha }
}
