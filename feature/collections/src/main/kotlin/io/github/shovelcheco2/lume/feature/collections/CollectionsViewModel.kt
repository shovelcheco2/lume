package io.github.shovelcheco2.lume.feature.collections

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.collections.CollectionRef
import io.github.shovelcheco2.lume.core.media.collections.CollectionSection
import io.github.shovelcheco2.lume.core.media.collections.CollectionsRepository
import io.github.shovelcheco2.lume.core.media.collections.SectionState
import io.github.shovelcheco2.lume.core.media.collections.SmartCollection
import io.github.shovelcheco2.lume.core.media.collections.SmartCounts
import io.github.shovelcheco2.lume.core.media.collections.Trip
import io.github.shovelcheco2.lume.core.media.collections.UserAlbum
import io.github.shovelcheco2.lume.core.media.model.DateGroup
import io.github.shovelcheco2.lume.core.media.model.DeviceAlbum
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.duplicates.DuplicatesRepository
import io.github.shovelcheco2.lume.core.media.model.SortOrder
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.core.media.people.PeopleRepository
import io.github.shovelcheco2.lume.core.media.people.Person
import io.github.shovelcheco2.lume.core.media.search.SearchRepository
import io.github.shovelcheco2.lume.core.media.settings.LumeSettings
import io.github.shovelcheco2.lume.core.media.sync.MediaSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Stable
interface CollectionsCallbacks {
    fun setCollapsed(section: CollectionSection, collapsed: Boolean) {}
    fun setAllCollapsed(collapsed: Boolean) {}
    fun reorderSections(ordered: List<CollectionSection>) {}
    fun setCardSize(size: CardSize) {}
    fun setPinned(key: String, pinned: Boolean) {}
    fun createAlbum(title: String, parentFolderId: Long?) {}
    fun createFolder(title: String, parentFolderId: Long?) {}
    fun rename(albumId: Long, title: String) {}
    fun delete(albumId: Long) {}
    fun setProfileName(name: String) {}
    fun setAutoPlayMotion(on: Boolean) {}
    fun setLoopVideos(on: Boolean) {}
    fun setFullHdr(on: Boolean) {}
    fun setShowFeatured(on: Boolean) {}
    fun setShowHolidays(on: Boolean) {}
    fun setHideWhatsApp(on: Boolean) {}
    fun namePerson(personId: Long, name: String) {}
    fun removePerson(personId: Long) {}
    fun setPersonFavorite(personId: Long, favorite: Boolean) {}
    fun setPersonMe(personId: Long, me: Boolean) {}
    fun mergePeople(personIds: List<Long>) {}
    fun resetPeople() {}
}

private val PinnableSmart = listOf(
    SmartCollection.FAVORITES, SmartCollection.VIDEOS, SmartCollection.SELFIES, SmartCollection.LIVE_PHOTOS,
    SmartCollection.PANORAMAS, SmartCollection.SCREENSHOTS, SmartCollection.SCREEN_RECORDINGS,
    SmartCollection.ANIMATED, SmartCollection.IMPORTS, SmartCollection.NOT_IN_ANY_ALBUM,
)

private class Sources(
    val sections: List<SectionState>,
    val pinned: List<CollectionRef>,
    val device: List<DeviceAlbum>,
    val user: List<UserAlbum>,
    val allAlbums: List<UserAlbum>,
    val counts: SmartCounts,
    val days: List<DateGroup>,
    val featured: List<MediaItem>,
    val trips: List<Trip>,
    val smartCovers: Map<SmartCollection, MediaItem>,
    val people: List<Person>,
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class CollectionsViewModel @Inject constructor(
    private val collections: CollectionsRepository,
    private val media: MediaRepository,
    private val settings: LumeSettings,
    sync: MediaSync,
    private val search: SearchRepository,
    private val people: PeopleRepository,
    duplicates: DuplicatesRepository,
    @param:ApplicationContext context: Context,
) : ViewModel(), CollectionsCallbacks {
    private val prefs = context.getSharedPreferences("collections_ui", Context.MODE_PRIVATE)
    private val cardSize = MutableStateFlow(
        CardSize.entries.getOrNull(prefs.getInt(KEY_CARD_SIZE, CardSize.MEDIUM.ordinal)) ?: CardSize.MEDIUM,
    )

    private val smartCovers: Flow<Map<SmartCollection, MediaItem>> = combine(
        PinnableSmart.map { smart -> media.observe(smart.filter, SortOrder.NEWEST_FIRST, limit = 1).map { smart to it.firstOrNull() } },
    ) { pairs -> pairs.mapNotNull { (k, v) -> v?.let { k to it } }.toMap() }

    private val sources: Flow<Sources> = combine(
        combine(collections.sections(), collections.pinned(), collections.deviceAlbums(), collections.userAlbums(null), ::Quad),
        combine(collections.smartCounts(), collections.recentDays(), collections.featured(), collections.trips(), ::Quad),
        collections.allUserAlbums(),
        smartCovers.onStart { emit(emptyMap()) },
        people.people(),
    ) { a, b, all, covers, persons ->
        Sources(a.a, a.b, a.c, a.d, all, b.a, b.b, b.c, b.d, covers, persons)
    }

    private val viewing = combine(
        settings.autoPlayMotion, settings.loopVideos, settings.fullHdr, settings.showFeatured, settings.showHolidays,
    ) { motion, loop, hdr, featured, holidays ->
        ProfileUi(autoPlayMotion = motion, loopVideos = loop, fullHdr = hdr, showFeatured = featured, showHolidays = holidays)
    }

    private val profile: Flow<ProfileUi> =
        combine(viewing, settings.name, media.counts(), settings.hideWhatsApp) { p, name, counts, whatsApp ->
            p.copy(name = name, photos = counts.photos, videos = counts.videos, hideWhatsApp = whatsApp)
        }

    private val syncPending: Flow<Int> = sync.status.map { if (it.isAnalyzing) it.pending else 0 }.distinctUntilChanged()

    private val duplicateCount: Flow<Int> = duplicates.groups().map { g -> g.sumOf { it.items.size } }
        .distinctUntilChanged().onStart { emit(0) }

    val uiState: StateFlow<CollectionsUiState> = combine(
        sources.debounce(120).mapLatest(::build).flowOn(Dispatchers.IO),
        cardSize,
        profile,
        combine(syncPending, people.people(), people.pending()) { a, b, c -> Triple(a, b, c) },
        duplicateCount,
    ) { ui, size, p, (pending, persons, facesPending), duplicateItems ->
        val sections = if (p.showFeatured) {
            ui.sections
        } else {
            ui.sections.map { if (it.section == CollectionSection.FEATURED) it.copy(visible = false) else it }
        }
        ui.copy(
            cardSize = size, profile = p, syncPending = pending, sections = sections,
            people = persons, peoplePending = facesPending,
            utilities = ui.utilities.map { if (it.extra == CollectionPill.Extra.DUPLICATES) it.copy(count = duplicateItems) else it },
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CollectionsUiState(cardSize = cardSize.value))

    override fun setProfileName(name: String) = settings.setName(name)
    override fun setAutoPlayMotion(on: Boolean) = settings.setAutoPlayMotion(on)
    override fun setLoopVideos(on: Boolean) = settings.setLoopVideos(on)
    override fun setFullHdr(on: Boolean) = settings.setFullHdr(on)
    override fun setShowFeatured(on: Boolean) = settings.setShowFeatured(on)
    override fun setShowHolidays(on: Boolean) = settings.setShowHolidays(on)
    override fun setHideWhatsApp(on: Boolean) = settings.setHideWhatsApp(on)

    override fun setPersonFavorite(personId: Long, favorite: Boolean) {
        viewModelScope.launch { people.setFavorite(personId, favorite) }
    }

    override fun setPersonMe(personId: Long, me: Boolean) {
        viewModelScope.launch { people.setMe(personId, me) }
    }

    override fun mergePeople(personIds: List<Long>) {
        viewModelScope.launch {
            val before = collections.pinned().first().filterIsInstance<CollectionRef.PersonRef>().map { it.personId }.toSet()
            people.mergeAll(personIds)
            val alive = people.people().first().map { it.id }.toSet()
            (before - alive).forEach { collections.setPinned(CollectionRef.PersonRef(it), false) }
        }
    }

    override fun resetPeople() {
        viewModelScope.launch {
            val pinned = collections.pinned().first().filterIsInstance<CollectionRef.PersonRef>()
            pinned.forEach { collections.setPinned(it, false) }
            people.reset()
        }
    }

    override fun namePerson(personId: Long, name: String) {
        viewModelScope.launch { people.rename(personId, name) }
    }

    override fun removePerson(personId: Long) {
        viewModelScope.launch {
            collections.setPinned(CollectionRef.PersonRef(personId), false)
            people.remove(personId)
        }
    }

    private suspend fun build(s: Sources): CollectionsUiState {
        val coverIds = buildList {
            s.device.forEach { add(it.coverId) }
            s.user.forEach { u -> u.coverId?.let(::add) }
            s.pinned.filterIsInstance<CollectionRef.Album>().forEach { ref ->
                s.allAlbums.firstOrNull { it.id == ref.albumId }?.coverId?.let(::add)
            }
            s.days.forEach { add(it.coverId) }
            s.trips.forEach { add(it.coverId) }
        }.distinct()
        val covers = media.getAll(coverIds).associateBy { it.id }
        val pinnedKeys = s.pinned.map { it.key }.toSet()

        val userTiles = s.user.map { u -> userTile(u, covers, pinnedKeys) }
        val nestedTiles = s.allAlbums.filter { it.parentFolderId != null }.map { u -> userTile(u, covers, pinnedKeys) }
        val deviceTiles = s.device.map { d ->
            val key = CollectionRef.Device(d.bucketId).key
            CollectionTile(key, TileKind.DEVICE_ALBUM, title = d.name, cover = covers[d.coverId], count = d.count, pinned = key in pinnedKeys)
        }
        val smartTiles = PinnableSmart.map { c ->
            val key = CollectionRef.Smart(c).key
            CollectionTile(key, TileKind.SMART, smart = c, cover = s.smartCovers[c], count = s.counts[c], pinned = key in pinnedKeys)
        }
        val tripTiles = s.trips.map { t ->
            CollectionTile(
                key = CollectionRef.TripRef(t.fromDay, t.toDay).key,
                kind = TileKind.TRIP,
                title = t.place?.city ?: t.cities.firstOrNull() ?: t.place?.region ?: t.place?.countryName(),
                cover = covers[t.coverId],
                count = t.count,
                day = t.fromDay,
            )
        }
        val personTiles = s.people.map { p ->
            CollectionTile(p.key, TileKind.PERSON, title = p.name, count = p.photoCount, pinned = p.key in pinnedKeys, person = p)
        }
        val byKey = (nestedTiles + userTiles + deviceTiles + smartTiles + tripTiles + personTiles).associateBy { it.key }
        // Refs whose target is gone (deleted album, unplugged folder, sets with no screen yet) stay stored but are not shown.
        val pinned = s.pinned.mapNotNull { ref -> byKey[ref.key]?.copy(pinned = true) } +
            CollectionTile(MAP_KEY, TileKind.MAP)

        val mediaTypes = SmartCollection.MEDIA_TYPES.filter { s.counts[it] > 0 }.map { CollectionPill(it, count = s.counts[it]) }
        val utilities = buildList {
            add(CollectionPill(SmartCollection.FAVORITES, count = s.counts[SmartCollection.FAVORITES]))
            add(CollectionPill(SmartCollection.HIDDEN, count = s.counts[SmartCollection.HIDDEN], locked = true))
            add(CollectionPill(SmartCollection.RECENTLY_DELETED, count = s.counts[SmartCollection.RECENTLY_DELETED], locked = true))
            add(CollectionPill(null, CollectionPill.Extra.DUPLICATES))
            for (c in listOf(SmartCollection.IMPORTS, SmartCollection.NOT_IN_ANY_ALBUM)) {
                if (s.counts[c] > 0) add(CollectionPill(c, count = s.counts[c]))
            }
            add(CollectionPill(null, CollectionPill.Extra.MAP))
        }

        return CollectionsUiState(
            sections = s.sections,
            pinned = pinned,
            pinnedPeople = s.pinned.filterIsInstance<CollectionRef.PersonRef>().map { it.personId }.toSet(),
            albums = userTiles + deviceTiles,
            featured = s.featured,
            recentDays = s.days.map { g ->
                CollectionTile(DetailKeys.day(g.key), TileKind.DAY, cover = covers[g.coverId], count = g.count, day = g.key)
            },
            trips = tripTiles,
            mediaTypes = mediaTypes,
            utilities = utilities,
            pinCandidates = smartTiles.filter { it.count > 0 || it.pinned } +
                userTiles.filter { it.kind == TileKind.USER_ALBUM } + deviceTiles,
        )
    }

    private fun userTile(u: UserAlbum, covers: Map<Long, MediaItem>, pinnedKeys: Set<String>) = CollectionTile(
        key = if (u.isFolder) FOLDER_PREFIX + u.id else CollectionRef.Album(u.id).key,
        kind = if (u.isFolder) TileKind.FOLDER else TileKind.USER_ALBUM,
        title = u.title,
        cover = u.coverId?.let(covers::get),
        count = u.count,
        albumId = u.id,
        pinned = CollectionRef.Album(u.id).key in pinnedKeys,
    )

    override fun setCollapsed(section: CollectionSection, collapsed: Boolean) {
        viewModelScope.launch { collections.setSectionCollapsed(section, collapsed) }
    }

    override fun setAllCollapsed(collapsed: Boolean) {
        viewModelScope.launch { collections.setAllSectionsCollapsed(collapsed) }
    }

    override fun reorderSections(ordered: List<CollectionSection>) {
        viewModelScope.launch { collections.reorderSections(ordered) }
    }

    override fun setCardSize(size: CardSize) {
        cardSize.value = size
        prefs.edit().putInt(KEY_CARD_SIZE, size.ordinal).apply()
    }

    override fun setPinned(key: String, pinned: Boolean) {
        viewModelScope.launch { collections.setPinned(CollectionRef.parse(key), pinned) }
    }

    override fun createAlbum(title: String, parentFolderId: Long?) {
        viewModelScope.launch { collections.createAlbum(title.trim(), parentFolderId) }
    }

    override fun createFolder(title: String, parentFolderId: Long?) {
        viewModelScope.launch { collections.createFolder(title.trim(), parentFolderId) }
    }

    override fun rename(albumId: Long, title: String) {
        viewModelScope.launch { collections.rename(albumId, title.trim()) }
    }

    override fun delete(albumId: Long) {
        viewModelScope.launch {
            collections.setPinned(CollectionRef.Album(albumId), false)
            collections.delete(albumId)
        }
    }

    fun folder(folderId: Long): Flow<List<CollectionTile>> =
        collections.userAlbums(folderId).mapLatest { list ->
            val covers = media.getAll(list.mapNotNull { it.coverId }).associateBy { it.id }
            list.map { u ->
                CollectionTile(
                    key = if (u.isFolder) FOLDER_PREFIX + u.id else CollectionRef.Album(u.id).key,
                    kind = if (u.isFolder) TileKind.FOLDER else TileKind.USER_ALBUM,
                    title = u.title,
                    cover = u.coverId?.let(covers::get),
                    count = u.count,
                    albumId = u.id,
                )
            }
        }.flowOn(Dispatchers.IO)

    val places: StateFlow<List<CollectionTile>?> = search.places()
        .map { list ->
            list.map { p -> CollectionTile(p.key, TileKind.PLACE, title = p.city, cover = p.cover, count = p.count) }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun folderTitle(folderId: Long): Flow<String?> = collections.userAlbum(folderId).map { it?.title }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    companion object {
        private const val KEY_CARD_SIZE = "card_size"
        const val FOLDER_PREFIX = "folder:"
        const val MAP_KEY = "extra:MAP"
        const val DUPLICATES_KEY = "extra:DUPLICATES"
    }
}
