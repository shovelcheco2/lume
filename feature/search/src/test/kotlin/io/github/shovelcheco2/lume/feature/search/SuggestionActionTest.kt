package io.github.shovelcheco2.lume.feature.search

import io.github.shovelcheco2.lume.core.media.people.Person
import io.github.shovelcheco2.lume.core.media.search.SearchSuggestion
import org.junit.Assert.assertEquals
import org.junit.Test

class SuggestionActionTest {
    @Test
    fun personOpensTheirSet() {
        val person = Person(7, "Ana", isFavorite = false, isMe = false, isPet = false, photoCount = 3, face = null)
        val s = SearchSuggestion(SearchSuggestion.Kind.PERSON, "Ana ", 3, title = "Ana", person = person)
        assertEquals(SuggestionAction.OpenPerson(7), suggestionAction(s, "Ana "))
    }

    @Test
    fun placeRunsTheCompletedSearch() {
        val s = SearchSuggestion(SearchSuggestion.Kind.PLACE, "Lisboa ", 5, title = "Lisboa")
        assertEquals(SuggestionAction.Run("Lisboa "), suggestionAction(s, "Lisboa "))
    }
}
