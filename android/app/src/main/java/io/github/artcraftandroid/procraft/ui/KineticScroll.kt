package io.github.artcraftandroid.procraft.ui

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import io.github.artcraftandroid.procraft.core.ScrollMotion
import io.github.artcraftandroid.procraft.core.scrollCoastAt
import io.github.artcraftandroid.procraft.core.scrollCoastVelocity
import io.github.artcraftandroid.procraft.core.scrollDrag
import io.github.artcraftandroid.procraft.core.scrollDragVelocity
import io.github.artcraftandroid.procraft.core.scrollFlingVelocity
import io.github.artcraftandroid.procraft.core.scrollMotion
import io.github.artcraftandroid.procraft.core.scrollMotionAt
import io.github.artcraftandroid.procraft.core.scrollPullDistance
import kotlin.math.abs

@Composable
internal fun rememberScrollFling(): FlingBehavior {
    val density = LocalDensity.current.density
    return remember(density) { ScrollFling(density) }
}

private class ScrollFling(private val density: Float) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        if (initialVelocity == 0f) return 0f
        val velocity = initialVelocity / density
        var travelled = 0f
        val start = withFrameNanos { it }
        while (true) {
            val seconds = withFrameNanos { (it - start) / 1e9f }
            val sample = scrollCoastAt(velocity, seconds)
            val wanted = (sample.position - travelled) * density
            val consumed = scrollBy(wanted)
            travelled += consumed / density
            if (abs(wanted - consumed) > 0.5f) return scrollCoastVelocity(velocity, travelled) * density
            if (sample.done) return 0f
        }
    }
}

@Composable
internal fun rememberScrollEdges(orientation: Orientation = Orientation.Vertical): OverscrollEffect {
    val density = LocalDensity.current.density
    return remember(orientation, density) { ScrollEdges(orientation, density) }
}

@Composable
internal fun Modifier.kineticVerticalScroll(state: ScrollState): Modifier =
    verticalScroll(state, overscrollEffect = rememberScrollEdges(), flingBehavior = rememberScrollFling())

@Composable
internal fun Modifier.kineticHorizontalScroll(state: ScrollState): Modifier =
    horizontalScroll(
        state,
        overscrollEffect = rememberScrollEdges(Orientation.Horizontal),
        flingBehavior = rememberScrollFling(),
    )

/** Compose lays out and virtualizes the list. Rust calculates the exposed distance at an edge. */
private class ScrollEdges(
    orientation: Orientation,
    private val density: Float,
    private val panel: PanelScroll? = null,
) : OverscrollEffect {
    private val vertical = orientation == Orientation.Vertical
    private var displacement by mutableFloatStateOf(0f)
    private var viewport = 1f
    private var generation = 0L
    private var returning = false
    private var activeFling: Pair<Float, Long>? = null
    private var caught: Pair<Float, Long>? = null

    private fun along(offset: Offset) = if (vertical) offset.y else offset.x
    private fun along(speed: Velocity) = if (vertical) speed.y else speed.x
    private fun offset(amount: Float) = if (vertical) Offset(0f, amount) else Offset(amount, 0f)
    private fun reboundVelocity(amount: Float) = if (vertical) Velocity(0f, amount) else Velocity(amount, 0f)

    override val node: DelegatableNode = object : Modifier.Node(), LayoutModifierNode {
        override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
            val child = measurable.measure(constraints)
            viewport = (if (vertical) child.height else child.width) / density
            return layout(child.width, child.height) {
                child.placeWithLayer(0, 0) {
                    if (vertical) translationY = displacement * density else translationX = displacement * density
                }
            }
        }

        override fun onDetach() {
            generation++
            returning = false
            displacement = 0f
            activeFling = null
            caught = null
        }
    }

    override val isInProgress: Boolean get() = displacement != 0f || returning

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        if (panel?.holdingPenTap == true) return delta
        if (source != NestedScrollSource.UserInput) return performScroll(delta)
        activeFling?.let { (speed, start) ->
            val now = System.nanoTime()
            caught = scrollCoastAt(speed, (now - start) / 1e9f).velocity to now
            activeFling = null
        }
        generation++
        returning = false
        val input = along(delta) / density
        var unwound = 0f
        if (input * displacement < 0f) {
            val pull = scrollPullDistance(displacement, viewport)
            unwound = if (abs(input) < abs(pull)) input else -pull
            displacement = if (unwound == -pull) 0f else scrollDrag(displacement, unwound, 0f, 0f, viewport)
        }
        val released = offset(unwound * density)
        val available = delta - released
        val consumed = performScroll(available)
        val remaining = along(available - consumed) / density
        if (remaining == 0f) return released + consumed
        displacement = scrollDrag(displacement, remaining, 0f, 0f, viewport)
        return released + consumed + offset(remaining * density)
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        val gesture = ++generation
        val held = displacement
        val now = System.nanoTime()
        val incoming = along(velocity) / density
        val launch = if (panel?.stopPenFling() == true) 0f else {
            caught?.let { (previous, touched) ->
                scrollFlingVelocity(incoming, previous, (now - touched) / 1e9f)
            } ?: incoming
        }
        caught = null
        activeFling = null
        val available = if (held == 0f) reboundVelocity(launch * density) else {
            val speed = scrollDragVelocity(held, launch, 0f, 0f, viewport)
            val rebound = returnToEdge(held, speed, gesture) ?: return
            reboundVelocity(rebound * density)
        }
        activeFling = along(available) / density to System.nanoTime()
        val remaining = along(available - performFling(available)) / density
        if (gesture == generation) activeFling = null
        if (remaining != 0f && gesture == generation) returnToEdge(0f, remaining, gesture)
    }

    private suspend fun returnToEdge(from: Float, velocity: Float, gesture: Long): Float? {
        val motion = scrollMotion(from, velocity, 0f, 0f, 0f)
        returning = true
        try {
            val start = withFrameNanos { it }
            while (gesture == generation) {
                val time = withFrameNanos { (it - start) / 1e9f }
                if (gesture != generation || panel?.holdingPenTap == true) return null
                if (motion is ScrollMotion.Reenter && time >= motion.hitTime) {
                    displacement = 0f
                    return motion.hitVelocity
                }
                val sample = scrollMotionAt(motion, time)
                displacement = sample.position
                if (sample.done) return 0f
            }
            return null
        } finally {
            if (gesture == generation) returning = false
        }
    }
}

@Composable
internal fun rememberPanelScroll(state: ScrollableState): PanelScroll {
    val density = LocalDensity.current.density
    return remember(state, density) { PanelScroll(state, density) }
}

internal class PanelScroll(state: ScrollableState, density: Float) {
    private var pen: PenPress? = null
    val edges: OverscrollEffect = ScrollEdges(Orientation.Vertical, density, this)
    val holdingPenTap: Boolean get() = pen?.let { it.pressed && !it.moved } == true

    fun stopPenFling(): Boolean {
        val press = pen ?: return false
        if (!press.pressed) pen = null
        return !press.moved
    }

    // Scrollable catches a moving list on down. Keep the row's tap while it does that.
    val input = Modifier.pointerInput(state, this) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            pen = null
            if (down.isConsumed || down.type != PointerType.Stylus || !(state.isScrollInProgress || edges.isInProgress)) {
                return@awaitEachGesture
            }
            val press = PenPress(down.id, down.uptimeMillis, down.position, viewConfiguration.touchSlop)
            pen = press
            try {
                while (press.pressed) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    press.update(change.position, change.pressed, event.changes.any { it.id != down.id && it.pressed })
                }
            } finally {
                press.release()
            }
        }
    }

    fun caughtPen(down: PointerInputChange): PenPress? =
        pen?.takeIf { down.isConsumed && it.id == down.id && it.time == down.uptimeMillis }
}

internal class PenPress(val id: PointerId, val time: Long, private val start: Offset, private val slop: Float) {
    var pressed = true
        private set
    var moved = false
        private set

    fun update(position: Offset, pressed: Boolean, extraPointer: Boolean) {
        this.pressed = pressed
        moved = moved || extraPointer || (position - start).getDistance() >= slop
    }

    fun release() {
        pressed = false
    }
}

@Composable
internal fun Modifier.tapDuringScroll(panel: PanelScroll, enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val click = rememberUpdatedState(onClick)
    if (!enabled) return this
    return pointerInput(panel) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val press = panel.caughtPen(down) ?: return@awaitEachGesture
            while (!press.moved) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (press.moved || change.isConsumed) break
                if (!change.pressed) {
                    val (x, y) = change.position
                    if (change.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis &&
                        x >= 0f && x < size.width && y >= 0f && y < size.height
                    ) {
                        change.consume()
                        click.value()
                    }
                    break
                }
            }
        }
    }
}

@Composable
internal fun Modifier.panelClickable(panel: PanelScroll, catchTap: Boolean = true, onClick: () -> Unit): Modifier =
    tapDuringScroll(panel, enabled = catchTap, onClick = onClick).clickable(onClick = onClick)

internal class ListBookmark {
    internal data class Position(val index: Int, val offset: Int)

    var position: Position? = null
        private set

    @Composable
    fun rememberListState(): LazyListState {
        val list = remember(this) { LazyListState(position?.index ?: 0, position?.offset ?: 0) }
        fun read() = if (list.layoutInfo.totalItemsCount == 0) null
            else Position(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        LaunchedEffect(list) {
            snapshotFlow { read() }.collect { if (it != null) position = it }
        }
        DisposableEffect(list) {
            onDispose { read()?.let { position = it } }
        }
        return list
    }
}

internal fun rowSwipeStarts(moved: Offset, threshold: Float): Boolean =
    abs(moved.x) >= threshold && abs(moved.x) >= 2 * abs(moved.y)

internal suspend fun PointerInputScope.detectRowSwipe(
    canSwipe: () -> Boolean = { true },
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val threshold = maxOf(14.dp.toPx(), viewConfiguration.touchSlop)
        while (canSwipe()) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed || change.isConsumed || event.changes.count { it.pressed } > 1) break
            val moved = change.position - down.position
            if (rowSwipeStarts(moved, threshold)) {
                change.consume()
                onDragStart()
                onDrag(moved.x)
                val finished = horizontalDrag(down.id) {
                    if (canSwipe()) onDrag(it.positionChange().x)
                    it.consume()
                }
                if (finished && canSwipe()) onDragEnd() else onDragCancel()
                break
            }
            if (abs(moved.y) >= viewConfiguration.touchSlop && abs(moved.x) < 2 * abs(moved.y)) break
            if (awaitPointerEvent(PointerEventPass.Final).changes.any { it.id == down.id && it.isConsumed }) break
        }
    }
}
