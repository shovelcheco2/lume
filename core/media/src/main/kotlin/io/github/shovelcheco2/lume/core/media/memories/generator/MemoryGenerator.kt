package io.github.shovelcheco2.lume.core.media.memories.generator

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.database.dao.MemoryDao
import io.github.shovelcheco2.lume.core.database.model.MediaFeatureEntity
import io.github.shovelcheco2.lume.core.media.collections.CollectionsRepository
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.SortOrder
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.core.media.settings.LumeSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MemoryGenerator @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dao: MemoryDao,
    private val media: MediaRepository,
    private val collections: CollectionsRepository,
    private val settings: LumeSettings,
) {
    suspend fun run(today: LocalDate = LocalDate.now(), now: Long = System.currentTimeMillis()): Int =
        withContext(Dispatchers.Default) {
            val library = media.getAll(media.ids(MediaFilter.All, SortOrder.OLDEST_FIRST))
            val trips = collections.trips().first()
            val existing = dao.all()
            val planner = MemoryPlanner(AndroidMemoryTexts(context), holidays = settings.showHolidays.value)
            val candidates = planner.candidates(library, trips, today, collections.tripExcludedIds())
            val images = candidates.asSequence().flatMap { it.items }.filter { !it.isVideo }.distinctBy { it.id }.toList()
            val features = features(images)
            val planned = planner.finish(candidates, features, MemoryMerge.signals(existing))
            val merge = MemoryMerge.merge(existing, planned, now)
            if (merge.deletes.isNotEmpty()) dao.delete(merge.deletes)
            merge.updates.forEach { dao.updateWithItems(it.memory, it.items) }
            merge.inserts.forEach { dao.insertWithItems(it.memory, it.items.orEmpty()) }
            dao.all().count { it.feedback < 2 }
        }

    private suspend fun features(items: List<MediaItem>): Map<Long, MediaFeature> {
        val out = HashMap<Long, MediaFeature>(items.size)
        val stale = ArrayList<MediaItem>()
        items.chunked(900).forEach { chunk ->
            val cached = dao.features(chunk.map { it.id }).associateBy { it.mediaId }
            chunk.forEach { item ->
                val row = cached[item.id]
                if (row != null && row.stamp == item.dateModified) {
                    out[item.id] = MediaFeature(row.dHash, row.colorSpread)
                } else {
                    stale += item
                }
            }
        }
        val extractor = MediaFeatureExtractor(context.contentResolver)
        val fresh = ArrayList<MediaFeatureEntity>()
        withContext(Dispatchers.IO) {
            // Bounded per run so the first run on a large library finishes; the rest is filled on later nights.
            for (item in stale.take(MAX_NEW_FEATURES)) {
                yield()
                val feature = extractor.extract(item) ?: continue
                out[item.id] = feature
                fresh += MediaFeatureEntity(item.id, item.dateModified, feature.dHash, feature.colorSpread)
                if (fresh.size >= 200) {
                    dao.upsertFeatures(fresh.toList())
                    fresh.clear()
                }
            }
            if (fresh.isNotEmpty()) dao.upsertFeatures(fresh)
        }
        return out
    }

    private companion object {
        const val MAX_NEW_FEATURES = 4000
    }
}
