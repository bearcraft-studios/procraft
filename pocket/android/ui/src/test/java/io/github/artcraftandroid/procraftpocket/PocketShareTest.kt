package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Actions › Share: its rows, the PDF quality dialog, the Exporting card and the animated export screens, as measured. */
class PocketShareTest {
    private fun near(expected: Float, actual: Dp, what: String) = assertEquals(what, expected, actual.value, 0.51f)

    @Test
    fun shareListsTheMeasuredRowsUnderTheirHeaders() {
        assertEquals(listOf("Share Image", "Share Layers"), SHARE_SECTIONS.map { it.first })
        assertEquals(listOf("ProCraft", "PSD", "PDF", "JPEG", "PNG", "TIFF"), SHARE_SECTIONS[0].second.map { it.label })
        assertEquals(
            listOf("PDF", "PNG Files", "Animated GIF", "Animated PNG", "Animated MP4", "Animated HEVC"),
            SHARE_SECTIONS[1].second.map { it.label },
        )
        // the gallery's Share offers the same stills, in the same order
        assertEquals(GALLERY_SHARE_FORMATS, SHARE_SECTIONS[0].second.map { it.label })
        // Share Image's are the picture flattened; Share Layers' PDF and PNGs go a layer at a time
        assertTrue(SHARE_SECTIONS[0].second.all { it is ShareRow.Still && !it.kind.layers })
        val layers = SHARE_SECTIONS[1].second
        assertTrue((layers[0] as ShareRow.Still).kind == StillExport.LayersPdf && (layers[1] as ShareRow.Still).kind == StillExport.LayerPngs)
        assertEquals(AnimatedFormat.entries, layers.drop(2).map { (it as ShareRow.Moving).format })
        // the header is a row tall, its words from x 36 (ink 36.7), their middle 550 of the row's 533..576
        assertEquals(44f, PocketSize.RowHeight.value)
        assertEquals(36f, PocketSize.SheetInset.value + PocketSize.RowInset.value + PocketSize.SectionHeaderX.value, 0.5f)
        assertEquals(550f, 533f + (PocketSize.RowHeight.value - PocketSize.SectionHeaderLift.value) / 2f, 1f)
    }

    @Test
    fun onlyThePdfsAskTheirQualityFirst() {
        assertEquals(setOf(StillExport.Pdf, StillExport.LayersPdf), StillExport.entries.filter { it.asksQuality }.toSet())
        assertEquals(listOf("Good", "Better", "Best"), PdfQuality.entries.map { it.label })
        // finer each step, Best exact
        assertEquals(listOf(60, 85, 100), PdfQuality.entries.map { it.jpeg })
    }

    @Test
    fun anExportIsNamedAfterTheArtworkWithUnderscores() {
        assertEquals("Untitled_Artwork.jpg", stillFileName("Untitled Artwork", StillExport.Jpeg))
        assertEquals("Untitled_Artwork.jpg", stillFileName("  ", StillExport.Jpeg))
        assertEquals("My_cat.procraft", stillFileName("My cat", StillExport.Package))
        assertEquals("My_cat.pdf", stillFileName("My cat", StillExport.LayersPdf))
        assertEquals("My_cat.tiff", stillFileName("My cat", StillExport.Tiff))
        assertEquals("My_cat.gif", animatedFileName("My cat", AnimatedFormat.Gif))
        assertEquals("My_cat.png", animatedFileName("My cat", AnimatedFormat.Apng))
        assertEquals("My_cat.mp4", animatedFileName("My cat", AnimatedFormat.Hevc))
        // each goes to the receiving app as its kind
        assertEquals("image/gif", shareMime("a.gif"))
        assertEquals("video/mp4", shareMime("a.mp4"))
        assertEquals("image/tiff", shareMime("a.tiff"))
        assertEquals("application/pdf", shareMime("a.pdf"))
        assertEquals("application/octet-stream", shareMime("a.procraft"))
    }

    @Test
    fun eachAnimatedFormatHasItsMeasuredSettings() {
        val t = AnimatedSwitch.Transparent
        assertEquals(listOf("Dithering", "Per frame color palette", "Transparent background"), AnimatedFormat.Gif.switches.map { it.label })
        assertEquals(listOf(t), AnimatedFormat.Apng.switches)
        assertEquals(emptyList<AnimatedSwitch>(), AnimatedFormat.Mp4.switches)
        assertEquals(listOf(t), AnimatedFormat.Hevc.switches)
        assertEquals(listOf(AnimatedFormat.Gif), AnimatedFormat.entries.filter { it.alphaThreshold })
        assertEquals(listOf("Animated GIF", "Animated PNG", "Animated MP4", "Animated HEVC"), AnimatedFormat.entries.map { it.title })
        // the videos come from the phone's encoder, which writes no alpha: HEVC's switch stays off
        assertEquals(listOf(AnimatedFormat.Mp4, AnimatedFormat.Hevc), AnimatedFormat.entries.filter { it.video })
        val on = AnimatedSettings(fpsAt = 0.5f, transparent = true)
        assertTrue(on.transparentFor(AnimatedFormat.Gif) && on.transparentFor(AnimatedFormat.Apng))
        assertFalse(on.transparentFor(AnimatedFormat.Hevc) || on.transparentFor(AnimatedFormat.Mp4))
        // as measured: Max Resolution, Dithering on, the others off, the alpha threshold at half
        val start = AnimatedSettings(fpsAt = 0.5f)
        assertFalse(start.webReady)
        assertEquals(listOf(true, false, false), AnimatedFormat.Gif.switches.map { start.on(it) })
        assertEquals("50%", thresholdText(start.alphaThreshold))
        assertEquals("0%", thresholdText(0f))
        assertEquals("100%", thresholdText(1.4f))
        assertTrue(start.with(AnimatedSwitch.PerFramePalette, true).perFramePalette)
        assertFalse(start.with(AnimatedSwitch.Dithering, false).dither)
        // 15 a second unless the artwork's animation has its own rate
        assertEquals(15f, startFps(null))
        assertEquals(15f, startFps(0))
        assertEquals(24f, startFps(24))
        assertEquals(480, WEB_READY_SIDE)
    }

    @Test
    fun theSettingsStandAsMeasuredAboveTheFoot() {
        // GIF 487..810, PNG and HEVC 657..810, MP4 709..810 on the 844-pt phone
        assertEquals(323f, animatedSettingsHeight(AnimatedFormat.Gif).value)
        assertEquals(153f, animatedSettingsHeight(AnimatedFormat.Apng).value)
        assertEquals(153f, animatedSettingsHeight(AnimatedFormat.Hevc).value)
        assertEquals(101f, animatedSettingsHeight(AnimatedFormat.Mp4).value)
        val s = ExportSize
        // the frame rate's row at 533, the switches at 605 / 657 / 709, the alpha threshold's row at 755 (GIF)
        assertEquals(533f - 487f, s.FpsTop.value)
        assertEquals(605f - 487f, s.SwitchTop.value)
        assertEquals(52f, s.SwitchPitch.value)
        assertEquals(755f - 487f, (s.SwitchTop + s.SwitchPitch * 2 + s.SwitchHeight + s.AlphaGap).value)
    }

    @Test
    fun thePreviewFillsTheHeightAboveTheSettings() {
        // the full sheet's top at 42 under a 47-pt status bar, the foot 34 clear
        fun frame(f: AnimatedFormat, width: Dp = 390.dp) = animatedExportFrame(width, 844.dp, 42.dp, 34.dp, f, 1f)
        val gif = frame(AnimatedFormat.Gif)
        near(14f, gif.preview.x, "GIF preview x")
        near(117f, gif.preview.y, "GIF preview y")
        near(363f, gif.preview.height, "GIF preview height")
        near(487f, gif.settings.y, "GIF settings")
        near(8f, gif.settings.x, "settings x")
        near(374f, gif.settings.width, "settings width")
        val hevc = frame(AnimatedFormat.Hevc)
        near(533f, hevc.preview.height, "HEVC preview height")
        near(-71f, hevc.preview.x, "HEVC preview x (wider than the screen)")
        near(657f, hevc.settings.y, "HEVC settings")
        near(533f, frame(AnimatedFormat.Apng).preview.height, "PNG preview height")
        near(585f, frame(AnimatedFormat.Mp4).preview.height, "MP4 preview height")
        // a wider phone: the settings keep their margins, the preview stays in the middle
        val wide = frame(AnimatedFormat.Gif, 525.dp)
        near(374f + 135f, wide.settings.width, "wide settings width")
        near(8f, wide.settings.x, "wide settings x")
        near((525f - wide.preview.width.value) / 2f, wide.preview.x, "wide preview centred")
        // a canvas twice as tall as wide: half as wide as tall
        val tall = animatedExportFrame(390.dp, 844.dp, 42.dp, 34.dp, AnimatedFormat.Mp4, 0.5f)
        near(585f / 2f, tall.preview.width, "tall canvas preview width")
        // a short screen keeps some preview; the settings then scroll
        val short = animatedExportFrame(390.dp, 600.dp, 42.dp, 34.dp, AnimatedFormat.Gif, 1f)
        assertTrue(short.preview.height >= ExportSize.PreviewLeast - 1.dp)
        assertTrue(short.settings.height < animatedSettingsHeight(AnimatedFormat.Gif))
        // a button bar at the foot taller than the measured gap: the settings stand on it
        near(844f - 48f - 323f, animatedExportFrame(390.dp, 844.dp, 42.dp, 48.dp, AnimatedFormat.Gif, 1f).settings.y, "on the buttons")
    }

    @Test
    fun aTurnedPhoneKeepsTheSettingsAtTheRight() {
        val f = animatedExportFrame(844.dp, 390.dp, 0.dp, 21.dp, AnimatedFormat.Gif, 1f, turned = true, safeStart = 47.dp, safeEnd = 47.dp)
        near(844f - 47f - 8f - 374f, f.settings.x, "settings at the right")
        near(374f, f.settings.width, "measured width")
        near(75f, f.settings.y, "under the title")
        assertTrue("the preview left of them", f.preview.x + f.preview.width <= f.settings.x)
        near(f.preview.width.value, f.preview.height, "square canvas")
        assertTrue(f.preview.y >= 75.dp - 0.5.dp && f.preview.y + f.preview.height <= 390.dp - 34.dp + 0.5.dp)
    }

    @Test
    fun theHeaderAndButtonsSitAsMeasured() {
        val s = ExportSize
        // title at (24, 64), Cancel (264, 48) 45 x 45, Export (322, 48) 44 x 45 under a sheet top of 42
        assertEquals(64f, 42f + s.TitleTop.value)
        assertEquals(48f, 42f + s.ButtonsTop.value)
        assertEquals(264f, 390f - s.CancelRight.value - s.CancelSide.value)
        assertEquals(322f, 390f - s.ExportRight.value - s.ExportWidth.value)
        assertEquals(117f, 42f + s.PreviewTop.value)
        // a switch's right side at 368, its label at 24 (the settings at 8)
        assertEquals(368f, 8f + s.SettingsWidth.value - s.SwitchRight.value)
        assertEquals(24f, 8f + s.LabelX.value)
        // the frame rate's track from 26 to 364
        assertEquals(26f, 8f + s.SliderInset.value)
        assertEquals(364f, 8f + s.SettingsWidth.value - s.SliderInset.value)
    }

    @Test
    fun thePdfDialogAndTheExportingCardAreMeasured() {
        val s = ExportSize
        // the dialog: 320 x 274 (x 35, y 285), capsules 288 x 48 at x 51, y 376 / 436 / 496
        assertEquals(35f, (390f - s.PdfWidth.value) / 2f)
        assertEquals(51f, 35f + (s.PdfWidth - s.PdfButtonWidth).value / 2f)
        assertEquals(listOf(376f, 436f, 496f), (0..2).map { 285f + (s.PdfButtonsTop + s.PdfButtonPitch * it).value })
        assertEquals(48f, s.PdfButtonHeight.value)
        assertEquals(320f, 285f + s.PdfTitleCentre.value, 2f)
        // the card: 358 x 256 (x 16, y 294), the disc 76 across round 425, Cancel 326 wide from x 32, round 510
        assertEquals(16f, (390f - s.CardWidth.value) / 2f)
        assertEquals(425f, 294f + s.DiscTop.value + s.Disc.value / 2f)
        assertEquals(32f, 16f + (s.CardWidth - s.CancelWidth).value / 2f)
        assertEquals(510f, 294f + s.CancelTop.value + s.CancelHeight.value / 2f, 0.5f)
        assertEquals(334.5f, 294f + s.CardTitleCentre.value, 1f)
        // both centred on the 844-pt screen
        assertEquals(294f, (844f - s.CardHeight.value) / 2f)
        assertEquals(285f, (844f - s.PdfHeight.value) / 2f)
        // the light screen's colours as read
        assertEquals(Color(0xFFF1F1F1), ExportLight.page)
        assertEquals(Color(0xFFE4E4E4), ExportLight.segmentTrack)
        assertEquals(Color(0xFFE9E9E9), ExportLight.sliderTrack)
    }

    @Test
    fun thePreviewPlaysAtTheRateWithinItsMemory() {
        assertEquals(67L, previewFrameMs(15f))
        assertEquals(10_000L, previewFrameMs(0.1f))
        assertEquals(17L, previewFrameMs(60f))
        // no faster than 60 a second, whatever is asked
        assertEquals(17L, previewFrameMs(500f))
        // one frame: as big as the box; many: smaller, all of them within the budget
        assertEquals(1100, previewSide(1100, 1))
        val side = previewSide(1100, 200)
        assertTrue(side < 1100)
        assertTrue(side.toLong() * side * 4 * 200 <= PREVIEW_BYTES)
        assertEquals(1, previewSide(0, 5))
    }
}
