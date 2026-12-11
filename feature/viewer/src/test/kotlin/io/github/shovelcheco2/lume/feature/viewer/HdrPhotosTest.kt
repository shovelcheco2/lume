package io.github.shovelcheco2.lume.feature.viewer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HdrPhotosTest {
    private fun bytes(text: String) = ByteArray(64) + text.toByteArray(Charsets.US_ASCII) + ByteArray(64)

    @Test
    fun ultraHdrXmpIsFound() = assertTrue(HdrPhotos.containsMarker(bytes("<x hdrgm:Version=\"1.0\"/>")))

    @Test
    fun isoGainMapIsFound() = assertTrue(HdrPhotos.containsMarker(bytes("urn:iso:std:iso:ts:21496:-1")))

    @Test
    fun plainJpegIsNot() = assertFalse(HdrPhotos.containsMarker(bytes("Exif MM http://ns.adobe.com/xap/1.0/")))

    @Test
    fun markerPastTheReadLengthIsIgnored() {
        val data = bytes("hdrgm:Version")
        assertFalse(HdrPhotos.containsMarker(data, 60))
    }
}
