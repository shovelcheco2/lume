package io.github.shovelcheco2.lume.feature.library

import android.icu.text.DateFormat
import android.icu.text.NumberFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import io.github.shovelcheco2.lume.core.media.model.DateGroup
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Stable
class LibraryFormats(val locale: Locale) {
    private val numbers = NumberFormat.getIntegerInstance(locale)
    private val day = DateFormat.getInstanceForSkeleton("yMMMMd", locale)
    private val shortDay = DateFormat.getInstanceForSkeleton("yMMMd", locale)
    private val month = DateFormat.getInstanceForSkeleton("MMMy", locale)
    private val monthName = DateFormat.getInstanceForSkeleton("LLLL", locale)

    fun number(n: Int): String = numbers.format(n.toLong())

    fun day(millis: Long): String = day.format(Date(millis))

    fun shortDay(millis: Long): String = shortDay.format(Date(millis))

    /** "Out. de 2025": the month name is lowercase in Portuguese, but iOS capitalizes it in titles. */
    fun monthTitle(group: DateGroup): String = month.format(midMonth(group.year, group.month)).capitalized()

    fun monthName(month: Int): String = monthName.format(midMonth(2000, month)).capitalized()

    private fun midMonth(year: Int, month: Int): Date {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(year, month - 1, 15)
        return cal.time
    }

    private fun String.capitalized() = replaceFirstChar { it.titlecase(locale) }

    fun duration(ms: Long): String {
        val total = (ms + 500) / 1000
        val h = total / 3600
        val m = total % 3600 / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }
}

@Composable
fun rememberLibraryFormats(): LibraryFormats {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { LibraryFormats(locale) }
}

@Composable
internal fun countText(ui: LibraryUiState, formats: LibraryFormats): String? {
    if (ui.count < 0) return null
    val res = when (ui.filter) {
        LibraryFilter.ALL, LibraryFilter.NOT_IN_ANY_ALBUM -> R.plurals.library_items
        LibraryFilter.FAVORITES -> R.plurals.library_favorites
        LibraryFilter.PHOTOS -> R.plurals.library_photos
        LibraryFilter.VIDEOS -> R.plurals.library_videos
        LibraryFilter.SCREENSHOTS -> R.plurals.library_screenshots
    }
    return pluralStringResource(res, ui.count, formats.number(ui.count))
}
