package com.tvphoto.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which entries are Live Photos, and which clip each one plays.
 *
 * This is the one decision the grid's badge and the viewer's autoplay both ask, so it is
 * pinned here rather than in either screen: an entry the server marked live but sent no clip
 * for is a still (the API only deserves the badge when `videoUrl` is present), and a video is
 * never a Live Photo however it is stored — it has its own player and its own manual start.
 */
class LivePhotoTest {

    private fun item(
        isVideo: Boolean = false,
        isLivePhoto: Boolean = false,
        thumbnailUrl: String? = "https://nas/thumb/1",
        fullUrl: String? = "https://nas/original/1",
        videoUrl: String? = null,
    ) = MediaItem(
        id = 1,
        name = "IMG_1.jpg",
        isVideo = isVideo,
        isLivePhoto = isLivePhoto,
        thumbnailUrl = thumbnailUrl,
        fullUrl = fullUrl,
        videoUrl = videoUrl,
        takenAt = null,
        width = 4000,
        height = 2250,
        fileSize = 3_000_000,
    )

    @Test
    fun `a live photo with an indexed clip has motion`() {
        val live = item(isLivePhoto = true, videoUrl = "https://nas/clip/1")

        assertTrue(live.hasMotionClip)
        assertEquals("https://nas/clip/1", live.liveClipUrl)
    }

    @Test
    fun `a live photo the server sent no clip for is a still`() {
        val live = item(isLivePhoto = true, videoUrl = null)

        assertFalse(live.hasMotionClip)
        assertNull(live.liveClipUrl)
    }

    @Test
    fun `a video is never a live photo`() {
        val video = item(
            isVideo = true,
            isLivePhoto = false,
            videoUrl = "https://nas/video/1",
            thumbnailUrl = "https://nas/thumb/1",
        )

        assertFalse(video.hasMotionClip)
        assertNull(video.liveClipUrl)
    }

    @Test
    fun `the still a live photo falls back to is not a clip`() {
        // `bestVideoUrl` answers the original here, which is right for a video whose
        // listing carried no stream address and wrong for a Live Photo without a clip:
        // playing the photograph as if it were a video is not a fallback, it is a bug.
        val live = item(isLivePhoto = true, videoUrl = null)

        assertNull(live.liveClipUrl)
        assertEquals("https://nas/original/1", live.bestVideoUrl)
    }
}
