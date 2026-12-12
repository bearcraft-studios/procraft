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
import androidx.compose.material3.Text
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
 * The kept selections' rows ([SavedSelectionRow]) in their list that scrolls, touched as a finger does
 * ([RowSwipeTouch]): a drag within 45 degrees of straight up or down scrolls the list at any speed and slides no row;
 * one more sideways than that slides the row (left, to Delete) and leaves the list where it was. The rows 51 high.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SavedSelectionRowSwipeTouchTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ActivityKnown()).around(compose)

    private lateinit var list: LazyListState
    private var opened by mutableStateOf<Int?>(null)
    private var taps = 0
    private var deletes = 0

    private val touch by lazy {
        RowSwipeTouch(compose, RowSwipeTouch.saying("Selection "), toTop = { list.scrollToItem(0) }, toMiddle = { list.scrollToItem(20) }, shut = { opened = null })
    }

    private fun show(stock: Boolean = false) {
        compose.setContent {
            list = rememberLazyListState()
            LazyColumn(Modifier.fillMaxSize().testTag(RowSwipeTouch.LIST), state = list) {
                items(40) { i ->
                    if (stock) {
                        StockRow { Box(Modifier.fillMaxWidth().height(51.dp).clickable {}) { Text("Selection ${i + 1}") } }
                    } else {
                        SavedSelectionRow(
                            i, null, opened == i,
                            onOpen = { opened = if (it) i else null },
                            onTap = { if (opened != null) opened = null else taps++ },
                            onDelete = {
                                opened = null
                                deletes++
                            },
                        )
                    }
                }
            }
        }
    }

    @Test
    fun aSlantedDragScrollsTheListAndSlidesNoSelection() {
        show()
        touch.assertSlantsScroll()
        assertEquals(null, opened)
        assertEquals(0, taps)
    }

    @Test
    fun aDragMoreSidewaysThan45DegreesSlidesTheSelection() {
        show()
        touch.assertSidewaysSlides(listOf(-1))
    }

    @Test
    fun aSelectionSwipedLeftShowsDeleteAndATapLoadsIt() {
        show()
        for (speed in RowSwipeTouch.SPEEDS) {
            val y = touch.middleOf("Selection 4")
            touch.swipe(y, -60f, speed)
            assertEquals("swiped left ${speed.name}", 3, opened)
            val deleted = deletes
            touch.tap("Delete", y)
            assertEquals("Delete ${speed.name}", deleted + 1, deletes)
            val tapped = taps
            touch.tap("Selection 4", y)
            assertEquals("loaded ${speed.name}", tapped + 1, taps)
        }
    }

    @Test
    fun composesOwnSidewaysDragTakesSlantedDrags() {
        show(stock = true)
        touch.assertStockRowsTakeSlants()
    }
}
