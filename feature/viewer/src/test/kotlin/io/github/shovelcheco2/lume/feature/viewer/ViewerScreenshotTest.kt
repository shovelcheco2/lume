package io.github.shovelcheco2.lume.feature.viewer

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuItem
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuPanel
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuQuickAction
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.MediaType
import io.github.shovelcheco2.lume.core.media.model.MotionPhotoInfo
import io.github.shovelcheco2.lume.core.player.PlaybackState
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
class ViewerScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val items = List(9) { i -> fakeItem(i + 1L, video = i == 6, live = i == 2) }

    private val details = MediaDetails.Empty.copy(
        make = "Google",
        model = "Pixel 9 Pro",
        lens = "Câmera traseira 6,9 mm f/1,68",
        focalLengthMm = 6.9,
        focalLength35mm = 24,
        aperture = 1.68,
        exposureSeconds = 1 / 120.0,
        iso = 64,
        exposureBias = 0.0,
        latitude = -23.5614,
        longitude = -46.6559,
    )

    private val callbacks = object : ViewerCallbacks {
        override suspend fun details(item: MediaItem) = details
    }

    private fun snap(name: String, dark: Boolean, content: @Composable () -> Unit) {
        compose.setContent {
            LumeTheme(darkTheme = dark) {
                CompositionLocalProvider(
                    LocalViewerStill provides FakeStill,
                    LocalViewerLoadsOriginals provides false,
                    LocalViewerLoadsMap provides false,
                    LocalViewerPlaybackPreview provides PlaybackState(isPlaying = true, positionMs = 14_000, durationMs = 47_000),
                ) { content() }
            }
        }
        compose.waitForIdle()
        compose.onNode(isRoot()).captureRoboImage("build/outputs/roborazzi/viewer_$name${if (dark) "_dark" else ""}.png")
    }

    @Composable
    private fun Viewer(index: Int, chrome: Boolean = true, info: Boolean = false) {
        val paging = flowOf(PagingData.from(items)).collectAsLazyPagingItems()
        MediaViewer(
            items = paging,
            request = ViewerRequest(items[index].id, index),
            sourceBounds = { null },
            onCurrentChanged = { _, _ -> },
            onClosed = {},
            callbacks = callbacks,
            animateOpen = false,
            initialChromeVisible = chrome,
            initialInfoOpen = info,
        )
    }

    @Test fun photo() = snap("photo", dark = false) { Viewer(4) }
    @Test fun photoDark() = snap("photo", dark = true) { Viewer(4) }
    @Test fun immersive() = snap("immersive", dark = false) { Viewer(4, chrome = false) }
    @Test fun video() = snap("video", dark = true) { Viewer(6) }
    @Test fun videoLight() = snap("video", dark = false) { Viewer(6) }
    @Test fun live() = snap("live", dark = false) { Viewer(2) }
    @Test fun info() = snap("info", dark = false) { Viewer(4, info = true) }
    @Test fun infoDark() = snap("info", dark = true) { Viewer(4, info = true) }

    @Test fun videoControls() = snap("video_controls", dark = false) { ControlsOverPoster() }
    @Test fun videoControlsDark() = snap("video_controls", dark = true) { ControlsOverPoster() }
    @Test fun videoControlsScrubbing() = snap("video_controls_scrubbing", dark = true) { ControlsOverPoster(scrub = 0.42f) }

    /** The ••• menu drawn in place over the viewer (the popup window is not part of the captured root). */
    @Test fun menuPhoto() = snap("menu_photo", dark = true) { MenuOverViewer(4, isVideo = false) }
    @Test fun menuPhotoLight() = snap("menu_photo", dark = false) { MenuOverViewer(4, isVideo = false) }
    @Test fun menuVideo() = snap("menu_video", dark = true) { MenuOverViewer(6, isVideo = true) }
    @Test fun menuVideoSpeed() = snap("menu_video_speed", dark = true) { MenuOverViewer(6, isVideo = true, speedOpen = true) }

    /** Live Text selection drawn in place: fill, handles and the floating menu (popups are not captured). */
    @Test fun liveTextSelection() = snap("live_text_selection", dark = true) { LiveTextOverViewer(mode = false) }
    @Test fun liveTextMode() = snap("live_text_mode", dark = true) { LiveTextOverViewer(mode = true) }

    @Test fun liveTextMenuPanel() = snap("live_text_menu", dark = true) {
        val noop = {}
        val sections = listOf(
            LumeMenuSection(
                listOf(
                    LumeMenuItem(stringResource(R.string.viewer_live_text_search), LumeIcons.Search, onClick = noop),
                    LumeMenuItem(stringResource(R.string.viewer_live_text_translate), LumeIcons.Translate, onClick = noop),
                ),
            ),
            LumeMenuSection(listOf(LumeMenuItem(stringResource(R.string.viewer_live_text_share), LumeIcons.Share, onClick = noop))),
        )
        val quick = listOf(
            LumeMenuQuickAction(LumeIcons.Copy, stringResource(R.string.viewer_copy), showLabel = true, onClick = noop),
            LumeMenuQuickAction(LumeIcons.SelectAll, stringResource(R.string.viewer_live_text_select_all), showLabel = true, onClick = noop),
        )
        Box(Modifier.fillMaxSize()) {
            Viewer(4)
            LumeMenuPanel(sections = sections, onDismissRequest = {}, quickActions = quick, modifier = Modifier.align(Alignment.Center))
        }
    }

    @Composable
    private fun LiveTextOverViewer(mode: Boolean) {
        val text = remember { textOf("pokes da casa salmao fresco bowl") }
        val state = remember {
            LiveTextState().also {
                it.text = text
                it.bounds = { Rect(0f, 300f, 1080f, 1500f) }
                it.mode = mode
                if (!mode) {
                    it.startSelectionAt(Offset(1080f * 0.3f, 300f + 1200f * 0.45f), 0f)
                    it.selectAll()
                }
            }
        }
        Box(Modifier.fillMaxSize()) {
            Viewer(4)
            LiveTextOverlay(state)
            GlassBackdropHost(content = { m -> Box(m.fillMaxSize()) }, chrome = {
                LiveTextControls(state, chromeShown = true, chromeHeight = 330)
                LiveTextSelectionMenu(state)
            })
        }
    }

    @Composable
    private fun MenuOverViewer(index: Int, isVideo: Boolean, speedOpen: Boolean = false) {
        val noop = {}
        val actions = ViewerMenuActions(
            copy = noop, duplicate = noop, hide = noop, hidden = false, addToAlbum = noop, delete = noop, setSpeed = {},
            pip = noop, wallpaper = noop, openWith = noop,
        )
        val sections = viewerMenuSections(isVideo = isVideo, speed = 1f, actions = actions)
        val speedLabel = stringResource(R.string.viewer_speed)
        Box(Modifier.fillMaxSize()) {
            Viewer(index)
            LumeMenuPanel(
                sections = sections,
                onDismissRequest = {},
                initialSubmenu = if (speedOpen) speedLabel else null,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 6.dp, end = 16.dp),
            )
        }
    }

    @Composable
    private fun ControlsOverPoster(scrub: Float = -1f) {
        val video = items[6]
        GlassBackdropHost(
            content = { modifier ->
                Box(modifier.fillMaxSize().background(if (LumeTheme.colors.isDark) Color.Black else LumeTheme.colors.background)) {
                    FakeStill(video, ContentScale.Fit, Modifier.fillMaxSize())
                }
            },
            chrome = {
                Box(Modifier.fillMaxSize()) {
                    VideoControlsBar(
                        state = PlaybackState(isPlaying = true, positionMs = 14_000, durationMs = 47_000),
                        muted = false,
                        formats = rememberViewerFormats(),
                        onPlayPause = {},
                        onScrubStart = {},
                        onSeek = {},
                        onScrubEnd = {},
                        onToggleMute = {},
                        initialScrubFraction = scrub,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(start = 28.dp, end = 28.dp, bottom = 140.dp)
                            .fillMaxWidth(),
                    )
                }
            },
        )
    }
}

private val palette = listOf(
    Color(0xFF6FA8DC) to Color(0xFF2E5C8A),
    Color(0xFFF6B26B) to Color(0xFFB45F06),
    Color(0xFF93C47D) to Color(0xFF38761D),
    Color(0xFFE06666) to Color(0xFF85200C),
    Color(0xFFB4A7D6) to Color(0xFF4C3B8A),
)

private val FakeStill: ViewerStillRenderer = { item, scale, modifier ->
    val (light, dark) = palette[(item.id % palette.size).toInt()]
    val aspect = item.width.toFloat() / item.height
    Box(modifier, contentAlignment = Alignment.Center) {
        val fill = if (scale == ContentScale.Fit) Modifier.fillMaxWidth().aspectRatio(aspect) else Modifier.fillMaxSize()
        Box(
            fill.drawBehind {
                drawRect(Brush.verticalGradient(listOf(light, dark)))
                drawCircle(Color.White.copy(alpha = 0.6f), radius = size.minDimension * 0.14f, center = Offset(size.width * 0.7f, size.height * 0.32f))
                drawRect(Color.Black.copy(alpha = 0.25f), topLeft = Offset(0f, size.height * 0.68f))
            },
        )
    }
}

private fun fakeItem(id: Long, video: Boolean, live: Boolean): MediaItem {
    val t = 1_765_400_000_000L + id * 3_600_000L
    return MediaItem(
        id = id,
        volume = "external_primary",
        uri = Uri.parse("content://media/external/images/media/$id"),
        displayName = if (video) "VID_$id.mp4" else "IMG_$id.jpg",
        mimeType = if (video) "video/mp4" else "image/jpeg",
        type = if (video) MediaType.VIDEO else MediaType.IMAGE,
        dateTaken = t,
        localDay = 20251211,
        dateModified = t,
        width = if (id % 2 == 0L) 3024 else 4032,
        height = if (id % 2 == 0L) 4032 else 3024,
        orientation = 0,
        durationMs = if (video) 47_000 else 0,
        sizeBytes = 3_400_000,
        bucketId = 1,
        bucketName = "Camera",
        relativePath = "DCIM/Camera/",
        isFavorite = id == 5L,
        isTrashed = false,
        isHidden = false,
        motionPhoto = if (live) MotionPhotoInfo(1, 0) else null,
        livePhotoVideo = null,
    )
}
