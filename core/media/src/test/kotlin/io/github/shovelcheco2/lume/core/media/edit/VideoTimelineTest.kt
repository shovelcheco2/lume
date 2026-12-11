package io.github.shovelcheco2.lume.core.media.edit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoTimelineTest {
    private val duration = 10_000_000L

    @Test
    fun startStopsHalfASecondBeforeTheEnd() {
        val cut = VideoTimeline.withEnd(MotionEdit.None, 4_000_000L, duration)
        assertEquals(4_000_000L, cut.trimEndUs)
        val start = VideoTimeline.withStart(cut, 9_000_000L, duration)
        assertEquals(3_500_000L, start.trimStartUs)
    }

    @Test
    fun endStopsHalfASecondAfterTheStart() {
        val cut = VideoTimeline.withStart(MotionEdit.None, 6_000_000L, duration)
        assertEquals(6_500_000L, VideoTimeline.withEnd(cut, 1_000_000L, duration).trimEndUs)
    }

    @Test
    fun noKeyPhotoLimitsTheHandles() {
        assertEquals(8_000_000L, VideoTimeline.withStart(MotionEdit.None, 8_000_000L, duration).trimStartUs)
        assertEquals(1_000_000L, VideoTimeline.withEnd(MotionEdit.None, 1_000_000L, duration).trimEndUs)
    }

    @Test
    fun handlesBackAtTheEdgesClearTheTrim() {
        val cut = MotionEdit(trimStartUs = 2_000_000L, trimEndUs = 5_000_000L)
        assertNull(VideoTimeline.withStart(cut, -5L, duration).trimStartUs)
        assertNull(VideoTimeline.withEnd(cut, duration + 1, duration).trimEndUs)
    }

    @Test
    fun playStartsOverFromTheTrimStart() {
        val cut = MotionEdit(trimStartUs = 2_000_000L, trimEndUs = 5_000_000L)
        assertEquals(2_000_000L, VideoTimeline.playFrom(5_000_000L, cut, duration))
        assertEquals(2_000_000L, VideoTimeline.playFrom(1_000_000L, cut, duration))
        assertEquals(3_000_000L, VideoTimeline.playFrom(3_000_000L, cut, duration))
        assertTrue(VideoTimeline.pastEnd(5_000_000L, cut, duration))
        assertFalse(VideoTimeline.pastEnd(duration, MotionEdit.None, duration))
    }

    @Test
    fun labelsAreMinutesAndSeconds() {
        assertEquals("00:00", VideoTimeline.label(0))
        assertEquals("00:03", VideoTimeline.label(3_400_000L))
        assertEquals("01:05", VideoTimeline.label(65_000_000L))
    }

    @Test
    fun outputIsAlwaysMp4() {
        assertEquals("VID_1.mp4", VideoTimeline.outputName("VID_1.mp4"))
        assertEquals("VID_1.MP4", VideoTimeline.outputName("VID_1.MP4"))
        assertEquals("IMG_0001.mp4", VideoTimeline.outputName("IMG_0001.MOV"))
        assertEquals("clip.mp4", VideoTimeline.outputName("clip.3gp"))
        assertEquals("clip.mp4", VideoTimeline.outputName("clip"))
    }

    @Test
    fun locationParsesIso6709() {
        assertEquals(37.4219f to -122.084f, VideoMetadata.parseLocation("+37.4219-122.0840/"))
        assertEquals(-8.05f to -34.9f, VideoMetadata.parseLocation("-08.05-034.9/"))
        assertNull(VideoMetadata.parseLocation("garbage"))
    }
}
