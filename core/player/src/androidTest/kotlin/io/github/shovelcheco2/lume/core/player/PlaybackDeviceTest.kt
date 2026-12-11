package io.github.shovelcheco2.lume.core.player

import android.net.Uri
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.MediaType
import io.github.shovelcheco2.lume.core.media.model.MotionPhotoInfo
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class PlaybackDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val pool = LumePlayerPool(context)
    private val clip: ByteArray = instrumentation.context.assets.open("clip.mp4").use { it.readBytes() }

    @After fun tearDown() = instrumentation.runOnMainSync { pool.releaseAll() }

    @Test fun videoPlaysToTheEnd() {
        val file = File(context.cacheDir, "full.mp4").apply { writeBytes(clip) }
        val result = playToEnd(item(Uri.fromFile(file), MediaType.VIDEO), ClipKind.Full)
        assertNull(result.error)
        assertTrue("duration ${result.durationMs}", result.durationMs in 1800..2200)
        assertTrue("position ${result.positionMs}", result.positionMs >= result.durationMs - 100)
    }

    @Test fun motionPhotoTrailerPlaysToTheEnd() {
        val still = ByteArray(20_000) { (it * 31).toByte() }.also { it[0] = 0xFF.toByte(); it[1] = 0xD8.toByte() }
        val file = File(context.cacheDir, "motion.jpg").apply { writeBytes(still + clip) }
        val motion = MotionPhotoInfo(videoOffsetFromEnd = clip.size.toLong(), presentationTimestampUs = 1_000_000)
        val result = playToEnd(item(Uri.fromFile(file), MediaType.IMAGE, motion), ClipKind.MotionPhoto)
        assertNull(result.error)
        assertTrue("duration ${result.durationMs}", result.durationMs in 1800..2200)
    }

    @Test fun filmstripFromMotionPhotoTrailer() = runBlocking {
        val still = ByteArray(10_000) { 7 }
        val file = File(context.cacheDir, "motion2.jpg").apply { writeBytes(still + clip) }
        val motion = MotionPhotoInfo(videoOffsetFromEnd = clip.size.toLong(), presentationTimestampUs = -1)
        val frames = loadVideoFrames(context, item(Uri.fromFile(file), MediaType.IMAGE, motion), count = 6, heightPx = 60)
        assertEquals(6, frames.size)
        assertTrue(frames.all { it.height == 60 && it.width == 80 })
    }

    private data class Result(val durationMs: Long, val positionMs: Long, val error: PlaybackException?)

    private fun playToEnd(item: MediaItem, kind: ClipKind): Result {
        val ended = CountDownLatch(1)
        var error: PlaybackException? = null
        lateinit var player: androidx.media3.exoplayer.ExoPlayer
        instrumentation.runOnMainSync {
            player = pool.acquire(item.id)
            player.volume = 0f
            player.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED) ended.countDown()
                }

                override fun onPlayerError(e: PlaybackException) {
                    error = e
                    ended.countDown()
                }
            })
            player.setLumeMedia(item, kind)
            player.play()
        }
        assertTrue("timed out", ended.await(15, TimeUnit.SECONDS))
        var result: Result? = null
        instrumentation.runOnMainSync { result = Result(player.duration, player.currentPosition, error) }
        return result!!
    }

    private fun item(uri: Uri, type: MediaType, motion: MotionPhotoInfo? = null) = MediaItem(
        id = uri.hashCode().toLong(), volume = "external_primary", uri = uri, displayName = uri.lastPathSegment ?: "",
        mimeType = if (type == MediaType.VIDEO) "video/mp4" else "image/jpeg", type = type,
        dateTaken = 0, localDay = 20260101, dateModified = 0, width = 320, height = 240, orientation = 0,
        durationMs = 2000, sizeBytes = 0, bucketId = 0, bucketName = null, relativePath = null,
        isFavorite = false, isTrashed = false, isHidden = false, motionPhoto = motion, livePhotoVideo = null,
    )
}
