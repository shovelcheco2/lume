package io.github.shovelcheco2.lume.core.player

import android.net.Uri
import android.util.Rational
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.MediaType
import io.github.shovelcheco2.lume.core.media.model.MotionPhotoInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ClipSourceTest {
    private val photoUri = Uri.parse("content://media/external/images/media/1")
    private val videoUri = Uri.parse("content://media/external/video/media/2")
    private val movUri = Uri.parse("content://media/external/video/media/3")

    private fun item(
        type: MediaType = MediaType.IMAGE,
        motion: MotionPhotoInfo? = null,
        live: Uri? = null,
    ) = MediaItem(
        id = 1, volume = "external_primary", uri = if (type == MediaType.VIDEO) videoUri else photoUri,
        displayName = "x", mimeType = if (type == MediaType.VIDEO) "video/mp4" else "image/jpeg", type = type,
        dateTaken = 0, localDay = 20260101, dateModified = 0, width = 4000, height = 3000, orientation = 0,
        durationMs = 0, sizeBytes = 0, bucketId = 0, bucketName = null, relativePath = null,
        isFavorite = false, isTrashed = false, isHidden = false, motionPhoto = motion, livePhotoVideo = live,
    )

    private val motion = MotionPhotoInfo(videoOffsetFromEnd = 123_456, presentationTimestampUs = 1_500_000)

    @Test fun videoPlaysWholeFile() {
        assertEquals(ClipSource.WholeFile(ClipKind.Full, videoUri), item(MediaType.VIDEO).clipSource(ClipKind.Full))
        assertEquals(ClipKind.Full, item(MediaType.VIDEO).defaultClipKind())
    }

    @Test fun motionPhotoPlaysTrailer() {
        val it = item(motion = motion)
        assertEquals(ClipSource.Trailer(photoUri, 123_456), it.clipSource(ClipKind.MotionPhoto))
        assertEquals(ClipKind.MotionPhoto, it.defaultClipKind())
        assertEquals(1500L, it.motionStillPositionMs())
    }

    @Test fun livePhotoPlaysPairedMov() {
        val it = item(live = movUri)
        assertEquals(ClipSource.WholeFile(ClipKind.LivePhoto, movUri), it.clipSource(ClipKind.LivePhoto))
        assertEquals(ClipKind.LivePhoto, it.defaultClipKind())
    }

    @Test fun mismatchedRequestFallsBackToWhatTheItemHas() {
        assertEquals(ClipSource.Trailer(photoUri, 123_456), item(motion = motion).clipSource(ClipKind.Full))
        assertEquals(ClipSource.Trailer(photoUri, 123_456), item(motion = motion).clipSource(ClipKind.LivePhoto))
        assertEquals(ClipSource.WholeFile(ClipKind.LivePhoto, movUri), item(live = movUri).clipSource(ClipKind.MotionPhoto))
        assertEquals(ClipSource.WholeFile(ClipKind.Full, videoUri), item(MediaType.VIDEO).clipSource(ClipKind.LivePhoto))
    }

    @Test fun motionWinsOverLiveWhenBothPresent() {
        val it = item(motion = motion, live = movUri)
        assertEquals(ClipKind.MotionPhoto, it.defaultClipKind())
        assertEquals(ClipSource.WholeFile(ClipKind.LivePhoto, movUri), it.clipSource(ClipKind.LivePhoto))
    }

    @Test fun plainPhotoHasNoClip() {
        assertNull(item().clipSource(ClipKind.Full))
        assertNull(item().defaultClipKind())
        assertNull(item().motionStillPositionMs())
        assertNull(item(motion = motion.copy(presentationTimestampUs = -1)).motionStillPositionMs())
    }

    @Test fun frameTimesAreSliceCentres() {
        assertEquals(listOf(500_000L, 1_500_000L, 2_500_000L, 3_500_000L), frameTimesUs(4_000_000, 4))
        assertEquals(listOf(0L, 0L), frameTimesUs(0, 2))
        assertEquals(emptyList<Long>(), frameTimesUs(1_000, 0))
    }

    @Test fun pipRatioClampsToSystemLimits() {
        assertEquals(Rational(1920, 1080), pipAspectRatio(1920, 1080))
        assertEquals(Rational(239, 100), pipAspectRatio(4000, 1000))
        assertEquals(Rational(100, 239), pipAspectRatio(1000, 4000))
        assertNull(pipAspectRatio(0, 1080))
    }
}
