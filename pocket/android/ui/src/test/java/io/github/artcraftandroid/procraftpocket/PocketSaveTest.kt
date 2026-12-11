package io.github.artcraftandroid.procraftpocket

import org.junit.Assert.assertEquals
import org.junit.Test

/** The open artwork's saves: a run of failures told once, again only after a save works. */
class PocketSaveTest {
    @Test
    fun aRunOfFailedSavesIsToldOnceUntilASaveWorks() {
        val asked = mutableListOf<String>()
        val failures = SaveFailures { reason -> asked += reason; "said: $reason" }
        val told = listOf("full", "full", null, "damaged", "damaged", null, null, "full").map { failures.after(it) }
        assertEquals(listOf("said: full", null, null, "said: damaged", null, null, null, "said: full"), told)
        // the words are asked for only when told (the storage full is told once by the core's own count)
        assertEquals(listOf("full", "damaged", "full"), asked)
    }

    @Test
    fun aFailureTheCoreSaysNothingOfStillWaitsForASaveThatWorks() {
        // the storage full already told by another save: nothing said, and the run goes on untold
        val failures = SaveFailures { null }
        assertEquals(null, failures.after("full"))
        assertEquals(null, failures.after("full"))
        val again = SaveFailures { "said" }
        assertEquals("said", again.after("x"))
        assertEquals(null, again.after("x"))
        assertEquals(null, again.after(null))
        assertEquals("said", again.after("x"))
    }
}
