package io.github.artcraftandroid.procraftpocket

import io.github.artcraftandroid.procraft.ui.PcIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The phone's facts checked on 12-10: Clone's ring pixel by pixel, a stack's fanned cell, the time-lapse's first frame. */
class PocketMeasured23Test {
    private fun alpha(argb: Int) = (argb ushr 24) and 255

    private fun rgb(argb: Int) = argb and 0xFFFFFF

    @Test
    fun clonesRingIsBlackOverLightPixelsAndWhiteOverDarkOnesPixelByPixel() {
        // a window half white (left), half a dark stroke (right): the ring's middle sat over the
        // stroke and the whole ring turned white, lost over the white round it
        val radius = 30f
        val side = cloneRingSide(radius, 3f)
        val window = ByteArray(side * side * 4) { i ->
            val x = (i / 4) % side
            (if (i % 4 == 3 || x < side / 2) 0xFF else 0x20).toByte()
        }
        val ring = cloneRingPixels(window, side, radius, 1.3f, 3f)
        val mid = side / 2
        val left = ring[mid * side + (mid - radius.toInt())]
        val right = ring[mid * side + (mid + radius.toInt())]
        assertTrue("left on the ring", alpha(left) > 200)
        assertEquals("black over white", 0x000000, rgb(left))
        assertTrue("right on the ring", alpha(right) > 200)
        assertEquals("white over the stroke", 0xFFFFFF, rgb(right))
        // its inside and outside clear
        assertEquals(0, alpha(ring[mid * side + mid]))
        assertEquals(0, alpha(ring[0]))
        // the soft edge round its 1.3 stroke, a quarter over 3 across: a pixel off the line faint, three off clear
        assertEquals(92f, alpha(ring[(mid - radius.toInt() - 1) * side + mid]).toFloat(), 2f)
        assertEquals(0, alpha(ring[(mid - radius.toInt() - 3) * side + mid]))
    }

    @Test
    fun clonesRingWindowHoldsTheRingAndItsSoftEdge() {
        // 60 across, a 3-wide soft edge, at the S25's 2.056 a point: a window 134 a side
        assertEquals(134, cloneRingSide(61.68f, 6.17f))
        assertTrue(cloneRingSide(30f, 3f) >= 2 * 30 + 3)
    }

    @Test
    fun aStacksNextArtworkFansBehindTheTopOneTurnedAsMeasured() {
        // two artworks stacked: the back card a 108 square turned clockwise, its frame 124 across
        assertEquals(124f, turnedSpan(108f, StackFan.TURN_DEGREES), 1.5f)
        assertEquals(108f, turnedSpan(108f, 0f), 0.01f)
    }

    @Test
    fun aNewArtworksRecordingStartsWithItsCanvasAsShown() {
        // the phone's export of five strokes on a new canvas: 50 intro frames, its blank canvas, then a frame a stroke
        assertTrue(lapseWantsFirstFrame(recording = true, count = 0))
        assertFalse(lapseWantsFirstFrame(recording = true, count = 5))
        assertFalse(lapseWantsFirstFrame(recording = false, count = 0))
    }

    @Test
    fun paintShowsClonesGlyphLitWhileCloneIsOpen() {
        assertSame(PcIcons.AdjustClone, clusterGlyph(ClusterButton.Paint, ClusterButton.Paint, cloning = true))
        // collapsed, the tool Erase: Clone's still
        assertSame(PcIcons.AdjustClone, clusterGlyph(ClusterButton.Paint, ClusterButton.Erase, cloning = true))
        assertSame(glyphOf(ClusterButton.Paint), clusterGlyph(ClusterButton.Paint, ClusterButton.Paint, cloning = false))
        assertSame(glyphOf(ClusterButton.Erase), clusterGlyph(ClusterButton.Erase, ClusterButton.Erase, cloning = true))
    }
}
