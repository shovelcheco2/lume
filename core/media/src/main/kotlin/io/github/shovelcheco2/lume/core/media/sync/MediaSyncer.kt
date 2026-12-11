package io.github.shovelcheco2.lume.core.media.sync

import io.github.shovelcheco2.lume.core.database.dao.MediaDao
import io.github.shovelcheco2.lume.core.database.dao.SyncStateDao
import io.github.shovelcheco2.lume.core.database.model.SyncStateEntity
import javax.inject.Inject

data class SyncResult(
    val full: Boolean,
    val inserted: Int,
    val updated: Int,
    val deleted: Int,
    val durationMs: Long,
) {
    val changed: Boolean get() = inserted + updated + deleted > 0
}

/**
 * Mirrors MediaStore into Room.
 *
 * Inserts and updates come from `GENERATION_MODIFIED > lastGeneration`. Generations say nothing about
 * deletions, so after applying changes the row counts are compared: normally every live MediaStore row is
 * in Room at that point, so equal counts mean equal id sets and the id diff can be skipped. More rows in
 * Room means deletions (id diff); fewer means rows became visible without a newer generation (full pass).
 */
class MediaSyncer @Inject constructor(
    private val source: MediaStoreSource,
    private val mediaDao: MediaDao,
    private val syncStateDao: SyncStateDao,
) {
    var clock: () -> Long = System::currentTimeMillis

    suspend fun sync(forceFull: Boolean = false): SyncResult {
        val start = clock()
        val volumes = source.volumes()
        var deleted = mediaDao.deleteOutsideVolumes(volumes.toList())
        syncStateDao.deleteOutside(volumes.toList())
        var inserted = 0
        var updated = 0
        var anyFull = false

        for (volume in volumes) {
            val version = source.version(volume)
            // Read before querying so changes racing with the query are fetched again next time.
            val generation = source.generation(volume)
            val previous = syncStateDao.get(volume)
            var full = forceFull || previous == null || previous.mediaStoreVersion != version ||
                generation < previous.generation

            if (!full) {
                if (generation > previous!!.generation) {
                    source.rows(volume, previous.generation) { chunk ->
                        val r = mediaDao.upsertFromStore(chunk)
                        inserted += r.inserted
                        updated += r.updated
                    }
                }
                val dbCount = mediaDao.countOnVolume(volume)
                val storeCount = source.count(volume)
                if (dbCount > storeCount) {
                    val live = source.ids(volume)
                    val stale = mediaDao.idsOnVolume(volume).filterNot { it in live }
                    deleted += mediaDao.deleteAll(stale)
                } else if (dbCount < storeCount) {
                    // Rows became visible with old generations (e.g. access widened from partial to full).
                    full = true
                }
            }

            if (full) {
                val seen = HashSet<Long>()
                source.rows(volume, null) { chunk ->
                    chunk.forEach { seen += it.id }
                    val r = mediaDao.upsertFromStore(chunk)
                    inserted += r.inserted
                    updated += r.updated
                }
                val stale = mediaDao.idsOnVolume(volume).filterNot { it in seen }
                deleted += mediaDao.deleteAll(stale)
            }
            anyFull = anyFull || full

            val now = clock()
            syncStateDao.put(
                SyncStateEntity(
                    volume = volume,
                    mediaStoreVersion = version,
                    generation = generation,
                    lastSyncAt = now,
                    lastFullSyncAt = if (full) now else previous?.lastFullSyncAt ?: now,
                ),
            )
        }
        return SyncResult(anyFull, inserted, updated, deleted, clock() - start)
    }
}
