package io.github.shovelcheco2.lume.core.media.duplicates

import io.github.shovelcheco2.lume.core.media.duplicates.DuplicateFinder.Item
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DuplicateFinderTest {
    private val random = Random(11)

    private fun randomHash(): LongArray = LongArray(4) { random.nextLong() }

    private fun flip(hash: LongArray, bits: Iterable<Int>): LongArray {
        val out = hash.copyOf()
        for (bit in bits) out[bit / 64] = out[bit / 64] xor (1L shl (bit % 64))
        return out
    }

    private fun photo(id: Long, hash: LongArray, aspect: Float = 1.333f) =
        Item(id, hash, isVideo = false, aspect = aspect, durationMs = 0L)

    private fun video(id: Long, hash: LongArray, durationMs: Long, aspect: Float = 1.333f) =
        Item(id, hash, isVideo = true, aspect = aspect, durationMs = durationMs)

    @Test
    fun identicalHashesWithSameAspectFormOneGroup() {
        val h = randomHash()
        val groups = DuplicateFinder.groups(listOf(photo(1, h), photo(2, h.copyOf())))
        assertEquals(listOf(listOf(1L, 2L)), groups.map { it.sorted() })
    }

    @Test
    fun threeFlippedBitsSpreadAcrossLongsAreGrouped() {
        val h = randomHash()
        val copy = flip(h, listOf(3, 70, 150))
        val groups = DuplicateFinder.groups(listOf(photo(1, h), photo(2, copy)))
        assertEquals(1, groups.size)
        assertEquals(listOf(1L, 2L), groups.single().sorted())
    }

    @Test
    fun twentyFlippedBitsAreNotGrouped() {
        val h = randomHash()
        val bits = (0 until 256).shuffled(random).take(20)
        val copy = flip(h, bits)
        assertEquals(20, DuplicateFinder.distance(h, copy))
        assertTrue(DuplicateFinder.groups(listOf(photo(1, h), photo(2, copy))).isEmpty())
    }

    @Test
    fun sixFlippedBitsInEveryBandButTwoAreStillGrouped() {
        val h = randomHash()
        // Bands 1 and 6 are left untouched; each flip lands in a different one of the other six bands.
        val flippedBands = listOf(0, 2, 3, 4, 5, 7)
        val bits = flippedBands.map { band ->
            (band / 2) * 64 + (band % 2) * 32 + random.nextInt(32)
        }
        val copy = flip(h, bits)
        assertEquals(6, DuplicateFinder.distance(h, copy))
        val groups = DuplicateFinder.groups(listOf(photo(1, h), photo(2, copy)))
        assertEquals(listOf(1L, 2L), groups.single().sorted())
    }

    @Test
    fun videoAndPhotoWithSameHashAreNotGrouped() {
        val h = randomHash()
        val groups = DuplicateFinder.groups(listOf(photo(1, h), video(2, h.copyOf(), durationMs = 10_000L)))
        assertTrue(groups.isEmpty())
    }

    @Test
    fun sameHashWithDifferentAspectsIsNotGrouped() {
        val h = randomHash()
        val groups = DuplicateFinder.groups(
            listOf(photo(1, h, aspect = 1.333f), photo(2, h.copyOf(), aspect = 0.75f)),
        )
        assertTrue(groups.isEmpty())
    }

    @Test
    fun videosWithinOneSecondOfDurationAreGroupedAndFartherOnesAreNot() {
        val h = randomHash()
        val close = DuplicateFinder.groups(
            listOf(video(1, h, durationMs = 10_000L), video(2, h.copyOf(), durationMs = 10_500L)),
        )
        assertEquals(listOf(1L, 2L), close.single().sorted())

        val far = DuplicateFinder.groups(
            listOf(video(1, h, durationMs = 10_000L), video(2, h.copyOf(), durationMs = 15_000L)),
        )
        assertTrue(far.isEmpty())
    }

    @Test
    fun copiesMustBeCloseToTheFirstItemNotToAChain() {
        val a = randomHash()
        val b = flip(a, listOf(5, 40, 100, 200))
        val c = flip(b, listOf(7, 90, 130, 250))
        assertEquals(4, DuplicateFinder.distance(a, b))
        assertEquals(4, DuplicateFinder.distance(b, c))
        val groups = DuplicateFinder.groups(listOf(photo(1, a), photo(2, b), photo(3, c)))
        assertEquals(8, DuplicateFinder.distance(a, c))
        assertEquals(listOf(listOf(1L, 2L)), groups.map { it.sorted() })
    }

    @Test
    fun aLongChainOfSimilarShotsDoesNotBecomeOneGroup() {
        var h = randomHash()
        val items = (1..50L).map { id ->
            h = flip(h, listOf((id * 37 % 256).toInt(), (id * 91 % 256).toInt()))
            photo(id, h)
        }
        val groups = DuplicateFinder.groups(items)
        assertTrue(groups.all { it.size <= 5 })
    }

    @Test
    fun flatImagesWithZeroHashesAreNotGrouped() {
        val zero = LongArray(4)
        val groups = DuplicateFinder.groups(
            listOf(photo(1, zero.copyOf()), photo(2, zero.copyOf()), photo(3, zero.copyOf())),
        )
        assertTrue(groups.isEmpty())
    }

    @Test
    fun distanceCountsDifferingBitsAcrossAllFourLongs() {
        val a = LongArray(4)
        val b = longArrayOf(0b1011L, 0L, -1L, 1L shl 63)
        // 3 bits in the first long, 0 in the second, 64 in the third, 1 in the fourth.
        assertEquals(3 + 64 + 1, DuplicateFinder.distance(a, b))
        assertEquals(0, DuplicateFinder.distance(b, b.copyOf()))
    }

    @Test
    fun dHashOfDarkeningGradientSetsAllBits() {
        val argb = IntArray(DuplicateHasher.W * DuplicateHasher.H) { i ->
            val x = i % DuplicateHasher.W
            val gray = 255 - x * 15
            (0xFF shl 24) or (gray shl 16) or (gray shl 8) or gray
        }
        val hash = DuplicateHasher.dHash256(argb)
        assertEquals(4, hash.size)
        assertEquals(256, hash.sumOf { java.lang.Long.bitCount(it) })
    }

    @Test
    fun dHashOfBrighteningGradientSetsNoBits() {
        val argb = IntArray(DuplicateHasher.W * DuplicateHasher.H) { i ->
            val x = i % DuplicateHasher.W
            val gray = 15 + x * 15
            (0xFF shl 24) or (gray shl 16) or (gray shl 8) or gray
        }
        val hash = DuplicateHasher.dHash256(argb)
        assertEquals(4, hash.size)
        assertEquals(0, hash.sumOf { java.lang.Long.bitCount(it) })
    }

    @Test
    fun mostlyFlatImagesAreNotCompared() {
        val flat = LongArray(4).also { it[0] = (1L shl 30) - 1 }
        val other = flat.copyOf().also { it[1] = 1L }
        assertTrue(DuplicateFinder.groups(listOf(photo(1, flat), photo(2, other))).isEmpty())
    }
}
