package com.tvphoto.data.fn

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a photo record from the NAS becomes in the app.
 *
 * Two shapes are pinned here because the television found both the hard way: `isLive` is a
 * kind, not a boolean — an iPhone capture answers `1` and a vivo X500 on current firmware
 * answers `2` — and a folder's `getFileList` record has no `additional` block, so its URLs
 * have to be built from `id` + `photoUUID`.
 */
class FnMediaParserTest {

    private val base = "https://nas:5667"

    /** A real `gallery/getList` entry for a Live Photo, trimmed to the fields that matter. */
    private fun liveGalleryRecord(isLive: Int = 2) = JSONObject(
        """
        {
          "id": 73642,
          "dateTime": "2026:12:12 10:39:40",
          "fileType": "jpeg",
          "category": "photo",
          "fileName": "IMG_20261212_103940.jpeg",
          "fileSize": 7996939,
          "height": 2250,
          "width": 4000,
          "isLive": $isLive,
          "photoUUID": "03c59f72-35d5-4203-a293-33ce6c936dc4",
          "additional": {
            "thumbnail": {
              "mUrl": "/p/api/v1/stream/p/t/73642/m/03c59f72-35d5-4203-a293-33ce6c936dc4",
              "originalUrl": "/p/api/v1/stream/p/t/73642/o/03c59f72-35d5-4203-a293-33ce6c936dc4",
              "videoUrl": "/p/api/v1/stream/v/73642"
            }
          }
        }
        """.trimIndent(),
    )

    @Test
    fun `isLive 2 is a Live Photo`() {
        // The report that started this: today's photos carried live motion, and every one
        // of them parsed as an ordinary still because this value was compared to 1.
        val item = FnMediaParser.parse(base, liveGalleryRecord(isLive = 2))

        assertTrue(item.isLivePhoto)
        assertTrue(item.hasMotionClip)
        assertEquals("$base/p/api/v1/stream/v/73642", item.liveClipUrl)
        assertEquals("IMG_20261212_103940.jpeg", item.name)
        assertEquals("2026:12:12 10:39:40", item.takenAt)
        assertEquals(4000, item.width)
        assertEquals(2250, item.height)
        assertEquals(7_996_939L, item.fileSize)
    }

    @Test
    fun `isLive 1 is still a Live Photo`() {
        // The older iPhone capture the API notes record. A fix for 2 must not lose 1.
        val item = FnMediaParser.parse(base, liveGalleryRecord(isLive = 1))

        assertTrue(item.isLivePhoto)
        assertEquals("$base/p/api/v1/stream/v/73642", item.liveClipUrl)
    }

    @Test
    fun `isLive 0 is an ordinary still`() {
        // A still's record has no clip at all; the live record above is being reused, so
        // the one field that would make it a Live Photo is taken out rather than left in.
        val record = liveGalleryRecord(isLive = 0)
        record.getJSONObject("additional").getJSONObject("thumbnail").remove("videoUrl")

        val item = FnMediaParser.parse(base, record)

        assertFalse(item.isLivePhoto)
        assertFalse(item.hasMotionClip)
        assertNull(item.liveClipUrl)
        assertNull(item.videoUrl)
    }

    @Test
    fun `a folder record has its URLs built from id and uuid`() {
        // `folder_view/getFileList` sends no `additional` block. The clip URL is the one the
        // grid's Live Photo badge needs, and the stills are the ones that stopped a folder
        // from being a wall of black tiles.
        val folderRecord = JSONObject(
            """
            {
              "id": 73264,
              "dateTime": "2026:11:28 01:12:44",
              "category": "photo",
              "fileName": "IMG_20261128_091244.jpeg",
              "fileSize": 5938801,
              "height": 2250,
              "width": 4000,
              "isLive": 2,
              "photoUUID": "6c4ef2f9-6117-4db6-8f75-6f56922ef84b"
            }
            """.trimIndent(),
        )

        val item = FnMediaParser.parse(base, folderRecord)

        assertTrue(item.isLivePhoto)
        assertEquals(
            "$base/p/api/v1/stream/p/t/73264/m/6c4ef2f9-6117-4db6-8f75-6f56922ef84b",
            item.thumbnailUrl,
        )
        assertEquals(
            "$base/p/api/v1/stream/p/t/73264/o/6c4ef2f9-6117-4db6-8f75-6f56922ef84b",
            item.fullUrl,
        )
        assertEquals("$base/p/api/v1/stream/v/73264", item.liveClipUrl)
    }

    @Test
    fun `a video is a video and never a Live Photo`() {
        val video = JSONObject(
            """
            {
              "id": 73651,
              "dateTime": "2026:12:12 16:33:18",
              "category": "video",
              "fileName": "VID_20261212_163318.mp4",
              "fileSize": 7654321,
              "height": 1080,
              "width": 1920,
              "isLive": 0,
              "photoUUID": "aaaa",
              "additional": { "thumbnail": { "videoUrl": "/p/api/v1/stream/v/73651" } }
            }
            """.trimIndent(),
        )

        val item = FnMediaParser.parse(base, video)

        assertTrue(item.isVideo)
        assertFalse(item.isLivePhoto)
        assertFalse(item.hasMotionClip)
        assertNull(item.liveClipUrl)
        assertEquals("$base/p/api/v1/stream/v/73651", item.bestVideoUrl)
    }

    @Test
    fun `a record with no fileName takes the last segment of its path`() {
        val item = FnMediaParser.parse(
            base,
            JSONObject(
                """
                {
                  "id": 1,
                  "category": "photo",
                  "filePath": "/vol1/1000/Photos/2026/12/IMG_1.jpeg",
                  "isLive": 0
                }
                """.trimIndent(),
            ),
        )

        assertEquals("IMG_1.jpeg", item.name)
    }
}
