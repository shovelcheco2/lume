package io.github.shovelcheco2.lume.feature.library

import android.content.Context
import android.content.IntentSender
import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.actions.MediaActions
import io.github.shovelcheco2.lume.core.media.model.DateGranularity
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.permission.MediaPermissions
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.core.media.sync.MediaSync
import io.github.shovelcheco2.lume.core.media.thumbnail.ThumbnailPreloader
import io.github.shovelcheco2.lume.core.media.vault.VaultRequests
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface LibraryEvent {
    data class Confirm(val sender: IntentSender) : LibraryEvent
    data class Share(val uris: List<Uri>, val mimeType: String) : LibraryEvent
}

@Stable
interface LibraryCallbacks {
    fun setFilter(filter: LibraryFilter) {}
    fun setSort(sort: LibrarySort) {}
    fun setAspectGrid(enabled: Boolean) {}
    fun setShowScreenshots(show: Boolean) {}
    fun startSelection() {}
    fun endSelection() {}
    fun toggle(id: Long) {}

    fun selectRange(base: Set<Long>, from: Int, to: Int, select: Boolean) {}
    fun share(ids: Collection<Long>) {}
    fun favorite(ids: Collection<Long>, favorite: Boolean) {}
    fun hide(ids: Collection<Long>) {}
    fun trash(ids: Collection<Long>) {}
    fun duplicate(ids: Collection<Long>) {}
    fun onPermissionResult() {}
    fun onConfirmResult(ok: Boolean) {}

    suspend fun positionOfDay(day: Int): Int = 0
    fun onVisibleRange(first: Int, last: Int, count: Int, cellPx: Int, itemAt: (Int) -> MediaItem?) {}
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: MediaRepository,
    private val permissions: MediaPermissions,
    private val sync: MediaSync,
    private val actions: MediaActions,
    private val preloader: ThumbnailPreloader,
    @param:ApplicationContext context: Context,
    private val vault: VaultRequests,
) : ViewModel(), LibraryCallbacks {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val filter = MutableStateFlow(enumPref(KEY_FILTER, LibraryFilter.ALL))
    private val sort = MutableStateFlow(enumPref(KEY_SORT, LibrarySort.CAPTURED))
    private val aspect = MutableStateFlow(prefs.getBoolean(KEY_ASPECT, false))
    private val showScreenshots = MutableStateFlow(prefs.getBoolean(KEY_SCREENSHOTS, true))

    private val media: Flow<MediaFilter> = combine(filter, showScreenshots) { f, show -> f.media(show) }
    private val currentMedia: MediaFilter get() = filter.value.media(showScreenshots.value)

    val items: Flow<PagingData<MediaItem>> = combine(media, sort, ::Pair)
        .flatMapLatest { (f, s) ->
            val total = repository.count(f)
            repository.paged(f, s.order, initialPosition = total)
        }
        .cachedIn(viewModelScope)

    private val count: Flow<Int> = combine(media, repository.counts()) { f, _ -> f }
        .mapLatest { repository.count(it) }
        .onStart { emit(-1) }

    private val years = repository.dateGroups(DateGranularity.YEAR)
        .mapLatest { groups ->
            val covers = repository.getAll(groups.map { it.coverId }).associateBy { it.id }
            groups.asReversed().map { YearCard(it, covers[it.coverId]) }
        }
        .flowOn(Dispatchers.IO)
        .onStart { emit(emptyList()) }

    private val months = repository.dateGroups(DateGranularity.MONTH)
        // Groups change on every sync batch; wait for the burst to settle before querying highlights.
        .debounce(250)
        .mapLatest { groups -> groups.asReversed().map { MonthCard(it, repository.representatives(it, 4)) } }
        .flowOn(Dispatchers.IO)
        .onStart { emit(emptyList()) }

    private val settings = combine(filter, sort, aspect, showScreenshots) { f, s, a, show ->
        LibraryUiState(filter = f, sort = s, aspectGrid = a, showScreenshots = show)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        permissions.state,
        settings,
        count,
        years,
        months,
    ) { permission, base, n, y, m ->
        base.copy(permission = permission, count = n, years = y, months = m)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState(permission = permissions.state.value))

    private val _selection = MutableStateFlow(SelectionState())
    val selection: StateFlow<SelectionState> = _selection.asStateFlow()

    private var orderedIds: List<Long> = emptyList()
    private var idsJob: Job? = null

    private val _events = Channel<LibraryEvent>(Channel.BUFFERED)
    val events: Flow<LibraryEvent> = _events.receiveAsFlow()

    override fun setFilter(filter: LibraryFilter) {
        this.filter.value = filter
        prefs.edit().putString(KEY_FILTER, filter.name).apply()
        if (_selection.value.active) endSelection()
    }

    override fun setSort(sort: LibrarySort) {
        this.sort.value = sort
        prefs.edit().putString(KEY_SORT, sort.name).apply()
        if (_selection.value.active) endSelection()
    }

    override fun setAspectGrid(enabled: Boolean) {
        aspect.value = enabled
        prefs.edit().putBoolean(KEY_ASPECT, enabled).apply()
    }

    override fun setShowScreenshots(show: Boolean) {
        showScreenshots.value = show
        prefs.edit().putBoolean(KEY_SCREENSHOTS, show).apply()
        if (_selection.value.active) endSelection()
    }

    private inline fun <reified E : Enum<E>> enumPref(key: String, default: E): E =
        prefs.getString(key, null)?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default

    override fun startSelection() {
        _selection.value = SelectionState(active = true)
        idsJob?.cancel()
        idsJob = viewModelScope.launch {
            orderedIds = repository.ids(currentMedia, sort.value.order)
        }
    }

    override fun endSelection() {
        idsJob?.cancel()
        orderedIds = emptyList()
        _selection.value = SelectionState()
    }

    override fun toggle(id: Long) = _selection.update { s ->
        s.copy(ids = if (id in s.ids) s.ids - id else s.ids + id)
    }

    override fun selectRange(base: Set<Long>, from: Int, to: Int, select: Boolean) {
        val ids = orderedIds
        if (ids.isEmpty()) return
        val lo = minOf(from, to).coerceIn(0, ids.lastIndex)
        val hi = maxOf(from, to).coerceIn(0, ids.lastIndex)
        val range = ids.subList(lo, hi + 1)
        _selection.update { s -> s.copy(ids = if (select) base + range else base - range.toSet()) }
    }

    override fun share(ids: Collection<Long>) = withItems(ids) { items ->
        val mime = items.map { it.mimeType.substringBefore('/') }.distinct().singleOrNull()?.let { "$it/*" } ?: "*/*"
        _events.send(LibraryEvent.Share(items.map { it.uri }, mime))
    }

    override fun favorite(ids: Collection<Long>, favorite: Boolean) = withItems(ids) { items ->
        _events.send(LibraryEvent.Confirm(actions.favoriteRequest(items, favorite)))
    }

    override fun hide(ids: Collection<Long>) {
        vault.hide(ids) { done -> if (done) endSelection() }
    }

    override fun trash(ids: Collection<Long>) = withItems(ids) { items ->
        _events.send(LibraryEvent.Confirm(actions.trashRequest(items)))
    }

    override fun duplicate(ids: Collection<Long>) = withItems(ids) { items ->
        items.filterNot { it.isInVault }.forEach { actions.duplicate(it) }
    }

    suspend fun positionOf(id: Long): Int {
        val index = repository.ids(currentMedia, sort.value.order).indexOf(id)
        if (index >= 0 || filter.value == LibraryFilter.ALL) return index
        setFilter(LibraryFilter.ALL)
        return repository.ids(currentMedia, sort.value.order).indexOf(id)
    }

    override fun onPermissionResult() {
        permissions.refresh()
        sync.requestSync(full = true)
    }

    override fun onConfirmResult(ok: Boolean) {
        if (!ok) return
        actions.onRequestCompleted()
        endSelection()
    }

    override suspend fun positionOfDay(day: Int): Int =
        repository.positionOfDay(currentMedia, sort.value.order, day)

    override fun onVisibleRange(first: Int, last: Int, count: Int, cellPx: Int, itemAt: (Int) -> MediaItem?) {
        preloader.onVisibleRange(first, last, count, cellPx, itemAt = itemAt)
    }

    private fun withItems(ids: Collection<Long>, block: suspend (List<MediaItem>) -> Unit) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val items = repository.getAll(ids.toList())
            if (items.isNotEmpty()) block(items)
        }
    }

    override fun onCleared() {
        preloader.clear()
    }

    private companion object {
        const val PREFS = "library_ui"
        const val KEY_FILTER = "filter"
        const val KEY_SORT = "sort"
        const val KEY_ASPECT = "aspect_grid"
        const val KEY_SCREENSHOTS = "show_screenshots"
    }
}
