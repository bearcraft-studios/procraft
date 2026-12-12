package io.github.artcraftandroid.procraft.canvas

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import io.github.artcraftandroid.procraft.ui.ActivityKnown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A nightly's tester: the brush studio's sliders answered late. A page of the studio's controls, each
 * reading its own value as the studio's do, one slider dragged a step a frame: only that control
 * recomposes, once a step. With the values in one state map, as they were, every control on the
 * page recomposed at every step (seen first, so the test sees the fault). Printed: how many
 * recompositions the drag cost each way.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class StudioValuesTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ActivityKnown()).around(compose)

    /** Where a page's values are kept: read and set by key. */
    private class Store(val read: (String) -> Float, val write: (String, Float) -> Unit)

    private val keys = listOf("pressure_size", "pressure_flow", "pressure_opacity", "pressure_bleed", "tilt_opacity", "tilt_gradation", "tilt_bleed", "tilt_size")
    private val steps = 60

    /** A control, recomposed as the studio's are when the value it reads changes; counted. */
    @Composable
    private fun Control(store: Store, key: String, counts: IntArray, i: Int) {
        SideEffect { counts[i]++ }
        Text("${(store.read(key) * 100).toInt()}%")
    }

    /**
     * A page shown on each of [stores] (a test shows content once), the second slider of each dragged [steps] steps
     * in turn: each page's controls' recompositions during its own drag.
     */
    private fun dragged(stores: List<Store>): List<IntArray> {
        val counts = stores.map { IntArray(keys.size) }
        compose.setContent {
            Column { stores.forEachIndexed { p, store -> keys.forEachIndexed { i, key -> Control(store, key, counts[p], i) } } }
        }
        compose.waitForIdle()
        return stores.mapIndexed { p, store ->
            counts.forEach { it.fill(0) }
            for (k in 1..steps) {
                compose.runOnUiThread { store.write(keys[1], k / steps.toFloat()) }
                compose.waitForIdle()
            }
            counts[p].copyOf()
        }
    }

    @Test
    fun aSliderDraggedRecomposesOnlyItsOwnControl() {
        val map = mutableStateMapOf<String, Float>()
        val values = StudioValues()
        val (was, now) = dragged(listOf(Store({ map[it] ?: 0f }, { k, v -> map[k] = v }), Store({ values[it] }, { k, v -> values[k] = v })))
        println("recompositions in a drag of $steps steps, by control: one map (as it was) ${was.toList()}, a state each ${now.toList()}")
        // as it was: every control on the page at every step
        assertTrue("one map: the other controls stayed (${was.toList()}): the test sees no fault", was.withIndex().all { (i, n) -> i == 1 || n >= steps })
        // now: the dragged one once a step, the rest never
        assertEquals(steps, now[1])
        now.withIndex().filter { it.index != 1 }.forEach { (i, n) -> assertEquals("control ${keys[i]} recomposed", 0, n) }
    }

    @Test
    fun aValueNeverSetReadsNoneAndKeepsWhatItIsGiven() {
        val values = StudioValues()
        assertEquals(0f, values["spacing"])
        values["spacing"] = 0.25f
        values["size"] = 0.5f
        assertEquals(0.25f, values["spacing"])
        assertEquals(0.5f, values["size"])
    }
}
