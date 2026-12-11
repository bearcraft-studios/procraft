package io.github.artcraftandroid.procraftpocket

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The boxes' corners ease in as the phone's do: the outline of the alert's corner (shot 26, its arc
 * 33.66) and the library card's (shot 05, 14.35), measured where it crosses half-way at each row and
 * column of the shot (3 pixels a point), against this shape's and a circle's.
 */
class PocketCornersTest {
    private fun circle(r: Float, y: Float) = if (y >= r) 0f else r - sqrt(r * r - (r - y) * (r - y))

    private fun check(what: String, r: Float, measured: List<Pair<Float, Float>>, within: Float, circleMisses: Float) {
        var worst = 0f
        var circleWorst = 0f
        for ((y, inset) in measured) {
            worst = maxOf(worst, abs(smoothCornerInset(r, y) - inset))
            circleWorst = maxOf(circleWorst, abs(circle(r, y) - inset))
        }
        println("$what: eased corner off by $worst pt at most, a circle by $circleWorst")
        assertTrue("$what: eased corner off by $worst", worst <= within)
        assertTrue("$what: a circle fits as well ($circleWorst)", circleWorst >= circleMisses)
    }

    @Test
    fun theAlertsAndTheCardsCornersAreTheEasedShape() {
        // (pt down from the top side, pt in from the left side)
        check(
            "alert", 33.66f,
            listOf(9.15f to 10.64f, 16.15f to 5.01f, 20.15f to 3.02f, 25.15f to 1.54f, 30.15f to 0.68f, 35.15f to 0.33f, 40.15f to 0.08f, 50.15f to 0f),
            within = 0.1f, circleMisses = 0.4f,
        )
        // the shapes use these radii, the fits
        assertEquals(33.66f, MenuSize.AlertCorner.value, 0.001f)
        check(
            "card", LibraryCardSize.Corner.value,
            listOf(2.03f to 7.09f, 4.58f to 3.77f, 6.03f to 2.67f, 8.03f to 1.49f, 10.03f to 0.81f, 12.03f to 0.39f, 14.03f to 0.16f, 16.03f to 0.07f, 22.03f to 0f),
            within = 0.12f, circleMisses = 0.15f,
        )
    }

    @Test
    fun theOutlineRunsRoundTheBoxWithoutAKink() {
        for ((w, h, r) in listOf(Triple(320f, 273f, 34f), Triple(177.3f, 205f, 14.35f), Triple(40f, 40f, 12f), Triple(200f, 40f, 20f), Triple(60f, 30f, 0f))) {
            val curves = smoothBoxOutline(w, h, List(4) { r })
            for ((i, c) in curves.withIndex()) {
                val n = curves[(i + 1) % curves.size]
                // each curve ends where the next starts, or a straight side runs between them
                assertTrue("$w x $h r $r: a gap after curve $i", (abs(c[6] - n[0]) < 0.01f || abs(c[7] - n[1]) < 0.01f))
                // all inside the box
                for (k in 0 until 4) assertTrue("$w x $h r $r: out of the box", c[k * 2] in -0.01f..w + 0.01f && c[k * 2 + 1] in -0.01f..h + 0.01f)
                // where two curves meet they go on in one direction (the ease into the arc, and on)
                if (abs(c[6] - n[0]) < 0.01f && abs(c[7] - n[1]) < 0.01f && n !== c) {
                    val into = atan2(c[7] - c[5], c[6] - c[4])
                    val outOf = atan2(n[3] - n[1], n[2] - n[0])
                    assertEquals("$w x $h r $r: a kink after curve $i", 0.0, angleBetween(into, outOf), 0.01)
                }
            }
            // a corner reaches no further than half the box's side
            val reach = curves.first()[0]
            assertTrue("$w x $h r $r: reaches $reach", reach <= minOf(w, h) / 2 + 0.01f)
        }
        // big enough, the ease reaches 1.78 radii along each side; a 40-pt box's 12 eases only to its middle
        assertEquals(1.78f * 34f, smoothCorner(34f).first()[0], 0.01f)
        assertEquals(20f, smoothBoxOutline(40f, 40f, List(4) { 12f }).first()[0], 0.01f)
        // half the side: a plain round end, as a capsule's
        assertEquals(1, smoothCorner(20f, reach = 20f).size)
    }

    private fun angleBetween(a: Float, b: Float): Double {
        var d = (a - b).toDouble()
        while (d > Math.PI) d -= 2 * Math.PI
        while (d < -Math.PI) d += 2 * Math.PI
        return abs(d)
    }
}
