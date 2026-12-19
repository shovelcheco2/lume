package io.github.shovelcheco2.lume.feature.collections

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.media.collections.CollectionRef
import io.github.shovelcheco2.lume.core.media.collections.CollectionSection
import io.github.shovelcheco2.lume.core.media.collections.SectionState
import io.github.shovelcheco2.lume.core.media.collections.SmartCollection
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.people.Person
import io.github.shovelcheco2.lume.core.media.search.PlaceGroup
import io.github.shovelcheco2.lume.core.media.search.SearchQuery

enum class CardSize(val edge: Dp) { SMALL(96.dp), MEDIUM(114.dp), LARGE(150.dp) }

enum class TileKind { DEVICE_ALBUM, USER_ALBUM, FOLDER, SMART, DAY, TRIP, MAP, PLACE, PERSON }

@Immutable
data class CollectionTile(
    val key: String,
    val kind: TileKind,
    val title: String? = null,
    val cover: MediaItem? = null,
    val count: Int = 0,
    val smart: SmartCollection? = null,
    val day: Int = 0,
    val enabled: Boolean = true,
    val pinned: Boolean = false,
    val albumId: Long? = null,
    val person: Person? = null,
)

@Immutable
data class CollectionPill(
    val smart: SmartCollection?,
    val extra: Extra? = null,
    val count: Int = 0,
    val locked: Boolean = false,
    val enabled: Boolean = true,
) {
    enum class Extra { DUPLICATES, MAP }

    val key: String get() = smart?.let { CollectionRef.Smart(it).key } ?: "extra:${extra?.name}"
}

@Immutable
data class CollectionsUiState(
    val sections: List<SectionState> = CollectionSection.entries.map { SectionState(it) },
    val pinned: List<CollectionTile> = emptyList(),
    val albums: List<CollectionTile> = emptyList(),
    val featured: List<MediaItem> = emptyList(),
    val recentDays: List<CollectionTile> = emptyList(),
    val trips: List<CollectionTile> = emptyList(),
    val mediaTypes: List<CollectionPill> = emptyList(),
    val utilities: List<CollectionPill> = emptyList(),
    val pinCandidates: List<CollectionTile> = emptyList(),
    val cardSize: CardSize = CardSize.MEDIUM,
    val syncPending: Int = 0,
    val profile: ProfileUi = ProfileUi(),
    val people: List<Person> = emptyList(),
    val pinnedPeople: Set<Long> = emptySet(),
    val peoplePending: Int = 0,
)

@Immutable
data class ProfileUi(
    val name: String = "",
    val photos: Int = 0,
    val videos: Int = 0,
    val autoPlayMotion: Boolean = true,
    val loopVideos: Boolean = false,
    val fullHdr: Boolean = true,
    val showFeatured: Boolean = true,
    val showHolidays: Boolean = true,
    val hideWhatsApp: Boolean = false,
)

object DetailKeys {
    const val FEATURED = "featured"
    fun day(day: Int) = "day:$day"

    fun search(text: String, ocrOnly: Boolean = false) = (if (ocrOnly) SEARCH_TEXT else SEARCH) + text.trim()

    private const val SEARCH = "search:"
    private const val SEARCH_TEXT = "searchtext:"
    private const val AREA = "area:"

    fun area(area: MediaFilter.Area, title: String?): String =
        AREA + listOf(area.minLat, area.maxLat, area.minLon, area.maxLon).joinToString(",") +
            title?.takeIf { it.isNotBlank() }?.let { "|$it" }.orEmpty()

    fun parseArea(key: String): MediaFilter.Area? {
        if (!key.startsWith(AREA)) return null
        val bounds = key.removePrefix(AREA).substringBefore('|').split(',').map { it.toDoubleOrNull() ?: return null }
        if (bounds.size != 4) return null
        return MediaFilter.Area(bounds[0], bounds[1], bounds[2], bounds[3])
    }

    fun staticTitle(key: String): String? = when {
        key.startsWith(SEARCH) -> key.removePrefix(SEARCH)
        key.startsWith(SEARCH_TEXT) -> key.removePrefix(SEARCH_TEXT)
        key.startsWith(AREA) -> key.substringAfter('|', "").ifEmpty { null }
        else -> PlaceGroup.parseKey(key)?.city
    }

    sealed interface Source {
        data class Filter(val filter: MediaFilter, val ref: CollectionRef?) : Source
        data object Featured : Source
    }

    fun parse(key: String): Source? {
        if (key == FEATURED) return Source.Featured
        if (key.startsWith("day:")) {
            val day = key.removePrefix("day:").toIntOrNull() ?: return null
            return Source.Filter(MediaFilter.DayRange(day, day), null)
        }
        if (key.startsWith(SEARCH) || key.startsWith(SEARCH_TEXT)) {
            val ocrOnly = key.startsWith(SEARCH_TEXT)
            val query = SearchQuery.parse(key.removePrefix(if (ocrOnly) SEARCH_TEXT else SEARCH))
            val shown = if (ocrOnly) query.copy(ocrOnly = true, dates = emptyList(), types = emptySet()) else query
            return Source.Filter(MediaFilter.Search(shown), null)
        }
        PlaceGroup.parseKey(key)?.let { return Source.Filter(it, null) }
        parseArea(key)?.let { return Source.Filter(it, null) }
        val ref = CollectionRef.parse(key)
        return ref.filter?.let { Source.Filter(it, ref) }
    }

    fun isLocked(key: String): Boolean = when (val ref = CollectionRef.parse(key)) {
        is CollectionRef.Smart -> ref.collection == SmartCollection.HIDDEN || ref.collection == SmartCollection.RECENTLY_DELETED
        else -> false
    }
}
