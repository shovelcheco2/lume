package io.github.shovelcheco2.lume.feature.memories.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.catalog.photoLikeBackground
import io.github.shovelcheco2.lume.core.designsystem.components.LumeSheetStill
import io.github.shovelcheco2.lume.core.media.memories.MemoryDuration
import io.github.shovelcheco2.lume.core.media.memories.MemoryLook
import io.github.shovelcheco2.lume.core.media.memories.MemoryMusic
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.MediaType
import io.github.shovelcheco2.lume.feature.library.LocalMediaImage
import io.github.shovelcheco2.lume.feature.show.engine.MovieSettings
import io.github.shovelcheco2.lume.feature.show.engine.Scene
import io.github.shovelcheco2.lume.feature.show.engine.ShowSettings
import io.github.shovelcheco2.lume.feature.show.engine.ShowState
import io.github.shovelcheco2.lume.feature.show.engine.ShowTheme
import io.github.shovelcheco2.lume.feature.show.ui.LocalShowStill
import io.github.shovelcheco2.lume.feature.show.ui.ShowActions
import io.github.shovelcheco2.lume.feature.show.ui.ShowContent
import io.github.shovelcheco2.lume.feature.show.ui.StageClock
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "b+pt+BR-w402dp-h874dp-xxhdpi")
class MemoriesScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun snap(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            LumeTheme(darkTheme = dark) {
                CompositionLocalProvider(
                    LocalMediaImage provides { item, _, modifier -> Box(modifier.photoLikeBackground(item.id.toInt())) },
                    LocalShowStill provides { item, _, modifier -> Box(modifier.photoLikeBackground(item.id.toInt())) },
                ) { content() }
            }
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNode(isRoot()).captureRoboImage("build/outputs/roborazzi/memories_$name${if (dark) "_dark" else ""}.png")
    }

    @Test fun row() = snap("row") { Row() }
    @Test fun rowDark() = snap("row", dark = true) { Row() }
    @Test fun rowEmpty() = snap("row_generating") { RowBox { MemoriesRow(MemoriesUi(generating = true), NoActions, animate = false) } }

    @Test fun screen() = snap("screen") { MemoriesScreen(fakeUi, NoActions, onBack = {}, animate = false) }
    @Test fun screenDark() = snap("screen", dark = true) { MemoriesScreen(fakeUi, NoActions, onBack = {}, animate = false) }
    @Test fun favorites() = snap("favorites") {
        MemoriesScreen(fakeUi, NoActions, onBack = {}, initialFilter = MemoriesFilter.Favorites, animate = false)
    }

    @Test fun player() = snap("player") { Player() }
    @Test fun playerMixes() = snap("player_mixes") { Player(MemoryPlayerPanel.Mixes) }

    @Test fun musicSheet() = snap("sheet_music") { Sheet { MemoryMusicContent(MemoryMusic.Auto, onMusic = {}, onDone = {}) } }
    @Test fun musicSheetDark() = snap("sheet_music", dark = true) {
        Sheet { MemoryMusicContent(MemoryMusic.Auto, onMusic = {}, onDone = {}) }
    }
    @Test fun managePhotos() = snap("sheet_manage") { Sheet { ManagePhotosContent(playerUi, onDone = { _, _ -> }) } }
    @Test fun cover() = snap("sheet_cover") { Sheet { CoverContent(playerUi, onCover = {}, onDone = {}) } }

    @Composable
    private fun RowBox(content: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize().background(LumeTheme.colors.background).padding(top = 80.dp)) { content() }
    }

    @Composable
    private fun Row() = RowBox { MemoriesRow(fakeUi, NoActions, animate = false) }

    @Composable
    private fun Player(panel: MemoryPlayerPanel = MemoryPlayerPanel.None) {
        val scenes = playerUi.items.take(6).map { Scene.Single(it) }
        val state = ShowState(
            scenes = scenes,
            sceneIndex = 2,
            isPlaying = true,
            settings = ShowSettings(
                theme = ShowTheme.KenBurns,
                loop = false,
                movie = MovieSettings("Paris", "Novembro de 2025", MemoryLook.Warm, beatMs = 625),
            ),
        )
        ShowContent(
            state = state,
            clock = StageClock({ 1f }, { 0.4f }),
            title = null,
            actions = object : ShowActions {},
            initialChrome = true,
            animatePreviews = false,
            controls = { MemoryPlayerChrome(playerUi, object : MemoryPlayerCallbacks {}, onShare = {}, initialPanel = panel) },
        )
    }

    @Composable
    private fun Sheet(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Box(Modifier.fillMaxSize().background(LumeTheme.colors.mediaScrim.copy(alpha = 0.3f)))
            LumeSheetStill(Modifier.padding(top = 60.dp), content = content)
        }
    }
}

private object NoActions : MemoryActions

private fun item(id: Long, video: Boolean = false) = MediaItem(
    id = id, volume = "external_primary", uri = Uri.EMPTY, displayName = "m$id",
    mimeType = if (video) "video/mp4" else "image/jpeg", type = if (video) MediaType.VIDEO else MediaType.IMAGE,
    dateTaken = 1_700_000_000_000 + id * 60_000, localDay = 20251120, dateModified = 0, width = 3024, height = 4032,
    orientation = 0, durationMs = if (video) 14_000 else 0, sizeBytes = 0, bucketId = 0, bucketName = null,
    relativePath = null, isFavorite = id % 7 == 0L, isTrashed = false, isHidden = false, motionPhoto = null,
    livePhotoVideo = null,
)

private val fakeCards = listOf(
    MemoryCardUi(1, "Paris", "NOVEMBRO DE 2025", item(3), favorite = true),
    MemoryCardUi(2, "Neste Dia", "9 DE DEZEMBRO", item(8), favorite = false),
    MemoryCardUi(3, "Natal de 2024", "24–25 DE DEZ. DE 2024", item(12), favorite = true),
    MemoryCardUi(4, "Petrolina", "VIAGEM EM 2025", item(17), favorite = false),
)

private val fakeUi = MemoriesUi(memories = fakeCards, favorites = fakeCards.filter { it.favorite })

private val playerUi = MemoryPlayerUi(
    id = 1,
    title = "Paris",
    favorite = true,
    look = MemoryLook.Warm,
    duration = MemoryDuration.Medium,
    music = MemoryMusic.Auto,
    coverId = 3,
    items = (1L..30L).map { item(it, video = it % 9 == 0L) },
    candidates = (1L..40L).map { item(it, video = it % 9 == 0L) },
)
