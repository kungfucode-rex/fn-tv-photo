package com.tvphoto.data

import kotlin.math.cos
import kotlin.math.sin

/**
 * The camera move under the slideshow's 放大 effect: a slow scale plus a slight drift.
 *
 * The first build only scaled from the centre, which every photo repeats identically; the
 * television asked for the move to go somewhere — "全部从中心放大感觉太单一了，能不能在这个
 * 基础上慢慢随机向一个方向缓慢移动". The drift is tied to the scale rather than given a fixed
 * start offset: at 1.0 the photograph fills its frame exactly, so moving it would pull an edge
 * in and show the black window behind; once it has grown, there is an overhang to move inside.
 * [SLIDESHOW_PAN_FRACTION] is how much of that overhang the drift may use, so the picture can
 * move without ever exposing the background.
 *
 * [angleRadians] is chosen once per photo by the viewer, so one picture drifts left while the
 * next drifts up-right. Only [progress], [angleRadians] and the layer's size are inputs, which
 * is what makes this arithmetic testable off the device.
 */
data class SlideshowMotion(
    val scale: Float,
    val translationX: Float,
    val translationY: Float,
)

/**
 * How much of the photograph the 放大 move has grown by the end of its run.
 *
 * Eighteen per cent over three intervals, six per cent per interval — the midpoint between
 * the first build's eight per cent, which was reported as too fast, and 1.5.15's four per
 * cent, which the television then called too slow. Because the move is spread across three
 * intervals it is still going when a slow next photo (or a comment) holds the current one on
 * screen. At 1920 px the end takes about 173 px off each side; a normal stay only sees the
 * first interval's six per cent, and the full crop only appears if the next picture is very
 * late. The drift below is taken out of that same overhang, so it comes with the scale rather
 * than on top of it.
 */
const val SLIDESHOW_ZOOM_TO = 1.18f

/**
 * How much of the scale's overhang the drift may use, per axis.
 *
 * The layer overhangs its bounds by `(scale - 1) / 2` of each dimension; 0.6 of that keeps a
 * margin on every side even at the end, so a drift cannot reveal the black background.
 */
const val SLIDESHOW_PAN_FRACTION = 0.6f

/**
 * Where the 放大 move is at [progress] (0..1) when it drifts along [angleRadians].
 *
 * The translations are in pixels of the layer, because that is what `graphicsLayer` takes;
 * the caller passes the layer's measured width and height.
 */
fun slideshowMotion(
    progress: Float,
    angleRadians: Float,
    widthPx: Float,
    heightPx: Float,
): SlideshowMotion {
    val p = progress.coerceIn(0f, 1f)
    val scale = 1f + (SLIDESHOW_ZOOM_TO - 1f) * p
    val reachX = (scale - 1f) * widthPx / 2f * SLIDESHOW_PAN_FRACTION
    val reachY = (scale - 1f) * heightPx / 2f * SLIDESHOW_PAN_FRACTION
    return SlideshowMotion(
        scale = scale,
        translationX = cos(angleRadians) * reachX,
        translationY = sin(angleRadians) * reachY,
    )
}
