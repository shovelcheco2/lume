package io.github.shovelcheco2.lume.core.media.memories

import io.github.shovelcheco2.lume.core.media.memories.generator.MediaFeature
import io.github.shovelcheco2.lume.core.media.memories.generator.MemoryCurator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
class MemoryCuratorTest {
    private val f = ItemFactory()
    private val curator = MemoryCurator()

    @Test
    fun dropsWhatDoesNotBelongInAMovie() {
        val good = f.item(20240101)
        assertTrue(curator.eligible(good, null))
        assertFalse("screenshot", curator.eligible(f.item(20240101, screenshot = true), null))
        assertFalse("panorama strip", curator.eligible(f.item(20240101, w = 8000, h = 1000), null))
        assertFalse("tiny", curator.eligible(f.item(20240101, w = 200, h = 150), null))
        assertFalse("blip of a video", curator.eligible(f.item(20240101, video = true, durationMs = 500), null))
        assertFalse("document-like", curator.eligible(good, MediaFeature(0, 0.01f)))
    }

    @Test
    fun keepsOneShotPerBurstPreferringFavorites() {
        val a = f.item(20240101, second = 0)
        val b = f.item(20240101, second = 0, favorite = true)
        val c = f.item(20240101, second = 120)
        val out = curator.dedupe(listOf(a, b, c), emptyMap())
        assertEquals(listOf(b.id, c.id), out.map { it.id })
    }

    @Test
    fun nearIdenticalFramesWithinTheWindowAreOneMoment() {
        val a = f.item(20240101, second = 0)
        val b = f.item(20240101, second = 10)
        val features = mapOf(a.id to MediaFeature(0b1111, 0.5f), b.id to MediaFeature(0b0111, 0.5f))
        assertEquals(1, curator.dedupe(listOf(a, b), features).size)
        assertEquals(2, curator.dedupe(listOf(a, b), emptyMap()).size)
    }

    @Test
    fun spreadCoversTheWholeSpanAndKeepsSomeVideos() {
        val items = (1..30).flatMap { d -> f.day(20240100 + d, 10) } +
            (1..30 step 3).map { d -> f.item(20240100 + d, second = 5_000, video = true) }
        val sorted = items.sortedBy { it.dateTaken }
        val picked = curator.spread(sorted, 40, Random(1))
        assertEquals(40, picked.size)
        assertEquals(picked.sortedBy { it.dateTaken }, picked)
        assertTrue("first days", picked.first().localDay <= 20240102)
        assertTrue("last days", picked.last().localDay >= 20240129)
        assertEquals(8, picked.count { it.isVideo })
    }

    @Test
    fun curationIsDeterministicAndCoverIsAPhoto() {
        val items = (1..20).flatMap { d -> f.day(20240300 + d, 12) } + f.item(20240305, second = 9_000, video = true)
        val a = MemoryCurator(maxItems = 30).curate(items.shuffled(Random(3)), emptyMap(), seed = 42)!!
        val b = MemoryCurator(maxItems = 30).curate(items, emptyMap(), seed = 42)!!
        assertEquals(a, b)
        assertEquals(30, a.items.size)
        assertFalse(a.items.first { it.id == a.coverId }.isVideo)
        assertTrue(a.keyIds.all { id -> a.items.any { it.id == id } })
    }

    @Test
    fun nothingEligibleIsNoMemory() {
        assertNull(curator.curate(listOf(f.item(20240101, screenshot = true)), emptyMap(), 1))
    }

    @Test
    fun summaryTilesNeverPutTwoLargeTilesClose() {
        val items = (1..40).map { f.item(20240101, second = it * 60) }
        val sizes = curator.tileSizes(items, items.map { it.id })
        val large = sizes.withIndex().filter { it.value }.map { it.index }
        assertTrue(large.isNotEmpty())
        large.zipWithNext().forEach { (x, y) -> assertTrue(y - x >= MemoryCurator.LARGE_EVERY) }
    }
}
