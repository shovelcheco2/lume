package io.github.shovelcheco2.lume.core.media.edit

import io.github.shovelcheco2.lume.core.media.motion.ArrayByteSource
import io.github.shovelcheco2.lume.core.media.motion.MotionPhotoParser
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.ByteArrayOutputStream

class MotionPhotoXmpTest {
    private fun segment(marker: Int, payload: ByteArray): ByteArray {
        val len = payload.size + 2
        return byteArrayOf(0xFF.toByte(), marker.toByte(), (len shr 8).toByte(), len.toByte()) + payload
    }

    private val soi = byteArrayOf(0xFF.toByte(), 0xD8.toByte())
    private val eoi = byteArrayOf(0xFF.toByte(), 0xD9.toByte())
    private val exif = segment(0xE1, "Exif\u0000\u0000II".toByteArray(Charsets.ISO_8859_1))
    private val still = soi + exif + segment(0xDB, ByteArray(5)) + segment(0xDA, ByteArray(4)) + byteArrayOf(0x12, 0x34) + eoi
    private val video = ByteArray(4) + "ftypisom".toByteArray() + ByteArray(3000) { (it * 7).toByte() }

    private fun assemble(jpeg: ByteArray, pts: Long): ByteArray = ByteArrayOutputStream().also { out ->
        MotionPhotoXmp.assemble(jpeg, video.size.toLong(), pts, out) { it.write(video) }
    }.toByteArray()

    @Test
    fun xmpDeclaresTheClipLengthAndKeyPhoto() {
        val info = MotionPhotoParser.parseXmp(MotionPhotoXmp.build(123_456, 1_100_000))!!
        assertEquals(123_456L, info.videoOffsetFromEnd)
        assertEquals(1_100_000L, info.presentationTimestampUs)
        assertEquals(-1L, MotionPhotoParser.parseXmp(MotionPhotoXmp.build(10, -5))!!.presentationTimestampUs)
    }

    @Test
    fun assembledFileParsesBackToTheNewClip() {
        val file = assemble(still, 900_000)
        val info = MotionPhotoParser.parse(ArrayByteSource(file))!!
        assertEquals(video.size.toLong(), info.videoOffsetFromEnd)
        assertEquals(900_000L, info.presentationTimestampUs)
        assertArrayEquals(video, file.copyOfRange(file.size - info.videoOffsetFromEnd.toInt(), file.size))
        // EXIF stays first and the XMP follows it; the still ends right before the clip.
        val xmpAt = 2 + exif.size
        assertEquals(0xE1, file[xmpAt + 1].toInt() and 0xFF)
        assertArrayEquals(JpegSplice.xmpSegment(file), file.copyOfRange(xmpAt, xmpAt + JpegSplice.xmpSegment(file)!!.size))
        assertEquals(file.size - video.size, JpegSplice.primaryEnd(file))
    }

    @Test
    fun bytesAfterTheEncodersEndOfImageAreDropped() {
        val file = assemble(still + "junk".toByteArray(), 0)
        assertEquals(file.size - video.size, JpegSplice.primaryEnd(file))
        assertEquals(video.size.toLong(), MotionPhotoParser.parse(ArrayByteSource(file))!!.videoOffsetFromEnd)
    }

    @Test
    fun segmentLengthCountsItself() {
        val seg = MotionPhotoXmp.segment("<x:xmpmeta/>")
        assertEquals(seg.size - 2, ((seg[2].toInt() and 0xFF) shl 8) or (seg[3].toInt() and 0xFF))
        assertNotNull(JpegSplice.xmpSegment(soi + seg + eoi))
    }
}
