package io.github.shovelcheco2.lume.core.media.memories

import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface MemoriesRepository {

    fun memories(): Flow<List<Memory>>

    fun favorites(): Flow<List<Memory>>

    fun memory(id: Long): Flow<Memory?>

    fun items(id: Long): Flow<List<MediaItem>>

    suspend fun getItems(id: Long): List<MediaItem>

    suspend fun get(id: Long): Memory?

    suspend fun setFavorite(id: Long, favorite: Boolean)

    suspend fun setFeedback(id: Long, feedback: MemoryFeedback)

    suspend fun rename(id: Long, title: String, subtitle: String?)

    suspend fun setCover(id: Long, mediaId: Long)

    suspend fun setLook(id: Long, look: MemoryLook)

    suspend fun setMusic(id: Long, music: MemoryMusic)

    suspend fun setDuration(id: Long, duration: MemoryDuration)

    suspend fun setFullVideos(id: Long, fullVideos: Boolean)

    suspend fun setItems(id: Long, mediaIds: List<Long>)

    suspend fun markShown(id: Long)

    suspend fun create(title: String, subtitle: String?, mediaIds: List<Long>): Long

    suspend fun delete(id: Long)

    suspend fun summary(filter: MediaFilter, limit: Int = SUMMARY_LIMIT): List<SummaryTile>

    suspend fun resetSuggestions()

    fun regenerate()

    val generation: StateFlow<MemoryGenerationState>

    companion object {
        const val SUMMARY_LIMIT = 60
    }
}

enum class TileSize { Large, Small }

data class SummaryTile(val item: MediaItem, val size: TileSize)
