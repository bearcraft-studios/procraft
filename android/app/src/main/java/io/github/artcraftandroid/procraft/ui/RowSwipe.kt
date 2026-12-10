package io.github.artcraftandroid.procraft.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * How far a press on a row of a list that scrolls up and down goes before it is told what it is, as the
 * original's rows do: gone this far sideways while still within this far up or down, it slides the row; gone
 * this far up or down first, it is the list's, and the row stays where it is until the finger lifts.
 */
internal val RowSwipeSlop = 10.dp

/** What a press on a row that slides is so far. */
internal enum class RowSwipeWay { UNDECIDED, SLIDES, SCROLLS }

/**
 * What a press on a row that slides is once the finger has gone from [fromX], [fromY] to [toX], [toY]
 * (pixels from where it came down; undecided at the first): past [slop] sideways first, it slides the row;
 * past it up or down first, or both at once, the list has it. Between two samples the finger is taken to
 * have gone straight, so a quick flick whose first sample is already past both is told by its direction, as
 * a slow drag is: anything within 45 degrees of straight up or down scrolls.
 */
internal fun rowSwipeWay(fromX: Float, fromY: Float, toX: Float, toY: Float, slop: Float): RowSwipeWay {
    val across = abs(toX) > slop
    val along = abs(toY) > slop
    return when {
        !across && !along -> RowSwipeWay.UNDECIDED
        !across -> RowSwipeWay.SCROLLS
        !along -> RowSwipeWay.SLIDES
        // both passed in this step: whichever it passed first (the list's when they're even)
        passedAt(fromY, toY, slop) <= passedAt(fromX, toX, slop) + EVEN -> RowSwipeWay.SCROLLS
        else -> RowSwipeWay.SLIDES
    }
}

/** How far along a step from [from] to [to] (0 to 1) the finger passed [slop] either way, [to] being past it. */
private fun passedAt(from: Float, to: Float, slop: Float): Float {
    val step = to - from
    if (step == 0f) return 0f
    return ((if (to > 0f) slop else -slop) - from) / step
}

/** Passed this close together (a part of the step), the two ways count as passed at once. */
private const val EVEN = 1e-3f

/**
 * A row's sideways drag in a list that scrolls up and down: [rowSwipeWay] tells it from the list's scroll,
 * sample by sample (the ones a move event carries between its last and this one too). It starts only once the
 * press slides the row ([onDragStart], where the finger is), and its first move ([onHorizontalDrag]) is how far
 * the finger has gone sideways past [RowSwipeSlop], so the row starts from where it lay. Taken by the list
 * first, or gone up or down first, the press is left alone until the finger lifts. Each move is the finger's
 * sideways step; [onDragEnd] when it lifts, [onDragCancel] when something else takes the press.
 */
internal suspend fun PointerInputScope.detectRowSwipe(
    onDragStart: (Offset) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    onHorizontalDrag: (change: PointerInputChange, dragAmount: Float) -> Unit,
) {
    val slop = RowSwipeSlop.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val start = awaitRowSwipeStart(down, slop) ?: return@awaitEachGesture
        onDragStart(start.position)
        val across = start.position.x - down.position.x
        onHorizontalDrag(start, across - Math.copySign(slop, across))
        val lifted = horizontalDrag(start.id) {
            onHorizontalDrag(it, it.positionChange().x)
            it.consume()
        }
        if (lifted) onDragEnd() else onDragCancel()
    }
}

/**
 * The move of the press [down] that slides its row (taken), or null when it is the list's: gone up or down
 * first, taken by the list (whose own slop may come sooner), or lifted.
 */
private suspend fun AwaitPointerEventScope.awaitRowSwipeStart(down: PointerInputChange, slop: Float): PointerInputChange? {
    var was = Offset.Zero
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return null
        if (change.isConsumed || !change.pressed) return null
        val samples = change.historical.map { it.position - down.position } + (change.position - down.position)
        for (at in samples) {
            when (rowSwipeWay(was.x, was.y, at.x, at.y, slop)) {
                RowSwipeWay.SLIDES -> {
                    change.consume()
                    return change
                }
                RowSwipeWay.SCROLLS -> return null
                RowSwipeWay.UNDECIDED -> was = at
            }
        }
        // still undecided: the list (a parent, after this row) may take it on this pass
        awaitPointerEvent(PointerEventPass.Final)
        if (change.isConsumed) return null
    }
}
