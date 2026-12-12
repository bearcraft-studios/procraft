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
 * The new canvas menu's preset rows ([PresetSwipeRow]) in their list that scrolls, touched as a finger does
 * ([RowSwipeTouch]): a drag within 45 degrees of straight up or down scrolls the list at any speed and slides no
 * preset; one more sideways than that slides the preset (left, to Edit and Delete) and leaves the list where it was.
 * The rows 44 high; the list scrolls as Compose's own does (the app's coasting and edges ask the engine, not here).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PresetRowSwipeTouchTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(ActivityKnown()).around(compose)

    private lateinit var list: ScrollState
    private var opened by mutableStateOf<Int?>(null)
    private var picks = 0
    private var edits = 0

    private val touch by lazy {
        RowSwipeTouch(compose, RowSwipeTouch.saying("Preset "), toTop = { list.scrollTo(0) }, toMiddle = { list.scrollTo(20 * 44) }, shut = { opened = null })
    }

    private fun show(stock: Boolean = false) {
        compose.setContent {
            list = rememberScrollState()
            Column(Modifier.fillMaxSize().testTag(RowSwipeTouch.LIST).verticalScroll(list)) {
                repeat(40) { i ->
                    if (stock) {
                        StockRow { Box(Modifier.fillMaxWidth().height(44.dp).clickable {}) { Text("Preset $i") } }
                    } else {
                        PresetSwipeRow(
                            "Preset $i", "2048 × 2048px", "sRGB", Modifier.height(44.dp), open = opened == i, onOpen = { opened = if (it) i else null },
                            onEdit = {
                                opened = null
                                edits++
                            },
                            onDelete = { opened = null },
                        ) { if (opened != null) opened = null else picks++ }
                    }
                }
            }
        }
    }

    @Test
    fun aSlantedDragScrollsTheListAndSlidesNoPreset() {
        show()
        touch.assertSlantsScroll()
        assertEquals(null, opened)
        assertEquals(0, picks)
    }

    @Test
    fun aDragMoreSidewaysThan45DegreesSlidesThePreset() {
        show()
        touch.assertSidewaysSlides(listOf(-1))
    }

    @Test
    fun aPresetSwipedLeftShowsEditAndATapPicksIt() {
        show()
        for (speed in RowSwipeTouch.SPEEDS) {
            val y = touch.middleOf("Preset 3")
            touch.swipe(y, -100f, speed)
            assertEquals("swiped left ${speed.name}", 3, opened)
            val edited = edits
            touch.tap("Edit", y)
            assertEquals("Edit ${speed.name}", edited + 1, edits)
            val picked = picks
            touch.tap("Preset 3", y)
            assertEquals("picked ${speed.name}", picked + 1, picks)
        }
    }

    @Test
    fun composesOwnSidewaysDragTakesSlantedDrags() {
        show(stock = true)
        touch.assertStockRowsTakeSlants()
    }
}
