package io.github.shovelcheco2.lume.core.media.motion

import io.github.shovelcheco2.lume.core.database.model.MediaKind
import io.github.shovelcheco2.lume.core.database.model.PairingCandidate
import kotlin.math.abs

object LivePhotoPairer {
    const val DEFAULT_MAX_DELTA_MS = 3_000L

    private val STILL_MIMES = setOf("image/heic", "image/heif", "image/jpeg")

    fun pair(candidates: List<PairingCandidate>, maxDeltaMs: Long = DEFAULT_MAX_DELTA_MS): Map<Long, Long> {
        val videos = candidates
            .filter { it.mediaType == MediaKind.VIDEO && it.mimeType == "video/quicktime" }
            .groupBy { key(it) }
        if (videos.isEmpty()) return emptyMap()

        val result = HashMap<Long, Long>()
        val usedVideos = HashSet<Long>()
        candidates
            .filter { it.mediaType == MediaKind.IMAGE && it.mimeType in STILL_MIMES }
            .sortedBy { it.id }
            .forEach { still ->
                val match = videos[key(still)].orEmpty()
                    .filter { it.id !in usedVideos && close(it.dateTaken, still.dateTaken, maxDeltaMs) }
                    .minByOrNull { residual(it.dateTaken - still.dateTaken) }
                if (match != null) {
                    result[still.id] = match.id
                    usedVideos += match.id
                }
            }
        return result
    }

    /**
     * MediaStore reads the MOV time from QuickTime (UTC) and the still from EXIF, which may lack an
     * offset and be taken as local time; so a whole-quarter-hour shift up to 14 h still counts as close.
     */
    internal fun close(a: Long, b: Long, maxDeltaMs: Long): Boolean {
        val d = abs(a - b)
        return d <= maxDeltaMs || (d <= MAX_ZONE_SHIFT_MS + maxDeltaMs && residual(a - b) <= maxDeltaMs)
    }

    private fun residual(delta: Long): Long {
        val d = abs(delta)
        val r = d % QUARTER_HOUR_MS
        return minOf(r, QUARTER_HOUR_MS - r)
    }

    private const val QUARTER_HOUR_MS = 15 * 60 * 1000L
    private const val MAX_ZONE_SHIFT_MS = 14 * 60 * 60 * 1000L

    fun baseName(displayName: String): String = displayName.substringBeforeLast('.').lowercase()

    private fun key(c: PairingCandidate) = c.bucketId to baseName(c.displayName)
}
