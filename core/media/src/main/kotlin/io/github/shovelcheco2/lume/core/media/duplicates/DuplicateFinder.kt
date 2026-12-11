package io.github.shovelcheco2.lume.core.media.duplicates

import kotlin.math.abs

/**
 * Finds copies of the same photo or video among hashed items: within [maxBits] of 256 hash bits, same kind, same
 * shape and, for videos, the same length. Pure, so it can be tested without a device.
 *
 * Comparing every pair would be quadratic; the hash is cut into 8 bands of 32 bits instead, and two hashes at most
 * 7 bits apart always share at least one band exactly, so only items sharing a band are compared.
 */
internal object DuplicateFinder {

    class Item(
        val id: Long,
        val hash: LongArray,
        val isVideo: Boolean,
        val aspect: Float,
        val durationMs: Long,
    )

    const val DEFAULT_MAX_BITS = 7

    fun groups(items: List<Item>, maxBits: Int = DEFAULT_MAX_BITS): List<List<Long>> {
        require(maxBits < BANDS) { "band lookup only covers up to ${BANDS - 1} differing bits" }
        // Mostly flat images (plain backgrounds, simple screens, pocket shots) leave few bits set; the hash cannot see
        // small differences such as a line of text, and two different screenshots would pass for copies.
        val items = items.filter { informative(it.hash) }
        val buckets = Array(BANDS) { band ->
            val map = HashMap<Int, MutableList<Int>>()
            for ((i, item) in items.withIndex()) map.getOrPut(key(item, band)) { ArrayList(2) } += i
            map
        }
        // Each copy must be close to the group's first item, not just to some member: chaining near neighbours
        // would join a whole burst of similar shots, or a library of similar scans, into one group.
        val leader = IntArray(items.size) { -1 }
        val out = ArrayList<List<Long>>()
        for (i in items.indices) {
            if (leader[i] >= 0) continue
            leader[i] = i
            val group = arrayListOf(items[i].id)
            for (band in 0 until BANDS) {
                for (j in buckets[band].getValue(key(items[i], band))) {
                    if (leader[j] >= 0 || !same(items[i], items[j], maxBits)) continue
                    leader[j] = i
                    group += items[j].id
                }
            }
            if (group.size > 1) out += group
        }
        return out
    }

    private fun key(item: Item, band: Int): Int {
        val word = item.hash[band / 2]
        return (if (band % 2 == 0) word else word ushr 32).toInt()
    }

    private fun informative(hash: LongArray): Boolean {
        val bits = hash.sumOf { java.lang.Long.bitCount(it) }
        return bits in MIN_BITS..(256 - MIN_BITS)
    }

    fun distance(a: LongArray, b: LongArray): Int {
        var d = 0
        for (k in a.indices) d += java.lang.Long.bitCount(a[k] xor b[k])
        return d
    }

    private fun same(a: Item, b: Item, maxBits: Int): Boolean {
        if (a.isVideo != b.isVideo) return false
        if (abs(a.aspect - b.aspect) > ASPECT_TOLERANCE * maxOf(a.aspect, b.aspect)) return false
        if (a.isVideo && abs(a.durationMs - b.durationMs) > VIDEO_TOLERANCE_MS) return false
        return distance(a.hash, b.hash) <= maxBits
    }

    private const val BANDS = 8
    private const val MIN_BITS = 40
    private const val ASPECT_TOLERANCE = 0.02f
    private const val VIDEO_TOLERANCE_MS = 1_000L
}
