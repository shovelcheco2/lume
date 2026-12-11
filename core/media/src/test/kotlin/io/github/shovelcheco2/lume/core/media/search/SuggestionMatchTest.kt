package io.github.shovelcheco2.lume.core.media.search

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionMatchTest {
    @Test
    fun firstWordHasNoHeadToMatch() {
        assertTrue(SearchText.matchesHead("vinicius silva", SearchText.tokens("").dropLast(0)))
    }

    @Test
    fun earlierWordsMustAppearInName() {
        val name = SearchText.fold("Vinícius Silva")
        assertTrue(SearchText.matchesHead(name, listOf("vin")))
        assertFalse(SearchText.matchesHead(name, listOf("ana")))
    }
}
