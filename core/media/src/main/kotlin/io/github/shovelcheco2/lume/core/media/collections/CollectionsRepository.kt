package io.github.shovelcheco2.lume.core.media.collections

import androidx.paging.PagingData
import io.github.shovelcheco2.lume.core.media.model.DateGroup
import io.github.shovelcheco2.lume.core.media.model.DeviceAlbum
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.SortOrder
import kotlinx.coroutines.flow.Flow

interface CollectionsRepository {

    fun deviceAlbums(): Flow<List<DeviceAlbum>>

    fun userAlbums(parentFolderId: Long? = null): Flow<List<UserAlbum>>

    fun allUserAlbums(): Flow<List<UserAlbum>>

    fun userAlbum(id: Long): Flow<UserAlbum?>

    fun albumsContaining(mediaId: Long): Flow<List<Long>>

    suspend fun createAlbum(title: String, parentFolderId: Long? = null, mediaIds: List<Long> = emptyList()): Long

    suspend fun createFolder(title: String, parentFolderId: Long? = null): Long

    suspend fun rename(id: Long, title: String)

    suspend fun delete(id: Long)

    suspend fun setCover(albumId: Long, mediaId: Long?)

    suspend fun addToAlbum(albumId: Long, mediaIds: List<Long>): Int

    suspend fun removeFromAlbum(albumId: Long, mediaIds: List<Long>): Int

    suspend fun moveAlbum(id: Long, parentFolderId: Long?)

    suspend fun reorderAlbums(orderedIds: List<Long>)

    fun albumItems(albumId: Long, order: SortOrder = SortOrder.OLDEST_FIRST): Flow<PagingData<MediaItem>>

    fun smartCounts(): Flow<SmartCounts>

    fun recentDays(days: Int = 30): Flow<List<DateGroup>>

    fun featured(limit: Int = 24): Flow<List<MediaItem>>

    fun trips(): Flow<List<Trip>>

    fun located(): Flow<List<GeoPoint>>

    /** Takes items out of every trip without touching the files; [restoreTripItems] undoes it for a trip's days. */
    suspend fun excludeFromTrips(mediaIds: Collection<Long>)

    suspend fun restoreTripItems(fromDay: Int, toDay: Int)

    suspend fun tripExcludedIds(): Set<Long>

    fun tripExcludedCount(fromDay: Int, toDay: Int): Flow<Int>

    fun pinned(): Flow<List<CollectionRef>>

    suspend fun setPinned(ref: CollectionRef, pinned: Boolean)

    suspend fun reorderPinned(ordered: List<CollectionRef>)

    fun sections(): Flow<List<SectionState>>

    suspend fun setSectionCollapsed(section: CollectionSection, collapsed: Boolean)

    suspend fun setSectionVisible(section: CollectionSection, visible: Boolean)

    suspend fun setAllSectionsCollapsed(collapsed: Boolean)

    suspend fun reorderSections(ordered: List<CollectionSection>)

    suspend fun setCaption(mediaId: Long, caption: String?)
}
