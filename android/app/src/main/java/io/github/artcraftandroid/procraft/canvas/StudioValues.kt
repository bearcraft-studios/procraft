package io.github.artcraftandroid.procraft.canvas

import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf

/**
 * The brush studio's controls' values by key, each a state of its own (0 until set): a slider
 * dragged recomposes only what reads its own control. Kept in one state map, as they were, every
 * step of a slider recomposed every control on the page, since a change to any of a map's values
 * is a change to everything that read the map.
 */
class StudioValues {
    private val values = HashMap<String, MutableFloatState>()

    private fun state(key: String): MutableFloatState = values.getOrPut(key) { mutableFloatStateOf(0f) }

    operator fun get(key: String): Float = state(key).floatValue

    operator fun set(key: String, value: Float) {
        state(key).floatValue = value
    }
}
