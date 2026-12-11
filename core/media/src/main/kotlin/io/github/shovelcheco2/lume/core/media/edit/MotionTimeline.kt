package io.github.shovelcheco2.lume.core.media.edit

import kotlin.math.abs

object MotionTimeline {
    /** Shortest clip the trim handles leave, as on iOS, where a Live Photo cannot be cut below about half a second. */
    const val MIN_LENGTH_US = 500_000L

    const val SAME_FRAME_US = 34_000L

    fun stripTimesUs(durationUs: Long, count: Int): List<Long> {
        if (count <= 0) return emptyList()
        if (durationUs <= 0) return List(count) { 0L }
        return List(count) { i -> durationUs * (2 * i + 1) / (2L * count) }
    }

    fun stillUs(edit: MotionEdit, originalStillUs: Long, durationUs: Long): Long {
        val t = edit.keyFrameUs ?: originalStillUs.takeIf { it >= 0 } ?: (durationUs / 2)
        return t.coerceIn(0L, durationUs.coerceAtLeast(0L))
    }

    fun startUs(edit: MotionEdit): Long = edit.trimStartUs ?: 0L

    fun endUs(edit: MotionEdit, durationUs: Long): Long = edit.trimEndUs ?: durationUs

    fun withStart(edit: MotionEdit, requestedUs: Long, durationUs: Long, stillUs: Long): MotionEdit {
        val end = endUs(edit, durationUs)
        val limit = minOf(end - MIN_LENGTH_US, stillUs).coerceAtLeast(0L)
        val start = requestedUs.coerceIn(0L, limit)
        return edit.copy(trimStartUs = start.takeIf { it > 0L })
    }

    fun withEnd(edit: MotionEdit, requestedUs: Long, durationUs: Long, stillUs: Long): MotionEdit {
        val start = startUs(edit)
        val limit = maxOf(start + MIN_LENGTH_US, stillUs).coerceAtMost(durationUs)
        val end = requestedUs.coerceIn(limit, durationUs.coerceAtLeast(limit))
        return edit.copy(trimEndUs = end.takeIf { it < durationUs })
    }

    fun clampToTrim(timeUs: Long, edit: MotionEdit, durationUs: Long): Long =
        timeUs.coerceIn(startUs(edit), endUs(edit, durationUs).coerceAtLeast(startUs(edit)))

    /**
     * Makes the frame at [timeUs] the key photo. Picking the camera's own still again goes back to the original photo,
     * which is sharper than any frame of the clip.
     */
    fun withKeyFrame(edit: MotionEdit, timeUs: Long, originalStillUs: Long, durationUs: Long): MotionEdit {
        val t = clampToTrim(timeUs, edit, durationUs)
        val original = originalStillUs >= 0 && abs(t - originalStillUs) < SAME_FRAME_US
        return edit.copy(keyFrameUs = if (original) null else t)
    }

    fun differsFromStill(timeUs: Long, stillUs: Long): Boolean = abs(timeUs - stillUs) >= SAME_FRAME_US

    fun fraction(timeUs: Long, durationUs: Long): Float =
        if (durationUs <= 0) 0f else (timeUs.toDouble() / durationUs).toFloat().coerceIn(0f, 1f)

    fun timeAt(fraction: Float, durationUs: Long): Long =
        (fraction.coerceIn(0f, 1f).toDouble() * durationUs.coerceAtLeast(0L)).toLong()

    fun presentationAfterTrim(stillUs: Long, trimStartUs: Long): Long =
        if (stillUs < 0) -1L else (stillUs - trimStartUs).coerceAtLeast(0L)
}

data class MotionPlayback(
    val enabled: Boolean = true,
    val startUs: Long = 0L,
    val endUs: Long? = null,
    val muted: Boolean = false,
) {
    companion object {
        val Original = MotionPlayback()

        fun of(recipe: EditRecipe, clipRewritten: Boolean): MotionPlayback {
            if (clipRewritten) return Original
            val m = recipe.motion
            return MotionPlayback(
                enabled = !m.liveOff,
                startUs = m.trimStartUs ?: 0L,
                endUs = m.trimEndUs,
                muted = m.muted,
            )
        }
    }
}
