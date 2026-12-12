package io.github.artcraftandroid.procraft.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The layers' rows ([SlidingLayerRow]) in a list that scrolls, touched as a finger does ([RowSwipeTouch]): a drag
 * within 45 degrees of straight up or down scrolls the list at any speed and slides no layer; one more sideways than
 * that slides the layer (left to its buttons, right to pick it) and leaves the list where it was. The rows 69 high.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class LayerRowSwipeTouchTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ActivityKnown()).around(compose)

    private lateinit var list: LazyListState
    private var opened by mutableStateOf<Int?>(null)
    private var picks = 0

    /** How far the finger went across (points, left negative) as each drag let go. */
    private val moves = mutableListOf<Float>()

    private val touch by lazy {
        RowSwipeTouch(compose, RowSwipeTouch.tagged("row"), toTop = { list.scrollToItem(0) }, toMiddle = { list.scrollToItem(20) }, shut = { opened = null })
    }

    private fun show(stock: Boolean = false) {
        compose.setContent {
            list = rememberLazyListState()
            LazyColumn(Modifier.fillMaxSize().testTag(RowSwipeTouch.LIST), state = list) {
                items(40) { i ->
                    val row: @Composable () -> Unit = { Box(Modifier.fillMaxWidth().height(69.dp).testTag("row$i").clickable {}) }
                    if (stock) {
                        StockRow(row)
                    } else {
                        SlidingLayerRow(
                            i, 3, open = opened == i, enabled = true, onOpen = { opened = if (it) i else null }, onPick = { picks++ },
                            // the core's rule (21 points left opens, anything back right shuts), its moves kept
                            opens = { moved, open ->
                                moves += moved
                                if (open) moved <= 2f else moved < -21f
                            },
                            actions = { repeat(3) { Box(Modifier.width(82.dp).fillMaxHeight()) } },
                            content = row,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun aSlantedDragScrollsTheListAndSlidesNoLayer() {
        show()
        touch.assertSlantsScroll()
        assertEquals(null, opened)
        assertEquals(0, picks)
    }

    @Test
    fun aDragMoreSidewaysThan45DegreesSlidesTheLayer() {
        show()
        touch.assertSidewaysSlides(listOf(-1, 1))
    }

    /** Swiped left it opens, the finger's whole way told (slop and all); swiped back right it shuts; a little right it is picked. */
    @Test
    fun aLayerSwipedLeftOpensBackShutsAndRightIsPicked() {
        show()
        for (speed in RowSwipeTouch.SPEEDS) {
            val y = touch.middleOf("row3")
            touch.swipe(y, -60f, speed)
            assertEquals("swiped left ${speed.name}", 3, opened)
            assertEquals("the finger's way, ${speed.name}", -60f, moves.last(), 0.5f)
            // on what shows of the open row
            touch.swipe(y, 20f, speed, x = 30f)
            assertEquals("swiped back ${speed.name}", null, opened)
            assertEquals("the finger's way back, ${speed.name}", 20f, moves.last(), 0.5f)
            val before = picks
            touch.swipe(y, 60f, speed)
            assertEquals("swiped right ${speed.name}", before + 1, picks)
            assertEquals(null, opened)
        }
    }

    @Test
    fun composesOwnSidewaysDragTakesSlantedDrags() {
        show(stock = true)
        touch.assertStockRowsTakeSlants()
    }
}
