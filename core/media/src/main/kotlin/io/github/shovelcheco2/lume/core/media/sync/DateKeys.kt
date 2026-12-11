package io.github.shovelcheco2.lume.core.media.sync

import java.time.Instant
import java.time.ZoneId

object DateKeys {
    fun localDay(epochMillis: Long, zone: ZoneId): Int {
        val date = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
        return date.year * 10000 + date.monthValue * 100 + date.dayOfMonth
    }

    /**
     * MediaStore leaves DATE_TAKEN empty for files without capture metadata; seconds-based
     * DATE_ADDED/DATE_MODIFIED are the next best guesses.
     */
    fun resolveDateTaken(dateTakenMs: Long?, dateAddedSec: Long?, dateModifiedSec: Long?): Long = when {
        dateTakenMs != null && dateTakenMs > 0 -> dateTakenMs
        dateAddedSec != null && dateAddedSec > 0 -> dateAddedSec * 1000
        dateModifiedSec != null && dateModifiedSec > 0 -> dateModifiedSec * 1000
        else -> 0
    }
}
