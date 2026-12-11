package io.github.shovelcheco2.lume.feature.show.engine

import android.net.Uri
import androidx.compose.runtime.Immutable
import io.github.shovelcheco2.lume.core.media.memories.MemoryLook
import io.github.shovelcheco2.lume.core.media.model.MediaItem

enum class ShowTheme { Classic, KenBurns, Dissolve, Push, Reflections, Origami, Magazine }

enum class VideoMode { Full, LimitSeconds, Clip }

enum class ShowTransition { Theme, None, Dissolve, Push, Zoom }

enum class BuiltInTrack(val bpm: Int) { MusicBox(96), Beach(104), Softly(76) }

sealed interface MusicSource {
    data object None : MusicSource
    data class BuiltIn(val track: BuiltInTrack) : MusicSource
    data class Device(val uri: Uri, val title: String?) : MusicSource
}

@Immutable
data class ShowSettings(
    val theme: ShowTheme = ShowTheme.KenBurns,
    val photoSeconds: Float = 3f,
    val transition: ShowTransition = ShowTransition.Theme,
    val videoMode: VideoMode = VideoMode.Full,
    val videoLimitSeconds: Int = 10,
    val musicSource: MusicSource = MusicSource.None,
    val loop: Boolean = true,
    val shuffle: Boolean = false,
    val playVideoSound: Boolean = true,
    val includeVideos: Boolean = true,
    val movie: MovieSettings? = null,
) {
    companion object {
        const val MIN_PHOTO_SECONDS = 1f
        const val MAX_PHOTO_SECONDS = 20f
    }
}

@Immutable
data class MovieSettings(
    val title: String,
    val subtitle: String?,
    val look: MemoryLook,
    val beatMs: Long,
    val titleCardMs: Long = TITLE_CARD_MS,
) {
    companion object {
        const val TITLE_CARD_MS = 3_500L
    }
}

@Immutable
data class Rect01(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

@Immutable
data class MosaicLayout(val name: String, val cells: List<Rect01>) {
    val size: Int get() = cells.size
}

@Immutable
sealed interface Scene {
    val items: List<MediaItem>

    val key: String get() = items.joinToString("+") { "${it.volume}:${it.id}" }

    data class Single(val item: MediaItem) : Scene {
        override val items: List<MediaItem> get() = listOf(item)
        val isVideo: Boolean get() = item.isVideo
    }

    data class Mosaic(val layout: MosaicLayout, override val items: List<MediaItem>) : Scene {
        init {
            require(items.size == layout.size) { "layout ${layout.name} needs ${layout.size} items" }
        }
    }
}
