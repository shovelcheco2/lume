package io.github.shovelcheco2.lume.feature.show.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.thumbnail.MediaThumbnail

typealias ShowStillRenderer = @Composable (item: MediaItem, contentScale: ContentScale, modifier: Modifier) -> Unit

internal val LocalShowDecodeSize = staticCompositionLocalOf { IntSize(1440, 3200) }

val LocalShowStill = staticCompositionLocalOf<ShowStillRenderer> {
    { item, scale, modifier -> CoilStill(item, scale, modifier) }
}

@Composable
private fun CoilStill(item: MediaItem, contentScale: ContentScale, modifier: Modifier) {
    val context = LocalContext.current
    val size = LocalShowDecodeSize.current
    val request = remember(item.id, item.dateModified, size) { stillRequest(context, item, size) }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = contentScale,
        modifier = modifier,
    )
}

/**
 * The request a scene's still is drawn from. Videos use the provider's poster (the stream itself is not an image);
 * photos decode the original at screen size.
 */
internal fun stillRequest(context: Context, item: MediaItem, size: IntSize): ImageRequest {
    val builder = ImageRequest.Builder(context)
    if (item.isVideo) {
        builder.data(MediaThumbnail.of(item))
    } else {
        builder.data(item.uri).memoryCacheKeyExtra("modified", item.dateModified.toString())
    }
    return builder
        .size(size.width.coerceAtLeast(1), size.height.coerceAtLeast(1))
        .precision(Precision.INEXACT)
        .build()
}

internal fun preloadStills(context: Context, items: List<MediaItem>, size: IntSize) {
    val loader = SingletonImageLoader.get(context)
    for (item in items) loader.enqueue(stillRequest(context, item, size))
}
