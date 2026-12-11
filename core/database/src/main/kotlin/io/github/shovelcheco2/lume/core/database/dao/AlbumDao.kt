package io.github.shovelcheco2.lume.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import io.github.shovelcheco2.lume.core.database.model.AlbumEntity
import io.github.shovelcheco2.lume.core.database.model.AlbumItemEntity
import io.github.shovelcheco2.lume.core.database.model.AlbumRow
import kotlinx.coroutines.flow.Flow

@Dao
interface AlbumDao {
    @Query(ROW_SELECT + " WHERE a.parentFolderId IS :parentId ORDER BY a.sortOrder, a.id")
    fun observeChildren(parentId: Long?): Flow<List<AlbumRow>>

    @Query(ROW_SELECT + " WHERE a.isFolder = 0 ORDER BY a.title COLLATE NOCASE, a.id")
    fun observeAllAlbums(): Flow<List<AlbumRow>>

    @Query(ROW_SELECT + " WHERE a.id = :id")
    fun observeRow(id: Long): Flow<AlbumRow?>

    @Query("SELECT * FROM album WHERE id = :id")
    suspend fun get(id: Long): AlbumEntity?

    @Query("SELECT albumId FROM album_item WHERE mediaId = :mediaId")
    suspend fun albumsOf(mediaId: Long): List<Long>

    @Query("SELECT albumId FROM album_item WHERE mediaId = :mediaId")
    fun observeAlbumsContaining(mediaId: Long): Flow<List<Long>>

    @Insert
    suspend fun insert(album: AlbumEntity): Long

    @Query("SELECT IFNULL(MAX(sortOrder) + 1, 0) FROM album WHERE parentFolderId IS :parentId")
    suspend fun nextSortOrder(parentId: Long?): Int

    @Query("UPDATE album SET title = :title WHERE id = :id")
    suspend fun rename(id: Long, title: String)

    @Query("UPDATE album SET coverMediaId = :mediaId WHERE id = :id")
    suspend fun setCover(id: Long, mediaId: Long?)

    @Query("UPDATE album SET parentFolderId = :parentId, sortOrder = :sortOrder WHERE id = :id")
    suspend fun move(id: Long, parentId: Long?, sortOrder: Int)

    @Query("UPDATE album SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun setSortOrder(id: Long, sortOrder: Int)

    @Query("DELETE FROM album WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT parentFolderId FROM album WHERE id = :id")
    suspend fun parentOf(id: Long): Long?

    @Query("SELECT mediaId FROM album_item WHERE albumId = :albumId AND mediaId IN (:mediaIds)")
    suspend fun existing(albumId: Long, mediaIds: List<Long>): List<Long>

    @Query("SELECT IFNULL(MAX(position) + 1, 0) FROM album_item WHERE albumId = :albumId")
    suspend fun nextPosition(albumId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertItems(items: List<AlbumItemEntity>): List<Long>

    @Query("DELETE FROM album_item WHERE albumId = :albumId AND mediaId IN (:mediaIds)")
    suspend fun deleteItems(albumId: Long, mediaIds: List<Long>): Int

    @Query("UPDATE album SET coverMediaId = NULL WHERE id = :albumId AND coverMediaId IN (:mediaIds)")
    suspend fun clearCoverIfAmong(albumId: Long, mediaIds: List<Long>)

    @Transaction
    suspend fun addItems(albumId: Long, mediaIds: List<Long>, now: Long): Int {
        val unique = mediaIds.distinct()
        if (unique.isEmpty()) return 0
        val present = HashSet<Long>()
        unique.chunked(CHUNK).forEach { present += existing(albumId, it) }
        var position = nextPosition(albumId)
        val rows = unique.filterNot { it in present }.map { AlbumItemEntity(albumId, it, now, position++) }
        rows.chunked(CHUNK).forEach { insertItems(it) }
        return rows.size
    }

    @Transaction
    suspend fun removeItems(albumId: Long, mediaIds: List<Long>): Int {
        var n = 0
        mediaIds.distinct().chunked(CHUNK).forEach {
            n += deleteItems(albumId, it)
            clearCoverIfAmong(albumId, it)
        }
        return n
    }

    @Transaction
    suspend fun createAlbum(album: AlbumEntity, mediaIds: List<Long>, now: Long): Long {
        val id = insert(album.copy(sortOrder = nextSortOrder(album.parentFolderId)))
        addItems(id, mediaIds, now)
        return id
    }

    @Transaction
    suspend fun reorder(orderedIds: List<Long>) {
        orderedIds.forEachIndexed { i, id -> setSortOrder(id, i) }
    }

    @Transaction
    suspend fun moveToEnd(id: Long, parentId: Long?) {
        move(id, parentId, nextSortOrder(parentId))
    }

    companion object {
        private const val CHUNK = 900
        private const val VISIBLE_M = "(m.isTrashed = 0 AND m.isHidden = 0 AND m.pairedImageId IS NULL)"
        const val ROW_SELECT =
            "SELECT a.id, a.title, a.createdAt, a.sortOrder, a.coverMediaId, a.parentFolderId, a.isFolder, " +
                "CASE WHEN a.isFolder THEN (SELECT COUNT(*) FROM album c WHERE c.parentFolderId = a.id) " +
                "ELSE (SELECT COUNT(*) FROM album_item ai JOIN media m ON m.id = ai.mediaId " +
                "WHERE ai.albumId = a.id AND " + VISIBLE_M + ") END AS count, " +
                "COALESCE(" +
                "(SELECT m.id FROM media m WHERE m.id = a.coverMediaId AND " + VISIBLE_M + "), " +
                "(SELECT m.id FROM album_item ai JOIN media m ON m.id = ai.mediaId WHERE ai.albumId = a.id AND " +
                VISIBLE_M + " ORDER BY m.dateTaken DESC, m.id DESC LIMIT 1)) AS coverId " +
                "FROM album a"
    }
}
