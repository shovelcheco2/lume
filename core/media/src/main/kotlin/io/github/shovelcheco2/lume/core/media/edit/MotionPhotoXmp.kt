package io.github.shovelcheco2.lume.core.media.edit

import java.io.OutputStream

/**
 * Writes a Motion Photo in Google's v1 container format: a new XMP segment whose `Container:Directory` gives the MP4's
 * length, then the MP4 right after the still's end of image. Used when the clip itself changed (trimmed, muted, new
 * key photo), so offsets from the original file no longer hold. Samsung and legacy MicroVideo files come out in this
 * format too, which every current reader understands.
 */
object MotionPhotoXmp {
    private val XMP_HEADER = "http://ns.adobe.com/xap/1.0/\u0000".toByteArray(Charsets.ISO_8859_1)

    fun build(videoLength: Long, presentationUs: Long): String = buildString {
        append("<?xpacket begin=\"﻿\" id=\"W5M0MpCehiHzreSzNTczkc9d\"?>")
        append("<x:xmpmeta xmlns:x=\"adobe:ns:meta/\">")
        append("<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">")
        append("<rdf:Description rdf:about=\"\"")
        append(" xmlns:GCamera=\"http://ns.google.com/photos/1.0/camera/\"")
        append(" xmlns:Container=\"http://ns.google.com/photos/1.0/container/\"")
        append(" xmlns:Item=\"http://ns.google.com/photos/1.0/container/item/\"")
        append(" GCamera:MotionPhoto=\"1\"")
        append(" GCamera:MotionPhotoVersion=\"1\"")
        append(" GCamera:MotionPhotoPresentationTimestampUs=\"${if (presentationUs < 0) -1 else presentationUs}\">")
        append("<Container:Directory><rdf:Seq>")
        append("<rdf:li rdf:parseType=\"Resource\">")
        append("<Container:Item Item:Mime=\"image/jpeg\" Item:Semantic=\"Primary\" Item:Length=\"0\" Item:Padding=\"0\"/>")
        append("</rdf:li>")
        append("<rdf:li rdf:parseType=\"Resource\">")
        append("<Container:Item Item:Mime=\"video/mp4\" Item:Semantic=\"MotionPhoto\" Item:Length=\"$videoLength\" Item:Padding=\"0\"/>")
        append("</rdf:li>")
        append("</rdf:Seq></Container:Directory>")
        append("</rdf:Description></rdf:RDF></x:xmpmeta>")
        append("<?xpacket end=\"w\"?>")
    }

    fun segment(xmp: String): ByteArray {
        val body = XMP_HEADER + xmp.toByteArray(Charsets.UTF_8)
        val length = body.size + 2
        require(length <= 0xFFFF) { "XMP too large for one segment" }
        return byteArrayOf(0xFF.toByte(), 0xE1.toByte(), (length shr 8).toByte(), length.toByte()) + body
    }

    fun assemble(jpeg: ByteArray, videoLength: Long, presentationUs: Long, out: OutputStream, writeVideo: (OutputStream) -> Unit) {
        val end = JpegSplice.primaryEnd(jpeg)
        require(end > 0) { "not a JPEG" }
        val at = JpegSplice.insertionPoint(jpeg)
        out.write(jpeg, 0, at)
        out.write(segment(build(videoLength, presentationUs)))
        // Anything a JPEG encoder left after EOI would sit between the still and the clip and break the offsets.
        out.write(jpeg, at, end - at)
        writeVideo(out)
    }
}
