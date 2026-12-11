package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import kotlin.math.ceil
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The dark side bar and its drag card as the phone draws them (d03 over the white canvas, 55b over the #252525 surround, sz0-sz5). */
class PocketMeasured27Test {
    private val white = Color(0xFFFFFFFF)
    private val surround = Color(0xFF252525)

    /** The grey [layer] reads over [backdrop] (its red, 0-255). */
    private fun over(layer: Color, backdrop: Color): Int = (layer.compositeOver(backdrop).toArgb() shr 16) and 0xFF

    private fun near(what: String, measured: Int, got: Int, within: Int) =
        assertTrue("$what: measured $measured, drawn $got", kotlin.math.abs(measured - got) <= within)

    @Test
    fun theDarkSideBarIsSeeThroughAsMeasuredOverTheCanvasAndTheSurround() {
        val d = SideSliderDark
        // at the slider's centre: the capsule 203 / 46, the thumb (straight over the backdrop) 230 / 67
        near("capsule over white", 203, over(d.Track, white), 1)
        near("capsule over the surround", 46, over(d.Track, surround), 1)
        near("thumb over white", 230, over(d.Thumb, white), 1)
        near("thumb over the surround", 67, over(d.Thumb, surround), 1)
        // the capsule's light edge (251 by the canvas, 86-64 across it by the surround) and the thumb's hairline (253-254 / 87-115)
        near("edge over white", 251, over(d.Rim, white), 3)
        near("edge over the surround", 77, over(d.Rim, surround), 9)
        assertTrue(over(d.ThumbRim, white) >= 253)
        near("hairline over the surround", 105, over(d.ThumbRim, surround), 10)
        // the thumb's shadow at its foot takes the capsule 203 to 160 and 46 to 36
        val foot = Color.Black.copy(alpha = d.ThumbShadow)
        near("thumb's shadow on the capsule over white", 160, over(foot, d.Track.compositeOver(white)), 2)
        near("thumb's shadow on the capsule over the surround", 36, over(foot, d.Track.compositeOver(surround)), 2)
        // the capsule's own shadow by its lower edge: 222 by the canvas, 32 by the surround
        val edge = Color.Black.copy(alpha = d.Shadow)
        near("capsule's shadow over white", 222, over(edge, white), 4)
        near("capsule's shadow over the surround", 32, over(edge, surround), 2)
        // the theme hands the dark side bar these, not the tablet's opaque grey
        assertEquals(d.Track, PocketDark.sliderTrack)
        assertEquals(d.Thumb, PocketDark.sliderThumb)
        assertTrue(PocketDark.sliderTrack.alpha < 0.3f && PocketDark.sliderThumb.alpha < 0.3f)
        // the light side bar is unchanged: opaque #FAFAFA and #FEFEFE
        assertEquals(listOf(1f, 1f), listOf(PocketLight.sliderTrack.alpha, PocketLight.sliderThumb.alpha))
    }

    @Test
    fun shadowLayersDarkenByTheirPeakAndFallOffSquared() {
        for ((peak, n) in listOf(0.21f to 6, 0.12f to 8, 0.5f to 4)) {
            val a = shadowLayers(peak, n)
            assertEquals(n, a.size)
            assertTrue(a.all { it in 0f..1f })
            // covered by all of them (by the shape and up to the first step out): the peak
            assertEquals(peak, shadowDarkness(a, 1), 1e-5f)
            // each further step: (1 - t)² at its middle, growing lighter outwards, gone past the last
            for (j in 2..n) assertEquals(peak * (1f - (j - 0.5f) / n).let { it * it }, shadowDarkness(a, j), 1e-5f)
            assertTrue((1..n).zipWithNext().all { (i, j) -> shadowDarkness(a, i) > shadowDarkness(a, j) })
            assertEquals(0f, shadowDarkness(a, n + 1), 0f)
        }
    }

    /** How dark a shadow of [peak] over [layers] steps of [fall] is [out] from its shape (both in points). */
    private fun shade(peak: Float, layers: Int, fall: Float, out: Float): Float =
        shadowDarkness(shadowLayers(peak, layers), ceil(out / (fall / layers)).toInt().coerceAtLeast(1))

    @Test
    fun theDarkSideBarsShadowsFallOffAsMeasured() {
        val d = SideSliderDark
        // the thumb's, read on the capsule: below its foot, beside it and above it (points out from its edge, darkness)
        val thumb = { out: Float -> shade(d.ThumbShadow, 6, d.ThumbShadowFall.value, out) }
        val drop = d.ThumbShadowDrop.value
        for ((out, read) in listOf(0.67f to 0.21f, 1.67f to 0.084f, 2.67f to 0.015f)) assertEquals("below $out", read, thumb(out - drop), 0.02f)
        for ((out, read) in listOf(0.5f to 0.10f, 1.17f to 0.045f, 1.83f to 0.012f)) assertEquals("beside $out", read, thumb(out), 0.03f)
        for ((out, read) in listOf(0.83f to 0.03f, 1.83f to 0.005f)) assertEquals("above $out", read, thumb(out + drop), 0.02f)
        // the capsule's, outside it: right of it and below it, then the lighter left and top
        val capsule = { out: Float -> shade(d.Shadow, 8, d.ShadowFall.value, out) }
        val (dx, dy) = d.ShadowDropX.value to d.ShadowDropY.value
        val right = listOf(0.5f to 0.11f, 1.17f to 0.09f, 1.83f to 0.07f, 2.5f to 0.047f, 3.17f to 0.031f, 3.83f to 0.02f, 4.5f to 0.01f)
        for ((out, read) in right) assertEquals("right $out", read, capsule(out - dx), 0.02f)
        val below = listOf(0.67f to 0.13f, 1.67f to 0.10f, 2.67f to 0.063f, 3.67f to 0.035f, 4.67f to 0.016f)
        for ((out, read) in below) assertEquals("below $out", read, capsule(out - dy), 0.021f)
        for ((out, read) in listOf(0.5f to 0.035f, 1.17f to 0.027f, 1.83f to 0.012f)) assertEquals("left $out", read, capsule(out + dx), 0.045f)
        assertEquals("above 0.33", 0.02f, capsule(0.33f + dy), 0.02f)
        // nothing past the fall
        assertEquals(0f, capsule(d.ShadowFall.value + 0.01f), 0f)
    }

    @Test
    fun theDarkDragCardIsDarkGlassWithWhiteWords() {
        val k = SliderCardDark
        // #666666 over the white canvas, about 40% of the backdrop showing through
        near("card over white", 0x66, over(k.Card, white), 1)
        assertEquals(0.4f, 1f - k.Card.alpha, 0.01f)
        // over a blue stroke, blurred to a light blue under it (~#B4D5F7): #485563 as read
        val blue = k.Card.compositeOver(Color(0xFFB4D5F7))
        for ((got, read) in listOf(blue.red to 0x48, blue.green to 0x55, blue.blue to 0x63)) near("over blue", read, (got * 255).roundToInt(), 2)
        // its rim ~1 lighter (#85 at its brightest over #66), the words and "+" white, the tip light grey (#81-#F0, ~#A1)
        near("rim over the card over white", 0x85, over(k.Rim, k.Card.compositeOver(white)), 10)
        assertEquals(Color.White, k.Ink)
        assertTrue((k.Tip.toArgb() and 0xFF) in 0x81..0xBE)
    }
}
