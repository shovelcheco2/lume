package io.github.shovelcheco2.lume.core.media.repository

import android.net.Uri
import androidx.core.net.toUri
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import io.github.shovelcheco2.lume.core.database.dao.MediaDao
import io.github.shovelcheco2.lume.core.database.model.BucketRow
import io.github.shovelcheco2.lume.core.database.model.DateGroupRow
import io.github.shovelcheco2.lume.core.database.model.MediaEntity
import io.github.shovelcheco2.lume.core.database.model.MediaKind
import io.github.shovelcheco2.lume.core.database.model.MotionState
import io.github.shovelcheco2.lume.core.database.model.VaultState
import io.github.shovelcheco2.lume.core.media.vault.VaultFiles
import io.github.shovelcheco2.lume.core.media.model.DateGranularity
import io.github.shovelcheco2.lume.core.media.model.DateGroup
import io.github.shovelcheco2.lume.core.media.model.DeviceAlbum
import io.github.shovelcheco2.lume.core.media.model.MediaCounts
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.MediaType
import io.github.shovelcheco2.lume.core.media.model.MotionPhotoInfo
import io.github.shovelcheco2.lume.core.media.model.Place
import io.github.shovelcheco2.lume.core.media.model.SortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

interface MediaRepository {
    fun paged(
        filter: MediaFilter = MediaFilter.All,
        order: SortOrder = SortOrder.NEWEST_FIRST,
        pageSize: Int = DEFAULT_PAGE_SIZE,
        initialPosition: Int? = null,
    ): Flow<PagingData<MediaItem>>

    suspend fun count(filter: MediaFilter): Int

    /**
     * Position in [filter] sorted by [order] of the first item taken on or after (or before, when descending)
     * the local day `yyyyMMdd`. Only meaningful for capture-date orders.
     */
    suspend fun positionOfDay(filter: MediaFilter, order: SortOrder, day: Int): Int

    fun observe(filter: MediaFilter, order: SortOrder = SortOrder.NEWEST_FIRST, limit: Int? = null): Flow<List<MediaItem>>

    suspend fun ids(filter: MediaFilter, order: SortOrder = SortOrder.NEWEST_FIRST): List<Long>

    suspend fun get(id: Long): MediaItem?

    fun observeItem(id: Long): Flow<MediaItem?>

    suspend fun getAll(ids: List<Long>): List<MediaItem>

    fun dateGroups(granularity: DateGranularity): Flow<List<DateGroup>>

    suspend fun representatives(group: DateGroup, limit: Int): List<MediaItem>

    fun albums(): Flow<List<DeviceAlbum>>

    fun counts(): Flow<MediaCounts>

    companion object {
        const val DEFAULT_PAGE_SIZE = 120
    }
}

class RoomMediaRepository @Inject constructor(
    private val dao: MediaDao,
) : MediaRepository {

    override fun paged(
        filter: MediaFilter,
        order: SortOrder,
        pageSize: Int,
        initialPosition: Int?,
    ): Flow<PagingData<MediaItem>> =
        Pager(
            // Room's paging source takes the row offset as key, so the first page can start anywhere (the end, for
            // a library that opens on its newest items).
            initialKey = initialPosition?.let { (it - pageSize * 3 / 2).coerceAtLeast(0) },
            config = PagingConfig(
                pageSize = pageSize,
                prefetchDistance = pageSize,
                initialLoadSize = pageSize * 3,
                enablePlaceholders = true,
                // No maxSize: dropping pages raced with Room invalidations during flings and crashed inside Paging
                // (IndexOutOfBounds in PageFetcherSnapshotState.currentPagingState). Rows are small; keeping every
                // loaded page costs a few MB even for very large libraries.
            ),
        ) { dao.pagingSource(MediaQueries.select(filter, order)) }
            .flow
            .map { data -> data.map { it.toItem() } }

    override suspend fun count(filter: MediaFilter): Int = dao.count(MediaQueries.count(filter))

    override suspend fun positionOfDay(filter: MediaFilter, order: SortOrder, day: Int): Int =
        dao.count(MediaQueries.countBeforeDay(filter, order, day))

    override fun observe(filter: MediaFilter, order: SortOrder, limit: Int?): Flow<List<MediaItem>> =
        dao.observeList(MediaQueries.select(filter, order, limit)).map { list -> list.map { it.toItem() } }

    override suspend fun ids(filter: MediaFilter, order: SortOrder): List<Long> =
        dao.ids(MediaQueries.selectIds(filter, order))

    override suspend fun get(id: Long): MediaItem? = dao.get(id)?.toItem()

    override fun observeItem(id: Long): Flow<MediaItem?> = dao.observe(id).map { it?.toItem() }.distinctUntilChanged()

    override suspend fun getAll(ids: List<Long>): List<MediaItem> {
        val byId = HashMap<Long, MediaEntity>(ids.size)
        ids.chunked(900).forEach { chunk -> dao.getAll(chunk).forEach { byId[it.id] = it } }
        return ids.mapNotNull { byId[it]?.toItem() }
    }

    override fun dateGroups(granularity: DateGranularity): Flow<List<DateGroup>> =
        dao.observeDateGroups(granularity.divisor)
            .map { rows -> rows.map { it.toGroup(granularity) } }
            .distinctUntilChanged()

    override suspend fun representatives(group: DateGroup, limit: Int): List<MediaItem> {
        val range = group.dayRange
        return dao.representatives(range.fromDay, range.toDay, limit).map { it.toItem() }
    }

    override fun albums(): Flow<List<DeviceAlbum>> =
        dao.observeBuckets().map { rows -> rows.map { it.toAlbum() } }.distinctUntilChanged()

    override fun counts(): Flow<MediaCounts> = dao.observeCounts().map {
        MediaCounts(
            total = it.total,
            photos = it.photos,
            videos = it.videos,
            favorites = it.favorites,
            hidden = it.hidden,
            trashed = it.trashed,
            motionPhotos = it.motionPhotos,
            livePhotos = it.livePhotos,
        )
    }.distinctUntilChanged()
}

internal fun MediaEntity.toItem(): MediaItem {
    val itemUri = uri.toUri()
    return MediaItem(
        id = id,
        volume = volume,
        uri = itemUri,
        displayName = displayName,
        mimeType = mimeType,
        type = if (mediaType == MediaKind.VIDEO) MediaType.VIDEO else MediaType.IMAGE,
        dateTaken = dateTaken,
        localDay = localDay,
        dateModified = dateModified,
        width = width,
        height = height,
        orientation = orientation,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        bucketId = bucketId,
        bucketName = bucketName,
        relativePath = relativePath,
        isFavorite = isFavorite,
        isTrashed = isTrashed,
        isHidden = isHidden,
        motionPhoto = if (motionState == MotionState.MOTION_PHOTO && motionVideoOffset > 0) {
            MotionPhotoInfo(motionVideoOffset, motionPresentationUs)
        } else {
            null
        },
        livePhotoVideo = pairedVideoId?.let {
            if (volume == VaultState.VOLUME) VaultFiles.companionUri(itemUri, -it) else videoUri(itemUri, it)
        },
        caption = caption,
        latitude = latitude,
        longitude = longitude,
        place = placeOf(placeCity, placeRegion, placeCountry),
        isScreenshot = isScreenshot,
        isScreenRecording = isScreenRecording,
    )
}

private fun videoUri(stillUri: Uri, videoId: Long): Uri {
    val volume = stillUri.pathSegments.firstOrNull() ?: "external"
    return android.provider.MediaStore.Video.Media.getContentUri(volume).buildUpon()
        .appendPath(videoId.toString()).build()
}

internal fun placeOf(city: String?, region: String?, country: String?): Place? =
    if (country.isNullOrEmpty() && city == null) null else Place(city, region, country?.ifEmpty { null })

internal fun DateGroupRow.toGroup(granularity: DateGranularity) =
    DateGroup(granularity, period, count, startDate, endDate, coverId)

internal fun BucketRow.toAlbum() = DeviceAlbum(
    bucketId = bucketId,
    name = bucketName ?: relativePath?.trimEnd('/')?.substringAfterLast('/').orEmpty(),
    relativePath = relativePath,
    count = count,
    latestDate = latestDate,
    coverId = coverId,
)
