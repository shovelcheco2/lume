package io.github.shovelcheco2.lume.feature.library

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import kotlinx.coroutines.flow.drop
import kotlin.math.abs

internal val ColumnLevels = intArrayOf(3, 5, 9, 13)

private const val GridPrefs = "grid"

const val LibraryLevelKey = "library_level"
const val CollectionLevelKey = "collection_level"

internal val LandscapeColumnLevels = intArrayOf(6, 9, 15, 21)

internal fun gapFor(columns: Int): Dp = if (columns <= 5) 1.5.dp else 1.dp

internal fun positionKey(filter: LibraryFilter, sort: LibrarySort): String = filter.name + "/" + sort.name

internal data class ContextTarget(val item: MediaItem, val bounds: Rect)

@Stable
class LibraryScreenState internal constructor(
    val gridState: LazyGridState,
    val yearsState: LazyListState,
    val monthsState: LazyListState,
    initialView: LibraryView,
    initialLevel: Int,
    landscape: Boolean,
    restored: Restored? = null,
) {
    var view by mutableStateOf(initialView)
    var columnsLevel by mutableIntStateOf(initialLevel)
    internal var landscape by mutableStateOf(landscape)
    internal val levels: IntArray get() = if (landscape) LandscapeColumnLevels else ColumnLevels
    val columns: Int get() = levels[columnsLevel]

    private val nearNewestEnd by derivedStateOf { gridState.isNearEnd() }

    val atNewestEnd: Boolean get() = positionedFor == null || nearNewestEnd

    val barCompact: Boolean get() = view != LibraryView.ALL || !atNewestEnd
    var filterMenuOpen by mutableStateOf(false)

    internal var contextTarget by mutableStateOf<ContextTarget?>(null)
    internal var contextExpanded by mutableStateOf(false)

    internal var peekTarget by mutableStateOf<ContextTarget?>(null)
    internal var peekExpanded by mutableStateOf(false)

    internal var pinchScale by mutableFloatStateOf(1f)
    internal var pinchOrigin by mutableStateOf(Offset.Zero)

    internal var positionedFor by mutableStateOf(restored?.positionedFor)
    internal var yearsPositioned = restored?.yearsPositioned ?: false
    internal var monthsPositioned = restored?.monthsPositioned ?: false

    /**
     * Grid item that sat at the middle of the screen before recreation (rotation, process death), to be centered
     * again once the grid is laid out with its new column count; -1 when there is none.
     */
    internal var pendingAnchor = restored?.anchor ?: -1
    internal var gridWindowOffset = Offset.Zero

    var viewerItemId by mutableStateOf<Long?>(null)

    fun zoomIn() {
        if (columnsLevel > 0) columnsLevel--
    }

    fun zoomOut() {
        if (columnsLevel < ColumnLevels.lastIndex) columnsLevel++
    }

    suspend fun showNewest() {
        view = LibraryView.ALL
        val count = gridState.layoutInfo.totalItemsCount
        if (count > 0) gridState.animateScrollToItem(count - 1)
    }

    internal class Restored(
        val positionedFor: String?,
        val yearsPositioned: Boolean,
        val monthsPositioned: Boolean,
        val anchor: Int,
    )

    internal companion object {
        fun saver(
            grid: LazyGridState,
            years: LazyListState,
            months: LazyListState,
            landscape: () -> Boolean,
        ): Saver<LibraryScreenState, Any> = listSaver(
            save = {
                listOf(
                    it.view.ordinal,
                    it.columnsLevel,
                    it.positionedFor,
                    it.yearsPositioned,
                    it.monthsPositioned,
                    if (it.view == LibraryView.ALL) grid.centerIndex() else -1,
                )
            },
            restore = {
                LibraryScreenState(
                    grid,
                    years,
                    months,
                    initialView = LibraryView.entries.getOrNull((it.getOrNull(0) as? Number)?.toInt() ?: 0) ?: LibraryView.ALL,
                    initialLevel = (it.getOrNull(1) as? Number)?.toInt() ?: 0,
                    landscape = landscape(),
                    restored = Restored(
                        positionedFor = it.getOrNull(2) as? String,
                        yearsPositioned = it.getOrNull(3) as? Boolean ?: false,
                        monthsPositioned = it.getOrNull(4) as? Boolean ?: false,
                        anchor = (it.getOrNull(5) as? Number)?.toInt() ?: -1,
                    ),
                )
            },
        )
    }
}

internal fun LazyGridState.isNearEnd(): Boolean {
    if (!canScrollForward) return true
    val info = layoutInfo
    val last = info.visibleItemsInfo.lastOrNull() ?: return true
    if (last.index < info.totalItemsCount - 1) return false
    val hidden = last.offset.y + last.size.height - (info.viewportEndOffset - info.afterContentPadding)
    return hidden <= last.size.height / 2
}

internal fun LazyGridState.centerIndex(): Int {
    val info = layoutInfo
    val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2
    return info.visibleItemsInfo.minByOrNull { abs(it.offset.y + it.size.height / 2 - middle) }?.index ?: -1
}

/**
 * [levelKey] names the grid whose zoom level survives leaving the screen and closing the app (the library, or all
 * collections together); null keeps it only for the life of the screen.
 */
@Composable
fun rememberLibraryScreenState(
    initialView: LibraryView = LibraryView.ALL,
    initialLevel: Int = 0,
    levelKey: String? = null,
): LibraryScreenState {
    val grid = rememberLazyGridState()
    val years = rememberLazyListState()
    val months = rememberLazyListState()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val prefs = LocalContext.current.applicationContext.getSharedPreferences(GridPrefs, Context.MODE_PRIVATE)
    val state = rememberSaveable(saver = LibraryScreenState.saver(grid, years, months) { landscape }) {
        val level = levelKey?.let { prefs.getInt(it, initialLevel) }?.coerceIn(0, ColumnLevels.lastIndex) ?: initialLevel
        LibraryScreenState(grid, years, months, initialView, level, landscape)
    }
    if (levelKey != null) {
        LaunchedEffect(state, levelKey) {
            snapshotFlow { state.columnsLevel }.drop(1).collect { prefs.edit().putInt(levelKey, it).apply() }
        }
    }
    if (state.landscape != landscape) {
        if (state.view == LibraryView.ALL) state.pendingAnchor = grid.centerIndex()
        state.landscape = landscape
    }
    return state
}
