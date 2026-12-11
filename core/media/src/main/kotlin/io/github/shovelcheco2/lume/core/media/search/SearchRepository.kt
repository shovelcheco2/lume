package io.github.shovelcheco2.lume.core.media.search

import io.github.shovelcheco2.lume.core.database.dao.SearchDao
import io.github.shovelcheco2.lume.core.database.model.SearchRecentEntity
import io.github.shovelcheco2.lume.core.media.collections.CollectionRef
import io.github.shovelcheco2.lume.core.media.collections.CollectionsRepository
import io.github.shovelcheco2.lume.core.media.di.MediaScope
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.Place
import io.github.shovelcheco2.lume.core.media.people.PeopleRepository
import io.github.shovelcheco2.lume.core.media.people.Person
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.core.media.search.ml.SearchMlIndexer
import io.github.shovelcheco2.lume.core.media.search.work.SearchScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class PlaceGroup(
    val countryCode: String,
    val region: String?,
    val city: String,
    val count: Int,
    val cover: MediaItem?,
) {
    val filter: MediaFilter.Place get() = MediaFilter.Place(countryCode, region, city)
    val place: Place get() = Place(city, region, countryCode)

    val key: String get() = placeKey(countryCode, region, city)

    companion object {
        private const val SEP = '|'

        fun placeKey(countryCode: String, region: String?, city: String) = "place:$countryCode$SEP${region.orEmpty()}$SEP$city"

        fun parseKey(key: String): MediaFilter.Place? {
            if (!key.startsWith("place:")) return null
            val parts = key.removePrefix("place:").split(SEP, limit = 3)
            if (parts.size != 3) return null
            return MediaFilter.Place(parts[0], parts[1].ifEmpty { null }, parts[2])
        }
    }
}

data class AlbumHit(val key: String, val title: String, val count: Int, val cover: MediaItem?)

data class TypeHit(val type: SearchType, val count: Int)

data class SearchSuggestion(
    val kind: Kind,
    val completion: String,
    val count: Int,
    /**
     * Display name for places, albums and labels; months and types are named by the UI from [month] and [type]. For
     * types, [completion] is the text before the typed word and the UI appends the type's name.
     */
    val title: String = completion,
    val month: Int = 0,
    val type: SearchType? = null,
    val person: Person? = null,
) {
    enum class Kind { PERSON, PLACE, DATE, TYPE, ALBUM, LABEL, TEXT }
}

data class SearchResults(
    val query: SearchQuery,
    val photoCount: Int,
    val textCount: Int,
    val places: List<PlaceGroup>,
    val albums: List<AlbumHit>,
    val types: List<TypeHit>,
    val people: List<Person> = emptyList(),
)

data class IndexProgress(val done: Int, val total: Int, val running: Boolean) {
    val complete: Boolean get() = done >= total
}

interface SearchRepository {
    fun parse(text: String): SearchQuery

    fun places(): Flow<List<PlaceGroup>>

    suspend fun results(text: String): SearchResults

    suspend fun suggestions(text: String, limit: Int = 5): List<SearchSuggestion>

    fun recent(): Flow<List<String>>

    suspend fun addRecent(text: String)

    suspend fun clearRecent()

    fun progress(): Flow<IndexProgress>

    fun refreshIndex()
}

@Singleton
class RoomSearchRepository @Inject constructor(
    private val dao: SearchDao,
    private val media: MediaRepository,
    private val collections: CollectionsRepository,
    private val index: SearchIndex,
    private val people: PeopleRepository,
    private val scheduler: SearchScheduler,
    @param:MediaScope private val scope: CoroutineScope,
) : SearchRepository {

    override fun parse(text: String): SearchQuery = SearchQuery.parse(text, LocalDate.now())

    override fun places(): Flow<List<PlaceGroup>> = dao.observePlaces().mapLatest { rows ->
        val covers = media.getAll(rows.map { it.coverId }).associateBy { it.id }
        rows.map { PlaceGroup(it.country, it.region, it.city, it.count, covers[it.coverId]) }
    }

    override suspend fun results(text: String): SearchResults {
        val query = parse(text)
        val photoCount = if (query.isEmpty) 0 else media.count(MediaFilter.Search(query))
        val textCount = if (query.terms.isEmpty()) 0 else media.count(MediaFilter.Search(query.copy(ocrOnly = true, dates = emptyList(), types = emptySet())))
        val terms = SearchText.tokens(text)
        return SearchResults(
            query = query,
            photoCount = photoCount,
            textCount = textCount,
            places = matchingPlaces(query.terms.ifEmpty { terms }),
            albums = matchingAlbums(terms),
            types = matchingTypes(query, terms.lastOrNull()),
            people = matchingPeople(query.terms),
        )
    }

    private suspend fun matchingPeople(terms: List<String>): List<Person> {
        if (terms.isEmpty()) return emptyList()
        return people.people().first().filter { matchesPerson(it, terms) }
    }

    private fun matchesPerson(p: Person, terms: List<String>): Boolean {
        if (p.isMe && SearchQueryParser.ME_TERM in terms) return true
        val words = SearchText.tokens(p.name)
        return words.isNotEmpty() && terms.any { t -> words.any { it.startsWith(t) } }
    }

    private suspend fun matchingPlaces(terms: List<String>): List<PlaceGroup> {
        if (terms.isEmpty()) return emptyList()
        return places().first().filter { p -> SearchText.matchesAll(placeText(p), terms) }
    }

    private fun placeText(p: PlaceGroup) = SearchText.fold(
        listOfNotNull(p.city, p.region, p.place.countryName(Locale.getDefault()), p.place.countryName(Locale.ENGLISH))
            .joinToString(" "),
    )

    private suspend fun matchingAlbums(terms: List<String>): List<AlbumHit> {
        if (terms.isEmpty()) return emptyList()
        val user = collections.allUserAlbums().first().filter { !it.isFolder }
            .filter { SearchText.matchesAll(SearchText.fold(it.title), terms) }
        val device = collections.deviceAlbums().first()
            .filter { SearchText.matchesAll(SearchText.fold(it.name), terms) }
        val covers = media.getAll(user.mapNotNull { it.coverId } + device.map { it.coverId }).associateBy { it.id }
        return user.map { AlbumHit(CollectionRef.Album(it.id).key, it.title, it.count, it.coverId?.let(covers::get)) } +
            device.map { AlbumHit(CollectionRef.Device(it.bucketId).key, it.name, it.count, covers[it.coverId]) }
    }

    private suspend fun matchingTypes(query: SearchQuery, last: String?): List<TypeHit> {
        val types = LinkedHashSet(query.types)
        if (last != null && last.length >= 2) {
            SearchQueryParser.TYPE_WORDS.filter { (words, _) -> words.size == 1 && words[0].startsWith(last) }
                .forEach { types += it.second }
        }
        return types.map { TypeHit(it, typeCount(it)) }.filter { it.count > 0 }
    }

    private suspend fun typeCount(type: SearchType): Int =
        media.count(type.filter ?: MediaFilter.Search(SearchQuery(type.name, types = setOf(type))))

    override suspend fun suggestions(text: String, limit: Int): List<SearchSuggestion> {
        val tokens = SearchText.tokens(text)
        val last = tokens.lastOrNull() ?: return emptyList()
        val head = tokens.dropLast(1)
        fun complete(word: String) = (text.trimEnd().dropLast(lastWordLength(text)) + word).trim() + " "
        val out = ArrayList<SearchSuggestion>()

        people.people().first().forEach { p ->
            val name = p.name ?: return@forEach
            val words = SearchText.tokens(name)
            val byName = words.any { it.startsWith(last) } && SearchText.matchesHead(SearchText.fold(name), head)
            val asMe = p.isMe && last.length >= 2 && SearchQueryParser.ME_WORDS.any { it.startsWith(last) }
            if (byName || asMe) {
                out += SearchSuggestion(SearchSuggestion.Kind.PERSON, complete(name), p.photoCount, title = name, person = p)
            }
        }
        places().first().forEach { p ->
            val folded = SearchText.fold(p.city)
            if (folded.split(' ').any { it.startsWith(last) } && SearchText.matchesHead(placeText(p), head)) {
                out += SearchSuggestion(SearchSuggestion.Kind.PLACE, complete(p.city), p.count, title = p.city)
            }
        }
        if (last.length >= 2) {
            SearchQueryParser.MONTHS.entries.filter { it.key.startsWith(last) }
                .filter { (name, _) -> isLocalMonthName(name) }
                .forEach { (name, month) ->
                    val count = media.count(MediaFilter.Search(parse(complete(name))))
                    if (count > 0) out += SearchSuggestion(SearchSuggestion.Kind.DATE, complete(monthName(month)), count, month = month)
                }
            matchingTypes(SearchQuery(""), last).forEach { hit ->
                out += SearchSuggestion(SearchSuggestion.Kind.TYPE, text.trimEnd().dropLast(lastWordLength(text)), hit.count, type = hit.type)
            }
            matchingAlbums(head + last).take(2).forEach { a ->
                out += SearchSuggestion(SearchSuggestion.Kind.ALBUM, a.title + " ", a.count, title = a.title)
            }
            LabelVocabulary.suggestions.entries.filter { it.key.startsWith(last) }.take(3).forEach { (folded, name) ->
                val count = media.count(MediaFilter.Search(SearchQuery(folded, terms = listOf(folded))))
                if (count > 0) out += SearchSuggestion(SearchSuggestion.Kind.LABEL, complete(name), count, title = name)
            }
        }
        val distinct = out.distinctBy { it.kind to SearchText.fold(it.title) + it.type + it.month }
            .sortedWith(compareByDescending<SearchSuggestion> { it.kind == SearchSuggestion.Kind.PERSON }.thenByDescending { it.count })
            .take(limit - 1)
        val whole = media.count(MediaFilter.Search(parse(text)))
        return distinct + SearchSuggestion(SearchSuggestion.Kind.TEXT, text.trim() + " ", whole, title = text.trim())
    }

    private fun lastWordLength(text: String): Int {
        val trimmed = text.trimEnd()
        var i = trimmed.length
        while (i > 0 && trimmed[i - 1].isLetterOrDigit()) i--
        return trimmed.length - i
    }

    /** Month names in the app's language only, so "march" is not offered to a Portuguese user. */
    private fun isLocalMonthName(folded: String): Boolean {
        val month = SearchQueryParser.MONTHS.getValue(folded)
        return SearchText.fold(monthName(month)) == folded
    }

    private fun monthName(month: Int): String =
        java.time.Month.of(month).getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, Locale.getDefault())
            .replaceFirstChar { it.titlecase(Locale.getDefault()) }

    override fun recent(): Flow<List<String>> = dao.observeRecent(RECENT_LIMIT).map { list -> list.map { it.text } }

    override suspend fun addRecent(text: String) {
        val clean = text.trim()
        val key = SearchText.fold(clean)
        if (key.isEmpty()) return
        dao.upsertRecent(SearchRecentEntity(key, clean, System.currentTimeMillis()))
        dao.trimRecent(RECENT_LIMIT)
    }

    override suspend fun clearRecent() = dao.clearRecent()

    override fun progress(): Flow<IndexProgress> = combine(
        dao.observeMlEligible(),
        dao.observeMlPending(SearchMlIndexer.VERSION),
        scheduler.running,
    ) { total, pending, running -> IndexProgress(done = total - pending, total = total, running = running) }
        .distinctUntilChanged()

    override fun refreshIndex() {
        scope.launch { runCatching { index.refresh() } }
    }

    private companion object {
        const val RECENT_LIMIT = 8
    }
}
