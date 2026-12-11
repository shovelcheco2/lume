package io.github.shovelcheco2.lume.feature.memories.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.shovelcheco2.lume.core.media.memories.MemoriesRepository
import io.github.shovelcheco2.lume.core.media.memories.Memory
import io.github.shovelcheco2.lume.core.media.memories.MemoryFeedback
import io.github.shovelcheco2.lume.core.media.memories.MemoryGenerationState
import io.github.shovelcheco2.lume.core.media.memories.MemoryKind
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.feature.memories.engine.ExportOptions
import io.github.shovelcheco2.lume.feature.memories.engine.ExportProgress
import io.github.shovelcheco2.lume.feature.memories.engine.MemoryExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MemoriesViewModel @Inject constructor(
    private val repository: MemoriesRepository,
    private val media: MediaRepository,
    exporter: MemoryExporter,
) : ViewModel(), MemoryActions {
    private val export = MemoryExportController(exporter, viewModelScope)

    val uiState: StateFlow<MemoriesUi> = combine(
        repository.memories().mapLatest { cards(it) },
        repository.favorites().mapLatest { cards(it) },
        repository.generation,
    ) { all, favorites, generation ->
        MemoriesUi(all, favorites, generating = generation is MemoryGenerationState.Running)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MemoriesUi())

    val exportState: StateFlow<MemoryExportUi> get() = export.state

    val shareUri: StateFlow<Uri?> get() = export.shareUri

    private suspend fun cards(memories: List<Memory>): List<MemoryCardUi> {
        val covers = media.getAll(memories.mapNotNull { it.coverId }).associateBy { it.id }
        return memories.map { it.toCard(covers[it.coverId]) }
    }

    override fun setFavorite(id: Long, favorite: Boolean) {
        viewModelScope.launch { repository.setFavorite(id, favorite) }
    }

    override fun rename(id: Long, title: String) {
        viewModelScope.launch {
            val subtitle = repository.get(id)?.subtitle
            repository.rename(id, title, subtitle)
        }
    }

    override fun showLess(id: Long) {
        viewModelScope.launch { repository.setFeedback(id, MemoryFeedback.ShowLess) }
    }

    override fun neverShow(id: Long) {
        viewModelScope.launch { repository.setFeedback(id, MemoryFeedback.Never) }
    }

    override fun delete(id: Long) {
        viewModelScope.launch {
            val memory = repository.get(id) ?: return@launch
            // Generated memories would come back on the next run; blocking is what removes them for good.
            if (memory.kind == MemoryKind.Custom) repository.delete(id) else repository.setFeedback(id, MemoryFeedback.Never)
        }
    }

    override fun share(id: Long) {
        viewModelScope.launch {
            val title = repository.get(id)?.title.orEmpty()
            export.start(id, title, ExportOptions(), forShare = true)
        }
    }

    override fun resetSuggestions() {
        viewModelScope.launch { repository.resetSuggestions() }
    }

    fun cancelExport() = export.cancel()

    fun dismissExport() = export.dismiss()

    fun onShared() = export.onShared()
}

internal fun Memory.toCard(cover: MediaItem?) = MemoryCardUi(
    id = id,
    title = title,
    subtitle = subtitle,
    cover = cover,
    favorite = isFavorite,
    custom = kind == MemoryKind.Custom,
)

internal class MemoryExportController(
    private val exporter: MemoryExporter,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<MemoryExportUi>(MemoryExportUi.Idle)
    val state: StateFlow<MemoryExportUi> = _state.asStateFlow()
    private val _shareUri = MutableStateFlow<Uri?>(null)
    val shareUri: StateFlow<Uri?> = _shareUri.asStateFlow()
    private var job: Job? = null

    fun start(memoryId: Long, title: String, options: ExportOptions, forShare: Boolean) {
        job?.cancel()
        _state.value = MemoryExportUi.Running(title, null, forShare)
        job = scope.launch {
            exporter.export(memoryId, options).collect { progress ->
                when (progress) {
                    is ExportProgress.Running -> _state.value = MemoryExportUi.Running(title, progress.fraction, forShare)
                    is ExportProgress.Done -> if (forShare) {
                        _state.value = MemoryExportUi.Idle
                        _shareUri.value = progress.uri
                    } else {
                        _state.value = MemoryExportUi.Saved(title)
                    }
                    is ExportProgress.Failed -> _state.value = MemoryExportUi.Failed
                }
            }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _state.value = MemoryExportUi.Idle
    }

    fun dismiss() {
        if (_state.value !is MemoryExportUi.Running) _state.value = MemoryExportUi.Idle
    }

    fun onShared() {
        _shareUri.value = null
    }
}
