package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the phone's re-shoot showed, put right: each as measured, on the measured phone (390 × 844) and a wider one (525 × 1138). */
class PocketDevice11Test {
    private fun near(what: String, want: Float, got: Dp, within: Float = 0.5f) = assertEquals(what, want, got.value, within)

    /** A colour sheet's foot on a [height]-tall screen with [buttons] at its foot (sheets stand 8 above it). */
    private fun foot(height: Dp, buttons: Dp) = height - buttons - PocketSize.SheetInset

    @Test
    fun theColourTabsStandWhereMeasured() {
        // the chosen tab's grey 740-800 over the sheet's foot at 836 (ours stood 756-824: 16 to 24 low)
        val (top, bottom) = colourTabFillSpan()
        near("grey top at 390", 740f, foot(844.dp, 0.dp) - top)
        near("grey foot at 390", 800f, foot(844.dp, 0.dp) - bottom)
        near("grey height", 60f, PocketSize.ColourTabFillHeight)
        near("grey width", 67f, PocketSize.ColourTabFillWidth)
        // the S25 (three buttons, 48 tall): the same 36 and 96 over its sheet's foot at 1082
        near("grey top at 525", 986f, foot(1138.dp, 48.dp) - top)
        near("grey foot at 525", 1046f, foot(1138.dp, 48.dp) - bottom)
        // the glyph's middle 762.3 and the name's baseline 787.3 (Disc's ring 753-771.7, its name 778.3-787.3)
        near("glyph middle", 762.3f, 740.dp + PocketSize.ColourTabGlyphCentre)
        near("name baseline", 787.3f, 740.dp + PocketSize.ColourTabLabelBaseline)
        assertEquals(12f, PocketSize.ColourTabLabelSize, 0.01f)
        // the 68-pt cells keep their touch area: the grey in their middle
        near("cell inset", 4f, colourTabFillTop())
    }

    @Test
    fun theDiscAndTheTitlesStandWhereMeasured() {
        // the disc 361.7 across (x 14-375.7) on the 390-wide phone: 6 in from the sheet's sides
        near("disc at 390", 361.7f, 390.dp - PocketSize.SheetInset * 2 - pickerSideInset(ColourTab.Disc) * 2, 0.75f)
        near("disc left", 14f, PocketSize.SheetInset + pickerSideInset(ColourTab.Disc))
        // the others keep theirs
        near("classic", 16f, pickerSideInset(ColourTab.Classic))
        near("value", PocketSize.RowInset.value - PocketSize.SheetInset.value, pickerSideInset(ColourTab.Value))
        // the disc fits between the header and the raised tabs (about 60 under the sheet's top, the tabs' cells 100 over its foot)
        val sheet = ColourTab.Disc.sheetHeight - PocketSize.SheetInset
        val room = sheet - 60.dp - (PocketSize.ColourTabsFoot + PocketSize.ColourTab)
        assertTrue("disc room $room", room >= 361.dp)
        // titles 23 (their ink: Colors 67.7 × 16.3, Actions 80 × 16.7); Colors 27 from the screen, Layers and Actions 38, the library 21
        near("title size", 23f, PocketSize.SheetTitleSize)
        near("colors title", 27f, PocketSize.SheetInset + (PocketSize.SheetTitleX - PocketSize.SheetInset))
        near("layers and actions title", 38f, PocketSize.SheetInset + PocketSize.SheetTitleInset)
        near("library title", 21f, PocketSize.LibraryTitleX)
    }

    @Test
    fun settingsPulledUpOnTheLightInterfaceTurnsOpaqueAndJoinsItsLastGroup() {
        val full = settingsCardColors(CardLight, full = true, light = true)
        assertEquals(Color(0xFFFBFBFB), full.card)
        assertEquals(Color(0xFFECECEC), full.guideGroup)
        // half way up, the card's own; pulled up on the dark interface, solid #1F1F20 (as measured 12-11)
        assertEquals(CardLight, settingsCardColors(CardLight, full = false, light = true))
        assertEquals(CardDark.copy(card = Color(0xFF1F1F20)), settingsCardColors(CardDark, full = true, light = false))
        // Onion skin colors' name #393939 on the light interface
        assertEquals(Color(0xFF393939), onionRowInk(CardLight, true))
        assertEquals(CardDark.ink, onionRowInk(CardDark, false))
    }

    @Test
    fun sampleStrokesShowOnBothInterfaces() {
        // drawn white: black on the light interface's rows (they were white on white), the glyphs' grey on the dark
        assertEquals(Color.Black, previewInk(PocketLight, false))
        assertEquals(PocketDark.glyph, previewInk(PocketDark, false))
        assertEquals(PocketLight.onAccent, previewInk(PocketLight, true))
        assertEquals(PocketDark.onAccent, previewInk(PocketDark, true))
        assertTrue(studioInk(PocketLight) != null)
        assertTrue(studioInk(PocketDark) == null)
    }

    @Test
    fun sampleStrokesRunAlongTheRowAsMeasured() {
        // the stroke's canvas (1060 x 324) kept in shape, as tall as the row: no letterbox (it was
        // fitted into 398 x 70 pixels, 229 of the 398 wide, the stroke along 44% of the row)
        val s = BrushPreviewSize
        near("tall", 64f, s.Tall, 0.01f)
        assertEquals(1060f / 324f, s.Wide.value / s.Tall.value, 0.001f)
        // in the middle of the 199 row: the canvas's ends overhang by 5.2 a side
        val left = (PocketSize.BrushRowWidth - s.Wide) / 2
        near("overhang", -5.2f, left, 0.1f)
        // the wave's middle line from canvas x 116.6 to 934 (the engine's preview path), at 64/324
        // a pixel: 17.8 to 179.3 in, against Gadsby's 16.3 to 181 (its tips' width beyond them)
        val k = s.Tall.value / 324f
        near("stroke start", 17.8f, left + (116.6f * k).dp, 0.2f)
        near("stroke end", 179.3f, left + (934f * k).dp, 0.2f)
        assertTrue("the stroke takes 80% of the row", (934f - 116.6f) * k / PocketSize.BrushRowWidth.value > 0.8f)
        // the name: 13 bold, its ink 19.7 in and 15.7 down as on the phone; the S25 drew "Caramel"'s
        // ink 0.4 right of the box's left and 6.9 under its top (with the box at 20 and 12.5 it
        // stood at 20.4 and 19.4, row 179 x 232)
        assertEquals(13f, s.NameFont.value, 0.01f)
        near("name ink in", 19.7f, s.NameLeft + 0.4.dp, 0.1f)
        near("name ink top", 15.7f, s.NameTop + 6.9.dp, 0.1f)
    }

    @Test
    fun theStatusBarsIconsFollowTheInterface() {
        assertTrue(darkSystemIcons(light = true))
        assertFalse(darkSystemIcons(light = false))
    }

    @Test
    fun aListPushedUpTakesItsSheetToFullFirst() {
        val both = listOf(Detent.Half, Detent.Full)
        assertTrue(scrollRaisesSheet(Detent.Half, both, -4f))
        assertFalse("pulled down", scrollRaisesSheet(Detent.Half, both, 4f))
        assertFalse("already full", scrollRaisesSheet(Detent.Full, both, -4f))
        assertFalse("no full height", scrollRaisesSheet(Detent.Small, listOf(Detent.Small, Detent.Half), -4f))
    }

    @Test
    fun anAnimatedPreviewWiderThanTheScreenRunsOffBothSidesAlike() {
        // the square canvas's preview fills the height above the settings: wider than both phones, centred
        for ((width, height) in listOf(390.dp to 844.dp, 525.dp to 1138.dp)) {
            for (format in listOf(AnimatedFormat.Mp4, AnimatedFormat.Hevc, AnimatedFormat.Gif)) {
                val p = animatedExportFrame(width, height, 42.dp, 48.dp, format, 1f).preview
                near("$format middle at $width", width.value / 2f, p.x + p.width / 2)
                if (p.width > width) assertTrue("$format runs off at $width", p.x < 0.dp && p.x + p.width > width)
            }
        }
        // the measured HEVC preview on the 390-wide phone: 532 at -71
        val hevc = animatedExportFrame(390.dp, 844.dp, 42.dp, 34.dp, AnimatedFormat.Hevc, 1f).preview
        near("hevc left", -71f, hevc.x, 1.5f)
    }
}
