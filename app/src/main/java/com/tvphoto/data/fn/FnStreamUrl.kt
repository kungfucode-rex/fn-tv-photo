package com.tvphoto.data.fn

/**
 * The stream URLs a photo's renditions are served from, built out of the photo's own
 * identity.
 *
 * Almost every listing answers with ready-made URLs under `additional.thumbnail.*`, and
 * those are preferred wherever they exist. One does not: `folder_view/getFileList` sends
 * the photo record alone — id, uuid, file type, name — with no `additional` block at all.
 * A folder's grid therefore had nothing to draw and came up as a wall of black tiles,
 * which is the television's report: "文件夹打开后，图片都是黑屏显示，没内容".
 *
 * The route is the one those ready-made URLs point at, and another client that works
 * against a real NAS addresses it the same way — fnphoto-tv's `FolderBrowseActivity`
 * builds `/p/api/v1/stream/p/t/{id}/s/{uuid}` by hand for exactly this listing. Both
 * halves come from the record, so a missing one answers null rather than a URL that is
 * certain to 404: the tile then draws the file's name instead of nothing at all.
 */
object FnStreamUrl {

    /** `{base}/p/api/v1/stream/p/t/{id}/{size}/{uuid}`; null when either half is missing. */
    fun rendition(baseUrl: String, id: Long, uuid: String, size: String): String? {
        if (id <= 0L || uuid.isBlank()) return null
        return baseUrl.trimEnd('/') + "/p/api/v1/stream/p/t/$id/$size/$uuid"
    }

    /**
     * `{base}/p/api/v1/stream/v/{id}` — a video's file, or a Live Photo's clip.
     *
     * It takes nothing but the id, which is why it is the fallback the reference client
     * uses for every entry whose video URL it does not have.
     */
    fun video(baseUrl: String, id: Long): String? {
        if (id <= 0L) return null
        return baseUrl.trimEnd('/') + "/p/api/v1/stream/v/$id"
    }
}
