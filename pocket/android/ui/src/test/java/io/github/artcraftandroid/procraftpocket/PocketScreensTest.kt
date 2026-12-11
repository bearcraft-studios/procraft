package io.github.artcraftandroid.procraftpocket

import io.github.artcraftandroid.procraft.core.GalleryArtwork
import io.github.artcraftandroid.procraft.core.GalleryEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PocketScreensTest {
    private fun artwork(dir: String, name: String = dir, width: UInt = 1080u, height: UInt = 2340u, modified: Long = 1L) =
        GalleryArtwork(dir, name, width, height, modified, 0u)

    @Test
    fun backGoesFromTheCanvasToTheGalleryAndFromTheGalleryOut() {
        assertEquals(PocketScreen.Gallery, backFrom(PocketScreen.Canvas("/a")))
        assertNull(backFrom(PocketScreen.Gallery))
    }

    @Test
    fun theGalleryListsArtworksInOrderAndAStackAsOneCellInItsPlace() {
        val entries = listOf(
            GalleryEntry.Artwork(artwork("/g/1", "One")),
            GalleryEntry.Stack("/g/s", "Stack", listOf(artwork("/g/s/2", width = 2048u, height = 2048u, modified = 3L), artwork("/g/s/3", modified = 9L))),
            GalleryEntry.Artwork(artwork("/g/4", width = 3000u, height = 2000u, modified = 7L)),
        )
        val items = galleryItems(entries)
        assertEquals(listOf("/g/1", "/g/s", "/g/4"), items.map { it.dir })
        assertEquals(GalleryItem("/g/4", "/g/4", 3000, 2000, 7L), items[2])
        assertEquals("One", items[0].name)
        assertEquals("/g/1/thumbnail.png", items[0].thumbnail.path.replace('\\', '/'))
        // the stack: its name, sized as its top artwork, changed when its newest was, its artworks in order
        val stack = items[1]
        assertTrue(stack.isStack)
        assertFalse(items[0].isStack)
        assertEquals("Stack", stack.name)
        assertEquals(2048 to 2048, stack.width to stack.height)
        assertEquals(9L, stack.modifiedMs)
        assertEquals(listOf("/g/s/2", "/g/s/3"), stack.artworks.map { it.dir })
    }

    @Test
    fun aStacksCellCountsItsArtworksAndStandsForThemWhenPicked() {
        assertEquals("2 artworks", stackCount(2))
        assertEquals("1 artwork", stackCount(1))
        val items = galleryItems(
            listOf(
                GalleryEntry.Artwork(artwork("/g/1")),
                GalleryEntry.Stack("/g/s", "Stack", listOf(artwork("/g/s/2"), artwork("/g/s/3"))),
                GalleryEntry.Artwork(artwork("/g/4")),
            ),
        )
        // Share and Preview of a picked stack take its artworks, in its order
        assertEquals(listOf("/g/s/2", "/g/s/3", "/g/4"), artworksOf(items, setOf("/g/4", "/g/s")).map { it.dir })
        assertEquals(emptyList<GalleryItem>(), artworksOf(items, emptySet()))
    }

    @Test
    fun anEmptyGalleryListsNothing() {
        assertEquals(emptyList<GalleryItem>(), galleryItems(emptyList()))
    }

    @Test
    fun aNewCanvasIsTheScreenUprightInEitherTurn() {
        assertEquals(1080 to 2340, screenCanvas(1080, 2340))
        assertEquals(1080 to 2340, screenCanvas(2340, 1080))
        assertEquals(1 to 1, screenCanvas(0, -5))
    }

    @Test
    fun selectEndsWhenTheLastArtworkGoes() {
        // deleting the last artwork left the gallery in Select mode, its toolbar over nothing
        assertEquals(false to emptySet<String>(), selectionAfterChange(true, setOf("a"), 1, emptyList()))
        // deleting one of two keeps Select, the one deleted no longer picked
        assertEquals(true to setOf("b"), selectionAfterChange(true, setOf("a", "b"), 2, listOf("b")))
        assertEquals(true to emptySet<String>(), selectionAfterChange(true, setOf("a"), 2, listOf("b")))
        // Select on an empty gallery stays until Done; out of Select nothing changes
        assertEquals(true to emptySet<String>(), selectionAfterChange(true, emptySet(), 0, emptyList()))
        assertEquals(false to emptySet<String>(), selectionAfterChange(false, emptySet(), 1, emptyList()))
    }
}
