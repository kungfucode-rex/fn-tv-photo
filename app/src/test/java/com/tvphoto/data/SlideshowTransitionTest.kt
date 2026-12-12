package com.tvphoto.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The transition setting: 无 is the default, the two options cycle, and the stored id
 * survives a round trip so an install keeps its answer across a restart.
 */
class SlideshowTransitionTest {

    @Test
    fun `the default is no transition`() {
        assertEquals(SlideshowTransition.NONE, SlideshowTransition.DEFAULT)
        assertFalse(SlideshowTransition.DEFAULT.zooms)
    }

    @Test
    fun `only the zoom option moves the picture`() {
        assertFalse(SlideshowTransition.NONE.zooms)
        assertTrue(SlideshowTransition.ZOOM.zooms)
    }

    @Test
    fun `pressing OK again and again reaches every option and comes back round`() {
        val cycle =
            generateSequence(SlideshowTransition.DEFAULT) { it.next() }.take(3).toList()

        assertEquals(SlideshowTransition.entries.toSet(), cycle.take(2).toSet())
        assertEquals(SlideshowTransition.DEFAULT, cycle[2])
    }

    @Test
    fun `the stored id round trips and an unknown one is not an option`() {
        SlideshowTransition.entries.forEach {
            assertEquals(it, SlideshowTransition.fromId(it.id))
        }
        assertNull(SlideshowTransition.fromId("nonsense"))
        assertNull(SlideshowTransition.fromId(null))
    }

    /**
     * The ids are what an install keeps on disk, so renaming one would silently reset that
     * install to the default. Pinned here rather than left to whoever next edits the enum.
     */
    @Test
    fun `the ids are the stored spellings`() {
        assertEquals("none", SlideshowTransition.NONE.id)
        assertEquals("zoom", SlideshowTransition.ZOOM.id)
    }
}
