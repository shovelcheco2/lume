package io.github.shovelcheco2.lume.core.media.edit

/**
 * Byte surgery that lets a re-encoded Motion Photo keep moving: the original's XMP segment (Google's
 * `Container:Directory` that points at the video) and everything after the primary image's end of image
 * (gain map, MP4, Samsung trailer) are carried over onto the new JPEG. Their offsets are counted from the end of the
 * file, so they stay valid when the primary image in front of them changes size.
 */
object JpegSplice {
    private val XMP_HEADER = "http://ns.adobe.com/xap/1.0/\u0000".toByteArray(Charsets.ISO_8859_1)

    fun primaryEnd(jpeg: ByteArray): Int {
        if (jpeg.size < 4 || jpeg.u(0) != 0xFF || jpeg.u(1) != 0xD8) return -1
        var pos = 2
        while (pos + 1 < jpeg.size) {
            if (jpeg.u(pos) != 0xFF) return -1
            val marker = jpeg.u(pos + 1)
            when {
                marker == 0xFF -> pos++
                marker == 0xD9 -> return pos + 2
                marker == 0x01 || marker in 0xD0..0xD7 -> pos += 2
                else -> {
                    if (pos + 3 >= jpeg.size) return -1
                    val length = (jpeg.u(pos + 2) shl 8) or jpeg.u(pos + 3)
                    pos += 2 + length
                    if (marker == 0xDA) pos = skipEntropy(jpeg, pos)
                }
            }
        }
        return -1
    }

    fun xmpSegment(jpeg: ByteArray): ByteArray? {
        forEachHeaderSegment(jpeg) { marker, start, end ->
            if (marker == 0xE1 && startsWith(jpeg, start + 4, XMP_HEADER)) return jpeg.copyOfRange(start, end)
        }
        return null
    }

    /**
     * Where a segment can go in [jpeg] after the leading APPn segments (EXIF first, as readers expect), so it stays
     * ahead of the quantization tables and the scan.
     */
    fun insertionPoint(jpeg: ByteArray): Int {
        var at = 2
        forEachHeaderSegment(jpeg) { marker, _, end ->
            if (marker in 0xE0..0xEF) at = end else return at
        }
        return at
    }

    private inline fun forEachHeaderSegment(jpeg: ByteArray, block: (marker: Int, start: Int, end: Int) -> Unit) {
        if (jpeg.size < 4 || jpeg.u(0) != 0xFF || jpeg.u(1) != 0xD8) return
        var pos = 2
        while (pos + 3 < jpeg.size && jpeg.u(pos) == 0xFF) {
            val marker = jpeg.u(pos + 1)
            if (marker == 0xDA || marker == 0xD9) return
            val end = pos + 2 + ((jpeg.u(pos + 2) shl 8) or jpeg.u(pos + 3))
            if (end > jpeg.size) return
            block(marker, pos, end)
            pos = end
        }
    }

    /** Index of the next marker after entropy-coded data: 0xFF not followed by a stuffed zero or a restart marker. */
    private fun skipEntropy(jpeg: ByteArray, from: Int): Int {
        var i = from
        while (i + 1 < jpeg.size) {
            if (jpeg.u(i) == 0xFF) {
                val next = jpeg.u(i + 1)
                if (next != 0x00 && next !in 0xD0..0xD7 && next != 0xFF) return i
            }
            i++
        }
        return jpeg.size
    }

    private fun startsWith(a: ByteArray, at: Int, prefix: ByteArray): Boolean =
        at + prefix.size <= a.size && prefix.indices.all { a[at + it] == prefix[it] }

    private fun ByteArray.u(i: Int): Int = this[i].toInt() and 0xFF
}
