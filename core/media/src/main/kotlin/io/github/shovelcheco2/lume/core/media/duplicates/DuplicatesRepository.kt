package io.github.shovelcheco2.lume.core.media.duplicates

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.database.dao.AlbumDao
import io.github.shovelcheco2.lume.core.database.dao.DuplicatesDao
import io.github.shovelcheco2.lume.core.database.dao.MediaDao
import io.github.shovelcheco2.lume.core.database.model.HashedMediaRow
import io.github.shovelcheco2.lume.core.database.model.MediaHashEntity
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class DuplicateGroup(val items: List<MediaItem>) {
    val keep: MediaItem get() = items.first()
    val extra: List<MediaItem> get() = items.drop(1)
    val key: Long get() = keep.id
}

interface DuplicatesRepository {
    fun groups(): Flow<List<DuplicateGroup>>

    suspend fun prepareMerge(group: DuplicateGroup): List<MediaItem>
}

@Singleton
class RoomDuplicatesRepository @Inject constructor(
    private val dao: DuplicatesDao,
    private val mediaDao: MediaDao,
    private val albumDao: AlbumDao,
    private val media: MediaRepository,
) : DuplicatesRepository {

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun groups(): Flow<List<DuplicateGroup>> = dao.observeHashed()
        .map { rows -> find(rows) }
        .distinctUntilChanged()
        .mapLatest { groups ->
            val items = media.getAll(groups.flatten()).associateBy { it.id }
            groups.mapNotNull { ids -> ids.mapNotNull(items::get).takeIf { it.size > 1 }?.let(::DuplicateGroup) }
                .sortedByDescending { g -> g.items.maxOf { it.dateTaken } }
        }
        .flowOn(Dispatchers.Default)

    private fun find(rows: List<HashedMediaRow>): List<List<Long>> {
        val byId = rows.associateBy { it.id }
        val found = DuplicateFinder.groups(
            rows.map { r ->
                val rotated = r.orientation == 90 || r.orientation == 270
                val w = if (rotated) r.height else r.width
                val h = if (rotated) r.width else r.height
                DuplicateFinder.Item(
                    id = r.id,
                    hash = longArrayOf(r.h0, r.h1, r.h2, r.h3),
                    isVideo = r.mediaType == 1,
                    aspect = if (w > 0 && h > 0) w.toFloat() / h else 0f,
                    durationMs = r.durationMs,
                )
            },
        )
        // The copy to keep: the largest image, then the largest file, then the oldest (most likely the original).
        return found.map { ids ->
            ids.sortedWith(
                compareByDescending<Long> { byId.getValue(it).let { r -> r.width.toLong() * r.height } }
                    .thenByDescending { byId.getValue(it).sizeBytes }
                    .thenBy { byId.getValue(it).dateTaken }
                    .thenBy { it },
            )
        }
    }

    override suspend fun prepareMerge(group: DuplicateGroup): List<MediaItem> = withContext(Dispatchers.IO) {
        val keep = group.keep
        val now = System.currentTimeMillis()
        val albums = group.extra.flatMap { albumDao.albumsOf(it.id) }.toSet() - albumDao.albumsOf(keep.id).toSet()
        for (album in albums) albumDao.addItems(album, listOf(keep.id), now)
        if (mediaDao.get(keep.id)?.caption.isNullOrBlank()) {
            group.extra.firstNotNullOfOrNull { mediaDao.get(it.id)?.caption?.takeIf { c -> c.isNotBlank() } }
                ?.let { mediaDao.setCaption(keep.id, it) }
        }
        if (!keep.isFavorite && group.extra.any { it.isFavorite }) listOf(keep) else emptyList()
    }
}

@Singleton
class DuplicateIndexer @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dao: DuplicatesDao,
) {
    suspend fun run(budgetMs: Long, shouldStop: () -> Boolean): Boolean = withContext(Dispatchers.IO) {
        dao.prune()
        val hasher = DuplicateHasher(context.contentResolver)
        val deadline = SystemClock.elapsedRealtime() + budgetMs
        var total = 0
        try {
            while (true) {
                val batch = dao.candidates(BATCH)
                if (batch.isEmpty()) return@withContext true
                val rows = ArrayList<MediaHashEntity>(batch.size)
                for (c in batch) {
                    if (shouldStop() || SystemClock.elapsedRealtime() > deadline) {
                        dao.upsert(rows)
                        return@withContext false
                    }
                    val hash = try {
                        hasher.hash(Uri.parse(c.uri))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
                    // Unreadable items get an empty hash, so they are not retried on every run; it never matches.
                    val h = hash ?: LongArray(4)
                    rows += MediaHashEntity(c.id, c.dateModified, h[0], h[1], h[2], h[3])
                }
                dao.upsert(rows)
                total += rows.size
            }
            @Suppress("UNREACHABLE_CODE")
            false
        } finally {
            if (total > 0) Log.i(TAG, "hashed $total items")
        }
    }

    private companion object {
        const val TAG = "LumeDuplicates"
        const val BATCH = 100
    }
}
