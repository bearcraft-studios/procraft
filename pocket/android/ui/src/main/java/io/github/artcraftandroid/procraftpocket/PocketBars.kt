package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A box on the screen, its left, top, right and bottom edges (points or pixels, as given). */
data class Edges(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    /** Whether it and [o] share any of the screen. */
    fun meets(o: Edges): Boolean = left < o.right && o.left < right && top < o.bottom && o.top < bottom

    fun scaled(by: Float): Edges = Edges(left * by, top * by, right * by, bottom * by)
}

/** Where the tool cluster's top left sits: under the safe area at the left, or beside it on a turned phone (63, 24). */
fun clusterOrigin(landscape: Boolean, safeStart: Dp, safeTop: Dp): Pair<Dp, Dp> =
    if (landscape) safeStart + 16.dp to 24.dp else PocketSize.ClusterInset to safeTop

/**
 * The side bar's sliders' top left corners on a [width] × [height] screen: the size slider, then
 * the second one if it shows ([second]). Upright they stand centred down the left edge (the right
 * edge for the right hand); on a turned phone just inside the safe area, at 108 and 240.
 */
fun sideSliderSpots(width: Dp, height: Dp, landscape: Boolean, safeStart: Dp, rightHanded: Boolean, second: Boolean): List<Pair<Dp, Dp>> {
    val (top1, top2) = if (landscape) 108.dp to 240.dp else sideSliderTops(height)
    val x = if (landscape) (safeStart - 6.dp).coerceAtLeast(PocketSize.SliderX) else PocketSize.SliderX
    val left = if (rightHanded) width - x - PocketSize.SliderWidth else x
    return listOf(left to top1) + if (second) listOf(left to top2) else emptyList()
}

/**
 * What Auto-hide Interface steps aside while a stroke is laid: the cluster (at [cluster], [expanded]
 * or not) and the side bar's sliders at [sliders], in points.
 */
fun barEdges(cluster: Pair<Dp, Dp>?, expanded: Boolean, sliders: List<Pair<Dp, Dp>>): List<Edges> {
    val out = ArrayList<Edges>()
    if (cluster != null) {
        val (w, h) = clusterSize(expanded)
        out += Edges(cluster.first.value, cluster.second.value, (cluster.first + w).value, (cluster.second + h).value)
    }
    for ((x, y) in sliders) out += Edges(x.value, y.value, (x + PocketSize.SliderWidth).value, (y + PocketSize.SliderHeight).value)
    return out
}

/** The canvas's box on the window: its [width] × [height] corners through the view's [matrix] (a, b, c, d, e, f). */
fun canvasEdges(matrix: List<Float>, width: Int, height: Int): Edges? {
    if (matrix.size < 6 || width <= 0 || height <= 0) return null
    val corners = listOf(0f to 0f, width.toFloat() to 0f, 0f to height.toFloat(), width.toFloat() to height.toFloat())
        .map { (x, y) -> (matrix[0] * x + matrix[2] * y + matrix[4]) to (matrix[1] * x + matrix[3] * y + matrix[5]) }
    return Edges(corners.minOf { it.first }, corners.minOf { it.second }, corners.maxOf { it.first }, corners.maxOf { it.second })
}

/** Whether any of [bars] covers some of [canvas]. */
fun barsCover(canvas: Edges?, bars: List<Edges>): Boolean = canvas != null && bars.any { it.meets(canvas) }

/** The side bar's drag card, as measured: 190 square, its corner 20, 9 beside the bar. */
object SliderCardSize {
    val Side = 190.dp
    val Corner = 20.dp
    val Gap = 9.dp
    /** The title's left and its cap top, in from the card's; its letters ~19.5. */
    val TitleX = 17.dp
    val TitleCapTop = 15.dp
    const val TitleSize = 19.5f
    /** The "+": a 26 glyph 4 down from the top, its right 6 in from the card's; strokes 1.7. */
    val PlusSide = 26.dp
    val PlusTop = 4.dp
    val PlusRight = 6.dp
    val PlusStroke = 1.7.dp
    /** The tip preview at most this across. */
    val TipMost = 150.dp
    /** The thumb while dragged: a glass circle this across. */
    val DragThumb = 37.dp
}

/**
 * The side bar in the dark interface, as the phone draws it: see-through layers, each straight over
 * what lies behind (read at the slider's centre over the white canvas and over the #252525 surround).
 */
object SideSliderDark {
    /** The capsule: #454545 at 28% (203 over white, 46 over the surround), cut away under the thumb. */
    val Track = Color(0x47454545)
    /** Its light edge, this wide, instead of the capsule there (~251 over white, ~77 over the surround). */
    val Rim = Color(0x30F5F5F5)
    val RimWidth = 1.dp
    /** The thumb: #9C9C9C at 25% (230 over white, 67 over the surround); dragged, the same glass grown. */
    val Thumb = Color(0x409C9C9C)
    /** The thumb's hairline, white at 31% (white over white, ~105 over the surround). */
    val ThumbRim = Color(0x50FFFFFF)
    val ThumbRimWidth = 0.7.dp
    /** The thumb's shadow: black at 21% at its foot (the capsule 203 to 160, 46 to 36), 0.7 down, gone in 2.7. */
    const val ThumbShadow = 0.21f
    val ThumbShadowDrop = 0.7.dp
    val ThumbShadowFall = 2.7.dp
    /** The capsule's shadow outside it: black at 12% by its right and lower edges (227 and 33 there), gone in 4.5. */
    const val Shadow = 0.12f
    val ShadowDropX = 0.5.dp
    val ShadowDropY = 1.5.dp
    val ShadowFall = 4.5.dp
}

/** The side bar's drag card in the dark interface: dark glass (#666666 over the white canvas, 40% showing through), white words. */
object SliderCardDark {
    val Card = Color(0x99000000)
    val Rim = Color(0x33FFFFFF)
    val RimWidth = 0.7.dp
    val Ink = Color(0xFFFFFFFF)
    /** The tip preview: light grey (the tip's texture read #81-#F0, ~#A1 on the whole). */
    val Tip = Color(0xFFA1A1A1)
}

/**
 * The alphas of [layers] stacked black layers, the jth (from 1) reaching j [layers]ths of a shadow's
 * fall out from its shape, that darken by [peak] up to the first step out and then as (1 - t)² at
 * each step's middle (t 0 at the shape, 1 at the fall's end): the phone's soft shadows, drawn the
 * same on every device.
 */
fun shadowLayers(peak: Float, layers: Int): FloatArray {
    fun target(j: Int) = when {
        j == 1 -> peak
        j in 2..layers -> peak * (1f - (j - 0.5f) / layers).let { it * it }
        else -> 0f
    }
    return FloatArray(layers) { i -> 1f - (1f - target(i + 1)) / (1f - target(i + 2)) }
}

/** How dark [shadowLayers]' [alphas] make a point covered by the [from]th widest layer onwards (1: all of them). */
fun shadowDarkness(alphas: FloatArray, from: Int): Float =
    1f - (from.coerceAtLeast(1)..alphas.size).fold(1f) { left, j -> left * (1f - alphas[j - 1]) }

/** How far a finger moves on a side-bar slider before its thumb follows (as measured: ~10). */
val SideSliderSlop = 10.dp

/**
 * Where a finger [dy] from where it went down on a side-bar slider (down positive) leaves the
 * [slop]: the slop's edge on that side; null while it is within it (the thumb not moving yet).
 */
fun sliderAnchor(dy: Float, slop: Float): Float? = if (kotlin.math.abs(dy) > slop) Math.copySign(slop, dy) else null

/**
 * Where a side-bar slider's thumb stands (0 bottom, 1 top) with the finger [dy] from where it went
 * down on a slider at [from], having left the slop at [anchor] ([sliderAnchor]): it follows the
 * finger 1:1 from there along the thumb's [travel], not jumping to it (as measured: up 35 moved it
 * up 25, up 26 up 16, down 20 then up 14 net up 4). [dy], [anchor] and [travel] in one unit.
 */
fun sliderDragged(from: Float, dy: Float, anchor: Float, travel: Float): Float =
    (from - (dy - anchor) / travel.coerceAtLeast(1f)).coerceIn(0f, 1f)

/** What the size slider at [f] (0 bottom, 1 top) reads: 1% to 100% along a square curve, 1 + 99 f². */
fun sizePercent(f: Float): Int = Math.round(1f + 99f * f.coerceIn(0f, 1f).let { it * it })

/** What the Pressure slider at [f] reads: 1% to 100% in a straight line. */
fun pressurePercent(f: Float): Int = Math.round(1f + 99f * f.coerceIn(0f, 1f))

/** The pressure a finger paints with at the Pressure slider's [f]: its percentage, never under 1%. */
fun pressureOfSlider(f: Float): Float = (1f + 99f * f.coerceIn(0f, 1f)) / 100f

/** Where the Pressure slider stands for [pressure] (the core's, full until moved). */
fun sliderOfPressure(pressure: Float): Float = ((pressure.coerceIn(0.01f, 1f) * 100f - 1f) / 99f).coerceIn(0f, 1f)

/**
 * The drag card's top left for slider [which] (0 size, 1 pressure) whose top left is [spot]: 9
 * beside the bar (left of it for the right hand); the size card centred on its bar, the pressure
 * card centred on its bar's top (as measured: 261 and 337 for bars at 300 and 432).
 */
fun sliderCardSpot(spot: Pair<Dp, Dp>, which: Int, rightHanded: Boolean): Pair<Dp, Dp> {
    val s = SliderCardSize
    val x = if (rightHanded) spot.first - s.Gap - s.Side else spot.first + PocketSize.SliderWidth + s.Gap
    val centre = if (which == 0) spot.second + PocketSize.SliderHeight / 2 else spot.second
    return x to centre - s.Side / 2
}
