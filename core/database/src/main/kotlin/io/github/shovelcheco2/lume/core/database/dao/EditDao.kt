package io.github.shovelcheco2.lume.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import io.github.shovelcheco2.lume.core.database.model.EditRecipeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EditDao {
    @Query("SELECT * FROM edit_recipe WHERE mediaId = :mediaId")
    suspend fun get(mediaId: Long): EditRecipeEntity?

    @Query("SELECT * FROM edit_recipe WHERE mediaId = :mediaId")
    fun observe(mediaId: Long): Flow<EditRecipeEntity?>

    @Query("SELECT mediaId FROM edit_recipe")
    fun observeEditedIds(): Flow<List<Long>>

    @Upsert
    suspend fun upsert(row: EditRecipeEntity)

    @Query("DELETE FROM edit_recipe WHERE mediaId = :mediaId")
    suspend fun delete(mediaId: Long)
}
