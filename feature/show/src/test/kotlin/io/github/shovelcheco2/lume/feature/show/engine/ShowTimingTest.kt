package io.github.shovelcheco2.lume.feature.show.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ShowTimingTest {
    @Test fun defaultsPlayVideosInFull() {
        val s = ShowSettings()
        assertEquals(VideoMode.Full, s.videoMode)
        assertEquals(3f, s.photoSeconds)
        assertEquals(true, s.playVideoSound)
        assertEquals(VideoWindow(0, null), ShowTiming.videoWindow(s, 120_000))
        assertEquals(VideoWindow(0, null), ShowTiming.videoWindow(s, 0))
    }

    @Test fun photoAndMosaicHoldTimes() {
        val s = ShowSettings(photoSeconds = 4f)
        assertEquals(4000L, ShowTiming.photoHoldMs(Scene.Single(photo()), s))
        assertNull(ShowTiming.photoHoldMs(Scene.Single(video(1000)), s))
        val two = Scene.Mosaic(MosaicLayouts.TwoRows, listOf(photo(), photo()))
        val four = Scene.Mosaic(MosaicLayouts.Grid, List(4) { photo() })
        assertEquals(5400L, ShowTiming.photoHoldMs(two, s))
        assertEquals(8200L, ShowTiming.photoHoldMs(four, s))
    }

    @Test fun photoSecondsAreClamped() {
        assertEquals(1000L, ShowTiming.photoHoldMs(Scene.Single(photo()), ShowSettings(photoSeconds = 0.1f)))
        assertEquals(20_000L, ShowTiming.photoHoldMs(Scene.Single(photo()), ShowSettings(photoSeconds = 90f)))
    }

    @Test fun limitAndClipWindows() {
        val limit = ShowSettings(videoMode = VideoMode.LimitSeconds, videoLimitSeconds = 10)
        assertEquals(VideoWindow(0, 10_000), ShowTiming.videoWindow(limit, 120_000))
        val clip = limit.copy(videoMode = VideoMode.Clip)
        assertEquals(VideoWindow(40_000, 50_000), ShowTiming.videoWindow(clip, 120_000))
        assertEquals(VideoWindow(5_000, 15_000), ShowTiming.videoWindow(clip, 15_000))
        assertEquals(VideoWindow(0, null), ShowTiming.videoWindow(clip, 8_000))
    }

    @Test fun transitions() {
        assertEquals(ShowTransition.Push, ShowTiming.transition(ShowSettings(theme = ShowTheme.Push)))
        assertEquals(ShowTransition.Dissolve, ShowTiming.transition(ShowSettings(theme = ShowTheme.KenBurns)))
        assertEquals(ShowTransition.None, ShowTiming.transition(ShowSettings(transition = ShowTransition.None)))
        assertEquals(0L, ShowTiming.transitionMs(ShowSettings(transition = ShowTransition.None)))
        assertEquals(1000L, ShowTiming.transitionMs(ShowSettings(theme = ShowTheme.KenBurns)))
    }
}
