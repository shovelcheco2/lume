package io.github.shovelcheco2.lume.feature.collections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassTabItem
import io.github.shovelcheco2.lume.core.designsystem.components.ContextMenuStill
import io.github.shovelcheco2.lume.core.designsystem.components.LumeConfirmPanel
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuPanel
import io.github.shovelcheco2.lume.core.designsystem.components.LumeSheetStill
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.collections.CollectionSection
import io.github.shovelcheco2.lume.core.media.collections.SmartCollection
import io.github.shovelcheco2.lume.core.media.memories.SummaryTile
import io.github.shovelcheco2.lume.core.media.memories.TileSize
import io.github.shovelcheco2.lume.feature.memories.ui.MemoriesUi
import io.github.shovelcheco2.lume.feature.memories.ui.MemoryCardUi
import io.github.shovelcheco2.lume.feature.library.ContextMenuExtras
import io.github.shovelcheco2.lume.feature.library.LibraryBottomBar
import io.github.shovelcheco2.lume.feature.library.LibraryScreenState
import io.github.shovelcheco2.lume.feature.library.LocalMediaImage
import io.github.shovelcheco2.lume.feature.library.SelectionState
import io.github.shovelcheco2.lume.feature.library.libraryContextMenu
import io.github.shovelcheco2.lume.feature.library.rememberLibraryScreenState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "b+pt+BR-w402dp-h874dp-xxhdpi")
class CollectionsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun snap(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { LumeTheme(darkTheme = dark) { WithFakeImages(content) } }
        compose.waitForIdle()
        // Lets delayed effects (the scrolled states) run before the capture.
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNode(isRoot()).captureRoboImage("build/outputs/roborazzi/collections_$name${if (dark) "_dark" else ""}.png")
    }

    @Test fun collections() = snap("screen") { FakeCollections() }
    @Test fun collectionsDark() = snap("screen", dark = true) { FakeCollections() }

    @Config(qualifiers = "b+pt+BR-w402dp-h2300dp-xxhdpi")
    @Test fun collectionsFull() = snap("screen_full") { FakeCollections() }

    @Config(qualifiers = "b+pt+BR-w402dp-h2300dp-xxhdpi")
    @Test fun collectionsFullDark() = snap("screen_full", dark = true) { FakeCollections() }

    @Test fun places() = snap("places") { FakePlaces() }
    @Test fun placesDark() = snap("places", dark = true) { FakePlaces() }

    @Test fun collapsed() = snap("collapsed") { FakeCollections(collapsed = setOf(CollectionSection.PINNED)) }
    @Test fun collapsedDark() = snap("collapsed", dark = true) { FakeCollections(collapsed = setOf(CollectionSection.PINNED)) }

    @Test fun newAlbumAlert() = snap("alert_new_album") { FakeCollections(overlay = CollectionsOverlay.ALERT_NEW_ALBUM) }
    @Test fun newAlbumAlertDark() = snap("alert_new_album", dark = true) {
        FakeCollections(overlay = CollectionsOverlay.ALERT_NEW_ALBUM)
    }

    @Test fun albumDetail() = snap("album") { FakeDetail(DetailHeader(title = "Paris 2025 (eu)", albumId = 3, count = FakeItems.size)) }
    @Test fun albumDetailDark() = snap("album", dark = true) {
        FakeDetail(DetailHeader(title = "Paris 2025 (eu)", albumId = 3, count = FakeItems.size))
    }

    @Test fun albumHero() = snap("album_hero") { FakeDetail(heroHeader) }
    @Test fun albumHeroDark() = snap("album_hero", dark = true) { FakeDetail(heroHeader) }

    @Test fun albumHeroCollapsed() = snap("album_hero_collapsed") { FakeDetail(heroHeader, scrollTo = 30) }
    @Test fun albumHeroCollapsedDark() = snap("album_hero_collapsed", dark = true) { FakeDetail(heroHeader, scrollTo = 30) }

    @Test fun hiddenHeader() = snap("hidden_header") { FakeDetail(hiddenHeader, mode = DetailMode.HIDDEN, scrollTo = 9) }
    @Test fun hiddenHeaderDark() = snap("hidden_header", dark = true) { FakeDetail(hiddenHeader, mode = DetailMode.HIDDEN, scrollTo = 9) }

    @Test fun contextMenu() = snap("context_menu") { FakeContextMenu() }
    @Test fun contextMenuDark() = snap("context_menu", dark = true) { FakeContextMenu() }

    @Test fun deletePopover() = snap("delete_popover") { FakeDeletePopover() }
    @Test fun deletePopoverDark() = snap("delete_popover", dark = true) { FakeDeletePopover() }

    @Test fun profile() = snap("profile") { FakeProfile() }
    @Test fun profileDark() = snap("profile", dark = true) { FakeProfile() }

    @Test fun albumMenu() = snap("album_menu") { FakeAlbumMenu(heroHeader) }
    @Test fun albumMenuDark() = snap("album_menu", dark = true) { FakeAlbumMenu(heroHeader) }

    @Test fun folderMenu() = snap("folder_menu") { FakeAlbumMenu(folderHeader) }
    @Test fun folderMenuDark() = snap("folder_menu", dark = true) { FakeAlbumMenu(folderHeader) }

    @Test fun deleteAlbumAlert() = snap("alert_delete_album") { FakeDeleteAlert() }
    @Test fun deleteAlbumAlertDark() = snap("alert_delete_album", dark = true) { FakeDeleteAlert() }

    @Test fun addPhotos() = snap("add_photos") { FakeAddPhotos() }
    @Test fun addPhotosDark() = snap("add_photos", dark = true) { FakeAddPhotos() }

    @Test fun albumShowSummary() = snap("album_show_summary") { FakeDetail(summaryHeader, offerSummary = true) }
    @Test fun albumShowSummaryDark() = snap("album_show_summary", dark = true) { FakeDetail(summaryHeader, offerSummary = true) }

    @Test fun albumSummary() = snap("album_summary") { FakeDetail(summaryHeader, summary = fakeSummary) }
    @Test fun albumSummaryDark() = snap("album_summary", dark = true) { FakeDetail(summaryHeader, summary = fakeSummary) }

    @Test fun hiddenLocked() = snap("hidden_locked") {
        FakeDetail(DetailHeader(smart = SmartCollection.HIDDEN, count = 3), mode = DetailMode.HIDDEN, locked = true)
    }

    @Test fun hiddenLockedDark() = snap("hidden_locked", dark = true) {
        FakeDetail(DetailHeader(smart = SmartCollection.HIDDEN, count = 3), mode = DetailMode.HIDDEN, locked = true)
    }
}

private object NoCallbacks : DetailCallbacks

@Composable
private fun FakeCollections(
    collapsed: Set<CollectionSection> = emptySet(),
    overlay: CollectionsOverlay = CollectionsOverlay.NONE,
) {
    val ui = remember(collapsed) { fakeCollectionsUi(collapsed) }
    Box(Modifier.fillMaxSize()) {
        CollectionsScreen(
            ui, NoCallbacks, onNavigate = {}, Modifier, rememberLazyListState(), overlay,
            memories = fakeMemories, animate = false,
        )
        if (overlay != CollectionsOverlay.ALERT_NEW_ALBUM) {
            Box(Modifier.align(Alignment.BottomCenter)) {
                LibraryBottomBar(
                    tabs = listOf(
                        GlassTabItem("Fototeca", LumeIcons.Library, LumeIcons.LibraryFill),
                        GlassTabItem("Coleções", LumeIcons.Collections, LumeIcons.CollectionsFill),
                    ),
                    selectedTab = 1,
                    onSelectTab = {},
                    onSearch = {},
                    library = null,
                )
            }
        }
    }
}

private val fakeMemories = MemoriesUi(
    memories = listOf(
        MemoryCardUi(1, "Paris", "NOVEMBRO DE 2025", FakeItems[40], favorite = true),
        MemoryCardUi(2, "Neste Dia", "9 DE DEZEMBRO", FakeItems[70], favorite = false),
        MemoryCardUi(3, "Natal de 2024", "24–25 DE DEZ. DE 2024", FakeItems[90], favorite = false),
    ),
)

private val fakeSummary = summaryBlocks(
    FakeItems.filterIndexed { i, _ -> i % 2 == 0 }.mapIndexed { i, item ->
        SummaryTile(item, if (i % 5 == 1) TileSize.Large else TileSize.Small)
    },
)

private val heroItems = FakeItems.take(16)
private val heroHeader = DetailHeader(title = "Idle", albumId = 2, count = heroItems.size, cover = heroItems[4])
private val folderHeader = DetailHeader(title = "Camera", device = true, count = heroItems.size, cover = heroItems[4])
private val summaryHeader = DetailHeader(title = "Paris 2025 (eu)", albumId = 3, count = FakeItems.size, cover = FakeItems[40])
private val hiddenHeader = DetailHeader(smart = SmartCollection.HIDDEN, count = FakeItems.size)

@Composable
private fun FakeDetail(
    header: DetailHeader,
    mode: DetailMode = DetailMode.NORMAL,
    locked: Boolean = false,
    scrollTo: Int? = null,
    selection: SelectionState = SelectionState(),
    screen: LibraryScreenState = rememberLibraryScreenState(),
    summary: List<SummaryBlock>? = null,
    offerSummary: Boolean = false,
) {
    val list = if (header.cover != null && header.count == heroItems.size) heroItems else FakeItems
    val items = remember { flowOf(PagingData.from(list)) }.collectAsLazyPagingItems()
    if (scrollTo != null) {
        LaunchedEffect(Unit) {
            snapshotFlow { screen.gridState.layoutInfo.totalItemsCount }.first { it > 0 }
            delay(500)
            screen.gridState.scrollToItem(scrollTo.coerceAtMost(list.lastIndex))
        }
    }
    CollectionDetailScreen(
        header = header,
        mode = mode,
        items = items,
        selection = selection,
        screen = screen,
        callbacks = NoCallbacks,
        locked = locked,
        onUnlock = {},
        onBack = {},
        onOpen = {},
        onSlideshow = {},
        filterable = mode == DetailMode.NORMAL,
        onSearch = {},
        onAddPhotos = if (header.albumId != null) ({}) else null,
        summary = summary,
        onSummary = if (offerSummary || summary != null) ({}) else null,
    )
}

@Composable
private fun FakeAlbumMenu(header: DetailHeader) {
    Box(Modifier.fillMaxSize()) {
        FakeDetail(header, scrollTo = 30)
        val menu = collectionMenu(
            header = header,
            title = header.title.orEmpty(),
            subtitle = "${header.count} Itens",
            icon = LumeIcons.Collections,
            cover = header.cover,
            empty = false,
            onShare = {},
            onAddPhotos = if (header.albumId != null) ({}) else null,
            onRename = {},
            onDelete = {},
        )!!
        LumeMenuPanel(menu.sections, {}, Modifier.padding(start = 16.dp, top = 30.dp), header = menu.header)
    }
}

@Composable
private fun FakeDeleteAlert() {
    val colors = LumeTheme.colors
    Box(Modifier.fillMaxSize()) {
        FakeDetail(heroHeader, scrollTo = 30)
        Box(Modifier.fillMaxSize().background(colors.mediaScrim.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
            AlbumAlertPreview(AlbumAlert.Delete(2, "Paris 2025 (eu)", folder = false), text = "")
        }
    }
}

@Composable
private fun FakeAddPhotos() {
    val colors = LumeTheme.colors
    val items = remember { flowOf(PagingData.from(FakeItems)) }.collectAsLazyPagingItems()
    Box(Modifier.fillMaxSize()) {
        FakeDetail(heroHeader)
        Box(Modifier.fillMaxSize().background(colors.mediaScrim.copy(alpha = 0.3f)))
        LumeSheetStill(Modifier.padding(top = 34.dp)) {
            AddPhotosContent(
                items = items,
                picked = setOf(FakeItems[FakeItems.lastIndex].id, FakeItems[FakeItems.lastIndex - 4].id),
                onToggle = {},
                onCancel = {},
                onAdd = {},
            )
        }
    }
}

@Composable
private fun FakeContextMenu() {
    Box(Modifier.fillMaxSize()) {
        FakeDetail(heroHeader)
        val item = heroItems[13]
        val model = libraryContextMenu(
            item,
            NoCallbacks,
            ContextMenuExtras(onAddToAlbum = {}, onShowInLibrary = {}, onSetCover = {}, onRemoveFromAlbum = {}),
        )
        val density = LocalDensity.current
        val anchor = with(density) {
            val cell = (402.dp.toPx() - 4.dp.toPx()) / 3
            Rect(cell + 2.dp.toPx(), 640.dp.toPx(), 2 * cell + 2.dp.toPx(), 640.dp.toPx() + cell)
        }
        ContextMenuStill(anchor, model.sections, previewAspectRatio = 3f / 4f, quickActions = model.quickActions) {
            LocalMediaImage.current(item, ContentScale.Crop, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun FakeDeletePopover() {
    Box(Modifier.fillMaxSize()) {
        FakeDetail(heroHeader, selection = SelectionState(active = true, ids = setOf(heroItems[0].id)))
        LumeConfirmPanel(
            message = "Deseja apagar esta foto ou removê-la deste álbum?",
            actionLabel = "Apagar",
            onConfirm = {},
            secondaryLabel = "Remover do Álbum",
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 80.dp),
        )
    }
}

@Composable
private fun FakeProfile() {
    val colors = LumeTheme.colors
    Box(Modifier.fillMaxSize()) {
        FakeCollections()
        Box(Modifier.fillMaxSize().background(colors.mediaScrim.copy(alpha = 0.3f)))
        LumeSheetStill(Modifier.padding(top = 34.dp)) {
            ProfileContent(fakeCollectionsUi().profile, NoCallbacks, onClose = {})
        }
    }
}

@Composable
private fun FakePlaces() {
    val cities = listOf("Rio de Janeiro" to 412, "São Paulo" to 230, "Florianópolis" to 96, "Lisboa" to 54, "Ouro Preto" to 31, "Paraty" to 12)
    TileGridScreen(
        title = "Lugares",
        tiles = cities.mapIndexed { i, (city, count) ->
            CollectionTile("place:BR||$city", TileKind.PLACE, title = city, cover = FakeItems[i * 7], count = count)
        },
        onBack = {},
        open = {},
        menu = { emptyList() },
        onNewAlbum = null,
        onNewFolder = null,
        emptyText = "",
    )
}
