package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The side bar's drag, the gradient editor's stops and the dark swipe menu, QuickShape bar and Gradient Map as measured (pocket-capture-9, 12-10). */
class PocketMeasured26Test {
    // points: the thumb's travel along the bar (112 tall, a 26 thumb 5.5 in from each end)
    private val travel = 75f
    private val slop = SideSliderSlop.value

    /** The thumb's movement up (points) for a finger's path of [dys] (down positive, each from where it went down). */
    private fun thumbUp(vararg dys: Float, from: Float = 0.5f): Float {
        var anchor: Float? = null
        var at = from
        for (dy in dys) {
            if (anchor == null) anchor = sliderAnchor(dy, slop)
            anchor?.let { at = sliderDragged(from, dy, it, travel) }
        }
        return (at - from) * travel
    }

    @Test
    fun theSideBarsThumbFollowsTheFingersMovementOnceItHasGoneTenPoints() {
        // within the slop nothing moves (and no card shows: there is no anchor)
        assertNull(sliderAnchor(-10f, slop))
        assertNull(sliderAnchor(9.5f, slop))
        assertEquals(0f, thumbUp(-4f, -8f, -10f), 1e-4f)
        // as measured: up 35 -> up 25; up 26 -> up 16; down 20 then up 14 -> up 4
        assertEquals(25f, thumbUp(-12f, -35f), 1e-3f)
        assertEquals(16f, thumbUp(-26f), 1e-3f)
        assertEquals(4f, thumbUp(12f, 20f, 6f), 1e-3f)
        // once left, back within the slop the thumb still follows the finger
        assertEquals(7f, thumbUp(12f, 20f, 3f), 1e-3f)
        // it starts where the thumb was, not where the finger went down, and stops at the ends
        assertEquals(0.9f + 5f / travel, sliderDragged(0.9f, -15f, -10f, travel), 1e-5f)
        assertEquals(1f, sliderDragged(0.9f, -60f, -10f, travel), 0f)
        assertEquals(0f, sliderDragged(0.1f, 60f, 10f, travel), 0f)
    }

    @Test
    fun theDarkSwipeMenusShareAndDuplicateAreDarkGlassWithGreyLabels() {
        // d09: Share #282828-#313131, Duplicate #252728-#2D3035 (a little bluer), labels #A8A8A8
        val (share, duplicate) = GalleryPress.MenuDark
        fun inRange(c: Color, lo: Int, hi: Int) = listOf(16, 8, 0).all { sh ->
            val v = (c.toArgb() shr sh) and 0xFF
            v in ((lo shr sh) and 0xFF)..((hi shr sh) and 0xFF)
        }
        assertTrue(inRange(share, 0x282828, 0x313131))
        assertTrue(inRange(duplicate, 0x252728, 0x2D3035))
        assertTrue(duplicate.blue > duplicate.red)
        assertEquals(Color(0xFFA8A8A8), GalleryPress.MenuDarkLabel)
    }

    @Test
    fun theDarkQuickShapeBarTakesThePhonesOwnColours() {
        fun hex(c: Color) = "%08X".format(c.toArgb())
        val k = ShapeBarDark
        // d12: card, rim, title, kind, Edit's capsule and label, the kinds' track
        assertEquals(
            listOf("FF262626", "FF3B3B3B", "FFF3F3F3", "FFBDBDBD", "FF212121", "FFF3F3F3", "FF39383C"),
            listOf(k.card, k.rim, k.title, k.kind, k.button, k.buttonInk, k.track).map(::hex),
        )
        // Done as Edit; on the light bar it stays on the track's grey
        assertEquals(k.button, k.done)
        assertEquals(k.buttonInk, k.doneInk)
        assertEquals(ShapeBarLight.track, ShapeBarLight.done)
    }

    @Test
    fun theDarkGradientMapTakesThePhonesOwnColours() {
        fun hex(c: Color) = "%06X".format(c.toArgb() and 0xFFFFFF)
        val g = GradientDark
        // g00: card #1E1E1E-#1F1F1F, title #C0C0C0, buttons #1B1B1B with #C4C4C4 glyphs, track #303030, gradient cards #131313-#151515
        assertEquals(listOf("1F1F1F", "C0C0C0", "1B1B1B", "C4C4C4", "303030", "141414", "C0C0C0"), listOf(g.Card, g.Title, g.Button, g.Glyph, g.Track, g.GradientCard, g.Name).map(::hex))
        // the rim within what was read along its top and left (#525251-#6D6E6D)
        assertTrue((g.Rim.toArgb() and 0xFF) in 0x52..0x6D)
        // a stop's colours: popover #3A3A3A-#3F3F3F, title #C4C4C4, tab bar #1F2122, chosen tab #2D2D2D-#363636, glyphs #C3C3C3
        assertTrue((g.Pop.toArgb() and 0xFF) in 0x3A..0x3F)
        assertTrue((g.PopTabChosen.toArgb() and 0xFF) in 0x2D..0x36)
        assertEquals(listOf("C4C4C4", "1F2122", "C3C3C3"), listOf(g.PopTitle, g.PopTabs, g.PopGlyph).map(::hex))
        // the adjustments' dark colours take them for the library
        assertEquals(listOf(g.Card, g.Button, g.Track, g.GradientCard, g.Name), AdjustDark.let { listOf(it.library, it.libraryButton, it.strip, it.gradientCard, it.gradientName) })
    }

    @Test
    fun aGradientStopsRingIsLightOnlyOnAStopNearBlack() {
        val light = Color(0xFFE2E2E2)
        assertEquals(light, stopRing(0x000000))
        assertEquals(light, stopRing(0x101010))
        // measured black: white, the mid grey a tap added, Mystic's navy and pink ends
        for (rgb in listOf(0xFFFFFF, 0x7E7F7E, 0x08215A, 0xDA4279)) assertEquals("%06X".format(rgb), Color.Black, stopRing(rgb))
    }
}
