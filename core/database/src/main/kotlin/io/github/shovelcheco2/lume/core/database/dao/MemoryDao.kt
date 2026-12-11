package io.github.shovelcheco2.lume.core.database.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import io.github.shovelcheco2.lume.core.database.model.MediaFeatureEntity
import io.github.shovelcheco2.lume.core.database.model.MemoryEntity
import io.github.shovelcheco2.lume.core.database.model.MemoryItemEntity
import kotlinx.coroutines.flow.Flow

data class MemoryRow(
    @Embedded val memory: MemoryEntity,
    val itemCount: Int,
)

@Dao
interface MemoryDao {
    @Query("$ROW_SELECT WHERE m.feedback < 2 ORDER BY m.endDate DESC, m.id DESC")
    fun observeVisible(): Flow<List<MemoryRow>>

    @Query("$ROW_SELECT WHERE m.feedback < 2 AND m.isFavorite = 1 ORDER BY m.endDate DESC, m.id DESC")
    fun observeFavorites(): Flow<List<MemoryRow>>

    @Query("$ROW_SELECT WHERE m.id = :id")
    fun observeRow(id: Long): Flow<MemoryRow?>

    @Query("SELECT * FROM memory WHERE id = :id")
    suspend fun get(id: Long): MemoryEntity?

    @Query("SELECT * FROM memory")
    suspend fun all(): List<MemoryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(memory: MemoryEntity): Long

    @Update
    suspend fun update(memory: MemoryEntity)

    @Query("DELETE FROM memory WHERE id IN (:ids)")
    suspend fun delete(ids: List<Long>)

    @Query("UPDATE memory SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE memory SET feedback = :feedback WHERE id = :id")
    suspend fun setFeedback(id: Long, feedback: Int)

    @Query("UPDATE memory SET feedback = 0 WHERE feedback != 0")
    suspend fun clearFeedback()

    @Query("UPDATE memory SET lastShownAt = :at WHERE id = :id")
    suspend fun setLastShown(id: Long, at: Long)

    @Query("$ITEM_IDS ORDER BY i.position")
    suspend fun itemIds(memoryId: Long): List<Long>

    @Query("$ITEM_IDS ORDER BY i.position")
    fun observeItemIds(memoryId: Long): Flow<List<Long>>

    @Query("SELECT mediaId FROM memory_item WHERE memoryId = :memoryId ORDER BY position")
    suspend fun rawItemIds(memoryId: Long): List<Long>

    @Query("DELETE FROM memory_item WHERE memoryId = :memoryId")
    suspend fun clearItems(memoryId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertItems(items: List<MemoryItemEntity>)

    @Transaction
    suspend fun replaceItems(memoryId: Long, mediaIds: List<Long>) {
        clearItems(memoryId)
        insertItems(mediaIds.distinct().mapIndexed { i, id -> MemoryItemEntity(memoryId, id, i) })
    }

    @Transaction
    suspend fun insertWithItems(memory: MemoryEntity, mediaIds: List<Long>): Long {
        val id = insert(memory)
        replaceItems(id, mediaIds)
        return id
    }

    @Transaction
    suspend fun updateWithItems(memory: MemoryEntity, mediaIds: List<Long>?) {
        update(memory)
        if (mediaIds != null) replaceItems(memory.id, mediaIds)
    }

    @Query("SELECT * FROM media_feature WHERE mediaId IN (:ids)")
    suspend fun features(ids: List<Long>): List<MediaFeatureEntity>

    @Upsert
    suspend fun upsertFeatures(features: List<MediaFeatureEntity>)

    companion object {
        private const val ROW_SELECT = "SELECT m.*, (SELECT COUNT(*) FROM memory_item i JOIN media x ON x.id = i.mediaId " +
            "WHERE i.memoryId = m.id AND x.isTrashed = 0 AND x.isHidden = 0) AS itemCount FROM memory m"
        private const val ITEM_IDS = "SELECT i.mediaId FROM memory_item i JOIN media x ON x.id = i.mediaId " +
            "WHERE i.memoryId = :memoryId AND x.isTrashed = 0 AND x.isHidden = 0"
    }
}
