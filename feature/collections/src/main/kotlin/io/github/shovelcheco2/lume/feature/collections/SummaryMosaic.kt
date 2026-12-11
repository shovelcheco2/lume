package io.github.shovelcheco2.lume.feature.collections

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.media.memories.SummaryTile
import io.github.shovelcheco2.lume.core.media.memories.TileSize
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.feature.library.LocalMediaImage
import io.github.shovelcheco2.lume.feature.library.rememberLibraryFormats

@Immutable
internal sealed interface SummaryBlock {
    data class Row(val items: List<MediaItem>) : SummaryBlock

    data class Feature(val large: MediaItem, val small: List<MediaItem>, val largeOnLeft: Boolean) : SummaryBlock
}

/**
 * Packs [tiles] into bands of three columns: a large tile takes two by two cells next to two small ones, the side
 * alternating from band to band as in iOS; the rest fill rows of three. A large tile that would start in the middle
 * of a row moves ahead of the small ones before it (a step of one or two places), and one without two small tiles
 * after it is drawn small, so no band has holes but the last.
 */
internal fun summaryBlocks(tiles: List<SummaryTile>): List<SummaryBlock> {
    val queue = tiles.toMutableList()
    val blocks = mutableListOf<SummaryBlock>()
    var leftNext = false
    while (queue.isNotEmpty()) {
        val ahead = queue.take(3)
        val largeAt = ahead.indexOfFirst { it.size == TileSize.Large }
        if (largeAt >= 0 && ahead.size == 3) {
            val large = queue.removeAt(largeAt)
            val small = listOf(queue.removeAt(0), queue.removeAt(0)).map { it.item }
            blocks += SummaryBlock.Feature(large.item, small, largeOnLeft = leftNext)
            leftNext = !leftNext
        } else {
            blocks += SummaryBlock.Row(ahead.map { it.item })
            repeat(ahead.size) { queue.removeAt(0) }
        }
    }
    return blocks
}

internal fun List<SummaryBlock>.orderedItems(): List<MediaItem> = flatMap { block ->
    when (block) {
        is SummaryBlock.Row -> block.items
        is SummaryBlock.Feature -> listOf(block.large) + block.small
    }
}

@Composable
internal fun SummaryMosaic(
    blocks: List<SummaryBlock>,
    onOpen: (MediaItem) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val cell = (maxWidth - SummaryGap * 2) / 3
        LazyColumn(
            state = state,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(SummaryGap),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(blocks, key = { _, b -> b.key() }) { _, block ->
                when (block) {
                    is SummaryBlock.Row -> Row(horizontalArrangement = Arrangement.spacedBy(SummaryGap)) {
                        block.items.forEach { SummaryCell(it, cell, onOpen) }
                    }
                    is SummaryBlock.Feature -> Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SummaryGap),
                    ) {
                        val big = cell * 2 + SummaryGap
                        val column = @Composable {
                            Column(verticalArrangement = Arrangement.spacedBy(SummaryGap)) {
                                block.small.forEach { SummaryCell(it, cell, onOpen) }
                            }
                        }
                        if (block.largeOnLeft) {
                            SummaryCell(block.large, big, onOpen)
                            column()
                        } else {
                            column()
                            SummaryCell(block.large, big, onOpen)
                        }
                    }
                }
            }
        }
    }
}

internal fun LazyListState.scrolledFromTop(restPx: Float): Float =
    if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset.toFloat() else restPx + firstVisibleItemScrollOffset

@Composable
private fun SummaryCell(item: MediaItem, side: Dp, onOpen: (MediaItem) -> Unit) {
    val image = LocalMediaImage.current
    val formats = rememberLibraryFormats()
    val kind = stringResource(if (item.isVideo) R.string.add_photos_video else R.string.add_photos_photo)
    val label = kind + ", " + formats.day(item.dateTaken)
    Box(
        Modifier
            .size(side)
            .background(LumeTheme.colors.secondaryFill)
            .clickable(role = Role.Image, onClick = remember(item.id, onOpen) { { onOpen(item) } })
            .semantics { contentDescription = label },
    ) {
        image(item, ContentScale.Crop, Modifier.fillMaxSize())
    }
}

private fun SummaryBlock.key(): Long = when (this) {
    is SummaryBlock.Row -> items.first().id
    is SummaryBlock.Feature -> large.id
}

private val SummaryGap: Dp = 2.dp
