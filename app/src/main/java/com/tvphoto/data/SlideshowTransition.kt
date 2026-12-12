package com.tvphoto.data

/**
 * What a photo does while a slideshow holds it on screen.
 *
 * [NONE] is the default because a still photograph that starts moving is a decision the
 * room should have made: some albums are documents and some are wallpaper, and a
 * television that quietly turns every one of them into a camera move is a television
 * changing what a picture is.
 *
 * [ZOOM] is the one move this app offers. The frame grows for as long as the photo stays,
 * so the subject seems to come slowly towards the sofa instead of being switched for
 * another photo; it drifts in a direction drawn per photo (see [SlideshowMotion]) and the
 * viewer dissolves from one picture into the next rather than cutting. It is deliberately
 * slow rather than an arrival effect, and it is spread over more than one interval so it is
 * still moving while the show waits for the next picture — the request that added it was
 * "慢慢放大，感觉图片里的人会慢慢的靠近观众".
 *
 * Stored by [id] rather than by ordinal, like [PreviewOriginal] and [ThemeMode], so that
 * inserting an option cannot silently change what an existing install is set to.
 */
enum class SlideshowTransition(val id: String) {
    /** The photo is still for its whole stay. */
    NONE("none"),

    /** A slow push-in: the photo grows a little for the length of its stay. */
    ZOOM("zoom"),
    ;

    /** True when this option moves the picture at all. */
    val zooms: Boolean
        get() = this == ZOOM

    /** The next option, in the order the settings row offers them. */
    fun next(): SlideshowTransition = entries[(ordinal + 1) % entries.size]

    companion object {
        val DEFAULT = NONE

        fun fromId(id: String?): SlideshowTransition? = entries.firstOrNull { it.id == id }
    }
}
