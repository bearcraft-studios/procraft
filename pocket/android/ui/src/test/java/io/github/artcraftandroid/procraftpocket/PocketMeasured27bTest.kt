package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.artcraftandroid.procraft.ui.PcIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Alerts as measured: a blue glyph before the title, and the three choices when Paint touches a text layer (69b, k11). */
class PocketMeasured27bTest {
    private val screen = 844f

    /** Where an alert's capsules stand on the 844-tall screen, the card centred. */
    private fun tops(a: AlertShown) = alertChoices(a).map { (_, top) -> (screen - alertHeight(a).value) / 2 + top.value }

    @Test
    fun paintOnATextLayerAsksToRasterizeOrEditItsText() {
        var did = ""
        val a = rasterizeAlert(rasterize = { did += "r" }, edit = { did += "e" })
        // Cancel (grey), Rasterize and Edit Text (blue), 48 tall, 60 apart from 414 in a 353-tall card from 245.3
        assertEquals(listOf("Cancel", "Rasterize", "Edit Text"), alertChoices(a).map { it.first })
        assertEquals(353f, alertHeight(a).value, 0f)
        assertEquals(245.3f, (screen - alertHeight(a).value) / 2, 0.5f)
        tops(a).zip(listOf(414f, 474f, 534f)).forEach { (got, read) -> assertEquals(read, got, 0.5f) }
        assertEquals(48f, MenuSize.Alert3ButtonHeight.value, 0f)
        // nothing on it deletes; its glyph before the title, as on every alert of the phone's
        assertFalse(a.danger)
        assertEquals(PcIcons.TextLayer, a.icon)
        a.onMiddle()
        a.onAct()
        assertEquals("re", did)
    }

    @Test
    fun aDeletionsAlertHasTheTrashBeforeItsTitleAndTwoChoices() {
        var gone = false
        val a = deleteAlert("Delete these artworks?", "You can't undo this.") { gone = true }
        assertEquals(PcIcons.Trash, a.icon)
        assertTrue(a.danger)
        assertNull(a.middle)
        // Cancel / Delete at 434 / 494 (288 x 49), the card 273 tall
        assertEquals(listOf("Cancel", "Delete"), alertChoices(a).map { it.first })
        tops(a).zip(listOf(434f, 494f)).forEach { (got, read) -> assertEquals(read, got, 0.6f) }
        a.onAct()
        assertTrue(gone)
        // the glyph: 21 across, 11 before the title (the trash read x 54.7-76, its title's ink from ~88)
        assertEquals(21f, MenuSize.AlertGlyph.value, 1f)
        assertEquals(11f, MenuSize.AlertGlyphGap.value, 1f)
        // a second choice in Cancel's place keeps two capsules
        val length = AlertShown("Video length", "", "30 Seconds", danger = false, other = "Full length", icon = PcIcons.Clock) {}
        assertEquals(listOf("Full length", "30 Seconds"), alertChoices(length).map { it.first })
    }

    private fun hex(c: Color) = "%06X".format(c.toArgb() and 0xFFFFFF)

    @Test
    fun theLightGradientMapTextAndQuickShapeColoursAreTheMeasuredOnes() {
        // the light Gradient Map library (g12, g16): card #F7F7F7, its strip and the editor's name area #E5E5E5, gradient cards #F9F9F9, names #565756
        val a = AdjustLight
        assertEquals(listOf("F7F7F7", "E5E5E5", "F9F9F9", "565756"), listOf(a.library, a.strip, a.gradientCard, a.gradientName).map(::hex))
        // Curves: graph #E2E2E2, its grid #F8F8F8, points #116FE0; the kinds' track #E8E8EA
        assertEquals(listOf("E2E2E2", "F8F8F8", "116FE0", "E8E8EA"), listOf(a.graph, a.graphLine, a.point, a.kindsTrack).map(::hex))
        // the chosen letters' ring #3290FE; the text sheet's Done #0081F5; the animation export's Export #0086FC
        assertEquals(listOf("3290FE", "0081F5", "0086FC"), listOf(TextRing, TextDone, AnimationExportBlue).map(::hex))
        // the text sheet: card #ECEFF0, its round buttons #E4E6E7 with #090909 glyphs, segments' track #DEE0E1 and words #393939,
        // the lists #E0E0E2 / #E1E1E1, the sliders' track #D7D7D7, toggles off #DFDFDF
        val t = TextLight
        assertEquals(
            listOf("ECEFF0", "E4E6E7", "090909", "DEE0E1", "393939", "E0E0E2", "E1E1E1", "D7D7D7", "DFDFDF"),
            listOf(t.sheet, t.button, t.glyph, t.segmentTrack, t.segmentInk, t.list, t.styleList, t.track, t.toggleOff).map(::hex),
        )
        // the light QuickShape bar (gestures.md): card, rim, title, kind, Edit and its label, track, glyphs, Done and its check
        val q = ShapeBarLight
        assertEquals(
            listOf("ECEFF0", "FBFBFB", "494C4A", "6E6E70", "E5E7E8", "494B4C", "E0E2E3", "393939", "E0E2E3", "151718"),
            listOf(q.card, q.rim, q.title, q.kind, q.button, q.buttonInk, q.track, q.glyph, q.done, q.doneInk).map(::hex),
        )
    }

    @Test
    fun theBrushLibrarySearchesEverySetsBrushesByName() {
        val names = listOf("Soft Graphite", "Inking Pen", "Dry Pastel", "Graphite Sketch")
        assertEquals(listOf("Soft Graphite", "Graphite Sketch"), searched(names, " graphite ") { it })
        assertEquals(names, searched(names, "  ") { it })
        assertEquals(emptyList<String>(), searched(names, "charcoal") { it })
        // the field from x 12: its magnifier's ink x 21.7-43 (#CACACA), "Search" from x 54 (#BCBCBE)
        val b = BrushSearch
        assertEquals(21.7f - 12f, b.GlyphX.value, 0.1f)
        assertEquals(43f - 21.7f, b.Glyph.value, 0.1f)
        assertEquals(54f - 12f, b.WordX.value, 0.1f)
        assertEquals(listOf("CACACA", "BCBCBE"), listOf(b.GlyphLight, b.WordLight).map(::hex))
    }

    @Test
    fun selectionsFeatherAndSaveAndLoadOpenTheirPages() {
        // Feather's Amount reads "None" until moved, then its percentage
        assertEquals("None", featherText(0f))
        assertEquals("None", featherText(0.004f))
        assertEquals(listOf("1%", "50%", "100%"), listOf(0.01f, 0.5f, 1f).map(::featherText))
        // one 64-tall row; Save & Load's Add 35 x 36 at x 328 on the 390-wide phone: 27 in from the right, as Back is from the left
        val k = SelectionPageSize
        assertEquals(64f, k.FeatherRow.value, 0f)
        assertEquals(390f - 328f - 35f, k.AddEnd.value, 0.5f)
        assertEquals(36f, k.Add.value, 1f)
        assertEquals(listOf(SelectionPage.Tools, SelectionPage.Feather, SelectionPage.Saved), SelectionPage.entries.toList())
    }
}
