package io.github.shovelcheco2.lume.feature.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import coil3.Image as CoilImage
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.compose.asPainter
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Precision
import coil3.size.Scale
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.thumbnail.MediaThumbnail
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

typealias MediaImageRenderer = @Composable (item: MediaItem, contentScale: ContentScale, modifier: Modifier) -> Unit

val LocalMediaImage = staticCompositionLocalOf<MediaImageRenderer> { { item, scale, modifier -> ThumbnailImage(item, scale, modifier) } }

/**
 * Whether the list holding the thumbnails has been at rest long enough for cells to swap in sharper decodes.
 * Lists that never provide it count as always at rest.
 */
internal val LocalThumbnailsSettled = staticCompositionLocalOf<State<Boolean>> { AlwaysSettled }

private object AlwaysSettled : State<Boolean> {
    override val value: Boolean get() = true
}

@Composable
internal fun rememberScrollSettled(state: ScrollableState): State<Boolean> {
    val settled = remember(state) { mutableStateOf(true) }
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.collectLatest { scrolling ->
            if (scrolling) {
                settled.value = false
            } else {
                delay(SettleMillis)
                settled.value = true
            }
        }
    }
    return settled
}

private const val SettleMillis = 150L

/** Size of the cell, kept outside snapshot state so layout passes never recompose the image. */
private class CellSize {
    var size: IntSize = IntSize.Zero
}

/**
 * Progressive thumbnail: MediaProvider's preview shows at once (it is cheap and cached by the system); if it turns
 * out too small for the cell, the original is decoded to cell size once the list settles and swapped in place.
 * Scrolling again cancels upgrades that have not finished.
 */
@Composable
private fun ThumbnailImage(item: MediaItem, contentScale: ContentScale, modifier: Modifier) {
    val context = LocalPlatformContext.current
    val loader = SingletonImageLoader.get(context)
    val settled = LocalThumbnailsSettled.current
    val base = remember(item.id, item.dateModified) { MediaThumbnail.of(item) }
    val scale = if (contentScale == ContentScale.Fit || contentScale == ContentScale.Inside) Scale.FIT else Scale.FILL
    val cell = remember { CellSize() }
    var sharp by remember(base) {
        mutableStateOf(loader.memoryCache?.get(MemoryCache.Key(base.sharpKey))?.image)
    }
    var wantsSharp by remember(base) { mutableStateOf(false) }

    val sized = modifier.onSizeChanged { size ->
        cell.size = size
        val shown = sharp
        if (shown != null && base.needsSharper(shown.width, shown.height, size.width, size.height, scale)) {
            wantsSharp = true
        }
    }
    val shown = sharp
    if (shown != null) {
        SharpImage(shown, contentScale, sized)
    } else {
        AsyncImage(
            model = base,
            contentDescription = null,
            contentScale = contentScale,
            modifier = sized,
            onSuccess = { state ->
                val image = state.result.image
                val size = cell.size
                wantsSharp = base.needsSharper(image.width, image.height, size.width, size.height, scale)
            },
        )
    }

    if (wantsSharp) {
        LaunchedEffect(base, scale) {
            snapshotFlow { settled.value }.collectLatest { ok ->
                if (!ok) return@collectLatest
                val size = cell.size
                if (size.width <= 0 || size.height <= 0) return@collectLatest
                val request = ImageRequest.Builder(context)
                    .data(base.copy(sharp = true))
                    .size(size.width, size.height)
                    .scale(scale)
                    .precision(Precision.INEXACT)
                    .build()
                val result = loader.execute(request)
                if (result is SuccessResult) sharp = result.image
                wantsSharp = false
            }
        }
    }
}

@Composable
private fun SharpImage(image: CoilImage, contentScale: ContentScale, modifier: Modifier) {
    val context = LocalPlatformContext.current
    val painter = remember(image) { image.asPainter(context) }
    Image(painter, contentDescription = null, contentScale = contentScale, modifier = modifier)
}

@Composable
internal fun MediaImage(item: MediaItem, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    LocalMediaImage.current(item, contentScale, modifier)
}
