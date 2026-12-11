package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.unit.dp
import io.github.artcraftandroid.procraft.core.ToolKind
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The phone's facts checked on 12-10 (2): the gallery thumbnails' card, and the cluster while Clone is open. */
class PocketMeasured24Test {
    @Test
    fun whileCloneIsOpenOnlyPaintIsLitWhateverTheTool() {
        // Clone paints with its own brush: Smudge (the tool picked) lit beside Paint's clone glyph misled
        for (tool in listOf(ToolKind.PAINT, ToolKind.SMUDGE, ToolKind.ERASE)) {
            for (expanded in listOf(true, false)) {
                assertTrue("$tool $expanded", lit(ClusterButton.Paint, tool, Panel.Adjustments, expanded, cloning = true))
                assertFalse("$tool $expanded", lit(ClusterButton.Smudge, tool, Panel.Adjustments, expanded, cloning = true))
                assertFalse("$tool $expanded", lit(ClusterButton.Erase, tool, Panel.Adjustments, expanded, cloning = true))
            }
        }
        // the panel's button stays lit (the capture: Adjustments shows as active)
        assertTrue(lit(ClusterButton.Adjustments, ToolKind.SMUDGE, Panel.Adjustments, true, cloning = true))
        // after Done the tool lights again
        assertTrue(lit(ClusterButton.Smudge, ToolKind.SMUDGE, null, true, cloning = false))
        assertFalse(lit(ClusterButton.Paint, ToolKind.SMUDGE, null, true, cloning = false))
    }

    @Test
    fun aThumbnailsCornerIsTheEasedShapeOfTenPoints() {
        // b06's portrait thumbnail (Morning Run, its box 108 tall): where its rim's outer edge
        // crosses half-way between the grey round it (#EFEFEF) and the rim (#BDBDBD), pt down from
        // its top side and pt in from its left one (3 pixels a point); Aura's corner reads the same
        val measured = listOf(
            0.83f to 6.17f, 1.83f to 4.23f, 2.83f to 3.03f, 3.83f to 2.13f, 4.83f to 1.45f, 5.83f to 0.96f,
            6.83f to 0.62f, 8.83f to 0.25f, 10.83f to 0.06f, 13.5f to 0f, 16.83f to 0f, 20.17f to 0f,
        )
        val r = GalleryThumb.Corner.value
        var worst = 0f
        var circleWorst = 0f
        for ((y, inset) in measured) {
            worst = maxOf(worst, abs(smoothCornerInset(r, y) - inset))
            val circle = if (y >= r) 0f else r - sqrt(r * r - (r - y) * (r - y))
            circleWorst = maxOf(circleWorst, abs(circle - inset))
        }
        println("thumbnail corner: eased off by $worst pt at most, a circle of the same radius by $circleWorst")
        assertEquals(10f, r, 0.001f)
        assertTrue("eased corner off by $worst", worst <= 0.1f)
        assertTrue("a circle fits as well ($circleWorst)", circleWorst >= 0.15f)
    }

    /** erf, to 1.5e-7 (Abramowitz and Stegun 7.1.26). */
    private fun erf(x: Double): Double {
        val t = 1.0 / (1.0 + 0.3275911 * abs(x))
        val y = 1.0 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * exp(-x * x)
        return if (x >= 0) y else -y
    }

    /** How much of a Gaussian of [sigma] about [v] falls between [lo] and [hi]. */
    private fun share(lo: Double, hi: Double, v: Double, sigma: Double) =
        0.5 * (erf((hi - v) / (sigma * sqrt(2.0))) - erf((lo - v) / (sigma * sqrt(2.0))))

    @Test
    fun aThumbnailsShadowFallsUnderItAsMeasured() {
        // the shadow as drawn, in pt about the 76 × 108 card's top left: how far it darkens the #EFEFEF
        val t = GalleryThumb
        val (w, h) = 76.0 to 108.0
        val inset = t.ShadowInset.value.toDouble()
        val drop = t.ShadowDrop.value.toDouble()
        val sigma = t.ShadowSigma.value.toDouble()
        fun dark(x: Double, y: Double) =
            239.0 * t.SHADOW_ALPHA * share(inset, w - inset, x, sigma) * share(inset + drop, h - inset + drop, y, sigma)
        // b06, grey levels darker than 239: under the card's middle, beside it half-way down, above it
        val under = listOf(0 to 28, 3 to 26, 6 to 24, 9 to 22, 12 to 17, 15 to 14, 18 to 9, 21 to 5, 24 to 3, 27 to 0)
        val beside = listOf(0 to 9, 2 to 6, 4 to 5, 6 to 3, 8 to 1, 10 to 0)
        val above = listOf(1 to 0, 3 to 0, 6 to 0)
        var worst = 0.0
        for ((px, level) in under) worst = maxOf(worst, abs(dark(w / 2, h + (px + 0.5) / 3) - level))
        for ((px, level) in beside) worst = maxOf(worst, abs(dark(w + (px + 0.5) / 3, h / 2) - level))
        for ((px, level) in above) worst = maxOf(worst, abs(dark(w / 2, -(px - 0.5) / 3) - level))
        println("thumbnail shadow: off by $worst grey levels at most")
        assertTrue("shadow off by $worst levels", worst <= 3.5)
        // darkest just under the card, a third of that beside it, nothing above
        assertTrue(dark(w / 2, h + 0.2) > 2.5 * dark(w + 0.2, h / 2))
        assertTrue(dark(w / 2, -0.2) < 0.5)
    }

    @Test
    fun theCardGrowsWithTheGridsBoxAndTheBlurIsTheMeasuredOne() {
        // the phone measured (390 wide): its 108 box, a 10 corner; the S25's 525-dp width: a box 1.38 times as tall
        val phone = galleryGrid(390.dp, landscape = false)
        assertEquals(10f, GalleryThumb.corner(phone.thumbBox).value, 0.01f)
        val s25 = galleryGrid(525.dp, landscape = false)
        val k = s25.thumbBox / 108.dp
        assertEquals(1.38f, k, 0.01f)
        assertEquals(10f * k, GalleryThumb.corner(s25.thumbBox).value, 0.01f)
        assertEquals(k, GalleryThumb.scale(s25.thumbBox), 0.0001f)
        // a framework blur's radius for a sigma: it blurs with sigma = 0.57735 radius + 0.5
        for (sigma in listOf(2f, 8.2f, 30f)) assertEquals(sigma, 0.57735f * blurRadiusFor(sigma) + 0.5f, 0.001f)
        assertTrue(blurRadiusFor(0.2f) > 0f)
    }
}
