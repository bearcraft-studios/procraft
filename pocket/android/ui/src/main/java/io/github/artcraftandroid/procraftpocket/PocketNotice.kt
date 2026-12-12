package io.github.artcraftandroid.procraftpocket

import io.github.artcraftandroid.procraft.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.artcraftandroid.procraft.core.Leaving
import kotlinx.coroutines.delay

/**
 * A notice of something gone wrong with the open artwork (a save, the graphics), in the core's
 * words, shown over either screen until read; [n] tells one from the next with the same words.
 */
data class Notice(val text: String, val n: Long)

/** The tablet's warnings show 1.5 s; Pocket's are never shorter. */
const val NOTICE_LEAST_MS = 1_500L

/** A notice's time to read, a word: a third of a second (180 words a minute). */
const val NOTICE_MS_A_WORD = 333L

/** How long a notice shows: the time to read it, and never less than the tablet's warnings. */
fun noticeShownMs(text: String): Long = maxOf(NOTICE_LEAST_MS, text.split(' ').count { it.isNotBlank() } * NOTICE_MS_A_WORD)

/**
 * One look at the open artwork, every few seconds while it is open: why its autosave failed
 * ([saveFailure], told once a run of failures by [saves]) and what the graphics couldn't do
 * ([failure]: a smudge or crop there was no memory for, the device lost, layers that couldn't be
 * read), each as the core words it. What to tell, in that order.
 */
fun failuresToTell(saveFailure: String?, failure: String?, saves: SaveFailures): List<String> =
    listOfNotNull(saveFailure?.let { saves.after(it) }, failure)

/** The tablet's choices when an artwork being left couldn't be saved. */
val STAY get() = tr("Stay")
val LEAVE_WITHOUT_SAVING get() = tr("Leave Without Saving")

/**
 * What leaving the canvas does once its save to leave came to an outcome (the core's rule, as
 * the tablet's): saved whole, it goes; not saved (the storage full, say), it stays open, kept saved
 * again, and asks; its graphics stopped, it goes as last saved and says so.
 */
sealed interface LeaveNext {
    /** Saved: the canvas goes. */
    data object Go : LeaveNext

    /** Not saved: the canvas stays, [alert] asking Stay or Leave Without Saving. */
    data class Ask(val alert: AlertShown) : LeaveNext

    /** The graphics stopped: the canvas goes as last saved, telling [words]. */
    data class GoTelling(val words: String) : LeaveNext
}

/** What follows [outcome]; [leaveUnsaved] leaves without saving, if that is chosen. */
fun leaveNext(outcome: Leaving, leaveUnsaved: () -> Unit): LeaveNext = when (outcome) {
    is Leaving.Left -> LeaveNext.Go
    is Leaving.Stays -> LeaveNext.Ask(leaveUnsavedAlert(outcome.title, outcome.message, leaveUnsaved))
    is Leaving.Lost -> LeaveNext.GoTelling(outcome.message)
}

/**
 * The alert an artwork that couldn't be saved asks as it is left, in the core's words: Stay, the
 * default, in Cancel's place (a tap beside the alert, or Back, stays too), or Leave Without Saving
 * (red: what wasn't saved is lost, its last save stays as it was).
 */
fun leaveUnsavedAlert(title: String, message: String, leave: () -> Unit) =
    AlertShown(title, message, LEAVE_WITHOUT_SAVING, other = STAY, onAct = leave)

/** The notice, at the top over either screen in the message bar's colours, wrapped as long as it is; a tap puts it away. */
@Composable
internal fun NoticeCard(vm: PocketViewModel) {
    val n = vm.notice ?: return
    LaunchedEffect(n) {
        delay(noticeShownMs(n.text))
        vm.noticeGone(n)
    }
    val c = LocalPocketColors.current
    val top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = top + 6.dp), contentAlignment = Alignment.TopCenter) {
        Text(
            n.text,
            Modifier.clip(SmoothCornerShape(19.7.dp)).background(c.message).pointerInput(n) { detectTapGestures { vm.noticeGone(n) } }
                .padding(horizontal = 18.dp, vertical = 10.dp),
            color = c.messageText, fontSize = 15.sp, lineHeight = 20.sp, textAlign = TextAlign.Center,
        )
    }
}
