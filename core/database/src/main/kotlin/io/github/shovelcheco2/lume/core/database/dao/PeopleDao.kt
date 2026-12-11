package io.github.shovelcheco2.lume.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.shovelcheco2.lume.core.database.model.FaceEntity
import io.github.shovelcheco2.lume.core.database.model.FaceScanEntity
import io.github.shovelcheco2.lume.core.database.model.FaceVector
import io.github.shovelcheco2.lume.core.database.model.MediaFaceRow
import io.github.shovelcheco2.lume.core.database.model.PersonEntity
import io.github.shovelcheco2.lume.core.database.model.PersonRow
import io.github.shovelcheco2.lume.core.database.model.SearchMlCandidate
import kotlinx.coroutines.flow.Flow

@Dao
interface PeopleDao {
    @Query(
        "SELECT m.id, m.uri, m.mimeType, m.dateModified FROM media m LEFT JOIN face_scan s ON s.mediaId = m.id " +
            "WHERE " + SearchDao.ML_ELIGIBLE + " AND (s.mediaId IS NULL OR s.stamp != m.dateModified OR s.version < :version) " +
            "ORDER BY m.dateTaken DESC, m.id DESC LIMIT :limit",
    )
    suspend fun scanCandidates(version: Int, limit: Int): List<SearchMlCandidate>

    @Query(
        "SELECT COUNT(*) FROM media m LEFT JOIN face_scan s ON s.mediaId = m.id WHERE " + SearchDao.ML_ELIGIBLE +
            " AND (s.mediaId IS NULL OR s.stamp != m.dateModified OR s.version < :version)",
    )
    fun observeScanPending(version: Int): Flow<Int>

    @Transaction
    suspend fun replaceFaces(scans: List<FaceScanEntity>, faces: List<FaceEntity>) {
        deleteFacesOf(scans.map { it.mediaId })
        insertFaces(faces)
        upsertScans(scans)
    }

    @Query("DELETE FROM face WHERE mediaId IN (:mediaIds)")
    suspend fun deleteFacesOf(mediaIds: List<Long>)

    @Insert
    suspend fun insertFaces(faces: List<FaceEntity>)

    @Upsert
    suspend fun upsertScans(scans: List<FaceScanEntity>)

    @Transaction
    suspend fun pruneGone() {
        pruneFaces()
        pruneScans()
    }

    @Query("DELETE FROM face WHERE mediaId NOT IN (SELECT id FROM media)")
    suspend fun pruneFaces()

    @Query("DELETE FROM face_scan WHERE mediaId NOT IN (SELECT id FROM media)")
    suspend fun pruneScans()

    @Query("SELECT id, personId, locked, rejectedPersonId, quality, embedding FROM face")
    suspend fun vectors(): List<FaceVector>

    @Query("SELECT COUNT(*) FROM face")
    suspend fun faceCount(): Int

    @Query("SELECT * FROM person")
    suspend fun persons(): List<PersonEntity>

    @Query("SELECT * FROM person WHERE id = :id")
    suspend fun person(id: Long): PersonEntity?

    @Insert
    suspend fun insertPerson(person: PersonEntity): Long

    @Query("UPDATE person SET centroid = :centroid WHERE id = :id")
    suspend fun setCentroid(id: Long, centroid: ByteArray?)

    @Query("UPDATE face SET personId = :personId WHERE id IN (:faceIds)")
    suspend fun assign(faceIds: List<Long>, personId: Long?)

    @Query("UPDATE face SET personId = NULL WHERE locked = 0 AND personId IN (:personIds)")
    suspend fun releaseUnlocked(personIds: List<Long>)

    @Query("DELETE FROM person WHERE id IN (:ids)")
    suspend fun deletePersons(ids: List<Long>)

    @Query("DELETE FROM person WHERE userEdited = 0 AND id NOT IN (SELECT DISTINCT personId FROM face WHERE personId IS NOT NULL)")
    suspend fun deleteEmptyAutomatic()

    @Query(
        "UPDATE person SET keyFaceId = (SELECT f.id FROM face f JOIN media m ON m.id = f.mediaId " +
            "WHERE f.personId = person.id AND " + VISIBLE_M + " ORDER BY f.quality DESC, f.id DESC LIMIT 1) " +
            "WHERE keyChosen = 0 OR keyFaceId IS NULL OR keyFaceId NOT IN " +
            "(SELECT f.id FROM face f JOIN media m ON m.id = f.mediaId WHERE f.personId = person.id AND " + VISIBLE_M + ")",
    )
    suspend fun refreshKeyFaces()

    @Query(
        "SELECT * FROM (" + PERSON_ROW + " WHERE p.hidden = 0) " +
            "WHERE photoCount >= :minPhotos OR ((name IS NOT NULL OR isMe = 1) AND photoCount > 0) " +
            "ORDER BY isFavorite DESC, (name IS NULL), photoCount DESC, id",
    )
    fun observePeople(minPhotos: Int): Flow<List<PersonRow>>

    @Query(PERSON_ROW + " WHERE p.id = :id")
    fun observePerson(id: Long): Flow<PersonRow?>

    @Query(
        "SELECT f.id AS faceId, f.personId, p.name, f.boxLeft, f.boxTop, f.boxRight, f.boxBottom FROM face f " +
            "LEFT JOIN person p ON p.id = f.personId AND p.hidden = 0 WHERE f.mediaId = :mediaId ORDER BY f.boxLeft",
    )
    fun observeFacesOf(mediaId: Long): Flow<List<MediaFaceRow>>

    @Query("UPDATE person SET name = :name, userEdited = 1 WHERE id = :id")
    suspend fun rename(id: Long, name: String?)

    @Query("UPDATE person SET isFavorite = :favorite, userEdited = 1 WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Transaction
    suspend fun setMe(id: Long, me: Boolean) {
        if (me) clearMe()
        markMe(id, me)
    }

    @Query("UPDATE person SET isMe = 0 WHERE isMe = 1")
    suspend fun clearMe()

    @Query("UPDATE person SET isMe = :me, userEdited = 1 WHERE id = :id")
    suspend fun markMe(id: Long, me: Boolean)

    @Query("UPDATE person SET hidden = :hidden, isFavorite = 0, isMe = 0, userEdited = 1 WHERE id = :id")
    suspend fun setHidden(id: Long, hidden: Int)

    @Query(
        "UPDATE person SET keyFaceId = (SELECT id FROM face WHERE personId = :id AND mediaId = :mediaId " +
            "ORDER BY quality DESC LIMIT 1), keyChosen = 1, userEdited = 1 WHERE id = :id " +
            "AND EXISTS (SELECT 1 FROM face WHERE personId = :id AND mediaId = :mediaId)",
    )
    suspend fun setKeyPhoto(id: Long, mediaId: Long)

    @Query(
        "UPDATE face SET personId = NULL, locked = 0, rejectedPersonId = :id WHERE personId = :id AND mediaId IN (:mediaIds)",
    )
    suspend fun removeFromPerson(id: Long, mediaIds: List<Long>)

    @Transaction
    suspend fun merge(from: Long, into: Long) {
        mergeFaces(from, into)
        markEdited(into)
        if (person(from)?.isMe == true) setMe(into, true)
        deletePersons(listOf(from))
    }

    @Query("UPDATE face SET personId = :into, locked = 1 WHERE personId = :from")
    suspend fun mergeFaces(from: Long, into: Long)

    @Query("UPDATE person SET userEdited = 1 WHERE id = :id")
    suspend fun markEdited(id: Long)

    @Transaction
    suspend fun resetPeople() {
        clearAssignments()
        deleteAllPersons()
    }

    @Query("UPDATE face SET personId = NULL, locked = 0, rejectedPersonId = NULL")
    suspend fun clearAssignments()

    @Query("DELETE FROM person")
    suspend fun deleteAllPersons()

    companion object {
        private const val VISIBLE_M = "(m.isTrashed = 0 AND m.isHidden = 0 AND m.pairedImageId IS NULL)"

        private const val PERSON_ROW =
            "SELECT p.id, p.name, p.isFavorite, p.isMe, p.kind, " +
                "(SELECT COUNT(DISTINCT f.mediaId) FROM face f JOIN media m ON m.id = f.mediaId " +
                "WHERE f.personId = p.id AND " + VISIBLE_M + ") AS photoCount, " +
                "k.mediaId AS keyMediaId, km.uri AS keyUri, km.dateModified AS keyDateModified, " +
                "k.boxLeft AS keyLeft, k.boxTop AS keyTop, k.boxRight AS keyRight, k.boxBottom AS keyBottom " +
                "FROM person p LEFT JOIN face k ON k.id = p.keyFaceId " +
                "LEFT JOIN media km ON km.id = k.mediaId AND km.isTrashed = 0 AND km.isHidden = 0"
    }
}
