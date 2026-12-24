package com.repknot.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The sideways movement of the title and table while they are swiped to another exercise. */
internal class SlideState(private val scope: CoroutineScope) {
    private val moved = Animatable(0f)
    val offset get() = moved.value

    fun drag(to: Float) {
        scope.launch { moved.snapTo(to) }
    }

    /** Back to rest, [from] where the content should arrive, if not from where it is. */
    fun settle(from: Float? = null) {
        scope.launch {
            from?.let { moved.snapTo(it) }
            moved.animateTo(0f, tween(180))
        }
    }
}

/**
 * The gestures on the header and the table; the first 9 dp decide the axis. Down pulls the exercise
 * list out, only when [canPull] (the table is at its top). Sideways opens the next (1) or previous
 * (-1) exercise past 60 dp, and resists where there is none. Events are taken on the way down, so
 * a swipe never also taps the name. The system back gesture is not excluded here.
 */
@Composable
internal fun Modifier.loggerGestures(
    slide: SlideState, list: PullDownState, canPull: () -> Boolean, has: (Int) -> Boolean, step: (Int) -> Unit,
    active: (Boolean) -> Unit,
): Modifier {
    val latestCanPull by rememberUpdatedState(canPull)
    val latestHas by rememberUpdatedState(has)
    val latestStep by rememberUpdatedState(step)
    val latestActive by rememberUpdatedState(active)
    return pointerInput(slide, list) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var sideways = false
            var pulling = false
            try {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    val drag = change.position - down.position
                    if (!change.pressed) {
                        if (!sideways && !pulling) break
                        // A cancelled pointer arrives as an already consumed release.
                        val cancelled = change.isConsumed
                        change.consume()
                        if (pulling) list.settle(!cancelled && drag.y > 70.dp.toPx())
                        else {
                            val delta = if (drag.x < 0) 1 else -1
                            if (!cancelled && abs(drag.x) > 60.dp.toPx() && latestHas(delta)) {
                                latestStep(delta)
                                slide.settle(from = delta * size.width * 0.3f)
                            } else slide.settle()
                        }
                        sideways = false
                        pulling = false
                        break
                    }
                    if (!sideways && !pulling) {
                        if (change.isConsumed) break
                        if (drag.getDistance() < 9.dp.toPx()) continue
                        sideways = abs(drag.x) > abs(drag.y)
                        pulling = !sideways && drag.y > 0 && latestCanPull()
                        if (!sideways && !pulling) break
                        latestActive(true)
                    }
                    change.consume()
                    if (pulling) list.drag(drag.y / 220.dp.toPx())
                    else slide.drag(if (latestHas(if (drag.x < 0) 1 else -1)) drag.x else drag.x * 0.2f)
                }
            } finally {
                // Interrupted before a release: put everything back.
                if (pulling) list.settle(false) else if (sideways) slide.settle()
                latestActive(false)
            }
        }
    }
}
