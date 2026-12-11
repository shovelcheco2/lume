package io.github.shovelcheco2.lume.feature.show.ui

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.memories.MemoriesRepository
import io.github.shovelcheco2.lume.core.media.memories.MemoryDuration
import io.github.shovelcheco2.lume.core.media.memories.MemoryLook
import io.github.shovelcheco2.lume.core.media.memories.MemoryMusic
import io.github.shovelcheco2.lume.core.media.memories.generator.MemoryCurator
import io.github.shovelcheco2.lume.core.media.memories.generator.MemoryPlanner
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.SortOrder
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.feature.show.engine.MoviePlanner
import io.github.shovelcheco2.lume.feature.show.engine.MovieSpec
import io.github.shovelcheco2.lume.feature.show.engine.ShowController
import io.github.shovelcheco2.lume.feature.show.engine.toMovieSpec
import io.github.shovelcheco2.lume.feature.show.engine.ShowControllerFactory
import io.github.shovelcheco2.lume.feature.show.audio.isReadable
import io.github.shovelcheco2.lume.feature.show.engine.MusicSource
import io.github.shovelcheco2.lume.feature.show.engine.ShowSettings
import io.github.shovelcheco2.lume.feature.show.engine.ShowSettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ShowRequest {
    val title: String?

    data class Items(
        val ids: List<Long>,
        val chronological: Boolean = false,
        override val title: String? = null,
    ) : ShowRequest

    data class Library(
        val filter: MediaFilter,
        val order: SortOrder,
        val startId: Long?,
        override val title: String? = null,
    ) : ShowRequest

    data class Memory(
        val memoryId: Long,
        val duration: MemoryDuration? = null,
        val fullVideos: Boolean? = null,
    ) : ShowRequest {
        override val title: String? get() = null
    }

    data class Movie(
        val source: MovieSource,
        override val title: String,
        val subtitle: String? = null,
        val coverId: Long? = null,
        val look: MemoryLook = MemoryLook.Natural,
        val music: MemoryMusic = MemoryMusic.Auto,
        val duration: MemoryDuration = MemoryDuration.Medium,
        val fullVideos: Boolean? = null,
    ) : ShowRequest
}

sealed interface MovieSource {
    data class Filter(val filter: MediaFilter) : MovieSource
    data class Items(val ids: List<Long>) : MovieSource
}

const val SHOW_ROUTE = "show"

val LocalStartShow = staticCompositionLocalOf<(ShowRequest) -> Unit> { {} }

/**
 * Hands a [ShowRequest] to the show screen and remembers the last settings, so the next show opens with the theme
 * and options the user chose (the options are also saved to disk by [ShowViewModel]). The request lives in process
 * memory only: after process death the show screen just closes.
 */
object ShowLauncher {
    @Volatile
    private var pending: ShowRequest? = null

    @Volatile
    internal var lastSettings: ShowSettings? = null

    fun prepare(request: ShowRequest) {
        pending = request
    }

    internal fun take(): ShowRequest? = pending.also { pending = null }
}

@HiltViewModel
class ShowViewModel @Inject constructor(
    private val repository: MediaRepository,
    private val memories: MemoriesRepository,
    private val factory: ShowControllerFactory,
    @param:ApplicationContext private val context: Context,
) : ViewModel() {
    private val launcher = ShowLauncher
    private val store = ShowSettingsStore(context)
    private val request: ShowRequest? = launcher.take()
    private var items: List<MediaItem>? = null
    private var screenAspect: Float? = null

    private val _controller = MutableStateFlow<ShowController?>(null)
    val controller: StateFlow<ShowController?> = _controller.asStateFlow()

    private val _empty = MutableStateFlow(request == null)
    val empty: StateFlow<Boolean> = _empty.asStateFlow()

    private var movieSettings: ShowSettings? = null

    var title: String? = request?.title
        private set

    init {
        if (request != null) {
            viewModelScope.launch {
                val loaded = when (request) {
                    is ShowRequest.Memory, is ShowRequest.Movie -> loadMovie(request)
                    else -> load(request)
                }
                if (loaded.isEmpty()) _empty.value = true else items = loaded
                start()
            }
        }
    }

    fun onStageAspect(aspect: Float) {
        if (screenAspect != null || aspect <= 0f) return
        screenAspect = aspect
        start()
    }

    fun updateSettings(settings: ShowSettings) {
        if (movieSettings == null) {
            launcher.lastSettings = settings
            store.save(settings)
        }
        _controller.value?.updateSettings(settings)
    }

    private fun initialSettings(): ShowSettings {
        val saved = launcher.lastSettings ?: store.load().also { launcher.lastSettings = it }
        val music = saved.musicSource
        return if (music is MusicSource.Device && !music.isReadable(context)) saved.copy(musicSource = MusicSource.None) else saved
    }

    private fun start() {
        val list = items ?: return
        val aspect = screenAspect ?: return
        if (_controller.value != null) return
        val controller = factory.create(list, movieSettings ?: initialSettings(), viewModelScope, aspect)
        _controller.value = controller
        controller.play()
    }

    private suspend fun load(request: ShowRequest): List<MediaItem> = when (request) {
        is ShowRequest.Items -> repository.getAll(request.ids).let { list ->
            if (request.chronological) list.sortedBy { it.dateTaken } else list
        }
        is ShowRequest.Library -> {
            val ids = repository.ids(request.filter, request.order)
            val start = request.startId?.let { ids.indexOf(it) }?.takeIf { it > 0 } ?: 0
            repository.getAll(ids.subList(start, ids.size) + ids.subList(0, start))
        }
        is ShowRequest.Memory, is ShowRequest.Movie -> emptyList()
    }

    private suspend fun loadMovie(request: ShowRequest): List<MediaItem> {
        val spec = when (request) {
            is ShowRequest.Memory -> {
                val memory = memories.get(request.memoryId) ?: return emptyList()
                memories.markShown(memory.id)
                memory.toMovieSpec(memories.getItems(memory.id), request.duration, request.fullVideos)
            }
            is ShowRequest.Movie -> {
                val items = when (val source = request.source) {
                    is MovieSource.Filter -> repository.getAll(repository.ids(source.filter, SortOrder.OLDEST_FIRST))
                    is MovieSource.Items -> repository.getAll(source.ids).sortedBy { it.dateTaken }
                }
                val key = "movie:${request.source}"
                val curated = MemoryCurator().curate(items, emptyMap(), MemoryPlanner.stableSeed(key))
                    ?: return emptyList()
                MovieSpec(
                    key = key,
                    title = request.title,
                    subtitle = request.subtitle,
                    items = curated.items,
                    keyIds = curated.keyIds,
                    coverId = request.coverId ?: curated.coverId,
                    look = request.look,
                    music = request.music,
                    duration = request.duration,
                    fullVideos = request.fullVideos ?: request.duration.defaultFullVideos,
                )
            }
            else -> return emptyList()
        }
        val plan = MoviePlanner.plan(spec)
        title = spec.title
        movieSettings = plan.settings
        return plan.items
    }

    override fun onCleared() {
        _controller.value?.release()
    }
}
