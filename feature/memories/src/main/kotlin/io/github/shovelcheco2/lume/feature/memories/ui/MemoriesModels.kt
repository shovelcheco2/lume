package io.github.shovelcheco2.lume.feature.memories.ui

import androidx.compose.runtime.Immutable
import io.github.shovelcheco2.lume.core.media.model.MediaItem

@Immutable
data class MemoryCardUi(
    val id: Long,
    val title: String,
    val subtitle: String?,
    val cover: MediaItem?,
    val favorite: Boolean,
    val custom: Boolean = false,
)

@Immutable
data class MemoriesUi(
    val memories: List<MemoryCardUi> = emptyList(),
    val favorites: List<MemoryCardUi> = emptyList(),
    val generating: Boolean = false,
)

enum class MemoriesFilter { All, Favorites }

interface MemoryActions {
    fun play(id: Long) {}
    fun setFavorite(id: Long, favorite: Boolean) {}
    fun rename(id: Long, title: String) {}
    fun showLess(id: Long) {}
    fun neverShow(id: Long) {}
    fun delete(id: Long) {}
    fun share(id: Long) {}
    fun resetSuggestions() {}
}

@Immutable
sealed interface MemoryExportUi {
    data object Idle : MemoryExportUi

    data class Running(val title: String, val progress: Float?, val forShare: Boolean) : MemoryExportUi

    data class Saved(val title: String) : MemoryExportUi

    data object Failed : MemoryExportUi
}
