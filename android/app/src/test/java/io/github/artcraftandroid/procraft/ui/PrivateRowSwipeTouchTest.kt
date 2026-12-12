package io.github.artcraftandroid.procraft.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The Actions panel's rows with a private action ([PrivateSwipe]) in its list that scrolls, touched as a finger does
 * ([RowSwipeTouch]): a drag within 45 degrees of straight up or down scrolls the list at any speed and slides no row;
 * one more sideways than that slides the row (left, to its private button) and leaves the list where it was. The rows
 * 44 high; each drag starts on fresh rows (they keep their own slide). The list scrolls as Compose's own does (the
 * app's coasting and edges ask the engine, not here).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PrivateRowSwipeTouchTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ActivityKnown()).around(compose)

    private lateinit var list: ScrollState
    private var fresh by mutableIntStateOf(0)
    private var privates = 0

    private val touch by lazy {
        RowSwipeTouch(compose, RowSwipeTouch.tagged("row"), toTop = { list.scrollTo(0) }, toMiddle = { list.scrollTo(20 * 44) }, shut = { fresh++ })
    }

    private fun show(stock: Boolean = false) {
        compose.setContent {
            list = rememberScrollState()
            Column(Modifier.fillMaxSize().testTag(RowSwipeTouch.LIST).verticalScroll(list)) {
                repeat(40) { i ->
                    if (stock) {
                        StockRow { Box(Modifier.fillMaxWidth().height(44.dp).testTag("row$i").clickable {}) }
                    } else {
                        key(fresh) {
                            PrivateSwipe("Private", { privates++ }) { Box(Modifier.fillMaxSize().testTag("row$i").clickable {}) }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun aSlantedDragScrollsTheListAndSlidesNoRow() {
        show()
        touch.assertSlantsScroll()
        assertEquals(0, privates)
    }

    @Test
    fun aDragMoreSidewaysThan45DegreesSlidesTheRow() {
        show()
        touch.assertSidewaysSlides(listOf(-1))
    }

    @Test
    fun aRowSwipedLeftShowsItsPrivateButton() {
        show()
        for (speed in RowSwipeTouch.SPEEDS) {
            val y = touch.middleOf("row3")
            touch.swipe(y, -150f, speed)
            val before = privates
            touch.tap("Private", y)
            assertEquals("private after a swipe left ${speed.name}", before + 1, privates)
            assertEquals("shut after ${speed.name}", 0f, compose.onNodeWithTag("row3", useUnmergedTree = true).fetchSemanticsNode().positionInRoot.x, 0.5f)
        }
    }

    @Test
    fun aRowOpensAsFarAsItsButtonAtTheDensityItHasNow() {
        // the row's slide (248 points) read again once the screen's density changes under it: swiped open, it lies
        // the whole slide left at the new density, not where the old one put it (248 pixels at 1, 372 at 1.5)
        var density by mutableStateOf(Density(1f))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides density) {
                list = rememberScrollState()
                Column(Modifier.fillMaxSize().testTag(RowSwipeTouch.LIST).verticalScroll(list)) {
                    PrivateSwipe("Private", { privates++ }) { Box(Modifier.fillMaxSize().testTag("row0").clickable {}) }
                }
            }
        }
        compose.waitForIdle()
        density = Density(1.5f)
        compose.waitForIdle()
        touch.swipe(touch.middleOf("row0"), -600f, RowSwipeTouch.SPEEDS.first())
        val x = compose.onNodeWithTag("row0", useUnmergedTree = true).fetchSemanticsNode().positionInRoot.x
        println("private row open at density 1.5: $x px (want ${-248f * 1.5f})")
        assertEquals(-248f * 1.5f, x, 0.5f)
    }

    @Test
    fun composesOwnSidewaysDragTakesSlantedDrags() {
        show(stock = true)
        touch.assertStockRowsTakeSlants()
    }
}
