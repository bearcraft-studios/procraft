package io.github.artcraftandroid.procraftpocket

import android.app.Presentation
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.util.Log
import android.view.Display
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.artcraftandroid.procraft.canvas.NativeWindows
import io.github.artcraftandroid.procraft.core.CanvasSession

/** The brush cursor where it shows: its centre (window pixels) and the stamp's radius there. */
data class BrushCursorAt(val x: Float, val y: Float, val radius: Float)

/** Under this radius (window pixels) the outline would hide under its own line: none shows. */
const val CURSOR_LEAST_RADIUS = 2f

/**
 * Where the brush cursor shows for a finger at (x, y) whose stroke lays a stamp [radius] across
 * (none: no stroke under way, as while the canvas is moved): nowhere while Brush cursor is off.
 */
fun brushCursorAt(on: Boolean, x: Float, y: Float, radius: Float?): BrushCursorAt? =
    if (!on || radius == null || !radius.isFinite() || radius < CURSOR_LEAST_RADIUS) null else BrushCursorAt(x, y, radius)

/** The cursor's line and the light edge just outside it, so it reads on any colour. */
object BrushCursorLine {
    val Width = 1.dp
    val Edge = 1.dp
    val Ink = Color.Black
    val EdgeInk = Color.White
}

/** The brush's outline under the finger while it paints, a thin dark line with a light edge outside it. */
@Composable
fun BrushCursorRing(at: BrushCursorAt) {
    Canvas(Modifier.fillMaxSize()) {
        val l = BrushCursorLine
        val w = l.Width.toPx()
        val e = l.Edge.toPx()
        val centre = Offset(at.x, at.y)
        drawCircle(l.EdgeInk, at.radius + (w + e) / 2f, centre, style = Stroke(e))
        drawCircle(l.Ink, at.radius, centre, style = Stroke(w))
    }
}

/** The display Project canvas shows on: the first one meant for presenting, if any is connected. */
fun projectionDisplay(displays: DisplayManager): Display? = displays.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).firstOrNull()

/**
 * Project canvas: while it is on and a second display is connected, [session]'s artwork alone
 * (no interface), fitted and centred on black, on that display; it comes and goes with the display.
 */
@Composable
fun ProjectCanvas(on: Boolean, session: CanvasSession) {
    val context = LocalContext.current
    val displays = remember { context.getSystemService(DisplayManager::class.java) }
    // a display connected or let go: looked for again
    var connected by remember { mutableIntStateOf(0) }
    DisposableEffect(displays) {
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) { connected++ }
            override fun onDisplayRemoved(displayId: Int) { connected++ }
            override fun onDisplayChanged(displayId: Int) = Unit
        }
        displays?.registerDisplayListener(listener, null)
        onDispose { displays?.unregisterDisplayListener(listener) }
    }
    DisposableEffect(on, session, connected) {
        val display = if (on) displays?.let(::projectionDisplay) else null
        val shown = display?.let { d ->
            runCatching { ProjectionScreen(context, d, session).also { it.show() } }
                .onFailure { Log.e("ProCraftPocket", "showing the canvas on the second display", it) }
                .getOrNull()
        }
        onDispose {
            shown?.let { runCatching { it.dismiss() } }
            runCatching { session.detachProjection() }
        }
    }
}

/** The second display's one full-screen surface the session draws the artwork into. */
private class ProjectionScreen(context: Context, display: Display, private val session: CanvasSession) : Presentation(context, display) {
    private var attached = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window?.setBackgroundDrawable(ColorDrawable(android.graphics.Color.BLACK))
        val view = SurfaceView(context)
        view.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) = Unit

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                if (attached) {
                    session.resizeProjection(width.toUInt(), height.toUInt())
                    return
                }
                val id = NativeWindows.acquire(holder.surface)
                if (id == 0L) return
                attached = runCatching { session.attachProjection(id.toULong(), width.toUInt(), height.toUInt()) }
                    .onFailure { Log.e("ProCraftPocket", "attaching the second display", it) }.isSuccess
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                // returns once its thread has stopped drawing into the surface
                if (attached) session.detachProjection()
                attached = false
            }
        })
        setContentView(view)
    }
}
