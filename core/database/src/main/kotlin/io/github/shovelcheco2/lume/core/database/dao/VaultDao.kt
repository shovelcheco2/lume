package io.github.shovelcheco2.lume.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import io.github.shovelcheco2.lume.core.database.model.MediaEntity
import io.github.shovelcheco2.lume.core.database.model.VaultItemEntity
import io.github.shovelcheco2.lume.core.database.model.VaultState
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {
    @Insert
    suspend fun insert(item: VaultItemEntity): Long

    @Update
    suspend fun update(item: VaultItemEntity)

    @Query("SELECT * FROM vault_item WHERE id = :id")
    suspend fun get(id: Long): VaultItemEntity?

    @Query("SELECT * FROM vault_item WHERE id IN (:ids)")
    suspend fun getAll(ids: List<Long>): List<VaultItemEntity>

    @Query("SELECT * FROM vault_item WHERE state = :state ORDER BY id")
    suspend fun inState(state: Int): List<VaultItemEntity>

    @Query("SELECT * FROM vault_item WHERE batchId = :batchId AND state = :state ORDER BY id")
    suspend fun inBatch(batchId: Long, state: Int): List<VaultItemEntity>

    @Query("SELECT fileName FROM vault_item")
    suspend fun fileNames(): List<String>

    @Query("UPDATE vault_item SET state = :state, restoreUri = :restoreUri WHERE id = :id")
    suspend fun setState(id: Long, state: Int, restoreUri: String?)

    @Query("UPDATE vault_item SET partnerId = :partnerId WHERE id = :id")
    suspend fun setPartner(id: Long, partnerId: Long?)

    @Query("DELETE FROM vault_item WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM media WHERE id = :id")
    suspend fun media(id: Long): MediaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMedia(row: MediaEntity)

    @Query("DELETE FROM media WHERE id = :id")
    suspend fun deleteMedia(id: Long)

    @Query("UPDATE media SET isFavorite = :favorite WHERE id IN (:ids) AND volume = '" + VaultState.VOLUME + "'")
    suspend fun setFavorite(ids: List<Long>, favorite: Boolean)

    @Query("UPDATE OR IGNORE album_item SET mediaId = :newId WHERE mediaId = :oldId")
    suspend fun moveAlbumItems(oldId: Long, newId: Long)

    @Query("DELETE FROM album_item WHERE mediaId = :mediaId")
    suspend fun deleteAlbumItems(mediaId: Long)

    @Query("UPDATE album SET coverMediaId = :newId WHERE coverMediaId = :oldId")
    suspend fun moveCovers(oldId: Long, newId: Long?)

    /** Hidden with the old app-only flag: still visible to other apps. */
    @Query(
        "SELECT id FROM media WHERE isHidden = 1 AND isTrashed = 0 AND pairedImageId IS NULL " +
            "AND volume != '" + VaultState.VOLUME + "' ORDER BY dateTaken, id",
    )
    suspend fun legacyHiddenIds(): List<Long>

    @Query(
        "SELECT COUNT(*) FROM media WHERE isHidden = 1 AND isTrashed = 0 AND pairedImageId IS NULL " +
            "AND volume != '" + VaultState.VOLUME + "'",
    )
    fun observeLegacyHiddenCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM vault_item WHERE state = :state")
    fun observeCount(state: Int): Flow<Int>

    /**
     * Swaps media rows between ids in one transaction: each `(oldId, row)` writes [row] and, when its id differs,
     * drops `oldId` and points album memberships and covers at the new id. [after] runs inside the same transaction.
     */
    @Transaction
    suspend fun swapMedia(moves: List<Pair<Long, MediaEntity>>, after: suspend () -> Unit) {
        moves.forEach { (oldId, row) ->
            putMedia(row)
            if (oldId != row.id) {
                deleteMedia(oldId)
                moveAlbumItems(oldId, row.id)
                // A conflict left the old row behind: the item was already in that album under its new id.
                deleteAlbumItems(oldId)
                moveCovers(oldId, row.id)
            }
        }
        after()
    }

    @Transaction
    suspend fun forget(vaultIds: List<Long>) {
        vaultIds.forEach { id ->
            deleteMedia(-id)
            deleteAlbumItems(-id)
            moveCovers(-id, null)
            delete(id)
        }
    }
}
