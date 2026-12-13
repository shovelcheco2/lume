package io.github.shovelcheco2.lume.feature.collections

import android.content.Context
import android.content.IntentSender
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.actions.MediaActions
import io.github.shovelcheco2.lume.core.media.collections.CollectionRef
import io.github.shovelcheco2.lume.core.media.collections.CollectionsRepository
import io.github.shovelcheco2.lume.core.media.collections.SmartCollection
import io.github.shovelcheco2.lume.core.media.memories.MemoriesRepository
import io.github.shovelcheco2.lume.core.media.people.PeopleRepository
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.SortOrder
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.core.media.thumbnail.ThumbnailPreloader
import io.github.shovelcheco2.lume.core.media.vault.Vault
import io.github.shovelcheco2.lume.core.media.vault.VaultExport
import io.github.shovelcheco2.lume.core.media.vault.VaultRequests
import io.github.shovelcheco2.lume.feature.library.LibraryCallbacks
import io.github.shovelcheco2.lume.feature.library.LibraryFilter
import io.github.shovelcheco2.lume.feature.library.LibrarySort
import io.github.shovelcheco2.lume.feature.library.LibraryUiState
import io.github.shovelcheco2.lume.feature.library.SelectionState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class DetailHeader(
    val title: String? = null,
    val smart: SmartCollection? = null,
    val day: Int = 0,
    val fromDay: Int = 0,
    val toDay: Int = 0,
    val featured: Boolean = false,
    val albumId: Long? = null,
    val device: Boolean = false,
    val personId: Long? = null,
    val area: Boolean = false,
    val personFavorite: Boolean = false,
    val personMe: Boolean = false,
    val personPinned: Boolean = false,
    val meTaken: Boolean = false,
    val count: Int = -1,
    val cover: MediaItem? = null,
    val tripRemoved: Int = 0,
)

sealed interface DetailEvent {
    data class Confirm(val sender: IntentSender) : DetailEvent
    data class Share(val uris: List<Uri>, val mimeType: String) : DetailEvent
    data object Gone : DetailEvent
    data class Exported(val count: Int) : DetailEvent
}

interface DetailCallbacks : LibraryCallbacks, CollectionsCallbacks {
    fun selectAll(select: Boolean) {}
    fun unhide(ids: Collection<Long>) {}
    fun protectLegacy() {}
    fun recover(ids: Collection<Long>) {}
    fun deleteForever(ids: Collection<Long>) {}
    fun removeFromAlbum(ids: Collection<Long>) {}
    fun removeFromTrip(ids: Collection<Long>) {}
    fun restoreTrip() {}
    fun setCover(mediaId: Long) {}
}

enum class DetailMode { NORMAL, HIDDEN, TRASH }

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CollectionDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repository: MediaRepository,
    private val collections: CollectionsRepository,
    private val actions: MediaActions,
    private val preloader: ThumbnailPreloader,
    private val vaultRequests: VaultRequests,
    private val vault: Vault,
    private val export: VaultExport,
    private val memories: MemoriesRepository,
    private val people: PeopleRepository,
    @param:ApplicationContext context: Context,
) : ViewModel(), DetailCallbacks {
    val key: String = savedState.get<String>("key").orEmpty()
    private val source = DetailKeys.parse(key)
    private val filter: MediaFilter? = (source as? DetailKeys.Source.Filter)?.filter
    private val ref: CollectionRef? = (source as? DetailKeys.Source.Filter)?.ref
    // Before header, which reads it while the ViewModel is built.
    private val personFlow = (ref as? CollectionRef.PersonRef)?.let { r ->
        people.person(r.personId).onEach { if (it == null) leave() }
    } ?: flowOf(null)

    val locked: Boolean = DetailKeys.isLocked(key)
    val mode: DetailMode = when ((ref as? CollectionRef.Smart)?.collection) {
        SmartCollection.HIDDEN -> DetailMode.HIDDEN
        SmartCollection.RECENTLY_DELETED -> DetailMode.TRASH
        else -> DetailMode.NORMAL
    }
    private val _options = MutableStateFlow(LibraryUiState())

    val options: StateFlow<LibraryUiState> = _options.asStateFlow()

    val order: SortOrder get() = _options.value.sort.order.newestFirst()

    /** Ascending, for the slideshow: a set still plays as a story, oldest to newest. */
    val showOrder: SortOrder get() = _options.value.sort.order

    private fun shown(options: LibraryUiState): MediaFilter? = filter?.let { base ->
        if (options.filter == LibraryFilter.ALL && options.showScreenshots) {
            base
        } else {
            MediaFilter.Both(base, options.filter.media(options.showScreenshots))
        }
    }

    val filterable: Boolean = filter != null && mode == DetailMode.NORMAL

    private val _unlocked = MutableStateFlow(!locked)

    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    private val _askOnResume = MutableStateFlow(locked)

    val askOnResume: StateFlow<Boolean> = _askOnResume.asStateFlow()
    private var authInFlight = false

    // The whole app leaving the foreground, not this entry stopping: a pop or a screen pushed on top must not lock it.
    // The device-credential screen of the prompt runs in another process and stops ours too, hence authInFlight.
    private val background = LifecycleEventObserver { _, event ->
        when (event) {
            Lifecycle.Event.ON_STOP -> if (!authInFlight) {
                _unlocked.value = false
                _askOnResume.value = true
            }
            // A prompt torn down with the activity never calls back; coming back is the latest it can still be open.
            Lifecycle.Event.ON_START -> authInFlight = false
            else -> Unit
        }
    }

    init {
        if (locked) ProcessLifecycleOwner.get().lifecycle.addObserver(background)
    }

    fun consumeAsk(): Boolean {
        val ask = _askOnResume.value && !_unlocked.value && !authInFlight
        _askOnResume.value = false
        return ask
    }

    fun onAuthStarted() {
        authInFlight = true
    }

    fun onAuthResult(ok: Boolean) {
        authInFlight = false
        if (ok) _unlocked.value = true
    }

    private val _events = Channel<DetailEvent>(Channel.BUFFERED)
    val events: Flow<DetailEvent> = _events.receiveAsFlow()

    val showFilter: MediaFilter? get() = filter

    private val featuredList: Flow<List<MediaItem>> = collections.featured().map { list -> list.sortedByDescending { it.dateTaken } }

    val items: Flow<PagingData<MediaItem>> = when {
        filter != null -> _options
            .map { shown(it)!! to it.sort.order.newestFirst() }
            .distinctUntilChanged()
            .flatMapLatest { (shown, order) ->
                repository.paged(shown, order, initialPosition = 0)
            }
        source == DetailKeys.Source.Featured -> featuredList.map { PagingData.from(it) }
        else -> flowOf(PagingData.empty())
    }.cachedIn(viewModelScope)

    private val count: Flow<Int> = when {
        filter != null -> combine(repository.counts(), _options) { _, o -> shown(o)!! }.mapLatest { repository.count(it) }
        source == DetailKeys.Source.Featured -> featuredList.map { it.size }
        else -> flowOf(0)
    }

    val header: StateFlow<DetailHeader> = headerFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), baseHeader())

    private fun baseHeader(): DetailHeader {
        val day = (filter as? MediaFilter.DayRange)?.takeIf { ref == null }?.fromDay ?: 0
        return when (ref) {
            is CollectionRef.Smart -> DetailHeader(smart = ref.collection)
            is CollectionRef.Album -> DetailHeader(albumId = ref.albumId)
            is CollectionRef.Device -> DetailHeader(device = true)
            is CollectionRef.TripRef -> DetailHeader(fromDay = ref.fromDay, toDay = ref.toDay)
            is CollectionRef.PersonRef -> DetailHeader(personId = ref.personId)
            else -> DetailHeader(
                day = day,
                featured = source == DetailKeys.Source.Featured,
                title = DetailKeys.staticTitle(key),
                area = filter is MediaFilter.Area,
            )
        }
    }

    private fun headerFlow(): Flow<DetailHeader> {
        val base = baseHeader()
        val title: Flow<String?> = when (ref) {
            is CollectionRef.Album -> {
                collections.userAlbum(ref.albumId).map { album ->
                    if (album == null) leave()
                    album?.title
                }
            }
            is CollectionRef.Device -> collections.deviceAlbums().map { list -> list.firstOrNull { it.bucketId == ref.bucketId }?.name }
            is CollectionRef.TripRef -> collections.trips().map { list ->
                list.firstOrNull { it.fromDay == ref.fromDay && it.toDay == ref.toDay }?.let { t ->
                    t.place?.city ?: t.cities.firstOrNull() ?: t.place?.region
                }
            }
            is CollectionRef.PersonRef -> personFlow.map { it?.name }
            else -> flowOf(base.title)
        }
        val favorite = personFlow.map { it?.isFavorite == true }.distinctUntilChanged()
        val pinned: Flow<Boolean> = if (ref is CollectionRef.PersonRef) {
            collections.pinned().map { list -> list.any { it == ref } }.distinctUntilChanged()
        } else {
            flowOf(false)
        }
        val me = if (ref !is CollectionRef.PersonRef) {
            flowOf(false to false)
        } else {
            combine(personFlow, people.people()) { p, all ->
                (p?.isMe == true) to (p?.isPet == true || all.any { it.isMe && it.id != p?.id })
            }.distinctUntilChanged()
        }
        val tripRemoved: Flow<Int> = if (ref is CollectionRef.TripRef) {
            collections.tripExcludedCount(ref.fromDay, ref.toDay)
        } else {
            flowOf(0)
        }
        return combine(title, count, coverFlow(), combine(favorite, pinned, ::Pair), combine(me, tripRemoved, ::Pair)) { t, c, cover, (fav, pin), (m, removed) ->
            val (isMe, taken) = m
            base.copy(
                title = t, count = c, cover = cover, personFavorite = fav, personMe = isMe, meTaken = taken,
                personPinned = pin, tripRemoved = removed,
            )
        }
    }

    private fun coverFlow(): Flow<MediaItem?> {
        val newest: Flow<MediaItem?> = when {
            filter != null -> repository.observe(filter, SortOrder.NEWEST_FIRST, limit = 1).map { it.firstOrNull() }
            source == DetailKeys.Source.Featured -> featuredList.map { it.firstOrNull() }
            else -> flowOf(null)
        }
        if (ref is CollectionRef.PersonRef) {
            return personFlow.map { it?.face?.mediaId }.distinctUntilChanged().flatMapLatest { id ->
                if (id == null) newest else repository.observeItem(id).flatMapLatest { item -> if (item != null) flowOf(item) else newest }
            }
        }
        if (ref !is CollectionRef.Album) return newest
        return collections.userAlbum(ref.albumId)
            .map { it?.coverId }
            .distinctUntilChanged()
            .flatMapLatest { id ->
                if (id == null) newest else repository.observeItem(id).flatMapLatest { item -> if (item != null) flowOf(item) else newest }
            }
    }

    private val _selection = MutableStateFlow(SelectionState())
    val selection: StateFlow<SelectionState> = _selection.asStateFlow()
    private var orderedIds: List<Long> = emptyList()
    private var idsJob: Job? = null

    override fun startSelection() {
        _selection.value = SelectionState(active = true)
        idsJob?.cancel()
        idsJob = viewModelScope.launch { orderedIds = allIds() }
    }

    private suspend fun allIds(): List<Long> = when {
        filter != null -> repository.ids(shown(_options.value)!!, order)
        source == DetailKeys.Source.Featured -> featuredList.first().map { it.id }
        else -> emptyList()
    }

    override fun selectAll(select: Boolean) {
        if (!select) {
            _selection.update { it.copy(ids = emptySet()) }
            return
        }
        viewModelScope.launch {
            val ids = orderedIds.ifEmpty { allIds() }
            _selection.update { it.copy(active = true, ids = ids.toSet()) }
        }
    }

    init {
        if (savedState.get<Boolean>(CollectionsRoutes.SELECT) == true) startSelection()
    }

    override fun endSelection() {
        idsJob?.cancel()
        orderedIds = emptyList()
        _selection.value = SelectionState()
    }

    override fun toggle(id: Long) = _selection.update { s -> s.copy(ids = if (id in s.ids) s.ids - id else s.ids + id) }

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
        _events.send(DetailEvent.Share(items.map { it.uri }, mime))
    }

    override fun favorite(ids: Collection<Long>, favorite: Boolean) = withItems(ids) { items ->
        val (inVault, public) = items.partition { it.isInVault }
        if (inVault.isNotEmpty()) vault.setFavorite(inVault.map { it.id }, favorite)
        // Only the items that change; a request over items already in that state would just show an empty dialog.
        val changing = public.filter { it.isFavorite != favorite }
        if (changing.isNotEmpty()) {
            _events.send(DetailEvent.Confirm(actions.favoriteRequest(changing, favorite)))
        } else {
            endSelection()
        }
    }

    override fun hide(ids: Collection<Long>) {
        vaultRequests.hide(ids) { done -> if (done) endSelection() }
    }

    override fun unhide(ids: Collection<Long>) {
        vaultRequests.unhide(ids) { done -> if (done) endSelection() }
    }

    override fun protectLegacy() = vaultRequests.protectLegacy()

    /** Hidden with the old app-only flag, so still visible to other apps; only counted in Itens Ocultos. */
    val legacyHidden: StateFlow<Int> = (if (mode == DetailMode.HIDDEN) vault.legacyHiddenCount() else flowOf(0))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _showNote = MutableStateFlow(mode == DetailMode.HIDDEN && !prefs.getBoolean(KEY_NOTE_SEEN, false))

    val showNote: StateFlow<Boolean> = _showNote.asStateFlow()

    fun onNoteSeen() {
        prefs.edit().putBoolean(KEY_NOTE_SEEN, true).apply()
        _showNote.value = false
    }

    var exportIds: List<Long>? = null

    fun export(target: Uri, zip: Boolean) {
        val chosen = exportIds
        exportIds = null
        viewModelScope.launch {
            val items = repository.getAll(chosen ?: allIds())
            val n = runCatching { if (zip) export.toZip(target, items) else export.toFolder(target, items) }.getOrDefault(-1)
            _events.send(DetailEvent.Exported(if (n == 0 && items.isNotEmpty()) -1 else n))
            if (n > 0 && chosen != null) endSelection()
        }
    }

    override fun trash(ids: Collection<Long>) = withItems(ids) { items ->
        val (inVault, public) = items.partition { it.isInVault }
        if (inVault.isNotEmpty()) vaultRequests.delete(inVault.map { it.id }) { done -> if (done && public.isEmpty()) endSelection() }
        if (public.isNotEmpty()) _events.send(DetailEvent.Confirm(actions.trashRequest(public)))
    }

    override fun recover(ids: Collection<Long>) = withItems(ids) { items ->
        _events.send(DetailEvent.Confirm(actions.trashRequest(items, trashed = false)))
    }

    override fun deleteForever(ids: Collection<Long>) = withItems(ids) { items ->
        _events.send(DetailEvent.Confirm(actions.deleteRequest(items)))
    }

    override fun removeFromAlbum(ids: Collection<Long>) {
        (ref as? CollectionRef.PersonRef)?.let { r ->
            viewModelScope.launch {
                people.removePhotos(r.personId, ids)
                endSelection()
            }
            return
        }
        val albumId = (ref as? CollectionRef.Album)?.albumId ?: return
        viewModelScope.launch {
            collections.removeFromAlbum(albumId, ids.toList())
            endSelection()
        }
    }

    override fun removeFromTrip(ids: Collection<Long>) {
        if (ref !is CollectionRef.TripRef || ids.isEmpty()) return
        viewModelScope.launch {
            collections.excludeFromTrips(ids)
            endSelection()
        }
    }

    override fun restoreTrip() {
        val trip = ref as? CollectionRef.TripRef ?: return
        viewModelScope.launch { collections.restoreTripItems(trip.fromDay, trip.toDay) }
    }

    override fun setCover(mediaId: Long) {
        (ref as? CollectionRef.PersonRef)?.let { r ->
            viewModelScope.launch { people.setKeyPhoto(r.personId, mediaId) }
            return
        }
        val albumId = (ref as? CollectionRef.Album)?.albumId ?: return
        viewModelScope.launch { collections.setCover(albumId, mediaId) }
    }

    override fun duplicate(ids: Collection<Long>) = withItems(ids) { items ->
        items.filterNot { it.isInVault }.forEach { actions.duplicate(it) }
    }

    override fun onConfirmResult(ok: Boolean) {
        if (!ok) return
        actions.onRequestCompleted()
        endSelection()
    }

    override fun rename(albumId: Long, title: String) {
        viewModelScope.launch { collections.rename(albumId, title.trim()) }
    }

    override fun delete(albumId: Long) {
        viewModelScope.launch {
            collections.setPinned(CollectionRef.Album(albumId), false)
            collections.delete(albumId)
            leave()
        }
    }

    private var left = false

    // Both the delete and the album's flow turning null report it; a second pop would take Coleções off the stack too.
    override fun namePerson(personId: Long, name: String) {
        viewModelScope.launch { people.rename(personId, name) }
    }

    override fun setPersonFavorite(personId: Long, favorite: Boolean) {
        viewModelScope.launch { people.setFavorite(personId, favorite) }
    }

    override fun setPinned(key: String, pinned: Boolean) {
        viewModelScope.launch { collections.setPinned(CollectionRef.parse(key), pinned) }
    }

    override fun setPersonMe(personId: Long, me: Boolean) {
        viewModelScope.launch { people.setMe(personId, me) }
    }

    override fun removePerson(personId: Long) {
        viewModelScope.launch {
            collections.setPinned(CollectionRef.PersonRef(personId), false)
            people.remove(personId)
            leave()
        }
    }

    private fun leave() {
        if (left) return
        left = true
        _events.trySend(DetailEvent.Gone)
    }

    override fun setFilter(filter: LibraryFilter) = _options.update { it.copy(filter = filter) }

    override fun setSort(sort: LibrarySort) = _options.update { it.copy(sort = sort) }

    override fun setAspectGrid(enabled: Boolean) = _options.update { it.copy(aspectGrid = enabled) }

    override fun setShowScreenshots(show: Boolean) = _options.update { it.copy(showScreenshots = show) }

    private val _summaryOn = MutableStateFlow(false)

    val summaryOn: StateFlow<Boolean> = _summaryOn.asStateFlow()

    val canSummarize: StateFlow<Boolean> = (if (filterable) count.map { it >= SUMMARY_MIN_ITEMS } else flowOf(false))
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    internal val summary: StateFlow<List<SummaryBlock>?> = _summaryOn
        .flatMapLatest { on ->
            if (!on || filter == null) {
                flowOf(null)
            } else {
                combine(repository.counts(), _options) { c, o -> c to shown(o)!! }
                    .distinctUntilChanged()
                    .mapLatest { (_, shown) -> summaryBlocks(memories.summary(shown)) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setSummary(on: Boolean) {
        _summaryOn.value = on
    }

    fun shareAll() {
        viewModelScope.launch { share(allIds()) }
    }

    val libraryItems: Flow<PagingData<MediaItem>> = flow {
        val total = repository.count(MediaFilter.All)
        emitAll(repository.paged(MediaFilter.All, SortOrder.OLDEST_FIRST, initialPosition = total))
    }.cachedIn(viewModelScope)

    suspend fun libraryIds(): List<Long> = repository.ids(MediaFilter.All, SortOrder.OLDEST_FIRST)

    fun addItems(ids: Collection<Long>) {
        val albumId = (ref as? CollectionRef.Album)?.albumId ?: return
        if (ids.isEmpty()) return
        viewModelScope.launch { collections.addToAlbum(albumId, ids.toList()) }
    }

    override suspend fun positionOfDay(day: Int): Int = shown(_options.value)?.let { repository.positionOfDay(it, order, day) } ?: 0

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

    private companion object {
        const val PREFS = "hidden"
        const val KEY_NOTE_SEEN = "note_seen"

        const val SUMMARY_MIN_ITEMS = 30
    }

    override fun onCleared() {
        if (locked) ProcessLifecycleOwner.get().lifecycle.removeObserver(background)
        preloader.clear()
    }
}

/**
 * Unlike the Fototeca, albums and every other set list the newest items at the top, as iOS does; the filter menu's
 * choice (capture date or date added) stays.
 */
private fun SortOrder.newestFirst(): SortOrder = when (this) {
    SortOrder.OLDEST_FIRST -> SortOrder.NEWEST_FIRST
    SortOrder.ADDED_OLDEST_FIRST -> SortOrder.ADDED_NEWEST_FIRST
    else -> this
}
