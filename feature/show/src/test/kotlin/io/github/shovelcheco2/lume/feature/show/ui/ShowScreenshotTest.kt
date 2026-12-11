package io.github.shovelcheco2.lume.feature.show.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedRectangle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.catalog.photoLikeBackground
import io.github.shovelcheco2.lume.feature.show.engine.MosaicLayouts
import io.github.shovelcheco2.lume.feature.show.engine.Scene
import io.github.shovelcheco2.lume.feature.show.engine.ShowSettings
import io.github.shovelcheco2.lume.feature.show.engine.ShowState
import io.github.shovelcheco2.lume.feature.show.engine.ShowTheme
import io.github.shovelcheco2.lume.feature.show.engine.ShowTransition
import io.github.shovelcheco2.lume.feature.show.engine.VideoMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "b+pt+BR-w402dp-h874dp-xxhdpi")
class ShowScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val still: ShowStillRenderer = { item, scale, modifier ->
        if (scale == ContentScale.Fit) {
            Box(modifier, contentAlignment = Alignment.Center) {
                Box(Modifier.aspectRatio(item.aspectOrZero()).photoLikeBackground(item.id.toInt()))
            }
        } else {
            Box(modifier.photoLikeBackground(item.id.toInt()))
        }
    }

    private fun snap(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            LumeTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalShowStill provides still) { content() }
            }
        }
        compose.waitForIdle()
        compose.onNode(isRoot()).captureRoboImage("build/outputs/roborazzi/show_$name${if (dark) "_dark" else ""}.png")
    }

    private val portrait = previewItem(1, 3, 4)
    private val landscape = previewItem(2, 4, 3)
    private val square = previewItem(3, 1, 1)

    private fun scenesFor(theme: ShowTheme): Pair<Scene, Scene> = when (theme) {
        ShowTheme.Origami -> Scene.Mosaic(MosaicLayouts.TwoRows, listOf(previewItem(4, 4, 3), previewItem(5, 4, 3))) to
            Scene.Mosaic(MosaicLayouts.ThreeLeftLarge, listOf(previewItem(6, 3, 4), previewItem(7, 1, 1), previewItem(8, 1, 1)))
        ShowTheme.Magazine -> Scene.Mosaic(MosaicLayouts.Grid, List(4) { previewItem(10L + it, 1, 1) }) to
            Scene.Mosaic(MosaicLayouts.FourTopLarge, listOf(landscape, previewItem(21, 1, 2), previewItem(22, 1, 2), previewItem(23, 1, 2)))
        ShowTheme.Reflections -> Scene.Single(square) to Scene.Single(landscape)
        else -> Scene.Single(landscape) to Scene.Single(portrait)
    }

    @Composable
    private fun Stage(theme: ShowTheme, entry: Float, progress: Float = 0.25f) {
        val (previous, current) = scenesFor(theme)
        ShowStage(
            current = current,
            previous = previous.takeIf { entry < 1f },
            theme = theme,
            motion = stageMotion(theme, ShowTransition.Theme),
            clock = StageClock({ entry }, { progress }),
            videoPlayer = null,
        )
    }

    @Test fun classic() = snap("classic_mid") { Stage(ShowTheme.Classic, 0.5f) }
    @Test fun kenBurns() = snap("ken_burns_mid") { Stage(ShowTheme.KenBurns, 0.5f) }
    @Test fun kenBurnsHold() = snap("ken_burns_hold") { Stage(ShowTheme.KenBurns, 1f, progress = 0.8f) }
    @Test fun dissolve() = snap("dissolve_mid") { Stage(ShowTheme.Dissolve, 0.45f) }
    @Test fun push() = snap("push_mid") { Stage(ShowTheme.Push, 0.4f) }
    @Test fun reflections() = snap("reflections_mid") { Stage(ShowTheme.Reflections, 0.4f) }
    @Test fun reflectionsHold() = snap("reflections_hold") { Stage(ShowTheme.Reflections, 1f) }
    @Test fun origamiFoldOut() = snap("origami_fold_out") { Stage(ShowTheme.Origami, 0.3f) }
    @Test fun origamiUnfold() = snap("origami_unfold") { Stage(ShowTheme.Origami, 0.72f) }
    @Test fun origamiHold() = snap("origami_hold") { Stage(ShowTheme.Origami, 1f) }
    @Test fun magazine() = snap("magazine_mid") { Stage(ShowTheme.Magazine, 0.5f) }
    @Test fun magazineHold() = snap("magazine_hold") { Stage(ShowTheme.Magazine, 1f) }

    private fun state(theme: ShowTheme): ShowState {
        val (a, b) = scenesFor(theme)
        return ShowState(
            scenes = listOf(a, b, Scene.Single(square)),
            sceneIndex = 1,
            isPlaying = false,
            settings = ShowSettings(theme = theme),
        )
    }

    @Composable
    private fun Content(chrome: Boolean = false, options: Boolean = false, theme: ShowTheme = ShowTheme.KenBurns) {
        ShowContent(
            state = state(theme),
            clock = StageClock({ 1f }, { 0.3f }),
            title = "Biblioteca",
            actions = object : ShowActions {},
            initialChrome = chrome,
            initialOptions = options,
            animatePreviews = false,
        )
    }

    @Test fun controls() = snap("controls") { Content(chrome = true) }
    @Test fun controlsMosaic() = snap("controls_magazine") { Content(chrome = true, theme = ShowTheme.Magazine) }

    /**
     * The sheet's popup window forces Roborazzi into software drawing, which the glass toggle thumbs cannot do, so
     * the sheet body is drawn in place over the stage instead.
     */
    @Composable
    private fun SheetOverStage(settings: ShowSettings) {
        Box(Modifier.fillMaxSize()) {
            Content(theme = settings.theme)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(8.dp)
                    .fillMaxHeight(0.6f)
                    .clip(RoundedRectangle(38.dp))
                    .background(LumeTheme.colors.groupedBackground)
                    .padding(top = 16.dp),
            ) {
                ShowOptionsContent(settings, onSettingsChange = {}, onDone = {}, animatePreviews = false)
            }
        }
    }

    @Test fun options() = snap("options") { SheetOverStage(ShowSettings()) }

    @Test fun optionsDark() = snap("options", dark = true) { SheetOverStage(ShowSettings(theme = ShowTheme.Magazine)) }

    @Test fun optionsLargeDark() = snap("options_large", dark = true) { OptionsLarge() }

    @Test fun optionsLarge() = snap("options_large") { OptionsLarge() }

    @Composable
    private fun OptionsLarge() {
        Column(Modifier.fillMaxSize().background(LumeTheme.colors.groupedBackground)) {
            ShowOptionsContent(
                settings = ShowSettings(theme = ShowTheme.Origami, videoMode = VideoMode.LimitSeconds),
                onSettingsChange = {},
                onDone = {},
                animatePreviews = false,
            )
        }
    }
}
