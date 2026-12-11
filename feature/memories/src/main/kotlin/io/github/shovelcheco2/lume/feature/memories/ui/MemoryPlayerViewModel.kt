package io.github.shovelcheco2.lume.feature.memories.ui

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.shovelcheco2.lume.core.media.memories.MemoriesRepository
import io.github.shovelcheco2.lume.core.media.memories.Memory
import io.github.shovelcheco2.lume.core.media.memories.MemoryDuration
import io.github.shovelcheco2.lume.core.media.memories.MemoryKind
import io.github.shovelcheco2.lume.core.media.memories.MemoryLook
import io.github.shovelcheco2.lume.core.media.memories.MemoryMusic
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.SortOrder
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.feature.memories.engine.ExportOptions
import io.github.shovelcheco2.lume.feature.memories.engine.MemoryExporter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class MemoryPlayerUi(
    val id: Long = 0L,
    val title: String = "",
    val favorite: Boolean = false,
    val look: MemoryLook = MemoryLook.Natural,
    val duration: MemoryDuration = MemoryDuration.Medium,
    val music: MemoryMusic = MemoryMusic.Auto,
    val fullVideos: Boolean = false,
    val coverId: Long? = null,
    val items: List<MediaItem> = emptyList(),
    val candidates: List<MediaItem> = emptyList(),
    val adHoc: Boolean = false,
) {
    val cover: MediaItem? get() = items.firstOrNull { it.id == coverId } ?: items.firstOrNull()
}

interface MemoryPlayerCallbacks {
    fun setLook(look: MemoryLook) {}
    fun setDuration(duration: MemoryDuration) {}
    fun setMusic(music: MemoryMusic) {}
    fun setFavorite(favorite: Boolean) {}
    fun rename(title: String) {}
    fun setCover(mediaId: Long) {}
    fun setItems(mediaIds: List<Long>, fullVideos: Boolean) {}
    fun saveVideo() {}
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MemoryPlayerViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repository: MemoriesRepository,
    private val media: MediaRepository,
    exporter: MemoryExporter,
) : ViewModel(), MemoryPlayerCallbacks {
    private val id: Long = savedState.get<Long>(MemoriesRoutes.ARG_ID) ?: 0L
    private val export = MemoryExportController(exporter, viewModelScope)

    private val memory: Flow<Memory> = repository.memory(id).filterNotNull()

    val uiState: StateFlow<MemoryPlayerUi> = combine(memory, repository.items(id), candidates()) { m, items, candidates ->
        MemoryPlayerUi(
            id = m.id,
            title = m.title,
            favorite = m.isFavorite,
            look = m.look,
            duration = m.duration,
            music = m.music,
            fullVideos = m.fullVideos,
            coverId = m.coverId,
            items = items,
            candidates = candidates.ifEmpty { items },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MemoryPlayerUi(id = id, adHoc = id <= 0L))

    val exportState: StateFlow<MemoryExportUi> get() = export.state
    val shareUri: StateFlow<Uri?> get() = export.shareUri

    private fun candidates(): Flow<List<MediaItem>> = memory
        .map { if (it.kind == MemoryKind.OnThisDay || it.kind == MemoryKind.Custom) null else it.dayRange }
        .flatMapLatest { range -> if (range == null) flowOf(emptyList()) else media.observe(range, SortOrder.OLDEST_FIRST) }

    override fun setLook(look: MemoryLook) = edit { repository.setLook(id, look) }
    override fun setDuration(duration: MemoryDuration) = edit { repository.setDuration(id, duration) }
    override fun setMusic(music: MemoryMusic) = edit { repository.setMusic(id, music) }
    override fun setFavorite(favorite: Boolean) = edit { repository.setFavorite(id, favorite) }
    override fun setCover(mediaId: Long) = edit { repository.setCover(id, mediaId) }

    override fun rename(title: String) = edit {
        repository.rename(id, title, repository.get(id)?.subtitle)
    }

    override fun setItems(mediaIds: List<Long>, fullVideos: Boolean) = edit {
        val current = repository.get(id) ?: return@edit
        if (mediaIds.isNotEmpty() && mediaIds != uiState.value.items.map { it.id }) repository.setItems(id, mediaIds)
        if (fullVideos != current.fullVideos) repository.setFullVideos(id, fullVideos)
    }

    override fun saveVideo() {
        export.start(id, uiState.value.title, ExportOptions(), forShare = false)
    }

    fun share() = export.start(id, uiState.value.title, ExportOptions(), forShare = true)

    fun cancelExport() = export.cancel()

    fun dismissExport() = export.dismiss()

    fun onShared() = export.onShared()

    private fun edit(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
