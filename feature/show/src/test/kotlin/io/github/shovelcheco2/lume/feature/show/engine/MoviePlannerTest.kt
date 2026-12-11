package io.github.shovelcheco2.lume.feature.show.engine

import io.github.shovelcheco2.lume.core.media.memories.MemoryDuration
import io.github.shovelcheco2.lume.core.media.memories.MemoryLook
import io.github.shovelcheco2.lume.core.media.memories.MemoryMusic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MoviePlannerTest {
    private val photos = List(80) { photo() }

    private fun spec(
        items: List<io.github.shovelcheco2.lume.core.media.model.MediaItem> = photos,
        duration: MemoryDuration = MemoryDuration.Medium,
        music: MemoryMusic = MemoryMusic.Auto,
        coverId: Long? = null,
        keyIds: List<Long> = emptyList(),
        fullVideos: Boolean = duration.defaultFullVideos,
    ) = MovieSpec("k", "Paris", "2025", items, keyIds, coverId, MemoryLook.Warm, music, duration, fullVideos)

    @Test fun photosHoldWholeBeatsAndTheMovieDoesNotLoop() {
        val plan = MoviePlanner.plan(spec())
        val beat = plan.settings.movie!!.beatMs
        val photoMs = (plan.settings.photoSeconds * 1000).toLong()
        assertEquals(0L, photoMs % beat)
        assertFalse(plan.settings.loop)
        assertFalse(plan.settings.shuffle)
        assertEquals("Paris", plan.settings.movie!!.title)
    }

    @Test fun lengthPresetsPickMoreItemsAsTheyGrow() {
        val sizes = listOf(MemoryDuration.Short, MemoryDuration.Medium, MemoryDuration.Long, MemoryDuration.Full)
            .map { MoviePlanner.plan(spec(duration = it)).items.size }
        assertEquals(sizes.sorted(), sizes)
        assertTrue(sizes[0] < sizes[1])
        assertEquals("complete plays everything", photos.size, sizes[3])
    }

    @Test fun selectionFitsTheTargetAndStaysChronological() {
        val s = spec(duration = MemoryDuration.Short)
        val picked = MoviePlanner.select(s, 2_500, 5_000)
        assertTrue(picked.size * 2_500 <= MemoryDuration.Short.targetMs!!)
        assertEquals(picked.sortedBy { it.dateTaken }, picked)
    }

    @Test fun highlightsArePickedFirst() {
        val keys = listOf(photos[3].id, photos[50].id, photos[77].id)
        val picked = MoviePlanner.select(spec(duration = MemoryDuration.Short, keyIds = keys), 2_500, 5_000)
        assertTrue(picked.map { it.id }.containsAll(keys))
    }

    @Test fun coverOpensTheMovieUnderTheTitleCard() {
        val plan = MoviePlanner.plan(spec(coverId = photos[40].id))
        assertEquals(photos[40].id, plan.items.first().id)
        assertEquals(plan.items.size, plan.items.distinctBy { it.id }.size)
    }

    @Test fun videosAreClippedExceptInTheCompleteMovie() {
        val items = photos.take(10) + video(60_000)
        assertEquals(VideoMode.Clip, MoviePlanner.plan(spec(items, MemoryDuration.Medium)).settings.videoMode)
        assertEquals(VideoMode.Full, MoviePlanner.plan(spec(items, MemoryDuration.Full)).settings.videoMode)
        assertEquals(VideoMode.Full, MoviePlanner.plan(spec(items, MemoryDuration.Medium, fullVideos = true)).settings.videoMode)
    }

    @Test fun musicFollowsTheChoice() {
        assertEquals(MusicSource.None, MoviePlanner.plan(spec(music = MemoryMusic.None)).settings.musicSource)
        val auto = MoviePlanner.plan(spec(music = MemoryMusic.Auto))
        assertTrue(auto.settings.musicSource is MusicSource.BuiltIn)
        assertEquals(auto.track, (auto.settings.musicSource as MusicSource.BuiltIn).track)
    }

    @Test fun plainSlideshowsStillPlayVideosWholeAndSilently() {
        val defaults = ShowSettings()
        assertEquals(VideoMode.Full, defaults.videoMode)
        assertEquals(MusicSource.None, defaults.musicSource)
    }

    @Test fun evenOrderSpreadsAnyPrefix() {
        val order = MoviePlanner.evenOrder((0 until 8).toList())
        assertEquals((0 until 8).toList(), order.sorted())
        assertTrue(order.take(2).contains(0))
        assertTrue(order.take(3).any { it >= 4 })
    }
}
