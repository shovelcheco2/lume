package io.github.shovelcheco2.lume.core.media.memories

import io.github.shovelcheco2.lume.core.database.dao.MemoryDao
import io.github.shovelcheco2.lume.core.database.dao.MemoryRow
import io.github.shovelcheco2.lume.core.database.model.MemoryEntity
import io.github.shovelcheco2.lume.core.media.memories.generator.MediaFeature
import io.github.shovelcheco2.lume.core.media.memories.generator.MemoryCurator
import io.github.shovelcheco2.lume.core.media.memories.generator.MemoryPlanner
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.SortOrder
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomMemoriesRepository @Inject constructor(
    private val dao: MemoryDao,
    private val media: MediaRepository,
    private val work: MemoryWork,
) : MemoriesRepository {

    override fun memories(): Flow<List<Memory>> =
        dao.observeVisible().map { rows -> rows.filter { it.itemCount > 0 }.map { it.toMemory() } }.distinctUntilChanged()

    override fun favorites(): Flow<List<Memory>> =
        dao.observeFavorites().map { rows -> rows.filter { it.itemCount > 0 }.map { it.toMemory() } }.distinctUntilChanged()

    override fun memory(id: Long): Flow<Memory?> =
        dao.observeRow(id).map { row -> row?.takeIf { it.memory.feedback < FEEDBACK_NEVER }?.toMemory() }
            .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun items(id: Long): Flow<List<MediaItem>> =
        dao.observeItemIds(id).distinctUntilChanged().mapLatest { media.getAll(it) }

    override suspend fun getItems(id: Long): List<MediaItem> = media.getAll(dao.itemIds(id))

    override suspend fun get(id: Long): Memory? {
        val entity = dao.get(id) ?: return null
        return MemoryRow(entity, dao.itemIds(id).size).toMemory()
    }

    override suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)

    override suspend fun setFeedback(id: Long, feedback: MemoryFeedback) = dao.setFeedback(id, feedback.ordinal)

    override suspend fun rename(id: Long, title: String, subtitle: String?) = edit(id, MemoryEdit.Title, MemoryEdit.Subtitle) {
        it.copy(title = title.trim(), subtitle = subtitle?.trim()?.takeIf { s -> s.isNotEmpty() })
    }

    override suspend fun setCover(id: Long, mediaId: Long) = edit(id, MemoryEdit.Cover) { it.copy(coverId = mediaId) }

    override suspend fun setLook(id: Long, look: MemoryLook) = edit(id, MemoryEdit.Look) { it.copy(look = look.name) }

    override suspend fun setMusic(id: Long, music: MemoryMusic) = edit(id, MemoryEdit.Music) {
        it.copy(music = MemoryCodec.encodeMusic(music), musicTitle = (music as? MemoryMusic.Device)?.title)
    }

    override suspend fun setDuration(id: Long, duration: MemoryDuration) =
        edit(id, MemoryEdit.Duration) { it.copy(duration = duration.name) }

    override suspend fun setFullVideos(id: Long, fullVideos: Boolean) =
        edit(id, MemoryEdit.FullVideos) { it.copy(fullVideos = fullVideos) }

    override suspend fun setItems(id: Long, mediaIds: List<Long>) {
        val entity = dao.get(id) ?: return
        val ids = mediaIds.distinct()
        val keyIds = MemoryCodec.decodeIds(entity.keyIds).filter { it in ids.toSet() }
        val cover = entity.coverId?.takeIf { it in ids } ?: keyIds.firstOrNull() ?: ids.firstOrNull()
        val edits = entity.editedFlags or MemoryEdit.Items.bit
        dao.updateWithItems(
            entity.copy(coverId = cover, keyIds = MemoryCodec.encodeIds(keyIds), editedFlags = edits),
            ids,
        )
    }

    override suspend fun markShown(id: Long) = dao.setLastShown(id, System.currentTimeMillis())

    override suspend fun create(title: String, subtitle: String?, mediaIds: List<Long>): Long {
        val items = media.getAll(mediaIds.distinct()).sortedBy { it.dateTaken }
        require(items.isNotEmpty()) { "a memory needs items" }
        val now = System.currentTimeMillis()
        val entity = MemoryEntity(
            key = "custom:$now:${items.first().id}",
            kind = MemoryKind.Custom.name,
            subject = null,
            title = title.trim(),
            subtitle = subtitle?.trim()?.takeIf { it.isNotEmpty() },
            fromDay = items.first().localDay,
            toDay = items.last().localDay,
            startDate = items.first().dateTaken,
            endDate = items.last().dateTaken,
            coverId = items.firstOrNull { !it.isVideo }?.id ?: items.first().id,
            keyIds = "",
            music = null,
            look = MemoryLook.Natural.name,
            duration = MemoryDuration.Medium.name,
            fullVideos = null,
            editedFlags = MemoryEdit.toBits(setOf(MemoryEdit.Title, MemoryEdit.Items)),
            score = 0.0,
            createdAt = now,
            generatedAt = now,
        )
        return dao.insertWithItems(entity, items.map { it.id })
    }

    override suspend fun delete(id: Long) = dao.delete(listOf(id))

    override suspend fun summary(filter: MediaFilter, limit: Int): List<SummaryTile> = withContext(Dispatchers.Default) {
        val items = media.getAll(media.ids(filter, SortOrder.OLDEST_FIRST))
        if (items.isEmpty()) return@withContext emptyList()
        val features = items.filter { !it.isVideo }.map { it.id }.chunked(900)
            .flatMap { dao.features(it) }
            .associate { it.mediaId to MediaFeature(it.dHash, it.colorSpread) }
        val curator = MemoryCurator(maxItems = limit, keyCount = (limit / 5).coerceAtLeast(1))
        val curated = curator.curate(items, features, MemoryPlanner.stableSeed(filter.toString()))
            ?: return@withContext emptyList()
        curated.items.zip(curator.tileSizes(curated.items, curated.keyIds)) { item, large ->
            SummaryTile(item, if (large) TileSize.Large else TileSize.Small)
        }
    }

    override suspend fun resetSuggestions() {
        dao.clearFeedback()
        work.runNow()
    }

    override fun regenerate() = work.runNow()

    override val generation: StateFlow<MemoryGenerationState> get() = work.state

    private suspend fun edit(id: Long, vararg flags: MemoryEdit, change: (MemoryEntity) -> MemoryEntity) {
        val entity = dao.get(id) ?: return
        val bits = flags.fold(entity.editedFlags) { acc, f -> acc or f.bit }
        dao.update(change(entity).copy(editedFlags = bits))
    }

    private companion object {
        const val FEEDBACK_NEVER = 2
    }
}

interface MemoryWork {
    val state: StateFlow<MemoryGenerationState>
    fun runNow()
}

internal fun MemoryRow.toMemory(): Memory {
    val m = memory
    val duration = MemoryCodec.enumOr(m.duration, MemoryDuration.Medium)
    return Memory(
        id = m.id,
        key = m.key,
        kind = MemoryCodec.enumOr(m.kind, MemoryKind.Custom),
        title = m.title,
        subtitle = m.subtitle,
        fromDay = m.fromDay,
        toDay = m.toDay,
        startDate = m.startDate,
        endDate = m.endDate,
        coverId = m.coverId,
        keyPhotoIds = MemoryCodec.decodeIds(m.keyIds),
        music = MemoryCodec.decodeMusic(m.music, m.musicTitle),
        look = MemoryCodec.enumOr(m.look, MemoryLook.Natural),
        duration = duration,
        fullVideos = m.fullVideos ?: duration.defaultFullVideos,
        edits = MemoryEdit.fromBits(m.editedFlags),
        isFavorite = m.isFavorite,
        feedback = MemoryFeedback.entries.getOrElse(m.feedback) { MemoryFeedback.None },
        itemCount = itemCount,
        score = m.score,
        createdAt = m.createdAt,
        lastShownAt = m.lastShownAt,
    )
}

internal object MemoryCodec {
    fun encodeIds(ids: List<Long>): String = ids.joinToString(",")

    fun decodeIds(text: String): List<Long> =
        if (text.isEmpty()) emptyList() else text.split(',').mapNotNull { it.toLongOrNull() }

    fun encodeMusic(music: MemoryMusic): String? = when (music) {
        MemoryMusic.Auto -> null
        MemoryMusic.None -> "none"
        is MemoryMusic.BuiltIn -> "builtin:${music.name}"
        is MemoryMusic.Device -> "device:${music.uri}"
    }

    fun decodeMusic(text: String?, title: String?): MemoryMusic = when {
        text == null -> MemoryMusic.Auto
        text == "none" -> MemoryMusic.None
        text.startsWith("builtin:") -> MemoryMusic.BuiltIn(text.removePrefix("builtin:"))
        text.startsWith("device:") -> MemoryMusic.Device(text.removePrefix("device:"), title)
        else -> MemoryMusic.Auto
    }

    inline fun <reified E : Enum<E>> enumOr(name: String, fallback: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: fallback
}
