package io.github.shovelcheco2.lume.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import io.github.shovelcheco2.lume.core.database.model.HashCandidate
import io.github.shovelcheco2.lume.core.database.model.HashedMediaRow
import io.github.shovelcheco2.lume.core.database.model.MediaHashEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DuplicatesDao {

    @Query(
        "SELECT m.id, m.uri, m.dateModified FROM media m LEFT JOIN media_hash h ON h.mediaId = m.id " +
            "WHERE " + ELIGIBLE + " AND (h.mediaId IS NULL OR h.stamp != m.dateModified) " +
            "ORDER BY m.dateTaken DESC, m.id DESC LIMIT :limit",
    )
    suspend fun candidates(limit: Int): List<HashCandidate>

    @Upsert
    suspend fun upsert(rows: List<MediaHashEntity>)

    @Query("DELETE FROM media_hash WHERE mediaId NOT IN (SELECT id FROM media)")
    suspend fun prune()

    @Query(
        "SELECT m.id, m.mediaType, m.width, m.height, m.orientation, m.durationMs, m.sizeBytes, m.dateTaken, " +
            "m.isFavorite, h.h0, h.h1, h.h2, h.h3 FROM media m JOIN media_hash h ON h.mediaId = m.id " +
            "WHERE " + ELIGIBLE + " AND h.stamp = m.dateModified",
    )
    fun observeHashed(): Flow<List<HashedMediaRow>>

    companion object {
        /** Visible photos and videos on the device; vault items are private and never compared. */
        const val ELIGIBLE = "m.isTrashed = 0 AND m.isHidden = 0 AND m.pairedImageId IS NULL AND m.id > 0"
    }
}
