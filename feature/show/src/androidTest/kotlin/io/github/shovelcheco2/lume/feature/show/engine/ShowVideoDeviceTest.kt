package io.github.shovelcheco2.lume.feature.show.engine

import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.Player
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.MediaType
import io.github.shovelcheco2.lume.core.player.LumePlayerPool
import io.github.shovelcheco2.lume.feature.show.audio.ShowAudio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ShowVideoDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val pool = LumePlayerPool(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: ShowController? = null

    @After fun tearDown() {
        instrumentation.runOnMainSync {
            controller?.release()
            pool.releaseAll()
        }
        scope.cancel()
    }

    @Test(timeout = 240_000)
    fun twoMinuteVideoHoldsTheShowUntilItEnds() {
        // A viewer player left on "Repeat" must not leak into the show.
        instrumentation.runOnMainSync { pool.acquire("viewer").repeatMode = Player.REPEAT_MODE_ONE }
        val result = runShow(ShowSettings(theme = ShowTheme.KenBurns, photoSeconds = 2f))
        assertTrue("video scene lasted ${result.videoSceneMs} ms", result.videoSceneMs in 119_000..135_000)
        assertTrue("left at ${result.lastPositionMs} ms of video", result.lastPositionMs >= 119_000)
        assertEquals("video ended", Player.STATE_ENDED, result.lastPlayerState)
        assertTrue("video scene ${result.videoSceneMs} ms", result.videoSceneMs >= 119_000)
        assertTrue("video looped", result.neverRepeated)
        assertTrue("music was not lowered during the video", result.duckedDuringVideo)
    }

    @Test(timeout = 120_000)
    fun limitedVideoAdvancesAfterTheLimit() {
        val result = runShow(ShowSettings(theme = ShowTheme.Classic, photoSeconds = 2f, videoMode = VideoMode.LimitSeconds, videoLimitSeconds = 10))
        assertTrue("video scene lasted ${result.videoSceneMs} ms", result.videoSceneMs in 9_500..12_500)
        assertTrue("left at ${result.lastPositionMs} ms of video", result.lastPositionMs in 9_500..11_500)
    }

    private data class Result(
        val videoSceneMs: Long,
        val lastPositionMs: Long,
        val lastPlayerState: Int,
        val neverRepeated: Boolean,
        val duckedDuringVideo: Boolean,
    )

    private fun runShow(settings: ShowSettings): Result {
        val file = File(context.cacheDir, "two_minutes.webm")
        InstrumentationRegistry.getInstrumentation().context.assets.open("two_minutes.webm").use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        val items = listOf(photo(1), video(2, Uri.fromFile(file)), photo(3))
        instrumentation.runOnMainSync {
            controller = ShowController(
                items = items,
                settings = settings.copy(loop = false),
                scope = scope,
                videos = PooledSceneVideoFactory(pool),
                music = ShowAudio(context),
            ).also { it.play() }
        }
        val c = controller!!
        waitFor(15_000) { c.state.value.sceneIndex == 1 }
        val start = SystemClock.elapsedRealtime()
        var position = 0L
        var state = Player.STATE_IDLE
        var maxPosition = 0L
        var repeated = false
        var ducked = false
        while (c.state.value.sceneIndex == 1) {
            instrumentation.runOnMainSync {
                val p = c.state.value.currentVideoPlayer ?: return@runOnMainSync
                if (p.repeatMode != Player.REPEAT_MODE_OFF) repeated = true
                position = p.currentPosition
                state = p.playbackState
            }
            if (position + 1_000 < maxPosition) repeated = true
            maxPosition = maxOf(maxPosition, position)
            ducked = ducked || c.state.value.musicDucked
            assertTrue("show stalled", SystemClock.elapsedRealtime() - start < 200_000)
            Thread.sleep(100)
        }
        val elapsed = SystemClock.elapsedRealtime() - start
        assertEquals(2, c.state.value.sceneIndex)
        instrumentation.runOnMainSync { c.state.value.previousVideoPlayer?.let { state = it.playbackState } }
        Log.i("ShowVideoDeviceTest", "video scene ${elapsed} ms, video position $maxPosition ms, state $state")
        return Result(elapsed, maxPosition, state, !repeated, ducked)
    }

    private fun waitFor(timeoutMs: Long, condition: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (!condition()) {
            assertTrue("timed out", SystemClock.elapsedRealtime() < end)
            Thread.sleep(50)
        }
    }

    private fun photo(id: Long) = item(id, Uri.EMPTY, MediaType.IMAGE, 0L)
    private fun video(id: Long, uri: Uri) = item(id, uri, MediaType.VIDEO, 120_000L)

    private fun item(id: Long, uri: Uri, type: MediaType, durationMs: Long) = MediaItem(
        id = id, volume = "external_primary", uri = uri, displayName = "m$id",
        mimeType = if (type == MediaType.VIDEO) "video/webm" else "image/jpeg", type = type,
        dateTaken = id, localDay = 20260101, dateModified = 0, width = 160, height = 120, orientation = 0,
        durationMs = durationMs, sizeBytes = 0, bucketId = 0, bucketName = null, relativePath = null,
        isFavorite = false, isTrashed = false, isHidden = false, motionPhoto = null, livePhotoVideo = null,
    )
}
