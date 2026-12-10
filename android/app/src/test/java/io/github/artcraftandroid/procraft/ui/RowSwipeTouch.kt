package io.github.artcraftandroid.procraft.ui

import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Rows that slide sideways in a list that scrolls up and down, touched as a finger does (the screen 320 by 470
 * pixels, a pixel a point; the list tagged [LIST] and filling it). A row's own test shows its rows and says which
 * nodes move with them ([rows], told apart by tag or text), how to scroll the list to its middle ([toMiddle]) and
 * back ([toTop]), and how to shut its rows ([shut]). A drag is told by what it did while the finger was still down:
 * how far a row slid, how far the list scrolled.
 */
internal class RowSwipeTouch(
    private val compose: ComposeContentTestRule,
    private val rows: SemanticsMatcher,
    private val toTop: suspend () -> Unit,
    private val toMiddle: suspend () -> Unit,
    private val shut: () -> Unit = {},
) {
    data class Done(val slid: Float, val scrolled: Float)

    /** A speed: a drag's moves, [periodMs] apart. */
    data class Speed(val name: String, val moves: Int, val periodMs: Long)

    /** Where each row's moving node lies (root pixels), by its tag or text. */
    private fun at(): Map<String, Offset> = nodes().associate { key(it) to it.positionInRoot }

    private fun nodes(): List<SemanticsNode> = compose.onAllNodes(rows, useUnmergedTree = true).fetchSemanticsNodes()

    /**
     * A finger put down on the list's middle and moved [length] pixels up (or [downward]) at [degrees] from straight up
     * or down, leaning [lean] (-1 left, 1 right), at [speed]; what it did before it lifted. The list is put back after.
     */
    fun drag(degrees: Double, lean: Int, speed: Speed, downward: Boolean = false, length: Float = 150f): Done {
        val r = Math.toRadians(degrees)
        val way = Offset((lean * length * sin(r)).toFloat(), ((if (downward) 1 else -1) * length * cos(r)).toFloat())
        // going down, the list starts scrolled so it can
        if (downward) compose.runOnIdle { runBlocking { toMiddle() } }
        compose.waitForIdle()
        val before = at()
        compose.onNodeWithTag(LIST).performTouchInput {
            val start = Offset(centerX, if (downward) height * 0.3f else height * 0.7f)
            down(start)
            for (k in 1..speed.moves) moveTo(start + way * (k / speed.moves.toFloat()), delayMillis = speed.periodMs)
        }
        compose.waitForIdle()
        val after = at()
        val both = before.keys intersect after.keys
        assertTrue("no row stayed in sight", both.isNotEmpty())
        val slid = both.maxOf { abs(after.getValue(it).x - before.getValue(it).x) }
        val scrolled = both.maxOf { abs(after.getValue(it).y - before.getValue(it).y) }
        compose.onNodeWithTag(LIST).performTouchInput { up() }
        compose.waitForIdle()
        compose.runOnIdle {
            shut()
            runBlocking { toTop() }
        }
        compose.waitForIdle()
        return Done(slid, scrolled)
    }

    /** Drags within 45 degrees of straight up or down, either way, leaning either way, at every speed: each scrolls the list and slides no row. */
    fun assertSlantsScroll() {
        for (speed in SPEEDS) for (lean in listOf(-1, 1)) for (downward in listOf(false, true)) {
            for (degrees in listOf(0.0, 10.0, 20.0, 30.0, 45.0)) {
                val done = drag(degrees, lean, speed, downward)
                val what = "$degrees degrees ${if (downward) "down" else "up"}, leaning ${if (lean < 0) "left" else "right"}, ${speed.name}: $done"
                println(what)
                assertEquals("slid a row, $what", 0f, done.slid, 0.5f)
                assertTrue("didn't scroll, $what", done.scrolled > 50f)
            }
        }
    }

    /**
     * Drags more sideways than 45 degrees at every speed: none scrolls the list, and each leaning a way the rows go
     * ([slides]: -1 left, 1 right) slides one.
     */
    fun assertSidewaysSlides(slides: List<Int>) {
        for (speed in SPEEDS) for (lean in listOf(-1, 1)) {
            for (degrees in listOf(60.0, 75.0, 90.0)) {
                val done = drag(degrees, lean, speed)
                val what = "$degrees degrees, leaning ${if (lean < 0) "left" else "right"}, ${speed.name}: $done"
                println(what)
                if (lean in slides) assertTrue("didn't slide, $what", done.slid > 20f)
                assertEquals("scrolled, $what", 0f, done.scrolled, 0.5f)
            }
        }
    }

    /**
     * The cause, shown on the same drags with rows sliding on Compose's own sideways drag ([StockRow]): a row takes a
     * press once it has gone the touch slop across, however far it went up or down, before the list (its parent,
     * told after it) can: a flick at 20 or 30 degrees, whose first move is past both slops, and a drag at 45 degrees.
     */
    fun assertStockRowsTakeSlants() {
        val taken = mutableListOf<String>()
        for (speed in SPEEDS) for (degrees in listOf(10.0, 20.0, 30.0, 45.0)) {
            val done = drag(degrees, -1, speed)
            println("stock: $degrees degrees, ${speed.name}: $done")
            if (done.slid > 0.5f) taken += "$degrees ${speed.name}"
        }
        println("stock rows slid on: $taken")
        assertTrue("stock rows slid on: $taken", "20.0 flick" in taken && "30.0 flick" in taken && "45.0 slow" in taken)
    }

    /** A finger put down at [y], [x] across (the list's middle unless said), moved [dx] sideways at [speed] and lifted. */
    fun swipe(y: Float, dx: Float, speed: Speed, x: Float? = null) {
        compose.onNodeWithTag(LIST).performTouchInput {
            val start = Offset(x ?: centerX, y)
            down(start)
            for (k in 1..speed.moves) moveTo(start + Offset(dx * k / speed.moves, 0f), delayMillis = speed.periodMs)
            up()
        }
        compose.waitForIdle()
    }

    /** How far down (root pixels) the middle of the row whose moving node is [key] lies. */
    fun middleOf(key: String): Float = nodes().first { key(it) == key }.boundsInRoot.center.y

    /** A tap on the middle of what says [text] across [y]. */
    fun tap(text: String, y: Float) {
        val node = compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().first { y in it.boundsInRoot.top..it.boundsInRoot.bottom }
        compose.onRoot().performTouchInput { click(node.boundsInRoot.center) }
        compose.waitForIdle()
    }

    companion object {
        const val LIST = "list"

        /** A drag of 150 pixels slowly, quickly and flicked. */
        val SPEEDS = listOf(Speed("slow", 50, 16), Speed("quick", 5, 16), Speed("flick", 2, 8))

        private fun key(n: SemanticsNode): String =
            n.config.getOrNull(SemanticsProperties.TestTag) ?: n.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }.orEmpty()

        /** Nodes tagged from [prefix] on. */
        fun tagged(prefix: String) = SemanticsMatcher("tagged $prefix…") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true }

        /** Text saying [prefix] first. */
        fun saying(prefix: String) = SemanticsMatcher("saying $prefix…") { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text.startsWith(prefix) } == true }
    }
}

/** A row as the lists' were: sliding on Compose's own sideways drag. */
@Composable
internal fun StockRow(content: @Composable () -> Unit) {
    val at = remember { mutableFloatStateOf(0f) }
    Box(
        Modifier.offset { IntOffset(at.floatValue.roundToInt(), 0) }.pointerInput(Unit) {
            // let go, it goes back at once (to be measured afresh)
            detectHorizontalDragGestures(onDragEnd = { at.floatValue = 0f }, onDragCancel = { at.floatValue = 0f }) { change, amount ->
                change.consume()
                at.floatValue += amount
            }
        },
    ) { content() }
}

/** The test's activity (no app manifest lists it) made known to Robolectric's package manager before it starts. */
internal class ActivityKnown : TestWatcher() {
    override fun starting(description: Description) {
        val app = RuntimeEnvironment.getApplication()
        val info = ActivityInfo().apply {
            name = ComponentActivity::class.java.name
            packageName = app.packageName
            applicationInfo = app.applicationInfo
        }
        Shadows.shadowOf(app.packageManager).addOrUpdateActivity(info)
    }
}
