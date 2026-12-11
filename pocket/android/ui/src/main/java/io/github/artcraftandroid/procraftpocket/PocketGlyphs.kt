package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * ProCraft Pocket's own glyphs (docs/icons/STYLE_GUIDE.md), drawn by tools/icons/draw_icons.py (its
 * masters in pocket/assets/icons/): each in its frame, filled, its knockouts cut out (even-odd).
 * Made by that script: draw again rather than edit here.
 */
object PocketGlyphs {
    /** The cluster's Erase: a block eraser on a slope, its tip worn flat (ink 26.7 x 22.7). */
    val Erase by lazy { glyph("erase", 44f, "M28.75 10.81L28.43 10.69L27.98 10.66L27.65 10.74L27.22 11L15.45 21.42L15.32 21.61L15.33 21.85L15.41 21.99L22.54 30.05L22.74 30.17L22.9 30.18L23.11 30.08L34.89 19.66L35.1 19.42L35.3 19.02L35.35 18.69L35.33 18.42L35.19 18L35.03 17.77L29.15 11.12ZM8.95 27.2L8.77 27.49L8.65 28L8.71 28.44L8.85 28.75L12.77 33.2L12.9 33.3L13.07 33.34L19.35 33.33L19.54 33.24L21.3 31.68L21.42 31.48L21.43 31.33L21.33 31.11L14.2 23.05L14 22.93L13.77 22.94L13.63 23.02Z") }

    private fun glyph(name: String, frame: Float, d: String): ImageVector =
        ImageVector.Builder(name = name, defaultWidth = frame.dp, defaultHeight = frame.dp, viewportWidth = frame, viewportHeight = frame)
            .addPath(pathData = addPathNodes(d), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.White))
            .build()
}
