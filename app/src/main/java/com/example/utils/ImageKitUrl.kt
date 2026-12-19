package com.example.utils

/**
 * 🖼️ ImageKitUrl
 * Builds bandwidth-saving WebP transform URLs for our ImageKit CDN endpoint
 * without modifying non-ImageKit URLs or compact local data URLs.
 */
object ImageKitUrl {
    const val ENDPOINT = "https://ik.imagekit.io/alyemenservices"
    const val ENDPOINT_PREFIX = "https://ik.imagekit.io/alyemenservices/"

    fun isImageKitUrl(raw: String?): Boolean {
        val url = raw?.trim().orEmpty()
        return url.startsWith(ENDPOINT_PREFIX, ignoreCase = true)
    }

    /**
     * Appends ImageKit transform query (`?tr=w-400,f-webp,q-78`) for fast loading
     * and minimal data usage. Idempotent if `tr=` is already present.
     */
    fun thumb(raw: String?, widthPx: Int = 400, quality: Int = 78): String {
        val url = raw?.trim().orEmpty()
        if (!isImageKitUrl(url)) return url
        if (url.contains("?tr=", ignoreCase = true) || url.contains("&tr=", ignoreCase = true)) {
            return url
        }
        val safeW = widthPx.coerceIn(64, 1600)
        val safeQ = quality.coerceIn(40, 95)
        val sep = if (url.contains("?")) "&" else "?"
        return "${url}${sep}tr=w-$safeW,f-webp,q-$safeQ"
    }

    fun full(raw: String?, widthPx: Int = 1080, quality: Int = 82): String {
        return thumb(raw, widthPx = widthPx, quality = quality)
    }
}
