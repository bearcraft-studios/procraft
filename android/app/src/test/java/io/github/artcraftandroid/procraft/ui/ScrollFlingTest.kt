package io.github.artcraftandroid.procraft.ui

import androidx.compose.foundation.gestures.ScrollScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * The lists' coasting ([ScrollFling]) let go at rest: it ends at once, so the list is no longer scrolling for the next
 * frames, when a tap on it would only have stopped it. Run without a frame clock, a fling that waited for a frame
 * throws: one let go at rest must not wait, one let go moving still does.
 */
class ScrollFlingTest {
    private val list = object : ScrollScope {
        override fun scrollBy(pixels: Float) = pixels
    }

    @Test
    fun aListLetGoAtRestEndsWithoutWaitingForAFrame() {
        val left = runBlocking { with(ScrollFling(2.625f)) { list.performFling(0f) } }
        assertEquals(0f, left, 0f)
        assertEquals(0f, runBlocking { with(ScrollFling(2.625f)) { list.performFling(-0f) } }, 0f)
    }

    @Test
    fun aListLetGoMovingStillCoastsFrameByFrame() {
        assertThrows(IllegalStateException::class.java) {
            runBlocking { with(ScrollFling(2.625f)) { list.performFling(1000f) } }
        }
    }
}
