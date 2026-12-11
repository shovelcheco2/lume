package io.github.shovelcheco2.lume.core.media.search

import android.util.Log
import io.github.shovelcheco2.lume.core.database.dao.SearchDao
import io.github.shovelcheco2.lume.core.database.model.GeoCacheEntity
import io.github.shovelcheco2.lume.core.database.model.SearchDocSource
import io.github.shovelcheco2.lume.core.database.model.SearchFtsEntity
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class SearchIndex @Inject constructor(private val dao: SearchDao) {
    private val mutex = Mutex()

    suspend fun refresh(batch: Int = 500): Int = mutex.withLock {
        val started = System.currentTimeMillis()
        val geo = dao.geoCache().associateBy { it.cell }
        var after = Long.MIN_VALUE
        var written = 0
        while (true) {
            currentCoroutineContext().ensureActive()
            val rows = dao.docSources(after, batch)
            if (rows.isEmpty()) break
            val changed = rows.mapNotNull { row ->
                val doc = SearchDocBuilder.build(row, row.geoCell()?.let(geo::get))
                doc.takeIf { !SearchDocBuilder.sameAsStored(it, row) }
            }
            dao.replaceDocs(changed)
            written += changed.size
            after = rows.last().id
        }
        dao.prune()
        if (written > 0) Log.i(TAG, "search documents written=$written ms=${System.currentTimeMillis() - started}")
        written
    }

    private companion object {
        const val TAG = "LumeSearch"
    }
}

internal fun SearchDocSource.geoCell(): String? {
    val lat = latitude ?: return null
    val lon = longitude ?: return null
    return geoCellKey(lat, lon)
}

internal fun geoCellKey(lat: Double, lon: Double): String = "${(lat * 100).roundToInt()},${(lon * 100).roundToInt()}"

internal object SearchDocBuilder {
    private const val MAX_OCR = 4000
    private val ENGLISH = Locale.ENGLISH
    private val PORTUGUESE = Locale.forLanguageTag("pt-BR")

    fun build(row: SearchDocSource, geo: GeoCacheEntity?): SearchFtsEntity {
        val country = row.placeCountry?.takeIf { it.isNotEmpty() }
        val place = listOfNotNull(
            row.placeCity,
            row.placeRegion,
            country?.let { Locale.of("", it).getDisplayCountry(PORTUGUESE) },
            country?.let { Locale.of("", it).getDisplayCountry(ENGLISH) },
            geo?.subLocality,
            geo?.locality,
            geo?.adminArea,
        )
        // People share the album column: it already means "named sets this item belongs to", and a new FTS column
        // would need the whole index rebuilt.
        val albums = row.albums?.split(SearchDocSource.ALBUM_SEPARATOR).orEmpty() + listOfNotNull(row.bucketName) +
            peopleWords(row.people)
        return SearchFtsEntity(
            mediaId = row.id,
            name = SearchText.fileName(row.displayName),
            place = joinFolded(place),
            album = joinFolded(albums),
            ocr = SearchText.fold(row.ocr).take(MAX_OCR),
            labels = row.labels.orEmpty(),
            caption = SearchText.fold(row.caption),
        )
    }

    private fun peopleWords(people: String?): List<String> = people?.split(SearchDocSource.ALBUM_SEPARATOR).orEmpty()
        .flatMap { entry ->
            if (entry.startsWith(SearchDocSource.ME_MARK)) listOf(SearchQueryParser.ME_TERM) + entry.removePrefix(SearchDocSource.ME_MARK) else listOf(entry)
        }

    fun sameAsStored(doc: SearchFtsEntity, row: SearchDocSource): Boolean =
        row.docName == doc.name && row.docPlace == doc.place && row.docAlbum == doc.album &&
            row.docOcr == doc.ocr && row.docLabels == doc.labels && row.docCaption == doc.caption

    private fun joinFolded(parts: List<String>): String {
        val out = LinkedHashSet<String>()
        parts.forEach { SearchText.tokens(it).forEach(out::add) }
        return out.joinToString(" ")
    }
}
