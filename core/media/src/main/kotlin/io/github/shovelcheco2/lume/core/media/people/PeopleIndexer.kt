package io.github.shovelcheco2.lume.core.media.people

import android.net.Uri
import android.os.SystemClock
import android.util.Log
import io.github.shovelcheco2.lume.core.database.dao.PeopleDao
import io.github.shovelcheco2.lume.core.database.model.FaceEntity
import io.github.shovelcheco2.lume.core.database.model.FaceScanEntity
import io.github.shovelcheco2.lume.core.database.model.PersonEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PeopleIndexer @Inject constructor(
    private val dao: PeopleDao,
    private val analyzer: FaceAnalyzer,
) {
    enum class Outcome { DONE, STOPPED, UNAVAILABLE, FAILED }

    private val clustering = Mutex()

    suspend fun run(budgetMs: Long, shouldStop: () -> Boolean): Outcome {
        dao.pruneGone()
        if (!analyzer.prepare()) {
            regroup()
            return Outcome.UNAVAILABLE
        }
        val deadline = SystemClock.elapsedRealtime() + budgetMs
        var found = 0
        try {
            while (true) {
                val batch = dao.scanCandidates(VERSION, BATCH)
                if (batch.isEmpty()) return Outcome.DONE
                val scans = ArrayList<FaceScanEntity>(batch.size)
                val faces = ArrayList<FaceEntity>()
                for (c in batch) {
                    if (shouldStop() || SystemClock.elapsedRealtime() > deadline) {
                        dao.replaceFaces(scans, faces)
                        return Outcome.STOPPED
                    }
                    val seen = try {
                        analyzer.analyze(Uri.parse(c.uri))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "face analyzer failed", e)
                        dao.replaceFaces(scans, faces)
                        return Outcome.FAILED
                    }.orEmpty()
                    for (f in seen) {
                        faces += FaceEntity(
                            mediaId = c.id, boxLeft = f.left, boxTop = f.top, boxRight = f.right, boxBottom = f.bottom,
                            quality = f.quality, embedding = FaceMath.encode(f.embedding),
                        )
                    }
                    scans += FaceScanEntity(c.id, c.dateModified, VERSION, seen.size)
                    delay(PAUSE_MS)
                }
                dao.replaceFaces(scans, faces)
                found += faces.size
            }
        } finally {
            if (found > 0) Log.i(TAG, "found $found faces")
            regroup()
        }
    }

    suspend fun regroup() = clustering.withLock {
        val persons = dao.persons()
        val faces = dao.vectors()
        if (faces.isEmpty()) return@withLock
        val plan = FaceClusterer().plan(
            faces.map {
                FaceClusterer.Face(it.id, FaceMath.decode(it.embedding), it.quality, it.personId, it.locked, it.rejectedPersonId)
            },
            persons.map { FaceClusterer.Person(it.id, kept = it.name != null || it.userEdited) },
        )
        val now = System.currentTimeMillis()
        plan.assign.entries.groupBy({ it.value }, { it.key }).forEach { (person, ids) ->
            ids.chunked(CHUNK).forEach { dao.assign(it, person) }
        }
        for (ids in plan.created) {
            val id = dao.insertPerson(PersonEntity(createdAt = now))
            ids.chunked(CHUNK).forEach { dao.assign(it, id) }
        }
        for ((from, into) in plan.merged) {
            val moving = faces.filter { it.personId == from }.map { it.id }
            moving.chunked(CHUNK).forEach { dao.assign(it, into) }
        }
        if (plan.merged.isNotEmpty()) dao.deletePersons(plan.merged.keys.toList())
        dao.deleteEmptyAutomatic()
        dao.refreshKeyFaces()
        if (!plan.isEmpty) {
            Log.i(TAG, "regroup: ${plan.assign.size} placed, ${plan.created.size} new, ${plan.merged.size} merged")
        }
    }

    companion object {
        const val VERSION = 1
        private const val TAG = "LumePeople"
        private const val BATCH = 20
        private const val CHUNK = 900
        private const val PAUSE_MS = 40L
    }
}
