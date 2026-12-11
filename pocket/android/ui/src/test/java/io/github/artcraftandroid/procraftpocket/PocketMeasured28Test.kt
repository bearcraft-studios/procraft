package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import io.github.artcraftandroid.procraft.ui.PcIcons
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A brush row's swipe and the library's menu (d02, d07), the Design slider's dragged capsule (c16), the time-lapse's ring (a07), Prefs' switches. */
class PocketMeasured28Test {
    private fun hex(c: Color) = "%06X".format(c.toArgb() and 0xFFFFFF)

    @Test
    fun aSwipedBrushRowShowsShareDuplicateAndDeleteWhereThePhoneDoes() {
        // the half page's row read x 180.67-370.33 (189.7 wide); its buttons Share 180.67-240,
        // Duplicate 245-304.33, Delete 309.33-368.4
        val rowLeft = 180.67f
        val width = 189.7.dp
        val xs = brushSwipeButtonsX(width).map { rowLeft + it.value }
        xs.zip(listOf(180.67f, 245f, 309.33f)).forEach { (got, read) -> assertEquals(read, got, 0.3f) }
        val w = brushSwipeButtonWidth(width).value
        listOf(240f - 180.67f, 304.33f - 245f, 368.4f - 309.33f).forEach { assertEquals(it, w, 0.3f) }
        assertEquals(368.4f, xs.last() + w, 0.3f)
        assertEquals(listOf("Share", "Duplicate", "Delete"), BRUSH_SWIPE_ACTIONS)
        // grey #E1E3E4 with #222222 words, Delete #FE3946 (read 225,227,228 / 34,34,34 / 254,57,70)
        assertEquals("E1E3E4", hex(BrushSwipe.GreyLight))
        assertEquals("222222", hex(BrushSwipe.InkLight))
        assertEquals("FE3946", hex(BrushSwipe.Red))
        // the glyph's ink middle ~555, the word's capitals' ~575.8, the button's 562.2
        assertEquals(562.2f - 555f, BrushSwipe.GlyphAbove.value, 0.5f)
        assertEquals(575.8f - 562.2f, BrushSwipe.WordBelow.value, 0.5f)
        // the capitals 9.67 tall: 13.6 at Roboto's 0.711 cap height
        assertEquals(9.67f, BrushSwipe.WordSize * 0.711f, 0.2f)
    }

    @Test
    fun theSwipeButtonsCornersFitTheirOutlineRowByRow() {
        // Delete's top-left outline, by each row's red coverage: (points down, points in); the top
        // row (0.9 down) is left out, the outline there near level, so a row's coverage can't place it
        val read = listOf(
            1.9f to 12.7f, 2.9f to 10.54f, 3.9f to 8.92f, 4.9f to 7.6f, 5.9f to 6.47f, 6.9f to 5.49f,
            7.9f to 4.63f, 8.9f to 3.88f, 9.9f to 3.23f, 10.9f to 2.64f, 11.9f to 2.15f, 12.9f to 1.71f, 13.9f to 1.36f,
            14.9f to 1.07f, 15.9f to 0.86f, 16.9f to 0.64f,
        )
        // a 59.3 x 61.25 button eases its 21.4 corners as far as half its side allows
        val r = BrushSwipe.Corner.value
        val eased = minOf(CORNER_SMOOTHING, 59.3f / 2f / r - 1f)
        val errors = read.map { (down, inset) -> smoothCornerInset(r, down, eased) - inset }
        val rms = kotlin.math.sqrt(errors.sumOf { (it * it).toDouble() } / errors.size)
        assertTrue("rms $rms", rms < 0.2)
        assertTrue("$errors", errors.all { kotlin.math.abs(it) < 0.3f })
    }

    @Test
    fun aRowOpensLeftClosesRightAndOneStandsOpenAtATime() {
        val opens = 40f
        assertEquals(true, brushSwipeEnd(-41f, opens))
        assertEquals(false, brushSwipeEnd(41f, opens))
        assertNull(brushSwipeEnd(-39f, opens))
        assertNull(brushSwipeEnd(20f, opens))
        val a = 0u to 1u
        val b = 0u to 2u
        assertEquals(a, brushSwiped(null, a, true))
        // another opened: the first closes
        assertEquals(b, brushSwiped(a, b, true))
        // closed: none open; closing a row that isn't open leaves the open one
        assertNull(brushSwiped(a, a, false))
        assertEquals(a, brushSwiped(a, b, false))
    }

    @Test
    fun deletingABrushAsksFirstAndSharingNamesItsFile() {
        var gone = false
        val a = deleteBrushAlert { gone = true }
        assertEquals(PcIcons.Trash, a.icon)
        assertEquals(listOf("Cancel", "Delete"), alertChoices(a).map { it.first })
        assertTrue(a.danger)
        a.onAct()
        assertTrue(gone)
        assertEquals("Night Heron 2.brush", brushShareName("Night Heron 2"))
        assertEquals("a_b.brush", brushShareName("a/b"))
        assertEquals("Brush.brush", brushShareName("  "))
        assertEquals("Classic Library.brushlibrary", libraryShareName("Classic Library"))
    }

    @Test
    fun theLibrarysMenuRenamesAndSharesThenShowsEveryLibrary() {
        // the phone's (12-11): Rename library, Share library, a gap, Show all libraries; 254 x 159
        var did = ""
        val menu = libraryMenu(showAll = { did += "a" }, rename = { did += "r" }, share = { did += "s" })
        assertEquals(listOf(listOf("Rename library", "Share library"), listOf("Show all libraries")), menu.map { s -> s.map { it.label } })
        assertEquals(159f, glassMenuHeight(menu.map { it.size }).value, 0.01f)
        menu.flatten().forEach { it.act() }
        assertEquals("rsa", did)
        assertTrue(menu.flatten().all { it.icon != null && !it.danger })
    }

    @Test
    fun theDesignSlidersThumbGrowsIntoTheDraggedCapsule() {
        val (w0, t0) = designThumbSize(0f)
        assertEquals(17f, w0.value, 0f)
        assertEquals(12f, t0.value, 0f)
        // c16: x 135-167.7, y 682-702.3
        val (w1, t1) = designThumbSize(1f)
        assertEquals(167.7f - 135f, w1.value, 0.3f)
        assertEquals(702.3f - 682f, t1.value, 0.3f)
        assertEquals(designThumbSize(1f), designThumbSize(2f))
        // its shadow against the card's 231, by distance from the capsule's top and foot
        val alphas = shadowLayers(TextSheetSize.DRAG_SHADOW, TextSheetSize.DRAG_SHADOW_LAYERS)
        val fall = TextSheetSize.DragShadowFall.value
        val drop = TextSheetSize.DragShadowDrop.value
        fun dark(out: Float): Float {
            if (out <= 0f) return shadowDarkness(alphas, 1)
            val from = kotlin.math.ceil(out / (fall / alphas.size)).toInt()
            return if (from > alphas.size) 0f else shadowDarkness(alphas, from)
        }
        val above = listOf(0.17f to 153, 0.83f to 174, 1.5f to 192, 2.17f to 208, 2.83f to 218)
        val below = listOf(0.2f to 147, 0.87f to 170, 1.53f to 189, 2.2f to 205, 2.87f to 216, 3.53f to 224)
        above.forEach { (d, v) -> assertEquals("above $d", 1f - v / 231f, dark(d + drop), 0.045f) }
        below.forEach { (d, v) -> assertEquals("below $d", 1f - v / 231f, dark(d - drop), 0.045f) }
        // the fall itself (as the layers' middles): within 0.4% of the readings
        val smooth = { d: Float -> TextSheetSize.DRAG_SHADOW * (1f - d / fall).coerceAtLeast(0f).pow(2) }
        (above.map { (d, v) -> smooth(d + drop) - (1f - v / 231f) } + below.map { (d, v) -> smooth(d - drop) - (1f - v / 231f) })
            .forEach { assertTrue("$it", kotlin.math.abs(it) < 0.012f) }
    }

    @Test
    fun theTimeLapsesExportingMarkIsTheOpenRing() {
        val s = ExportSize
        // 78 across (x 156-234 on the 390 screen), its middle ~426, 1 under the disc's 425 (the card from 294)
        assertEquals(78f, s.Ring.value, 0f)
        assertEquals(4f, s.RingStroke.value, 0.5f)
        assertEquals(156f, (390f - s.Ring.value) / 2, 0.5f)
        val cardTop = (844f - s.CardHeight.value) / 2
        assertEquals(294f, cardTop, 0.5f)
        assertEquals(426f, cardTop + s.DiscTop.value + s.Ring.value / 2, 0.5f)
        assertEquals(425f, cardTop + s.DiscTop.value + s.Disc.value / 2, 0.5f)
        assertEquals("177ED9", hex(s.RingLight))
    }

    @Test
    fun brushCursorShowsOnlyWhileOnAndAStrokePaints() {
        assertEquals(BrushCursorAt(10f, 20f, 12f), brushCursorAt(true, 10f, 20f, 12f))
        // off, no stroke, or too small to see past its own line
        assertNull(brushCursorAt(false, 10f, 20f, 12f))
        assertNull(brushCursorAt(true, 10f, 20f, null))
        assertNull(brushCursorAt(true, 10f, 20f, 1.5f))
        assertNull(brushCursorAt(true, 10f, 20f, Float.NaN))
        assertEquals(CURSOR_LEAST_RADIUS, brushCursorAt(true, 0f, 0f, CURSOR_LEAST_RADIUS)?.radius)
    }
}
