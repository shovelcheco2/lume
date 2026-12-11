package io.github.shovelcheco2.lume.feature.search

import io.github.shovelcheco2.lume.core.media.search.SearchSuggestion

internal sealed interface SuggestionAction {
    data class OpenPerson(val personId: Long) : SuggestionAction
    data class Run(val text: String) : SuggestionAction
}

internal fun suggestionAction(s: SearchSuggestion, completion: String): SuggestionAction {
    val person = s.person
    return if (s.kind == SearchSuggestion.Kind.PERSON && person != null) {
        SuggestionAction.OpenPerson(person.id)
    } else {
        SuggestionAction.Run(completion)
    }
}
