package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The 12-11 studio, Colours sheet and Gradient Map readings left over from round 31, each held to what it replaced. */
class PocketMeasured32Test {
    private val dir = "src/main/java/io/github/artcraftandroid/procraftpocket"
    private fun argb(v: Long) = v.toInt()

    @Test
    fun theDarkStudioIsThePhonesOwn() {
        val d = StudioDark
        // page #1F1F1F (was the sheet's #383838), side bar #272727, the line under the pad #303030
        assertEquals(argb(0xFF1F1F1F), d.page.toArgb())
        assertEquals(argb(0xFF272727), d.sidebar.toArgb())
        assertEquals(argb(0xFF303030), d.divider.toArgb())
        // icons #A9A9A9 and titles #AAAAAA (were #C7C7C7), a slider's name #C0C0C0 and value white (were #A8A8A8)
        assertEquals(argb(0xFFA9A9A9), d.icon.toArgb())
        assertEquals(argb(0xFFAAAAAA), d.title.toArgb())
        assertEquals(argb(0xFFC0C0C0), d.name.toArgb())
        assertEquals(argb(0xFFFEFEFE), d.value.toArgb())
        // "Link tip sizes" dim #7F807F; the track #171717, darker than the page (was #414141)
        assertEquals(argb(0xFF7F807F), d.switchName.toArgb())
        assertEquals(argb(0xFF171717), d.track.toArgb())
        assertTrue((d.track.toArgb() and 0xFF) < (d.page.toArgb() and 0xFF))
        // none of them the general dark sheet's any more
        assertTrue(listOf(d.page, d.icon, d.title, d.name).none { it == PocketDark.sheet || it == PocketDark.glyph || it == PocketDark.rowText })
    }

    @Test
    fun theLightStudioIsAsMeasured() {
        val l = StudioLight
        assertEquals(argb(0xFFF2F2F2), l.page.toArgb())
        assertEquals(argb(0xFFEAEAEA), l.sidebar.toArgb())
        assertEquals(argb(0xFFD5D5D5), l.divider.toArgb())
        for (c in listOf(l.icon, l.title, l.name, l.value)) assertEquals(argb(0xFF000000), c.toArgb())
        assertEquals(PocketLight.rowText, l.switchName)
        // the track, tick and kinds as they were
        assertEquals(argb(0xFFD8D8D8), l.track.toArgb())
        assertEquals(argb(0xFFDFDFDF), l.tick.toArgb())
        assertEquals(argb(0xFFE4E4E4), l.kindsTrack.toArgb())
        // the line 1 pt under the pages' top (379)
        assertEquals(PocketSize.StudioPaneTop.value + 0.7f, StudioDividerTop.value, 0.001f)
    }

    @Test
    fun theStudioDrawsWithItsOwnColours() {
        val brushes = File("$dir/PocketBrushes.kt").readText()
        assertTrue(brushes.contains("BoxWithConstraints(Modifier.fillMaxSize().background(s.page)"))
        assertTrue(brushes.contains("Box(Modifier.width(PocketSize.StudioPaneX).fillMaxHeight().background(s.sidebar))"))
        assertTrue(brushes.contains("Box(Modifier.offset(PocketSize.StudioPaneX, StudioDividerTop).width(maxWidth - PocketSize.StudioPaneX).height(1.dp).background(s.divider))"))
        assertTrue(brushes.contains("tint = if (i == page) c.onAccent else s.icon"))
        assertTrue(brushes.contains("color = s.title, fontSize = 20.sp, fontWeight = FontWeight.Bold"))
        assertTrue(brushes.contains("Text(row.label, Modifier.weight(1f), color = studioColors().switchName, fontSize = 15.sp)"))
        assertFalse(brushes.contains("BoxWithConstraints(Modifier.fillMaxSize().background(c.sheet)"))
        val rows = File("$dir/PocketStudioRows.kt").readText()
        assertTrue(rows.contains("color = s.name, fontSize = 16.sp"))
        assertTrue(rows.contains("color = s.value, fontSize = 16.sp"))
        assertFalse(rows.contains("color = c.rowText, fontSize = 16.sp"))
    }

    @Test
    fun theDarkColoursSheetIsThePhones252525() {
        assertEquals(argb(0xFF252525), PocketDark.coloursSheet.toArgb())
        // held to the phone's value now, not the tablet's popover fill (#383838)
        assertEquals(0xFF252525, DarkFromPhone["coloursSheet"])
        assertFalse(DarkFromTablet.containsKey("coloursSheet"))
        assertEquals(argb(0xFF383838), PocketDark.sheet.toArgb())
        // the light one as it was
        assertEquals(argb(0xFFF6F6F6), PocketLight.coloursSheet.toArgb())
    }

    @Test
    fun gradientAddPutsTheNewGradientFirst() {
        val adjust = File("$dir/PocketAdjust.kt").readText()
        assertTrue(adjust.contains("val i = vm.gradients.addFirst()\n                        session.adjustmentGradient(i)"))
        assertFalse(adjust.contains("addAfter("))
        // the tablet's Add still goes after the chosen one
        val tablet = File("../../../android/app/src/main/java/io/github/artcraftandroid/procraft/canvas/CanvasViewModel.kt").readText()
        assertTrue(tablet.contains("gradientLibrary.addAfter(gradientIndex.toUInt())"))
        assertFalse(tablet.contains("addFirst()"))
    }
}
