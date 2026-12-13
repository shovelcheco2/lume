package io.github.shovelcheco2.lume.core.media.livetext

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream
import kotlin.math.roundToInt

/**
 * Compact binary form kept in `live_text.data`: deflated, coordinates as unsigned 16-bit fractions (error below
 * 2e-5 of the image, far under a pixel). Bump [VERSION] when the layout changes; older rows are read again.
 */
object LiveTextCodec {
    const val VERSION = 1
    private const val MAX = 65535f

    fun encode(text: LiveText): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(DeflaterOutputStream(bytes, Deflater(Deflater.BEST_SPEED))).use { out ->
            out.writeInt(text.width)
            out.writeInt(text.height)
            out.writeInt(text.words.size)
            for (w in text.words) {
                out.writeInt(w.block)
                out.writeInt(w.line)
                out.writeUTF(w.text)
                writeQuad(out, w.quad)
                out.writeShort(w.chars.size)
                for (c in w.chars) {
                    out.writeUTF(c.text)
                    writeQuad(out, c.quad)
                }
            }
        }
        return bytes.toByteArray()
    }

    fun decode(data: ByteArray): LiveText = DataInputStream(InflaterInputStream(ByteArrayInputStream(data))).use { input ->
        val width = input.readInt()
        val height = input.readInt()
        val count = input.readInt()
        val words = ArrayList<LiveWord>(count)
        repeat(count) {
            val block = input.readInt()
            val line = input.readInt()
            val text = input.readUTF()
            val quad = readQuad(input)
            val chars = List(input.readUnsignedShort()) { LiveChar(input.readUTF(), readQuad(input)) }
            words += LiveWord(text, block, line, quad, chars)
        }
        LiveText(width, height, words)
    }

    private fun writeQuad(out: DataOutputStream, q: Quad) {
        for (p in q.points) {
            out.writeShort((p.x.coerceIn(0f, 1f) * MAX).roundToInt())
            out.writeShort((p.y.coerceIn(0f, 1f) * MAX).roundToInt())
        }
    }

    private fun readQuad(input: DataInputStream): Quad {
        fun point() = NormPoint(input.readUnsignedShort() / MAX, input.readUnsignedShort() / MAX)
        return Quad(point(), point(), point(), point())
    }
}
