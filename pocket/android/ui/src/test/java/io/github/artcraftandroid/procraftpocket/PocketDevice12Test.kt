package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the phone's second re-shoot showed, put right. */
class PocketDevice12Test {
    private fun near(what: String, want: Float, got: Dp, within: Float = 0.3f) = assertEquals(what, want, got.value, within)

    @Test
    fun aTouchOnTheCanvasClosesTheSheetsOverIt() {
        // the brush library, Layers, Colours and Actions close (Actions stayed open before)
        for (p in listOf(Panel.Brushes, Panel.Layers, Panel.Colours, Panel.Actions)) assertTrue("$p", closesAtCanvasTouch(p))
        // the tools work on the canvas; the studio covers it; with nothing open the touch paints
        for (p in listOf(Panel.Adjustments, Panel.Selection, Panel.Transform, Panel.Studio, null)) assertFalse("$p", closesAtCanvasTouch(p))
    }

    @Test
    fun theAssistBarStepsAsideForTheToolsAtTheFoot() {
        // Selection's and Transform's sheets and the adjustments' bars lay over it (shots sel-aa, tr-aa, adj-gb)
        for (p in listOf(Panel.Adjustments, Panel.Selection, Panel.Transform)) assertFalse("$p", assistBarShown(p, cropping = false, guideEditing = false))
        // as Crop & Resize and the guide's editor already did
        assertFalse(assistBarShown(null, cropping = true, guideEditing = false))
        assertFalse(assistBarShown(null, cropping = false, guideEditing = true))
        // over the canvas and beside the other sheets it stays
        for (p in listOf(null, Panel.Layers, Panel.Colours, Panel.Actions, Panel.Brushes)) assertTrue("$p", assistBarShown(p, cropping = false, guideEditing = false))
    }

    @Test
    fun anAnimatedExportsSettingsAreKeptAsLeft() {
        val left = AnimatedSettings(fpsAt = 0.31f, webReady = true, dither = false, perFramePalette = true, transparent = true, alphaThreshold = 0.75f)
        assertEquals(left, AnimatedSettings.decoded(left.encoded()))
        assertEquals(AnimatedSettings(0.5f), AnimatedSettings.decoded(AnimatedSettings(0.5f).encoded()))
        // read leniently: anything else is none (the first settings then), a place kept within its slider
        for (bad in listOf("", "0.5", "0.5;true;true;false;false", "x;false;true;false;false;0.5", "0.5;yes;true;false;false;0.5", "NaN;false;true;false;false;0.5")) {
            assertNull(bad, AnimatedSettings.decoded(bad))
        }
        assertEquals(1f, AnimatedSettings.decoded("7;false;true;false;false;-2")!!.fpsAt)
        assertEquals(0f, AnimatedSettings.decoded("7;false;true;false;false;-2")!!.alphaThreshold)
    }

    @Test
    fun theSheetsTitlesStandWhereMeasured() {
        // ink = the sheet's 8 + the title's place + the face's own left edge (read off the S25 at 23: B 1.5, A 0.5, N 1.5)
        near("Brush Libraries", 28.7f, PocketSize.SheetInset + PocketSize.LibrariesTitleX + 1.5.dp)
        near("Adjustments", 31.7f, PocketSize.SheetInset + PocketSize.AdjustmentsTitleX + 0.5.dp)
        near("New canvas", 32.7f, PocketSize.SheetInset + PocketSize.NewCanvasTitleX + (1.5f * 25.5f / 23f).dp)
        // New canvas's title is the larger: 17.3 tall in ink (ours read 15.6 at 23), 137.7 wide (124.5 at 23)
        near("New canvas cap", 17.3f, (15.6f * PocketSize.NewCanvasTitleSize.value / 23f).dp)
        near("New canvas width", 137.7f, (124.5f * PocketSize.NewCanvasTitleSize.value / 23f).dp, within = 0.6f)
        // the ones already right stay: Colors 27.7, Layers 39.4, Actions 38.4 read on the S25 (ref 27-28.3, 38.7-39.3)
        near("Colors", 27.7f, PocketSize.SheetTitleX + 0.7.dp, within = 0.8f)
        near("Layers", 39.3f, PocketSize.SheetInset + PocketSize.SheetTitleInset + 1.4.dp, within = 0.8f)
    }

    @Test
    fun theWordmarkStandsWhereMeasured() {
        // its ink at 34 from the left (ours read 36.5: 2.5 of the face's own edge) and 34.7 under the status bar
        // (ours read 5.6 under its box's top)
        near("wordmark ink x", 34f, PocketSize.GalleryTitleX + 2.5.dp)
        near("wordmark ink top", 34.7f, PocketSize.GalleryTitleTop + 5.6.dp)
    }

    @Test
    fun theSecondRowsPanelsSitInWells() {
        // Actions, Adjustments, Selection and Transform: a 31.7 well each (light #FAFAFA on #F8F8F8; dark the tablet's action disc)
        for (b in listOf(ClusterButton.Actions, ClusterButton.Adjustments, ClusterButton.Selection, ClusterButton.Transform)) assertTrue("$b", hasWell(b))
        // the gallery's chevron and the first row have none
        for (b in listOf(ClusterButton.Gallery, ClusterButton.Paint, ClusterButton.Smudge, ClusterButton.Erase, ClusterButton.Layers, ClusterButton.Colour, ClusterButton.More)) {
            assertFalse("$b", hasWell(b))
        }
        near("well", 31.7f, PocketSize.ClusterWell, within = 0.01f)
        assertEquals(0xFFFAFAFA.toInt(), PocketLight.capsuleWell.toArgb())
        assertEquals(0xFF141414.toInt(), PocketDark.capsuleWell.toArgb())
        // darker than the dark capsule, lighter than the light one, as on the reference
        assertTrue(PocketDark.capsuleWell.red < PocketDark.capsule.red && PocketLight.capsuleWell.red > PocketLight.capsule.red)
    }

    @Test
    fun aTimeLapseFrameIsFittedWholeAndCentred() {
        // a square frame in a wide video: centred, as tall as the video
        assertEquals(listOf(420, 0, 1500, 1080), fitInside(2048, 2048, 1920, 1080).toList())
        // a wide one in a square: as wide, centred down it
        assertEquals(listOf(0, 270, 1080, 810), fitInside(2048, 1024, 1080, 1080).toList())
        // the same shape: all of it
        assertEquals(listOf(0, 0, 1920, 1080), fitInside(3840, 2160, 1920, 1080).toList())
        // nothing to fit: the whole frame
        assertEquals(listOf(0, 0, 64, 64), fitInside(0, 10, 64, 64).toList())
        assertEquals(30, TIME_LAPSE_CUT_SECONDS)
    }

    @Test
    fun anAlertMayOfferASecondChoiceInCancelsPlace() {
        val plain = AlertShown("Delete?", "", "Delete") {}
        assertNull(plain.other)
        val length = AlertShown("Video length", "", "30 Seconds", danger = false, other = "Full length") {}
        assertEquals("Full length", length.other)
    }

    @Test
    fun theLightInterfaceDrawsBothSystemBarsIconsDark() {
        assertTrue(darkSystemIcons(light = true))
        assertFalse(darkSystemIcons(light = false))
    }
}
