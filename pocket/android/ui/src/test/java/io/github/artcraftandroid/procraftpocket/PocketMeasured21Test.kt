package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/** The phone's facts measured on 12-10: the side bar's Pressure and drag card, the time-lapse intro's wipe. */
class PocketMeasured21Test {
    private fun near(what: String, want: Float, got: Dp, within: Float = 0.01f) = assertEquals(what, want, got.value, within)

    @Test
    fun theSizeSliderReadsOneToAHundredAlongASquareCurve() {
        // 1 + 99 f²: 2% at 0.09, 54% at 0.73 (as read off the phone), 1% to 100% at the ends
        assertEquals(2, sizePercent(0.09f))
        assertEquals(54, sizePercent(0.73f))
        assertEquals(1, sizePercent(0f))
        assertEquals(100, sizePercent(1f))
        assertEquals(26, sizePercent(0.5f))
        assertEquals(1, sizePercent(-3f))
    }

    @Test
    fun thePressureSliderReadsOneToAHundredInAStraightLine() {
        // 8% at 0.07, 23% at 0.22
        assertEquals(8, pressurePercent(0.07f))
        assertEquals(23, pressurePercent(0.22f))
        assertEquals(1, pressurePercent(0f))
        assertEquals(100, pressurePercent(1f))
        // the finger presses at the percentage, never under 1%, and the slider reads it back
        assertEquals(0.01f, pressureOfSlider(0f), 1e-6f)
        assertEquals(1f, pressureOfSlider(1f), 1e-6f)
        assertEquals(0.5f, pressureOfSlider(sliderOfPressure(0.5f)), 1e-5f)
        // full until moved: the core's 1 is the top
        assertEquals(1f, sliderOfPressure(1f), 1e-6f)
        assertEquals(0f, sliderOfPressure(0f), 1e-6f)
    }

    @Test
    fun theDragCardIs190SquareBesideTheBar() {
        near("side", 190f, SliderCardSize.Side)
        near("corner", 20f, SliderCardSize.Corner)
        // bars at (5, 300) and (5, 432): the cards at x 51, y 261 and 337 (measured)
        val (sx, sy) = sliderCardSpot(5.dp to 300.dp, 0, rightHanded = false)
        near("size x", 51f, sx)
        near("size y", 261f, sy)
        val (px, py) = sliderCardSpot(5.dp to 432.dp, 1, rightHanded = false)
        near("pressure x", 51f, px)
        near("pressure y", 337f, py)
        // the right hand: on the bar's left, 9 from it
        val (rx, _) = sliderCardSpot(348.dp to 300.dp, 0, rightHanded = true)
        near("right hand", 348f - 9f - 190f, rx)
        // the "+" from x 209 to 235 and y 265 to 292 on the card at 51, 261
        near("plus left", 209f - 51f, SliderCardSize.Side - SliderCardSize.PlusRight - SliderCardSize.PlusSide, 0.5f)
        near("plus top", 265f - 261f, SliderCardSize.PlusTop, 0.5f)
        near("title x", 68f - 51f, SliderCardSize.TitleX)
        near("title cap", 276f - 261f, SliderCardSize.TitleCapTop)
    }

    @Test
    fun theQuickShapeBarStandsAsMeasured() {
        // on a 390 × 844 phone: the card from 9.3 to 381.3, 671 to 835.3
        val f = quickShapeFrame(390.dp, 844.dp)
        near("left", 9.3f, f.x)
        near("right", 381.3f, f.x + f.width)
        near("top", 671f, f.y, 0.05f)
        near("bottom", 835.3f, f.y + f.height)
        // Edit at 257, Done at 328 (ax), the kinds from 31 to 359, 738.3 to 776.7
        val s = QuickShapeSize
        near("edit", 257f, f.x + s.EditX)
        near("done", 328f, f.x + s.DoneX)
        near("kinds left", 31f, f.x + s.SegmentX)
        near("kinds right", 359f, f.x + s.SegmentX + s.SegmentWidth)
        near("kinds top", 738.3f, f.y + s.SegmentTop, 0.05f)
        near("kinds bottom", 776.7f, f.y + s.SegmentTop + s.SegmentHeight, 0.05f)
        near("no extra", 0f, quickShapeExtra(f))
        // on a wider phone (525, the S25) Edit and Done keep their places from the card's right
        // edge, and the kinds their margins
        val w = quickShapeFrame(525.dp, 1138.dp)
        val x = quickShapeExtra(w)
        near("wide card", 507f, w.width)
        near("wide done", 381.3f - 328f, w.x + w.width - (w.x + stretched(s.DoneX, x)))
        near("wide edit", 381.3f - 257f, w.x + w.width - (w.x + stretched(s.EditX, x)))
        near("wide kinds right", 381.3f - 359f, w.x + w.width - (w.x + s.SegmentX + stretched(s.SegmentWidth, x)))
        assertEquals("Line", quickShapeName(io.github.artcraftandroid.procraft.core.QuickShapeKind.LINE))
        assertEquals("Quadrilateral", quickShapeName(io.github.artcraftandroid.procraft.core.QuickShapeKind.QUADRILATERAL))
        // editing its nodes puts Paint out, collapsed or not
        assertEquals(false, lit(ClusterButton.Paint, io.github.artcraftandroid.procraft.core.ToolKind.PAINT, null, false, shapeEditing = true))
        assertEquals(true, lit(ClusterButton.Paint, io.github.artcraftandroid.procraft.core.ToolKind.PAINT, null, false))
    }

    @Test
    fun aLongPressLiftsAnArtworkToDropOntoAnother() {
        // pressed down to 0.87, lifted to 1.10 (108 -> 118.6), the one dragged faded to ~38%
        assertEquals(0.87f, GalleryPress.PRESSED, 0.01f)
        assertEquals(118.6f, 108f * GalleryPress.LIFTED, 0.5f)
        assertEquals(0.38f, GalleryPress.GHOST, 0.03f)
        assertEquals(0xFFE5F1FF.toInt(), GalleryPress.Hover.toArgb())
        // dropped where another artwork's thumbnail is: that one; on its own, or between: none
        val thumbs = mapOf(
            "a" to androidx.compose.ui.geometry.Rect(0f, 0f, 100f, 100f),
            "b" to androidx.compose.ui.geometry.Rect(120f, 0f, 220f, 100f),
        )
        assertEquals("b", galleryDropTarget("a", androidx.compose.ui.geometry.Offset(150f, 50f), thumbs))
        assertEquals(null, galleryDropTarget("a", androidx.compose.ui.geometry.Offset(50f, 50f), thumbs))
        assertEquals(null, galleryDropTarget("a", androidx.compose.ui.geometry.Offset(110f, 50f), thumbs))
        // the swipe menu: three 141 × 38 buttons 42 apart, from 142.7 on a cell at 115
        near("menu width", 141f, GalleryPress.MenuWidth)
        near("menu top", 142.7f, 115.dp + GalleryPress.MenuTop)
        near("third top", 226.7f, 115.dp + GalleryPress.MenuTop + GalleryPress.MenuPitch * 2)
        near("button", 38f, GalleryPress.MenuButton, 0.5f)
    }

    @Test
    fun theIntroWipeShowsThePictureOverTheBlankByColumn() {
        val w = 4
        val picture = IntArray(8) { 0xFF0000FF.toInt() } // blue
        val out = IntArray(8)
        wipeOver(picture, listOf(0f, 0.5f, 1f, 1f), 0xFDFDFD, w, out)
        // the left column the blank #FDFDFD, the next half way, the rest the picture, row by row
        for (row in 0..1) {
            assertEquals(0xFFFDFDFD.toInt(), out[row * w])
            assertEquals(0xFF7F7FFE.toInt(), out[row * w + 1])
            assertEquals(picture[row * w + 2], out[row * w + 2])
        }
        // shares missing past the list's end: the blank
        wipeOver(picture, listOf(1f), 0xFDFDFD, w, out)
        assertArrayEquals(intArrayOf(picture[0], -0x20203, -0x20203, -0x20203), out.copyOf(4))
    }
}
