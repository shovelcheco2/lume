package io.github.shovelcheco2.lume.core.media.thumbnail

import android.content.Context
import coil3.ImageLoader
import coil3.request.Disposable
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Scale
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import javax.inject.Inject

/**
 * Warms the memory cache with the cells just past the visible edge in the direction of scroll.
 * Not thread-safe: drive it from the UI thread (e.g. a `snapshotFlow` over the grid's visible range).
 */
class ThumbnailPreloader @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val imageLoader: ImageLoader,
) {
    private val inFlight = HashMap<Long, Disposable>()
    private var lastFirst = -1

    fun onVisibleRange(
        firstVisible: Int,
        lastVisible: Int,
        count: Int,
        sizePx: Int,
        ahead: Int = DEFAULT_AHEAD,
        itemAt: (Int) -> MediaItem?,
    ) {
        if (count == 0 || lastVisible < firstVisible) return
        val forward = firstVisible >= lastFirst
        lastFirst = firstVisible
        val range = if (forward) {
            (lastVisible + 1)..minOf(count - 1, lastVisible + ahead)
        } else {
            maxOf(0, firstVisible - ahead) until firstVisible
        }
        preload(range.mapNotNull { if (it in 0 until count) itemAt(it) else null }, sizePx)
    }

    fun preload(items: List<MediaItem>, sizePx: Int) {
        val wanted = items.associateBy { it.id }
        val iterator = inFlight.entries.iterator()
        while (iterator.hasNext()) {
            val (id, disposable) = iterator.next()
            if (id !in wanted || disposable.isDisposed) {
                disposable.dispose()
                iterator.remove()
            }
        }
        for (item in items) {
            if (item.id in inFlight) continue
            val request = ImageRequest.Builder(context)
                .data(MediaThumbnail.of(item))
                .size(sizePx)
                .scale(Scale.FILL)
                .precision(Precision.INEXACT)
                .build()
            inFlight[item.id] = imageLoader.enqueue(request)
        }
    }

    fun clear() {
        inFlight.values.forEach { it.dispose() }
        inFlight.clear()
        lastFirst = -1
    }

    private companion object {
        const val DEFAULT_AHEAD = 40
    }
}
