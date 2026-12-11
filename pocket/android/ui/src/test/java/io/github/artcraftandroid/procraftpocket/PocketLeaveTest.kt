package io.github.artcraftandroid.procraftpocket

import io.github.artcraftandroid.procraft.core.Leaving
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Leaving a canvas, as the tablet leaves: saved first; one that couldn't be saved stays open and
 * asks Stay or Leave Without Saving; the graphics stopped, it goes as last saved and says so. And
 * what the graphics couldn't do told as the tablet tells it, long enough to read.
 */
class PocketLeaveTest {
    private val lost = "The graphics stopped working. Go back to the gallery and open the artwork again: it comes back as last saved."
    private val leftLost = "The graphics stopped working, so the latest changes couldn't be saved. The artwork is kept as it was last saved, 12 seconds ago."
    private val smudge = "There isn't enough graphics memory to smudge on this canvas."
    private val full = "Not enough storage: free some space to keep saving"

    @Test
    fun aSavedArtworkGoesAndOneThatCouldntBeSavedStaysAndAsks() {
        var leftUnsaved = 0
        assertEquals(LeaveNext.Go, leaveNext(Leaving.Left) { leftUnsaved++ })

        // the storage full: the core's words, Stay in Cancel's place (a tap beside it, or Back, stays
        // too), then Leave Without Saving in red
        val words = "Free some space to keep saving. Leaving without saving loses the changes made since it was last saved."
        val next = leaveNext(Leaving.Stays("Not enough storage", words)) { leftUnsaved++ }
        assertTrue("$next", next is LeaveNext.Ask)
        val alert = (next as LeaveNext.Ask).alert
        assertEquals("Not enough storage", alert.title)
        assertEquals(words, alert.message)
        assertEquals("Stay", alert.other)
        assertEquals("Leave Without Saving", alert.act)
        assertTrue("leaving unsaved loses work: red", alert.danger)
        assertEquals("asking leaves nothing", 0, leftUnsaved)
        alert.onOther()
        assertEquals("Stay left", 0, leftUnsaved)
        alert.onAct()
        assertEquals("Leave Without Saving stayed", 1, leftUnsaved)

        // the graphics stopped: nothing more can be saved, nor would staying; it goes, saying so
        assertEquals(LeaveNext.GoTelling(leftLost), leaveNext(Leaving.Lost(leftLost)) { leftUnsaved++ })
        assertEquals(1, leftUnsaved)
    }

    @Test
    fun whatTheGraphicsCouldntDoIsToldWithTheSavesFailures() {
        val saves = SaveFailures { full }
        // a smudge there was no memory for, alone; then a save failing as the device is lost: both
        assertEquals(listOf(smudge), failuresToTell(null, smudge, saves))
        assertEquals(listOf(full, lost), failuresToTell("No space left on device (os error 28)", lost, saves))
        // the save's run told once; the graphics' each time the core has one (it gives each once)
        assertEquals(listOf(smudge), failuresToTell("No space left on device (os error 28)", smudge, saves))
        assertEquals(emptyList<String>(), failuresToTell(null, null, saves))
    }

    @Test
    fun aNoticeShowsLongEnoughToRead() {
        // never shorter than the tablet's warnings (1.5 s); the core's longer words a third of a second a word
        assertEquals(1_500L, noticeShownMs("Saved"))
        assertEquals(1_500L, noticeShownMs(""))
        for ((words, least, most) in listOf(Triple(lost, 5_000L, 8_000L), Triple(leftLost, 6_000L, 9_000L), Triple(smudge, 3_000L, 5_000L))) {
            val shown = noticeShownMs(words)
            println("notice of ${words.split(' ').size} words: $shown ms")
            assertTrue("$shown ms for: $words", shown in least..most)
        }
    }
}
