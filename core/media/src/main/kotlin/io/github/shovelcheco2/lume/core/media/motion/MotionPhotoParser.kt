package io.github.shovelcheco2.lume.core.media.motion

import io.github.shovelcheco2.lume.core.media.model.MotionPhotoInfo
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

interface ByteSource {
    val size: Long
    fun read(position: Long, length: Int): ByteArray
}

class ArrayByteSource(private val bytes: ByteArray) : ByteSource {
    override val size: Long get() = bytes.size.toLong()
    override fun read(position: Long, length: Int): ByteArray {
        val from = position.coerceIn(0, size).toInt()
        val to = (position + length).coerceIn(0, size).toInt()
        return bytes.copyOfRange(from, to)
    }
}

class ChannelByteSource(private val channel: FileChannel) : ByteSource {
    override val size: Long = channel.size()
    override fun read(position: Long, length: Int): ByteArray {
        val n = minOf(length.toLong(), size - position).coerceAtLeast(0).toInt()
        val buf = ByteBuffer.allocate(n)
        var pos = position
        while (buf.hasRemaining()) {
            val r = channel.read(buf, pos)
            if (r <= 0) break
            pos += r
        }
        return buf.array().copyOf(buf.position())
    }
}

/**
 * Finds the MP4 embedded in a Motion Photo:
 * - Google XMP v1 (`Camera:MotionPhoto` + `Container:Directory` item lengths),
 * - Google legacy XMP (`GCamera:MicroVideo` + `MicroVideoOffset`),
 * - Samsung SEF trailer (`MotionPhoto_Data` block).
 */
object MotionPhotoParser {
    private const val HEAD_BYTES = 256 * 1024
    private const val SAMSUNG_NAME = "MotionPhoto_Data"

    fun parse(source: ByteSource): MotionPhotoInfo? {
        if (source.size < 16) return null
        val head = source.read(0, minOf(source.size, HEAD_BYTES.toLong()).toInt())
        val xmp = extractXmp(head)
        if (xmp != null) {
            val fromXmp = parseXmp(xmp)
            if (fromXmp != null) {
                val offset = verifyVideoOffset(source, fromXmp.videoOffsetFromEnd)
                if (offset != null) return fromXmp.copy(videoOffsetFromEnd = offset)
            }
        }
        return parseSamsungTrailer(source)
    }

    fun extractXmp(bytes: ByteArray): String? {
        val text = String(bytes, Charsets.ISO_8859_1)
        val start = text.indexOf("<x:xmpmeta").takeIf { it >= 0 } ?: return null
        val end = text.indexOf("</x:xmpmeta>", start).takeIf { it >= 0 } ?: return null
        return String(bytes, start, end + "</x:xmpmeta>".length - start, Charsets.UTF_8)
    }

    fun parseXmp(xmp: String): MotionPhotoInfo? {
        val isMotion = value(xmp, "MotionPhoto") == "1"
        val isMicroVideo = value(xmp, "MicroVideo") == "1"
        if (!isMotion && !isMicroVideo) return null

        val pts = (value(xmp, "MotionPhotoPresentationTimestampUs")
            ?: value(xmp, "MicroVideoPresentationTimestampUs"))?.toLongOrNull() ?: -1L

        val directoryOffset = containerItems(xmp)
            .firstOrNull { it["Semantic"] == "MotionPhoto" }
            ?.let { item ->
                val length = item["Length"]?.toLongOrNull() ?: return@let null
                length + (item["Padding"]?.toLongOrNull() ?: 0L)
            }
        val offset = directoryOffset ?: value(xmp, "MicroVideoOffset")?.toLongOrNull() ?: return null
        if (offset <= 0) return null
        return MotionPhotoInfo(videoOffsetFromEnd = offset, presentationTimestampUs = pts)
    }

    fun parseSamsungTrailer(source: ByteSource): MotionPhotoInfo? {
        val size = source.size
        val tail = source.read(size - 8, 8)
        if (tail.size != 8 || String(tail, 4, 4, Charsets.ISO_8859_1) != "SEFT") return null
        val dirLen = le32(tail, 0)
        val dirPos = size - 8 - dirLen
        if (dirLen < 12 || dirPos < 0) return null
        val dir = source.read(dirPos, dirLen.toInt())
        if (String(dir, 0, 4, Charsets.ISO_8859_1) != "SEFH") return null
        val count = le32(dir, 8).toInt()
        for (i in 0 until count) {
            val entry = 12 + 12 * i
            if (entry + 12 > dir.size) break
            val back = le32(dir, entry + 4)
            val length = le32(dir, entry + 8)
            val blockStart = dirPos - back
            if (blockStart < 0) continue
            val header = source.read(blockStart, 8 + SAMSUNG_NAME.length)
            if (header.size < 8) continue
            val nameLen = le32(header, 4).toInt()
            if (nameLen != SAMSUNG_NAME.length) continue
            if (String(header, 8, nameLen, Charsets.ISO_8859_1) != SAMSUNG_NAME) continue
            val videoStart = blockStart + 8 + nameLen
            val videoLength = length - 8 - nameLen
            if (videoLength <= 0) continue
            return MotionPhotoInfo(videoOffsetFromEnd = size - videoStart, presentationTimestampUs = -1)
        }
        return null
    }

    /**
     * Writers disagree on whether padding counts; look for the MP4 `ftyp` box near the declared start.
     */
    private fun verifyVideoOffset(source: ByteSource, declared: Long): Long? {
        val size = source.size
        if (declared > size) return null
        val window = 64
        val from = (size - declared - window).coerceAtLeast(0)
        val bytes = source.read(from, (window * 2 + 8).coerceAtMost((size - from).toInt()))
        val text = String(bytes, Charsets.ISO_8859_1)
        var best: Long? = null
        var idx = text.indexOf("ftyp")
        while (idx >= 0) {
            val boxStart = from + idx - 4
            if (boxStart >= 0) {
                val offset = size - boxStart
                if (best == null || kotlin.math.abs(offset - declared) < kotlin.math.abs(best - declared)) best = offset
            }
            idx = text.indexOf("ftyp", idx + 1)
        }
        return best
    }

    private fun value(xmp: String, localName: String): String? {
        Regex("""[A-Za-z0-9_]+:$localName\s*=\s*"([^"]*)"""").find(xmp)?.let { return it.groupValues[1].trim() }
        Regex("""<[A-Za-z0-9_]+:$localName>\s*([^<]*?)\s*</""").find(xmp)?.let { return it.groupValues[1] }
        return null
    }

    private fun containerItems(xmp: String): List<Map<String, String>> =
        Regex("""<[A-Za-z0-9_]+:Item\b([^>]*)/?>""").findAll(xmp).map { m ->
            Regex("""[A-Za-z0-9_]+:(\w+)\s*=\s*"([^"]*)"""").findAll(m.groupValues[1])
                .associate { it.groupValues[1] to it.groupValues[2] }
        }.filter { it.isNotEmpty() }.toList()

    private fun le32(b: ByteArray, at: Int): Long =
        ByteBuffer.wrap(b, at, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xffffffffL
}
