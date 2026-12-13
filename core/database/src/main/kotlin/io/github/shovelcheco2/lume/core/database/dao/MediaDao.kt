package io.github.shovelcheco2.lume.core.database.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import io.github.shovelcheco2.lume.core.database.model.AlbumItemEntity
import io.github.shovelcheco2.lume.core.database.model.BucketRow
import io.github.shovelcheco2.lume.core.database.model.CountsRow
import io.github.shovelcheco2.lume.core.database.model.DateGroupRow
import io.github.shovelcheco2.lume.core.database.model.FaceEntity
import io.github.shovelcheco2.lume.core.database.model.GeoCandidate
import io.github.shovelcheco2.lume.core.database.model.LocatedRow
import io.github.shovelcheco2.lume.core.database.model.MetaCandidate
import io.github.shovelcheco2.lume.core.database.model.MetaResult
import io.github.shovelcheco2.lume.core.database.model.PlaceResult
import io.github.shovelcheco2.lume.core.database.model.SmartCountsRow
import io.github.shovelcheco2.lume.core.database.model.MediaEntity
import io.github.shovelcheco2.lume.core.database.model.MediaStoreFields
import io.github.shovelcheco2.lume.core.database.model.MotionCandidate
import io.github.shovelcheco2.lume.core.database.model.MotionResult
import io.github.shovelcheco2.lume.core.database.model.PairingCandidate
import io.github.shovelcheco2.lume.core.database.model.TripExclusionEntity
import io.github.shovelcheco2.lume.core.database.model.VaultState
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Insert(entity = MediaEntity::class, onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(rows: List<MediaStoreFields>): List<Long>

    @Update(entity = MediaEntity::class)
    suspend fun updateStoreFields(rows: List<MediaStoreFields>): Int

    /** Inserts new rows and refreshes MediaStore columns of existing ones without touching app columns. */
    @Transaction
    suspend fun upsertFromStore(rows: List<MediaStoreFields>): UpsertResult {
        if (rows.isEmpty()) return UpsertResult(0, 0)
        val results = insertIgnore(rows)
        val existing = rows.filterIndexed { i, _ -> results[i] == -1L }
        if (existing.isNotEmpty()) updateStoreFields(existing)
        return UpsertResult(inserted = rows.size - existing.size, updated = existing.size)
    }

    @Query("DELETE FROM media WHERE id IN (:ids)")
    suspend fun deleteIds(ids: List<Long>): Int

    @Transaction
    suspend fun deleteAll(ids: Collection<Long>): Int {
        var n = 0
        ids.chunked(CHUNK).forEach { n += deleteIds(it) }
        return n
    }

    @Query("SELECT id FROM media WHERE volume = :volume")
    suspend fun idsOnVolume(volume: String): List<Long>

    @Query("SELECT COUNT(*) FROM media WHERE volume = :volume")
    suspend fun countOnVolume(volume: String): Int

    @Query("DELETE FROM media WHERE volume NOT IN (:volumes) AND volume != '" + VAULT + "'")
    suspend fun deleteOutsideVolumes(volumes: List<String>): Int

    @Query("SELECT * FROM media WHERE id = :id")
    suspend fun get(id: Long): MediaEntity?

    @Query("SELECT * FROM media WHERE id = :id")
    fun observe(id: Long): Flow<MediaEntity?>

    @Query("SELECT * FROM media WHERE id IN (:ids)")
    suspend fun getAll(ids: List<Long>): List<MediaEntity>

    @RawQuery(observedEntities = [MediaEntity::class, AlbumItemEntity::class, FaceEntity::class, TripExclusionEntity::class])
    fun pagingSource(query: SupportSQLiteQuery): PagingSource<Int, MediaEntity>

    @RawQuery(observedEntities = [MediaEntity::class, AlbumItemEntity::class, FaceEntity::class, TripExclusionEntity::class])
    fun observeList(query: SupportSQLiteQuery): Flow<List<MediaEntity>>

    @RawQuery
    suspend fun list(query: SupportSQLiteQuery): List<MediaEntity>

    @RawQuery
    suspend fun ids(query: SupportSQLiteQuery): List<Long>

    @RawQuery
    suspend fun count(query: SupportSQLiteQuery): Int

    /** Groups visible items by `localDay / divisor` (1 = day, 100 = month, 10000 = year), newest first. */
    @Query(
        "SELECT m.localDay / :divisor AS period, COUNT(*) AS count, " +
            "MIN(m.dateTaken) AS startDate, MAX(m.dateTaken) AS endDate, " +
            "(SELECT c.id FROM media c WHERE " + VISIBLE_C +
            " AND c.localDay BETWEEN (m.localDay / :divisor) * :divisor AND (m.localDay / :divisor) * :divisor + :divisor - 1" +
            " ORDER BY c.isFavorite DESC, c.dateTaken DESC LIMIT 1) AS coverId " +
            "FROM media m WHERE " + VISIBLE_M + " GROUP BY period ORDER BY period DESC",
    )
    fun observeDateGroups(divisor: Int): Flow<List<DateGroupRow>>

    @Query(
        "SELECT * FROM media WHERE " + VISIBLE +
            " AND localDay BETWEEN :fromDay AND :toDay ORDER BY isFavorite DESC, dateTaken DESC LIMIT :limit",
    )
    suspend fun representatives(fromDay: Int, toDay: Int, limit: Int): List<MediaEntity>

    @Query(
        "SELECT * FROM media WHERE " + VISIBLE + " AND " + MediaSql.NOT_TRIP_EXCLUDED +
            " AND localDay BETWEEN :fromDay AND :toDay ORDER BY isFavorite DESC, dateTaken DESC LIMIT :limit",
    )
    suspend fun tripRepresentatives(fromDay: Int, toDay: Int, limit: Int): List<MediaEntity>

    @Query(
        "SELECT m.bucketId AS bucketId, m.bucketName AS bucketName, m.relativePath AS relativePath, " +
            "COUNT(*) AS count, MAX(m.dateTaken) AS latestDate, " +
            "(SELECT c.id FROM media c WHERE " + VISIBLE_C +
            " AND c.bucketId = m.bucketId ORDER BY c.dateTaken DESC LIMIT 1) AS coverId " +
            "FROM media m WHERE " + VISIBLE_M + " GROUP BY m.bucketId ORDER BY latestDate DESC",
    )
    fun observeBuckets(): Flow<List<BucketRow>>

    @Query(
        "SELECT " +
            "IFNULL(SUM(" + VISIBLE + "), 0) AS total, " +
            "IFNULL(SUM(" + VISIBLE + " AND mediaType = 0), 0) AS photos, " +
            "IFNULL(SUM(" + VISIBLE + " AND mediaType = 1), 0) AS videos, " +
            "IFNULL(SUM(" + VISIBLE + " AND isFavorite = 1), 0) AS favorites, " +
            "IFNULL(SUM(isTrashed = 0 AND isHidden = 1 AND pairedImageId IS NULL), 0) AS hidden, " +
            "IFNULL(SUM(isTrashed = 1 AND pairedImageId IS NULL), 0) AS trashed, " +
            "IFNULL(SUM(" + VISIBLE + " AND motionState = 2), 0) AS motionPhotos, " +
            "IFNULL(SUM(" + VISIBLE + " AND pairedVideoId IS NOT NULL), 0) AS livePhotos " +
            "FROM media",
    )
    fun observeCounts(): Flow<CountsRow>

    /** Vault rows stay hidden whatever is asked: only a restore brings them back. */
    @Query(
        "UPDATE media SET isHidden = :hidden WHERE (id IN (:ids) OR pairedImageId IN (:ids)) AND volume != '" + VAULT + "'",
    )
    suspend fun setHidden(ids: List<Long>, hidden: Boolean): Int

    @Query(
        "SELECT id, uri, mimeType, sizeBytes, dateModified FROM media " +
            "WHERE mediaType = 0 AND motionScannedStamp != dateModified AND mimeType IN (:mimeTypes) " +
            "ORDER BY dateTaken DESC LIMIT :limit",
    )
    suspend fun motionCandidates(mimeTypes: List<String>, limit: Int): List<MotionCandidate>

    @Query(
        "UPDATE media SET motionState = :state, motionVideoOffset = :videoOffset, " +
            "motionPresentationUs = :presentationUs, motionScannedStamp = :stamp WHERE id = :id",
    )
    suspend fun setMotion(id: Long, state: Int, videoOffset: Long, presentationUs: Long, stamp: Long)

    @Transaction
    suspend fun setMotionAll(results: List<MotionResult>) {
        results.forEach { setMotion(it.id, it.state, it.videoOffset, it.presentationUs, it.stamp) }
    }

    @Query(
        "SELECT id, displayName, mimeType, mediaType, dateTaken, bucketId, pairedVideoId, pairedImageId FROM media " +
            "WHERE volume != '" + VAULT + "' AND ((mediaType = 1 AND mimeType = 'video/quicktime') " +
            "OR (mediaType = 0 AND mimeType IN ('image/heic', 'image/heif', 'image/jpeg')))",
    )
    suspend fun pairingCandidates(): List<PairingCandidate>

    @Query("SELECT COUNT(*) FROM media WHERE mediaType = 1 AND mimeType = 'video/quicktime' AND volume != '" + VAULT + "'")
    suspend fun quickTimeCount(): Int

    /** Vault pairs are fixed when the pair moves in, and are never recomputed. */
    @Query(
        "UPDATE media SET pairedVideoId = NULL, pairedImageId = NULL " +
            "WHERE volume != '" + VAULT + "' AND (pairedVideoId IS NOT NULL OR pairedImageId IS NOT NULL)",
    )
    suspend fun clearPairs()

    @Query("UPDATE media SET pairedVideoId = :videoId WHERE id = :imageId")
    suspend fun setPairedVideo(imageId: Long, videoId: Long)

    @Query("UPDATE media SET pairedImageId = :imageId WHERE id = :videoId")
    suspend fun setPairedImage(videoId: Long, imageId: Long)

    @Transaction
    suspend fun replacePairs(pairs: Map<Long, Long>) {
        clearPairs()
        pairs.forEach { (imageId, videoId) ->
            setPairedVideo(imageId, videoId)
            setPairedImage(videoId, imageId)
        }
    }

    @Query(
        "SELECT m.localDay AS period, COUNT(*) AS count, " +
            "MIN(m.dateTaken) AS startDate, MAX(m.dateTaken) AS endDate, " +
            "(SELECT c.id FROM media c WHERE " + VISIBLE_C +
            " AND c.localDay = m.localDay ORDER BY c.isFavorite DESC, c.isScreenshot ASC, c.dateTaken DESC LIMIT 1) AS coverId " +
            "FROM media m WHERE " + VISIBLE_M + " AND m.localDay >= :fromDay GROUP BY m.localDay ORDER BY m.localDay DESC",
    )
    fun observeDaysSince(fromDay: Int): Flow<List<DateGroupRow>>

    @Query(
        "SELECT " +
            "IFNULL(SUM(" + VISIBLE + " AND mediaType = 1), 0) AS videos, " +
            "IFNULL(SUM(" + VISIBLE + " AND isSelfie = 1), 0) AS selfies, " +
            "IFNULL(SUM(" + VISIBLE + " AND " + MediaSql.LIVE + "), 0) AS live, " +
            "IFNULL(SUM(" + VISIBLE + " AND " + MediaSql.PANORAMA + "), 0) AS panoramas, " +
            "IFNULL(SUM(" + VISIBLE + " AND isScreenshot = 1), 0) AS screenshots, " +
            "IFNULL(SUM(" + VISIBLE + " AND isScreenRecording = 1), 0) AS screenRecordings, " +
            "IFNULL(SUM(" + VISIBLE + " AND " + MediaSql.ANIMATED + "), 0) AS animated, " +
            "IFNULL(SUM(" + VISIBLE + " AND isFavorite = 1), 0) AS favorites, " +
            "IFNULL(SUM(isTrashed = 0 AND isHidden = 1 AND pairedImageId IS NULL), 0) AS hidden, " +
            "IFNULL(SUM(isTrashed = 1 AND pairedImageId IS NULL), 0) AS trashed, " +
            "IFNULL(SUM(" + VISIBLE + " AND " + MediaSql.IMPORT + "), 0) AS imports, " +
            "IFNULL(SUM(" + VISIBLE + " AND " + MediaSql.NOT_IN_ANY_ALBUM + "), 0) AS notInAnyAlbum, " +
            "IFNULL(SUM(" + VISIBLE + " AND isEdited = 1), 0) AS edited " +
            "FROM media",
    )
    fun observeSmartCounts(): Flow<SmartCountsRow>

    @Query(
        "SELECT * FROM media WHERE " + VISIBLE + " AND mediaType = 0 AND isScreenshot = 0 AND isFavorite = 1 " +
            "ORDER BY dateTaken DESC, id DESC LIMIT :limit",
    )
    fun observeFeaturedFavorites(limit: Int): Flow<List<MediaEntity>>

    @Query(
        "SELECT * FROM media WHERE id IN (" +
            "SELECT (SELECT c.id FROM media c WHERE " + VISIBLE_C + " AND c.mediaType = 0 AND c.isScreenshot = 0 " +
            "AND c.isFavorite = 0 AND c.localDay = d.localDay ORDER BY c.dateTaken DESC, c.id DESC LIMIT 1) " +
            "FROM (SELECT DISTINCT localDay FROM media WHERE " + VISIBLE + " AND mediaType = 0 AND isScreenshot = 0 " +
            "AND isFavorite = 0 ORDER BY localDay DESC LIMIT :limit) d) " +
            "ORDER BY dateTaken DESC, id DESC",
    )
    fun observeFeaturedDaily(limit: Int): Flow<List<MediaEntity>>

    @Query(
        "SELECT id, localDay, dateTaken, latitude, longitude, placeCity, placeRegion, placeCountry FROM media " +
            "WHERE " + VISIBLE + " AND latitude IS NOT NULL AND longitude IS NOT NULL ORDER BY dateTaken",
    )
    fun observeLocated(): Flow<List<LocatedRow>>

    @Query(
        "SELECT id, localDay, dateTaken, latitude, longitude, placeCity, placeRegion, placeCountry FROM media " +
            "WHERE " + VISIBLE + " AND " + MediaSql.NOT_TRIP_EXCLUDED +
            " AND latitude IS NOT NULL AND longitude IS NOT NULL ORDER BY dateTaken",
    )
    fun observeLocatedForTrips(): Flow<List<LocatedRow>>

    @Query(
        "SELECT id, uri, mimeType, mediaType, dateModified FROM media WHERE metaScannedStamp != dateModified " +
            "ORDER BY dateTaken DESC LIMIT :limit",
    )
    suspend fun metaCandidates(limit: Int): List<MetaCandidate>

    @Query("SELECT COUNT(*) FROM media WHERE metaScannedStamp != dateModified")
    suspend fun metaPendingCount(): Int

    @Query(
        "UPDATE media SET latitude = :latitude, longitude = :longitude, isSelfie = :isSelfie, " +
            "isAnimated = :isAnimated, metaScannedStamp = :stamp, " +
            "placeCity = CASE WHEN latitude IS :latitude AND longitude IS :longitude THEN placeCity ELSE NULL END, " +
            "placeRegion = CASE WHEN latitude IS :latitude AND longitude IS :longitude THEN placeRegion ELSE NULL END, " +
            "placeCountry = CASE WHEN latitude IS :latitude AND longitude IS :longitude THEN placeCountry ELSE NULL END " +
            "WHERE id = :id",
    )
    suspend fun setMeta(id: Long, latitude: Double?, longitude: Double?, isSelfie: Boolean, isAnimated: Boolean, stamp: Long)

    @Transaction
    suspend fun setMetaAll(results: List<MetaResult>) {
        results.forEach { setMeta(it.id, it.latitude, it.longitude, it.isSelfie, it.isAnimated, it.stamp) }
    }

    /** Items scanned while GPS was redacted; images and videos may carry a location now readable. */
    @Query("UPDATE media SET metaScannedStamp = -1 WHERE latitude IS NULL AND metaScannedStamp != -1")
    suspend fun resetMetaScanWithoutLocation()

    @Query(
        "SELECT id, latitude, longitude FROM media WHERE latitude IS NOT NULL AND longitude IS NOT NULL " +
            "AND placeCountry IS NULL LIMIT :limit",
    )
    suspend fun geoCandidates(limit: Int): List<GeoCandidate>

    @Query("UPDATE media SET placeCity = :city, placeRegion = :region, placeCountry = :country WHERE id = :id")
    suspend fun setPlace(id: Long, city: String?, region: String?, country: String)

    @Transaction
    suspend fun setPlaceAll(results: List<PlaceResult>) {
        results.forEach { setPlace(it.id, it.city, it.region, it.country) }
    }

    @Query("UPDATE media SET caption = :caption WHERE id = :id")
    suspend fun setCaption(id: Long, caption: String?)

    companion object {
        const val VISIBLE = "(isTrashed = 0 AND isHidden = 0 AND pairedImageId IS NULL)"
        private const val VISIBLE_M = "(m.isTrashed = 0 AND m.isHidden = 0 AND m.pairedImageId IS NULL)"
        private const val VISIBLE_C = "(c.isTrashed = 0 AND c.isHidden = 0 AND c.pairedImageId IS NULL)"
        private const val CHUNK = 900
        private const val VAULT = VaultState.VOLUME
    }
}

data class UpsertResult(val inserted: Int, val updated: Int)
