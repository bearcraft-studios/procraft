package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import io.github.artcraftandroid.procraft.ui.PcIcons
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the phone check of 26a and 27a found on the S25 (2026-12-10), each held to its fix. */
class PocketMeasured29Test {
    private fun hex(c: androidx.compose.ui.graphics.Color) = "%06X".format(c.toArgb() and 0xFFFFFF)

    @Test
    fun aSwipeMenusButtonActsWithoutOpeningTheArtworkUnderIt() {
        val slop = 8f
        // Share, Duplicate or Delete took the finger's lift: the cell under it does nothing more
        // (on the S25, Cancel on "Delete this artwork?" left the artwork open behind the alert)
        assertEquals(CellPress.Taken, cellPress(pressed = false, consumed = true, moved = Offset.Zero, slop = slop))
        // a lift nothing took is the cell's own tap
        assertEquals(CellPress.Tap, cellPress(pressed = false, consumed = false, moved = Offset.Zero, slop = slop))
        // still down: the grid's scroll took it; past the slop, across is a swipe, down a scroll
        assertEquals(CellPress.Scroll, cellPress(pressed = true, consumed = true, moved = Offset.Zero, slop = slop))
        assertEquals(CellPress.Swipe, cellPress(pressed = true, consumed = false, moved = Offset(-30f, 5f), slop = slop))
        assertEquals(CellPress.Scroll, cellPress(pressed = true, consumed = false, moved = Offset(5f, 30f), slop = slop))
        assertNull(cellPress(pressed = true, consumed = false, moved = Offset(3f, 3f), slop = slop))
    }

    @Test
    fun alertGlyphsInkFillTheir21PointBox() {
        // their frames as drawn: the trash's 1.7 stroke round its lines, the clock's 2.1 ring of 8.95,
        // the text layer's filled "A" alone in its 93 x 61 frame
        assertArrayEquals(floatArrayOf(3.65f, 3.15f, 20.35f, 21.35f), inkBounds(PcIcons.Trash), 0.01f)
        assertArrayEquals(floatArrayOf(2f, 2f, 22f, 22f), inkBounds(PcIcons.Clock), 0.02f)
        assertArrayEquals(floatArrayOf(29f, 17.53f, 58f, 42.47f), inkBounds(PcIcons.TextLayer), 0.01f)
        // on the S25 the glyphs' ink read 14.1 x 15.6 (trash), 17 x 17 (clock) and 6.3 x 4.9 (the
        // "A"): their frames, not their ink, were fitted to 21. Cut to the ink, the longer side is 21
        val box = MenuSize.AlertGlyph.value
        for ((icon, inkWas) in listOf(PcIcons.Trash to 15.6f, PcIcons.Clock to 17f, PcIcons.TextLayer to 6.3f)) {
            val cut = inkOnly(icon)
            val (l, t, r, b) = inkBounds(icon)!!
            assertEquals(r - l, cut.viewportWidth, 0.01f)
            assertEquals(b - t, cut.viewportHeight, 0.01f)
            // fitted to the box, as Icon fits it
            val scale = minOf(box / cut.viewportWidth, box / cut.viewportHeight)
            val longer = maxOf(cut.viewportWidth, cut.viewportHeight) * scale
            assertEquals(21f, longer, 0.01f)
            assertTrue("$icon was $inkWas", longer > inkWas)
            // its paths, the same, shifted so the ink's corner is the frame's
            val group = cut.root.first() as androidx.compose.ui.graphics.vector.VectorGroup
            assertEquals(-l, group.translationX, 0f)
            assertEquals(-t, group.translationY, 0f)
            assertEquals(icon.root.count(), group.count())
        }
        // the "A" stands 21 across and 18 high
        val a = inkOnly(PcIcons.TextLayer)
        assertEquals(18.06f, a.viewportHeight * box / a.viewportWidth, 0.05f)
    }

    @Test
    fun anAdjustmentOnATextLayerAsksToRasterizeFirst() {
        // on a text layer: painting's alert first; the adjustment opens only once Rasterize is chosen
        var asked = 0
        var opened = 0
        var then: () -> Unit = {}
        adjustmentTap(onTextLayer = true, ask = { asked++; then = it }) { opened++ }
        assertEquals(1, asked)
        assertEquals(0, opened)
        then()
        assertEquals(1, opened)
        // (on the S25 the tap did nothing at all there)
        // on any other layer it opens at once
        adjustmentTap(onTextLayer = false, ask = { asked++ }) { opened++ }
        assertEquals(1, asked)
        assertEquals(2, opened)
    }

    @Test
    fun aStacksCardsBehindNeverHangBelowItsTopCard() {
        // the S25: a 4096 x 1714 artwork on top (91 high in its box) and squares (148) behind: centred
        // on its middle they hung 28.5 below its foot, over "Stack"; now they stand on its foot
        assertEquals(0f, StackFan.drop(91.dp, 148.dp).value, 0f)
        // a lower card behind a taller one still turns about the top card's middle, as measured
        assertEquals(-28.5f, StackFan.drop(148.dp, 91.dp).value, 0.01f)
        // the phone's own stacks: cards of one height
        assertEquals(0f, StackFan.drop(108.dp, 108.dp).value, 0f)
    }

    @Test
    fun quickShapesChosenPillIsThePhonesBlueOnBothInterfaces() {
        // the dark bar's pill read #0A8BFD on the phone (d12), as the light one does (f00-f08); the S25
        // showed the dark accent (#0076FD) there
        assertEquals("0A8BFD", hex(QuickShapeSize.Chosen))
        assertEquals(PocketLight.accent, QuickShapeSize.Chosen)
        assertTrue(PocketDark.accent != QuickShapeSize.Chosen)
    }
}
