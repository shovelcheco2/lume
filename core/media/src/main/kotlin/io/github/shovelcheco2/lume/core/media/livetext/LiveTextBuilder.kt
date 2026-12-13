package io.github.shovelcheco2.lume.core.media.livetext

import android.graphics.Point
import android.graphics.Rect
import com.google.mlkit.vision.text.Text

internal object LiveTextBuilder {
    /** [width] and [height] are the pixels of the bitmap that was recognized (already upright). */
    fun from(result: Text, width: Int, height: Int): LiveText {
        val words = ArrayList<LiveWord>()
        var line = 0
        result.textBlocks.forEachIndexed { blockIndex, block ->
            for (l in block.lines) {
                var any = false
                for (element in l.elements) {
                    val text = element.text
                    val quad = quadOf(element.cornerPoints, element.boundingBox, width, height) ?: continue
                    if (text.isBlank()) continue
                    val symbols = element.symbols
                    val symbolChars = symbols.mapNotNull { s ->
                        quadOf(s.cornerPoints, s.boundingBox, width, height)?.let { LiveChar(s.text, it) }
                    }
                    // Symbols that do not add up to the word's text would misplace every selection offset.
                    val chars = if (symbolChars.size == symbols.size && symbolChars.isNotEmpty() &&
                        symbolChars.joinToString("") { it.text } == text
                    ) symbolChars else interpolate(text, quad)
                    words += LiveWord(text, blockIndex, line, quad, chars)
                    any = true
                }
                if (any) line++
            }
        }
        return LiveText(width, height, words)
    }

    /** Splits the word's frame into one equal slice per code point, along its own baseline so rotation is kept. */
    fun interpolate(text: String, quad: Quad): List<LiveChar> {
        val parts = text.codePoints().toArray().map { String(Character.toChars(it)) }
        val n = parts.size
        fun lerp(a: NormPoint, b: NormPoint, t: Float) = NormPoint(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
        return parts.mapIndexed { i, s ->
            val t0 = i / n.toFloat()
            val t1 = (i + 1) / n.toFloat()
            LiveChar(s, Quad(lerp(quad.tl, quad.tr, t0), lerp(quad.tl, quad.tr, t1), lerp(quad.bl, quad.br, t1), lerp(quad.bl, quad.br, t0)))
        }
    }

    private fun quadOf(corners: Array<Point>?, box: Rect?, width: Int, height: Int): Quad? {
        fun n(x: Int, y: Int) = NormPoint((x.toFloat() / width).coerceIn(0f, 1f), (y.toFloat() / height).coerceIn(0f, 1f))
        if (corners != null && corners.size == 4) {
            return Quad(n(corners[0].x, corners[0].y), n(corners[1].x, corners[1].y), n(corners[2].x, corners[2].y), n(corners[3].x, corners[3].y))
        }
        box ?: return null
        return Quad(n(box.left, box.top), n(box.right, box.top), n(box.right, box.bottom), n(box.left, box.bottom))
    }
}
