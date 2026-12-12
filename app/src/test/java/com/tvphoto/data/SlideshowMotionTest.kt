package com.tvphoto.data

import kotlin.math.PI
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The arithmetic behind the 放大 move: where the photo sits at a given point in its stay,
 * and the one promise the drift makes — it never pulls the picture off the screen.
 */
class SlideshowMotionTest {

    private val width = 1920f
    private val height = 1080f

    private fun motion(progress: Float, angle: Float): SlideshowMotion =
        slideshowMotion(
            progress = progress,
            angleRadians = angle,
            widthPx = width,
            heightPx = height,
        )

    @Test
    fun `no progress is the untouched photograph`() {
        val motion = motion(progress = 0f, angle = 0.7f)

        assertEquals(1f, motion.scale, 0.0001f)
        assertEquals(0f, motion.translationX, 0.0001f)
        assertEquals(0f, motion.translationY, 0.0001f)
    }

    @Test
    fun `full progress is the documented enlargement`() {
        val motion = motion(progress = 1f, angle = 0f)

        assertEquals(SLIDESHOW_ZOOM_TO, motion.scale, 0.0001f)
    }

    /**
     * The drift is inside the overhang the scale creates; beyond it the photograph would
     * move away from one edge of the screen and show the black window behind it.
     */
    @Test
    fun `the drift stays inside the overhang the scale provides`() {
        for (step in 0..16) {
            val angle = (step / 16f) * 2f * PI.toFloat()
            val motion = motion(progress = 1f, angle = angle)
            val reachX = (motion.scale - 1f) * width / 2f
            val reachY = (motion.scale - 1f) * height / 2f

            assertTrue(abs(motion.translationX) <= reachX + 0.001f)
            assertTrue(abs(motion.translationY) <= reachY + 0.001f)
        }
    }

    @Test
    fun `opposite directions drift opposite ways`() {
        val east = motion(progress = 1f, angle = 0f)
        val west = motion(progress = 1f, angle = PI.toFloat())
        val south = motion(progress = 1f, angle = PI.toFloat() / 2f)
        val north = motion(progress = 1f, angle = -PI.toFloat() / 2f)

        assertTrue(east.translationX > 0f)
        assertTrue(west.translationX < 0f)
        assertTrue(south.translationY > 0f)
        assertTrue(north.translationY < 0f)
        assertEquals(east.translationX, -west.translationX, 0.001f)
        assertEquals(south.translationY, -north.translationY, 0.001f)
    }

    @Test
    fun `the drift grows with the zoom rather than starting at a jump`() {
        val early = motion(progress = 0.25f, angle = 0f)
        val late = motion(progress = 0.75f, angle = 0f)

        assertTrue(early.translationX > 0f)
        assertTrue(late.translationX > early.translationX)
    }

    @Test
    fun `progress outside the move is clamped, not extrapolated`() {
        val before = motion(progress = -1f, angle = 0f)
        val after = motion(progress = 2f, angle = 0f)

        assertEquals(1f, before.scale, 0.0001f)
        assertEquals(SLIDESHOW_ZOOM_TO, after.scale, 0.0001f)
    }
}
