package io.github.shovelcheco2.lume.feature.library

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuPanel
import io.github.shovelcheco2.lume.core.designsystem.components.PeekStill
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassTabItem
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.model.DateGranularity
import io.github.shovelcheco2.lume.core.media.model.DateGroup
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.MediaType
import io.github.shovelcheco2.lume.core.media.model.MotionPhotoInfo
import io.github.shovelcheco2.lume.core.media.permission.MediaPermissionState
import kotlinx.coroutines.flow.flowOf
import java.util.Calendar
import java.util.TimeZone

private val palette = listOf(
    Color(0xFF6FA8DC) to Color(0xFF2E5C8A),
    Color(0xFFF6B26B) to Color(0xFFB45F06),
    Color(0xFF93C47D) to Color(0xFF38761D),
    Color(0xFFE06666) to Color(0xFF85200C),
    Color(0xFFB4A7D6) to Color(0xFF4C3B8A),
    Color(0xFFFFD966) to Color(0xFFBF9000),
    Color(0xFF76A5AF) to Color(0xFF134F5C),
    Color(0xFFD5A6BD) to Color(0xFF741B47),
)

val FakeImage: MediaImageRenderer = { item, _, modifier ->
    val (light, dark) = palette[(item.id % palette.size).toInt()]
    Box(
        modifier.drawBehind {
            drawRect(Brush.verticalGradient(listOf(light, dark)))
            val s = (item.id % 5).toFloat()
            drawCircle(Color.White.copy(alpha = 0.55f), radius = size.minDimension * (0.1f + 0.03f * s), center = Offset(size.width * (0.25f + 0.12f * s), size.height * 0.3f))
            drawRect(Color.Black.copy(alpha = 0.25f), topLeft = Offset(0f, size.height * (0.62f + 0.04f * s)))
        },
    )
}

fun fakeItems(count: Int = 420): List<MediaItem> {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    cal.set(2024, Calendar.JANUARY, 3, 10, 0, 0)
    val start = cal.timeInMillis
    val step = 2L * 24 * 3600 * 1000 / 3
    return List(count) { i ->
        val t = start + i * step
        cal.timeInMillis = t
        val day = cal.get(Calendar.YEAR) * 10000 + (cal.get(Calendar.MONTH) + 1) * 100 + cal.get(Calendar.DAY_OF_MONTH)
        val id = i.toLong() + 1
        val video = i % 11 == 4
        MediaItem(
            id = id,
            volume = "external_primary",
            uri = Uri.parse("content://media/external/images/media/$id"),
            displayName = "IMG_$id.jpg",
            mimeType = if (video) "video/mp4" else "image/jpeg",
            type = if (video) MediaType.VIDEO else MediaType.IMAGE,
            dateTaken = t,
            localDay = day,
            dateModified = t,
            width = 4032,
            height = 3024,
            orientation = 0,
            durationMs = if (video) (i * 7919L % 180_000) + 4_000 else 0,
            sizeBytes = 1,
            bucketId = 1,
            bucketName = "Camera",
            relativePath = "DCIM/Camera/",
            isFavorite = i % 13 == 2,
            isTrashed = false,
            isHidden = false,
            motionPhoto = if (i % 17 == 6) MotionPhotoInfo(1, 0) else null,
            livePhotoVideo = null,
        )
    }
}

fun fakeYears(items: List<MediaItem>): List<YearCard> =
    items.groupBy { it.localDay / 10000 }.map { (year, list) ->
        YearCard(DateGroup(DateGranularity.YEAR, year, list.size, list.first().dateTaken, list.last().dateTaken, list.last().id), list[list.size / 2])
    }

fun fakeMonths(items: List<MediaItem>): List<MonthCard> =
    items.groupBy { it.localDay / 100 }.map { (month, list) ->
        MonthCard(
            DateGroup(DateGranularity.MONTH, month, list.size, list.first().dateTaken, list.last().dateTaken, list.last().id),
            listOf(list[list.size / 2], list[1], list[list.size / 3], list.last()),
        )
    }

private val FakeItems = fakeItems()

@Composable
fun FakeLibraryScreen(
    view: LibraryView = LibraryView.ALL,
    level: Int = 0,
    permission: MediaPermissionState = MediaPermissionState.Full,
    selection: SelectionState = SelectionState(),
    scrolledUp: Boolean = false,
    menuOpen: Boolean = false,
    submenu: String? = null,
    aspectGrid: Boolean = false,
    filter: LibraryFilter = LibraryFilter.ALL,
    showScreenshots: Boolean = true,
    peekId: Long? = null,
    callbacks: LibraryCallbacks = remember { object : LibraryCallbacks {} },
) {
    val items = remember { flowOf(PagingData.from(FakeItems)) }.collectAsLazyPagingItems()
    val screen = rememberLibraryScreenState(view, level)
    remember {
        if (scrolledUp) {
            screen.positionedFor = positionKey(LibraryFilter.ALL, LibrarySort.CAPTURED)
            screen.gridState.requestScrollToItem(FakeItems.size / 2)
        }
    }
    val ui = LibraryUiState(
        permission = permission,
        count = FakeItems.size,
        aspectGrid = aspectGrid,
        filter = filter,
        showScreenshots = showScreenshots,
        years = remember { fakeYears(FakeItems) },
        months = remember { fakeMonths(FakeItems) },
    )
    val tabs = listOf(
        GlassTabItem("Fototeca", LumeIcons.Library, LumeIcons.LibraryFill),
        GlassTabItem("Coleções", LumeIcons.Collections, LumeIcons.CollectionsFill),
    )
    CompositionLocalProvider(LocalMediaImage provides FakeImage) {
        Box(Modifier.fillMaxSize()) {
            GlassBackdropHost(
                content = { m ->
                    LibraryContent(ui, selection, items, screen, callbacks, onOpen = {}, onRequestPermission = {}, onOpenSettings = {}, modifier = m)
                },
                chrome = {
                    Box(Modifier.fillMaxSize()) {
                        LibraryTopBar(ui, selection, items, screen, callbacks, onManageAccess = {}, onSlideshow = {})
                        // Popups cannot be captured with hardware rendering, so the open menu is drawn in place.
                        if (menuOpen) {
                            LumeMenuPanel(
                                filterSections(ui, screen, callbacks),
                                onDismissRequest = {},
                                initialSubmenu = submenu,
                                modifier = Modifier.align(Alignment.TopEnd).padding(top = 60.dp, end = 16.dp),
                            )
                        }
                        val peeked = peekId?.let { id -> FakeItems.first { it.id == id } }
                        val anchor = peeked?.let { cellBounds(screen, it.id) }
                        Box(Modifier.align(Alignment.BottomCenter)) {
                            if (selection.active) {
                                LibrarySelectionBar(selection, callbacks, allFavorite = false)
                            } else {
                                LibraryBottomBar(
                                    tabs = tabs,
                                    selectedTab = 0,
                                    onSelectTab = {},
                                    onSearch = {},
                                    library = if (permission == MediaPermissionState.Denied) {
                                        null
                                    } else {
                                        LibraryBarModel(screen.barCompact, screen.view, {}, {})
                                    },
                                )
                            }
                        }
                        if (peeked != null && anchor != null) {
                            PeekStill(anchor, peeked.previewAspect()) { PeekMedia(peeked, Modifier.fillMaxSize()) }
                        }
                    }
                },
            )
        }
    }
}
