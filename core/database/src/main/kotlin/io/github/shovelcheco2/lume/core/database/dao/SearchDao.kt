package io.github.shovelcheco2.lume.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.shovelcheco2.lume.core.database.model.GeoCacheEntity
import io.github.shovelcheco2.lume.core.database.model.GeoCell
import io.github.shovelcheco2.lume.core.database.model.PlaceRow
import io.github.shovelcheco2.lume.core.database.model.SearchDocSource
import io.github.shovelcheco2.lume.core.database.model.SearchFtsEntity
import io.github.shovelcheco2.lume.core.database.model.SearchMlCandidate
import io.github.shovelcheco2.lume.core.database.model.LiveTextEntity
import io.github.shovelcheco2.lume.core.database.model.SearchMlEntity
import io.github.shovelcheco2.lume.core.database.model.SearchRecentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SearchDao {
    @Query(
        "SELECT m.id, m.uri, m.mimeType, m.dateModified FROM media m LEFT JOIN search_ml s ON s.mediaId = m.id " +
            "WHERE " + ML_ELIGIBLE + " AND (s.mediaId IS NULL OR s.stamp != m.dateModified OR s.version < :version) " +
            "ORDER BY m.dateTaken DESC, m.id DESC LIMIT :limit",
    )
    suspend fun mlCandidates(version: Int, limit: Int): List<SearchMlCandidate>

    @Query(
        "SELECT COUNT(*) FROM media m LEFT JOIN search_ml s ON s.mediaId = m.id WHERE " + ML_ELIGIBLE +
            " AND (s.mediaId IS NULL OR s.stamp != m.dateModified OR s.version < :version)",
    )
    fun observeMlPending(version: Int): Flow<Int>

    @Query("SELECT COUNT(*) FROM media m WHERE " + ML_ELIGIBLE)
    fun observeMlEligible(): Flow<Int>

    @Upsert
    suspend fun upsertMl(rows: List<SearchMlEntity>)

    @Query(
        "SELECT m.id, m.displayName, m.bucketName, m.placeCity, m.placeRegion, m.placeCountry, m.latitude, m.longitude, " +
            "m.caption, s.ocr, s.labels, " +
            "(SELECT group_concat(a.title, char(31)) FROM album_item ai JOIN album a ON a.id = ai.albumId " +
            "WHERE ai.mediaId = m.id) AS albums, " +
            "(SELECT group_concat(CASE WHEN p.isMe = 1 THEN char(30) || coalesce(p.name, '') ELSE p.name END, char(31)) " +
            "FROM face fc JOIN person p ON p.id = fc.personId WHERE fc.mediaId = m.id AND p.hidden = 0 " +
            "AND (p.name IS NOT NULL OR p.isMe = 1)) AS people, " +
            "f.name AS docName, f.place AS docPlace, f.album AS docAlbum, f.ocr AS docOcr, f.labels AS docLabels, " +
            "f.caption AS docCaption " +
            "FROM media m LEFT JOIN search_ml s ON s.mediaId = m.id LEFT JOIN search_fts f ON f.rowid = m.id " +
            "WHERE m.id > :afterId AND m.isTrashed = 0 ORDER BY m.id LIMIT :limit",
    )
    suspend fun docSources(afterId: Long, limit: Int): List<SearchDocSource>

    @Query("DELETE FROM search_fts WHERE rowid IN (:ids)")
    suspend fun deleteDocs(ids: List<Long>)

    @Insert
    suspend fun insertDocs(rows: List<SearchFtsEntity>)

    /** FTS4 has no upsert on rowid, so changed documents are deleted and inserted again. */
    @Transaction
    suspend fun replaceDocs(rows: List<SearchFtsEntity>) {
        if (rows.isEmpty()) return
        deleteDocs(rows.map { it.mediaId })
        insertDocs(rows)
    }

    @Transaction
    suspend fun prune() {
        pruneDocs()
        pruneMl()
        pruneLiveText()
    }

    @Query("DELETE FROM live_text WHERE mediaId NOT IN (SELECT id FROM media)")
    suspend fun pruneLiveText()

    @Query("SELECT * FROM live_text WHERE mediaId = :mediaId")
    suspend fun liveText(mediaId: Long): LiveTextEntity?

    @Upsert
    suspend fun upsertLiveText(rows: List<LiveTextEntity>)

    @Upsert
    suspend fun upsertLiveText(row: LiveTextEntity)

    @Query("DELETE FROM search_fts WHERE rowid NOT IN (SELECT id FROM media WHERE isTrashed = 0)")
    suspend fun pruneDocs()

    @Query("DELETE FROM search_ml WHERE mediaId NOT IN (SELECT id FROM media)")
    suspend fun pruneMl()

    @Query(
        // floor(x + 0.5), the same rounding as Kotlin's roundToInt, so cells computed here and in code agree.
        "SELECT DISTINCT CAST(latitude * 100 + 1000000.5 AS INTEGER) - 1000000 AS lat, " +
            "CAST(longitude * 100 + 1000000.5 AS INTEGER) - 1000000 AS lon " +
            "FROM media WHERE latitude IS NOT NULL AND longitude IS NOT NULL AND " + MediaDao.VISIBLE,
    )
    suspend fun geoCells(): List<GeoCell>

    @Query("SELECT * FROM geo_cache")
    suspend fun geoCache(): List<GeoCacheEntity>

    @Upsert
    suspend fun upsertGeo(rows: List<GeoCacheEntity>)

    @Query(
        "SELECT placeCountry AS country, placeRegion AS region, placeCity AS city, COUNT(*) AS count, " +
            "MAX(dateTaken) AS latest, id AS coverId FROM media " +
            "WHERE " + MediaDao.VISIBLE + " AND placeCity IS NOT NULL AND placeCity != '' AND placeCountry IS NOT NULL " +
            "GROUP BY placeCountry, placeRegion, placeCity ORDER BY count DESC, latest DESC",
    )
    fun observePlaces(): Flow<List<PlaceRow>>

    @Query("SELECT * FROM search_recent ORDER BY usedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<SearchRecentEntity>>

    @Upsert
    suspend fun upsertRecent(row: SearchRecentEntity)

    @Query("DELETE FROM search_recent WHERE `key` NOT IN (SELECT `key` FROM search_recent ORDER BY usedAt DESC LIMIT :keep)")
    suspend fun trimRecent(keep: Int)

    @Query("DELETE FROM search_recent")
    suspend fun clearRecent()

    companion object {
        const val ML_ELIGIBLE =
            "m.mediaType = 0 AND m.isTrashed = 0 AND m.isHidden = 0 AND m.pairedImageId IS NULL AND m.id > 0"
    }
}
