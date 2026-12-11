package io.github.shovelcheco2.lume.feature.viewer

import android.content.Context
import android.util.LruCache
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Whether a photo carries a gain map (Ultra HDR JPEG or an ISO 21496 HEIF). Only those gain anything from the
 * window's HDR mode, and entering it dims every SDR pixel on screen while the backlight rises, so the viewer asks for
 * it just for these.
 */
internal object HdrPhotos {
    private val cache = LruCache<String, Boolean>(512)

    suspend fun hasGainMap(context: Context, item: MediaItem): Boolean {
        if (item.isVideo) return false
        val key = "${item.id}:${item.dateModified}"
        cache.get(key)?.let { return it }
        val found = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(item.uri)?.use { input ->
                    val head = ByteArray(HeadBytes)
                    var read = 0
                    while (read < head.size) {
                        val n = input.read(head, read, head.size - read)
                        if (n < 0) break
                        read += n
                    }
                    containsMarker(head, read)
                } ?: false
            }.getOrDefault(false)
        }
        cache.put(key, found)
        return found
    }

    internal fun containsMarker(bytes: ByteArray, length: Int = bytes.size): Boolean =
        Markers.any { indexOf(bytes, length, it) >= 0 }

    private fun indexOf(bytes: ByteArray, length: Int, pattern: ByteArray): Int {
        outer@ for (i in 0..length - pattern.size) {
            for (j in pattern.indices) if (bytes[i + j] != pattern[j]) continue@outer
            return i
        }
        return -1
    }

    // The gain map's XMP sits in the first APP segments, well inside this.
    private const val HeadBytes = 256 * 1024
    private val Markers = listOf("hdrgm:Version", "urn:iso:std:iso:ts:21496").map { it.toByteArray(Charsets.US_ASCII) }
}
