package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.unit.Dp
import io.github.artcraftandroid.procraft.core.BrushLibraryInfo
import io.github.artcraftandroid.procraft.core.BrushSetInfo
import org.junit.Assert.assertEquals
import org.junit.Test

/** The half sheet's library cards as measured (shot 05, a 390-pt phone): a likeness of the library's page with its strokes. */
class PocketLibraryCardTest {
    private fun near(what: String, want: Float, got: Dp, within: Float = 0.3f) = assertEquals(what, want, got.value, within)

    @Test
    fun twoCardsStandWhereMeasured() {
        val k = LibraryCardSize
        // the sheet 8 in from the screen, the first card 8 in from it; the second's blue edge from 197 to 374.3
        val second = PocketSize.SheetInset + k.Inset + k.Width + k.Gap
        near("second card's left", 197f, second, 0.5f)
        near("second card's right", 374.3f, second + k.Width, 0.5f)
        near("card tall", 205f, k.Height)
        // the blue edge 11.5 pixels of the shot (3 a point), on every side
        near("edge", 3.83f, k.Edge, 0.05f)
    }

    @Test
    fun theNamesInkLandsOnTheReferencesOnTheS25() {
        // the S25 (2.05625 pixels a dp) places the name's box at whole pixels from the card's; its ink
        // then starts 1.39 pixels right of the box (B's stem) and 4.58 down (its top), as 18a's shots
        // measure by the ink's area. The shot's own name (P), measured so: its stem 13.32 in, its top
        // 15.2 down. Within half a pixel each way (18a's box, 1 pixel off each way, isn't).
        val d = 2.05625f
        fun landed(box: Dp, bearing: Float) = (kotlin.math.round(box.value * d) + bearing) / d
        val k = LibraryCardSize
        assertEquals("stem", 13.32f, landed(k.NameX, 1.39f), 0.5f / d)
        assertEquals("capitals' top", 15.2f, landed(k.NameTop, 4.58f), 0.5f / d)
        assertEquals(false, kotlin.math.abs(landed(Dp(13.1f), 1.39f) - 13.32f) < 0.5f / d)
        assertEquals(false, kotlin.math.abs(landed(Dp(12.75f), 4.58f) - 15.2f) < 0.5f / d)
    }

    @Test
    fun theCardIsThePageAtItsScale() {
        val k = LibraryCardSize
        // the page's set pills 144 x 51, 62 apart, and brush rows 199 x 64, 72 apart, at 0.43 to 0.45
        for ((what, card, page) in listOf(
            Triple("pill wide", k.SetWidth, PocketSize.SetPillWidth), Triple("pill tall", k.SetHeight, PocketSize.SetPillHeight),
            Triple("pill pitch", k.SetPitch, PocketSize.SetPitch), Triple("row wide", k.BrushWidth, PocketSize.BrushRowWidth),
            Triple("row tall", k.BrushHeight, PocketSize.BrushRowHeight), Triple("row pitch", k.BrushPitch, PocketSize.BrushPitch),
        )) {
            assertEquals(what, 0.44f, card.value / page.value, 0.015f)
        }
        assertEquals("name", 0.44f, k.BrushNameFont.value / BrushPreviewSize.NameFont.value, 0.01f)
        // the rows' boxes at the scale of their pitch (the lit one 27.7 of the shot's 83 pixels, its
        // page's 64), in the column's second place from 66.9 to 94.5 down
        assertEquals("row box", k.BrushPitch.value / PocketSize.BrushPitch.value, k.BrushHeight.value / PocketSize.BrushRowHeight.value, 0.003f)
        near("lit row's top", 66.9f, k.BrushTop + k.BrushPitch)
        near("lit row's foot", 94.5f, k.BrushTop + k.BrushPitch + k.BrushHeight)
        // the stroke's canvas kept in shape, a little taller than the row, in its middle: the wave's
        // middle line (canvas x 116.6 to 934) runs from 5.7 to 78.9 in, against Boronia's ink 5.7 to 80
        assertEquals(1060f / 324f, k.StrokeWide.value / k.StrokeTall.value, 0.001f)
        val left = (k.BrushWidth - k.StrokeWide) / 2
        val px = k.StrokeTall.value / 324f
        near("stroke start", 5.7f, left + Dp(116.6f * px), 0.3f)
        near("stroke end", 79f, left + Dp(934f * px), 0.5f)
        // the rows seen at rest: six brushes from 35 down, the sixth cut at the columns' foot (202);
        // seven pills, the first half under the columns' top (30) and the seventh cut at the foot
        val seen = k.ColumnsBottom - k.ColumnsTop
        assertEquals((0..5).toList(), cardRowsSeen(40, k.BrushPitch, k.BrushHeight, k.BrushTop - k.ColumnsTop, seen))
        assertEquals((0..6).toList(), cardRowsSeen(40, k.SetPitch, k.SetHeight, k.SetTop - k.ColumnsTop, seen))
    }

    @Test
    fun aCardsColumnsStandAtWhatTheyShow() {
        val k = LibraryCardSize
        val seen = k.ColumnsBottom - k.ColumnsTop
        val setsFirst = k.SetTop - k.ColumnsTop
        val brushesFirst = k.BrushTop - k.ColumnsTop
        fun sets(index: Int, count: Int) = cardScroll(index, count, CARD_SETS_ABOVE, k.SetPitch, k.SetHeight, setsFirst, seen)
        fun brushes(index: Int, count: Int) = cardScroll(index, count, CARD_BRUSHES_ABOVE, k.BrushPitch, k.BrushHeight, brushesFirst, seen)
        // the card in use (shot 05): Gouache (the eighth set) lit with Pastels (the fifth) half under the top,
        // its pill in the column's middle; Night Heron lit under Heartease, at the first row's rest
        val gouache = sets(7, 20)
        near("Pastels at the top", setsFirst.value, setsFirst - gouache + k.SetPitch * 4)
        near("Gouache in the middle", seen.value / 2, setsFirst - gouache + k.SetPitch * 7 + k.SetHeight / 2, 0.6f)
        near("Heartease at the top", brushesFirst.value, brushesFirst - brushes(5, 12) + k.BrushPitch * 4)
        // the other card: Painting (the fourth set) chosen, the sets at rest; a brush near the top, the brushes too
        near("sets at rest", 0f, sets(3, 20))
        near("brushes at rest", 0f, brushes(1, 12))
        // a brush deep in the last set, as Oil Pastel in Legacy: both lit rows in sight
        val count = 30
        val last = sets(count - 1, count)
        assertEquals(true, count - 1 in cardRowsSeen(count, k.SetPitch, k.SetHeight, setsFirst - last, seen))
        // (the last set's foot no lower than the column's)
        assertEquals(true, (setsFirst - last + k.SetPitch * (count - 1) + k.SetHeight).value <= seen.value + 0.01f)
        val deep = brushes(7, 13)
        assertEquals(true, 7 in cardRowsSeen(13, k.BrushPitch, k.BrushHeight, brushesFirst - deep, seen))
        // a short set doesn't scroll
        near("three brushes", 0f, brushes(2, 3))
    }

    @Test
    fun aCardShowsTheSetInUseOrTheFirstChosenIn() {
        fun set(name: String, chosen: UInt?) = BrushSetInfo(name, emptyList(), 0u, chosen)
        val lib = BrushLibraryInfo("Library", false, listOf(set("A", null), set("B", 2u), set("C", 0u)))
        assertEquals(1, libraryCardSet(lib, null))
        assertEquals(2, libraryCardSet(lib.copy(current = true), 2 to 0))
        // a place the library hasn't, the first chosen in; none chosen in, the first
        assertEquals(1, libraryCardSet(lib, 9 to 0))
        assertEquals(0, libraryCardSet(lib.copy(sets = listOf(set("A", null))), null))
    }

    @Test
    fun aNamesTabDimsTheStrokeUnderItAsMeasured() {
        // Boronia's stroke (25) under the tab on the sheet (251) read 143 to 166
        val under = 251f * CHIP_ALPHA + 25f * (1f - CHIP_ALPHA)
        assertEquals(155f, under, 12f)
        // its foot 34.3 down the 64 row, under the name's 13-sp line (its box 8.8 down), 12 past the name's ink
        val p = BrushPreviewSize
        assertEquals(true, p.ChipBottom > p.NameTop + Dp(24f) && p.ChipBottom < PocketSize.BrushRowHeight)
        near("past the name", 12f, p.ChipPastName + Dp(0.5f), 0.3f)
        // the card's tab, the page's at 0.44
        val k = LibraryCardSize
        assertEquals(0.44f, k.ChipBottom.value / p.ChipBottom.value, 0.01f)
        assertEquals(0.44f, k.ChipPastName.value / p.ChipPastName.value, 0.02f)
        assertEquals(0.44f, k.ChipCorner.value / p.ChipCorner.value, 0.01f)
    }
}
