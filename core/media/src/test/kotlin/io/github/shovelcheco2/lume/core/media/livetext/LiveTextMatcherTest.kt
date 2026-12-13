package io.github.shovelcheco2.lume.core.media.livetext

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LiveTextMatcherTest {
    @Test
    fun wholeWordOnly() {
        val text = sampleText("banana chips bananinha", "bananas")
        assertEquals(listOf(WordRange(0, 0)), LiveTextMatcher.match(text, "banana"))
        assertEquals(listOf(WordRange(0, 0), WordRange(3, 3)), LiveTextMatcher.match(text, "banana", prefixLast = true))
    }

    @Test
    fun foldsCaseAccentsAndPunctuation() {
        val text = sampleText("Ação, SÃO Paulo! e-mail")
        assertEquals(listOf(WordRange(0, 0)), LiveTextMatcher.match(text, "acao"))
        assertEquals(listOf(WordRange(1, 1)), LiveTextMatcher.match(text, "  Sao "))
        assertEquals(listOf(WordRange(3, 3)), LiveTextMatcher.match(text, "mail"))
    }

    @Test
    fun severalWordsMatchConsecutiveWords() {
        val text = sampleText("total a pagar", "pagar total a pagar")
        assertEquals(listOf(WordRange(0, 1), WordRange(4, 5)), LiveTextMatcher.match(text, "TOTAL a"))
        assertEquals(listOf(WordRange(1, 2), WordRange(5, 6)), LiveTextMatcher.match(text, "a pagar"))
        assertTrue(LiveTextMatcher.match(text, "total pagar").isEmpty())
    }

    @Test
    fun emptyQueryOrTextMatchesNothing() {
        assertTrue(LiveTextMatcher.match(sampleText("abc"), "  ").isEmpty())
        assertTrue(LiveTextMatcher.match(LiveText(1, 1, emptyList()), "abc").isEmpty())
    }

    @Test
    fun prefixMarksOnlyTheTypedCharacters() {
        val text = sampleText("banana chips bananinha")
        val hits = LiveTextMatcher.matchSelections(text, "bana", prefixLast = true)
        assertEquals(listOf(TextSelection.of(TextPos(0, 0), TextPos(0, 4)), TextSelection.of(TextPos(2, 0), TextPos(2, 4))), hits)
        assertEquals("bana", text.text(hits[0]))
    }

    @Test
    fun prefixCountsOriginalCharactersOfAccentedWords() {
        val text = sampleText("Café")
        val hit = LiveTextMatcher.matchSelections(text, "caf", prefixLast = true).single()
        assertEquals(TextSelection.of(TextPos(0, 0), TextPos(0, 3)), hit)
        assertEquals("Caf", text.text(hit))
    }

    @Test
    fun exactMatchMarksWholeWordsAndSkipsLongerOnes() {
        val text = sampleText("banana chips bananinha")
        assertEquals(listOf(TextSelection.of(TextPos(0, 0), TextPos(0, 6))), LiveTextMatcher.matchSelections(text, "banana"))
        val multi = LiveTextMatcher.matchSelections(text, "banana chi", prefixLast = true).single()
        assertEquals("banana chi", text.text(multi).replace('\n', ' '))
    }
}
