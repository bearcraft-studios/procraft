package io.github.artcraftandroid.procraft.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.roundToInt

/**
 * The QuickMenu's menus list, its rows sliding on [menuRowSwipe] as the picker's do, touched as a finger does
 * ([RowSwipeTouch]): a drag within 45 degrees of straight up or down scrolls the list at any speed and slides no
 * menu; one more sideways than that slides the menu (left, to Delete) and leaves the list where it was. The rows 47
 * high; Delete opens 70 wide.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class QuickMenuRowSwipeTouchTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ActivityKnown()).around(compose)

    private lateinit var list: LazyListState
    private var swipe by mutableStateOf<Pair<Int, Float>?>(null)
    private var taps = 0
    private val deleted = mutableListOf<Int>()

    private val touch by lazy {
        RowSwipeTouch(compose, RowSwipeTouch.tagged("row"), toTop = { list.scrollToItem(0) }, toMiddle = { list.scrollToItem(20) }, shut = { swipe = null })
    }

    private fun show(stock: Boolean = false) {
        compose.setContent {
            list = rememberLazyListState()
            LazyColumn(Modifier.fillMaxSize().testTag(RowSwipeTouch.LIST), state = list) {
                items(40) { i ->
                    if (stock) {
                        StockRow { Box(Modifier.fillMaxWidth().height(47.dp).testTag("row$i").clickable {}) }
                    } else {
                        val slid = { swipe?.takeIf { it.first == i }?.second ?: 0f }
                        Box(
                            Modifier.fillMaxWidth().height(47.dp)
                                .menuRowSwipe(i to 40, true, 70f, slid, { swipe = it?.let { o -> i to o } }) { deleted += i }
                                .pointerInput(i) { detectTapGestures { taps++ } },
                        ) {
                            Box(Modifier.offset { IntOffset(slid().roundToInt(), 0) }.fillMaxSize().testTag("row$i"))
                        }
                    }
                }
            }
        }
    }

    @Test
    fun aSlantedDragScrollsTheListAndSlidesNoMenu() {
        show()
        touch.assertSlantsScroll()
        assertEquals(null, swipe)
        assertEquals(emptyList<Int>(), deleted)
    }

    @Test
    fun aDragMoreSidewaysThan45DegreesSlidesTheMenu() {
        show()
        touch.assertSidewaysSlides(listOf(-1))
    }

    /** Swiped past half the Delete it stays open on it; past most of the row the menu goes; a tap still chooses. */
    @Test
    fun aMenuSwipedLeftOpensOrGoes() {
        show()
        for (speed in RowSwipeTouch.SPEEDS) {
            val y = touch.middleOf("row3")
            touch.swipe(y, -50f, speed)
            assertEquals("swiped left ${speed.name}", 3 to -70f, swipe)
            compose.runOnIdle { swipe = null }
            touch.swipe(y, -250f, speed)
            assertEquals("swiped across ${speed.name}", 3, deleted.lastOrNull())
            assertEquals(null, swipe)
        }
        assertEquals(3, deleted.size)
        val tapped = taps
        compose.onRoot().performTouchInput { click(androidx.compose.ui.geometry.Offset(centerX, touch.middleOf("row3"))) }
        compose.waitForIdle()
        assertEquals(tapped + 1, taps)
    }

    @Test
    fun composesOwnSidewaysDragTakesSlantedDrags() {
        show(stock = true)
        touch.assertStockRowsTakeSlants()
    }
}
