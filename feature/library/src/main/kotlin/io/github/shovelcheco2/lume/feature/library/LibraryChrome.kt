package io.github.shovelcheco2.lume.feature.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import com.kyant.shapes.Capsule
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassAction
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassActionButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassActionGroup
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCapsuleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassSegmentedCapsule
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassTabBar
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassTabItem
import io.github.shovelcheco2.lume.core.designsystem.chrome.LargeTitleTopBar
import io.github.shovelcheco2.lume.core.designsystem.chrome.rememberLargeTitleScroll
import io.github.shovelcheco2.lume.core.designsystem.components.ContextMenuPopup
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.PopoverAnchor
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.permission.MediaPermissionState

@Composable
fun LibraryTopBar(
    ui: LibraryUiState,
    selection: SelectionState,
    items: LazyPagingItems<MediaItem>,
    screen: LibraryScreenState,
    callbacks: LibraryCallbacks,
    onManageAccess: () -> Unit,
    modifier: Modifier = Modifier,
    onSlideshow: ((Collection<Long>) -> Unit)? = null,
) {
    if (ui.permission == MediaPermissionState.Denied) return
    val formats = rememberLibraryFormats()
    val count = countText(ui, formats)
    val view = screen.view
    val overMedia = view == LibraryView.ALL && ui.count != 0

    val grid = screen.gridState
    // Derived down to the text itself: the visible range moves every few frames during a fling, the date rarely,
    // and only a different text should recompose the bar.
    val topDate by remember(grid, items, formats, screen) {
        derivedStateOf {
            if (screen.atNewestEnd) return@derivedStateOf null
            val top = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.offset.y + it.size.height > 0 }
                ?: return@derivedStateOf null
            items.peekOrNull(top.index)?.let { formats.shortDay(it.dateTaken) }
        }
    }
    val subtitle = if (view == LibraryView.ALL && topDate != null) topDate else count

    val listScroll = when (view) {
        LibraryView.YEARS -> rememberLargeTitleScroll(screen.yearsState)
        LibraryView.MONTHS -> rememberLargeTitleScroll(screen.monthsState)
        LibraryView.ALL -> null
    }

    Column(modifier.fillMaxWidth()) {
        LargeTitleTopBar(
            title = stringResource(R.string.library_title),
            subtitle = subtitle ?: " ",
            overMedia = overMedia,
            scroll = listScroll,
        ) {
            if (selection.active) {
                if (onSlideshow != null) {
                    GlassCircleButton(
                        icon = LumeIcons.PlayFill,
                        contentDescription = stringResource(R.string.library_slideshow),
                        onClick = { onSlideshow(selection.ids) },
                        overMedia = overMedia,
                        enabled = selection.ids.size >= 2,
                        iconSize = 18.dp,
                    )
                }
                GlassCapsuleButton(
                    stringResource(R.string.library_cancel),
                    onClick = callbacks::endSelection,
                    overMedia = overMedia,
                )
            } else {
                FilterButton(ui, screen, callbacks, overMedia)
                if (view == LibraryView.ALL && ui.count != 0) {
                    GlassCapsuleButton(
                        stringResource(R.string.library_select),
                        onClick = callbacks::startSelection,
                        overMedia = overMedia,
                    )
                }
            }
        }
        if (ui.permission == MediaPermissionState.Partial && !selection.active) {
            GlassCapsuleButton(
                text = stringResource(R.string.library_limited) + " · " + stringResource(R.string.library_limited_manage),
                onClick = onManageAccess,
                overMedia = overMedia,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp),
            )
        }
    }
}

private fun LazyPagingItems<MediaItem>.peekOrNull(index: Int): MediaItem? =
    if (index in 0 until itemCount) peek(index) else null

@Composable
private fun FilterButton(ui: LibraryUiState, screen: LibraryScreenState, callbacks: LibraryCallbacks, overMedia: Boolean) {
    val sections = filterSections(ui, screen, callbacks)
    LumeMenuBox(
        expanded = screen.filterMenuOpen,
        onDismissRequest = { screen.filterMenuOpen = false },
        sections = sections,
    ) {
        GlassCircleButton(
            icon = LumeIcons.Filter,
            contentDescription = stringResource(R.string.library_filter),
            onClick = { screen.filterMenuOpen = true },
            overMedia = overMedia,
            iconTint = if (ui.filter != LibraryFilter.ALL) LumeTheme.colors.tint else Color.Unspecified,
        )
    }
}

@Composable
fun filterSections(
    ui: LibraryUiState,
    screen: LibraryScreenState,
    callbacks: LibraryCallbacks,
    showNotInAnyAlbum: Boolean = true,
): List<LumeMenuSection> {
    val sortAdded = stringResource(R.string.library_sort_added)
    val sortCaptured = stringResource(R.string.library_sort_captured)
    val filterTitle = stringResource(R.string.library_filter_section)
    val all = stringResource(R.string.library_filter_all)
    val favorites = stringResource(R.string.library_filter_favorites)
    val edited = stringResource(R.string.library_filter_edited)
    val photos = stringResource(R.string.library_filter_photos)
    val videos = stringResource(R.string.library_filter_videos)
    val screenshots = stringResource(R.string.library_filter_screenshots)
    val noAlbum = stringResource(R.string.library_filter_no_album)
    val viewTitle = stringResource(R.string.library_view_section)
    val zoomIn = stringResource(R.string.library_zoom_in)
    val zoomOut = stringResource(R.string.library_zoom_out)
    val aspect = stringResource(R.string.library_aspect_grid)
    val show = stringResource(R.string.library_show)
    val inGrid = screen.view == LibraryView.ALL
    fun filterItem(label: String, filter: LibraryFilter, icon: ImageVector) =
        LumeMenuItem(label, icon, checked = ui.filter == filter) { callbacks.setFilter(filter) }
    fun unsupported(label: String, icon: ImageVector) = LumeMenuItem(label, icon, enabled = false)
    val filterMenu = listOf(
        LumeMenuSection(listOf(filterItem(all, LibraryFilter.ALL, LumeIcons.Grid3x3Fill))),
        LumeMenuSection(
            listOfNotNull(
                filterItem(favorites, LibraryFilter.FAVORITES, LumeIcons.Heart),
                unsupported(edited, LumeIcons.Adjust),
                filterItem(photos, LibraryFilter.PHOTOS, LumeIcons.Photo),
                filterItem(videos, LibraryFilter.VIDEOS, LumeIcons.Video),
                filterItem(screenshots, LibraryFilter.SCREENSHOTS, LumeIcons.Screenshot),
                if (showNotInAnyAlbum) filterItem(noAlbum, LibraryFilter.NOT_IN_ANY_ALBUM, LumeIcons.CollectionsSlash) else null,
            ),
        ),
    )
    val viewMenu = listOf(
        LumeMenuSection(
            listOf(
                LumeMenuItem(zoomIn, LumeIcons.ZoomIn, enabled = inGrid && screen.columnsLevel > 0, dismissOnClick = false) {
                    screen.zoomIn()
                },
                LumeMenuItem(
                    zoomOut,
                    LumeIcons.ZoomOut,
                    enabled = inGrid && screen.columnsLevel < ColumnLevels.lastIndex,
                    dismissOnClick = false,
                ) { screen.zoomOut() },
                LumeMenuItem(aspect, LumeIcons.AspectRatio, checked = ui.aspectGrid) {
                    callbacks.setAspectGrid(!ui.aspectGrid)
                },
            ),
        ),
        LumeMenuSection(
            title = show,
            items = listOf(
                LumeMenuItem(screenshots, LumeIcons.Screenshot, checked = ui.showScreenshots) {
                    callbacks.setShowScreenshots(!ui.showScreenshots)
                },
            ),
        ),
    )
    return listOf(
        LumeMenuSection(
            listOf(
                LumeMenuItem(sortAdded, checked = ui.sort == LibrarySort.ADDED) { callbacks.setSort(LibrarySort.ADDED) },
                LumeMenuItem(sortCaptured, checked = ui.sort == LibrarySort.CAPTURED) { callbacks.setSort(LibrarySort.CAPTURED) },
            ),
        ),
        LumeMenuSection(
            listOf(
                LumeMenuItem(filterTitle, submenu = filterMenu),
                LumeMenuItem(viewTitle, submenu = viewMenu),
            ),
        ),
    )
}

@Immutable
class LibraryBarModel(
    val compact: Boolean,
    val view: LibraryView,
    val onView: (LibraryView) -> Unit,
    val onShowNewest: () -> Unit,
)

private val CompactHeight = 48.dp
private val SegmentTags = listOf("segment_years", "segment_months", "segment_all")

@Composable
fun LibraryBottomBar(
    tabs: List<GlassTabItem>,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onSearch: () -> Unit,
    library: LibraryBarModel?,
    modifier: Modifier = Modifier,
) {
    val searchLabel = stringResource(R.string.library_search)
    val compact = library != null && library.compact
    AnimatedContent(
        targetState = compact,
        transitionSpec = {
            (fadeIn(LumeMotion.smooth()) + scaleIn(LumeMotion.bouncy(), initialScale = 0.92f)) togetherWith
                (fadeOut(LumeMotion.snappy()) + scaleOut(LumeMotion.smooth(), targetScale = 0.92f))
        },
        contentAlignment = Alignment.BottomCenter,
        label = "bottomBar",
        modifier = modifier.fillMaxWidth(),
    ) { isCompact ->
        if (!isCompact || library == null) {
            GlassTabBar(
                items = tabs,
                selectedIndex = selectedTab,
                onSelect = onSelectTab,
                searchIcon = LumeIcons.Search,
                searchContentDescription = searchLabel,
                onSearch = onSearch,
            )
        } else {
            val segments = listOf(
                stringResource(R.string.library_years),
                stringResource(R.string.library_months),
                stringResource(R.string.library_all),
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets(bottom = 12.dp)))
                    .padding(horizontal = 22.dp)
                    .padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassCircleButton(
                    icon = LumeIcons.LibraryFill,
                    contentDescription = tabs.getOrNull(0)?.label,
                    onClick = library.onShowNewest,
                    size = CompactHeight,
                    iconSize = 22.dp,
                    iconTint = LumeTheme.colors.tint,
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    GlassSegmentedCapsule(
                        segments = segments,
                        selectedIndex = library.view.ordinal,
                        onSelect = { library.onView(LibraryView.entries[it]) },
                        height = CompactHeight,
                        segmentTags = SegmentTags,
                    )
                }
                GlassCircleButton(
                    icon = LumeIcons.Search,
                    contentDescription = searchLabel,
                    onClick = onSearch,
                    size = CompactHeight,
                    iconSize = 22.dp,
                )
            }
        }
    }
}

@Composable
fun LibrarySelectionBar(
    selection: SelectionState,
    callbacks: LibraryCallbacks,
    allFavorite: Boolean,
    modifier: Modifier = Modifier,
) {
    val ids = selection.ids
    val any = ids.isNotEmpty()
    val colors = LumeTheme.colors
    val label = if (any) {
        pluralStringResource(R.plurals.library_selected, ids.size, rememberLibraryFormats().number(ids.size))
    } else {
        stringResource(R.string.library_select_items)
    }
    val share = GlassAction(LumeIcons.Share, stringResource(R.string.library_share), { callbacks.share(ids) }, enabled = any)
    val favorite = GlassAction(
        if (allFavorite && any) LumeIcons.HeartFill else LumeIcons.Heart,
        stringResource(if (allFavorite && any) R.string.library_unfavorite else R.string.library_favorite),
        { callbacks.favorite(ids, !(allFavorite && any)) },
        enabled = any,
    )
    val hide = GlassAction(LumeIcons.EyeSlash, stringResource(R.string.library_hide), { callbacks.hide(ids) }, enabled = any)
    val trash = GlassAction(LumeIcons.Trash, stringResource(R.string.library_delete), { callbacks.trash(ids) }, enabled = any)
    Row(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets(bottom = 12.dp)))
            .padding(horizontal = 16.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlassActionButton(share)
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            BasicText(
                label,
                style = LumeTheme.typography.subheadline.copy(color = colors.label, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .lumeGlass({ Capsule() }, GlassStyle.Control)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }
        GlassActionGroup(listOf(favorite, hide, trash))
    }
}
