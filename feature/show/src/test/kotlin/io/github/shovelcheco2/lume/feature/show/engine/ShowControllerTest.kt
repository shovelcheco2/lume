package io.github.shovelcheco2.lume.feature.show.engine

import io.github.shovelcheco2.lume.core.media.model.MediaItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ShowControllerTest {
    private val videos = mutableListOf<FakeVideo>()
    private val music = FakeMusic()

    private fun TestScope.controller(items: List<MediaItem>, settings: ShowSettings): ShowController {
        val clock = { testScheduler.currentTime }
        return ShowController(
            items = items,
            settings = settings,
            scope = backgroundScope,
            videos = { FakeVideo(clock).also { videos += it } },
            music = music,
            seed = 1,
            clock = clock,
        )
    }

    private fun TestScope.advance(ms: Long) {
        advanceTimeBy(ms)
        runCurrent()
    }

    private val classic = ShowSettings(theme = ShowTheme.Classic, photoSeconds = 3f, transition = ShowTransition.None)

    @Test fun photoScenesLastPhotoSecondsPlusTransition() = runTest {
        val c = controller(listOf(photo(), photo(), photo()), ShowSettings(theme = ShowTheme.KenBurns, loop = false))
        c.play()
        advance(2_950)
        assertEquals(0, c.state.value.sceneIndex)
        advance(100)
        assertEquals(1, c.state.value.sceneIndex)
        assertEquals(0, c.state.value.previousSceneIndex)
        advance(3_900)
        assertEquals(1, c.state.value.sceneIndex)
        advance(150)
        assertEquals(2, c.state.value.sceneIndex)
    }

    @Test fun fullVideoHoldsTheShowUntilItEnds() = runTest {
        val two = video(120_000)
        val c = controller(listOf(photo(), two, photo()), classic)
        c.play()
        advance(3_050)
        assertEquals(1, c.state.value.sceneIndex)
        val v = videos.single { it.item == two }
        assertTrue(v.playing)
        assertNull("no timer may end a full video", ShowTiming.videoWindow(c.state.value.settings, 120_000).endMs)
        advance(119_000)
        assertEquals("cut before the end", 1, c.state.value.sceneIndex)
        assertTrue(c.state.value.sceneProgress in 0.98f..1f)
        advance(1_100)
        assertEquals(2, c.state.value.sceneIndex)
        assertTrue(v.released)
    }

    @Test fun limitedVideoAdvancesAtTheLimit() = runTest {
        val two = video(120_000)
        val c = controller(listOf(photo(), two, photo()), classic.copy(videoMode = VideoMode.LimitSeconds, videoLimitSeconds = 10))
        c.play()
        advance(3_050)
        assertEquals(1, c.state.value.sceneIndex)
        advance(9_800)
        assertEquals(1, c.state.value.sceneIndex)
        advance(300)
        assertEquals(2, c.state.value.sceneIndex)
    }

    @Test fun pauseStopsClockAndVideo() = runTest {
        val v = video(20_000)
        val c = controller(listOf(v, photo()), classic)
        c.play()
        advance(5_000)
        c.pause()
        val fake = videos.single { it.item == v }
        assertFalse(fake.playing)
        val position = fake.positionMs
        advance(60_000)
        assertEquals(0, c.state.value.sceneIndex)
        assertEquals(position, fake.positionMs)
        assertFalse(music.playing)
        c.play()
        assertTrue(fake.playing)
        advance(15_100)
        assertEquals(1, c.state.value.sceneIndex)
    }

    @Test fun pausedPhotoDoesNotAdvance() = runTest {
        val c = controller(listOf(photo(), photo()), classic)
        c.play()
        advance(1_000)
        c.pause()
        advance(10_000)
        assertEquals(0, c.state.value.sceneIndex)
        c.play()
        advance(2_100)
        assertEquals(1, c.state.value.sceneIndex)
    }

    @Test fun musicDucksDuringVideoWithSound() = runTest {
        val c = controller(listOf(photo(), video(4_000), photo()), classic)
        c.play()
        assertEquals(listOf(false), music.duckHistory)
        advance(3_050)
        assertEquals(listOf(false, true), music.duckHistory)
        advance(4_100)
        assertEquals(2, c.state.value.sceneIndex)
        assertEquals(listOf(false, true, false), music.duckHistory)
    }

    @Test fun noDuckWhenVideoSoundIsOff() = runTest {
        val c = controller(listOf(video(4_000)), classic.copy(playVideoSound = false))
        c.play()
        advance(1_000)
        assertTrue(music.duckHistory.none { it })
        assertTrue(videos.first().muted)
    }

    @Test fun nextVideoIsPreparedAhead() = runTest {
        val v = video(4_000)
        val c = controller(listOf(photo(), v), classic)
        assertEquals(1, videos.size)
        assertEquals(v, videos.single().item)
        assertFalse(videos.single().playing)
        c.play()
        advance(3_050)
        assertEquals(1, videos.size)
        assertTrue(videos.single().playing)
    }

    @Test fun loopOffFinishesAndLoopOnWraps() = runTest {
        val off = controller(listOf(photo(), photo()), classic.copy(loop = false))
        off.play()
        advance(6_100)
        assertTrue(off.state.value.finished)
        assertFalse(off.state.value.isPlaying)
        assertEquals(1, off.state.value.sceneIndex)
        off.play()
        assertEquals(0, off.state.value.sceneIndex)

        val on = controller(listOf(photo(), photo()), classic.copy(loop = true))
        on.play()
        advance(6_100)
        assertFalse(on.state.value.finished)
        assertEquals(0, on.state.value.sceneIndex)
    }

    @Test fun nextPreviousAndSeek() = runTest {
        val c = controller(List(5) { photo() }, classic)
        c.next()
        assertEquals(1, c.state.value.sceneIndex)
        c.previous()
        assertEquals(0, c.state.value.sceneIndex)
        assertEquals(-1, c.state.value.direction)
        c.seekToScene(4)
        assertEquals(4, c.state.value.sceneIndex)
        assertEquals(1f, c.state.value.transitionProgress)
        c.seekToScene(99)
        assertEquals(4, c.state.value.sceneIndex)
    }

    @Test fun themeChangeReplansAroundTheCurrentItem() = runTest {
        val items = List(10) { photo() }
        val c = controller(items, classic)
        c.seekToScene(5)
        c.updateSettings(classic.copy(theme = ShowTheme.Magazine))
        val s = c.state.value
        assertTrue(s.scenes.size < 10)
        assertTrue(s.scene!!.items.any { it.id == items[5].id })
    }

    @Test fun musicSourceFollowsSettingsAndInterruptionPauses() = runTest {
        val c = controller(listOf(photo()), classic)
        assertEquals(classic.musicSource, music.current)
        c.updateSettings(classic.copy(musicSource = MusicSource.None))
        assertEquals(MusicSource.None, music.current)
        c.play()
        music.onInterrupted!!.invoke()
        assertFalse(c.state.value.isPlaying)
        c.release()
        assertTrue(music.released)
    }
}
