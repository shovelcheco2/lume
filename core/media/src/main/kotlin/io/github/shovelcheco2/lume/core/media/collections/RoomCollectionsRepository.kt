package io.github.shovelcheco2.lume.core.media.collections

import androidx.paging.PagingData
import io.github.shovelcheco2.lume.core.database.dao.AlbumDao
import io.github.shovelcheco2.lume.core.database.dao.CollectionPrefsDao
import io.github.shovelcheco2.lume.core.database.dao.MediaDao
import io.github.shovelcheco2.lume.core.database.dao.TripDao
import io.github.shovelcheco2.lume.core.database.model.TripExclusionEntity
import io.github.shovelcheco2.lume.core.database.model.AlbumEntity
import io.github.shovelcheco2.lume.core.database.model.AlbumRow
import io.github.shovelcheco2.lume.core.database.model.CollectionSectionEntity
import io.github.shovelcheco2.lume.core.database.model.LocatedRow
import io.github.shovelcheco2.lume.core.media.model.DateGranularity
import io.github.shovelcheco2.lume.core.media.model.DateGroup
import io.github.shovelcheco2.lume.core.media.model.DeviceAlbum
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.SortOrder
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.core.media.repository.placeOf
import io.github.shovelcheco2.lume.core.media.repository.toGroup
import io.github.shovelcheco2.lume.core.media.repository.toItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

class RoomCollectionsRepository internal constructor(
    private val media: MediaRepository,
    private val mediaDao: MediaDao,
    private val albumDao: AlbumDao,
    private val prefsDao: CollectionPrefsDao,
    private val tripDao: TripDao,
    private val clock: Clock,
) : CollectionsRepository {

    @Inject
    constructor(
        media: MediaRepository,
        mediaDao: MediaDao,
        albumDao: AlbumDao,
        prefsDao: CollectionPrefsDao,
        tripDao: TripDao,
    ) : this(media, mediaDao, albumDao, prefsDao, tripDao, Clock.systemDefaultZone())

    private val tripPlanner = TripPlanner()

    override fun deviceAlbums(): Flow<List<DeviceAlbum>> = media.albums()

    override fun userAlbums(parentFolderId: Long?): Flow<List<UserAlbum>> =
        albumDao.observeChildren(parentFolderId).map { rows -> rows.map { it.toAlbum() } }.distinctUntilChanged()

    override fun allUserAlbums(): Flow<List<UserAlbum>> =
        albumDao.observeAllAlbums().map { rows -> rows.map { it.toAlbum() } }.distinctUntilChanged()

    override fun userAlbum(id: Long): Flow<UserAlbum?> = albumDao.observeRow(id).map { it?.toAlbum() }.distinctUntilChanged()

    override fun albumsContaining(mediaId: Long): Flow<List<Long>> =
        albumDao.observeAlbumsContaining(mediaId).distinctUntilChanged()

    override suspend fun createAlbum(title: String, parentFolderId: Long?, mediaIds: List<Long>): Long {
        val now = clock.millis()
        return albumDao.createAlbum(
            AlbumEntity(title = title.trim(), createdAt = now, sortOrder = 0, parentFolderId = parentFolderId),
            mediaIds,
            now,
        )
    }

    override suspend fun createFolder(title: String, parentFolderId: Long?): Long =
        albumDao.createAlbum(
            AlbumEntity(title = title.trim(), createdAt = clock.millis(), sortOrder = 0, parentFolderId = parentFolderId, isFolder = true),
            emptyList(),
            clock.millis(),
        )

    override suspend fun rename(id: Long, title: String) = albumDao.rename(id, title.trim())

    override suspend fun delete(id: Long) {
        albumDao.delete(id)
        prefsDao.deletePinned(CollectionRef.Album(id).key)
    }

    override suspend fun setCover(albumId: Long, mediaId: Long?) = albumDao.setCover(albumId, mediaId)

    override suspend fun addToAlbum(albumId: Long, mediaIds: List<Long>): Int =
        albumDao.addItems(albumId, mediaIds, clock.millis())

    override suspend fun removeFromAlbum(albumId: Long, mediaIds: List<Long>): Int = albumDao.removeItems(albumId, mediaIds)

    override suspend fun moveAlbum(id: Long, parentFolderId: Long?) {
        // A folder cannot go inside itself or one of its descendants.
        var p = parentFolderId
        while (p != null) {
            require(p != id) { "cannot move a folder into itself" }
            p = albumDao.parentOf(p)
        }
        albumDao.moveToEnd(id, parentFolderId)
    }

    override suspend fun reorderAlbums(orderedIds: List<Long>) = albumDao.reorder(orderedIds)

    override fun albumItems(albumId: Long, order: SortOrder): Flow<PagingData<MediaItem>> =
        media.paged(MediaFilter.UserAlbum(albumId), order)

    override fun smartCounts(): Flow<SmartCounts> = mediaDao.observeSmartCounts().map {
        SmartCounts(
            mapOf(
                SmartCollection.VIDEOS to it.videos,
                SmartCollection.SELFIES to it.selfies,
                SmartCollection.LIVE_PHOTOS to it.live,
                SmartCollection.PANORAMAS to it.panoramas,
                SmartCollection.SCREENSHOTS to it.screenshots,
                SmartCollection.SCREEN_RECORDINGS to it.screenRecordings,
                SmartCollection.ANIMATED to it.animated,
                SmartCollection.FAVORITES to it.favorites,
                SmartCollection.HIDDEN to it.hidden,
                SmartCollection.RECENTLY_DELETED to it.trashed,
                SmartCollection.IMPORTS to it.imports,
                SmartCollection.NOT_IN_ANY_ALBUM to it.notInAnyAlbum,
                SmartCollection.EDITED to it.edited,
            ),
        )
    }.distinctUntilChanged()

    override fun recentDays(days: Int): Flow<List<DateGroup>> {
        val from = LocalDate.now(clock).minusDays((days - 1).coerceAtLeast(0).toLong())
        val fromKey = from.year * 10000 + from.monthValue * 100 + from.dayOfMonth
        return mediaDao.observeDaysSince(fromKey)
            .map { rows -> rows.map { it.toGroup(DateGranularity.DAY) } }
            .distinctUntilChanged()
    }

    override fun featured(limit: Int): Flow<List<MediaItem>> {
        val favorites = limit / 2
        return combine(mediaDao.observeFeaturedFavorites(favorites), mediaDao.observeFeaturedDaily(limit)) { favs, daily ->
            (favs + daily).distinctBy { it.id }.take(limit).map { it.toItem() }
        }.distinctUntilChanged()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun trips(): Flow<List<Trip>> =
        mediaDao.observeLocatedForTrips()
            .distinctUntilChanged()
            .mapLatest { rows -> buildTrips(rows) }
            .flowOn(Dispatchers.Default)
            .distinctUntilChanged()

    override fun located(): Flow<List<GeoPoint>> =
        mediaDao.observeLocated()
            .distinctUntilChanged()
            .map { rows -> rows.map { GeoPoint(it.id, it.latitude, it.longitude, it.dateTaken, it.placeCity) } }
            .flowOn(Dispatchers.Default)

    private suspend fun buildTrips(rows: List<LocatedRow>): List<Trip> {
        val points = rows.map {
            LocatedPoint(it.id, it.localDay, it.latitude, it.longitude, placeOf(it.placeCity, it.placeRegion, it.placeCountry))
        }
        return tripPlanner.plan(points).mapNotNull { planned ->
            val range = MediaFilter.Trip(planned.fromDay, planned.toDay)
            val count = media.count(range)
            val cover = mediaDao.tripRepresentatives(planned.fromDay, planned.toDay, 1).firstOrNull()?.id
                ?: planned.pointIds.firstOrNull()
                ?: return@mapNotNull null
            Trip(planned.fromDay, planned.toDay, count, cover, planned.place, planned.cities)
        }
    }

    override suspend fun excludeFromTrips(mediaIds: Collection<Long>) =
        tripDao.exclude(mediaIds.distinct().map { TripExclusionEntity(it) })

    override suspend fun restoreTripItems(fromDay: Int, toDay: Int) = tripDao.restoreRange(fromDay, toDay)

    override suspend fun tripExcludedIds(): Set<Long> = tripDao.excludedIds().toSet()

    override fun tripExcludedCount(fromDay: Int, toDay: Int): Flow<Int> =
        tripDao.observeExcludedCount(fromDay, toDay).distinctUntilChanged()

    override fun pinned(): Flow<List<CollectionRef>> =
        prefsDao.observePinned().map { rows -> rows.map { CollectionRef.parse(it.key) } }.distinctUntilChanged()

    override suspend fun setPinned(ref: CollectionRef, pinned: Boolean) {
        if (pinned) prefsDao.pin(ref.key) else prefsDao.deletePinned(ref.key)
    }

    override suspend fun reorderPinned(ordered: List<CollectionRef>) = prefsDao.replacePinned(ordered.map { it.key })

    override fun sections(): Flow<List<SectionState>> =
        prefsDao.observeSections().map { mergeSections(it) }.distinctUntilChanged()

    override suspend fun setSectionCollapsed(section: CollectionSection, collapsed: Boolean) =
        updateSections { if (it.section == section) it.copy(collapsed = collapsed) else it }

    override suspend fun setSectionVisible(section: CollectionSection, visible: Boolean) =
        updateSections { if (it.section == section) it.copy(visible = visible) else it }

    override suspend fun setAllSectionsCollapsed(collapsed: Boolean) = updateSections { it.copy(collapsed = collapsed) }

    override suspend fun reorderSections(ordered: List<CollectionSection>) {
        val current = mergeSections(prefsDao.sections()).associateBy { it.section }
        val order = (ordered + CollectionSection.entries).distinct()
        save(order.map { current.getValue(it) })
    }

    private suspend fun updateSections(transform: (SectionState) -> SectionState) =
        save(mergeSections(prefsDao.sections()).map(transform))

    private suspend fun save(states: List<SectionState>) = prefsDao.putSections(
        states.mapIndexed { i, s -> CollectionSectionEntity(s.section.name, i, s.collapsed, s.visible) },
    )

    override suspend fun setCaption(mediaId: Long, caption: String?) =
        mediaDao.setCaption(mediaId, caption?.trim()?.ifEmpty { null })

    internal companion object {
        fun mergeSections(rows: List<CollectionSectionEntity>): List<SectionState> {
            val stored = rows.mapNotNull { row ->
                CollectionSection.entries.firstOrNull { it.name == row.section }
                    ?.let { SectionState(it, visible = row.visible, collapsed = row.collapsed) }
            }
            val seen = stored.mapTo(HashSet()) { it.section }
            return stored + CollectionSection.entries.filterNot { it in seen }.map { SectionState(it) }
        }
    }
}

internal fun AlbumRow.toAlbum() = UserAlbum(
    id = id,
    title = title,
    createdAt = createdAt,
    sortOrder = sortOrder,
    isFolder = isFolder,
    parentFolderId = parentFolderId,
    count = count,
    explicitCoverId = coverMediaId,
    coverId = coverId,
)
