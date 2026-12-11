package io.github.shovelcheco2.lume.feature.show.engine

import android.net.Uri
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.MediaType

private var nextId = 1L

internal fun photo(w: Int = 3000, h: Int = 4000, id: Long = nextId++) = item(id, MediaType.IMAGE, w, h, 0L)

internal fun video(durationMs: Long, w: Int = 1920, h: Int = 1080, id: Long = nextId++) =
    item(id, MediaType.VIDEO, w, h, durationMs)

private fun item(id: Long, type: MediaType, w: Int, h: Int, durationMs: Long) = MediaItem(
    id = id, volume = "external_primary", uri = Uri.EMPTY, displayName = "m$id",
    mimeType = if (type == MediaType.VIDEO) "video/mp4" else "image/jpeg", type = type,
    dateTaken = id, localDay = 20260101, dateModified = 0, width = w, height = h, orientation = 0,
    durationMs = durationMs, sizeBytes = 0, bucketId = 0, bucketName = null, relativePath = null,
    isFavorite = false, isTrashed = false, isHidden = false, motionPhoto = null, livePhotoVideo = null,
)

internal class FakeVideo(private val clock: () -> Long) : SceneVideo {
    var item: MediaItem? = null
    var playing = false
        private set
    var released = false
        private set
    var muted = false
        private set
    private var base = 0L
    private var startedAt = 0L

    override val player = null
    override val durationMs: Long get() = item?.durationMs ?: 0L
    override val positionMs: Long
        get() = (base + if (playing) clock() - startedAt else 0L).coerceAtMost(durationMs)
    override val ended: Boolean get() = durationMs > 0 && positionMs >= durationMs
    override val failed = false
    override val hasAudio = true

    override fun load(item: MediaItem, startMs: Long, muted: Boolean) {
        this.item = item
        base = startMs
        this.muted = muted
    }

    override fun setMuted(muted: Boolean) {
        this.muted = muted
    }

    override fun play() {
        if (playing) return
        startedAt = clock()
        playing = true
    }

    override fun pause() {
        if (!playing) return
        base = positionMs
        playing = false
    }

    override fun release() {
        pause()
        released = true
    }
}

internal class FakeMusic : ShowMusic {
    override var onInterrupted: (() -> Unit)? = null
    var current: MusicSource? = null
    var playing = false
    val duckHistory = mutableListOf<Boolean>()
    var released = false

    override fun setSource(source: MusicSource) {
        current = source
    }

    override fun play() {
        playing = true
    }

    override fun pause() {
        playing = false
    }

    override fun duck(ducked: Boolean) {
        if (duckHistory.lastOrNull() != ducked) duckHistory += ducked
    }

    override fun release() {
        released = true
    }
}
