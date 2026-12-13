package io.github.shovelcheco2.lume.feature.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HighlightQueryTest {
    @Test
    fun photosResultsPassTheTypedWords() {
        assertEquals("salmao fresco", highlightQueryFor(ResultList.PHOTOS, listOf("salmao", "fresco")))
    }

    @Test
    fun collectionOfPhotosWithTextOpensWithoutHighlight() {
        assertNull(highlightQueryFor(ResultList.TEXT, listOf("banana")))
    }

    @Test
    fun noWordsNoHighlight() {
        assertNull(highlightQueryFor(ResultList.PHOTOS, emptyList()))
    }
}
