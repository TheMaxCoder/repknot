package com.repknot.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.repknot.app.ui.theme.RestOvertime
import com.repknot.app.ui.theme.RestOvertimeFill
import kotlin.math.PI
import kotlin.math.sin
import com.repknot.app.ui.theme.GlassTint
import com.repknot.app.ui.theme.glassBorder

/**
 * The bottom button, which is also the rest timer: the elapsed rest at its end and a fill that
 * grows towards the target behind a wave that calms down. Past the target it turns warm. It is
 * the only part of the logger that reads the ticking clock. [timed] false shows no timer.
 */
@Composable
internal fun RestButton(label: String, timed: Boolean, session: WorkoutUiState.Session, now: () -> Long,
                        overrides: Map<String, Int>, onClick: () -> Unit) {
    val rest = if (timed) restState(now(), session.row.status, session.exercises.flatMap { it.sets }) else null
    val rested = session.exercises.firstOrNull { it.row.id == rest?.sessionExerciseId }
    val target = rested?.let { restTargetS(it.row.exerciseId, it.programRestS, overrides) }
    val elapsed = rest?.elapsedS?.takeIf { target != null }
    val over = elapsed != null && elapsed >= target!!
    val fill = MaterialTheme.colorScheme.primaryContainer
    val content = if (over) RestOvertime else MaterialTheme.colorScheme.onPrimaryContainer
    val container = if (over) RestOvertimeFill else GlassTint
    val edge = glassBorder()
    val progress by animateFloatAsState(if (elapsed == null || over) 0f else restProgress(elapsed, target!!), tween(600), label = "rest")
    // The wave moves only while its edge shows; with system animations off it stands still.
    val filling by remember { derivedStateOf { progress > 0f } }
    val phase = if (filling && !over) wavePhase() else null
    Row(Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(30.dp)).background(container)
        .border(edge, RoundedCornerShape(30.dp))
        .drawBehind {
            if (progress <= 0f || over) return@drawBehind
            // The wave's height falls to nothing as the target nears.
            val amplitude = 6.dp.toPx() * (1f - progress) * minOf(1f, progress * 12f)
            val edge = size.width * progress
            val step = 2.dp.toPx()
            fun x(y: Float) = edge + amplitude * sin((y / size.height * 1.5f + (phase?.value ?: 0f)) * 2f * PI.toFloat())
            val path = Path().apply {
                moveTo(0f, 0f)
                var y = 0f
                while (y < size.height) { lineTo(x(y), y); y += step }
                lineTo(x(size.height), size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(path, fill)
        }
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 26.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (elapsed == null) Arrangement.Center else Arrangement.spacedBy(12.dp)) {
        Text(label, if (elapsed == null) Modifier else Modifier.weight(1f), color = content, fontWeight = FontWeight.Medium,
            maxLines = 2, textAlign = if (elapsed == null) TextAlign.Center else TextAlign.Start, lineHeight = 1.2.em,
            autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 20.sp, stepSize = 0.5.sp))
        if (elapsed != null) {
            // Read with the button, and not announced each second: there is no live region.
            val spoken = if (over) stringResource(R.string.rest_spoken_over, restText(elapsed), restText(elapsed - target!!))
                else stringResource(R.string.rest_spoken, restText(elapsed), restText(target!!.toLong()))
            Text(restText(elapsed), Modifier.semantics { contentDescription = spoken }, color = content,
                fontSize = displaySize(34), maxLines = 1, softWrap = false)
        }
    }
}

/** Compose's infinite animation clock stops when the system duration scale is zero. */
@Composable
private fun wavePhase(): State<Float> = rememberInfiniteTransition(label = "rest wave").animateFloat(
    initialValue = 0f, targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(2250, easing = LinearEasing), RepeatMode.Restart), label = "phase")
