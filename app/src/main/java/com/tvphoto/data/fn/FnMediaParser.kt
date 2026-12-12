package com.tvphoto.data.fn

import com.tvphoto.domain.MediaItem
import org.json.JSONObject

/**
 * Turns one photo record from any listing into the model the television draws.
 *
 * Separate from [FnApi] rather than a private method on it because the record it has to
 * interpret is not uniform, and the differences are exactly what a real NAS keeps proving:
 * `isLive` is a kind rather than a boolean, and a folder's listing has no
 * `additional.thumbnail` block at all. A pure function over a `JSONObject` can be pinned by
 * a JVM test against captured records — see `FnMediaParserTest` — instead of only being
 * looked at on a television.
 */
internal object FnMediaParser {

    fun parse(baseUrl: String, json: JSONObject): MediaItem {
        val thumbnail = json.optJSONObject("additional")?.optJSONObject("thumbnail")
        val isVideo = json.optString("category").equals("video", ignoreCase = true)

        // Not "== 1". `isLive` is a kind rather than a boolean, and a real NAS running
        // current firmware marks a phone's Live Photo with **2** — a vivo X500's
        // IMG_20261212_103940.jpeg answers `"isLive": 2` and carries its clip at
        // `additional.thumbnail.videoUrl`, while older captures show `1` for an iPhone's.
        // Reading it as a flag is what left the television with no badge, no motion and a
        // still that plainly had one ("今天拍的照片里有几张实况照片"): every one of them
        // parsed as an ordinary photo. Anything the server calls live is live.
        val isLivePhoto = json.optInt("isLive", 0) != 0
        val id = json.optLong("id", 0L)
        // Present on every listing, and the only half of a thumbnail URL that a folder's
        // file list gives — see `FnStreamUrl`.
        val uuid = json.optString("photoUUID")

        // Prefer the medium tier: it is ~1920px, which is right for a TV grid and
        // still cheap on a LAN. `l` is not served by current firmware.
        val thumbRelative = thumbnail?.let { thumb ->
            listOf("mUrl", "sUrl", "xsUrl", "xxsUrl", "originalUrl")
                .firstNotNullOfOrNull { key -> thumb.optString(key).ifBlank { null } }
        }

        return MediaItem(
            id = id,
            name = json.optString("fileName").ifBlank {
                json.optString("filePath").trimEnd('/').substringAfterLast('/')
            },
            isVideo = isVideo,
            isLivePhoto = isLivePhoto,
            // The folder listing sends no URLs at all, so the identity in the record is
            // what addresses the same stream its ready-made URLs would have pointed at.
            // Without this a folder's photos had no thumbnail and drew as black tiles.
            thumbnailUrl = absoluteUrl(baseUrl, thumbRelative)
                ?: FnStreamUrl.rendition(baseUrl, id, uuid, "m"),
            fullUrl = absoluteUrl(baseUrl, thumbnail?.optString("originalUrl"))
                ?: FnStreamUrl.rendition(baseUrl, id, uuid, "o"),
            videoUrl = absoluteUrl(baseUrl, thumbnail?.optString("videoUrl"))
                ?: if (isVideo || isLivePhoto) FnStreamUrl.video(baseUrl, id) else null,
            takenAt = json.optString("dateTime").ifBlank { json.optString("photoDateTime") }
                .ifBlank { null },
            width = json.optInt("width", 0),
            height = json.optInt("height", 0),
            fileSize = json.optLong("fileSize", 0L),
        )
    }

    /** The same base-URL join for the two listings that have a single URL of their own. */
    fun absoluteUrl(baseUrl: String, relative: String?): String? {
        if (relative.isNullOrBlank()) return null
        if (relative.startsWith("http://") || relative.startsWith("https://")) return relative
        return baseUrl.trimEnd('/') + "/" + relative.trimStart('/')
    }
}
