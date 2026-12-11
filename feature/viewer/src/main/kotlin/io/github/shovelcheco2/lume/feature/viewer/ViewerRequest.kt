package io.github.shovelcheco2.lume.feature.viewer

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.saveable.Saver

@Immutable
data class ViewerRequest(val itemId: Long, val index: Int) {
    companion object {
        val Saver: Saver<ViewerRequest?, LongArray> = Saver(
            save = { it?.let { r -> longArrayOf(r.itemId, r.index.toLong()) } },
            restore = { ViewerRequest(it[0], it[1].toInt()) },
        )
    }
}
