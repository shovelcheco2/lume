package io.github.shovelcheco2.lume.core.designsystem.chrome

import io.github.shovelcheco2.lume.core.designsystem.ScreenshotTest
import io.github.shovelcheco2.lume.core.designsystem.catalog.ChromeDemoButtons
import io.github.shovelcheco2.lume.core.designsystem.catalog.ChromeDemoScreen
import io.github.shovelcheco2.lume.core.designsystem.catalog.ChromeDemoSegmented
import io.github.shovelcheco2.lume.core.designsystem.catalog.ChromeDemoTabBar
import io.github.shovelcheco2.lume.core.designsystem.catalog.ChromeDemoTopBar
import io.github.shovelcheco2.lume.core.designsystem.catalog.ChromeDemoTopBarOverMedia
import io.github.shovelcheco2.lume.core.designsystem.catalog.ChromeDemoViewerToolbar
import org.junit.Test

class ChromeScreenshotTest : ScreenshotTest() {
    @Test fun tabBarPhotos() = snap("chrome_tabbar_photos") { ChromeDemoTabBar(overPhotos = true) }
    @Test fun tabBarPhotosDark() = snap("chrome_tabbar_photos", dark = true) { ChromeDemoTabBar(overPhotos = true) }
    @Test fun tabBarPlain() = snap("chrome_tabbar_plain") { ChromeDemoTabBar(overPhotos = false) }
    @Test fun tabBarPlainDark() = snap("chrome_tabbar_plain", dark = true) { ChromeDemoTabBar(overPhotos = false) }

    @Test fun buttons() = snap("chrome_buttons") { ChromeDemoButtons() }
    @Test fun buttonsDark() = snap("chrome_buttons", dark = true) { ChromeDemoButtons() }

    @Test fun viewerToolbar() = snap("chrome_viewer_toolbar") { ChromeDemoViewerToolbar() }
    @Test fun viewerToolbarDark() = snap("chrome_viewer_toolbar", dark = true) { ChromeDemoViewerToolbar() }

    @Test fun segmented() = snap("chrome_segmented") { ChromeDemoSegmented() }
    @Test fun segmentedDark() = snap("chrome_segmented", dark = true) { ChromeDemoSegmented() }

    @Test fun topBarExpanded() = snap("chrome_topbar_expanded") { ChromeDemoTopBar() }
    @Test fun topBarExpandedDark() = snap("chrome_topbar_expanded", dark = true) { ChromeDemoTopBar() }
    @Test fun topBarCollapsed() = snap("chrome_topbar_collapsed") { ChromeDemoTopBar(initialScroll = 400) }
    @Test fun topBarCollapsedDark() = snap("chrome_topbar_collapsed", dark = true) { ChromeDemoTopBar(initialScroll = 400) }

    @Test fun topBarOverMedia() = snap("chrome_topbar_media") { ChromeDemoTopBarOverMedia() }
    @Test fun topBarOverMediaDark() = snap("chrome_topbar_media", dark = true) { ChromeDemoTopBarOverMedia() }

    @Test fun screen() = snap("chrome_screen") { ChromeDemoScreen() }
    @Test fun screenDark() = snap("chrome_screen", dark = true) { ChromeDemoScreen() }
}
