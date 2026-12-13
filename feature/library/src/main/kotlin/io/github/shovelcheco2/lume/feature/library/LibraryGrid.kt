package io.github.shovelcheco2.lume.feature.library

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.MediaCell
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.roundToInt

@Composable
internal fun LibraryGrid(
    items: LazyPagingItems<MediaItem>,
    positionKey: String,
    aspectGrid: Boolean,
    selection: SelectionState,
    screen: LibraryScreenState,
    callbacks: LibraryCallbacks,
    contentPadding: PaddingValues,
    onOpen: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    openAtTop: Boolean = false,
    chromeTop: Dp? = null,
) {
    val gridState = screen.gridState
    val columns = screen.columns
    val formats = rememberLibraryFormats()
    val scope = rememberCoroutineScope()
    val photoLabel = stringResource(R.string.library_photo)
    val videoLabel = stringResource(R.string.library_video)
    val placeholder = LumeTheme.colors.secondaryFill
    val aspectBackground = LumeTheme.colors.background

    LaunchedEffect(positionKey, items.itemCount) {
        val count = items.itemCount
        if (count == 0) return@LaunchedEffect
        val anchor = screen.pendingAnchor
        screen.pendingAnchor = -1
        if (screen.positionedFor != positionKey) {
            gridState.scrollToItem(if (openAtTop) 0 else count - 1)
            screen.positionedFor = positionKey
        } else if (anchor in 0 until count) {
            gridState.centerOn(anchor)
        }
    }

    val cellPx = LocalWindowInfo.current.containerSize.width / columns
    LaunchedEffect(gridState, items, cellPx) {
        snapshotFlow {
            val visible = gridState.layoutInfo.visibleItemsInfo
            (visible.firstOrNull()?.index ?: 0) to (visible.lastOrNull()?.index ?: -1)
        }.collect { (first, last) ->
            callbacks.onVisibleRange(first, last, items.itemCount, cellPx) { i -> items.peek(i) }
        }
    }

    val selectionIds = rememberUpdatedState(selection.ids)
    val selecting = selection.active
    val onClick: (MediaItem) -> Unit = remember(selecting, callbacks, onOpen) {
        { item -> if (selecting) callbacks.toggle(item.id) else onOpen(item) }
    }
    val onLongClick: (MediaItem) -> Unit = remember(screen) {
        { item ->
            screen.contextTarget = ContextTarget(item, cellBounds(screen, item.id) ?: Rect.Zero)
            screen.contextExpanded = true
        }
    }

    val gap = gapFor(columns)
    val density = LocalDensity.current
    val gapPx = with(density) { gap.toPx() }
    val badgeBand = with(density) { BadgeBand.toPx() }
    val chromeTopPx = chromeTop?.let { with(density) { it.toPx() } }
    val settled = rememberScrollSettled(gridState)
    CompositionLocalProvider(LocalThumbnailsSettled provides settled) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(gap),
            modifier = modifier
                .fillMaxSize()
                .testTag("library_grid")
                .onGloballyPositioned { screen.gridWindowOffset = it.positionInWindow() }
                .pinchToChangeColumns(screen, scope)
                .then(if (selecting) Modifier.dragToSelect(gridState, items, selectionIds, callbacks, screen, chromeTopPx) else Modifier)
                .graphicsLayer {
                    val s = screen.pinchScale
                    scaleX = s
                    scaleY = s
                    val o = screen.pinchOrigin
                    transformOrigin = if (size.width > 0f) TransformOrigin(o.x / size.width, o.y / size.height) else TransformOrigin.Center
                    alpha = if (screen.positionedFor == positionKey || items.itemCount == 0) 1f else 0f
                },
        ) {
            items(
                count = items.itemCount,
                key = items.itemKey { it.id },
                contentType = items.itemContentType { "media" },
            ) { index ->
                val item = items[index]
                if (item == null) {
                    Box(Modifier.aspectRatio(1f).background(placeholder))
                } else {
                    MediaCell(
                        contentDescription = remember(item.id, item.dateTaken) {
                            (if (item.isVideo) videoLabel else photoLabel) + ", " + formats.day(item.dateTaken)
                        },
                        duration = if (item.isVideo) remember(item.durationMs) { formats.duration(item.durationMs) } else null,
                        isFavorite = item.isFavorite,
                        isLive = item.motionPhoto != null || item.livePhotoVideo != null,
                        selectionMode = selecting,
                        selected = selecting && item.id in selection.ids,
                        onClick = { onClick(item) },
                        onLongClick = if (selecting) null else ({ onLongClick(item) }),
                        badgeAlpha = { top -> gridState.badgeAlpha(index, columns, gapPx, badgeBand, top, chromeTopPx) },
                        modifier = Modifier.graphicsLayer { alpha = if (screen.viewerItemId == item.id) 0f else 1f },
                    ) {
                        if (aspectGrid) {
                            MediaImage(
                                item,
                                Modifier.fillMaxSize().background(aspectBackground),
                                ContentScale.Fit,
                            )
                        } else {
                            MediaImage(item, Modifier.fillMaxSize().background(placeholder))
                        }
                    }
                }
            }
        }
    }
    SelectionPeek(screen)
}

private val BadgeBand = 24.dp

/**
 * Badges of a cell sliding under the title bar fade out instead of peeking between its glass buttons: 0 once the
 * badge strip along that edge is above the bar, 1 once it is fully below. The bar ends at [chromeTop], or at the content
 * padding when the padding is the bar itself; under a hero image the padding is far taller than the bar left on screen.
 * Rows are uniform, so the cell's position follows from the first visible item without searching the visible list.
 */
private fun LazyGridState.badgeAlpha(
    index: Int,
    columns: Int,
    gapPx: Float,
    band: Float,
    top: Boolean,
    chromeTop: Float?,
): Float {
    val info = layoutInfo
    val first = info.visibleItemsInfo.firstOrNull() ?: return 1f
    val size = first.size.height
    val cellTop = info.beforeContentPadding + first.offset.y + (index / columns - first.index / columns) * (size + gapPx)
    val stripBottom = if (top) cellTop + band else cellTop + size
    return ((stripBottom - (chromeTop ?: info.beforeContentPadding.toFloat())) / band).coerceIn(0f, 1f)
}

internal suspend fun LazyGridState.centerOn(index: Int) {
    scrollToItem(index)
    val info = layoutInfo
    val cell = info.visibleItemsInfo.firstOrNull { it.index == index } ?: return
    val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2f
    scrollBy(cell.offset.y + cell.size.height / 2f - middle)
}

internal fun cellBounds(screen: LibraryScreenState, id: Long): Rect? {
    val info = screen.gridState.layoutInfo
    val cell = info.visibleItemsInfo.firstOrNull { it.key == id } ?: return null
    val origin = screen.gridWindowOffset
    val x = origin.x + cell.offset.x
    val y = origin.y + cell.offset.y + info.beforeContentPadding
    return Rect(x, y, x + cell.size.width, y + cell.size.height)
}

private fun LazyGridState.indexAt(point: Offset, exact: Boolean = false): Int? {
    val info = layoutInfo
    val y = point.y - info.beforeContentPadding
    var best: Int? = null
    var bestDistance = Float.MAX_VALUE
    for (cell in info.visibleItemsInfo) {
        val left = cell.offset.x.toFloat()
        val top = cell.offset.y.toFloat()
        val dx = maxOf(left - point.x, 0f, point.x - (left + cell.size.width))
        val dy = maxOf(top - y, 0f, y - (top + cell.size.height))
        val d = dx * dx + dy * dy
        if (d < bestDistance) {
            bestDistance = d
            best = cell.index
            if (d == 0f) break
        }
    }
    return if (exact && bestDistance > 0f) null else best
}

/**
 * Pinch changes the column count live. The grid layer follows the fingers; once the pinch passes halfway (in log
 * scale) to a neighbouring density the layout switches, the row under the pinch is placed where it was, and the
 * layer scale is rebased so nothing jumps. Release springs the layer back to 1.
 */
private fun Modifier.pinchToChangeColumns(screen: LibraryScreenState, scope: CoroutineScope): Modifier =
    pointerInput(screen) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var pinching = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.count { it.pressed }
                if (pressed == 0) break
                if (pressed < 2) continue
                if (!pinching) {
                    pinching = true
                    screen.pinchOrigin = event.calculateCentroid(useCurrent = true)
                    screen.pinchScale = 1f
                }
                val scale = screen.pinchScale * event.calculateZoom()
                val effective = screen.columns / scale
                val levels = screen.levels
                val level = nearestLevel(levels, effective, screen.columnsLevel)
                if (level != screen.columnsLevel) {
                    val oldColumns = screen.columns
                    switchLevel(screen, level, gapFor(levels[level]).toPx())
                    screen.pinchScale = (scale * levels[level] / oldColumns).coerceIn(MinScale, MaxScale)
                } else {
                    screen.pinchScale = scale.coerceIn(MinScale, MaxScale)
                }
                event.changes.forEach { it.consume() }
            }
            if (pinching) {
                val from = screen.pinchScale
                scope.launch {
                    animate(from, 1f, animationSpec = LumeMotion.smooth()) { v, _ -> screen.pinchScale = v }
                }
            }
        }
    }

private const val MinScale = 0.45f
private const val MaxScale = 2.2f

private fun nearestLevel(levels: IntArray, effective: Float, current: Int): Int {
    fun distance(level: Int) = abs(ln(effective / levels[level]))
    var best = current
    for (i in levels.indices) if (distance(i) < distance(best)) best = i
    return if (best != current && distance(best) + 0.1f < distance(current)) best else current
}

private fun switchLevel(screen: LibraryScreenState, level: Int, gapPx: Float) {
    val state = screen.gridState
    val info = state.layoutInfo
    val focus = screen.pinchOrigin
    val anchor = state.indexAt(focus)
    val newColumns = screen.levels[level]
    screen.columnsLevel = level
    if (anchor == null) return
    val cell = info.visibleItemsInfo.first { it.index == anchor }
    val y = focus.y - info.beforeContentPadding
    val fraction = ((y - cell.offset.y) / cell.size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
    val width = info.viewportSize.width
    val newCell = (width - gapPx * (newColumns - 1)) / newColumns
    val rowHeight = newCell + gapPx
    val targetTop = y - fraction * newCell
    val row = anchor / newColumns
    val rowsAbove = ceil(targetTop / rowHeight).toInt().coerceAtLeast(0)
    val firstRow = (row - rowsAbove).coerceAtLeast(0)
    val offset = ((row - firstRow) * rowHeight - targetTop).roundToInt().coerceAtLeast(0)
    state.requestScrollToItem(firstRow * newColumns, offset)
}

private fun Modifier.dragToSelect(
    gridState: LazyGridState,
    items: LazyPagingItems<MediaItem>,
    selection: State<Set<Long>>,
    callbacks: LibraryCallbacks,
    screen: LibraryScreenState,
    chromeTop: Float?,
): Modifier = pointerInput(items, callbacks, screen, chromeTop) {
    val edge = 72.dp.toPx()
    val maxSpeed = 22.dp.toPx()
    coroutineScope {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val start = gridState.indexAt(down.position) ?: return@awaitEachGesture
            var horizontal = false
            var held = true
            val slop = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                awaitTouchSlopOrCancellation(down.id) { change, over ->
                    if (abs(over.x) > abs(over.y)) {
                        horizontal = true
                        change.consume()
                    }
                }.also { held = false }
            }
            if (held) {
                holdToPeek(gridState, items, screen, down.id, down.position)
                return@awaitEachGesture
            }
            if (slop == null || !horizontal) return@awaitEachGesture
            val base = selection.value
            val startId = if (start < items.itemCount) items.peek(start)?.id else null
            val select = startId == null || startId !in base
            var pointer = slop.position
            var current = -1
            fun update() {
                val index = gridState.indexAt(pointer) ?: return
                if (index != current) {
                    current = index
                    callbacks.selectRange(base, start, index, select)
                }
            }
            update()
            val autoScroll = launch {
                while (isActive) {
                    val info = gridState.layoutInfo
                    val top = (chromeTop ?: info.beforeContentPadding.toFloat()) + edge
                    val bottom = size.height - info.afterContentPadding - edge
                    val speed = when {
                        pointer.y < top -> -maxSpeed * ((top - pointer.y) / edge).coerceIn(0f, 1f)
                        pointer.y > bottom -> maxSpeed * ((pointer.y - bottom) / edge).coerceIn(0f, 1f)
                        else -> 0f
                    }
                    if (speed != 0f) {
                        gridState.scrollBy(speed)
                        update()
                    }
                    withFrameNanos { }
                }
            }
            drag(slop.id) { change ->
                pointer = change.position
                update()
                change.consume()
            }
            autoScroll.cancel()
        }
    }
}

/**
 * Shows the cell under [position] enlarged until the finger lifts. Every event is consumed on the way down, before
 * the cell and the grid see it, so the release does not toggle the cell and moving does not scroll.
 */
private suspend fun AwaitPointerEventScope.holdToPeek(
    gridState: LazyGridState,
    items: LazyPagingItems<MediaItem>,
    screen: LibraryScreenState,
    pointerId: PointerId,
    position: Offset,
) {
    val index = gridState.indexAt(position, exact = true) ?: return
    val item = if (index < items.itemCount) items.peek(index) else null
    if (item == null) return
    screen.peekTarget = ContextTarget(item, cellBounds(screen, item.id) ?: return)
    screen.peekExpanded = true
    try {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
            change.consume()
            if (!change.pressed) break
        }
    } finally {
        screen.peekExpanded = false
    }
}
