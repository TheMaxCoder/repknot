package com.repknot.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** Fills the screen from the bottom up to [progress] (0..1) behind a wavy edge; covers it when [full]. */
@Composable
fun RestWave(progress: () -> Float, full: () -> Boolean, modifier: Modifier = Modifier) {
    val value by animateFloatAsState(progress().coerceIn(0f, 1f), tween(600), label = "rest")
    val covering = full()
    val color = MaterialTheme.colorScheme.primaryContainer
    // Animate only while the edge is visible: not before a rest, nor once the wave covers the screen.
    val partial by remember { derivedStateOf { value > 0f } }
    val phase = if (partial && !covering) wavePhase() else null
    Canvas(modifier) {
        if (covering) { drawRect(color); return@Canvas }
        if (value <= 0f) return@Canvas
        val amplitude = 3.dp.toPx()
        val wavelength = 93.dp.toPx()
        val top = size.height * (1f - value * 0.98f)
        fun edge(x: Float) = top + amplitude * sin((x / wavelength + (phase?.value ?: 0f)) * 2f * PI.toFloat())
        val path = Path().apply {
            moveTo(0f, edge(0f))
            var x = 4.dp.toPx()
            while (x < size.width) { lineTo(x, edge(x)); x += 4.dp.toPx() }
            lineTo(size.width, edge(size.width))
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(path, color)
    }
}

/** Compose's infinite animation clock stops when the system duration scale is zero. */
@Composable
private fun wavePhase(): State<Float> = rememberInfiniteTransition(label = "rest wave").animateFloat(
    initialValue = 0f, targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(2250, easing = LinearEasing), RepeatMode.Restart), label = "phase")
