package io.github.shovelcheco2.lume.core.media.memories.generator

import io.github.shovelcheco2.lume.core.media.model.MediaItem
import kotlin.random.Random

data class MediaFeature(val dHash: Long, val colorSpread: Float)

data class Curated(val items: List<MediaItem>, val keyIds: List<Long>, val coverId: Long)

class MemoryCurator(
    private val maxItems: Int = MAX_ITEMS,
    private val keyCount: Int = KEY_COUNT,
) {

    fun eligible(item: MediaItem, feature: MediaFeature?): Boolean {
        if (item.isTrashed || item.isHidden || item.isInVault) return false
        if (item.isScreenshot || item.isScreenRecording) return false
        if (item.mimeType == "image/gif") return false
        if (item.isVideo) return item.durationMs <= 0L || item.durationMs >= MIN_VIDEO_MS
        val w = item.displayWidth
        val h = item.displayHeight
        if (w > 0 && h > 0) {
            val aspect = maxOf(w, h).toFloat() / minOf(w, h)
            if (aspect > MAX_ASPECT) return false
            if (maxOf(w, h) < MIN_SIDE) return false
        }
        if (feature != null && feature.colorSpread < MIN_COLOR_SPREAD) return false
        return true
    }

    fun dedupe(sorted: List<MediaItem>, features: Map<Long, MediaFeature>): List<MediaItem> {
        val out = ArrayList<MediaItem>(sorted.size)
        for (item in sorted) {
            val last = out.lastOrNull()
            if (last != null && last.isVideo == item.isVideo && isSameMoment(last, item, features)) {
                if (better(item, last)) out[out.lastIndex] = item
                continue
            }
            out += item
        }
        return out
    }

    fun curate(items: List<MediaItem>, features: Map<Long, MediaFeature>, seed: Long): Curated? {
        val sorted = items.asSequence()
            .filter { eligible(it, features[it.id]) }
            .sortedWith(compareBy<MediaItem> { it.dateTaken }.thenBy { it.id })
            .toList()
        val unique = dedupe(sorted, features)
        if (unique.isEmpty()) return null
        val random = Random(seed)
        val picked = spread(unique, maxItems, random)
        val keys = spread(picked.filter { !it.isVideo }.ifEmpty { picked }, keyCount, random)
            .sortedWith(compareByDescending<MediaItem> { it.isFavorite }.thenBy { it.dateTaken })
            .map { it.id }
        val cover = coverOf(picked, keys)
        return Curated(picked, keys, cover)
    }

    fun spread(items: List<MediaItem>, count: Int, random: Random): List<MediaItem> {
        if (items.size <= count) return items
        val videoQuota = (count * VIDEO_SHARE).toInt().coerceAtMost(items.count { it.isVideo })
        val chosen = LinkedHashSet<MediaItem>()
        val videos = items.filter { it.isVideo }
        if (videoQuota > 0) chosen += slicePick(videos, videoQuota, random)
        val photos = items.filter { !it.isVideo }
        chosen += slicePick(photos, count - chosen.size, random)
        if (chosen.size < count) chosen += slicePick(items.filter { it !in chosen }, count - chosen.size, random)
        return chosen.sortedWith(compareBy<MediaItem> { it.dateTaken }.thenBy { it.id })
    }

    fun tileSizes(items: List<MediaItem>, keyIds: List<Long>): List<Boolean> {
        val keys = keyIds.toHashSet()
        var sinceLarge = LARGE_EVERY
        return items.map { item ->
            val large = item.id in keys && sinceLarge >= LARGE_EVERY
            sinceLarge = if (large) 1 else sinceLarge + 1
            large
        }
    }

    private fun slicePick(items: List<MediaItem>, count: Int, random: Random): List<MediaItem> {
        if (count <= 0 || items.isEmpty()) return emptyList()
        if (items.size <= count) return items
        return (0 until count).map { slice ->
            val from = slice * items.size / count
            val to = ((slice + 1) * items.size / count).coerceAtLeast(from + 1)
            val window = items.subList(from, to)
            window.firstOrNull { it.isFavorite } ?: window[random.nextInt(window.size)]
        }
    }

    private fun coverOf(items: List<MediaItem>, keys: List<Long>): Long {
        val byId = items.associateBy { it.id }
        val candidates = keys.mapNotNull { byId[it] }
        return (
            candidates.firstOrNull { it.isFavorite && !it.isVideo }
                ?: candidates.firstOrNull { !it.isVideo && it.displayWidth >= it.displayHeight * 0.6f }
                ?: candidates.firstOrNull()
                ?: items.first()
            ).id
    }

    private fun isSameMoment(a: MediaItem, b: MediaItem, features: Map<Long, MediaFeature>): Boolean {
        val gap = kotlin.math.abs(b.dateTaken - a.dateTaken)
        if (gap < BURST_MS) return true
        if (gap > SIMILAR_WINDOW_MS) return false
        val fa = features[a.id] ?: return false
        val fb = features[b.id] ?: return false
        return java.lang.Long.bitCount(fa.dHash xor fb.dHash) <= DHASH_DISTANCE
    }

    private fun better(a: MediaItem, b: MediaItem): Boolean = when {
        a.isFavorite != b.isFavorite -> a.isFavorite
        else -> a.width.toLong() * a.height > b.width.toLong() * b.height
    }

    companion object {
        const val MAX_ITEMS = 150
        const val KEY_COUNT = 12
        const val BURST_MS = 1_000L
        const val SIMILAR_WINDOW_MS = 30_000L
        const val DHASH_DISTANCE = 6
        const val MAX_ASPECT = 3.2f
        const val MIN_SIDE = 320
        const val MIN_COLOR_SPREAD = 0.07f
        const val MIN_VIDEO_MS = 1_500L
        const val VIDEO_SHARE = 0.2f
        const val LARGE_EVERY = 4
    }
}
