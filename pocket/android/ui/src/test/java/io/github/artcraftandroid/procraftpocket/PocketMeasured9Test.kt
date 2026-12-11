package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.artcraftandroid.procraft.core.GuideUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Colour history, palette cards, the taper bar and About card, the guide's popovers and keypad,
 * the onion skin colors sheet and the gradient editor, as measured on a 390 × 844-pt phone (and
 * kept to the wide-phone rule at 525).
 */
class PocketMeasured9Test {
    private fun near(what: String, want: Float, got: Dp, within: Float = 0.75f) = assertEquals(what, want, got.value, within)
    private val sheetX = PocketSize.SheetInset
    private val wide = 525.dp - PocketSize.ReferenceWidth

    @Test
    fun historyHoldsTenNewestFirstAndEmptiesShowGrey() {
        assertEquals(List(10) { null }, historySlots(emptyList()))
        val slots = historySlots(listOf(0x00215F, 0xFE0706, 0x000000))
        assertEquals(listOf(0x00215F, 0xFE0706, 0x000000), slots.take(3))
        assertTrue(slots.drop(3).all { it == null })
        // more than ten kept by the core show only the first ten; the alpha byte goes
        assertEquals((1..10).toList(), historySlots((1..12).toList()))
        assertEquals(0x123456, historySlots(listOf(0xFF123456.toInt())).first())
        // a touch picks its slot, the ends kept in the row
        assertEquals(0, historySlotAt(0f, 358f))
        assertEquals(1, historySlotAt(36f, 358f))
        assertEquals(9, historySlotAt(357f, 358f))
        assertEquals(9, historySlotAt(500f, 358f))
        assertEquals(0, historySlotAt(-4f, 358f))
    }

    @Test
    fun historySitsAsMeasured() {
        val h = HistorySize
        near("label x", 28.3f, sheetX + h.LabelX)
        near("clear right", 366.7f, 390.dp - sheetX - h.ClearEnd)
        near("clear left", 284.3f, 390.dp - sheetX - h.ClearEnd - h.ClearWidth)
        near("clear height", 21.7f, h.ClearHeight)
        near("row x", 16f, sheetX + h.RowX)
        near("row right", 374f, sheetX + h.RowX + h.RowWidth)
        near("row height", 35f, h.RowHeight)
        near("pitch", 35.8f, h.RowWidth / HISTORY_SLOTS, 0.05f)
        // the row 6 under Clear (691 to 697) and 4 above the tabs (732 to 736)
        near("clear to row", 6f, h.ClearToRow)
        near("row to tabs", 4f, h.RowToTabs)
        // the held slot lifts from 35.6 to 39.3 × 39
        near("lift", 39.3f, h.LiftWidth)
        // pulled up, the grabbers at 239, 220, 239 and 252 of 844; Palettes has no History
        near("disc", 239f, 844.dp - ColourTab.Disc.expandedHeight)
        near("classic", 220f, 844.dp - ColourTab.Classic.expandedHeight)
        near("harmony", 239f, 844.dp - ColourTab.Harmony.expandedHeight)
        near("value", 252f, 844.dp - ColourTab.Value.expandedHeight)
        assertEquals(ColourTab.Palettes.sheetHeight, ColourTab.Palettes.expandedHeight)
        // the block fits what pulling up gives (Clear's top to the tabs, 66.7)
        for (t in ColourTab.entries.filter { it != ColourTab.Palettes }) {
            assertTrue(t.name, t.expandedHeight - t.sheetHeight >= h.ClearHeight + h.ClearToRow + h.RowHeight + h.RowToTabs)
        }
        // a wider phone: the row takes the extra width, its margins kept
        near("wide row", 358f + wide.value, stretched(h.RowWidth, wide))
    }

    @Test
    fun theDiscKeepsItsSharesInSmallerPickers() {
        // the onion sheet's disc: 346.5 across, its ring 54.6 and gap 18.3; a stop's: 239
        near("onion ring", 54.6f, (346.5f * DISC_RING_SHARE).dp, 0.3f)
        near("onion gap", 18.3f, (346.5f * DISC_GAP_SHARE).dp, 0.3f)
        near("big ring", 56.7f, (361f * DISC_RING_SHARE).dp, 0.01f)
    }

    @Test
    fun paletteCardsSitAsMeasured() {
        val s = PaletteSize
        val cardX = sheetX + s.CardX
        // three squares 116.7 across at 19.7, 136.7 and 253.7, to 370.3; under a 41.6 header
        near("first", 19.7f, cardX + s.CardsX)
        near("second", 136.7f, cardX + s.CardsX + cardsCell())
        near("third", 253.7f, cardX + s.CardsX + cardsCell() * 2)
        near("right", 370.3f, cardX + s.CardsX + cardsCell() * 3)
        near("header", 41.6f, s.CardsTop)
        near("cell", 116.7f, cardsCell(), 0.05f)
        // only filled swatches, in order; three to a row; an empty palette keeps one row
        assertEquals(listOf(0, 2, 5), cardsSlots(listOf(1, null, 2, null, null, 3)))
        assertEquals(1, cardsRows(0))
        assertEquals(1, cardsRows(3))
        assertEquals(2, cardsRows(4))
        assertEquals(10, cardsRows(30))
        near("card", 41.6f + 116.7f * 2 + 3.7f, cardsCardHeight(5), 0.1f)
        // a wider phone: the squares share the extra width
        near("wide cell", 116.7f + wide.value / 3, cardsCell(wide), 0.05f)
        // names black over light swatches, white over dark ones
        assertTrue(lightSwatch(0x90EE90))
        assertFalse(lightSwatch(0x00215F))
    }

    @Test
    fun theTaperBarSitsAndMovesAsMeasured() {
        val t = TaperSize
        val column = PocketSize.StudioPaneX + PocketSize.StudioSectionX
        near("box x", 103f, column + t.X)
        near("box right", 355f, column + t.X + t.Width)
        near("box top", 451.7f, PocketSize.StudioPaneTop + StudioPageSize.Top + StudioPageSize.Head + t.Top)
        near("box bottom", 523.7f, PocketSize.StudioPaneTop + StudioPageSize.Top + StudioPageSize.Head + t.Top + t.Height)
        near("band", 14f, t.Band)
        // each end's line from 5 in to the middle; a line's place gives its taper back
        near("none", 5f, taperLineFromEnd(0f))
        near("most", 126f, taperLineFromEnd(1f))
        for (v in listOf(0f, 0.25f, 0.4116f, 1f)) assertEquals(v, taperAt(taperLineFromEnd(v)), 0.001f)
        // the measured brush's lines 54.8 in from each end
        near("measured", 54.8f, taperLineFromEnd(taperAt(54.8.dp)))
        assertEquals(0f, taperAt((-20).dp), 0f)
        assertEquals(1f, taperAt(300.dp), 0f)
        // a wider phone: the box takes the extra width, the lines still meet in its middle
        near("wide middle", (252f + wide.value) / 2, taperLineFromEnd(1f, stretched(t.Width, wide)))
    }

    @Test
    fun theAboutCardSitsAsMeasured() {
        val a = AboutSize
        val column = PocketSize.StudioPaneX + PocketSize.StudioSectionX
        val top = PocketSize.StudioPaneTop + StudioPageSize.Top
        near("card x", 88f, column + a.CardX)
        near("card right", 370f, column + a.CardX + a.CardWidth)
        near("card top", 460.3f, top + a.CardTop)
        near("card bottom", 750.3f, top + a.CardTop + a.CardHeight)
        near("picture top", 487.7f, top + a.CardTop + a.PictureTop)
        near("made by", 624.7f, top + a.CardTop + a.MadeByBaseline)
        near("signature box", 650f, top + a.CardTop + a.SignatureTop)
        val newPoint = top + a.CardTop + a.CardHeight + a.CardToButtons
        near("new point", 779.7f, newPoint)
        near("reset", 833.7f, newPoint + a.NewPoint + a.ButtonGap, 1f)
        near("reset foot", 898.3f, newPoint + a.NewPoint + a.ButtonGap + a.ResetTall, 1f)
        near("name baseline", 424.7f, top + a.NameBaseline)
        val made = resetPointText(0, java.util.TimeZone.getTimeZone("UTC"), java.util.Locale.US)
        assertTrue(made, made.contains("70, ") && made.contains("12:00"))
    }

    @Test
    fun theGuidePopoversSitAsMeasured() {
        // the centre's Reset: bubble 162-229 × 376-412 over the handle at (194, 422)
        val (left, top) = guidePopOrigin(194.dp, 422.dp, 1, GuidePopSize.ResetWidth, 390.dp, false)
        near("reset left", 162f, left, 2f)
        near("reset top", 376f, top)
        near("reset bottom", 412f, top + GuidePopSize.Row)
        // a point's Delete and Select: 84-156 × 317-389, the tip at ~399 on the point's top
        val (pl, pt) = guidePopOrigin(120.dp, 402.5.dp, 2, GuidePopSize.PointWidth, 390.dp, true)
        near("point left", 84f, pl)
        near("point top", 317f, pt, 1.5f)
        near("point bottom", 389f, pt + GuidePopSize.Row * 2, 1.5f)
        // kept on the screen near its edges
        near("kept left", 8f, guidePopOrigin(10.dp, 400.dp, 1, 67.dp, 390.dp, false).first)
        near("kept right", 390f - 8f - 67f, guidePopOrigin(385.dp, 400.dp, 1, 67.dp, 390.dp, false).first)
    }

    @Test
    fun theGridSizeKeypadSitsAsMeasured() {
        val k = GuideKeypadSize
        near("panel top", 509.5f, 844.dp - k.Panel)
        listOf(44f, 105f, 166f, 227f, 288f).forEachIndexed { i, x -> near("column $i", x, keypadX(i)) }
        listOf(517f, 589f, 661f, 733f).forEachIndexed { i, y -> near("row $i", y, 844.dp - k.Panel + keypadY(i)) }
        near("right margin", 44f, 390.dp - keypadX(4) - k.Key)
        near("zero right", 285f, keypadX(1) + k.Zero)
        near("done foot", 802f, 844.dp - k.Panel + keypadY(1) + k.DoneHeight)
        assertEquals(listOf("MM", "CM", "IN", "PX"), GUIDE_UNITS.map { it.second })
        assertEquals(GuideUnit.PIXELS, GUIDE_UNITS.last().first)
    }

    @Test
    fun theOnionSheetSitsAsMeasured() {
        val o = OnionSize
        val f = cardFrame(390.dp, 844.dp, o.Height)
        near("top", 333.3f, f.y)
        near("x", 8f, f.x)
        near("grabber", 338.3f, f.y + o.GrabberTop)
        near("first swatch", 274.3f, f.x + f.width - o.FirstSwatchEnd - o.SwatchWidth)
        near("second swatch", 321.3f, f.x + f.width - o.SecondSwatchEnd - o.SwatchWidth)
        near("swatch top", 345f, f.y + o.SwatchTop)
        near("disc top", 388.7f, f.y + o.PickerTop)
        near("disc", 346.5f, f.width - o.PickerX * 2)
        near("tabs", 753f, f.y + o.TabsTop)
        listOf(11f, 85f, 158f, 231f, 304f).forEachIndexed { i, x -> near("tab $i", x, f.x + o.TabsX + o.TabPitch * i, 1.1f) }
        // the onion row 2 under Blend primary frame, 16 in on the full sheet, 358 wide
        near("row x", 16f, o.FullInset)
        near("row width", 358f, 390.dp - o.FullInset * 2)
        // colours both ways; black, no tint, as the default and after Reset
        assertEquals(0xFE0706, onionRgb(onionColour(0xFE0706)))
        assertEquals(0x000000, onionRgb(listOf(0f, 0f, 0f)))
        assertEquals(0x000000, onionRgb(emptyList()))
        // a wider phone: the tabs keep their margins
        near("wide pitch", 73.25f + wide.value / 4, spread(o.TabPitch, 5, wide))
    }

    @Test
    fun theGradientLibraryAndEditorSitAsMeasured() {
        val a = AdjustSize
        val top = 844.dp - a.LibraryBottom - a.LibraryHeight
        near("library top", 657f, top)
        near("strip", 726f, top + a.StripTop)
        near("strip foot", 809f, top + a.StripTop + a.StripHeight)
        near("chosen top", 730f, top + a.StripTop + a.GradientFoot - a.Chosen.height.dp)
        near("other top", 740.3f, top + a.StripTop + a.GradientFoot - a.Other.height.dp)
        near("gap", 6f, a.GradientGap)
        near("other band", 12.3f, a.OtherBand)
        // the editor's inner card 28.3-361.7 × 725-807: the name 38, the bar 44
        val x = a.LibraryInset + a.EditorX
        near("editor x", 28.3f, x)
        near("editor right", 361.7f, x + a.EditorWidth)
        near("editor top", 725f, top + a.EditorTop)
        near("bar top", 763f, top + a.EditorTop + a.NameHeight)
        near("bar foot", 807f, top + a.EditorTop + a.NameHeight + a.Bar)
        // the end stops' middles 22 in from the bar's ends: Mystic's at 50 and 340
        near("left stop", 50f, x + stopCentre(0f), 0.5f)
        near("right stop", 340f, x + stopCentre(1f), 0.5f)
        for (p in listOf(0f, 0.3f, 1f)) assertEquals(p, stopPosition(stopCentre(p)), 0.001f)
        assertEquals(0, stopAt(stopCentre(0f) + 10.dp, listOf(0f, 1f)))
        assertEquals(1, stopAt(stopCentre(1f) - 20.dp, listOf(0f, 1f)))
        assertNull(stopAt(stopCentre(0.5f), listOf(0f, 1f)))
        // a stop's colours: 0-260, its foot at 741 over its arrow (12-11; 735 read on 12-08 without it)
        near("popover top", 401f, top - a.PopAbove)
        near("popover foot", 741f, top - a.PopAbove + a.PopHeight)
        near("popover disc", 448.7f, top - a.PopAbove + a.PopDiscTop)
        near("popover tabs", 694f, top - a.PopAbove + a.PopTabsTop)
        // a wider phone: the bar takes the extra width, the stops' insets kept
        near("wide right stop", 333.4f + wide.value - 22f, stopCentre(1f, stretched(a.EditorWidth, wide)))
    }
}
