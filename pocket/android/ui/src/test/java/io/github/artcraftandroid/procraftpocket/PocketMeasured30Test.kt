package io.github.artcraftandroid.procraftpocket

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What the phone check of 28a and 29a found on the S25 (2026-12-10), each held to its fix. */
class PocketMeasured30Test {
    private val px = 2.0556f

    @Test
    fun aSwipedBrushRowsWordsStandWhereThePhoneHasTheirCapitals() {
        // 29a's word box stood 13.5 - 13.6 x 0.1 = 12.14 under the button's middle; the S25 read the
        // capitals' middle (Share's S, Delete's D: 20 px tall) at 567.0 against the button's 543.0,
        // 24 px: 11.68 under it, 1.8 short of the phone's 13.5
        val oldBox = 13.5f - 13.6f * 0.1f
        val readCaps = 24f / px
        assertEquals(oldBox - readCaps, BrushSwipe.CapsAboveBox.value, 0.03f)
        // the box moved by what it was off: the capitals now WordBelow under the button's middle
        val capsNow = readCaps + (brushSwipeWordBox().value - oldBox)
        assertEquals(BrushSwipe.WordBelow.value, capsNow, 0.05f)
        // within a pixel of the phone's own reading (575.8 - 562.2)
        assertEquals(575.8f - 562.2f, capsNow, 1f / px)
    }

    @Test
    fun sharingTheLibraryShowsTheExportingCardAndCanBeCancelled() {
        // the stock library is ~100 MB as a file: the S25 took about a minute with nothing shown, and
        // a second tap started another write into the same folder
        val dir = "src/main/java/io/github/artcraftandroid/procraftpocket"
        val brushes = File("$dir/PocketBrushes.kt").readText()
        val exports = File("$dir/PocketExport.kt").readText()
        // the "…" menu's Share library goes through the exports: one at a time, the card over the page
        assertTrue(brushes.contains("share = { vm.exports.shareLibrary(session, libraryName) }"))
        // written with a BrushFileWriting whose progress fills the card and whose cancel Cancel calls
        val share = exports.substringAfter("fun shareLibrary(").substringBefore("\n    }\n")
        listOf("BrushFileWriting()", "{ writing.progress() }", "stop = { writing.cancel() }", "writeBrushLibraryFile(it.path, writing)")
            .forEach { assertTrue("$it in $share", share.contains(it)) }
        // Cancel stops what the export under way set (the core's export by default), and a second
        // share while one runs is refused
        val cancel = exports.substringAfter("fun cancel() {").substringBefore("\n    }\n")
        assertTrue(cancel, cancel.contains("stop?.let { runCatching(it) }"))
        assertFalse(cancel, cancel.contains("cancelExport"))
        val run = exports.substringAfter("private fun run(").substringBefore("job = scope.launch")
        assertTrue(run, run.contains("stop: () -> Unit = { s.cancelExport() }"))
        assertTrue(run, run.contains("if (busy) {"))
        // the old way (no card, no guard) is gone
        assertFalse(File("$dir/PocketBrushSwipe.kt").readText().contains("fun shareLibrary("))
    }
}
