package io.github.artcraftandroid.procraftpocket

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/**
 * How far a corner's ease reaches past its arc, a share of the arc's radius: the phone's boxes
 * measure 0.78 (the library card's corner, an arc of 14.35, and the alert's, of 33.66, both),
 * their outline within 0.03 and 0.07 pt of this shape's where a circle misses by 0.1 and 0.3.
 */
const val CORNER_SMOOTHING = 0.78f

/**
 * A box with rounded corners that ease in, as the phone's boxes are drawn: each corner a circular
 * arc of its radius between two curves whose bend grows from nothing along the straight side to the
 * arc's own, reaching [CORNER_SMOOTHING] of the radius further along each side than a plain
 * rounded corner. A box too small for that eases less, and at half its side is a plain round end.
 * The radii as [androidx.compose.foundation.shape.RoundedCornerShape]'s, each the arc's radius.
 */
class SmoothCornerShape(
    private val topStart: Dp = 0.dp,
    private val topEnd: Dp = 0.dp,
    private val bottomEnd: Dp = 0.dp,
    private val bottomStart: Dp = 0.dp,
) : Shape {
    constructor(radius: Dp) : this(radius, radius, radius, radius)

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val ltr = layoutDirection == LayoutDirection.Ltr
        val px = with(density) { listOf(topStart.toPx(), topEnd.toPx(), bottomEnd.toPx(), bottomStart.toPx()) }
        // the corners clockwise from the top left
        val radii = if (ltr) px else listOf(px[1], px[0], px[3], px[2])
        val path = Path()
        smoothBoxOutline(size.width, size.height, radii).forEachIndexed { i, c ->
            if (i == 0) path.moveTo(c[0], c[1]) else path.lineTo(c[0], c[1])
            path.cubicTo(c[2], c[3], c[4], c[5], c[6], c[7])
        }
        path.close()
        return Outline.Generic(path)
    }

    override fun equals(other: Any?) = other is SmoothCornerShape && other.topStart == topStart && other.topEnd == topEnd &&
        other.bottomEnd == bottomEnd && other.bottomStart == bottomStart

    override fun hashCode() = ((topStart.hashCode() * 31 + topEnd.hashCode()) * 31 + bottomEnd.hashCode()) * 31 + bottomStart.hashCode()
}

/**
 * One corner, the top left's, from where it leaves the top side to where it meets the left one
 * (the corner's point at 0, 0, x across and y down): three cubic curves, each `[x0, y0, x1, y1,
 * x2, y2, x3, y3]`. Its arc of [radius] (as the box allows: [reach] at most along a side) spans
 * the middle, eased into by [smoothing] of the radius; none past half the box's side.
 */
fun smoothCorner(radius: Float, smoothing: Float = CORNER_SMOOTHING, reach: Float = Float.MAX_VALUE): List<FloatArray> {
    val r = min(radius, reach)
    if (r <= 0f) return emptyList()
    val xi = min(smoothing, reach / r - 1f).coerceAtLeast(0f)
    // the arc from the angle `a` (from the top) to 90° less it; the ease ends where the arc starts
    val a = (PI / 4 * xi).toFloat()
    val ax = r - r * sin(a)
    val ay = r - r * cos(a)
    val reachOnSide = (1f + xi) * r
    val ease = if (xi <= 0f) null else {
        // the arc's tangent at its start meets the side at x2: there the bend is nothing; x1 sets the
        // curve's bend at the arc equal to the arc's (1/r)
        val h = r * tan(a / 2)
        val x2 = ax + h * cos(a)
        val x1 = x2 + 3f * h * h / (2f * r * sin(a))
        floatArrayOf(reachOnSide, 0f, x1, 0f, x2, 0f, ax, ay)
    }
    // the arc as one cubic (it spans at most a right angle)
    val b = (PI / 2).toFloat() - a
    val k = 4f / 3f * tan((b - a) / 4f) * r
    val bx = r - r * sin(b)
    val by = r - r * cos(b)
    val arc = floatArrayOf(ax, ay, ax - k * cos(a), ay + k * sin(a), bx + k * cos(b), by - k * sin(b), bx, by)
    val out = mutableListOf<FloatArray>()
    ease?.let { out += it }
    out += arc
    // the ease back onto the left side: the first one's mirror, run backwards
    ease?.let { e -> out += floatArrayOf(e[7], e[6], e[5], e[4], e[3], e[2], e[1], e[0]) }
    return out
}

/**
 * A [width] × [height] box's outline with its corners ([radii] clockwise from the top left) eased:
 * its cubic curves in order round the box, each `[x0, y0, x1, y1, x2, y2, x3, y3]`, the sides
 * straight between one's end and the next one's start. A corner of no radius is a single point.
 */
fun smoothBoxOutline(width: Float, height: Float, radii: List<Float>): List<FloatArray> {
    val reach = min(width, height) / 2f
    val corner = radii.map { smoothCorner(it, reach = reach).ifEmpty { listOf(FloatArray(8)) } }
    fun run(curves: List<FloatArray>, back: Boolean, place: (Float, Float) -> Pair<Float, Float>): List<FloatArray> {
        val order = if (back) curves.reversed().map { c -> floatArrayOf(c[6], c[7], c[4], c[5], c[2], c[3], c[0], c[1]) } else curves
        return order.map { c ->
            val out = FloatArray(8)
            for (i in 0 until 4) {
                val (x, y) = place(c[i * 2], c[i * 2 + 1])
                out[i * 2] = x
                out[i * 2 + 1] = y
            }
            out
        }
    }
    // the top left from the top side to the left, the bottom left from the left side to the foot,
    // and so on round (one way round: the fill is the same either way)
    return run(corner[0], false) { x, y -> x to y } +
        run(corner[3], true) { x, y -> x to height - y } +
        run(corner[2], false) { x, y -> width - x to height - y } +
        run(corner[1], true) { x, y -> width - x to y }
}

/** How far in from the left side the top left corner's outline stands [y] down (for checks): 0 past its reach. */
fun smoothCornerInset(radius: Float, y: Float, smoothing: Float = CORNER_SMOOTHING): Float {
    fun at(c: FloatArray, t: Float, o: Int): Float {
        val u = 1f - t
        return u * u * u * c[o] + 3 * u * u * t * c[o + 2] + 3 * u * t * t * c[o + 4] + t * t * t * c[o + 6]
    }
    // the outline runs one way down and in: the curve spanning [y], and on it the point at [y]
    for (c in smoothCorner(radius, smoothing)) {
        if (y < minOf(c[1], c[7]) || y > maxOf(c[1], c[7])) continue
        var lo = 0f
        var hi = 1f
        repeat(40) {
            val mid = (lo + hi) / 2
            if ((at(c, mid, 1) < y) == (c[1] < c[7])) lo = mid else hi = mid
        }
        return at(c, (lo + hi) / 2, 0)
    }
    return 0f
}
