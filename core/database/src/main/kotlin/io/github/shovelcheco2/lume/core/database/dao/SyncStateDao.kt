package io.github.shovelcheco2.lume.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import io.github.shovelcheco2.lume.core.database.model.SyncStateEntity

@Dao
interface SyncStateDao {
    @Query("SELECT * FROM sync_state WHERE volume = :volume")
    suspend fun get(volume: String): SyncStateEntity?

    @Query("SELECT * FROM sync_state")
    suspend fun all(): List<SyncStateEntity>

    @Upsert
    suspend fun put(state: SyncStateEntity)

    @Query("DELETE FROM sync_state WHERE volume NOT IN (:volumes)")
    suspend fun deleteOutside(volumes: List<String>)
}
