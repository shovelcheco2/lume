package io.github.shovelcheco2.lume.widget

data class FeaturedCandidate(
    val mediaId: Long,
    val memoryId: Long? = null,
    val title: String? = null,
    val subtitle: String? = null,
)

object FeaturedRotation {
    const val PERIOD_MS = 60 * 60 * 1000L

    fun merge(memories: List<FeaturedCandidate>, featured: List<FeaturedCandidate>, limit: Int = 24): List<FeaturedCandidate> {
        val seen = HashSet<Long>()
        return (memories + featured).filter { seen.add(it.mediaId) }.take(limit)
    }

    fun pick(candidates: List<FeaturedCandidate>, nowMs: Long, periodMs: Long = PERIOD_MS): FeaturedCandidate? {
        if (candidates.isEmpty()) return null
        val slot = Math.floorMod(nowMs / periodMs, candidates.size.toLong()).toInt()
        return candidates[slot]
    }
}
