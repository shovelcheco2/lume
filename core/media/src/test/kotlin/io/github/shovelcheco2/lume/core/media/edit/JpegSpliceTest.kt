package io.github.shovelcheco2.lume.core.media.edit

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JpegSpliceTest {

    private fun segment(marker: Int, payload: ByteArray): ByteArray {
        val len = payload.size + 2
        return byteArrayOf(0xFF.toByte(), marker.toByte(), (len shr 8).toByte(), len.toByte()) + payload
    }

    private val xmpPayload = "http://ns.adobe.com/xap/1.0/\u0000<x:xmpmeta/>".toByteArray(Charsets.ISO_8859_1)
    private val exif = segment(0xE1, "Exif\u0000\u0000II".toByteArray(Charsets.ISO_8859_1))
    private val xmp = segment(0xE1, xmpPayload)
    private val dqt = segment(0xDB, ByteArray(5))
    private val sos = segment(0xDA, ByteArray(4))
    // Entropy data with a stuffed 0xFF00 and a restart marker, neither of which ends the scan.
    private val scan = byteArrayOf(0x12, 0xFF.toByte(), 0x00, 0x34, 0xFF.toByte(), 0xD3.toByte(), 0x56)
    private val soi = byteArrayOf(0xFF.toByte(), 0xD8.toByte())
    private val eoi = byteArrayOf(0xFF.toByte(), 0xD9.toByte())

    private val primary = soi + exif + xmp + dqt + sos + scan + eoi
    private val video = "ftypmp42-video-bytes".toByteArray()

    @Test
    fun findsThePrimaryEndBeforeTheTrailer() {
        assertEquals(primary.size, JpegSplice.primaryEnd(primary + video))
        assertEquals(-1, JpegSplice.primaryEnd(video))
    }

    @Test
    fun extractsTheXmpSegment() {
        assertArrayEquals(xmp, JpegSplice.xmpSegment(primary))
        assertNull(JpegSplice.xmpSegment(soi + exif + dqt + sos + scan + eoi))
    }

    @Test
    fun insertsAfterTheLeadingAppSegments() {
        val rendered = soi + exif + dqt + sos + scan + eoi
        assertEquals(2 + exif.size, JpegSplice.insertionPoint(rendered))
        assertEquals(2, JpegSplice.insertionPoint(soi + dqt + sos + scan + eoi))
    }
}
