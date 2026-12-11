package io.github.artcraftandroid.procraftpocket

import android.graphics.BlurMaskFilter
import android.os.Build
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A gallery thumbnail's card, as measured round the 108-pt box's thumbnails (pocket-capture-7 b06,
 * capture-9's light and dark galleries): corners eased as the phone's boxes are, an arc of 10 pt
 * (the outline within 0.1 pt; a plain circle misses by twice that, dark or light); a 1-pt rim inside
 * its edge, #BDBDBD (dark #424242); and a shadow only under it and faintly beside it, none above: the
 * card's shape 4 pt in from each side, 7 pt lower, blurred with a sigma of 4 pt, black at 0.172 (dark
 * 0.42; the grey round it within one level). All but the rim grow with the grid's box ([galleryGrid]).
 */
object GalleryThumb {
    val Corner = 10.dp
    val Rim = 1.dp
    val RimLight = Color(0xFFBDBDBD)
    val RimDark = Color(0xFF424242)
    val ShadowInset = 4.dp
    val ShadowDrop = 7.dp
    val ShadowSigma = 4.dp
    const val SHADOW_ALPHA = 0.172f
    /** The dark gallery's: the same shape, deeper (#171717 under the rim on #212121). */
    const val SHADOW_ALPHA_DARK = 0.42f
    /** A lifted thumbnail's large soft shadow. */
    val Lifted = 22.dp

    /** How much larger than measured a [box]-tall grid's cards are. */
    fun scale(box: Dp): Float = box / PocketSize.GalleryThumbBox

    /** The card's corner on a [box]-tall grid. */
    fun corner(box: Dp): Dp = Corner * scale(box)
}

/** The radius a [BlurMaskFilter] takes to blur with a Gaussian of [sigma] px (it blurs with sigma = 0.57735 radius + 0.5). */
fun blurRadiusFor(sigma: Float): Float = ((sigma - 0.5f) / 0.57735f).coerceAtLeast(0.01f)

/**
 * A gallery thumbnail's card ([GalleryThumb]) on a [box]-tall grid: the shadow under it (the large
 * soft one while [lifted]), then what follows clipped to its corners, its rim drawn over it.
 */
fun Modifier.thumbCard(box: Dp, light: Boolean, lifted: Boolean = false): Modifier {
    val t = GalleryThumb
    val k = t.scale(box)
    val shape = SmoothCornerShape(t.corner(box))
    val under = when {
        lifted -> shadow(t.Lifted, shape)
        // a framework blur on a hardware canvas needs Android 9
        Build.VERSION.SDK_INT < Build.VERSION_CODES.P -> shadow(4.dp, shape)
        else -> drawWithCache {
            val inset = t.ShadowInset.toPx() * k
            val drop = t.ShadowDrop.toPx() * k
            val w = (size.width - inset * 2).coerceAtLeast(1f)
            val h = (size.height - inset * 2).coerceAtLeast(1f)
            val outline = SmoothCornerShape(((t.Corner - t.ShadowInset) * k).coerceAtLeast(0.dp)).createOutline(Size(w, h), layoutDirection, this)
            val paint = Paint().apply { color = Color.Black.copy(alpha = if (light) t.SHADOW_ALPHA else t.SHADOW_ALPHA_DARK) }
            paint.asFrameworkPaint().maskFilter = BlurMaskFilter(blurRadiusFor(t.ShadowSigma.toPx() * k), BlurMaskFilter.Blur.NORMAL)
            onDrawBehind {
                drawIntoCanvas { c ->
                    c.save()
                    c.translate(inset, inset + drop)
                    c.drawOutline(outline, paint)
                    c.restore()
                }
            }
        }
    }
    return under.clip(shape).border(t.Rim, if (light) t.RimLight else t.RimDark, shape)
}
