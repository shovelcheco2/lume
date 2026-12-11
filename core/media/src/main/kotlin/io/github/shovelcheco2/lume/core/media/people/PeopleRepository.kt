package io.github.shovelcheco2.lume.core.media.people

import android.net.Uri
import io.github.shovelcheco2.lume.core.database.dao.PeopleDao
import io.github.shovelcheco2.lume.core.database.model.PersonRow
import io.github.shovelcheco2.lume.core.media.di.MediaScope
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.search.SearchIndex
import io.github.shovelcheco2.lume.core.media.thumbnail.FaceCrop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class Person(
    val id: Long,
    val name: String?,
    val isFavorite: Boolean,
    val isMe: Boolean,
    val isPet: Boolean,
    val photoCount: Int,
    val face: FaceCrop?,
) {
    val filter: MediaFilter get() = MediaFilter.Person(id)
}

data class PhotoFace(
    val faceId: Long,
    val personId: Long?,
    val name: String?,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

interface PeopleRepository {
    fun people(): Flow<List<Person>>

    fun person(id: Long): Flow<Person?>

    fun facesIn(mediaId: Long): Flow<List<PhotoFace>>

    fun pending(): Flow<Int>

    suspend fun rename(id: Long, name: String?)

    suspend fun setFavorite(id: Long, favorite: Boolean)

    suspend fun setMe(id: Long, me: Boolean)

    suspend fun remove(id: Long)

    suspend fun setKeyPhoto(id: Long, mediaId: Long)

    suspend fun removePhotos(id: Long, mediaIds: Collection<Long>)

    suspend fun merge(from: Long, into: Long)

    suspend fun mergeAll(ids: List<Long>)

    suspend fun reset()
}

@Singleton
class RoomPeopleRepository @Inject constructor(
    private val dao: PeopleDao,
    private val indexer: PeopleIndexer,
    private val index: SearchIndex,
    @param:MediaScope private val scope: CoroutineScope,
) : PeopleRepository {

    override fun people(): Flow<List<Person>> =
        dao.observePeople(MIN_PHOTOS).map { rows -> rows.map { it.toPerson() } }.distinctUntilChanged()

    override fun person(id: Long): Flow<Person?> = dao.observePerson(id).map { it?.toPerson() }.distinctUntilChanged()

    override fun facesIn(mediaId: Long): Flow<List<PhotoFace>> = dao.observeFacesOf(mediaId).map { rows ->
        rows.map { PhotoFace(it.faceId, it.personId, it.name, it.boxLeft, it.boxTop, it.boxRight, it.boxBottom) }
    }.distinctUntilChanged()

    override fun pending(): Flow<Int> = dao.observeScanPending(PeopleIndexer.VERSION)

    override suspend fun rename(id: Long, name: String?) {
        dao.rename(id, name?.trim()?.ifEmpty { null })
        refreshSearch()
    }

    override suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)

    override suspend fun setMe(id: Long, me: Boolean) {
        dao.setMe(id, me)
        refreshSearch()
    }

    override suspend fun remove(id: Long) {
        dao.setHidden(id, 1)
        refreshSearch()
    }

    private fun refreshSearch() {
        scope.launch { runCatching { index.refresh() } }
    }

    override suspend fun setKeyPhoto(id: Long, mediaId: Long) = dao.setKeyPhoto(id, mediaId)

    override suspend fun removePhotos(id: Long, mediaIds: Collection<Long>) {
        mediaIds.chunked(900).forEach { dao.removeFromPerson(id, it) }
        dao.markEdited(id)
        dao.refreshKeyFaces()
    }

    override suspend fun merge(from: Long, into: Long) {
        if (from == into) return
        dao.merge(from, into)
        dao.refreshKeyFaces()
        refreshSearch()
    }

    override suspend fun mergeAll(ids: List<Long>) {
        val chosen = people().first().filter { it.id in ids }
        val target = mergeTarget(ids, chosen) ?: return
        val favorite = chosen.any { it.isFavorite }
        chosen.filter { it.id != target }.forEach { merge(it.id, target) }
        if (favorite) setFavorite(target, true)
    }

    override suspend fun reset() {
        dao.resetPeople()
        indexer.regroup()
    }

    private fun PersonRow.toPerson(): Person {
        val uri = keyUri
        val media = keyMediaId
        val l = keyLeft
        val t = keyTop
        val r = keyRight
        val b = keyBottom
        val face = if (uri != null && media != null && l != null && t != null && r != null && b != null) {
            FaceCrop(Uri.parse(uri), media, keyDateModified ?: 0L, l, t, r, b)
        } else {
            null
        }
        return Person(id, name, isFavorite, isMe, isPet = kind == 1, photoCount = photoCount, face = face)
    }

    private companion object {
        /** An unnamed group shows up once it has this many photos, so passers-by do not fill the grid. */
        const val MIN_PHOTOS = 3
    }
}

fun mergeTarget(picked: List<Long>, people: List<Person>): Long? {
    val byId = people.associateBy { it.id }
    val order = picked.filter { it in byId }
    return order.firstOrNull { byId.getValue(it).name != null } ?: order.firstOrNull()
}
