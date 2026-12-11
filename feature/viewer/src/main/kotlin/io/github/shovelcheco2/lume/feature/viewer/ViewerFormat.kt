package io.github.shovelcheco2.lume.feature.viewer

import android.icu.text.DateFormat
import android.icu.text.DisplayContext
import android.icu.text.NumberFormat
import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import android.content.Context
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale

@Stable
internal class ViewerFormats(private val context: Context, val locale: Locale, private val today: String, private val yesterday: String) {
    private val longDate = DateFormat.getInstanceForSkeleton("yMMMMd", locale)
    private val weekday = DateFormat.getInstanceForSkeleton("EEEE", locale).apply {
        setContext(DisplayContext.CAPITALIZATION_FOR_STANDALONE)
    }
    private val time = DateFormat.getInstanceForSkeleton(if (android.text.format.DateFormat.is24HourFormat(context)) "Hm" else "hm", locale)
    private val fullDate = DateFormat.getInstanceForSkeleton("EEEEyMMMMd", locale).apply {
        setContext(DisplayContext.CAPITALIZATION_FOR_BEGINNING_OF_SENTENCE)
    }
    private val decimal = NumberFormat.getInstance(locale).apply { maximumFractionDigits = 1 }

    fun title(millis: Long, now: Long = System.currentTimeMillis()): String {
        val zone = ZoneId.systemDefault()
        val day = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        val days = ChronoUnit.DAYS.between(day, LocalDate.ofInstant(Instant.ofEpochMilli(now), zone))
        return when {
            days == 0L -> today
            days == 1L -> yesterday
            days in 2..6 -> weekday.format(Date(millis))
            else -> longDate.format(Date(millis))
        }
    }

    fun time(millis: Long): String = time.format(Date(millis))

    fun fullDate(millis: Long): String = fullDate.format(Date(millis))

    fun number(value: Double): String = decimal.format(value)

    fun fileSize(bytes: Long): String = Formatter.formatShortFileSize(context, bytes)

    fun megapixels(width: Int, height: Int): String = decimal.format(width.toLong() * height / 1_000_000.0)

    fun clock(ms: Long): String {
        val total = (ms.coerceAtLeast(0) + 500) / 1000
        val h = total / 3600
        val m = total % 3600 / 60
        val s = total % 60
        return if (h > 0) String.format(locale, "%d:%02d:%02d", h, m, s) else String.format(locale, "%d:%02d", m, s)
    }
}

@Composable
internal fun rememberViewerFormats(): ViewerFormats {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val today = stringResource(R.string.viewer_today)
    val yesterday = stringResource(R.string.viewer_yesterday)
    return remember(locale, today, yesterday) { ViewerFormats(context, locale, today, yesterday) }
}
