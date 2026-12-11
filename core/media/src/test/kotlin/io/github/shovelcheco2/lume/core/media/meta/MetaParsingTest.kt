package io.github.shovelcheco2.lume.core.media.meta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaParsingTest {
    @Test
    fun iso6709() {
        assertEquals(37.4219 to -122.084, MetaParsing.parseIso6709("+37.4219-122.0840/"))
        assertEquals(-23.5505 to -46.6333, MetaParsing.parseIso6709("-23.5505-046.6333+760.0/"))
        assertNull(MetaParsing.parseIso6709("+00.0000+000.0000/"))
        assertNull(MetaParsing.parseIso6709("garbage"))
        assertNull(MetaParsing.parseIso6709(null))
    }

    @Test
    fun frontLens() {
        assertTrue(MetaParsing.isFrontLens("iPhone 13 front camera 2.71mm f/2.2"))
        assertTrue(MetaParsing.isFrontLens("Galaxy S23 Front Camera"))
        assertFalse(MetaParsing.isFrontLens("iPhone 13 back dual wide camera 5.1mm f/1.6"))
        assertFalse(MetaParsing.isFrontLens(null))
    }

    @Test
    fun animatedWebp() {
        fun header(flags: Int) = "RIFF____WEBPVP8X____".toByteArray(Charsets.US_ASCII) + byteArrayOf(flags.toByte())
        assertTrue(MetaParsing.isAnimatedWebp(header(0x02)))
        assertFalse(MetaParsing.isAnimatedWebp(header(0x10)))
        assertFalse(MetaParsing.isAnimatedWebp("RIFF____WEBPVP8 ____x".toByteArray(Charsets.US_ASCII)))
        assertFalse(MetaParsing.isAnimatedWebp(ByteArray(4)))
    }
}
