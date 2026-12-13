package io.github.shovelcheco2.lume.feature.collections

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.kyant.shapes.Capsule
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassAction
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassActionButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCapsuleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.LargeTitleTopBarDefaults
import io.github.shovelcheco2.lume.core.designsystem.chrome.ScrollEdgeEffect
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlert
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlertAction
import io.github.shovelcheco2.lume.core.designsystem.components.LumeConfirmPopover
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuBox
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuHeader
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuQuickAction
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.collections.CollectionRef
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.feature.library.ContextMenuExtras
import io.github.shovelcheco2.lume.feature.library.LibraryContextMenu
import io.github.shovelcheco2.lume.feature.library.LibraryFilter
import io.github.shovelcheco2.lume.feature.library.LibraryUiState
import io.github.shovelcheco2.lume.feature.library.LibraryScreenState
import io.github.shovelcheco2.lume.feature.library.LocalMediaImage
import io.github.shovelcheco2.lume.feature.library.LocalShowInLibrary
import io.github.shovelcheco2.lume.feature.library.MediaGrid
import io.github.shovelcheco2.lume.feature.library.SelectionState
import io.github.shovelcheco2.lume.feature.library.cellBoundsOf
import io.github.shovelcheco2.lume.feature.library.filterSections
import io.github.shovelcheco2.lume.feature.library.CollectionLevelKey
import io.github.shovelcheco2.lume.feature.library.rememberLibraryScreenState
import io.github.shovelcheco2.lume.feature.library.reveal
import io.github.shovelcheco2.lume.feature.library.scrolledFromTop
import io.github.shovelcheco2.lume.feature.library.visibleIndexOf
import io.github.shovelcheco2.lume.feature.show.ui.LocalStartShow
import io.github.shovelcheco2.lume.feature.show.ui.MovieSource
import io.github.shovelcheco2.lume.feature.show.ui.ShowRequest
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.paging.PagingData
import kotlinx.coroutines.flow.flowOf
import io.github.shovelcheco2.lume.feature.viewer.LocalAddToAlbum
import io.github.shovelcheco2.lume.feature.viewer.LocalViewerRemoval
import io.github.shovelcheco2.lume.feature.viewer.ViewerRemoval
import io.github.shovelcheco2.lume.feature.viewer.MediaViewerRoute
import io.github.shovelcheco2.lume.feature.viewer.ViewerRequest
import kotlinx.coroutines.launch
import java.util.Locale

private val TitleBlockHeight = 44.dp

@Composable
fun CollectionDetailRoute(
    onBack: () -> Unit,
    onSearch: () -> Unit = {},
    onPlayMovie: ((ShowRequest.Movie) -> Unit)? = null,
    onNavigate: (String) -> Unit = {},
    viewModel: CollectionDetailViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val items = viewModel.items.collectAsLazyPagingItems()
    val header by viewModel.header.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val options by viewModel.options.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }
    val summaryOn by viewModel.summaryOn.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val canSummarize by viewModel.canSummarize.collectAsStateWithLifecycle()
    val summaryItems = remember(summary) { flowOf(PagingData.from(summary?.orderedItems().orEmpty())) }
        .collectAsLazyPagingItems()
    var viewerOnSummary by rememberSaveable { mutableStateOf(false) }
    var tripRemoveAsk by remember { mutableStateOf<Set<Long>?>(null) }
    val screen = rememberLibraryScreenState(levelKey = CollectionLevelKey)
    val scope = rememberCoroutineScope()
    var viewer by rememberSaveable(stateSaver = ViewerRequest.Saver) { mutableStateOf<ViewerRequest?>(null) }

    val confirm = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        viewModel.onConfirmResult(it.resultCode == android.app.Activity.RESULT_OK)
    }
    val chooserTitle = stringResource(R.string.detail_share_chooser)
    var exported by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DetailEvent.Confirm -> confirm.launch(IntentSenderRequest.Builder(event.sender).build())
                is DetailEvent.Share -> context.startActivity(Intent.createChooser(shareIntent(event), chooserTitle))
                DetailEvent.Gone -> onBack()
                is DetailEvent.Exported -> exported = event.count
            }
        }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.export(uri, zip = false) else viewModel.exportIds = null
    }
    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) viewModel.export(uri, zip = true) else viewModel.exportIds = null
    }
    val zipName = stringResource(R.string.hidden_export_zip_name)
    val legacyHidden by viewModel.legacyHidden.collectAsStateWithLifecycle()
    val showNote by viewModel.showNote.collectAsStateWithLifecycle()

    val unlocked by viewModel.unlocked.collectAsStateWithLifecycle()
    val askOnResume by viewModel.askOnResume.collectAsStateWithLifecycle()
    // The entry, not the activity: a pop or a covering screen takes it out of RESUMED, so it never asks on the way out.
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.RESUMED)
    val auth = rememberDeviceAuth()
    val title = detailTitle(header)
    val promptTitle = stringResource(R.string.locked_prompt_title, title)
    val unlock = {
        viewModel.onAuthStarted()
        auth.authenticate(promptTitle, viewModel::onAuthResult)
    }
    LaunchedEffect(askOnResume, resumed) {
        if (askOnResume && resumed && viewModel.consumeAsk()) unlock()
    }
    LaunchedEffect(unlocked) {
        if (!unlocked) {
            viewer = null
            viewModel.endSelection()
        }
    }

    BackHandler(enabled = selection.active && viewer == null) { viewModel.endSelection() }

    val startShow = LocalStartShow.current
    val filter = viewModel.showFilter
    CollectionDetailScreen(
        header = header,
        tripRemoveAsk = tripRemoveAsk,
        onTripRemoveAsk = { tripRemoveAsk = it },
        mode = viewModel.mode,
        items = items,
        selection = selection,
        screen = screen,
        callbacks = viewModel,
        locked = !unlocked,
        onUnlock = unlock,
        onBack = onBack,
        onOpen = { item ->
            val index = screen.visibleIndexOf(item.id) ?: return@CollectionDetailScreen
            screen.viewerItemId = item.id
            viewerOnSummary = false
            viewer = ViewerRequest(item.id, index)
        },
        summary = if (summaryOn) summary.orEmpty() else null,
        onSummary = if (canSummarize || summaryOn) viewModel::setSummary else null,
        onOpenSummary = { item ->
            val index = summary?.orderedItems()?.indexOfFirst { it.id == item.id } ?: -1
            if (index >= 0) {
                viewerOnSummary = true
                viewer = ViewerRequest(item.id, index)
            }
        },
        onSlideshow = if (filter != null && header.albumId != null && onPlayMovie != null) {
            { onPlayMovie(ShowRequest.Movie(MovieSource.Filter(filter), title = title, coverId = header.cover?.id)) }
        } else if (filter != null) {
            { startShow(ShowRequest.Library(filter, viewModel.showOrder, startId = null, title = title)) }
        } else {
            {
                val ids = items.itemSnapshotList.items.map { it.id }
                if (ids.isNotEmpty()) startShow(ShowRequest.Items(ids, chronological = true, title = title))
            }
        },
        onSlideshowSelection = if (viewModel.mode != DetailMode.TRASH) {
            { ids ->
                startShow(ShowRequest.Items(ids.toList(), chronological = true, title = title))
                viewModel.endSelection()
            }
        } else {
            null
        },
        viewerOpen = viewer != null,
        legacyHidden = legacyHidden,
        showNote = showNote,
        onNoteSeen = viewModel::onNoteSeen,
        onExport = if (viewModel.mode == DetailMode.HIDDEN) {
            { ids, zip ->
                viewModel.exportIds = ids?.toList()
                // The picker stops the app; that must not lock the album under it.
                viewModel.onAuthStarted()
                runCatching { if (zip) zipPicker.launch(zipName) else folderPicker.launch(null) }
            }
        } else {
            null
        },
        options = options,
        filterable = viewModel.filterable,
        onSearch = onSearch,
        onShareAll = viewModel::shareAll,
        onAddPhotos = if (header.albumId != null) ({ adding = true }) else null,
    )
    AddPhotosSheet(
        visible = adding,
        library = viewModel.libraryItems,
        onDismiss = { adding = false },
        onAdd = viewModel::addItems,
    )
    val exportCount = exported
    LumeAlert(
        visible = exportCount != null,
        title = stringResource(if ((exportCount ?: 0) > 0) R.string.hidden_export_done_title else R.string.hidden_export_failed_title),
        message = if ((exportCount ?: 0) > 0) {
            pluralStringResource(R.plurals.hidden_export_done, exportCount!!, LocalFormats.number(exportCount))
        } else {
            stringResource(R.string.hidden_export_failed)
        },
        onDismissRequest = { exported = null },
        actions = listOf(LumeAlertAction(stringResource(R.string.detail_ok), primary = true) { exported = null }),
    )
    val tripRemoval = if (header.fromDay != 0) {
        ViewerRemoval(stringResource(R.string.trip_remove)) { item -> tripRemoveAsk = setOf(item.id) }
    } else {
        null
    }
    viewer?.let { request ->
        CompositionLocalProvider(LocalViewerRemoval provides tripRemoval) {
            MediaViewerRoute(
                items = if (viewerOnSummary) summaryItems else items,
                request = request,
                sourceBounds = { id -> if (viewerOnSummary) null else screen.cellBoundsOf(id) },
                onCurrentChanged = { index, id ->
                    if (!viewerOnSummary) {
                        screen.viewerItemId = id
                        scope.launch { screen.reveal(index) }
                    }
                },
                onClosed = {
                    viewer = null
                    screen.viewerItemId = null
                },
                onOpenPlace = { lat, lon, city ->
                    viewer = null
                    screen.viewerItemId = null
                    onNavigate(CollectionsRoutes.place(lat, lon, city))
                },
                onOpenPerson = { id ->
                    viewer = null
                    screen.viewerItemId = null
                    onNavigate(CollectionsRoutes.person(id))
                },
            )
        }
    }
}

@Composable
internal fun detailTitle(header: DetailHeader): String = when {
    header.title != null -> header.title
    header.smart != null -> smartTitle(header.smart)
    header.featured -> stringResource(R.string.featured_title)
    header.day != 0 -> dayTitle(header.day)
    header.fromDay != 0 -> stringResource(R.string.trip_untitled)
    header.personId != null -> stringResource(R.string.person_add_name)
    header.area -> stringResource(R.string.map_title)
    else -> ""
}

@Composable
private fun detailSubtitle(header: DetailHeader): String? {
    val count = if (header.count >= 0) pluralStringResource(R.plurals.detail_items, header.count, LocalFormats.number(header.count)) else null
    if (header.fromDay != 0) {
        val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
        val from = parseDay(header.fromDay)
        val to = parseDay(header.toDay)
        if (from != null && to != null) {
            val range = dayRangeText(from, to, locale)
            return if (count != null) "$range · $count" else range
        }
    }
    return count
}

@Composable
internal fun CollectionDetailScreen(
    header: DetailHeader,
    tripRemoveAsk: Set<Long>? = null,
    onTripRemoveAsk: (Set<Long>?) -> Unit = {},
    mode: DetailMode,
    items: LazyPagingItems<MediaItem>,
    selection: SelectionState,
    screen: LibraryScreenState,
    callbacks: DetailCallbacks,
    locked: Boolean,
    onUnlock: () -> Unit,
    onBack: () -> Unit,
    onOpen: (MediaItem) -> Unit,
    onSlideshow: () -> Unit,
    onSlideshowSelection: ((Collection<Long>) -> Unit)? = null,
    viewerOpen: Boolean = false,
    legacyHidden: Int = 0,
    showNote: Boolean = false,
    onNoteSeen: () -> Unit = {},
    onExport: ((ids: Collection<Long>?, zip: Boolean) -> Unit)? = null,
    options: LibraryUiState = LibraryUiState(),
    filterable: Boolean = false,
    onSearch: (() -> Unit)? = null,
    onShareAll: () -> Unit = {},
    onAddPhotos: (() -> Unit)? = null,
    summary: List<SummaryBlock>? = null,
    onSummary: ((Boolean) -> Unit)? = null,
    onOpenSummary: (MediaItem) -> Unit = {},
) {
    val colors = LumeTheme.colors
    val density = LocalDensity.current
    val status = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val empty = header.count == 0 || (header.count < 0 && items.itemCount == 0)
    val title = detailTitle(header)
    val summaryOn = summary != null && !locked
    val summaryCount = remember(summary) { summary?.orderedItems()?.size ?: 0 }
    val subtitle = when {
        locked -> null
        summaryOn && summaryCount > 0 -> detailSubtitle(header.copy(count = summaryCount))
        else -> detailSubtitle(header)
    }
    val mosaicState = rememberLazyListState()
    var removeAsk by remember { mutableStateOf<Set<Long>?>(null) }
    var alert by rememberSaveable(stateSaver = AlbumAlertSaver) { mutableStateOf<AlbumAlert?>(null) }
    val addToAlbum = LocalAddToAlbum.current
    val showInLibrary = LocalShowInLibrary.current
    val kinds = rememberSelectionKinds(selection.ids, items)
    val isTrip = header.fromDay != 0
    val tripAsk = tripRemoveAsk
    val removeUnnamed = stringResource(R.string.person_remove_unnamed)
    val notThis = header.title?.let { stringResource(R.string.person_not_this, it) } ?: stringResource(R.string.person_not_this_unnamed)

    // Decided without waiting for the cover, so the grid is positioned (at the top, under the hero) only once.
    val style = when {
        mode != DetailMode.NORMAL -> DetailHeaderStyle.COMPACT
        !locked && !empty -> DetailHeaderStyle.HERO
        else -> DetailHeaderStyle.LARGE
    }
    val cover = header.cover ?: items.itemCount.takeIf { it > 0 }?.let { items.peek(it - 1) }
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val heroHeight = with(density) { if (windowHeight > 0) (windowHeight * HeroFraction).toDp() else 480.dp }
    val barHeight = status + LargeTitleTopBarDefaults.TitleRowHeight
    val heroPx = with(density) { heroHeight.toPx() }
    val barPx = with(density) { barHeight.toPx() }
    val fadePx = with(density) { CollapseFade.toPx() }
    val scrolled = if (summaryOn) ({ mosaicState.scrolledFromTop(heroPx) }) else ({ screen.scrolledFromTop() })
    val collapse: () -> Float = when (style) {
        DetailHeaderStyle.HERO -> { { ((scrolled() - (heroPx - barPx - fadePx)) / fadePx).coerceIn(0f, 1f) } }
        else -> { { 1f } }
    }
    val heroUnderBar by remember(style, heroPx, barPx) { derivedStateOf { style == DetailHeaderStyle.HERO && collapse() < 0.5f } }
    val overMedia = when (style) {
        DetailHeaderStyle.HERO -> heroUnderBar
        DetailHeaderStyle.COMPACT -> false
        DetailHeaderStyle.LARGE -> !locked && !empty
    }

    val activity = LocalActivity.current
    if (activity != null && !viewerOpen) {
        val dark = colors.isDark
        SideEffect {
            WindowCompat.getInsetsController(activity.window, activity.window.decorView).isAppearanceLightStatusBars = !dark && !overMedia
        }
    }

    val top = when (style) {
        DetailHeaderStyle.HERO -> heroHeight
        DetailHeaderStyle.COMPACT -> barHeight
        DetailHeaderStyle.LARGE -> status + LargeTitleTopBarDefaults.TitleRowHeight + TitleBlockHeight + LargeTitleTopBarDefaults.SubtitleHeight
    }
    GlassBackdropHost(
        content = { m ->
            Box(m.fillMaxSize().background(colors.background)) {
                when {
                    locked -> Unit
                    empty -> EmptyState(
                        stringResource(R.string.album_empty_title),
                        if (header.albumId != null) stringResource(R.string.album_empty_body) else null,
                        Modifier.padding(top = top),
                    )
                    else -> {
                        if (style == DetailHeaderStyle.HERO) {
                            HeroImage(
                                cover,
                                Modifier
                                    .fillMaxWidth()
                                    .height(heroHeight)
                                    .graphicsLayer { translationY = -scrolled().coerceIn(0f, heroPx) },
                            )
                        }
                        if (summaryOn) {
                            SummaryMosaic(
                                blocks = summary.orEmpty(),
                                onOpen = onOpenSummary,
                                contentPadding = PaddingValues(top = top, bottom = nav + 84.dp),
                                state = mosaicState,
                            )
                        } else {
                            MediaGrid(
                                items = items,
                                positionKey = "detail/${options.filter}/${options.sort}",
                                selection = selection,
                                screen = screen,
                                callbacks = callbacks,
                                contentPadding = PaddingValues(top = top, bottom = nav + 84.dp),
                                onOpen = onOpen,
                                openAtTop = style == DetailHeaderStyle.HERO,
                                aspectGrid = options.aspectGrid,
                                chromeTop = barHeight,
                            )
                        }
                    }
                }
            }
        },
        chrome = {
            Box(Modifier.fillMaxSize()) {
                // In the chrome layer: its glass button samples the content layer and cannot sit inside it.
                if (locked) LockedState(title, onUnlock, Modifier.padding(top = top))
                val exportLabel = stringResource(R.string.hidden_export)
                val exportFolder = stringResource(R.string.hidden_export_folder)
                val exportZip = stringResource(R.string.hidden_export_zip)
                val exportMenu: (Collection<Long>?) -> LumeMenuItem? = { ids ->
                    onExport?.let { export ->
                        LumeMenuItem(
                            exportLabel,
                            LumeIcons.Share,
                            enabled = ids == null || ids.isNotEmpty(),
                            submenu = listOf(
                                LumeMenuSection(
                                    listOf(
                                        LumeMenuItem(exportFolder, LumeIcons.Folder) { export(ids, false) },
                                        LumeMenuItem(exportZip, LumeIcons.Import) { export(ids, true) },
                                    ),
                                ),
                            ),
                        )
                    }
                }
                val slideshow = if (header.albumId != null && !empty && !locked) onSlideshow else null
                val collectionMenu = collectionMenu(
                    header = header,
                    title = title,
                    subtitle = subtitle,
                    icon = header.smart?.let { smartIcon(it) } ?: LumeIcons.Collections,
                    cover = cover,
                    empty = empty,
                    onShare = onShareAll,
                    onAddPhotos = onAddPhotos,
                    onRename = { id -> alert = AlbumAlert.Rename(id, title, folder = false) },
                    onDelete = { id -> alert = AlbumAlert.Delete(id, title, folder = false) },
                    onNamePerson = { id -> alert = AlbumAlert.NamePerson(id, header.title.orEmpty()) },
                    onFavoritePerson = callbacks::setPersonFavorite,
                    onPinPerson = { id, pin -> callbacks.setPinned(CollectionRef.PersonRef(id).key, pin) },
                    onMePerson = callbacks::setPersonMe,
                    onRemovePerson = { id -> alert = AlbumAlert.RemovePerson(id, header.title ?: removeUnnamed) },
                )
                if (style == DetailHeaderStyle.HERO) {
                    HeroCaption(
                        title = title,
                        subtitle = subtitle,
                        icon = header.smart?.let { smartIcon(it) } ?: LumeIcons.Collections,
                        onSlideshow = if (selection.active) null else slideshow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(heroHeight)
                            .graphicsLayer {
                                translationY = -scrolled().coerceIn(0f, heroPx)
                                alpha = 1f - collapse()
                            },
                    )
                }
                val bar = DetailBarState(
                    title = title,
                    subtitle = subtitle,
                    overMedia = overMedia,
                    selecting = selection.active,
                    allSelected = header.count > 0 && selection.ids.size >= header.count,
                    canSelect = !locked && !empty && !summaryOn,
                )
                val barActions = DetailBarActions(
                    onBack = onBack,
                    onSelect = callbacks::startSelection,
                    onSelectAll = callbacks::selectAll,
                    onCancel = callbacks::endSelection,
                    selectionMenu = selectionMenu(
                        mode = mode,
                        ids = selection.ids,
                        allFavorite = kinds.allFavorite,
                        callbacks = callbacks,
                        onSlideshowSelection = onSlideshowSelection,
                        onAddToAlbum = addToAlbum,
                        export = exportMenu(selection.ids),
                        notThisPerson = if (header.personId != null) notThis else null,
                        onRemoveFromTrip = if (isTrip) ({ onTripRemoveAsk(selection.ids) }) else null,
                    ),
                    menu = collectionMenu ?: if (isTrip && !locked) {
                        DetailMenu(
                            listOf(
                                LumeMenuSection(
                                    listOfNotNull(
                                        exportMenu(null)?.takeIf { !empty },
                                        LumeMenuItem(
                                            stringResource(R.string.trip_restore_removed),
                                            LumeIcons.Eye,
                                            enabled = header.tripRemoved > 0,
                                            onClick = callbacks::restoreTrip,
                                        ),
                                    ),
                                ),
                            ),
                        )
                    } else {
                        exportMenu(null)?.takeIf { !locked && !empty }?.let {
                            DetailMenu(listOf(LumeMenuSection(listOf(it))))
                        }
                    },
                )
                when (style) {
                    DetailHeaderStyle.LARGE -> DetailTopBar(bar, barActions, onSlideshow = slideshow)
                    DetailHeaderStyle.HERO -> CompactTopBar(
                        bar,
                        barActions,
                        collapse,
                        leadingTitle = true,
                        onSlideshow = if (selection.active) null else slideshow,
                        slideshowVisible = !heroUnderBar,
                    )
                    DetailHeaderStyle.COMPACT -> CompactTopBar(bar, barActions, collapse)
                }
                if (mode == DetailMode.NORMAL && !locked && !selection.active) {
                    DetailBottomBar(
                        options = options,
                        screen = screen,
                        callbacks = callbacks,
                        filterable = filterable,
                        showNotInAnyAlbum = header.albumId == null,
                        onSearch = onSearch,
                        summaryOn = summaryOn,
                        onSummary = onSummary.takeIf { !empty },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                if (mode == DetailMode.HIDDEN && !locked && !selection.active && legacyHidden > 0) {
                    GlassCapsuleButton(
                        pluralStringResource(R.plurals.hidden_legacy_banner, legacyHidden, LocalFormats.number(legacyHidden)),
                        callbacks::protectLegacy,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets(bottom = 12.dp)))
                            .padding(horizontal = 16.dp, vertical = 5.dp),
                        overMedia = overMedia,
                    )
                }
                AnimatedVisibility(
                    visible = selection.active,
                    enter = fadeIn(LumeMotion.smooth()) + scaleIn(LumeMotion.bouncy(), initialScale = 0.94f),
                    exit = fadeOut(LumeMotion.snappy()),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    DetailSelectionBar(
                        selection = selection,
                        mode = mode,
                        kinds = kinds,
                        callbacks = callbacks,
                        onTrash = if (header.albumId != null) ({ removeAsk = selection.ids }) else ({ callbacks.trash(selection.ids) }),
                    )
                }
            }
        },
    )
    val isAlbum = header.albumId != null
    val isPerson = header.personId != null
    val menuExtras = when {
        locked -> null
        mode == DetailMode.NORMAL -> ContextMenuExtras(
            onAddToAlbum = addToAlbum,
            onShowInLibrary = showInLibrary?.let { show ->
                { item: MediaItem ->
                    onBack()
                    show(item.id)
                }
            },
            onSetCover = if (isAlbum || isPerson) ({ item: MediaItem -> callbacks.setCover(item.id) }) else null,
            onRemoveFromAlbum = when {
                isAlbum || isPerson -> ({ item: MediaItem -> callbacks.removeFromAlbum(listOf(item.id)) })
                isTrip -> ({ item: MediaItem -> onTripRemoveAsk(setOf(item.id)) })
                else -> null
            },
            removeLabel = when {
                isPerson -> notThis
                isTrip -> stringResource(R.string.trip_remove)
                else -> null
            },
        )
        mode == DetailMode.HIDDEN -> ContextMenuExtras(onUnhide = { item -> callbacks.unhide(listOf(item.id)) })
        else -> null
    }
    if (menuExtras != null) LibraryContextMenu(screen, callbacks, menuExtras)

    val ask = removeAsk
    LumeConfirmPopover(
        visible = ask != null,
        message = deleteOrRemoveMessage(ask?.size ?: 0, kinds),
        actionLabel = stringResource(R.string.detail_delete),
        onConfirm = {
            ask?.let(callbacks::trash)
            removeAsk = null
        },
        onDismissRequest = { removeAsk = null },
        secondaryLabel = stringResource(R.string.album_remove_from),
        onSecondary = {
            ask?.let(callbacks::removeFromAlbum)
            removeAsk = null
        },
    )
    LumeConfirmPopover(
        visible = tripAsk != null,
        message = stringResource(R.string.trip_remove_note),
        actionLabel = pluralStringResource(R.plurals.trip_remove_confirm, tripAsk?.size ?: 1, LocalFormats.number(tripAsk?.size ?: 1)),
        onConfirm = {
            tripAsk?.let(callbacks::removeFromTrip)
            onTripRemoveAsk(null)
        },
        onDismissRequest = { onTripRemoveAsk(null) },
    )
    AlbumAlertHost(alert, onDismiss = { alert = null }, callbacks = callbacks)
    LumeAlert(
        visible = showNote && !locked,
        title = stringResource(R.string.hidden_note_title),
        message = stringResource(R.string.hidden_note_body),
        onDismissRequest = onNoteSeen,
        actions = listOf(LumeAlertAction(stringResource(R.string.hidden_note_ok), primary = true, onClick = onNoteSeen)),
    )
}

@Composable
internal fun deleteOrRemoveMessage(n: Int, kinds: SelectionKinds): String {
    val count = n.coerceAtLeast(1)
    val formatted = LocalFormats.number(count)
    val known = kinds.photos + kinds.videos == n
    return when {
        known && kinds.videos == 0 -> pluralStringResource(R.plurals.album_delete_or_remove_photos, count, formatted)
        known && kinds.photos == 0 -> pluralStringResource(R.plurals.album_delete_or_remove_videos, count, formatted)
        else -> pluralStringResource(R.plurals.album_delete_or_remove_items, count, formatted)
    }
}

internal enum class DetailHeaderStyle { HERO, COMPACT, LARGE }

private const val HeroFraction = 0.56f
private val CollapseFade = 28.dp

@Composable
private fun HeroImage(cover: MediaItem?, modifier: Modifier) {
    val scrim = LumeTheme.colors.mediaScrim
    Box(modifier.background(LumeTheme.colors.secondaryFill)) {
        if (cover != null) LocalMediaImage.current(cover, ContentScale.Crop, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(Brush.verticalGradient(0.6f to Color.Transparent, 1f to scrim))
            },
        )
    }
}

@Composable
private fun HeroCaption(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    onSlideshow: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val type = LumeTheme.typography
    Box(modifier) {
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 20.dp, end = 84.dp, bottom = 16.dp),
        ) {
            BasicText(
                title,
                style = type.largeTitle.copy(color = Color.White),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            if (subtitle != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LumeIcon(icon, null, tint = Color.White, size = 15.dp)
                    Spacer(Modifier.width(5.dp))
                    BasicText(
                        subtitle,
                        style = type.subheadline.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (onSlideshow != null) {
            GlassCircleButton(
                LumeIcons.PlayFill,
                stringResource(R.string.detail_slideshow),
                onSlideshow,
                overMedia = true,
                iconSize = 18.dp,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
            )
        }
    }
}

@Immutable
private class DetailBarState(
    val title: String,
    val subtitle: String?,
    val overMedia: Boolean,
    val selecting: Boolean,
    val allSelected: Boolean,
    val canSelect: Boolean,
)

private class DetailBarActions(
    val onBack: () -> Unit,
    val onSelect: () -> Unit,
    val onSelectAll: (Boolean) -> Unit,
    val onCancel: () -> Unit,
    val selectionMenu: List<LumeMenuSection>,
    val menu: DetailMenu?,
)

@Immutable
internal class DetailMenu(
    val sections: List<LumeMenuSection>,
    val header: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
)

@Composable
internal fun collectionMenu(
    header: DetailHeader,
    title: String,
    subtitle: String?,
    icon: ImageVector,
    cover: MediaItem?,
    empty: Boolean,
    onShare: () -> Unit,
    onAddPhotos: (() -> Unit)?,
    onRename: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onNamePerson: (Long) -> Unit = {},
    onFavoritePerson: (Long, Boolean) -> Unit = { _, _ -> },
    onPinPerson: (Long, Boolean) -> Unit = { _, _ -> },
    onMePerson: (Long, Boolean) -> Unit = { _, _ -> },
    onRemovePerson: (Long) -> Unit = {},
): DetailMenu? {
    val albumId = header.albumId
    val personId = header.personId
    if (personId != null) {
        return personMenu(header, personId, title, subtitle, cover, empty, onShare, onNamePerson, onFavoritePerson, onPinPerson, onMePerson, onRemovePerson)
    }
    if (albumId == null && !header.device) return null
    val renameLabel = stringResource(R.string.album_rename)
    val image = LocalMediaImage.current
    val share = LumeMenuItem(stringResource(R.string.detail_share), LumeIcons.Share, enabled = !empty, onClick = onShare)
    val sections = if (albumId != null) {
        listOf(
            LumeMenuSection(
                listOfNotNull(
                    share,
                    onAddPhotos?.let { LumeMenuItem(stringResource(R.string.album_add_photos), LumeIcons.Plus, onClick = it) },
                ),
            ),
            LumeMenuSection(
                listOf(LumeMenuItem(stringResource(R.string.album_delete), LumeIcons.Trash, destructive = true) { onDelete(albumId) }),
            ),
        )
    } else {
        listOf(LumeMenuSection(listOf(share)))
    }
    return DetailMenu(sections) { dismiss ->
        LumeMenuHeader(
            title = title,
            subtitle = subtitle,
            subtitleIcon = icon,
            action = albumId?.let { id -> LumeMenuQuickAction(LumeIcons.Pencil, renameLabel) { onRename(id) } },
            onDismissRequest = dismiss,
            thumbnail = cover?.let { c -> { image(c, ContentScale.Crop, Modifier.fillMaxSize()) } },
        )
    }
}

@Composable
private fun personMenu(
    header: DetailHeader,
    personId: Long,
    title: String,
    subtitle: String?,
    cover: MediaItem?,
    empty: Boolean,
    onShare: () -> Unit,
    onName: (Long) -> Unit,
    onFavorite: (Long, Boolean) -> Unit,
    onPin: (Long, Boolean) -> Unit,
    onMe: (Long, Boolean) -> Unit,
    onRemove: (Long) -> Unit,
): DetailMenu {
    val image = LocalMediaImage.current
    val named = header.title != null
    val sections = listOf(
        LumeMenuSection(
            listOfNotNull(
                if (named) null else LumeMenuItem(stringResource(R.string.person_add_name), LumeIcons.Pencil) { onName(personId) },
                LumeMenuItem(
                    stringResource(if (header.personFavorite) R.string.person_unfavorite else R.string.person_favorite),
                    if (header.personFavorite) LumeIcons.HeartFill else LumeIcons.Heart,
                ) { onFavorite(personId, !header.personFavorite) },
                LumeMenuItem(
                    stringResource(if (header.personPinned) R.string.album_unpin else R.string.album_pin),
                    LumeIcons.Star,
                ) { onPin(personId, !header.personPinned) },
                if (header.personMe) {
                    LumeMenuItem(stringResource(R.string.person_not_me), LumeIcons.Person) { onMe(personId, false) }
                } else if (!header.meTaken) {
                    LumeMenuItem(stringResource(R.string.person_this_is_me), LumeIcons.Person) { onMe(personId, true) }
                } else {
                    null
                },
                LumeMenuItem(stringResource(R.string.detail_share), LumeIcons.Share, enabled = !empty, onClick = onShare),
            ),
        ),
        LumeMenuSection(
            listOf(LumeMenuItem(stringResource(R.string.person_remove_menu), LumeIcons.PersonFill, destructive = true) { onRemove(personId) }),
        ),
    )
    return DetailMenu(sections) { dismiss ->
        LumeMenuHeader(
            title = title,
            subtitle = subtitle,
            subtitleIcon = LumeIcons.Person,
            action = if (named) LumeMenuQuickAction(LumeIcons.Pencil, stringResource(R.string.person_rename)) { onName(personId) } else null,
            onDismissRequest = dismiss,
            thumbnail = cover?.let { c -> { image(c, ContentScale.Crop, Modifier.fillMaxSize()) } },
        )
    }
}

@Composable
private fun DetailBottomBar(
    options: LibraryUiState,
    screen: LibraryScreenState,
    callbacks: DetailCallbacks,
    filterable: Boolean,
    showNotInAnyAlbum: Boolean,
    onSearch: (() -> Unit)?,
    modifier: Modifier = Modifier,
    summaryOn: Boolean = false,
    onSummary: ((Boolean) -> Unit)? = null,
) {
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets(bottom = 12.dp)))
            .padding(horizontal = 22.dp, vertical = 5.dp),
    ) {
        if (onSummary != null) {
            GlassCapsuleButton(
                stringResource(if (summaryOn) R.string.detail_show_all else R.string.detail_show_summary),
                { onSummary(!summaryOn) },
                modifier = Modifier.align(Alignment.Center),
            )
        }
        if (filterable) {
            LumeMenuBox(
                modifier = Modifier.align(Alignment.CenterStart),
                expanded = screen.filterMenuOpen,
                onDismissRequest = { screen.filterMenuOpen = false },
                sections = filterSections(options, screen, callbacks, showNotInAnyAlbum),
            ) {
                GlassCircleButton(
                    LumeIcons.Filter,
                    stringResource(R.string.detail_filter),
                    { screen.filterMenuOpen = true },
                    iconTint = if (options.filter != LibraryFilter.ALL) LumeTheme.colors.tint else Color.Unspecified,
                )
            }
        }
        if (onSearch != null) {
            GlassCircleButton(
                LumeIcons.Search,
                stringResource(R.string.detail_search),
                onSearch,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

@Immutable
internal data class SelectionKinds(val photos: Int, val videos: Int, val allFavorite: Boolean)

@Composable
internal fun rememberSelectionKinds(ids: Set<Long>, items: LazyPagingItems<MediaItem>): SelectionKinds {
    val snapshot = items.itemSnapshotList
    return remember(ids, snapshot) {
        var photos = 0
        var videos = 0
        var allFavorite = true
        if (ids.isNotEmpty()) {
            for (item in snapshot) {
                if (item == null || item.id !in ids) continue
                if (item.isVideo) videos++ else photos++
                if (!item.isFavorite) allFavorite = false
            }
        }
        SelectionKinds(photos, videos, allFavorite && photos + videos > 0)
    }
}

@Composable
private fun selectionMenu(
    mode: DetailMode,
    ids: Set<Long>,
    allFavorite: Boolean,
    callbacks: DetailCallbacks,
    onSlideshowSelection: ((Collection<Long>) -> Unit)?,
    onAddToAlbum: ((List<Long>) -> Unit)?,
    export: LumeMenuItem?,
    notThisPerson: String? = null,
    onRemoveFromTrip: (() -> Unit)? = null,
): List<LumeMenuSection> {
    val any = ids.isNotEmpty()
    return buildList {
        if (onSlideshowSelection != null) {
            add(
                LumeMenuSection(
                    listOf(LumeMenuItem(stringResource(R.string.detail_slideshow), LumeIcons.Play, enabled = ids.size >= 2) { onSlideshowSelection(ids) }),
                ),
            )
        }
        if (mode == DetailMode.TRASH) return@buildList
        add(
            LumeMenuSection(
                listOfNotNull(
                    LumeMenuItem(
                        stringResource(if (allFavorite) R.string.detail_unfavorite else R.string.detail_favorite),
                        if (allFavorite) LumeIcons.HeartFill else LumeIcons.Heart,
                        enabled = any,
                    ) { callbacks.favorite(ids, !allFavorite) },
                    if (mode == DetailMode.NORMAL) {
                        onAddToAlbum?.let { open -> LumeMenuItem(stringResource(R.string.album_add_to), LumeIcons.AddToAlbum, enabled = any) { open(ids.toList()) } }
                    } else {
                        null
                    },
                ),
            ),
        )
        if (mode == DetailMode.HIDDEN) {
            add(LumeMenuSection(listOf(LumeMenuItem(stringResource(R.string.detail_unhide), LumeIcons.Eye, enabled = any) { callbacks.unhide(ids) })))
            if (export != null) add(LumeMenuSection(listOf(export)))
        } else {
            add(LumeMenuSection(listOf(LumeMenuItem(stringResource(R.string.detail_hide), LumeIcons.EyeSlash, enabled = any) { callbacks.hide(ids) })))
        }
        if (onRemoveFromTrip != null) {
            add(
                LumeMenuSection(
                    listOf(LumeMenuItem(stringResource(R.string.trip_remove), LumeIcons.Trash, enabled = any, onClick = onRemoveFromTrip)),
                ),
            )
        }
        if (notThisPerson != null) {
            add(LumeMenuSection(listOf(LumeMenuItem(notThisPerson, LumeIcons.PersonFill, enabled = any) { callbacks.removeFromAlbum(ids) })))
        }
    }
}

@Composable
private fun BarButtons(
    bar: DetailBarState,
    actions: DetailBarActions,
    modifier: Modifier = Modifier,
    onSlideshow: (() -> Unit)? = null,
    slideshowVisible: Boolean = true,
    leadingTitle: Boolean = false,
    center: @Composable () -> Unit = {},
) {
    var menuOpen by remember { mutableStateOf(false) }
    var selectionMenuOpen by remember { mutableStateOf(false) }
    val overMedia = bar.overMedia
    Row(
        modifier.fillMaxWidth().height(LargeTitleTopBarDefaults.TitleRowHeight).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (bar.selecting) {
            GlassCapsuleButton(
                stringResource(if (bar.allSelected) R.string.detail_deselect_all else R.string.detail_select_all),
                { actions.onSelectAll(!bar.allSelected) },
                overMedia = overMedia,
            )
        } else {
            GlassCircleButton(LumeIcons.ChevronLeft, stringResource(R.string.detail_back), actions.onBack, overMedia = overMedia)
        }
        val leading = leadingTitle && !bar.selecting
        Box(
            Modifier.weight(1f).padding(start = if (leading) 10.dp else 8.dp, end = 8.dp),
            contentAlignment = if (leading) Alignment.CenterStart else Alignment.Center,
        ) { center() }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (bar.selecting) {
                if (actions.selectionMenu.isNotEmpty()) {
                    LumeMenuBox(expanded = selectionMenuOpen, onDismissRequest = { selectionMenuOpen = false }, sections = actions.selectionMenu) {
                        GlassCircleButton(
                            LumeIcons.Ellipsis,
                            stringResource(R.string.collections_more),
                            { selectionMenuOpen = true },
                            overMedia = overMedia,
                        )
                    }
                }
                GlassCircleButton(LumeIcons.Close, stringResource(R.string.detail_close_selection), actions.onCancel, overMedia = overMedia)
            } else {
                if (onSlideshow != null) {
                    AnimatedVisibility(
                        visible = slideshowVisible,
                        enter = fadeIn(LumeMotion.smooth()) + scaleIn(LumeMotion.bouncy(), initialScale = 0.8f),
                        exit = fadeOut(LumeMotion.snappy()) + scaleOut(LumeMotion.snappy(), targetScale = 0.8f),
                    ) {
                        GlassCircleButton(
                            LumeIcons.PlayFill,
                            stringResource(R.string.detail_slideshow),
                            onSlideshow,
                            overMedia = overMedia,
                            iconSize = 18.dp,
                        )
                    }
                }
                val menu = actions.menu
                if (menu != null) {
                    LumeMenuBox(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        sections = menu.sections,
                        header = menu.header,
                    ) {
                        GlassCircleButton(
                            LumeIcons.Ellipsis,
                            stringResource(R.string.collections_more),
                            { menuOpen = true },
                            overMedia = overMedia,
                        )
                    }
                }
                if (bar.canSelect) GlassCapsuleButton(stringResource(R.string.detail_select), actions.onSelect, overMedia = overMedia)
            }
        }
    }
}

@Composable
private fun CompactTopBar(
    bar: DetailBarState,
    actions: DetailBarActions,
    collapse: () -> Float,
    leadingTitle: Boolean = false,
    onSlideshow: (() -> Unit)? = null,
    slideshowVisible: Boolean = true,
) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Box(Modifier.fillMaxWidth()) {
        ScrollEdgeEffect(Modifier.matchParentSize(), alpha = collapse)
        BarButtons(
            bar,
            actions,
            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility),
            onSlideshow = onSlideshow,
            slideshowVisible = slideshowVisible,
            leadingTitle = leadingTitle,
        ) {
            val leading = leadingTitle && !bar.selecting
            val align = if (leading) TextAlign.Start else TextAlign.Center
            Column(
                Modifier.graphicsLayer { alpha = collapse() }.semantics(mergeDescendants = true) { heading() },
                horizontalAlignment = if (leading) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                BasicText(
                    bar.title,
                    style = (if (leading) type.subheadline.copy(fontWeight = FontWeight.SemiBold) else type.headline)
                        .copy(color = colors.label, textAlign = align),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (bar.subtitle != null) {
                    BasicText(
                        bar.subtitle,
                        style = (if (leading) type.caption1 else type.footnote).copy(color = colors.label, textAlign = align),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailTopBar(bar: DetailBarState, actions: DetailBarActions, onSlideshow: (() -> Unit)?) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val scrim = colors.mediaScrim
    val overMedia = bar.overMedia
    val titleColor = if (overMedia) Color.White else colors.label
    val subtitleColor = if (overMedia) Color.White.copy(alpha = 0.85f) else colors.secondaryLabel
    Box(Modifier.fillMaxWidth()) {
        if (overMedia) {
            Box(
                Modifier.matchParentSize().drawBehind {
                    val h = size.height + 40.dp.toPx()
                    drawRect(Brush.verticalGradient(0f to scrim, 1f to Color.Transparent, endY = h), size = size.copy(height = h))
                },
            )
        }
        Column(Modifier.windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)) {
            BarButtons(bar, actions, onSlideshow = onSlideshow)
            BasicText(
                bar.title,
                style = type.largeTitle.copy(color = titleColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .height(TitleBlockHeight)
                    .semantics { heading() },
            )
            BasicText(
                bar.subtitle ?: "",
                style = type.subheadline.copy(color = subtitleColor, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp).height(LargeTitleTopBarDefaults.SubtitleHeight),
            )
        }
    }
}

@Composable
private fun DetailSelectionBar(
    selection: SelectionState,
    mode: DetailMode,
    kinds: SelectionKinds,
    callbacks: DetailCallbacks,
    onTrash: () -> Unit,
) {
    val ids = selection.ids
    val any = ids.isNotEmpty()
    val colors = LumeTheme.colors
    val n = ids.size
    val count = LocalFormats.number(n)
    val known = kinds.photos + kinds.videos == n
    val label = when {
        !any -> stringResource(R.string.detail_select_items)
        known && kinds.videos == 0 -> pluralStringResource(R.plurals.detail_selected_photos, n, count)
        known && kinds.photos == 0 -> pluralStringResource(R.plurals.detail_selected_videos, n, count)
        else -> pluralStringResource(R.plurals.detail_selected_items, n, count)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets(bottom = 12.dp)))
            .padding(horizontal = 16.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val countLabel: @Composable (Modifier) -> Unit = { m ->
            Box(m, contentAlignment = Alignment.Center) {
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
        }
        when (mode) {
            DetailMode.TRASH -> {
                GlassCapsuleButton(stringResource(R.string.detail_delete), { callbacks.deleteForever(ids) }, enabled = any)
                countLabel(Modifier.weight(1f))
                GlassCapsuleButton(stringResource(R.string.detail_recover), { callbacks.recover(ids) }, tinted = true, enabled = any)
            }
            DetailMode.HIDDEN, DetailMode.NORMAL -> {
                GlassActionButton(GlassAction(LumeIcons.Share, stringResource(R.string.detail_share), { callbacks.share(ids) }, enabled = any))
                countLabel(Modifier.weight(1f))
                GlassActionButton(GlassAction(LumeIcons.Trash, stringResource(R.string.detail_delete), onTrash, enabled = any))
            }
        }
    }
}

@Composable
internal fun LockedState(title: String, onUnlock: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Box(modifier.fillMaxSize().padding(horizontal = 36.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LumeIcon(LumeIcons.LockFill, null, tint = colors.secondaryLabel, size = 44.dp)
            Spacer(Modifier.height(14.dp))
            BasicText(
                stringResource(R.string.locked_title),
                style = type.title3.copy(color = colors.label, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            )
            Spacer(Modifier.height(6.dp))
            BasicText(
                stringResource(R.string.locked_body, title),
                style = type.body.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
            )
            Spacer(Modifier.height(20.dp))
            GlassCapsuleButton(stringResource(R.string.locked_view), onUnlock, tinted = true)
        }
    }
}

@Composable
private fun EmptyState(title: String, body: String?, modifier: Modifier) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Box(modifier.fillMaxSize().padding(horizontal = 36.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicText(title, style = type.title3.copy(color = colors.label, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
            if (body != null) BasicText(body, style = type.body.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center))
        }
    }
}

private fun shareIntent(event: DetailEvent.Share): Intent {
    val intent = if (event.uris.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, event.uris.first())
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(event.uris))
    }
    return intent.setType(event.mimeType).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
