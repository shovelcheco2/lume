package io.github.shovelcheco2.lume.core.media.livetext

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Point in the upright image, both axes 0..1 (x over the width, y over the height, origin top left). */
data class NormPoint(val x: Float, val y: Float)

/** Four corners in the order ML Kit reports them: top left, top right, bottom right, bottom left of the text's own frame. */
class Quad(val tl: NormPoint, val tr: NormPoint, val br: NormPoint, val bl: NormPoint) {
    val points: List<NormPoint> get() = listOf(tl, tr, br, bl)
    val left: Float get() = min(min(tl.x, tr.x), min(br.x, bl.x))
    val right: Float get() = max(max(tl.x, tr.x), max(br.x, bl.x))
    val top: Float get() = min(min(tl.y, tr.y), min(br.y, bl.y))
    val bottom: Float get() = max(max(tl.y, tr.y), max(br.y, bl.y))
    val centerX: Float get() = (tl.x + tr.x + br.x + bl.x) / 4f
    val centerY: Float get() = (tl.y + tr.y + br.y + bl.y) / 4f

    override fun equals(other: Any?) = other is Quad && points == other.points
    override fun hashCode() = points.hashCode()
    override fun toString() = "Quad($points)"
}

/** One character (ML Kit symbol, or an even slice of the word when symbols are missing). [text] is one or more UTF-16 units. */
class LiveChar(val text: String, val quad: Quad)

/**
 * One word. [block] and [line] are indices in ML Kit's reading order: [line] counts across the whole image, so two
 * words are on the same line when both [block] and [line] are equal. Invariant: [chars] joined equals [text].
 */
class LiveWord(
    val text: String,
    val block: Int,
    val line: Int,
    val quad: Quad,
    val chars: List<LiveChar>,
)

/** A caret between characters: [offset] 0 is before the first character of word [word], `chars.size` after the last. */
data class TextPos(val word: Int, val offset: Int) : Comparable<TextPos> {
    override fun compareTo(other: TextPos): Int = if (word != other.word) word.compareTo(other.word) else offset.compareTo(other.offset)
}

/** Selected text from [start] (inclusive) to [end] (exclusive), [start] never after [end]. */
class TextSelection private constructor(val start: TextPos, val end: TextPos) {
    val isEmpty: Boolean get() = start == end

    override fun equals(other: Any?) = other is TextSelection && start == other.start && end == other.end
    override fun hashCode() = start.hashCode() * 31 + end.hashCode()
    override fun toString() = "TextSelection($start..$end)"

    companion object {
        /** Orders the two carets, so a handle can be dragged past the other one. */
        fun of(a: TextPos, b: TextPos) = if (a <= b) TextSelection(a, b) else TextSelection(b, a)
    }
}

/** Matched words [first]..[last] (inclusive indices into [LiveText.words]). */
data class WordRange(val first: Int, val last: Int)

/**
 * Text found in one image, in reading order. All coordinates are normalized to the upright image (EXIF applied, the
 * orientation the viewer shows). [width] and [height] are the pixel size the text was recognized at; only their
 * ratio matters, and it is needed because rotated text is skewed in normalized space.
 */
class LiveText(val width: Int, val height: Int, val words: List<LiveWord>) {
    val isEmpty: Boolean get() = words.isEmpty()

    /** Every word, a space between words and a line break between lines. */
    fun allText(): String = text(all())

    fun all(): TextSelection =
        if (words.isEmpty()) TextSelection.of(TextPos(0, 0), TextPos(0, 0))
        else TextSelection.of(TextPos(0, 0), TextPos(words.lastIndex, words.last().chars.size))

    fun wordSelection(word: Int): TextSelection = TextSelection.of(TextPos(word, 0), TextPos(word, words[word].chars.size))

    fun wordsText(range: WordRange): String = text(TextSelection.of(TextPos(range.first, 0), TextPos(range.last, words[range.last].chars.size)))

    /** Words separated by a space, a line break where the line (or block) changes; partial first and last words are cut by character. */
    fun text(selection: TextSelection): String {
        if (words.isEmpty() || selection.isEmpty) return ""
        val out = StringBuilder()
        var previous: LiveWord? = null
        for (i in selection.start.word..min(selection.end.word, words.lastIndex)) {
            val word = words[i]
            val from = if (i == selection.start.word) selection.start.offset else 0
            val to = if (i == selection.end.word) selection.end.offset else word.chars.size
            if (to <= from) continue
            if (previous != null) out.append(if (previous.block == word.block && previous.line == word.line) ' ' else '\n')
            for (c in from until to) out.append(word.chars[c].text)
            previous = word
        }
        return out.toString()
    }

    /** One quad per word for the whole words of [range], for highlights. */
    fun wordQuads(range: WordRange): List<Quad> = (range.first..range.last).map { words[it].quad }

    /** Like [wordQuads] but consecutive words on one line are joined into one quad. */
    fun lineQuads(range: WordRange): List<Quad> =
        selectionQuads(TextSelection.of(TextPos(range.first, 0), TextPos(range.last, words[range.last].chars.size)))

    /** One quad per line of [selection], cut at the selected characters, for the selection fill. */
    fun selectionQuads(selection: TextSelection): List<Quad> {
        val out = ArrayList<Quad>()
        var open: Quad? = null
        var openWord: LiveWord? = null
        for (i in selection.start.word..min(selection.end.word, words.lastIndex)) {
            val word = words[i]
            val from = if (i == selection.start.word) selection.start.offset else 0
            val to = if (i == selection.end.word) selection.end.offset else word.chars.size
            if (to <= from) continue
            val piece = Quad(word.chars[from].quad.tl, word.chars[to - 1].quad.tr, word.chars[to - 1].quad.br, word.chars[from].quad.bl)
            val prior = open
            open = if (prior != null && openWord!!.block == word.block && openWord.line == word.line) {
                Quad(prior.tl, piece.tr, piece.br, prior.bl)
            } else {
                prior?.let(out::add)
                piece
            }
            openWord = word
        }
        open?.let(out::add)
        return out
    }

    /** Top and bottom end of the caret line at [pos], for drawing a selection handle. */
    fun caret(pos: TextPos): Pair<NormPoint, NormPoint> {
        val word = words[pos.word]
        return if (pos.offset >= word.chars.size) word.chars.last().quad.let { it.tr to it.br }
        else word.chars[pos.offset].quad.let { it.tl to it.bl }
    }

    /**
     * Word under or within [slopPx] pixels of the point (in pixels of this image, so the same distance on screen at
     * any zoom is the caller's conversion), nearest first; null when no word is that close.
     */
    fun wordAt(x: Float, y: Float, slopPx: Float = 0f): Int? {
        var best = -1
        var bestDist = Float.MAX_VALUE
        for (i in words.indices) {
            val d = distancePx(words[i].quad, x, y)
            if (d < bestDist) { bestDist = d; best = i }
        }
        return best.takeIf { it >= 0 && bestDist <= slopPx }
    }

    /** Character under or within [slopPx] of the point, as the caret before it, or null when nothing is that close. */
    fun charAt(x: Float, y: Float, slopPx: Float = 0f): TextPos? {
        val w = wordAt(x, y, slopPx) ?: return null
        val chars = words[w].chars
        var best = 0
        var bestDist = Float.MAX_VALUE
        for (i in chars.indices) {
            val d = distancePx(chars[i].quad, x, y)
            if (d < bestDist) { bestDist = d; best = i }
        }
        return TextPos(w, best)
    }

    /** Caret nearest to the point anywhere in the image (no slop), for dragging selection handles. Null when there is no text. */
    fun nearestCaret(x: Float, y: Float): TextPos? {
        val w = wordAt(x, y, Float.MAX_VALUE) ?: return null
        val word = words[w]
        val px = x * width
        val py = y * height
        val ax = (word.quad.tr.x - word.quad.tl.x) * width
        val ay = (word.quad.tr.y - word.quad.tl.y) * height
        fun along(cx: Float, cy: Float) = (cx * width - px) * ax + (cy * height - py) * ay
        // Past a character's centre along the baseline direction means the caret goes after it.
        var offset = 0
        for (i in word.chars.indices) {
            val q = word.chars[i].quad
            if (along(q.centerX, q.centerY) < 0f) offset = i + 1
        }
        return TextPos(w, offset)
    }

    private fun distancePx(q: Quad, x: Float, y: Float): Float {
        val p = q.points
        val px = x * width
        val py = y * height
        var inside = true
        var sign = 0
        var best = Float.MAX_VALUE
        for (i in 0..3) {
            val a = p[i]
            val b = p[(i + 1) % 4]
            val ax = a.x * width
            val ay = a.y * height
            val bx = b.x * width
            val by = b.y * height
            val cross = (bx - ax) * (py - ay) - (by - ay) * (px - ax)
            val s = if (cross > 0f) 1 else if (cross < 0f) -1 else 0
            if (s != 0) {
                if (sign == 0) sign = s else if (sign != s) inside = false
            }
            best = min(best, segmentDistance(px, py, ax, ay, bx, by))
        }
        return if (inside) 0f else best
    }

    private fun segmentDistance(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax
        val dy = by - ay
        val len2 = dx * dx + dy * dy
        val t = if (len2 == 0f) 0f else (((px - ax) * dx + (py - ay) * dy) / len2).coerceIn(0f, 1f)
        return hypot(px - (ax + t * dx), py - (ay + t * dy))
    }
}
