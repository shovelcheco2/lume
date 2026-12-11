package io.github.shovelcheco2.lume.feature.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.isRoot
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.media.permission.MediaPermissionState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "b+pt+BR-w402dp-h874dp-xxhdpi")
class LibraryScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun snap(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { LumeTheme(darkTheme = dark) { content() } }
        compose.waitForIdle()
        compose.onNode(isRoot()).captureRoboImage("build/outputs/roborazzi/library_$name${if (dark) "_dark" else ""}.png")
    }

    @Test fun grid() = snap("grid") { FakeLibraryScreen() }
    @Test fun gridDark() = snap("grid", dark = true) { FakeLibraryScreen() }
    @Test fun gridCompact() = snap("grid_compact") { FakeLibraryScreen(scrolledUp = true) }
    @Test fun gridCompactDark() = snap("grid_compact", dark = true) { FakeLibraryScreen(scrolledUp = true) }
    @Test fun grid5() = snap("grid_5") { FakeLibraryScreen(level = 1, scrolledUp = true) }
    @Test fun grid9() = snap("grid_9") { FakeLibraryScreen(level = 2, scrolledUp = true) }
    @Test fun grid13() = snap("grid_13") { FakeLibraryScreen(level = 3, scrolledUp = true) }
    @Test fun aspect() = snap("grid_aspect") { FakeLibraryScreen(aspectGrid = true) }

    @Test fun years() = snap("years") { FakeLibraryScreen(view = LibraryView.YEARS) }
    @Test fun yearsDark() = snap("years", dark = true) { FakeLibraryScreen(view = LibraryView.YEARS) }
    @Test fun months() = snap("months") { FakeLibraryScreen(view = LibraryView.MONTHS) }
    @Test fun monthsDark() = snap("months", dark = true) { FakeLibraryScreen(view = LibraryView.MONTHS) }

    @Test fun selection() = snap("selection") {
        FakeLibraryScreen(selection = SelectionState(active = true, ids = (405L..418L).toSet()))
    }

    @Test fun selectionDark() = snap("selection", dark = true) {
        FakeLibraryScreen(selection = SelectionState(active = true, ids = (405L..418L).toSet()))
    }

    @Test fun selectionPeek() = snap("selection_peek") {
        FakeLibraryScreen(selection = SelectionState(active = true, ids = setOf(405L, 406L, 409L)), peekId = 410L)
    }

    @Test fun selectionPeekDark() = snap("selection_peek", dark = true) {
        FakeLibraryScreen(selection = SelectionState(active = true, ids = setOf(405L, 406L, 409L)), peekId = 410L)
    }

    @Test fun filterMenu() = snap("filter_menu") { FakeLibraryScreen(menuOpen = true) }
    @Test fun filterMenuDark() = snap("filter_menu", dark = true) { FakeLibraryScreen(menuOpen = true) }
    @Test fun filterSubmenu() = snap("filter_menu_filter") { FakeLibraryScreen(menuOpen = true, submenu = "Filtrar") }
    @Test fun filterSubmenuDark() = snap("filter_menu_filter", dark = true) { FakeLibraryScreen(menuOpen = true, submenu = "Filtrar") }
    @Test fun filterSubmenuScreenshots() = snap("filter_menu_filter_screenshots") {
        FakeLibraryScreen(menuOpen = true, submenu = "Filtrar", filter = LibraryFilter.SCREENSHOTS)
    }
    @Test fun filterSubmenuNoAlbumDark() = snap("filter_menu_filter_no_album", dark = true) {
        FakeLibraryScreen(menuOpen = true, submenu = "Filtrar", filter = LibraryFilter.NOT_IN_ANY_ALBUM)
    }
    @Test fun viewSubmenu() = snap("filter_menu_view") {
        FakeLibraryScreen(menuOpen = true, submenu = "Opções de visualização")
    }
    @Test fun viewSubmenuDark() = snap("filter_menu_view", dark = true) {
        FakeLibraryScreen(menuOpen = true, submenu = "Opções de visualização")
    }
    @Test fun viewSubmenuScreenshotsOff() = snap("filter_menu_view_screenshots_off") {
        FakeLibraryScreen(menuOpen = true, submenu = "Opções de visualização", showScreenshots = false)
    }

    @Test fun denied() = snap("denied") { FakeLibraryScreen(permission = MediaPermissionState.Denied) }
    @Test fun deniedDark() = snap("denied", dark = true) { FakeLibraryScreen(permission = MediaPermissionState.Denied) }
    @Test fun partial() = snap("partial") { FakeLibraryScreen(permission = MediaPermissionState.Partial) }
}
