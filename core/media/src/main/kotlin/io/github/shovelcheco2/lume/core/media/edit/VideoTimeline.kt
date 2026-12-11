package io.github.shovelcheco2.lume.core.media.edit

object VideoTimeline {
    fun withStart(edit: MotionEdit, requestedUs: Long, durationUs: Long): MotionEdit =
        MotionTimeline.withStart(edit, requestedUs, durationUs, stillUs = durationUs)

    fun withEnd(edit: MotionEdit, requestedUs: Long, durationUs: Long): MotionEdit =
        MotionTimeline.withEnd(edit, requestedUs, durationUs, stillUs = 0L)

    fun playFrom(positionUs: Long, edit: MotionEdit, durationUs: Long): Long {
        val start = MotionTimeline.startUs(edit)
        val end = MotionTimeline.endUs(edit, durationUs)
        return if (positionUs < start || positionUs >= end - END_SLACK_US) start else positionUs
    }

    fun pastEnd(positionUs: Long, edit: MotionEdit, durationUs: Long): Boolean =
        edit.trimEndUs != null && positionUs >= MotionTimeline.endUs(edit, durationUs)

    fun autoFrameUs(durationUs: Long): Long = (durationUs / 2).coerceAtLeast(0L)

    fun label(us: Long): String {
        val s = (us.coerceAtLeast(0L) + 500_000L) / 1_000_000L
        return "%02d:%02d".format(s / 60, s % 60)
    }

    /** Saved videos are always MP4: other containers keep their base name with the new extension. */
    fun outputName(displayName: String): String {
        val dot = displayName.lastIndexOf('.')
        val base = if (dot > 0) displayName.substring(0, dot) else displayName
        val ext = if (dot > 0) displayName.substring(dot + 1) else ""
        return if (ext.equals("mp4", ignoreCase = true)) displayName else "$base.mp4"
    }

    const val OUTPUT_MIME = "video/mp4"

    private const val END_SLACK_US = 40_000L
}
