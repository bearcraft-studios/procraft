package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.artcraftandroid.procraft.canvas.Yuv
import io.github.artcraftandroid.procraft.core.GalleryArtwork
import io.github.artcraftandroid.procraft.core.GalleryEntry
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The phone's gallery stacks, open stack screen and dark cards (pocket-capture-9, 12-10), and the time-lapse's colour tags. */
class PocketMeasured25Test {
    private fun hex(c: Color) = "%08X".format(c.toArgb())

    @Test
    fun capture9sCornersAreTheEasedShapeOfTenPointsNotACircle() {
        // d05 (dark, no shadow over the corner's outline): the rim's outer edge, area-weighted per
        // pixel row, pt down from the card's top side and pt in from its left one (3 px a point)
        val measured = listOf(
            3.17f to 2.71f, 4.17f to 1.86f, 5.17f to 1.22f, 6.17f to 0.78f, 7.17f to 0.53f, 8.17f to 0.31f,
            9.17f to 0.20f, 10.17f to 0.14f, 11.17f to 0.09f, 12.17f to 0.06f, 13.17f to 0.04f, 15.17f to 0f,
        )
        val r = GalleryThumb.Corner.value
        var eased = 0f
        var circle = 0f
        for ((y, inset) in measured) {
            eased = maxOf(eased, abs(smoothCornerInset(r, y) - inset))
            val round = if (y >= r) 0f else r - sqrt(r * r - (r - y) * (r - y))
            circle = maxOf(circle, abs(round - inset))
        }
        println("capture-9 corner: eased off by $eased pt at most, a 10-pt circle by $circle")
        assertTrue("eased corner off by $eased", eased <= 0.08f)
        assertTrue("a circle fits as well ($circle)", circle >= 2 * eased)
    }

    @Test
    fun aStackFansItsSecondCardClockwiseAndItsThirdTheOtherWayAndDrawsNoMore() {
        assertEquals(3, StackFan.CARDS)
        assertEquals(0f, StackFan.turn(0), 0f)
        // the rims' fits: light 8.53 / 8.77 / 8.93 clockwise, 8.58 / 8.80 / 8.60 counter-clockwise; dark 8.74-8.96
        for (fit in listOf(8.74f, 8.86f)) assertEquals(fit, StackFan.turn(1), 0.3f)
        for (fit in listOf(8.66f, 8.77f)) assertEquals(-fit, StackFan.turn(2), 0.3f)
        assertEquals(-StackFan.turn(1), StackFan.turn(2), 0f)
    }

    @Test
    fun aStacksLabelsAndAnEmptiedStackAsTheGalleryShowsThem() {
        // "Stack" bold #353535 (dark #A8A8A8), "3 artworks" #656665 both
        assertEquals("FF353535", hex(PocketLight.galleryName))
        assertEquals("FF656665", hex(PocketLight.gallerySize))
        assertEquals("FFA8A8A8", hex(PocketDark.galleryName))
        assertEquals("FF656665", hex(PocketDark.gallerySize))
        assertEquals("FFEFEFEF", hex(PocketDark.galleryTitle))
        assertEquals("0 artworks", stackCount(0))
        assertEquals("3 artworks", stackCount(3))
        // an emptied stack stays a stack, holding none
        val items = galleryItems(listOf(GalleryEntry.Stack("/g/s", "Stack", emptyList()), GalleryEntry.Artwork(artwork("/g/1"))))
        assertTrue(items[0].isStack)
        assertTrue(items[0].artworks.isEmpty())
        assertFalse(items[1].isStack)
    }

    @Test
    fun theDarkCardsRimAndShadowAsMeasured() {
        assertEquals("FF424242", hex(GalleryThumb.RimDark))
        assertEquals("FFBDBDBD", hex(GalleryThumb.RimLight))
        // d05 under the middle of a 108 card on #212121, a pixel row at a time from the rim's foot
        val under = intArrayOf(
            0x17, 0x17, 0x17, 0x18, 0x18, 0x18, 0x19, 0x19, 0x19, 0x19, 0x1A, 0x1B, 0x1B,
            0x1C, 0x1C, 0x1C, 0x1D, 0x1D, 0x1E, 0x1F, 0x1F, 0x1F, 0x1F, 0x20, 0x20, 0x21,
        )
        // and beside it at mid height, from the rim outward; none above
        val beside = intArrayOf(0x1E, 0x1F, 0x1F, 0x1F, 0x20, 0x21, 0x21)
        val t = GalleryThumb
        val s = t.ShadowSigma.value.toDouble()
        val inset = t.ShadowInset.value.toDouble()
        val drop = t.ShadowDrop.value.toDouble()
        fun phi(x: Double) = 0.5 * (1 + erf(x / sqrt(2.0)))
        fun level(cover: Double) = 33.0 * (1 - t.SHADOW_ALPHA_DARK * cover)
        var worst = 0.0
        for ((k, v) in under.withIndex()) {
            val d = (k + 0.5) / 3
            worst = maxOf(worst, abs(level(phi((drop - inset - d) / s)) - v))
        }
        for ((k, v) in beside.withIndex()) {
            val d = (k + 0.5) / 3
            worst = maxOf(worst, abs(level(phi(-(inset + d) / s)) - v))
        }
        println("dark card shadow: off by $worst levels at most")
        assertTrue("dark shadow off by $worst levels", worst <= 1.5)
        // above: the shape's top 11 pt under the card's, nothing a level deep reaches it
        assertTrue(level(phi(-(inset + drop) / s)) > 32.5)
    }

    @Test
    fun theOpenStacksChevronAndTitleStandWhereThePhonesDo() {
        val s = StackScreen
        // the wordmark's box at x 31.5, its top 29 under the safe area (the phone's 47-pt bar: 76)
        val x = PocketSize.GalleryTitleX.value
        val buttonLeft = x + s.BackX.value
        val buttonTop = 47f + PocketSize.GalleryTitleTop.value + s.BackY.value
        assertEquals(16f, buttonLeft, 0.01f)
        assertEquals(74f, buttonTop, 0.01f)
        assertEquals(40f, s.BackWidth.value, 0f)
        assertEquals(41f, s.BackHeight.value, 0f)
        val half = s.Stroke.value / 2
        // the ink: x 30.0-42.0, y 85.0-104.3, its tip's middle at y 94.7
        assertEquals(30f, buttonLeft + s.TipX.value - half, 0.05f)
        assertEquals(42f, buttonLeft + s.ArmX.value + half, 0.05f)
        assertEquals(85f, buttonTop + s.ArmTop.value - half, 0.05f)
        assertEquals(104.3f, buttonTop + s.ArmBottom.value + half, 0.05f)
        assertEquals(94.7f, buttonTop + s.TipY.value, 0.05f)
        assertEquals(2.8f, s.Stroke.value, 0f)
        assertEquals("FF3C3C3C", hex(s.ChevronLight))
        // the name's button from x 56 (its "S" inked from 57)
        assertEquals(56f, x + s.NameX.value, 0.01f)
        // caps a little taller than the wordmark's 25 (an "S" 26.7 with its overshoots)
        assertTrue(s.NameSize.value in 34f..37f)
        assertEquals(1f, s.GridLower.value, 0f)
    }

    /** The phone's portrait grid: cells 177 at x 16 / 197, rows 115 / 296; square cards 108 at x 51 / 232, 30 under a cell's top. */
    private val cells = mapOf(
        "a" to Rect(16f, 115f, 193f, 292f), "b" to Rect(197f, 115f, 374f, 292f),
        "c" to Rect(16f, 296f, 193f, 473f), "d" to Rect(197f, 296f, 374f, 473f),
    )
    private val thumbs = cells.mapValues { (_, r) -> Rect(r.left + 35f, r.top + 30f, r.left + 143f, r.top + 138f) }

    private fun moved(order: List<String>, dir: String, to: Int) = (order - dir).toMutableList().apply { add(to, dir) }

    @Test
    fun aDropStacksOnlyOnceTintedElseReordersAndBetweenCellsItGoesInTheGap() {
        val shown = listOf("a", "b", "c", "d")
        val onB = Offset(300f, 200f)
        // held over b till it tinted: stacked with it
        assertEquals(GalleryDrop.Onto("b"), galleryDrop("d", onB, shown, cells, thumbs, tinted = "b", inStack = false, slack = 2f))
        // a quick drop (not tinted yet): before b
        assertEquals(GalleryDrop.Move(1), galleryDrop("d", onB, shown, cells, thumbs, tinted = null, inStack = false, slack = 2f))
        // within a stack nothing stacks, tinted or not
        assertEquals(GalleryDrop.Move(1), galleryDrop("d", onB, shown, cells, thumbs, tinted = "b", inStack = true, slack = 2f))
        // the capture: T1 (last) dropped in the gap between the first two cells, the finger at (195, 200): T4, T1, T3, T2
        val order = listOf("T4", "T3", "T2", "T1")
        val named = mapOf("a" to "T4", "b" to "T3", "c" to "T2", "d" to "T1")
        val drop = galleryDrop("T1", Offset(195f, 200f), order, cells.mapKeys { named.getValue(it.key) }, thumbs.mapKeys { named.getValue(it.key) }, null, false, 2f)
        assertEquals(GalleryDrop.Move(1), drop)
        assertEquals(listOf("T4", "T1", "T3", "T2"), moved(order, "T1", (drop as GalleryDrop.Move).to))
        // in a cell's margin beside its card (x 30): before that cell, untinted
        assertEquals(GalleryDrop.Move(0), galleryDrop("d", Offset(30f, 200f), shown, cells, thumbs, tinted = null, inStack = false, slack = 2f))
        // on its own cell, or nowhere: it stays
        assertEquals(GalleryDrop.Stay, galleryDrop("d", Offset(300f, 400f), shown, cells, thumbs, null, false, 2f))
        assertEquals(GalleryDrop.Stay, galleryDrop("d", Offset(200f, 700f), shown, cells, thumbs, null, false, 2f))
    }

    @Test
    fun anArtworkCarriedIntoAStackThatSprangOpenGoesWhereItIsDropped() {
        // the stack's two artworks shown; the one carried in from the gallery isn't among them
        val inside = listOf("a", "b")
        val two = cells.filterKeys { it in inside }
        val cards = thumbs.filterKeys { it in inside }
        // over cell 1 it goes first, over cell 2 second; anywhere else, last
        assertEquals(GalleryDrop.Move(0), galleryDrop("x", Offset(100f, 200f), inside, two, cards, null, true, 2f))
        assertEquals(GalleryDrop.Move(1), galleryDrop("x", Offset(280f, 200f), inside, two, cards, null, true, 2f))
        assertEquals(GalleryDrop.Move(2), galleryDrop("x", Offset(200f, 600f), inside, two, cards, null, true, 2f))
        // an emptied stack takes it too
        assertEquals(GalleryDrop.Move(0), galleryDrop("x", Offset(200f, 600f), emptyList(), emptyMap(), emptyMap(), null, true, 2f))
    }

    @Test
    fun hoveringTintsAfterTheQuickDropsTimeAndASpringOpensAStackWithinASecondAndAHalf() {
        val p = GalleryPress
        // a 0.5-s drop reorders (no tint yet); 1.5 s over an artwork stacked
        assertTrue(p.TINT_MS in 501L..1000L)
        // the stack sprang open ~0.5 s after its tint, 1 to 1.5 s in
        assertTrue(p.SPRING_MS in 1000L..1500L)
        assertTrue(p.SPRING_MS - p.TINT_MS in 300L..800L)
        // the dragged copy ~85% opaque
        assertEquals(0.85f, p.DRAGGED_ALPHA, 0.02f)
    }

    @Test
    fun selectWithinAStackLeavesOutStackGreysItsToolsAndStaysOnOnceEmptied() {
        // the stack's last artworks deleted: Select stays on (the gallery's own ends)
        assertEquals(true to emptySet<String>(), selectionAfterChange(true, setOf("a", "b"), 2, emptyList(), inStack = true))
        assertEquals(false to emptySet<String>(), selectionAfterChange(true, setOf("a", "b"), 2, emptyList(), inStack = false))
        // nothing picked: the tools #A9A9A9 on the light toolbar (its glyphs black otherwise)
        assertEquals("FFA9A9A9", hex(galleryToolTint(PocketLight, greyed = true)))
        assertEquals("FF000000", hex(galleryToolTint(PocketLight, greyed = false)))
        assertEquals(hex(PocketDark.glyphDim), hex(galleryToolTint(PocketDark, greyed = true)))
    }

    @Test
    fun theDeletingCardStandsWhereThePhonesDid() {
        val s = DeletingSize
        // k12a: the card x 14.3-375.7, y 315-529 on the 390 × 844 screen (centred), corners ~35
        assertEquals(14.3f, (390f - s.Width.value) / 2, 0.3f)
        assertEquals(315f, (844f - s.Height.value) / 2, 0.3f)
        assertEquals(35f, s.Corner.value, 0f)
        // the bin 22.3 at y 344.3: its middle on the title line's
        assertEquals(344.3f + 22.3f / 2, 315f + s.TitleCentre.value, 0.3f)
        // the blue disc 76.7 across, its middle at (195, 468)
        assertEquals(468f, 315f + s.DiscTop.value + s.Disc.value / 2, 0.3f)
        assertEquals(195f, 14.5f + s.Width.value / 2, 0.3f)
        assertEquals("FF0E8EFE", hex(s.Blue))
        assertEquals("FF222222", hex(s.InkLight))
        // seen 0.4 s after Delete: it shows at least that long
        assertTrue(Deleting.SHOWN_MS >= 400L)
    }

    @Test
    fun theTimeLapsesColoursAreBt709sAndComeBackThroughItsMatrix() {
        // each row of U and V sums to nothing (greys stay grey), Y's to 220 (white at 235)
        for (bt709 in listOf(false, true)) {
            val k = Yuv.toYuv(bt709)
            assertEquals(0, k[3] + k[4] + k[5])
            assertEquals(0, k[6] + k[7] + k[8])
            assertEquals(235, ((k[0] + k[1] + k[2]) * 255 + 128 shr 8) + 16)
        }
        // a 2 × 2 frame of each colour written as BT.709 reads back through BT.709's matrix (not BT.601's)
        var worst709 = 0
        var worst601 = 0
        for (c in listOf(0xFFC83214.toInt(), 0xFF1E90FF.toInt(), 0xFF00FF00.toInt(), 0xFF808080.toInt(), 0xFFFFFFFF.toInt())) {
            val buffer = ByteBuffer.allocate(6)
            val p = Yuv.planesIn(buffer, Yuv.PLANAR, 2, 2, 2, 2)!!
            Yuv.write(IntArray(4) { c }, 2, 2, p, bt709 = true)
            val (y, u, v) = Triple(buffer.get(0).toInt() and 255, buffer.get(4).toInt() and 255, buffer.get(5).toInt() and 255)
            fun apart(argb: Int) = (0..2).maxOf { i -> abs(((argb shr (i * 8)) and 255) - ((c shr (i * 8)) and 255)) }
            worst709 = maxOf(worst709, apart(Yuv.Matrix(bt709 = true, full = false).argb(y, u, v)))
            worst601 = maxOf(worst601, apart(Yuv.Matrix(bt709 = false, full = false).argb(y, u, v)))
        }
        println("BT.709 frame read back: off by $worst709 through BT.709's matrix, $worst601 through BT.601's")
        assertTrue("off by $worst709", worst709 <= 3)
        assertTrue(worst601 >= 10)
    }

    private fun artwork(dir: String) = GalleryArtwork(dir, dir, 2048u, 2048u, 1L, 0u)

    /** erf, to 1.5e-7 (Abramowitz and Stegun 7.1.26). */
    private fun erf(x: Double): Double {
        val t = 1.0 / (1.0 + 0.3275911 * abs(x))
        val y = 1.0 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * exp(-x * x)
        return if (x >= 0) y else -y
    }
}
