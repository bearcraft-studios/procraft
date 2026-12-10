package io.github.artcraftandroid.procraft.ui

import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Discord (scrolling the brushes up or down at a slant, quickly most of all, slid a brush open instead): the library's
 * brush rows ([SwipeBrush]) in a list that scrolls, touched as a finger does. A drag within 45 degrees of straight up
 * or down scrolls the list at any speed and slides no brush; one more sideways than that slides the brush and leaves
 * the list where it was. (The screen is 320 by 470 pixels, a pixel a point; the rows 60 high.)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BrushRowSwipeTouchTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ActivityKnown()).around(compose)

    private lateinit var list: LazyListState
    private var opened by mutableStateOf<Int?>(null)
    private var picks = 0

    /** What a drag did while the finger was still down: how far a row had slid, how far the list had scrolled. */
    private data class Done(val slid: Float, val scrolled: Int)

    /** A speed: the drag's 150 pixels in [moves] moves [periodMs] apart. */
    private data class Speed(val name: String, val moves: Int, val periodMs: Long)

    private val speeds = listOf(Speed("slow", 50, 16), Speed("quick", 5, 16), Speed("flick", 2, 8))

    /** The brushes' list, with the library's rows or ([stock]) rows sliding on Compose's own sideways drag. */
    private fun show(stock: Boolean) {
        val actions = listOf(
            SwipeAction(Blank, "Share") {},
            SwipeAction(Blank, "Duplicate") {},
            SwipeAction(Blank, "Delete") {},
        )
        compose.setContent {
            list = rememberLazyListState()
            LazyColumn(Modifier.fillMaxSize().testTag("list"), state = list) {
                items(40) { i ->
                    val row: @Composable () -> Unit = { Box(Modifier.fillMaxWidth().height(60.dp).testTag("row$i").clickable {}) }
                    if (stock) {
                        StockRow(row)
                    } else {
                        SwipeBrush(open = opened == i, onOpen = { opened = if (it) i else null }, actions = actions, onPick = { picks++ }, content = row)
                    }
                }
            }
        }
    }

    /**
     * A finger put down on the list's middle and moved 150 pixels up (or [downward]) at [degrees] from straight up or
     * down, leaning [lean] (-1 left, 1 right), at [speed]; what it did before it lifted. The list is put back after.
     */
    private fun drag(degrees: Double, lean: Int, speed: Speed, downward: Boolean = false, length: Float = 150f): Done {
        val r = Math.toRadians(degrees)
        val way = Offset((lean * length * sin(r)).toFloat(), ((if (downward) 1 else -1) * length * cos(r)).toFloat())
        // going down, the list starts scrolled so it can
        if (downward) compose.runOnIdle { runBlocking { list.scrollToItem(20) } }
        compose.waitForIdle()
        val from = scroll()
        compose.onNodeWithTag("list").performTouchInput {
            val start = Offset(centerX, if (downward) height * 0.3f else height * 0.7f)
            down(start)
            for (k in 1..speed.moves) moveTo(start + way * (k / speed.moves.toFloat()), delayMillis = speed.periodMs)
        }
        compose.waitForIdle()
        val slid = compose.onAllNodes(Rows).fetchSemanticsNodes().maxOf { abs(it.positionInRoot.x) }
        val scrolled = abs(scroll() - from)
        compose.onNodeWithTag("list").performTouchInput { up() }
        compose.waitForIdle()
        compose.runOnIdle {
            opened = null
            runBlocking { list.scrollToItem(0) }
        }
        compose.waitForIdle()
        return Done(slid, scrolled)
    }

    private fun scroll() = list.firstVisibleItemIndex * 60 + list.firstVisibleItemScrollOffset

    @Test
    fun aSlantedDragScrollsTheListAndSlidesNoBrush() {
        show(stock = false)
        for (speed in speeds) for (lean in listOf(-1, 1)) for (downward in listOf(false, true)) {
            for (degrees in listOf(0.0, 10.0, 20.0, 30.0, 45.0)) {
                val done = drag(degrees, lean, speed, downward)
                val what = "$degrees degrees ${if (downward) "down" else "up"}, leaning ${if (lean < 0) "left" else "right"}, ${speed.name}: $done"
                println(what)
                assertEquals("slid a brush, $what", 0f, done.slid, 0.5f)
                assertTrue("didn't scroll, $what", done.scrolled > 50)
            }
        }
        assertEquals(null, opened)
        assertEquals(0, picks)
    }

    @Test
    fun aDragMoreSidewaysThan45DegreesSlidesTheBrush() {
        show(stock = false)
        for (speed in speeds) for (lean in listOf(-1, 1)) {
            for (degrees in listOf(60.0, 75.0, 90.0)) {
                val done = drag(degrees, lean, speed)
                val what = "$degrees degrees, leaning ${if (lean < 0) "left" else "right"}, ${speed.name}: $done"
                println(what)
                assertTrue("didn't slide, $what", done.slid > 20f)
                assertEquals("scrolled, $what", 0, done.scrolled)
            }
        }
    }

    @Test
    fun aBrushSwipedLeftOpensAndRightIsPicked() {
        show(stock = false)
        for (speed in speeds) {
            // the row under the finger (from the list's middle, 70% down: row 5)
            compose.onNodeWithTag("list").performTouchInput {
                val start = Offset(centerX, height * 0.7f)
                down(start)
                for (k in 1..speed.moves) moveTo(start + Offset(-200f * k / speed.moves, 0f), delayMillis = speed.periodMs)
                up()
            }
            compose.waitForIdle()
            assertEquals("swiped left ${speed.name}", 5, opened)
            compose.runOnIdle { opened = null }
            compose.waitForIdle()
            val before = picks
            compose.onNodeWithTag("list").performTouchInput {
                val start = Offset(centerX, height * 0.7f)
                down(start)
                for (k in 1..speed.moves) moveTo(start + Offset(120f * k / speed.moves, 0f), delayMillis = speed.periodMs)
                up()
            }
            compose.waitForIdle()
            assertEquals("swiped right ${speed.name}", before + 1, picks)
        }
    }

    /**
     * The cause, shown on the same drags: with Compose's own sideways drag a row takes a press once it has gone the
     * touch slop across, however far it went up or down, before the list (its parent, told after it) can: a flick at
     * 20 or 30 degrees, whose first move is past both slops, and a drag at 45 degrees at any speed.
     */
    @Test
    fun composesOwnSidewaysDragTakesSlantedDrags() {
        show(stock = true)
        val taken = mutableListOf<String>()
        for (speed in speeds) for (degrees in listOf(10.0, 20.0, 30.0, 45.0)) {
            val done = drag(degrees, -1, speed)
            println("stock: $degrees degrees, ${speed.name}: $done")
            if (done.slid > 0.5f) taken += "$degrees ${speed.name}"
        }
        println("stock rows slid on: $taken")
        assertTrue("stock rows slid on: $taken", "20.0 flick" in taken && "30.0 flick" in taken && "45.0 slow" in taken)
    }
}

/** Rows of the brushes' list. */
private val Rows = SemanticsMatcher("a brush's row") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("row") == true }

/** An icon with nothing in it. */
private val Blank = ImageVector.Builder("blank", 19.dp, 19.dp, 19f, 19f).build()

/** A row as the library's were: sliding on Compose's own sideways drag. */
@Composable
private fun StockRow(content: @Composable () -> Unit) {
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
private class ActivityKnown : TestWatcher() {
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
