package io.github.shovelcheco2.lume.feature.search

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.shovelcheco2.lume.core.media.collections.CollectionsRepository
import io.github.shovelcheco2.lume.core.media.collections.SmartCollection
import io.github.shovelcheco2.lume.core.media.memories.MemoriesRepository
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.SortOrder
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.core.media.search.IndexProgress
import io.github.shovelcheco2.lume.core.media.search.PlaceGroup
import io.github.shovelcheco2.lume.core.media.search.SearchRepository
import io.github.shovelcheco2.lume.core.media.search.SearchResults
import io.github.shovelcheco2.lume.core.media.search.SearchSuggestion
import io.github.shovelcheco2.lume.core.media.search.SearchText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class SearchMemory(val id: Long, val title: String, val subtitle: String?, val cover: MediaItem?)

@Immutable
data class TypeCount(val smart: SmartCollection, val count: Int)

@Immutable
data class SearchUi(
    val text: String = "",
    val results: SearchResults? = null,
    val suggestions: List<SearchSuggestion> = emptyList(),
    val recent: List<String> = emptyList(),
    val places: List<PlaceGroup> = emptyList(),
    val memories: List<SearchMemory> = emptyList(),
    val types: List<TypeCount> = emptyList(),
    val progress: IndexProgress? = null,
) {
    val searching: Boolean get() = SearchText.fold(text).isNotEmpty()
}

interface SearchCallbacks {
    fun setText(text: String) {}
    fun commit() {}
    fun clearRecent() {}
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val search: SearchRepository,
    private val media: MediaRepository,
    collections: CollectionsRepository,
    memories: MemoriesRepository,
) : ViewModel(), SearchCallbacks {
    private val text: StateFlow<String> = savedState.getStateFlow(KEY_TEXT, "")

    // Typing fires a query per key; waiting a moment keeps the grid from flickering through every prefix.
    private val settled: Flow<String> = text.debounce { if (it.isBlank()) 0L else DEBOUNCE_MS }.distinctUntilChanged()

    private val results: Flow<SearchResults?> = settled.mapLatest { t ->
        if (SearchText.fold(t).isEmpty()) null else search.results(t)
    }.flowOn(Dispatchers.IO).onStart { emit(null) }

    private val suggestions: Flow<List<SearchSuggestion>> = settled.mapLatest { t ->
        if (SearchText.fold(t).isEmpty()) emptyList() else search.suggestions(t)
    }.flowOn(Dispatchers.IO).onStart { emit(emptyList()) }

    private val memoryCards: Flow<List<SearchMemory>> = memories.memories().mapLatest { list ->
        val shown = list.take(MEMORY_LIMIT)
        val covers = media.getAll(shown.mapNotNull { it.coverId }).associateBy { it.id }
        shown.map { SearchMemory(it.id, it.title, it.subtitle, it.coverId?.let(covers::get)) }
    }.flowOn(Dispatchers.IO).onStart { emit(emptyList()) }

    private val typeCounts: Flow<List<TypeCount>> = collections.smartCounts().map { counts ->
        SUGGESTED_TYPES.map { TypeCount(it, counts[it]) }.filter { it.count > 0 }
    }.onStart { emit(emptyList()) }

    val ui: StateFlow<SearchUi> = combine(
        combine(text, results, suggestions, ::Triple),
        combine(search.recent().onStart { emit(emptyList()) }, search.places().onStart { emit(emptyList()) }, ::Pair),
        memoryCards,
        typeCounts,
        search.progress().map<IndexProgress, IndexProgress?> { it }.onStart { emit(null) },
    ) { (t, r, s), (recent, places), mem, types, progress ->
        // Results for an older text stay up until the new ones arrive, like iOS.
        SearchUi(t, r, s, recent, places.take(PLACE_LIMIT), mem, types, progress)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUi(text = text.value))

    val photos: Flow<PagingData<MediaItem>> = pagedFor(ocrOnly = false)

    val textPhotos: Flow<PagingData<MediaItem>> = pagedFor(ocrOnly = true)

    private fun pagedFor(ocrOnly: Boolean): Flow<PagingData<MediaItem>> = settled
        .map { t -> search.parse(t).let { if (ocrOnly) it.copy(ocrOnly = true, dates = emptyList(), types = emptySet()) else it } }
        .distinctUntilChanged()
        .flatMapLatest { q ->
            val empty = if (ocrOnly) q.terms.isEmpty() else q.isEmpty
            if (empty) flowOf(PagingData.empty()) else media.paged(MediaFilter.Search(q), SortOrder.NEWEST_FIRST)
        }
        .cachedIn(viewModelScope)

    init {
        // Album renames and captions do not go through a sync; catch them up now, off the main thread.
        search.refreshIndex()
    }

    /** The words of [text] that are not filters (dates, types), folded as the index folds them. */
    fun plainTerms(text: String): List<String> = search.parse(text).terms

    override fun setText(text: String) {
        savedState[KEY_TEXT] = text
    }

    override fun commit() {
        val t = text.value
        if (SearchText.fold(t).isNotEmpty()) viewModelScope.launch { search.addRecent(t) }
    }

    override fun clearRecent() {
        viewModelScope.launch { search.clearRecent() }
    }

    private companion object {
        const val KEY_TEXT = "text"
        const val DEBOUNCE_MS = 180L
        const val MEMORY_LIMIT = 8
        const val PLACE_LIMIT = 12
        val SUGGESTED_TYPES = listOf(
            SmartCollection.VIDEOS, SmartCollection.SELFIES, SmartCollection.LIVE_PHOTOS, SmartCollection.PANORAMAS,
            SmartCollection.SCREENSHOTS, SmartCollection.SCREEN_RECORDINGS, SmartCollection.ANIMATED,
            SmartCollection.FAVORITES,
        )
    }
}
