package io.github.shovelcheco2.lume.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.shovelcheco2.lume.core.database.model.CollectionSectionEntity
import io.github.shovelcheco2.lume.core.database.model.PinnedCollectionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CollectionPrefsDao {
    @Query("SELECT * FROM pinned_collection ORDER BY position")
    fun observePinned(): Flow<List<PinnedCollectionEntity>>

    @Query("SELECT COUNT(*) FROM pinned_collection")
    suspend fun pinnedCount(): Int

    @Query("SELECT IFNULL(MAX(position) + 1, 0) FROM pinned_collection")
    suspend fun nextPinnedPosition(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPinned(row: PinnedCollectionEntity)

    @Query("DELETE FROM pinned_collection WHERE `key` = :key")
    suspend fun deletePinned(key: String)

    @Query("DELETE FROM pinned_collection")
    suspend fun clearPinned()

    @Transaction
    suspend fun pin(key: String) {
        insertPinned(PinnedCollectionEntity(key, nextPinnedPosition()))
    }

    @Transaction
    suspend fun replacePinned(keys: List<String>) {
        clearPinned()
        keys.distinct().forEachIndexed { i, k -> insertPinned(PinnedCollectionEntity(k, i)) }
    }

    @Query("SELECT * FROM collection_section ORDER BY position")
    fun observeSections(): Flow<List<CollectionSectionEntity>>

    @Query("SELECT * FROM collection_section ORDER BY position")
    suspend fun sections(): List<CollectionSectionEntity>

    @Upsert
    suspend fun putSections(rows: List<CollectionSectionEntity>)
}
