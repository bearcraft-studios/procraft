package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The dark interface's colours read on the phone on 2026-12-11 (History, the Value tab's hex
 * keypad, the Drawing Guide, the animated export screen, the taper bar and About this brush),
 * each held to its reading, and the light ones left as they were.
 */
class PocketMeasured31bTest {
    /** Whether each channel of [c] lies between those of [a] and [b] (0xRRGGBB, either order). */
    private fun within(c: Color, a: Int, b: Int): Boolean {
        val v = c.toArgb()
        return listOf(16, 8, 0).all { s ->
            val x = (v shr s) and 0xFF
            val p = (a shr s) and 0xFF
            val q = (b shr s) and 0xFF
            x in minOf(p, q)..maxOf(p, q)
        }
    }

    @Test
    fun historyTakesTheDarkReadings() {
        assertEquals(0xFFC4C4C4.toInt(), HistoryDark.Label.toArgb())
        // Clear #2C2C2C-#303030 over the sheet, its word #B4B4B4
        assertEquals(0xFF2E2E2E.toInt(), HistoryDark.Clear.toArgb())
        assertTrue(within(HistoryDark.Clear, 0x2C2C2C, 0x303030))
        assertEquals(0xFFB4B4B4.toInt(), HistoryDark.ClearText.toArgb())
        // empty slots #3A-#40 (mostly #3B3B3B), hairlines the sheet's #252525
        assertEquals(0xFF3B3B3B.toInt(), HistoryDark.Empty.toArgb())
        assertTrue(within(HistoryDark.Empty, 0x3A3A3A, 0x404040))
        assertEquals(0xFF252525.toInt(), HistoryDark.Line.toArgb())
        // the guessed dark row grey (#303030) is gone from all four
        listOf(HistoryDark.Clear, HistoryDark.Empty, HistoryDark.Line).forEach { assertTrue(it != PocketDark.row) }
    }

    @Test
    fun theDarkHexKeypadsKeysDarkenDownItsGlass() {
        assertEquals(0xFF2D2F30.toInt(), HexKeypadDark.GlassTop.toArgb())
        assertEquals(0xFF222222.toInt(), HexKeypadDark.GlassBottom.toArgb())
        assertEquals(0xFFEDEDED.toInt(), HexKeypadDark.Digit.toArgb())
        assertEquals(0xFFA8A8A8.toInt(), HexKeypadDark.Backspace.toArgb())
        // the top row's keys #4A4A49 (upper rows #494948-#4A4A49), the bottom row's #424243 (#3F3F40-#444445)
        assertEquals(0xFF4A4A49.toInt(), hexKeyDark(0).toArgb())
        assertEquals(0xFF424243.toInt(), hexKeyDark(HEX_KEY_ROWS - 1).toArgb())
        assertTrue(within(hexKeyDark(0), 0x494948, 0x4A4A49))
        for (row in HEX_KEY_ROWS - 2 until HEX_KEY_ROWS) assertTrue("row $row", within(hexKeyDark(row), 0x3F3F40, 0x444445))
        // each row no lighter than the one above it, and rows past the ends as the ends
        for (row in 1 until HEX_KEY_ROWS) {
            val above = hexKeyDark(row - 1).toArgb()
            val here = hexKeyDark(row).toArgb()
            listOf(16, 8, 0).forEach { s -> assertTrue("row $row", (here shr s and 0xFF) <= (above shr s and 0xFF)) }
        }
        assertEquals(hexKeyDark(0), hexKeyDark(-1))
        assertEquals(hexKeyDark(HEX_KEY_ROWS - 1), hexKeyDark(HEX_KEY_ROWS + 3))
    }

    @Test
    fun theDrawingGuidesDarkPopoversKeypadAndPill() {
        // the handles' popovers: an opaque #2E2E2E-#313131 bubble, white words
        assertEquals(0xFF2F2F2F.toInt(), GuideDark.Pop.toArgb())
        assertTrue(within(GuideDark.Pop, 0x2E2E2E, 0x303030))
        assertEquals(0xFFFEFEFE.toInt(), GuideDark.PopInk.toArgb())
        // the picked grid size and the chosen unit blue
        assertEquals(0xFF0075FD.toInt(), GuideDark.Picked.toArgb())
        // the keypad: panel, unit keys / Backspace / Done, digit keys, their words
        assertEquals(0xFF1A1A1B.toInt(), GuideDark.Panel.toArgb())
        assertEquals(0xFF2A2A2B.toInt(), GuideDark.Key.toArgb())
        assertEquals(0xFF515052.toInt(), GuideDark.Digit.toArgb())
        assertEquals(0xFFA9A9A9.toInt(), GuideDark.KeyInk.toArgb())
    }

    @Test
    fun theDrawingGuidesDarkCardTakesItsReadingsAndTheOthersKeepTheirs() {
        val k = guideCardColors(CardDark, light = false)
        assertEquals(0xFF2C2C2D.toInt(), k.guideGroup.toArgb())
        assertEquals(0xFF292929.toInt(), k.pill.toArgb())
        listOf(k.title, k.cross, k.glyph).forEach { assertEquals(0xFFFFFFFF.toInt(), it.toArgb()) }
        assertEquals(0xFF0A8BFD.toInt(), k.done.toArgb())
        // the rest of the dark card as it was
        assertEquals(CardDark.copy(guideGroup = k.guideGroup, pill = k.pill, title = k.title, cross = k.cross, glyph = k.glyph, done = k.done), k)
        // the light card unchanged, and the other cards' dark colours untouched
        assertEquals(CardLight, guideCardColors(CardLight, light = true))
        assertEquals(0xFF2A2A2A.toInt(), CardDark.guideGroup.toArgb())
        assertEquals(0xFF242424.toInt(), CardDark.pill.toArgb())
    }

    @Test
    fun theDarkAnimatedExportScreenTakesItsReadings() {
        val k = ExportDark
        assertEquals(0xFF1F1F1F.toInt(), k.page.toArgb())
        assertEquals(0xFFC0C0C0.toInt(), k.title.toArgb())
        assertEquals(0xFF1C1C1C.toInt(), k.cancelDisc.toArgb())
        assertEquals(0xFFC4C4C4.toInt(), k.cancelGlyph.toArgb())
        assertEquals(0xFF353535.toInt(), k.segmentTrack.toArgb())
        // "Frames per second" and "Transparent background" dim, the frame rate's value white
        assertEquals(0xFF7F807F.toInt(), k.name.toArgb())
        assertEquals(0xFF7F807F.toInt(), k.label.toArgb())
        assertEquals(0xFFFFFFFF.toInt(), k.value.toArgb())
        // Export #0090FF with a #00E1FF rim at its top, the preview on black
        assertEquals(0xFF0090FF.toInt(), AnimatedExportDark.Export.toArgb())
        assertEquals(0xFF00E1FF.toInt(), AnimatedExportDark.ExportRim.toArgb())
        assertEquals(0xFF000000.toInt(), AnimatedExportDark.Preview.toArgb())
        // the settings: the chosen segment and the fills #0075FD, "Web Ready" #C0C0C0, the off switch #727276
        val s = animatedSettingsColors(PocketDark)
        assertEquals(0xFF0075FD.toInt(), s.accent.toArgb())
        assertEquals(0xFFC0C0C0.toInt(), s.rowText.toArgb())
        assertEquals(0xFF727276.toInt(), s.switchOff.toArgb())
        assertEquals(PocketDark.copy(accent = s.accent, rowText = s.rowText, switchOff = s.switchOff), s)
    }

    @Test
    fun theLightAnimatedExportScreenIsAsItWas() {
        assertEquals(PocketLight, animatedSettingsColors(PocketLight))
        val k = ExportLight
        assertEquals(Color(0xFFF1F1F1), k.page)
        assertEquals(Color(0xFF000000), k.title)
        assertEquals(Color(0xFFFFFFFF), k.cancelDisc)
        assertEquals(Color(0xFF000000), k.cancelGlyph)
        assertEquals(Color(0xFFE4E4E4), k.segmentTrack)
        assertEquals(Color(0xFFE9E9E9), k.sliderTrack)
        assertEquals(Color(0xFF000000), k.label)
        // a slider's name as the row text drew it, its value as the label did
        assertEquals(PocketLight.rowText, k.name)
        assertEquals(Color(0xFF000000), k.value)
        assertEquals(Color(0xFF0086FC), AnimationExportBlue)
    }

    @Test
    fun theDarkTaperBarAndAboutPageTakeTheirReadings() {
        // the taper bar: the box darker than the #1F1F1F page, the band #3A3A3A-#3C3C3C, lines #A8A8A8, dots #0075FD
        assertEquals(0xFF1B1B1B.toInt(), TaperDark.Fill.toArgb())
        assertTrue((TaperDark.Fill.toArgb() and 0xFF) < 0x1F)
        assertEquals(0xFF3B3B3B.toInt(), TaperDark.Band.toArgb())
        assertTrue(within(TaperDark.Band, 0x3A3A3A, 0x3C3C3C))
        assertEquals(0xFFA8A8A8.toInt(), TaperDark.Line.toArgb())
        assertEquals(0xFF0075FD.toInt(), TaperDark.Dot.toArgb())
        // About: name #AAAAAA, maker card #2C2C2C, picture disc #222425-#242424, "Made by" #C0C0C0,
        // signature #C9C9C9, the buttons #282828-#2C2C2C with #C0C0C0 words
        assertEquals(0xFFAAAAAA.toInt(), AboutDark.Name.toArgb())
        assertEquals(0xFF2C2C2C.toInt(), AboutDark.Card.toArgb())
        assertEquals(0xFF232424.toInt(), AboutDark.Picture.toArgb())
        assertTrue(within(AboutDark.Picture, 0x222425, 0x242424))
        assertEquals(0xFFC0C0C0.toInt(), AboutDark.MadeBy.toArgb())
        assertEquals(0xFFC9C9C9.toInt(), AboutDark.Signature.toArgb())
        assertEquals(0xFF2A2A2A.toInt(), AboutDark.Button.toArgb())
        assertTrue(within(AboutDark.Button, 0x282828, 0x2C2C2C))
        assertEquals(0xFFC0C0C0.toInt(), AboutDark.ButtonInk.toArgb())
    }
}
