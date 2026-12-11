package io.github.shovelcheco2.lume.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.ScreenshotTest
import io.github.shovelcheco2.lume.core.designsystem.catalog.CatalogScreen
import io.github.shovelcheco2.lume.core.designsystem.catalog.CollectionsSample
import io.github.shovelcheco2.lume.core.designsystem.catalog.ToggleStage
import io.github.shovelcheco2.lume.core.designsystem.catalog.ListSample
import io.github.shovelcheco2.lume.core.designsystem.catalog.MediaGridSample
import io.github.shovelcheco2.lume.core.designsystem.catalog.PeopleSample
import io.github.shovelcheco2.lume.core.designsystem.catalog.photoLikeBackground
import io.github.shovelcheco2.lume.core.designsystem.catalog.sampleMenuSections
import io.github.shovelcheco2.lume.core.designsystem.catalog.sampleQuickActions
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import org.junit.Test

class CollectionsScreenshotTest : ScreenshotTest() {
    @Test fun light() = snap("content_collections") { Screen { CollectionsSample() } }

    @Test fun dark() = snap("content_collections", dark = true) { Screen { CollectionsSample() } }
}

class PeopleScreenshotTest : ScreenshotTest() {
    @Test fun light() = snap("content_people") { Screen { PeopleSample() } }

    @Test fun dark() = snap("content_people", dark = true) { Screen { PeopleSample() } }
}

class MediaCellScreenshotTest : ScreenshotTest() {
    @Test fun light() = snap("content_media_cell") { Screen { MediaGridSample() } }

    @Test fun dark() = snap("content_media_cell", dark = true) { Screen { MediaGridSample() } }
}

class MemoryCardScreenshotTest : ScreenshotTest() {
    @Test fun light() = snap("content_memory_card") { Memories() }

    @Test fun dark() = snap("content_memory_card", dark = true) { Memories() }

    @Composable
    private fun Memories() = Screen {
        MemoryCard("Verão", "2022", Modifier.padding(horizontal = 20.dp).fillMaxWidth(), onClick = {}, onPlay = {}) {
            Box(Modifier.fillMaxSize().photoLikeBackground(3))
        }
    }
}

class MenuScreenshotTest : ScreenshotTest() {
    @Test fun light() = snap("content_menu") { MenuOverPhotos() }

    @Test fun dark() = snap("content_menu", dark = true) { MenuOverPhotos() }
}

class ContextMenuScreenshotTest : ScreenshotTest() {
    @Test fun light() = snap("content_context_menu") { ContextOverlay() }

    @Test fun dark() = snap("content_context_menu", dark = true) { ContextOverlay() }
}

class SheetScreenshotTest : ScreenshotTest() {
    @Test fun light() = snap("content_sheet") { SheetPreview() }

    @Test fun dark() = snap("content_sheet", dark = true) { SheetPreview() }
}

class ListScreenshotTest : ScreenshotTest() {
    @Test fun light() = snap("content_list") { ListSample() }

    @Test fun dark() = snap("content_list", dark = true) { ListSample() }
}

class ToggleScreenshotTest : ScreenshotTest() {
    @Test fun light() = snap("content_toggle") { Toggles() }

    @Test fun dark() = snap("content_toggle", dark = true) { Toggles() }

    @Composable
    private fun Toggles() {
        Row(Modifier.padding(24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LumeToggle(true, {})
            LumeToggle(false, {})
            LumeToggle(true, {}, enabled = false)
            LumeToggle(false, {}, enabled = false)
        }
    }

    @Test fun overPhotos() = snap("content_toggle_photos") { ToggleStage() }

    @Test fun overPhotosDark() = snap("content_toggle_photos", dark = true) { ToggleStage() }
}

class CatalogScreenshotTest : ScreenshotTest() {
    @Test fun scrolled() = snap("catalog_scrolled") { CatalogScreen(initialScroll = 1400) }

    @Test fun scrolledDark() = snap("catalog_scrolled", dark = true) { CatalogScreen(initialScroll = 1400) }
}

@Composable
private fun Screen(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(LumeTheme.colors.background).padding(vertical = 12.dp)) { content() }
}

@Composable
private fun PhotoWall(modifier: Modifier) {
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
        repeat(7) { r ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(1.5.dp)) {
                repeat(3) { c -> Box(Modifier.weight(1f).fillMaxSize().photoLikeBackground(r * 3 + c)) }
            }
        }
    }
}

@Composable
private fun MenuOverPhotos() {
    Box(Modifier.size(402.dp, 560.dp)) {
        GlassBackdropHost(
            content = { PhotoWall(it) },
            chrome = {
                Box(Modifier.fillMaxSize().padding(top = 60.dp, end = 20.dp), contentAlignment = Alignment.TopEnd) {
                    LumeMenuPanel(sampleMenuSections(), {}, quickActions = sampleQuickActions())
                }
            },
        )
    }
}

@Composable
private fun ContextOverlay() {
    val density = LocalDensity.current
    val anchor = with(density) { Rect(20.dp.toPx(), 200.dp.toPx(), 154.dp.toPx(), 334.dp.toPx()) }
    Box(Modifier.size(402.dp, 874.dp)) {
        GlassBackdropHost(
            content = { PhotoWall(it) },
            chrome = {
                ContextMenuOverlay(
                    anchor = anchor,
                    progress = { 1f },
                    sections = sampleMenuSections(),
                    onDismissRequest = {},
                    previewAspectRatio = 0.75f,
                ) { Box(Modifier.fillMaxSize().photoLikeBackground(5)) }
            },
        )
    }
}

@Composable
private fun SheetPreview() {
    Box(Modifier.size(402.dp, 874.dp)) {
        GlassBackdropHost(content = { PhotoWall(it) }) {
            SheetScrim(appear = { 1f }, large = { 0f })
            Box(Modifier.fillMaxWidth().height(437.dp).align(Alignment.BottomCenter).padding(8.dp)) {
                SheetSurface({ 0f }) {
                    ListSample()
                }
            }
        }
    }
}
