package io.github.shovelcheco2.lume.feature.viewer

import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow as DropShadow
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.kyant.shapes.RoundedRectangle
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

// Measured on iOS 26 (IMG_0192, IMG_0235): 20×30 crops 3 apart, the current one square with 13 on each side.
private val ThumbHeight = 30.dp
private val ThumbWidth = 20.dp
private val ThumbGap = 3.dp
private val CurrentMargin = 10.dp
private val ThumbShape = RoundedRectangle(3.dp)

/**
 * Scrubbable strip of the whole list under the photo, as in iOS 26: thin rounded crops with the current item opened
 * up to a square and set apart by a gap. Follows the pager while it is swiped; dragging the strip drives the pager.
 * Widths are computed in the layout phase from the pager position, so swiping never recomposes the strip.
 */
@Composable
internal fun Filmstrip(
    items: LazyPagingItems<MediaItem>,
    pager: PagerState,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val h = with(density) { ThumbHeight.toPx() }
    val w = with(density) { ThumbWidth.toPx() }
    val gap = with(density) { ThumbGap.toPx() }
    val margin = with(density) { CurrentMargin.toPx() }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val placeholder = LumeTheme.colors.secondaryFill
    var scrubbing by remember { mutableStateOf(false) }
    val currentItems by rememberUpdatedState(items)

    val openWidth = h + 2 * margin
    fun widthAt(index: Int, position: Float): Float {
        val closeness = (1f - abs(position - index)).coerceIn(0f, 1f)
        return w + (openWidth - w) * closeness
    }
    fun pagerPosition(): Float = pager.currentPage + pager.currentPageOffsetFraction

    LaunchedEffect(list) {
        var dragging = false
        launch {
            list.interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is DragInteraction.Start -> { dragging = true; scrubbing = true }
                    is DragInteraction.Stop, is DragInteraction.Cancel -> dragging = false
                }
            }
        }
        snapshotFlow { list.isScrollInProgress }.collect { moving -> if (!moving && !dragging) scrubbing = false }
    }

    LaunchedEffect(pager, list) {
        snapshotFlow { if (scrubbing) null else pagerPosition() }.collect { p ->
            if (p == null || currentItems.itemCount == 0) return@collect
            val i = floor(p).toInt().coerceIn(0, currentItems.itemCount - 1)
            val f = p - i
            val wi = widthAt(i, p)
            val next = if (i + 1 < currentItems.itemCount) widthAt(i + 1, p) else w
            val x = wi / 2f + f * (wi / 2f + gap + next / 2f)
            list.requestScrollToItem(i, x.roundToInt())
        }
    }

    LaunchedEffect(pager, list) {
        snapshotFlow {
            if (!scrubbing) return@snapshotFlow null
            val info = list.layoutInfo
            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.firstOrNull { it.offset <= center && it.offset + it.size + gap >= center }?.index
        }.distinctUntilChanged().collect { index ->
            if (index != null && index != pager.currentPage) pager.requestScrollToPage(index)
        }
    }

    val label = stringResource(R.string.viewer_filmstrip)
    BoxWithConstraints(modifier.fillMaxWidth().height(ThumbHeight).semantics { contentDescription = label }) {
        val half = maxWidth / 2
        LazyRow(
            state = list,
            contentPadding = PaddingValues(start = half, end = half),
            horizontalArrangement = Arrangement.spacedBy(ThumbGap),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(ThumbHeight),
        ) {
            items(count = items.itemCount, key = items.itemKey { it.id }) { index ->
                val item = items[index]
                val itemLabel = stringResource(R.string.viewer_filmstrip_item, index + 1, items.itemCount)
                Box(
                    Modifier
                        .layout { measurable, _ ->
                            val p = pagerPosition()
                            val width = widthAt(index, p)
                            val closeness = (1f - abs(p - index)).coerceIn(0f, 1f)
                            val inner = (width - 2 * margin * closeness).roundToInt().coerceAtLeast(1)
                            val placeable = measurable.measure(Constraints.fixed(inner, h.roundToInt()))
                            layout(width.roundToInt(), h.roundToInt()) {
                                placeable.place(((width - inner) / 2f).roundToInt(), 0)
                            }
                        }
                        .semantics {
                            role = Role.Button
                            selected = index == pager.currentPage
                            contentDescription = itemLabel
                            onClick {
                                scope.launch { pager.animateScrollToPage(index) }
                                true
                            }
                        }
                        .pointerInput(index) {
                            detectTapGestures { scope.launch { pager.animateScrollToPage(index) } }
                        },
                ) {
                    Box(Modifier.clip(ThumbShape).background(placeholder), contentAlignment = Alignment.Center) {
                        if (item != null) {
                            // Fixed size so the decode does not restart while the cell opens and closes.
                            LocalViewerStill.current(
                                item,
                                ContentScale.Crop,
                                Modifier.requiredSize(ThumbHeight, ThumbHeight),
                            )
                        }
                    }
                    if (item != null) FilmstripBadge(item, Modifier.matchParentSize())
                }
            }
        }
    }
}

@Composable
private fun FilmstripBadge(item: MediaItem, modifier: Modifier) {
    val icon = when {
        item.isVideo -> LumeIcons.PlayFill
        item.motionPhoto != null || item.livePhotoVideo != null -> LumeIcons.Live
        else -> return
    }
    Box(modifier) {
        LumeIcon(
            icon,
            null,
            tint = Color.White,
            size = if (item.isVideo) 8.dp else 10.dp,
            modifier = Modifier
                .align(if (item.isVideo) Alignment.BottomStart else Alignment.TopStart)
                .padding(3.dp)
                .dropShadow(CircleShape, DropShadow(radius = 4.dp, color = Color.Black.copy(alpha = 0.35f))),
        )
    }
}
