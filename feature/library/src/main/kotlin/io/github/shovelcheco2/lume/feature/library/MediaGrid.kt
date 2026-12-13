package io.github.shovelcheco2.lume.feature.library

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.paging.compose.LazyPagingItems
import io.github.shovelcheco2.lume.core.media.model.MediaItem

@Composable
fun MediaGrid(
    items: LazyPagingItems<MediaItem>,
    positionKey: String,
    selection: SelectionState,
    screen: LibraryScreenState,
    callbacks: LibraryCallbacks,
    contentPadding: PaddingValues,
    onOpen: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    openAtTop: Boolean = false,
    aspectGrid: Boolean = false,
    chromeTop: Dp? = null,
) {
    LibraryGrid(items, positionKey, aspectGrid, selection, screen, callbacks, contentPadding, onOpen, modifier, openAtTop, chromeTop)
}

fun LibraryScreenState.scrolledFromTop(): Float {
    val info = gridState.layoutInfo
    val first = info.visibleItemsInfo.firstOrNull() ?: return 0f
    val gap = (info.mainAxisItemSpacing).toFloat()
    val row = first.index / columns
    return row * (first.size.height + gap) - first.offset.y
}

fun LibraryScreenState.cellBoundsOf(id: Long): Rect? = cellBounds(this, id)

fun LibraryScreenState.visibleIndexOf(id: Long): Int? =
    gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id }?.index

suspend fun LibraryScreenState.reveal(index: Int) {
    if (index < 0 || index >= gridState.layoutInfo.totalItemsCount) return
    if (gridState.layoutInfo.visibleItemsInfo.any { it.index == index }) return
    gridState.centerOn(index)
}
