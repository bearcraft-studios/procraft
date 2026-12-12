package io.github.artcraftandroid.procraftpocket

import io.github.artcraftandroid.procraft.tr
import io.github.artcraftandroid.procraft.core.GalleryArtwork
import io.github.artcraftandroid.procraft.core.GalleryEntry
import java.io.File

/** What Pocket shows: the gallery, or the artwork in [Canvas.dir] open on the canvas. */
sealed interface PocketScreen {
    data object Gallery : PocketScreen

    data class Canvas(val dir: String) : PocketScreen
}

/** Where back goes from [screen]: from the canvas to the gallery; null from the gallery (the app goes). */
fun backFrom(screen: PocketScreen): PocketScreen? = when (screen) {
    PocketScreen.Gallery -> null
    is PocketScreen.Canvas -> PocketScreen.Gallery
}

/**
 * An artwork as the gallery lists it, or a stack ([stack]) of [artworks] (in its order, the first on
 * top): a stack is named as it is and sized as its top artwork. A stack emptied stays, holding none.
 */
data class GalleryItem(
    val dir: String,
    val name: String,
    val width: Int,
    val height: Int,
    val modifiedMs: Long,
    val artworks: List<GalleryItem> = emptyList(),
    val stack: Boolean = false,
) {
    val thumbnail: File get() = File(dir, "thumbnail.png")

    val isStack: Boolean get() = stack || artworks.isNotEmpty()
}

/** The gallery's (or a stack's) [entries] in their order: an artwork a cell, a stack one cell too. */
fun galleryItems(entries: List<GalleryEntry>): List<GalleryItem> = entries.map { e ->
    when (e) {
        is GalleryEntry.Artwork -> item(e.artwork)
        is GalleryEntry.Stack -> e.artworks.map(::item).let { inside ->
            val top = inside.firstOrNull()
            GalleryItem(e.dir, e.name, top?.width ?: 1, top?.height ?: 1, inside.maxOfOrNull { it.modifiedMs } ?: 0L, inside, stack = true)
        }
    }
}

private fun item(a: GalleryArtwork) = GalleryItem(a.dir, a.name, a.width.toInt(), a.height.toInt(), a.modifiedMs)

/** A stack's line under its name, as the phone writes it: "2 artworks". */
fun stackCount(n: Int): String = if (n == 1) "1 artwork" else tr("{0} artworks", n)

/** The artworks [dirs] picked among [items] stand for: a stack's are its artworks, in its order. */
fun artworksOf(items: List<GalleryItem>, dirs: Collection<String>): List<GalleryItem> =
    items.filter { it.dir in dirs }.flatMap { if (it.isStack) it.artworks else listOf(it) }

/**
 * A new canvas the size of a [width] × [height] pixel screen, upright (the narrow side across) in
 * either turn, at least 1 × 1.
 */
fun screenCanvas(width: Int, height: Int): Pair<Int, Int> =
    minOf(width, height).coerceAtLeast(1) to maxOf(width, height).coerceAtLeast(1)

/**
 * The Deleting card's lines while the gallery's artworks go: the artwork [name] going and how far
 * the delete has come ([done], 0..1). It shows at least [SHOWN_MS] (seen 0.4 s after Delete).
 */
data class Deleting(val name: String, val done: Float) {
    companion object {
        const val SHOWN_MS = 700L
    }
}
