package io.github.artcraftandroid.procraft.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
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
 * A 3D model's mesh rows ([LockSlideRow]) in a list that scrolls, touched as a finger does ([RowSwipeTouch]): a drag
 * within 45 degrees of straight up or down scrolls the list at any speed and slides no row; one more sideways than
 * that slides the row (left to Lock, right to pick it with the others) and leaves the list where it was. The rows 69
 * high; each drag starts on fresh rows (they keep their own open state).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SubmeshRowSwipeTouchTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ActivityKnown()).around(compose)

    private lateinit var list: LazyListState
    private var fresh by mutableIntStateOf(0)
    private var locks = 0
    private var picks = 0

    private val touch by lazy {
        RowSwipeTouch(compose, RowSwipeTouch.tagged("row"), toTop = { list.scrollToItem(0) }, toMiddle = { list.scrollToItem(20) }, shut = { fresh++ })
    }

    private fun show(stock: Boolean = false) {
        compose.setContent {
            list = rememberLazyListState()
            LazyColumn(Modifier.fillMaxSize().testTag(RowSwipeTouch.LIST), state = list) {
                items(40) { i ->
                    if (stock) {
                        StockRow { Box(Modifier.fillMaxWidth().height(69.dp).testTag("row$i").clickable {}) }
                    } else {
                        key(fresh) {
                            LockSlideRow(i, "Lock", onLock = { locks++ }, onPickMore = { picks++ }) { slide ->
                                Box(slide.fillMaxWidth().height(69.dp).testTag("row$i").clickable {})
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun aSlantedDragScrollsTheListAndSlidesNoMesh() {
        show()
        touch.assertSlantsScroll()
        assertEquals(0, locks)
        assertEquals(0, picks)
    }

    @Test
    fun aDragMoreSidewaysThan45DegreesSlidesTheMesh() {
        show()
        touch.assertSidewaysSlides(listOf(-1, 1))
    }

    @Test
    fun aMeshSwipedLeftShowsLockAndRightIsPicked() {
        show()
        for (speed in RowSwipeTouch.SPEEDS) {
            val y = touch.middleOf("row3")
            touch.swipe(y, -60f, speed)
            val before = locks
            touch.tap("Lock", y)
            assertEquals("Lock after a swipe left ${speed.name}", before + 1, locks)
            val picked = picks
            touch.swipe(y, 60f, speed)
            assertEquals("swiped right ${speed.name}", picked + 1, picks)
        }
    }

    @Test
    fun composesOwnSidewaysDragTakesSlantedDrags() {
        show(stock = true)
        touch.assertStockRowsTakeSlants()
    }
}
