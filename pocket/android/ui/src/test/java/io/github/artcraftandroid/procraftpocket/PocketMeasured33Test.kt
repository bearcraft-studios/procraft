package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What the second 12-11 S25 check (a 525 x 1138 phone with a bar of buttons) showed wrong, each held to what it replaced. */
class PocketMeasured33Test {
    private val dir = "src/main/java/io/github/artcraftandroid/procraftpocket"

    /** "Flip horizontally" on the S25: 89.3 of letters at 15 and 8.5 of letter spacing (17 × 0.5) that doesn't shrink with them. */
    private val flipHorizontally: (Float) -> Dp = { size -> (89.3f * size / 15f + 8.5f).dp }

    @Test
    fun quickMenuWordsFitWithTheirLetterSpacing() {
        // measured without the spacing the words read 89.3, so they kept 15 and were drawn 97.8 wide in the 100 capsule
        assertEquals(15f, quickLabelSize(89.3.dp), 0f)
        assertEquals(97.8f, flipHorizontally(15f).value, 0.01f)
        // one ratio from the full width still leaves them over 90, the spacing not shrinking
        val once = quickLabelSize(97.8.dp)
        assertTrue(flipHorizontally(once).value > QuickMenuSize.LabelWidth.value + 0.5f)
        // found in steps: inside 90, and not smaller than it needs to be
        val size = quickLabelSize(flipHorizontally)
        val wide = flipHorizontally(size).value
        println("Flip horizontally: size %.3f, %.2f wide (was 15, 97.8)".format(size, wide))
        assertTrue(wide <= QuickMenuSize.LabelWidth.value)
        assertTrue(wide >= QuickMenuSize.LabelWidth.value - 0.5f)
        // short words keep 15, read once
        var reads = 0
        assertEquals(15f, quickLabelSize { reads++; 60.dp }, 0f)
        assertEquals(1, reads)
        // longer words fit too, in a few reads
        for (letters in listOf(100f, 130f, 180f)) {
            reads = 0
            val wideAt: (Float) -> Dp = { s -> (letters * s / 15f + 10f).dp }
            val sized = quickLabelSize { s -> reads++; wideAt(s) }
            val w = wideAt(sized).value
            println("$letters + 10 at 15: size %.3f, %.2f wide, $reads reads".format(sized, w))
            // (under 57% of 15 inside 90, words may run to 98 instead, as the phone's longest do)
            val width = if (letters < 180f) QuickMenuSize.LabelWidth.value else QuickMenuSize.LabelMostWidth.value
            assertTrue("$letters: $w", w <= width && w >= width - 0.5f)
            assertTrue("$letters: $reads reads", reads <= if (letters < 180f) 4 else 8)
        }
        // measured in the style drawn: its letter spacing kept, at the size asked
        val style = quickLabelStyle(TextStyle(fontSize = 16.sp, letterSpacing = 0.5.sp), 13.5f)
        assertEquals(0.5.sp, style.letterSpacing)
        assertEquals(13.5.sp, style.fontSize)
        val quick = File("$dir/PocketQuickMenu.kt").readText()
        assertTrue(quick.contains("val base = LocalTextStyle.current"))
        assertTrue(quick.contains("measurer.measure(label, quickLabelStyle(base, f))"))
    }

    @Test
    fun theGradientCardStandsOverTheKeyboardOverABarOfButtons() {
        // the S25: 1138 tall, a 48 bar of buttons, the keyboard's inset 456.7 from the window's foot
        val window = 1138f
        val bar = 48f
        val ime = 456.7f
        val room = (window - bar).dp
        val keysTop = window - ime
        // the inset counted from the room's foot put the card's foot 70.6 over the keys (72.9 read), not 22.6
        val before = gradientCardTop(900.dp, room, ime.dp) + AdjustSize.LibraryHeight
        assertEquals(70.6f, keysTop - before.value, 0.1f)
        val after = gradientCardTop(900.dp, room, keysOverFoot(ime.dp, bar.dp)) + AdjustSize.LibraryHeight
        assertEquals(AdjustSize.OverKeyboard.value, keysTop - after.value, 0.01f)
        // gesture navigation (no bar) as before; no keyboard, the card at rest
        assertEquals(300f, keysOverFoot(300.dp, 0.dp).value, 0f)
        assertEquals(0f, keysOverFoot(0.dp, bar.dp).value, 0f)
        assertEquals(900f, gradientCardTop(900.dp, room, keysOverFoot(0.dp, bar.dp)).value, 0f)
        assertTrue(File("$dir/PocketAdjust.kt").readText().contains("val keyboard = keysOverFoot(with(density) { WindowInsets.ime.getBottom(density).toDp() }, footButtons())"))
    }

    @Test
    fun backClosesWhatIsInnermostFirst() {
        // a stop's colours: Back closed all of Gradient Map; now the popover, as a tap beside it does
        val adjust = File("$dir/PocketAdjust.kt").readText()
        val stop = adjust.substringAfter("private fun StopColours(").substringBefore("val shape = SmoothCornerShape(s.PopCorner)")
        assertTrue(stop.contains("androidx.activity.compose.BackHandler { onClose() }"))
        // the Drawing Guide: a handle's popover, then the keypad, then the editor
        assertEquals(GuideBack.Popover, guideBack(popover = true, keypad = true))
        assertEquals(GuideBack.Popover, guideBack(popover = true, keypad = false))
        assertEquals(GuideBack.Keypad, guideBack(popover = false, keypad = true))
        assertEquals(GuideBack.Editor, guideBack(popover = false, keypad = false))
        val vm = File("$dir/PocketViewModel.kt").readText()
        assertTrue(vm.contains("guideEditing -> when (guideBack(guideNode != null, guideKeypad)) {"))
    }

    @Test
    fun theOnionSheetsResetIsNotCutOff() {
        // "Reset" read "Rese" and half a t: the measured 42 is its least width now, the word's own when wider
        val anim = File("$dir/PocketAnimation.kt").readText()
        assertTrue(anim.contains("Modifier.offset(o.ResetX, o.ResetTop).height(o.ResetHeight).widthIn(min = o.ResetWidth)"))
        assertEquals(42f, OnionSize.ResetWidth.value, 0f)
    }

    @Test
    fun aCardsTitleRowDragsItAsItsGrabberDoes() {
        // Animation Settings at full height could be dragged down only by its 15-tall grabber strip
        val card = File("$dir/PocketToolCard.kt").readText()
        assertTrue(card.contains("Box(Modifier.offset(y = CardSize.HeadTop).fillMaxWidth().height(CardSize.HeadButton).cardGrab(onTall), content = header)"))
    }
}
