package io.github.artcraftandroid.procraft.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/**
 * Discord (scrolling the brushes at a slant slid them open): a press on a row that slides is told from the list's
 * scroll by which way it first passes the slop, 10 points across or along, between samples too.
 */
class RowSwipeWayTest {
    private val slop = 10f

    /**
     * What a straight drag at [degrees] from straight up (leaning [lean]: -1 left, 1 right; [down] it goes down
     * instead) becomes, sampled every [step] pixels: the first way told, or undecided after 200 pixels.
     */
    private fun straight(degrees: Double, step: Float, lean: Int = -1, down: Boolean = false): RowSwipeWay {
        val r = Math.toRadians(degrees)
        val x = (lean * sin(r)).toFloat()
        val y = (if (down) cos(r) else -cos(r)).toFloat()
        var was = 0f
        var at = step
        while (at <= 200f) {
            val way = rowSwipeWay(x * was, y * was, x * at, y * at, slop)
            if (way != RowSwipeWay.UNDECIDED) return way
            was = at
            at += step
        }
        return RowSwipeWay.UNDECIDED
    }

    @Test
    fun aDragWithin45DegreesOfUpOrDownScrollsAtAnySpeed() {
        // sampled every 1, 3, 30 and 75 pixels (a slow drag to a flick past both at its first sample), up and down, leaning
        // either way
        for (step in listOf(1f, 3f, 30f, 75f)) for (lean in listOf(-1, 1)) for (down in listOf(false, true)) {
            for (degrees in listOf(0.0, 10.0, 20.0, 30.0, 40.0, 44.0, 45.0)) {
                assertEquals("$degrees degrees, $step a sample, lean $lean, down $down", RowSwipeWay.SCROLLS, straight(degrees, step, lean, down))
            }
            for (degrees in listOf(46.0, 50.0, 60.0, 75.0, 90.0)) {
                assertEquals("$degrees degrees, $step a sample, lean $lean, down $down", RowSwipeWay.SLIDES, straight(degrees, step, lean, down))
            }
        }
    }

    @Test
    fun withinTheSlopItIsUndecided() {
        assertEquals(RowSwipeWay.UNDECIDED, rowSwipeWay(0f, 0f, 10f, -10f, slop))
        assertEquals(RowSwipeWay.UNDECIDED, rowSwipeWay(3f, 4f, -9.9f, 9.9f, slop))
        // one way past it: that way
        assertEquals(RowSwipeWay.SLIDES, rowSwipeWay(0f, 0f, 10.5f, -10f, slop))
        assertEquals(RowSwipeWay.SCROLLS, rowSwipeWay(0f, 0f, -10f, 10.5f, slop))
    }

    @Test
    fun aStepPastBothIsToldByWhereItPassedFirst() {
        // from (9, 0) up and right to (40, -40): across past 10 at once, along only later, so it slides, though it went
        // further up than across in that step
        assertEquals(RowSwipeWay.SLIDES, rowSwipeWay(9f, 0f, 40f, -40f, slop))
        // from (0, 9) to (40, 40): along first
        assertEquals(RowSwipeWay.SCROLLS, rowSwipeWay(0f, 9f, 40f, 40f, slop))
        // even (45 degrees from the start): the list's
        assertEquals(RowSwipeWay.SCROLLS, rowSwipeWay(0f, 0f, -50f, -50f, slop))
        assertEquals(RowSwipeWay.SCROLLS, rowSwipeWay(5f, -5f, 30f, -30f, slop))
    }
}
