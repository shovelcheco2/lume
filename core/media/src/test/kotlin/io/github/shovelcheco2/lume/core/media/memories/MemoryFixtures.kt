package io.github.shovelcheco2.lume.core.media.memories

import android.net.Uri
import io.github.shovelcheco2.lume.core.media.memories.generator.Holiday
import io.github.shovelcheco2.lume.core.media.memories.generator.MemoryTexts
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.MediaType
import io.github.shovelcheco2.lume.core.media.model.Place
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneOffset

internal class ItemFactory {
    private var nextId = 1L

    fun item(
        day: Int,
        second: Int = 0,
        video: Boolean = false,
        durationMs: Long = if (video) 8_000 else 0,
        favorite: Boolean = false,
        screenshot: Boolean = false,
        w: Int = 4000,
        h: Int = 3000,
        place: Place? = null,
    ): MediaItem {
        val id = nextId++
        val date = LocalDate.of(day / 10000, day / 100 % 100, day % 100)
        val taken = date.atTime(LocalTime.of(10, 0)).plusSeconds(second.toLong()).toInstant(ZoneOffset.UTC).toEpochMilli()
        return MediaItem(
            id = id, volume = "external_primary", uri = Uri.EMPTY, displayName = "m$id",
            mimeType = if (video) "video/mp4" else "image/jpeg", type = if (video) MediaType.VIDEO else MediaType.IMAGE,
            dateTaken = taken, localDay = day, dateModified = 0, width = w, height = h, orientation = 0,
            durationMs = durationMs, sizeBytes = 0, bucketId = 0, bucketName = null, relativePath = null,
            isFavorite = favorite, isTrashed = false, isHidden = false, motionPhoto = null, livePhotoVideo = null,
            place = place, isScreenshot = screenshot,
        )
    }

    fun day(day: Int, n: Int, place: Place? = null): List<MediaItem> = List(n) { item(day, second = it * 60, place = place) }
}

internal object FakeTexts : MemoryTexts {
    override fun onThisDayTitle() = "Neste Dia"
    override fun dayOfMonth(date: LocalDate) = "${date.dayOfMonth}/${date.monthValue}"
    override fun dateRange(from: LocalDate, to: LocalDate) = "$from–$to"
    override fun tripTitleFallback() = "Viagem"
    override fun tripSubtitle(year: Int) = "Viagem em $year"
    override fun weekendTitle(city: String?) = city ?: "Fim de semana"
    override fun monthTitle(month: YearMonth) = "$month"
    override fun yearTitle(year: Int) = "$year em fotos"
    override fun yearSpan(from: Int, to: Int) = if (from == to) "$from" else "$from–$to"
    override fun holidayTitle(holiday: Holiday, year: Int) = "${holiday.name} $year"
    override fun countryName(code: String): String? = code
}
