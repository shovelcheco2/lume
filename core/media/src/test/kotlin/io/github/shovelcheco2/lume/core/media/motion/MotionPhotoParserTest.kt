package io.github.shovelcheco2.lume.core.media.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class MotionPhotoParserTest {

    private val mp4 = ByteArray(24 + 1000).also {
        byteArrayOf(0, 0, 0, 24).copyInto(it, 0)
        "ftypmp42".toByteArray().copyInto(it, 4)
    }

    private fun jpeg(xmp: String?, fillerBytes: Int = 2000): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0xFF.toByte(), 0xD8.toByte()))
        if (xmp != null) {
            val payload = "http://ns.adobe.com/xap/1.0/\u0000".toByteArray() + xmp.toByteArray()
            out.write(byteArrayOf(0xFF.toByte(), 0xE1.toByte()))
            out.write(byteArrayOf(((payload.size + 2) shr 8).toByte(), (payload.size + 2).toByte()))
            out.write(payload)
        }
        out.write(ByteArray(fillerBytes) { 0x55 })
        out.write(byteArrayOf(0xFF.toByte(), 0xD9.toByte()))
        return out.toByteArray()
    }

    private fun xmpV1(length: Int, padding: Int = 0) = """
        <x:xmpmeta xmlns:x="adobe:ns:meta/"><rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
        <rdf:Description rdf:about="" xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
          xmlns:Container="http://ns.google.com/photos/1.0/container/"
          xmlns:Item="http://ns.google.com/photos/1.0/container/item/"
          GCamera:MotionPhoto="1" GCamera:MotionPhotoVersion="1"
          GCamera:MotionPhotoPresentationTimestampUs="1234567">
          <Container:Directory><rdf:Seq>
            <rdf:li rdf:parseType="Resource"><Container:Item Item:Mime="image/jpeg" Item:Semantic="Primary" Item:Length="0" Item:Padding="0"/></rdf:li>
            <rdf:li rdf:parseType="Resource"><Container:Item Item:Mime="video/mp4" Item:Semantic="MotionPhoto" Item:Length="$length" Item:Padding="$padding"/></rdf:li>
          </rdf:Seq></Container:Directory>
        </rdf:Description></rdf:RDF></x:xmpmeta>
    """.trimIndent()

    @Test
    fun googleMotionPhotoV1() {
        val file = jpeg(xmpV1(mp4.size)) + mp4
        val info = MotionPhotoParser.parse(ArrayByteSource(file))
        assertNotNull(info)
        assertEquals(mp4.size.toLong(), info!!.videoOffsetFromEnd)
        assertEquals(1234567L, info.presentationTimestampUs)
    }

    @Test
    fun cameraPrefixAndElementSyntaxAreAccepted() {
        val xmp = """
            <x:xmpmeta xmlns:x="adobe:ns:meta/"><rdf:Description>
            <Camera:MotionPhoto>1</Camera:MotionPhoto>
            <Container:Item Item:Semantic="MotionPhoto" Item:Length="${mp4.size}"/>
            </rdf:Description></x:xmpmeta>
        """.trimIndent()
        val info = MotionPhotoParser.parse(ArrayByteSource(jpeg(xmp) + mp4))
        assertEquals(mp4.size.toLong(), info!!.videoOffsetFromEnd)
        assertEquals(-1L, info.presentationTimestampUs)
    }

    @Test
    fun legacyMicroVideo() {
        val xmp = """
            <x:xmpmeta xmlns:x="adobe:ns:meta/"><rdf:Description
              GCamera:MicroVideo="1" GCamera:MicroVideoVersion="1"
              GCamera:MicroVideoOffset="${mp4.size}" GCamera:MicroVideoPresentationTimestampUs="500000"/></x:xmpmeta>
        """.trimIndent()
        val info = MotionPhotoParser.parse(ArrayByteSource(jpeg(xmp) + mp4))
        assertEquals(mp4.size.toLong(), info!!.videoOffsetFromEnd)
        assertEquals(500000L, info.presentationTimestampUs)
    }

    @Test
    fun declaredOffsetIsSnappedToTheActualVideoStart() {
        // Writer counted 8 bytes of padding that are not in the file.
        val file = jpeg(xmpV1(mp4.size, padding = 8)) + mp4
        val info = MotionPhotoParser.parse(ArrayByteSource(file))
        assertEquals(mp4.size.toLong(), info!!.videoOffsetFromEnd)
    }

    @Test
    fun flagWithoutVideoIsRejected() {
        val file = jpeg(xmpV1(mp4.size))
        assertNull(MotionPhotoParser.parse(ArrayByteSource(file)))
    }

    @Test
    fun motionPhotoZeroIsNotAMotionPhoto() {
        val xmp = xmpV1(mp4.size).replace("GCamera:MotionPhoto=\"1\"", "GCamera:MotionPhoto=\"0\"")
        assertNull(MotionPhotoParser.parseXmp(MotionPhotoParser.extractXmp(xmp.toByteArray())!!))
    }

    @Test
    fun plainJpegHasNoVideo() {
        assertNull(MotionPhotoParser.parse(ArrayByteSource(jpeg(null))))
        val otherXmp = "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\"><rdf:Description xmp:Rating=\"5\"/></x:xmpmeta>"
        assertNull(MotionPhotoParser.parse(ArrayByteSource(jpeg(otherXmp))))
    }

    @Test
    fun samsungSefTrailer() {
        val image = jpeg(null)
        val name = "MotionPhoto_Data".toByteArray()
        val block = le16(0) + le16(0x0a30) + le32(name.size) + name + mp4
        val blockStart = image.size
        val sefhStart = blockStart + block.size
        val dir = "SEFH".toByteArray() + le32(106) + le32(1) +
            le16(0) + le16(0x0a30) + le32(sefhStart - blockStart) + le32(block.size)
        val file = image + block + dir + le32(dir.size) + "SEFT".toByteArray()

        val info = MotionPhotoParser.parse(ArrayByteSource(file))

        assertNotNull(info)
        val videoStart = file.size - info!!.videoOffsetFromEnd
        assertEquals((blockStart + 8 + name.size).toLong(), videoStart)
        assertEquals("ftyp", String(file, videoStart.toInt() + 4, 4))
    }

    @Test
    fun samsungTrailerWithoutMotionBlockIsIgnored() {
        val image = jpeg(null)
        val name = "Image_UTC_Data".toByteArray()
        val block = le16(0) + le16(0x0a01) + le32(name.size) + name + "1700000000000".toByteArray()
        val sefhStart = image.size + block.size
        val dir = "SEFH".toByteArray() + le32(106) + le32(1) +
            le16(0) + le16(0x0a01) + le32(sefhStart - image.size) + le32(block.size)
        val file = image + block + dir + le32(dir.size) + "SEFT".toByteArray()
        assertNull(MotionPhotoParser.parse(ArrayByteSource(file)))
    }

    private fun le32(v: Int) = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()
    private fun le16(v: Int) = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(v.toShort()).array()
}
