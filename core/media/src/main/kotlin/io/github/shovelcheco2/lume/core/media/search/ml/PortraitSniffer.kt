package io.github.shovelcheco2.lume.core.media.search.ml

/**
 * Recognizes portrait-mode photos by markers cameras write near the start of the file: iPhone HEIC/JPEG carry a
 * portrait effects matte or depth auxiliary image, Pixel and other Google cameras a portrait special type or a depth
 * map in XMP.
 */
object PortraitSniffer {
    const val HEAD_BYTES = 256 * 1024

    private val MARKERS = listOf(
        "portraiteffectsmatte",
        "aux:depth",
        "SpecialType-PORTRAIT",
        "GDepth:Format",
        "GDepth:Data",
        "DepthPhoto",
    ).map { it.toByteArray(Charsets.US_ASCII) }

    fun isPortrait(head: ByteArray, length: Int = head.size): Boolean = MARKERS.any { indexOf(head, length, it) >= 0 }

    private fun indexOf(data: ByteArray, length: Int, pattern: ByteArray): Int {
        val first = pattern[0]
        val last = length - pattern.size
        var i = 0
        while (i <= last) {
            if (data[i] == first) {
                var k = 1
                while (k < pattern.size && data[i + k] == pattern[k]) k++
                if (k == pattern.size) return i
            }
            i++
        }
        return -1
    }
}
