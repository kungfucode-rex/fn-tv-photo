package com.tvphoto.data.fn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FnStreamUrlTest {

    private val base = "https://10.0.2.2:5667"

    @Test
    fun `a rendition is the stream route the server's own URLs point at`() {
        assertEquals(
            "https://10.0.2.2:5667/p/api/v1/stream/p/t/1002/m/000003ea-mock-4000-8000-000000000000",
            FnStreamUrl.rendition(base, 1002, "000003ea-mock-4000-8000-000000000000", "m"),
        )
    }

    @Test
    fun `a base address with a trailing slash does not double it`() {
        assertEquals(
            "https://nas.local:5667/p/api/v1/stream/p/t/7/o/uuid-7",
            FnStreamUrl.rendition("https://nas.local:5667/", 7, "uuid-7", "o"),
        )
    }

    /**
     * The two cases a folder listing can be missing, and the reason the caller must not get
     * a URL back: `/stream/p/t/0/m/` is a request that can only 404, and a tile drawn from it
     * is the black tile this whole path was fixed to stop.
     */
    @Test
    fun `half an identity is no url`() {
        assertNull(FnStreamUrl.rendition(base, 0, "uuid-1", "m"))
        assertNull(FnStreamUrl.rendition(base, -5, "uuid-1", "m"))
        assertNull(FnStreamUrl.rendition(base, 12, "", "m"))
        assertNull(FnStreamUrl.rendition(base, 12, "   ", "m"))
    }

    @Test
    fun `a video or live photo clip takes only the id`() {
        assertEquals("https://10.0.2.2:5667/p/api/v1/stream/v/1002", FnStreamUrl.video(base, 1002))
        assertNull(FnStreamUrl.video(base, 0))
        assertNull(FnStreamUrl.video("", 0))
    }
}
