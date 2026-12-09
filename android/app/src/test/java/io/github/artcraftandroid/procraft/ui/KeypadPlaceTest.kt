package io.github.artcraftandroid.procraft.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where Brush Studio's slider keypad opens beside the value tapped (#552). */
class KeypadPlaceTest {
    /** The keypad 275 wide and its arrow 12, reaching 9 into the value, at [density] pixels a dp. */
    private fun place(left: Float, right: Float, window: Float, density: Float): Pair<Float, ArrowSide> =
        keypadPlace(left, right, window, (275f + 12f) * density, 9f * density)

    @Test
    fun onATabletItOpensToTheValuesRightAsMeasured() {
        // landscape, 2 px a dp: the studio's values about two thirds across a window of 1280 dp
        val (left, side) = place(1500f, 1646f, 2560f, 2f)
        assertEquals(ArrowSide.LEFT, side)
        assertEquals(1646f - 18f, left, 0.01f)
    }

    @Test
    fun onAPhoneInPortraitItOpensToTheValuesLeftInSight() {
        // the reporter's: a window 1080 px wide (2.625 px a dp), Maximum size's value from 810 to 1013;
        // to its right the keypad began at 989 and reached 1742, all but out of sight
        val (left, side) = place(810f, 1013f, 1080f, 2.625f)
        assertEquals(ArrowSide.RIGHT, side)
        val width = 287f * 2.625f
        assertTrue("in the window: $left", left >= 0f && left + width <= 1080f)
        // its arrow's tip 9 into the value from the left
        assertEquals(810f + 9f * 2.625f, left + width, 0.01f)
    }

    @Test
    fun aWindowTooNarrowForEitherSideKeepsItInSight() {
        // the app beside another, 300 dp at 2 px a dp: no room either side of a value in the middle
        val window = 600f
        val width = 287f * 2f
        for ((l, r) in listOf(100f to 250f, 350f to 500f)) {
            val (left, _) = place(l, r, window, 2f)
            assertTrue("$l..$r: $left", left >= 0f && left + width <= window)
        }
        // narrower than the keypad itself: from the window's left edge
        assertEquals(0f, place(200f, 300f, 400f, 2f).first, 0f)
    }
}
