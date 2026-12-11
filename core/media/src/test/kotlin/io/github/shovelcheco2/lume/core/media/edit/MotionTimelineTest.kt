package io.github.shovelcheco2.lume.core.media.edit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTimelineTest {
    private val duration = 3_000_000L

    @Test
    fun stripTakesTheCentreOfEachSlice() {
        assertEquals(listOf(250_000L, 750_000L, 1_250_000L, 1_750_000L, 2_250_000L, 2_750_000L), MotionTimeline.stripTimesUs(duration, 6))
        assertEquals(emptyList<Long>(), MotionTimeline.stripTimesUs(duration, 0))
        assertEquals(listOf(0L, 0L), MotionTimeline.stripTimesUs(0, 2))
    }

    @Test
    fun stillFallsBackFromChoiceToCameraToMiddle() {
        assertEquals(2_000_000L, MotionTimeline.stillUs(MotionEdit(keyFrameUs = 2_000_000), 1_400_000, duration))
        assertEquals(1_400_000L, MotionTimeline.stillUs(MotionEdit.None, 1_400_000, duration))
        assertEquals(1_500_000L, MotionTimeline.stillUs(MotionEdit.None, -1, duration))
        assertEquals(duration, MotionTimeline.stillUs(MotionEdit.None, 9_000_000, duration))
    }

    @Test
    fun startHandleStopsAtTheKeyPhotoAndTheMinimumLength() {
        val still = 1_500_000L
        assertEquals(800_000L, MotionTimeline.withStart(MotionEdit.None, 800_000, duration, still).trimStartUs)
        assertEquals(still, MotionTimeline.withStart(MotionEdit.None, 2_500_000, duration, still).trimStartUs)
        assertNull(MotionTimeline.withStart(MotionEdit(trimStartUs = 500_000), -40_000, duration, still).trimStartUs)
        val shortEnd = MotionEdit(trimEndUs = 1_000_000)
        assertEquals(500_000L, MotionTimeline.withStart(shortEnd, 900_000, duration, 1_000_000).trimStartUs)
    }

    @Test
    fun endHandleStopsAtTheKeyPhotoAndTheMinimumLength() {
        val still = 1_500_000L
        assertEquals(2_200_000L, MotionTimeline.withEnd(MotionEdit.None, 2_200_000, duration, still).trimEndUs)
        assertEquals(still, MotionTimeline.withEnd(MotionEdit.None, 100_000, duration, still).trimEndUs)
        assertNull(MotionTimeline.withEnd(MotionEdit(trimEndUs = 2_000_000), 5_000_000, duration, still).trimEndUs)
        val lateStart = MotionEdit(trimStartUs = 2_000_000)
        assertEquals(2_500_000L, MotionTimeline.withEnd(lateStart, 2_100_000, duration, 0).trimEndUs)
    }

    @Test
    fun trimsKeepTheOtherChoices() {
        val edit = MotionEdit(keyFrameUs = 1_000_000, muted = true)
        val trimmed = MotionTimeline.withEnd(MotionTimeline.withStart(edit, 400_000, duration, 1_000_000), 2_000_000, duration, 1_000_000)
        assertEquals(MotionEdit(keyFrameUs = 1_000_000, trimStartUs = 400_000, trimEndUs = 2_000_000, muted = true), trimmed)
    }

    @Test
    fun keyFrameIsClampedToTheTrimAndTheCameraStillMeansOriginal() {
        val edit = MotionEdit(trimStartUs = 500_000, trimEndUs = 2_500_000)
        assertEquals(2_000_000L, MotionTimeline.withKeyFrame(edit, 2_000_000, 1_400_000, duration).keyFrameUs)
        assertEquals(2_500_000L, MotionTimeline.withKeyFrame(edit, 2_900_000, 1_400_000, duration).keyFrameUs)
        assertNull(MotionTimeline.withKeyFrame(edit.copy(keyFrameUs = 2_000_000), 1_410_000, 1_400_000, duration).keyFrameUs)
        assertEquals(1_410_000L, MotionTimeline.withKeyFrame(edit, 1_410_000, -1, duration).keyFrameUs)
    }

    @Test
    fun framesWithinAFrameAreTheSame() {
        assertFalse(MotionTimeline.differsFromStill(1_520_000, 1_500_000))
        assertTrue(MotionTimeline.differsFromStill(1_540_000, 1_500_000))
    }

    @Test
    fun fractionAndTimeRoundTrip() {
        assertEquals(0.5f, MotionTimeline.fraction(1_500_000, duration), 0f)
        assertEquals(1f, MotionTimeline.fraction(4_000_000, duration), 0f)
        assertEquals(750_000L, MotionTimeline.timeAt(0.25f, duration))
        assertEquals(0L, MotionTimeline.timeAt(-1f, duration))
    }

    @Test
    fun presentationShiftsWithTheTrim() {
        assertEquals(1_100_000L, MotionTimeline.presentationAfterTrim(1_500_000, 400_000))
        assertEquals(0L, MotionTimeline.presentationAfterTrim(100_000, 400_000))
        assertEquals(-1L, MotionTimeline.presentationAfterTrim(-1, 400_000))
    }

    @Test
    fun viewerPlaysTheRecipeOnlyWhenTheClipWasNotRewritten() {
        val recipe = EditRecipe.of(motion = MotionEdit(trimStartUs = 300_000, trimEndUs = 2_000_000, muted = true, liveOff = true))
        assertEquals(MotionPlayback.Original, MotionPlayback.of(recipe, clipRewritten = true))
        assertEquals(MotionPlayback(enabled = false, startUs = 300_000, endUs = 2_000_000, muted = true), MotionPlayback.of(recipe, clipRewritten = false))
        assertEquals(MotionPlayback.Original, MotionPlayback.of(EditRecipe.Empty, clipRewritten = false))
    }
}
