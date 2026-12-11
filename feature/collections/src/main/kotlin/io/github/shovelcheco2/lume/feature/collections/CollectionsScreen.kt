package io.github.shovelcheco2.lume.feature.collections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.ScrollEdgeEffect
import io.github.shovelcheco2.lume.core.designsystem.components.CollectionCard
import io.github.shovelcheco2.lume.core.designsystem.components.ContextMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.PersonCircle
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuPanel
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuQuickAction
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.components.SectionHeader
import io.github.shovelcheco2.lume.core.designsystem.components.UtilityPill
import io.github.shovelcheco2.lume.core.designsystem.components.internal.pressable
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.collections.CollectionSection
import io.github.shovelcheco2.lume.core.media.collections.SectionState
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.feature.library.LibraryBottomBarSpace
import io.github.shovelcheco2.lume.feature.library.LocalMediaImage
import io.github.shovelcheco2.lume.feature.memories.ui.MemoriesRoutes
import io.github.shovelcheco2.lume.feature.memories.ui.MemoriesRow
import io.github.shovelcheco2.lume.feature.memories.ui.MemoriesUi
import io.github.shovelcheco2.lume.feature.memories.ui.MemoriesViewModel
import io.github.shovelcheco2.lume.feature.memories.ui.MemoryActions
import io.github.shovelcheco2.lume.feature.memories.ui.MemoryExportAlert
import io.github.shovelcheco2.lume.feature.memories.ui.ShareExportEffect
import io.github.shovelcheco2.lume.feature.show.ui.ShowLauncher
import io.github.shovelcheco2.lume.feature.show.ui.ShowRequest

internal val TitleRowHeight = 52.dp
private val PillWidth = 240.dp
private val PillHeight = 38.dp
private val PillGap = 6.dp
private val CardGap = 12.dp
private val SideMargin = 24.dp
private val TitleMargin = 20.dp

@Composable
fun CollectionsRoute(
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CollectionsViewModel = hiltViewModel(),
    memoriesViewModel: MemoriesViewModel = hiltViewModel(),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val memories by memoriesViewModel.uiState.collectAsStateWithLifecycle()
    val export by memoriesViewModel.exportState.collectAsStateWithLifecycle()
    val share by memoriesViewModel.shareUri.collectAsStateWithLifecycle()
    val navigate by rememberUpdatedState(onNavigate)
    val memoryActions = remember(memoriesViewModel) {
        object : MemoryActions by memoriesViewModel {
            override fun play(id: Long) {
                ShowLauncher.prepare(ShowRequest.Memory(id))
                navigate(MemoriesRoutes.player(id))
            }
        }
    }
    CollectionsScreen(ui, viewModel, onNavigate, modifier, memories = memories, memoryActions = memoryActions)
    MemoryExportAlert(export, onCancel = memoriesViewModel::cancelExport, onDismiss = memoriesViewModel::dismissExport)
    ShareExportEffect(share, memoriesViewModel::onShared)
}

internal enum class CollectionsOverlay { NONE, MENU, REORDER, ALERT_NEW_ALBUM }

@Composable
fun CollectionsScreen(
    ui: CollectionsUiState,
    callbacks: CollectionsCallbacks,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    memories: MemoriesUi = MemoriesUi(),
    memoryActions: MemoryActions = NoMemoryActions,
) {
    CollectionsScreen(ui, callbacks, onNavigate, modifier, listState, CollectionsOverlay.NONE, memories, memoryActions)
}

private object NoMemoryActions : MemoryActions

@Composable
internal fun CollectionsScreen(
    ui: CollectionsUiState,
    callbacks: CollectionsCallbacks,
    onNavigate: (String) -> Unit,
    modifier: Modifier,
    listState: LazyListState,
    preview: CollectionsOverlay,
    memories: MemoriesUi = MemoriesUi(),
    memoryActions: MemoryActions = NoMemoryActions,
    animate: Boolean = true,
) {
    val colors = LumeTheme.colors
    var menuOpen by remember { mutableStateOf(false) }
    var reorderOpen by rememberSaveable { mutableStateOf(false) }
    var pinEditorOpen by rememberSaveable { mutableStateOf(false) }
    var profileOpen by rememberSaveable { mutableStateOf(false) }
    var alert by rememberSaveable(stateSaver = AlbumAlertSaver) { mutableStateOf<AlbumAlert?>(null) }

    val status = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val open: (String) -> Unit = { key -> onNavigate(CollectionsRoutes.forKey(key)) }
    val syncSpace by animateDpAsState(if (ui.syncPending > 0) SyncLineHeight else 0.dp, LumeMotion.smooth(), label = "syncLine")

    GlassBackdropHost(
        modifier = modifier,
        content = { m ->
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = status + TitleRowHeight + 10.dp + syncSpace, bottom = nav + LibraryBottomBarSpace + 16.dp),
                modifier = m.fillMaxSize().background(colors.background),
            ) {
                ui.sections.filter { it.visible }.forEach { state ->
                    item(key = state.section.name, contentType = "section") {
                        SectionBlock(
                            state = state,
                            onOpenSection = { onNavigate(CollectionsRoutes.section(state.section)) },
                            onCollapsedChange = { callbacks.setCollapsed(state.section, it) },
                            onEdit = if (state.section == CollectionSection.PINNED) ({ pinEditorOpen = true }) else null,
                        ) {
                            if (state.section == CollectionSection.MEMORIES) {
                                MemoriesRow(memories, memoryActions, animate = animate)
                            } else {
                                SectionContent(state.section, ui, callbacks, open, onAlert = { alert = it })
                            }
                        }
                    }
                }
                item(key = "reorder", contentType = "reorder") {
                    ReorderLink(onClick = { reorderOpen = true })
                }
            }
        },
        chrome = {
            Box(Modifier.fillMaxSize()) {
                CollectionsTopBar(
                    listState = listState,
                    menuOpen = menuOpen,
                    onMenuOpenChange = { menuOpen = it },
                    menuSections = collectionsMenu(
                        ui,
                        callbacks,
                        onReorder = { reorderOpen = true },
                        onNewAlbum = { alert = AlbumAlert.NewAlbum() },
                        onNewFolder = { alert = AlbumAlert.NewFolder() },
                    ),
                    quickActions = cardSizeActions(ui.cardSize, callbacks),
                    syncPending = ui.syncPending,
                    accountName = ui.profile.name,
                    onAccount = { profileOpen = true },
                )
                when (preview) {
                    CollectionsOverlay.MENU -> LumeMenuPanel(
                        collectionsMenu(ui, callbacks, {}, {}, {}),
                        onDismissRequest = {},
                        quickActions = cardSizeActions(ui.cardSize, callbacks),
                        modifier = Modifier.align(Alignment.TopEnd).padding(top = status + 4.dp, end = 16.dp),
                    )
                    CollectionsOverlay.REORDER -> ReorderPanel(
                        ui.sections.map { it.section },
                        onDone = {},
                        modifier = Modifier.align(Alignment.BottomCenter).padding(top = status + 40.dp),
                    )
                    CollectionsOverlay.ALERT_NEW_ALBUM -> Box(
                        Modifier.fillMaxSize().background(colors.mediaScrim.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AlbumAlertPreview(AlbumAlert.NewAlbum(), text = "")
                    }
                    CollectionsOverlay.NONE -> Unit
                }
            }
        },
    )
    ReorderSheet(
        visible = reorderOpen,
        sections = ui.sections.map { it.section },
        onDone = { ordered ->
            callbacks.reorderSections(ordered)
            reorderOpen = false
        },
        onDismiss = { reorderOpen = false },
    )
    PinEditorSheet(
        visible = pinEditorOpen,
        candidates = ui.pinCandidates,
        onToggle = { tile -> callbacks.setPinned(tile.key, !tile.pinned) },
        onDismiss = { pinEditorOpen = false },
    )
    AlbumAlertHost(alert, onDismiss = { alert = null }, callbacks = callbacks)
    ProfileSheet(
        visible = profileOpen,
        profile = ui.profile,
        callbacks = callbacks,
        onResetMemories = memoryActions::resetSuggestions,
        onDismiss = { profileOpen = false },
    )
}

@Composable
private fun CollectionsTopBar(
    listState: LazyListState,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    menuSections: List<LumeMenuSection>,
    quickActions: List<LumeMenuQuickAction>,
    syncPending: Int,
    accountName: String,
    onAccount: () -> Unit,
) {
    val colors = LumeTheme.colors
    val fadePx = with(LocalDensity.current) { 24.dp.toPx() }
    Box(Modifier.fillMaxWidth()) {
        // iOS 26 keeps the large title in place here; only the scroll-edge effect appears under it.
        ScrollEdgeEffect(
            Modifier.matchParentSize(),
            alpha = {
                if (listState.firstVisibleItemIndex > 0) 1f else listState.firstVisibleItemScrollOffset / fadePx
            },
        )
        Column(Modifier.windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility).fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(TitleRowHeight)
                    .padding(start = TitleMargin, end = SideMargin),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    stringResource(R.string.collections_title),
                    style = LumeTheme.typography.largeTitle.copy(color = colors.label),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                LumeMenuBox(
                    expanded = menuOpen,
                    onDismissRequest = { onMenuOpenChange(false) },
                    sections = menuSections,
                    quickActions = quickActions,
                ) {
                    GlassCircleButton(
                        icon = LumeIcons.Ellipsis,
                        contentDescription = stringResource(R.string.collections_more),
                        onClick = { onMenuOpenChange(true) },
                    )
                }
                Spacer(Modifier.width(16.dp))
                AccountCircle(accountName, onAccount)
            }
            AnimatedVisibility(
                visible = syncPending > 0,
                enter = fadeIn(LumeMotion.smooth()) + expandVertically(LumeMotion.smooth()),
                exit = fadeOut(LumeMotion.snappy()) + shrinkVertically(LumeMotion.smooth()),
            ) {
                SyncLine(syncPending)
            }
        }
    }
}

private val SyncLineHeight = 20.dp

@Composable
private fun SyncLine(pending: Int) {
    val colors = LumeTheme.colors
    // Keeps the last count while the line folds away, instead of flashing "0".
    val last = remember { intArrayOf(pending) }
    if (pending > 0) last[0] = pending
    val shown = last[0]
    Row(
        Modifier
            .height(SyncLineHeight)
            .padding(start = TitleMargin, end = SideMargin)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LumeIcon(LumeIcons.Sync, null, tint = colors.secondaryLabel, size = 15.dp)
        Spacer(Modifier.width(5.dp))
        BasicText(
            pluralStringResource(R.plurals.collections_syncing, shown, LocalFormats.number(shown)),
            style = LumeTheme.typography.subheadline.copy(color = colors.secondaryLabel, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AccountCircle(name: String, onClick: () -> Unit) {
    val label = stringResource(R.string.collections_account)
    AccountAvatar(
        name,
        size = 44.dp,
        modifier = Modifier
            .pressable(onClick)
            .semantics { contentDescription = label },
    )
}

@Composable
private fun collectionsMenu(
    ui: CollectionsUiState,
    callbacks: CollectionsCallbacks,
    onReorder: () -> Unit,
    onNewAlbum: () -> Unit,
    onNewFolder: () -> Unit,
): List<LumeMenuSection> {
    val anyExpanded = ui.sections.any { it.visible && !it.collapsed }
    return listOf(
        LumeMenuSection(
            listOf(
                LumeMenuItem(stringResource(R.string.album_new), LumeIcons.AddToAlbum, onClick = onNewAlbum),
                LumeMenuItem(stringResource(R.string.folder_new), LumeIcons.Folder, onClick = onNewFolder),
            ),
        ),
        LumeMenuSection(
            listOf(
                LumeMenuItem(stringResource(R.string.collections_show_all), enabled = ui.sections.any { it.collapsed }) {
                    callbacks.setAllCollapsed(false)
                },
                LumeMenuItem(stringResource(R.string.collections_collapse_all), enabled = anyExpanded) {
                    callbacks.setAllCollapsed(true)
                },
            ),
        ),
        LumeMenuSection(listOf(LumeMenuItem(stringResource(R.string.collections_reorder), onClick = onReorder))),
    )
}

@Composable
private fun cardSizeActions(current: CardSize, callbacks: CollectionsCallbacks): List<LumeMenuQuickAction> = listOf(
    LumeMenuQuickAction(LumeIcons.Grid1x2Fill, stringResource(R.string.collections_card_large), current == CardSize.LARGE) {
        callbacks.setCardSize(CardSize.LARGE)
    },
    LumeMenuQuickAction(LumeIcons.Grid2x2Fill, stringResource(R.string.collections_card_medium), current == CardSize.MEDIUM) {
        callbacks.setCardSize(CardSize.MEDIUM)
    },
    LumeMenuQuickAction(LumeIcons.Grid3x3Fill, stringResource(R.string.collections_card_small), current == CardSize.SMALL) {
        callbacks.setCardSize(CardSize.SMALL)
    },
)

@Composable
private fun SectionBlock(
    state: SectionState,
    onOpenSection: () -> Unit,
    onCollapsedChange: (Boolean) -> Unit,
    onEdit: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        SectionHeader(
            title = sectionTitle(state.section),
            onClick = onOpenSection,
            collapsed = state.collapsed,
            onCollapsedChange = onCollapsedChange,
            actionLabel = if (onEdit != null && !state.collapsed) stringResource(R.string.collections_edit) else null,
            onAction = { onEdit?.invoke() },
        )
        AnimatedVisibility(
            visible = !state.collapsed,
            enter = expandVertically(LumeMotion.smooth()) + fadeIn(LumeMotion.smooth()),
            exit = shrinkVertically(LumeMotion.smooth()) + fadeOut(LumeMotion.snappy()),
        ) {
            content()
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun SectionContent(
    section: CollectionSection,
    ui: CollectionsUiState,
    callbacks: CollectionsCallbacks,
    open: (String) -> Unit,
    onAlert: (AlbumAlert) -> Unit,
) {
    val size = ui.cardSize.edge
    when (section) {
        CollectionSection.MEMORIES -> Unit
        CollectionSection.PEOPLE -> PeopleRow(ui.people, ui.pinnedPeople, ui.peoplePending, size, SideMargin, CardGap, callbacks, onAlert, open) {
            EmptyCard(
                icon = LumeIcons.People,
                title = stringResource(R.string.people_empty_title),
                body = peopleEmptyBody(ui.peoplePending),
                height = size,
            )
        }
        CollectionSection.PINNED -> TileRow(ui.pinned, size, open) { tile -> tileMenu(tile, inPinned = true, callbacks, onAlert) }
        CollectionSection.ALBUMS -> TileRow(ui.albums, size, open) { tile -> tileMenu(tile, inPinned = false, callbacks, onAlert) }
        CollectionSection.RECENT_DAYS -> TileRow(ui.recentDays, size, open) { emptyList() }
        CollectionSection.TRIPS -> if (ui.trips.isEmpty()) {
            EmptyNote(stringResource(R.string.trips_empty))
        } else {
            TileRow(ui.trips, size, open) { emptyList() }
        }
        CollectionSection.FEATURED -> FeaturedRow(ui.featured, size) { open(DetailKeys.FEATURED) }
        CollectionSection.MEDIA_TYPES -> PillGrid(ui.mediaTypes, open)
        CollectionSection.UTILITIES -> PillGrid(ui.utilities, open)
    }
}

@Composable
internal fun tileMenu(
    tile: CollectionTile,
    inPinned: Boolean,
    callbacks: CollectionsCallbacks,
    onAlert: (AlbumAlert) -> Unit,
): List<LumeMenuSection> {
    if (!tile.enabled) return emptyList()
    val pin = LumeMenuItem(
        stringResource(if (tile.pinned) R.string.album_unpin else R.string.album_pin),
        trailingIcon = LumeIcons.Star,
    ) { callbacks.setPinned(tile.key, !tile.pinned) }
    val title = tileTitle(tile)
    return when (tile.kind) {
        TileKind.USER_ALBUM, TileKind.FOLDER -> {
            val folder = tile.kind == TileKind.FOLDER
            val id = tile.albumId ?: return emptyList()
            listOfNotNull(
                LumeMenuSection(
                    listOfNotNull(
                        LumeMenuItem(stringResource(R.string.album_rename), trailingIcon = LumeIcons.Pencil) {
                            onAlert(AlbumAlert.Rename(id, title, folder))
                        },
                        if (folder) null else pin,
                    ),
                ),
                if (inPinned) {
                    null
                } else {
                    LumeMenuSection(
                        listOf(
                            LumeMenuItem(
                                stringResource(if (folder) R.string.folder_delete else R.string.album_delete),
                                trailingIcon = LumeIcons.Trash,
                                destructive = true,
                            ) { onAlert(AlbumAlert.Delete(id, title, folder)) },
                        ),
                    )
                },
            )
        }
        TileKind.DEVICE_ALBUM, TileKind.SMART, TileKind.TRIP -> listOf(LumeMenuSection(listOf(pin)))
        TileKind.PERSON -> tile.person?.let { personMenu(it, meTaken = true, pinned = tile.pinned, callbacks, onAlert) } ?: emptyList()
        else -> emptyList()
    }
}

@Composable
private fun TileRow(
    tiles: List<CollectionTile>,
    size: Dp,
    open: (String) -> Unit,
    menu: @Composable (CollectionTile) -> List<LumeMenuSection>,
) {
    if (tiles.isEmpty()) {
        EmptyNote(stringResource(R.string.section_empty))
        return
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = SideMargin),
        horizontalArrangement = Arrangement.spacedBy(CardGap),
    ) {
        items(tiles, key = { it.key }) { tile ->
            TileCard(tile, size, onClick = { open(tile.key) }, menu = menu(tile))
        }
    }
}

@Composable
internal fun TileCard(tile: CollectionTile, size: Dp, onClick: () -> Unit, menu: List<LumeMenuSection>, modifier: Modifier = Modifier) {
    val person = tile.person
    if (person != null) {
        val circle: @Composable () -> Unit = {
            PersonCircle(name = person.name, size = size, isFavorite = person.isFavorite) { PersonFace(person) }
        }
        if (menu.isEmpty()) {
            Box(modifier.pressable(onClick)) { circle() }
        } else {
            ContextMenuBox(sections = menu, onClick = onClick, modifier = modifier) { circle() }
        }
        return
    }
    val title = tileTitle(tile)
    val countText = pluralStringResource(R.plurals.detail_items, tile.count, tile.count)
    val semantics = Modifier.semantics { if (tile.kind != TileKind.MAP) stateDescription = countText }
    val card: @Composable (Boolean) -> Unit = { clickable ->
        CollectionCard(
            title = title,
            size = size,
            onClick = if (clickable && tile.enabled) onClick else null,
            modifier = semantics.alpha(if (tile.enabled) 1f else 0.5f),
            onPhoto = tile.cover != null,
        ) { TileImage(tile) }
    }
    if (menu.isEmpty()) {
        Box(modifier) { card(true) }
    } else {
        ContextMenuBox(sections = menu, onClick = onClick, modifier = modifier) { card(false) }
    }
}

@Composable
internal fun TileImage(tile: CollectionTile) {
    val cover = tile.cover
    if (cover != null) {
        LocalMediaImage.current(cover, ContentScale.Crop, Modifier.fillMaxSize())
    } else {
        val colors = LumeTheme.colors
        Box(Modifier.fillMaxSize().background(colors.secondaryFill), contentAlignment = Alignment.Center) {
            LumeIcon(tileIcon(tile), null, tint = colors.secondaryLabel, size = 30.dp)
        }
    }
}

@Composable
private fun FeaturedRow(items: List<MediaItem>, size: Dp, onOpen: () -> Unit) {
    if (items.isEmpty()) {
        EmptyNote(stringResource(R.string.section_empty))
        return
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = SideMargin),
        horizontalArrangement = Arrangement.spacedBy(CardGap),
    ) {
        items(items, key = { it.id }) { item ->
            CollectionCard(title = "", size = size, onClick = onOpen) {
                LocalMediaImage.current(item, ContentScale.Crop, Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun PillGrid(pills: List<CollectionPill>, open: (String) -> Unit) {
    if (pills.isEmpty()) {
        EmptyNote(stringResource(R.string.section_empty))
        return
    }
    val rows = minOf(3, pills.size)
    LazyHorizontalGrid(
        rows = GridCells.Fixed(rows),
        contentPadding = PaddingValues(horizontal = SideMargin),
        horizontalArrangement = Arrangement.spacedBy(CardGap),
        verticalArrangement = Arrangement.spacedBy(PillGap),
        modifier = Modifier.fillMaxWidth().height(PillHeight * rows + PillGap * (rows - 1)),
    ) {
        items(pills, key = { it.key }) { pill ->
            UtilityPill(
                title = pillTitle(pill),
                icon = pillIcon(pill),
                locked = pill.locked,
                onClick = if (pill.enabled) ({ open(pill.key) }) else null,
                modifier = Modifier.width(PillWidth).alpha(if (pill.enabled) 1f else 0.45f),
            )
        }
    }
}

@Composable
private fun EmptyCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, height: Dp) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Column(
        Modifier
            .padding(horizontal = SideMargin)
            .fillMaxWidth()
            .height(height)
            .clip(RoundedRectangle(26.dp))
            .background(colors.tertiaryFill)
            .padding(horizontal = 24.dp)
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        LumeIcon(icon, null, tint = colors.secondaryLabel, size = 28.dp)
        Spacer(Modifier.height(8.dp))
        BasicText(title, style = type.headline.copy(color = colors.label, textAlign = TextAlign.Center))
        Spacer(Modifier.height(2.dp))
        BasicText(
            body,
            style = type.footnote.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EmptyNote(text: String) {
    BasicText(
        text,
        style = LumeTheme.typography.subheadline.copy(color = LumeTheme.colors.secondaryLabel),
        modifier = Modifier.padding(horizontal = SideMargin, vertical = 4.dp),
    )
}

@Composable
private fun ReorderLink(onClick: () -> Unit) {
    val colors = LumeTheme.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = SideMargin)) {
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(colors.separator))
        BasicText(
            stringResource(R.string.collections_reorder),
            style = LumeTheme.typography.title3.copy(color = colors.tint, fontWeight = FontWeight.Normal),
            modifier = Modifier.padding(vertical = 14.dp).pressable(onClick),
        )
    }
}
