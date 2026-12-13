package io.github.shovelcheco2.lume.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.shovelcheco2.lume.core.database.model.TripExclusionEntity

@Dao
interface TripDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun exclude(rows: List<TripExclusionEntity>)

    @Query("DELETE FROM trip_exclusion WHERE mediaId IN (SELECT id FROM media WHERE localDay BETWEEN :fromDay AND :toDay)")
    suspend fun restoreRange(fromDay: Int, toDay: Int)

    @Query("SELECT mediaId FROM trip_exclusion")
    suspend fun excludedIds(): List<Long>

    @Query(
        "SELECT COUNT(*) FROM trip_exclusion WHERE mediaId IN " +
            "(SELECT id FROM media WHERE localDay BETWEEN :fromDay AND :toDay)",
    )
    fun observeExcludedCount(fromDay: Int, toDay: Int): kotlinx.coroutines.flow.Flow<Int>
}
