package io.github.shovelcheco2.lume.core.media.livetext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Lines of words laid out left to right, 100 px per word slot, 20 px per line, in a 1000 x 400 image. */
internal fun sampleText(vararg lines: String, block: (Int) -> Int = { 0 }): LiveText {
    val words = ArrayList<LiveWord>()
    lines.forEachIndexed { li, line ->
        line.split(' ').forEachIndexed { wi, w ->
            val left = (wi * 100) / 1000f
            val right = (wi * 100 + 8 * w.length) / 1000f
            val top = (li * 40) / 400f
            val bottom = (li * 40 + 20) / 400f
            val quad = Quad(NormPoint(left, top), NormPoint(right, top), NormPoint(right, bottom), NormPoint(left, bottom))
            words += LiveWord(w, block(li), li, quad, LiveTextBuilder.interpolate(w, quad))
        }
    }
    return LiveText(1000, 400, words)
}

@RunWith(RobolectricTestRunner::class)
class LiveTextTest {
    @Test
    fun codecRoundTripKeepsEverything() {
        val text = sampleText("Olá mundo", "R\$ 42,50 ação", block = { it })
        val back = LiveTextCodec.decode(LiveTextCodec.encode(text))
        assertEquals(text.width, back.width)
        assertEquals(text.height, back.height)
        assertEquals(text.words.size, back.words.size)
        text.words.zip(back.words).forEach { (a, b) ->
            assertEquals(a.text, b.text)
            assertEquals(a.block, b.block)
            assertEquals(a.line, b.line)
            assertEquals(a.chars.joinToString("") { it.text }, b.chars.joinToString("") { it.text })
            a.quad.points.zip(b.quad.points).forEach { (p, q) ->
                assertEquals(p.x, q.x, 1e-4f)
                assertEquals(p.y, q.y, 1e-4f)
            }
        }
        assertEquals(text.allText(), back.allText())
    }

    @Test
    fun codecKeepsRotatedCorners() {
        val quad = Quad(NormPoint(0.1f, 0.2f), NormPoint(0.5f, 0.3f), NormPoint(0.49f, 0.4f), NormPoint(0.09f, 0.3f))
        val text = LiveText(800, 600, listOf(LiveWord("ab", 0, 0, quad, LiveTextBuilder.interpolate("ab", quad))))
        val back = LiveTextCodec.decode(LiveTextCodec.encode(text)).words.single()
        assertEquals(0.3f, back.quad.tr.y, 1e-4f)
        assertEquals(0.09f, back.quad.bl.x, 1e-4f)
    }

    @Test
    fun interpolationSplitsAlongTheBaselineByCodePoint() {
        val quad = Quad(NormPoint(0f, 0f), NormPoint(0.4f, 0.2f), NormPoint(0.4f, 0.3f), NormPoint(0f, 0.1f))
        val chars = LiveTextBuilder.interpolate("a😀bc", quad)
        assertEquals(listOf("a", "😀", "b", "c"), chars.map { it.text })
        assertEquals(0.1f, chars[1].quad.tl.x, 1e-5f)
        assertEquals(0.05f, chars[1].quad.tl.y, 1e-5f)
        assertEquals(0.4f, chars.last().quad.tr.x, 1e-5f)
    }

    @Test
    fun allTextBreaksLinesAndBlocks() {
        val text = sampleText("um dois", "tres", "quatro cinco", block = { if (it < 2) 0 else 1 })
        assertEquals("um dois\ntres\nquatro cinco", text.allText())
        assertEquals("", LiveText(10, 10, emptyList()).allText())
    }

    @Test
    fun selectionCutsByCharacterAndHonoursOrder() {
        val text = sampleText("hello world", "second line")
        val sel = TextSelection.of(TextPos(1, 2), TextPos(2, 3))
        assertEquals("rld\nsec", text.text(sel))
        assertEquals(sel, TextSelection.of(TextPos(2, 3), TextPos(1, 2)))
        assertEquals("world", text.text(text.wordSelection(1)))
        assertEquals("", text.text(TextSelection.of(TextPos(0, 1), TextPos(0, 1))))
        assertEquals("hello world", text.wordsText(WordRange(0, 1)))
    }

    @Test
    fun selectionQuadsJoinWordsOnALine() {
        val text = sampleText("hello world", "second")
        val quads = text.selectionQuads(TextSelection.of(TextPos(0, 0), TextPos(2, 6)))
        assertEquals(2, quads.size)
        assertEquals(0f, quads[0].left, 1e-5f)
        assertEquals(text.words[1].quad.right, quads[0].right, 1e-5f)
        assertEquals(text.words[2].quad.right, quads[1].right, 1e-5f)
        assertEquals(1, text.lineQuads(WordRange(0, 1)).size)
        assertEquals(2, text.wordQuads(WordRange(0, 1)).size)
    }

    @Test
    fun hitTestingFindsWordCharAndCaret() {
        val text = sampleText("hello world", "second line")
        // "world" starts at x=100px, 8 px per char, line 0 spans y 0..20.
        assertEquals(1, text.wordAt(0.12f, 0.025f))
        assertNull(text.wordAt(0.9f, 0.9f))
        assertEquals(1, text.wordAt(0.12f, 0.06f, slopPx = 5f))
        assertNull(text.wordAt(0.12f, 0.06f, slopPx = 2f))
        assertEquals(TextPos(1, 2), text.charAt(0.1f + 17f / 1000f, 0.025f))
        assertNull(text.charAt(0.9f, 0.9f, slopPx = 5f))
        assertEquals(TextPos(1, 0), text.nearestCaret(0.099f, 0.025f))
        assertEquals(TextPos(1, 5), text.nearestCaret(0.2f, 0.025f))
        assertEquals(TextPos(2, 3), text.nearestCaret(0.024f, 0.12f))
        assertNull(LiveText(10, 10, emptyList()).nearestCaret(0.5f, 0.5f))
    }

    @Test
    fun hitTestingFollowsRotatedText() {
        // Text running down at 90 degrees in a tall image: its width is vertical.
        val quad = Quad(NormPoint(0.6f, 0.1f), NormPoint(0.6f, 0.5f), NormPoint(0.5f, 0.5f), NormPoint(0.5f, 0.1f))
        val text = LiveText(500, 1000, listOf(LiveWord("abcd", 0, 0, quad, LiveTextBuilder.interpolate("abcd", quad))))
        assertEquals(0, text.wordAt(0.55f, 0.3f))
        assertEquals(TextPos(0, 2), text.charAt(0.55f, 0.35f))
        assertEquals(TextPos(0, 4), text.nearestCaret(0.55f, 0.9f))
        assertEquals(TextPos(0, 0), text.nearestCaret(0.55f, 0.0f))
    }
}
