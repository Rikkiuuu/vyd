package com.rikkiuuu.vyd.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** A rounded shape with [k] lobes. Blending two of these gives the morph. */
private class Lobes(val k: Int, val amount: Float)

// Circle, cookie, pentagon, square-ish, burst, oval: the same family of shapes M3 Expressive uses.
private val shapes = listOf(
    Lobes(0, 0f),
    Lobes(9, 0.085f),
    Lobes(5, 0.12f),
    Lobes(4, 0.16f),
    Lobes(12, 0.06f),
    Lobes(2, 0.20f),
)
val SpinnerShapeCount: Int = shapes.size

private val emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** Draws the shape at position [t] (0 until [SpinnerShapeCount], wraps around), rotated by [rotationDeg]. */
fun DrawScope.drawMorphShape(t: Float, rotationDeg: Float, color: Color, fill: Float = 1f) {
    val n = shapes.size
    val whole = floor(t)
    val from = shapes[whole.toInt().mod(n)]
    val to = shapes[(whole.toInt() + 1).mod(n)]
    val blend = emphasized.transform(t - whole)
    val radius = size.minDimension / 2f / 1.2f * fill
    val cx = size.width / 2f
    val cy = size.height / 2f
    val rot = rotationDeg * PI / 180.0
    val steps = 120
    val path = Path()
    for (i in 0..steps) {
        val theta = 2.0 * PI * i / steps
        val r = lerp(
            1f + from.amount * cos(from.k * theta).toFloat(),
            1f + to.amount * cos(to.k * theta).toFloat(),
            blend,
        )
        val x = cx + radius * r * cos(theta + rot).toFloat()
        val y = cy + radius * r * sin(theta + rot).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

@Composable
private fun SpinnerCanvas(t: () -> Float, rotation: () -> Float, size: Dp, contained: Boolean, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Canvas(modifier.size(size)) {
        if (contained) drawCircle(scheme.primaryContainer)
        drawMorphShape(t(), rotation(), scheme.primary, if (contained) 0.55f else 1f)
    }
}

/** Loading spinner that keeps morphing between Expressive shapes while it turns. */
@Composable
fun ShapeSpinner(modifier: Modifier = Modifier, size: Dp = 48.dp, contained: Boolean = true) {
    val transition = rememberInfiniteTransition(label = "spinner")
    val t = transition.animateFloat(
        initialValue = 0f,
        targetValue = SpinnerShapeCount.toFloat(),
        animationSpec = infiniteRepeatable(tween(SpinnerShapeCount * 700, easing = LinearEasing), RepeatMode.Restart),
        label = "shape",
    )
    val rotation = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing), RepeatMode.Restart),
        label = "turn",
    )
    SpinnerCanvas({ t.value }, { rotation.value }, size, contained, modifier)
}

/** Spinner whose shape and turn follow the pull distance, then run on their own while refreshing. */
@Composable
fun PullSpinner(fraction: () -> Float, isRefreshing: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "pull")
    val loopT = transition.animateFloat(
        initialValue = 0f,
        targetValue = SpinnerShapeCount.toFloat(),
        animationSpec = infiniteRepeatable(tween(SpinnerShapeCount * 700, easing = LinearEasing), RepeatMode.Restart),
        label = "pullShape",
    )
    val loopRotation = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing), RepeatMode.Restart),
        label = "pullTurn",
    )
    SpinnerCanvas(
        t = { if (isRefreshing) loopT.value else fraction().coerceIn(0f, 1.2f) * (SpinnerShapeCount - 1) },
        rotation = { if (isRefreshing) loopRotation.value else fraction() * 360f },
        size = 48.dp,
        contained = true,
        modifier = modifier,
    )
}
