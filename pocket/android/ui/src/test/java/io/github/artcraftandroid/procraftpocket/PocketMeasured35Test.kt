package io.github.artcraftandroid.procraftpocket

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * What the fourth 12-11 S25 round showed: Back closed a whole sheet with something open inside it
 * (the onion page, the blend modes, a swiped row, the harmony modes, the hex keypad). Back now
 * shuts the innermost thing first, as the gallery's Back does since the third round.
 */
class PocketMeasured35Test {
    private val dir = "src/main/java/io/github/artcraftandroid/procraftpocket"

    private fun source(file: String) = File("$dir/$file").readText()

    /** The body of [fun] in [file], up to the next top-level declaration. */
    private fun body(file: String, fun_: String): String {
        val text = source(file)
        val from = text.indexOf(fun_)
        assertTrue("$fun_ in $file", from >= 0)
        val rest = text.substring(from + fun_.length)
        val end = Regex("\n(@Composable|fun |private fun |internal fun |object |enum class |class |/\\*\\*)").find(rest)?.range?.first ?: rest.length
        return rest.substring(0, end)
    }

    @Test
    fun innerBackWaitsForAMenuOrAnAlertOverIt() {
        assertTrue(innerBackTakes(open = true, menu = false, alert = false))
        assertFalse(innerBackTakes(open = false, menu = false, alert = false))
        // a menu or an alert over the panel goes first (vm.back() closes those)
        assertFalse(innerBackTakes(open = true, menu = true, alert = false))
        assertFalse(innerBackTakes(open = true, menu = false, alert = true))
        assertFalse(innerBackTakes(open = true, menu = true, alert = true))
    }

    @Test
    fun theCanvasBackIsRegisteredFirstSoInnerOnesComeFirst() {
        // Back goes to the newest handler: the canvas's own is added before any panel's
        val canvas = body("PocketCanvasScreen.kt", "fun PocketCanvas(vm: PocketViewModel) {")
        assertTrue(canvas.trimStart().startsWith("BackHandler { vm.back() }"))
        val sheet = body("PocketSheet.kt", "fun InnerBack(open: Boolean, vm: PocketViewModel? = null, close: () -> Unit) {")
        assertTrue(sheet.contains("BackHandler(innerBackTakes(open, vm?.menu != null, vm?.alert != null), close)"))
    }

    @Test
    fun backClosesWhatIsOpenInsideASheetFirst() {
        // Animation Settings' onion page: Back closed Settings with it (S25, dark and light)
        val anim = source("PocketAnimation.kt")
        assertTrue(anim.contains("InnerBack(onion, vm) { onion = false }"))
        // Layers: the blend modes in the list's place, and a swiped row (Back closed the sheet)
        val layers = body("PocketLayers.kt", "fun LayersSheet(vm: PocketViewModel, session: CanvasSession) {")
        assertTrue(layers.contains("InnerBack(blend != null || swiped != null, vm) { if (blend != null) blend = null else swiped = null }"))
        // Colours: Harmony's modes list and Value's hex keypad (Back closed the sheet)
        val harmony = body("PocketColours.kt", "private fun HarmonyPicker(")
        assertTrue(harmony.contains("InnerBack(choosing) { choosing = false }"))
        val value = body("PocketColours.kt", "private fun ValuePicker(")
        assertTrue(value.contains("InnerBack(typing != null) { typing = null }"))
        // the brush library: a swiped brush row (Back closed the sheet), the library's name being typed
        val library = body("PocketBrushes.kt", "private fun LibraryPage(")
        assertTrue(library.contains("InnerBack(renaming || swiped != null, vm) { if (renaming) renaming = false else swiped = null }"))
        // the Shape/Grain editor over the studio: its library, then Cancel (Back closed the studio, keeping it)
        val sourceEditor = body("PocketSource.kt", "fun SourceEditor(session: CanvasSession, kind: SourceKind, close: (Boolean) -> Unit) {")
        assertTrue(sourceEditor.contains("InnerBack(true) { if (library) library = false else close(false) }"))
        // Selection's and Transform's pages give their tools back
        val selection = body("PocketTools.kt", "fun SelectionSheet(vm: PocketViewModel, session: CanvasSession) {")
        assertTrue(selection.contains("InnerBack(page != SelectionPage.Tools, vm) { page = SelectionPage.Tools }"))
        val transform = body("PocketTools.kt", "fun TransformSheet(vm: PocketViewModel, session: CanvasSession) {")
        assertTrue(transform.contains("InnerBack(page != TransformPage.Tools, vm) { page = TransformPage.Tools }"))
    }

    @Test
    fun theGradientEditorGoesBackToTheLibraryAfterAStopsColours() {
        // Back in the editor closed all of Gradient Map; now the library, as the tick does
        val library = body("PocketAdjust.kt", "private fun GradientLibrary(")
        val back = library.indexOf("InnerBack(editing, vm) {")
        assertTrue(back >= 0)
        assertTrue(library.substring(back).substringBefore("}").contains("editing = false"))
        // a stop's colours are composed later, so their own Back (round 33) still goes first
        val stop = library.indexOf("StopColours(")
        assertTrue("StopColours composed in the library", stop > back)
        assertEquals(1, Regex("InnerBack\\(editing, vm\\)").findAll(library).count())
    }
}
