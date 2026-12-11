package io.github.shovelcheco2.lume.feature.collections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.PushedTopBar as DsPushedTopBar
import io.github.shovelcheco2.lume.core.designsystem.chrome.ScrollEdgeEffect
import io.github.shovelcheco2.lume.core.designsystem.components.ContextMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.InsetGroup
import io.github.shovelcheco2.lume.core.designsystem.components.LumeListRow
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.components.internal.pressable
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.collections.CollectionSection

@Composable
internal fun PushedTopBar(
    title: String,
    scrolledPx: () -> Float,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    DsPushedTopBar(title, scrolledPx, onBack, modifier, stringResource(R.string.detail_back), actions)
}

@Composable
private fun LargeTitle(title: String) {
    BasicText(
        title,
        style = LumeTheme.typography.largeTitle.copy(color = LumeTheme.colors.label),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 10.dp).semantics { heading() },
    )
}

private fun LazyGridState.scrolledPx(): Float =
    if (firstVisibleItemIndex > 0) Float.MAX_VALUE else firstVisibleItemScrollOffset.toFloat()

@Composable
internal fun CollectionsSectionRoute(
    section: CollectionSection,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    viewModel: CollectionsViewModel = hiltViewModel(),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    var alert by rememberSaveable(stateSaver = AlbumAlertSaver) { mutableStateOf<AlbumAlert?>(null) }
    val open: (String) -> Unit = { onNavigate(CollectionsRoutes.forKey(it)) }
    val title = sectionTitle(section)
    when (section) {
        CollectionSection.PEOPLE -> PeopleGridScreen(
            title = title,
            people = ui.people,
            pinnedPeople = ui.pinnedPeople,
            pending = ui.peoplePending,
            callbacks = viewModel,
            onAlert = { alert = it },
            onBack = onBack,
            open = open,
        )
        CollectionSection.MEDIA_TYPES, CollectionSection.UTILITIES -> PillListScreen(
            title,
            if (section == CollectionSection.MEDIA_TYPES) ui.mediaTypes else ui.utilities,
            onBack,
            open,
        )
        else -> TileGridScreen(
            title = title,
            tiles = when (section) {
                CollectionSection.PINNED -> ui.pinned
                CollectionSection.ALBUMS -> ui.albums
                CollectionSection.RECENT_DAYS -> ui.recentDays
                CollectionSection.TRIPS -> ui.trips
                else -> emptyList()
            },
            onBack = onBack,
            open = open,
            menu = { tile -> tileMenu(tile, inPinned = section == CollectionSection.PINNED, viewModel) { alert = it } },
            onNewAlbum = if (section == CollectionSection.ALBUMS) ({ alert = AlbumAlert.NewAlbum() }) else null,
            onNewFolder = if (section == CollectionSection.ALBUMS) ({ alert = AlbumAlert.NewFolder() }) else null,
            emptyText = when (section) {
                CollectionSection.MEMORIES -> stringResource(R.string.memories_empty_body)
                CollectionSection.PEOPLE -> stringResource(R.string.people_empty_body)
                CollectionSection.TRIPS -> stringResource(R.string.trips_empty)
                else -> stringResource(R.string.section_empty)
            },
        )
    }
    AlbumAlertHost(alert, onDismiss = { alert = null }, callbacks = viewModel)
}

@Composable
internal fun CollectionsFolderRoute(
    folderId: Long,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    viewModel: CollectionsViewModel = hiltViewModel(),
) {
    val tiles by remember(folderId) { viewModel.folder(folderId) }.collectAsStateWithLifecycle(emptyList())
    val title by remember(folderId) { viewModel.folderTitle(folderId) }.collectAsStateWithLifecycle(null)
    var alert by rememberSaveable(stateSaver = AlbumAlertSaver) { mutableStateOf<AlbumAlert?>(null) }
    TileGridScreen(
        title = title ?: stringResource(R.string.folder_label),
        tiles = tiles,
        onBack = onBack,
        open = { onNavigate(CollectionsRoutes.forKey(it)) },
        menu = { tile -> tileMenu(tile, inPinned = false, viewModel) { alert = it } },
        onNewAlbum = { alert = AlbumAlert.NewAlbum(folderId) },
        onNewFolder = { alert = AlbumAlert.NewFolder(folderId) },
        emptyText = stringResource(R.string.section_empty),
    )
    AlbumAlertHost(alert, onDismiss = { alert = null }, callbacks = viewModel)
}

@Composable
internal fun CollectionsPlacesRoute(
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    viewModel: CollectionsViewModel = hiltViewModel(),
) {
    val places by viewModel.places.collectAsStateWithLifecycle()
    TileGridScreen(
        title = stringResource(R.string.smart_map),
        tiles = places.orEmpty(),
        onBack = onBack,
        open = { onNavigate(CollectionsRoutes.forKey(it)) },
        menu = { emptyList() },
        onNewAlbum = null,
        onNewFolder = null,
        emptyText = if (places == null) "" else stringResource(R.string.places_empty),
    )
}

@Composable
internal fun TileGridScreen(
    title: String,
    tiles: List<CollectionTile>,
    onBack: () -> Unit,
    open: (String) -> Unit,
    menu: @Composable (CollectionTile) -> List<LumeMenuSection>,
    onNewAlbum: (() -> Unit)?,
    onNewFolder: (() -> Unit)?,
    emptyText: String,
    gridState: LazyGridState = rememberLazyGridState(),
) {
    val colors = LumeTheme.colors
    val status = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var addOpen by remember { mutableStateOf(false) }
    GlassBackdropHost(
        content = { m ->
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = gridState,
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = status + TitleRowHeight, bottom = nav + 32.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = m.fillMaxSize().background(colors.background),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "title") {
                    LargeTitleNoMargin(title)
                }
                if (tiles.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                        BasicText(
                            emptyText,
                            style = LumeTheme.typography.body.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
                            modifier = Modifier.fillMaxWidth().padding(top = 80.dp, start = 20.dp, end = 20.dp),
                        )
                    }
                }
                items(tiles, key = { it.key }) { tile -> GridTile(tile, menu(tile)) { open(tile.key) } }
            }
        },
        chrome = {
            PushedTopBar(title, scrolledPx = { gridState.scrolledPx() }, onBack = onBack) {
                if (onNewAlbum != null) {
                    LumeMenuBox(
                        expanded = addOpen,
                        onDismissRequest = { addOpen = false },
                        sections = listOf(
                            LumeMenuSection(
                                listOfNotNull(
                                    LumeMenuItem(stringResource(R.string.album_new), LumeIcons.AddToAlbum, onClick = onNewAlbum),
                                    onNewFolder?.let { LumeMenuItem(stringResource(R.string.folder_new), LumeIcons.Folder, onClick = it) },
                                ),
                            ),
                        ),
                    ) {
                        GlassCircleButton(LumeIcons.Plus, stringResource(R.string.album_new), { addOpen = true })
                    }
                }
            }
        },
    )
}

@Composable
private fun LargeTitleNoMargin(title: String) {
    BasicText(
        title,
        style = LumeTheme.typography.largeTitle.copy(color = LumeTheme.colors.label),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 2.dp).semantics { heading() },
    )
}

@Composable
private fun GridTile(tile: CollectionTile, menu: List<LumeMenuSection>, onClick: () -> Unit) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val cover: @Composable () -> Unit = {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedRectangle(14.dp))) { TileImage(tile) }
    }
    Column(
        Modifier
            .alpha(if (tile.enabled) 1f else 0.5f)
            .semantics(mergeDescendants = true) {},
    ) {
        if (menu.isEmpty()) {
            Box(Modifier.pressable(if (tile.enabled) onClick else null)) { cover() }
        } else {
            ContextMenuBox(sections = menu, onClick = onClick) { cover() }
        }
        Spacer(Modifier.height(6.dp))
        BasicText(
            tileTitle(tile),
            style = type.subheadline.copy(color = colors.label, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (tile.kind != TileKind.MAP) {
            BasicText(
                LocalFormats.number(tile.count),
                style = type.subheadline.copy(color = colors.secondaryLabel),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PillListScreen(title: String, pills: List<CollectionPill>, onBack: () -> Unit, open: (String) -> Unit) {
    val colors = LumeTheme.colors
    val status = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val state = rememberLazyGridState()
    GlassBackdropHost(
        content = { m ->
            LazyVerticalGrid(
                columns = GridCells.Fixed(1),
                state = state,
                contentPadding = PaddingValues(top = status + TitleRowHeight, bottom = nav + 32.dp),
                modifier = m.fillMaxSize().background(colors.background),
            ) {
                item(key = "title") { LargeTitle(title) }
                item(key = "list") {
                    InsetGroup {
                        pills.forEach { pill ->
                            LumeListRow(
                                title = pillTitle(pill),
                                icon = pillIcon(pill),
                                value = if (pill.enabled && !pill.locked) LocalFormats.number(pill.count) else null,
                                showChevron = pill.enabled,
                                onClick = if (pill.enabled) ({ open(pill.key) }) else null,
                                trailing = if (pill.locked) {
                                    { LumeIcon(LumeIcons.LockFill, null, tint = colors.tertiaryLabel, size = 13.dp) }
                                } else {
                                    null
                                },
                                modifier = Modifier.alpha(if (pill.enabled) 1f else 0.45f),
                            )
                        }
                    }
                }
            }
        },
        chrome = { PushedTopBar(title, scrolledPx = { state.scrolledPx() }, onBack = onBack) },
    )
}

internal object LocalFormats {
    fun number(n: Int): String = java.text.NumberFormat.getIntegerInstance().format(n)
}
